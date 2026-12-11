# -*- coding: utf-8 -*-
"""Fabrique les archives de demonstration qui remplissent l'application pour les
captures du Play Store.

**Une archive de sauvegarde, et non une base ecrite a la main.** Le format du
fichier est documente (docs/donnees.md) et tenu par des tests ; les encodages de Room ne
le sont que par les mappeurs. Semer par l'import fait donc ecrire la base par
l'application elle-meme, avec ses propres conversions : une capture ne peut pas
montrer un etat que l'application n'aurait pas pu produire.

**Les valeurs nutritionnelles sont vraies.** Elles sont lues dans le ciqual.db du
depot, jamais recopiees : un chiffre faux sur une capture de fiche Play Store est
une promesse fausse. Les noms viennent du meme endroit, dans les deux langues, ce
qui est la raison pour laquelle deux archives sortent d'ici et non une.

**Le profil est fictif.** Les captures sont publiques.

Usage :
    python tooling/fiche/demo_data.py --today 2026-09-27 --out <dossier>
"""

from __future__ import annotations

import argparse
import gzip
import json
import random
import sqlite3
import unicodedata
import zipfile
from datetime import date, datetime, timedelta, timezone
from pathlib import Path

REPO = Path(__file__).resolve().parents[2]
CIQUAL = REPO / "core" / "database" / "src" / "main" / "assets" / "ciqual.db"

# docs/donnees.md : la version du format que cette archive declare. Un fichier plus recent
# que l'application est refuse avant toute ecriture, donc ce numero se suit.
FORMAT_VERSION = 1
APP_VERSION = "1.0.0"

# Le decalage entre l'heure qu'on veut lire sur la capture et l'instant ecrit dans
# le fichier.
#
# **Zero, parce que l'emulateur est en GMT et qu'il ne veut pas en changer** :
# `setprop persist.sys.timezone` est refuse sur une image `google_apis_playstore`.
# Rien de visible n'en depend -- l'horloge de la barre d'etat est posee par le mode
# demonstration -- mais une heure de plat qui ne correspond pas a son instant se
# verrait, elle : un petit-dejeuner a 06:12. Ce qui compte est que la donnee et
# l'affichage s'accordent, pas le fuseau choisi.
UTC_OFFSET_HOURS = 0

# L'aliment scanne, celui qui porte une pastille de code-barres.
#
# Le code est dans le prefixe **20-29**, que GS1 reserve a la circulation
# interne : il n'appartient a aucun produit reel, donc la capture ne fait de
# publicite a personne et ne montre pas la marque d'un tiers. Les teneurs sont
# celles d'un skyr nature ordinaire.
SCANNED = {
    "id": "food-skyr",
    "source": "OFF",
    "sourceRef": "2000000000015",
    "name": {"fr": "Skyr nature", "en": "Plain skyr"},
    "brand": None,
    "per100g": {"kcal": 63.0, "protein": 10.3, "carbs": 4.0, "sugars": 4.0, "fat": 0.2, "fiber": 0.0},
    "defaultServingG": 150.0,
}

# Les aliments du catalogue CIQUAL utilises par les repas, par code ANSES.
CODES = [
    "32140",  # Flocons d'avoine
    "19033",  # Lait demi-ecreme
    "13005",  # Banane
    "26038",  # Saumon, cuit a la vapeur
    "9104",   # Riz blanc, cuit
    "20304",  # Brocoli, cuit a la vapeur
    "17270",  # Huile d'olive vierge extra
    "15000",  # Amande
    "22500",  # Omelette nature, faite maison
    "7110",   # Pain complet
    "12115",  # Emmental
    "20353",  # Carotte, cuite
    "25604",  # Salade verte, crue
    "20030",  # Haricot vert, cuit
    "4048",   # Pomme de terre, cuite
    "20360",  # Lentille, bouillie
    "13039",  # Pomme
    "19501",  # Fromage blanc nature
    "26181",  # Thon albacore, au naturel
    "31074",  # Chocolat noir 70 %
    "2070",   # Jus d'orange, pur jus
    "17130",  # Huile de colza
    # Les aliments des trois repas photographies. Voir photos/PROVENANCE.md :
    # chacun decrit ce que l'image montre, et pas l'inverse.
    "7200",   # Pain de mie blanc, preemballe
    "22011",  # Oeuf poche -- CIQUAL n'a pas d'oeuf au plat, ni frit ni poele
    "20385",  # Tomate sans precision, crue (aliment moyen)
    "26036",  # Saumon, elevage, cru
    "13004",  # Avocat, chair, cru
    "20019",  # Concombre, chair et peau, cru
    "15038",  # Sesame, grille, graine decortiquee
    "11054",  # Mayonnaise -- la sauce du pot, pimentee mais sans fiche a part
    "6200",   # Boeuf, steak ou bifteck grille/poele
]

# Les quatre repas de la journee visible, decrits a part de la rotation qui
# remplit l'historique.
#
# **La photo commande la composition, jamais le contraire.** Trois d'entre eux
# portent une image de repas reelle ; leurs aliments et leurs quantites decrivent
# ce qu'on y voit. Un plat qui listerait autre chose que sa photo serait un
# mensonge que la premiere personne a comparer les deux verrait.
#
# Les tomates cerises du diner sont notees « Tomate », la meme fiche que celles du
# petit-dejeuner : une ligne de moins dans les bulles.
#
# Le gouter n'a pas de photo, et c'est voulu : il vient d'un scan, et l'image
# qu'un scan garde est la vue qui a lu le code-barres, pas une assiette.
TODAY = [
    (
        "BREAKFAST", "PHOTO_AI", "petit-dejeuner",
        [("7200", 90), ("22011", 60), ("20385", 60), ("17270", 5)],
    ),
    (
        # Le poke bowl de la capture 1 : la meme photo ouvre la fiche et ce plat,
        # pour que les captures 1 et 2 suivent un seul repas. CIQUAL n'a ni edamame
        # (seulement la graine seche), ni wakame frais, ni radis jaune confit : ils
        # ne sont pas notes, comme la sauce du steak.
        "LUNCH", "PHOTO_AI", "poke",
        [("26036", 90), ("9104", 160), ("13004", 45), ("20019", 50), ("15038", 3), ("11054", 15)],
    ),
    (
        "SNACK", "BARCODE", None,
        [(SCANNED["id"], 200)],
    ),
    (
        "DINNER", "PHOTO_AI", "steak",
        [("6200", 150), ("25604", 60), ("20385", 60), ("17270", 5)],
    ),
]

# Les repas de l'historique, en (code, grammes). La journee visible ne pioche
# pas ici : elle est decrite par TODAY.
BREAKFASTS = [
    [("32140", 60), ("19033", 200), ("13005", 120)],
    [("7110", 80), ("12115", 30), ("2070", 200)],
    [("22500", 150), ("7110", 60), ("2070", 150)],
]
LUNCHES = [
    [("26038", 130), ("9104", 180), ("20304", 150), ("17270", 10)],
    [("20360", 200), ("20353", 120), ("17130", 10), ("7110", 50)],
    [("26181", 120), ("4048", 200), ("20030", 150), ("17270", 10)],
    [("22500", 180), ("25604", 80), ("7110", 60), ("17130", 8)],
]
SNACKS = [
    [(SCANNED["id"], 150), ("15000", 25)],
    [("13039", 150), ("31074", 20)],
    [("19501", 120), ("13005", 100)],
]
DINNERS = [
    [("9104", 150), ("20030", 200), ("12115", 30), ("17270", 8)],
    [("4048", 250), ("26038", 110), ("25604", 70), ("17130", 8)],
    [("20360", 220), ("20353", 100), ("12115", 25)],
]

# **Les six derniers jours tiennent la fourchette** (calories et proteines, les deux
# reperes que juge une journee doree, objectif « perdre ») : environ 1 970 kcal et
# 115 g de proteines pour une cible de 2 150 kcal et 145 g, que la strategie
# accepte jusqu'a 25 % en dessous. Les repas de la rotation, plus legers en
# proteines, n'y arrivent pas : sans eux, la capture 3 affichait une serie doree
# a zero.
GOLDEN_DAYS = 6
GOLDEN_MENUS = [
    [
        ("BREAKFAST", [("22500", 150), ("7110", 60), ("2070", 150)]),
        ("LUNCH", [("26038", 130), ("9104", 180), ("20304", 150), ("17270", 10)]),
        ("SNACK", [("19501", 200), ("13005", 100)]),
        ("DINNER", [("4048", 250), ("26038", 110), ("25604", 70), ("17130", 8)]),
    ],
    [
        ("BREAKFAST", [("22500", 150), ("7110", 60), ("2070", 150)]),
        ("LUNCH", [("26181", 150), ("4048", 200), ("20030", 150), ("17270", 10)]),
        ("SNACK", [("19501", 200), ("13005", 100)]),
        ("DINNER", [("4048", 250), ("26038", 110), ("25604", 70), ("17130", 8)]),
    ],
]
GOLDEN_SOURCES = {"BREAKFAST": "TEXT_AI", "LUNCH": "PHOTO_AI", "SNACK": "MANUAL", "DINNER": "TEXT_AI"}

# L'origine de chaque repas, pour que les pastilles de la liste varient comme
# elles varient dans un vrai journal.
BREAKFAST_SOURCES = ["FAVORITE", "MANUAL", "TEXT_AI"]
LUNCH_SOURCES = ["PHOTO_AI", "TEXT_AI", "MANUAL", "PHOTO_AI"]
SNACK_SOURCES = ["BARCODE", "MANUAL", "BARCODE"]
DINNER_SOURCES = ["TEXT_AI", "PHOTO_AI", "MANUAL"]

# L'heure locale de chaque repas.
HOURS = {"BREAKFAST": (8, 12), "LUNCH": (12, 45), "SNACK": (16, 30), "DINNER": (19, 55)}

# Le titre du plat favori, celui qu'on rejoue.
FAVORITE_NAME = {"fr": "Mon petit-dejeuner", "en": "My breakfast"}
FAVORITE_ID = "fav-breakfast"

# L'objectif qui court. Six chiffres coherents entre eux :
# 145x4 + 258x4 + 60x9 = 2152 kcal, soit la cible a trois kcal pres.
GOAL = {
    "kcal": 2150.0,
    "protein": 145.0,
    "carbs": 258.0,
    "sugars": 54.0,
    "fat": 60.0,
    "fiber": 30.0,
}

PROFILE = {
    "birthDate": "1991-04-12",
    "sex": "MALE",
    "heightCm": 178.0,
    "activityLevel": "MODERATE",
    "unitSystem": "METRIC",
}

HISTORY_DAYS = 49  # sept semaines : de quoi remplir le calendrier deplie
WEIGHT_WEEKS = 11
# Lundi, mercredi, vendredi, dimanche : les jours ou la balance sert.
WEIGH_IN_DAYS = {0, 2, 4, 6}


# La progression, recalculee comme l'application la calcule a l'ouverture.
#
# **Sans elle, l'import fait pleuvoir les celebrations** : le journal de demonstration
# atteint d'un coup une dizaine de paliers et quelques niveaux, et leur file masque
# l'accueil pendant tout le tir. L'archive porte donc les paliers deja tombes et les
# points deja ranges ; `AdvanceProgress` n'y trouve plus rien de neuf.
#
# Recopie de `ObserveProgress`, `loggingRun`, `perfectStreak`, `PerfectDay` et `Badge`,
# parce que rien ici ne tourne sur la JVM. Le test relit chaque constante dans le
# source Kotlin : une regle changee la-bas le fait echouer ici.
POINTS_PER_DISH = 10
POINTS_DISHES_PER_DAY = 3
POINTS_PER_LOGGED_DAY = 30
POINTS_PER_PERFECT_DAY = 100
JOKER_EARNED_EVERY = 7
JOKER_MAX_HELD = 2
# Objectif « perdre » : large en dessous, serre au-dessus. Calories et proteines seules.
TOLERANCE_UNDER = 0.25
TOLERANCE_OVER = 0.10
JUDGED = ("kcal", "protein")
BADGES = [
    ("STREAK_3", "STREAK", 3), ("STREAK_7", "STREAK", 7), ("STREAK_14", "STREAK", 14),
    ("STREAK_30", "STREAK", 30), ("STREAK_100", "STREAK", 100), ("STREAK_365", "STREAK", 365),
    ("DISHES_10", "VOLUME", 10), ("DISHES_50", "VOLUME", 50), ("DISHES_100", "VOLUME", 100),
    ("DISHES_500", "VOLUME", 500),
    ("PERFECT_1", "PERFECT", 1), ("PERFECT_3", "PERFECT", 3), ("PERFECT_7", "PERFECT", 7),
    ("PERFECT_30", "PERFECT", 30),
    ("FIRST_SCAN", "DISCOVERY", 1), ("FIRST_PHOTO", "DISCOVERY", 1), ("FIRST_TEXT", "DISCOVERY", 1),
    ("FIRST_FAVORITE", "DISCOVERY", 1),
]
REWARD = {"DISCOVERY": 25, "STREAK_PER_DAY": 10, "VOLUME_PER_DISH": 2, "PERFECT_PER_DAY": 20}
DISCOVERED_BY_SOURCE = {"BARCODE": "FIRST_SCAN", "PHOTO_AI": "FIRST_PHOTO", "TEXT_AI": "FIRST_TEXT"}

ATTRIBUTION = {
    "openFoodFacts": "Contient des donnees d'Open Food Facts, sous licence ODbL 1.0",
    "ciqual": "Table CIQUAL 2025 - ANSES, Licence Ouverte Etalab 2.0",
}


def catalogue(language: str) -> dict[str, dict]:
    """Les aliments, lus dans la base embarquee du depot.

    `COALESCE` sur les colonnes `_est` parce que l'application affiche la teneur
    completee quand la mesure manque, et qu'une capture doit montrer ce qu'elle
    affiche. Une valeur qui reste nulle le reste : un trou est une donnee.
    """
    db = sqlite3.connect(CIQUAL)
    db.text_factory = lambda raw: raw.decode("utf-8", "replace")
    placeholders = ",".join("?" for _ in CODES)
    rows = db.execute(
        f"""SELECT n.code, COALESCE(n.short_name, n.name),
                   COALESCE(f.kcal_100, f.kcal_100_est),
                   COALESCE(f.protein_100, f.protein_100_est),
                   COALESCE(f.carb_100, f.carb_100_est),
                   COALESCE(f.sugar_100, f.sugar_100_est),
                   COALESCE(f.fat_100, f.fat_100_est),
                   COALESCE(f.fiber_100, f.fiber_100_est)
            FROM ciqual_name n JOIN ciqual_food f ON f.code = n.code
            WHERE n.language = ? AND n.code IN ({placeholders})""",
        [language, *CODES],
    ).fetchall()
    db.close()

    found = {
        code: {
            "id": f"ciqual-{code}",
            "source": "CIQUAL",
            "sourceRef": code,
            "name": name,
            "brand": None,
            "per100g": {
                "kcal": kcal, "protein": protein, "carbs": carbs,
                "sugars": sugars, "fat": fat, "fiber": fiber,
            },
            "defaultServingG": None,
        }
        for code, name, kcal, protein, carbs, sugars, fat, fiber in rows
    }
    missing = [code for code in CODES if code not in found]
    if missing:
        raise SystemExit(f"Codes CIQUAL absents de la base : {missing}")

    found[SCANNED["id"]] = {**SCANNED, "name": SCANNED["name"][language]}
    return found


def instant(day: date, hour: int, minute: int) -> str:
    """L'heure locale voulue, ecrite en instant UTC comme le format l'attend."""
    local = datetime(day.year, day.month, day.day, hour, minute, tzinfo=timezone.utc)
    return (local - timedelta(hours=UTC_OFFSET_HOURS)).isoformat().replace("+00:00", "Z")


def macros_of(food: dict, grams: float) -> dict[str, float | None]:
    """Les teneurs d'une ligne, mises a l'echelle depuis les 100 g.

    Une teneur inconnue reste inconnue : la mettre a zero ferait passer un trou
    pour une mesure, ce que le projet refuse partout ailleurs.
    """
    factor = grams / 100.0
    return {
        key: (None if value is None else round(value * factor, 2))
        for key, value in food["per100g"].items()
    }


def search_key(raw: str) -> str:
    """La normalisation du nom d'un plat favori, celle de SearchText.

    Recopiee et non partagee, parce que rien ici ne tourne sur la JVM. Elle ne
    sert qu'a l'index d'unicite du favori ; l'application la refait a sa facon
    des qu'elle ecrit.
    """
    expanded = raw.lower().replace("œ", "oe").replace("æ", "ae").replace("ß", "ss")
    stripped = "".join(c for c in unicodedata.normalize("NFD", expanded) if not unicodedata.combining(c))
    return " ".join("".join(c if c.isalnum() else " " for c in stripped).split())


def build(language: str, today: date) -> dict:
    """Le journal complet : profil, objectif, poids, plats, lignes, catalogue."""
    foods = catalogue(language)
    rng = random.Random(20260927)  # deterministe : deux tirs donnent la meme fiche

    dishes: list[dict] = []
    entries: list[dict] = []
    usage: dict[str, list[int]] = {}

    def log(day: date, moment: str, template: list, source: str, index: int, scale: float) -> str:
        hour, minute = HOURS[moment]
        dish_id = f"dish-{day.isoformat()}-{moment.lower()}"
        dishes.append({
            "id": dish_id,
            "date": day.isoformat(),
            "source": source,
            "loggedAt": instant(day, hour, minute),
            # Le lien vers le favori rejoue, quand le plat en vient un.
            #
            # **Il avait ete coupe ici**, parce que `RoomSnapshotStore.replace`
            # inserait les plats avant les favoris alors que `dish.favorite_id` est
            # une cle etrangere : l'archive entiere etait refusee, sur « La
            # restauration a echoue » et rien de plus. L'ordre est corrige et le cas
            # est couvert par `BackupRoundTripTest` ; le lien peut revenir, et il
            # eprouve le correctif a chaque semis.
            "favoriteId": FAVORITE_ID if source == "FAVORITE" else None,
            "title": None,   # deduit de l'heure : c'est le comportement par defaut
            "moment": moment,
        })
        for position, (code, base_grams) in enumerate(template):
            grams = round(base_grams * scale / 5.0) * 5.0 or 5.0
            food = foods[code]
            macros = macros_of(food, grams)
            entries.append({
                "id": f"entry-{dish_id}-{position}",
                "dishId": dish_id,
                "foodId": food["id"],
                "displayName": food["name"],
                "quantity": grams,
                "unit": "g",
                "grams": grams,
                "kcal": macros["kcal"] or 0.0,
                "protein": macros["protein"],
                "carbs": macros["carbs"],
                "sugars": macros["sugars"],
                "fat": macros["fat"],
                "fiber": macros["fiber"],
            })
            usage.setdefault(code, []).append(index)
        return dish_id

    # La journee visible, a l'echelle 1, diner compris : c'est le soir sur la
    # barre d'etat (shoot.py), et il reste encore de quoi manger.
    for moment, source, _, template in TODAY:
        log(today, moment, template, source, 0, 1.0)

    # La derniere semaine, dans la fourchette : la serie doree de la capture 3 se
    # gagne par les regles de l'application, pas par un chiffre ecrit a la main.
    for offset in range(1, GOLDEN_DAYS + 1):
        day = today - timedelta(days=offset)
        for moment, template in GOLDEN_MENUS[offset % len(GOLDEN_MENUS)]:
            log(day, moment, template, GOLDEN_SOURCES[moment], offset, 1.0)

    # L'historique plus ancien, du plus recent au plus ancien.
    for offset in range(GOLDEN_DAYS + 1, HISTORY_DAYS + 1):
        day = today - timedelta(days=offset)
        scale = rng.uniform(0.88, 1.08)
        log(day, "BREAKFAST", rng.choice(BREAKFASTS), rng.choice(BREAKFAST_SOURCES), offset, scale)
        log(day, "LUNCH", rng.choice(LUNCHES), rng.choice(LUNCH_SOURCES), offset, scale)
        if rng.random() < 0.55:
            log(day, "SNACK", rng.choice(SNACKS), rng.choice(SNACK_SOURCES), offset, scale)
        log(day, "DINNER", rng.choice(DINNERS), rng.choice(DINNER_SOURCES), offset, scale)

    # Le catalogue ne porte que ce qui a servi, comme une vraie base locale : un
    # aliment n'y entre que le jour ou on l'a choisi.
    catalogue_rows = []
    for code, offsets in usage.items():
        food = foods[code]
        last = today - timedelta(days=min(offsets))
        catalogue_rows.append({
            "id": food["id"],
            "source": food["source"],
            "sourceRef": food["sourceRef"],
            "name": food["name"],
            "brand": food["brand"],
            **food["per100g"],
            "defaultServingG": food["defaultServingG"],
            "isLiquid": None,
            "fetchedAt": instant(today - timedelta(days=HISTORY_DAYS), 9, 0),
            "lastUsedAt": instant(last, 12, 45),
            "useCount": len(offsets),
            "favorite": code in {"32140", "26038", SCANNED["id"]},
        })

    # Le poids : une trajectoire qui descend, avec le bruit d'une vraie balance.
    #
    # **Quatre pesees par semaine et non une.** L'ecran ne trace la courbe lissee
    # qu'a partir de trois mesures dans la meme semaine, et sans elle il ne reste
    # que des points gris : le tir montrerait la fonctionnalite eteinte. Se peser
    # plusieurs fois par semaine est de toute facon ce que l'application demande,
    # puisque c'est de la tendance que l'ajustement hebdomadaire se derive.
    weights = []
    start = 82.4
    for day_offset in range(WEIGHT_WEEKS * 7):
        day = today - timedelta(days=WEIGHT_WEEKS * 7 - 1 - day_offset)
        if day.weekday() not in WEIGH_IN_DAYS:
            continue
        trend = start - day_offset * (2.9 / (WEIGHT_WEEKS * 7))
        weights.append({"date": day.isoformat(), "weightKg": round(trend + rng.uniform(-0.4, 0.4), 1)})

    goal_start = today - timedelta(weeks=10)
    favorite_components = [
        {
            "foodId": foods[code]["id"],
            "name": foods[code]["name"],
            "quantity": float(grams),
            "unit": "g",
            "grams": float(grams),
            **macros_of(foods[code], grams),
        }
        for code, grams in BREAKFASTS[0]
    ]

    goals = [{
        "id": "goal-current",
        "startedAt": goal_start.isoformat(),
        "endedAt": None,
        "origin": "CALCULATED",
        "strategy": "LOSE",
        "targetWeightKg": 76.0,
        "targetDate": (today + timedelta(weeks=14)).isoformat(),
        **GOAL,
    }]

    return {
        "formatVersion": FORMAT_VERSION,
        "appVersion": APP_VERSION,
        "exportedAt": instant(today, 9, 0),
        "attribution": ATTRIBUTION,
        "profile": PROFILE,
        "goals": goals,
        "weights": weights,
        "dishes": dishes,
        "entries": entries,
        "foods": catalogue_rows,
        "favorites": [{
            "id": FAVORITE_ID,
            "name": FAVORITE_NAME[language],
            "useCount": 14,
            "components": favorite_components,
        }],
        "adjustment": {"enabled": True, "lastAcceptedOn": None, "lastIgnoredOn": None},
        "progress": progress_of(dishes, entries, goals, today),
    }



def reward(family: str, threshold: int) -> int:
    """Ce que rapporte un palier (`Badge.reward`)."""
    return {
        "DISCOVERY": REWARD["DISCOVERY"],
        "STREAK": threshold * REWARD["STREAK_PER_DAY"],
        "VOLUME": threshold * REWARD["VOLUME_PER_DISH"],
        "PERFECT": threshold * REWARD["PERFECT_PER_DAY"],
    }[family]


def logging_run(logged: set[date], today: date) -> tuple[int, set[date]]:
    """La serie de saisie et les jours geles (`loggingRun`)."""
    days, jokers, frozen = 0, 0, set()

    def count() -> None:
        nonlocal days, jokers
        days += 1
        if days % JOKER_EARNED_EVERY == 0:
            jokers = min(jokers + 1, JOKER_MAX_HELD)

    day = min((d for d in logged if d < today), default=today)
    while day < today:
        if day in logged:
            count()
        elif jokers > 0:
            jokers -= 1
            frozen.add(day)
        else:
            days, frozen = 0, set()
        day += timedelta(days=1)
    if today in logged:
        count()
    return days, frozen


def perfect_streak(perfect: set[date], today: date, frozen: set[date]) -> int:
    """La serie parfaite, sur les jours clos (`perfectStreak`)."""
    count, cursor = 0, today - timedelta(days=1)
    while cursor in perfect or cursor in frozen:
        if cursor in perfect:
            count += 1
        cursor -= timedelta(days=1)
    return count


def is_perfect(totals: dict[str, float], goal: dict | None) -> bool:
    """Une journee dans sa fourchette (`PerfectDay.of`, strategie « perdre »)."""
    if goal is None:
        return False
    for key in JUDGED:
        target = goal[key]
        if target > 0 and not target * (1 - TOLERANCE_UNDER) <= totals[key] <= target * (1 + TOLERANCE_OVER):
            return False
    return True


def goal_on(goals: list[dict], day: date) -> dict | None:
    """L'objectif qui valait ce jour-la (`Goal.coversOn`)."""
    for goal in goals:
        ended = goal["endedAt"]
        if date.fromisoformat(goal["startedAt"]) <= day and (ended is None or day < date.fromisoformat(ended)):
            return goal
    return None


def progress_of(dishes: list[dict], entries: list[dict], goals: list[dict], today: date) -> dict:
    """Ce que l'application rangerait apres avoir vu ce journal, jour apres jour.

    Chaque palier est date du jour ou il serait tombe : la grille des trophees montre
    une histoire plausible, pas dix paliers gagnes le meme matin.
    """
    totals: dict[str, dict[str, float]] = {}
    by_dish = {d["id"]: d["date"] for d in dishes}
    for entry in entries:
        day_totals = totals.setdefault(by_dish[entry["dishId"]], dict.fromkeys(JUDGED, 0.0))
        for key in JUDGED:
            day_totals[key] += entry[key] or 0.0
    perfect_all = {
        date.fromisoformat(day) for day, t in totals.items() if is_perfect(t, goal_on(goals, date.fromisoformat(day)))
    }
    dates = sorted({date.fromisoformat(d["date"]) for d in dishes})

    unlocked: dict[str, str] = {}
    best_streak = best_perfect = 0
    day = dates[0]
    while day <= today:
        seen = [d for d in dishes if date.fromisoformat(d["date"]) <= day]
        logged = {date.fromisoformat(d["date"]) for d in seen}
        run, frozen = logging_run(logged, day)
        best_streak = max(best_streak, run)
        best_perfect = max(best_perfect, perfect_streak({p for p in perfect_all if p < day}, day, frozen))
        discovered = {DISCOVERED_BY_SOURCE[d["source"]] for d in seen if d["source"] in DISCOVERED_BY_SOURCE}
        if any(d.get("favoriteId") for d in seen):
            discovered.add("FIRST_FAVORITE")
        reached = {"STREAK": best_streak, "VOLUME": len(seen), "PERFECT": best_perfect}
        for name, family, threshold in BADGES:
            if name in unlocked:
                continue
            hit = name in discovered if family == "DISCOVERY" else reached[family] >= threshold
            if hit:
                unlocked[name] = day.isoformat()
        day += timedelta(days=1)

    per_day: dict[date, int] = {}
    for d in dishes:
        per_day[date.fromisoformat(d["date"])] = per_day.get(date.fromisoformat(d["date"]), 0) + 1
    rewards = {name: reward(family, threshold) for name, family, threshold in BADGES}
    points = (
        sum(min(n, POINTS_DISHES_PER_DAY) for n in per_day.values()) * POINTS_PER_DISH
        + sum(1 for d in per_day if d < today) * POINTS_PER_LOGGED_DAY
        + sum(1 for p in perfect_all if p < today) * POINTS_PER_PERFECT_DAY
        + sum(rewards[name] for name in unlocked)
    )
    return {"points": points, "bestStreak": best_streak, "bestPerfectStreak": best_perfect, "badges": unlocked}


def write_archive(snapshot: dict, destination: Path, photos: dict[str, Path]) -> None:
    """Le zip que l'application sait relire : le journal d'abord, les photos apres.

    L'ordre n'est pas cosmetique : ZipSnapshotArchive lit la premiere entree pour
    refuser un fichier trop recent avant d'ecrire la moindre image.
    """
    journal = gzip.compress(json.dumps(snapshot, ensure_ascii=False, indent=2).encode("utf-8"))
    destination.parent.mkdir(parents=True, exist_ok=True)
    with zipfile.ZipFile(destination, "w", zipfile.ZIP_DEFLATED) as archive:
        archive.writestr("hexavore.json.gz", journal)
        for dish_id, source in photos.items():
            archive.write(source, f"photos/{dish_id}.jpg")


def main() -> None:
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--today", required=True, help="La date que l'appareil affichera (AAAA-MM-JJ)")
    parser.add_argument("--out", required=True, type=Path, help="Dossier de sortie")
    parser.add_argument(
        "--photos",
        type=Path,
        default=Path(__file__).resolve().parent / "photos",
        help="Le dossier des photos de repas. Chaque entree de TODAY qui en nomme une "
             "y cherche <nom>.jpg. Absente, le plat garde son origine « photo » mais "
             "n'affiche aucune vignette.",
    )
    options = parser.parse_args()
    today = date.fromisoformat(options.today)

    photos: dict[str, Path] = {}
    for moment, _, name, _ in TODAY:
        if not name:
            continue
        source = options.photos / f"{name}.jpg"
        if not source.is_file():
            raise SystemExit(f"Photo introuvable : {source}")
        photos[f"dish-{today.isoformat()}-{moment.lower()}"] = source

    for language in ("fr", "en"):
        snapshot = build(language, today)
        destination = options.out / f"hexavore-demo-{language}.zip"
        write_archive(snapshot, destination, photos)
        print(
            f"{destination.name} : {len(snapshot['dishes'])} plats, "
            f"{len(snapshot['entries'])} lignes, {len(snapshot['foods'])} aliments, "
            f"{len(snapshot['weights'])} pesees, {len(photos)} photo(s)"
        )
        if language == "fr":
            summarise(snapshot, today)


def summarise(snapshot: dict, today: date) -> None:
    """Ce que la journee visible donnera a l'ecran.

    Imprime a chaque generation, parce que c'est le seul endroit ou une erreur de
    portion se voit avant d'avoir refait tout un tir : un quartier a 8 % ou un
    autre qui deborde ne se rattrape qu'en revenant ici.
    """
    kept = {d["id"] for d in snapshot["dishes"] if d["date"] == today.isoformat()}
    goal = snapshot["goals"][0]
    totals = dict.fromkeys(("kcal", "protein", "carbs", "sugars", "fat", "fiber"), 0.0)
    for entry in snapshot["entries"]:
        if entry["dishId"] in kept:
            for key in totals:
                totals[key] += entry[key] or 0.0
    print("   journee visible :")
    for key, value in totals.items():
        print(f"     {key:8} {value:7.1f} / {goal[key]:6.0f}  {100 * value / goal[key]:5.1f} %")
    print(f"     reste    {goal['kcal'] - totals['kcal']:7.0f} kcal")

    # La bulle d'un quartier nomme cinq aliments et regroupe le reste sur une ligne
    # « N autres » (`MacroSources.DETAILED`) : six lignes au plus, ce que la
    # capture 5 sait cadrer sur l'ecran 16:9 de tir.
    givers = {
        entry["displayName"]
        for entry in snapshot["entries"]
        if entry["dishId"] in kept and (entry["fiber"] or 0) > 0
    }
    print(f"     fibres : {len(givers)} aliment(s) contributeur(s)")
    progress = snapshot["progress"]
    print(
        f"   progression : {progress['points']} points, serie {progress['bestStreak']}, "
        f"serie parfaite {progress['bestPerfectStreak']}, paliers {', '.join(progress['badges'])}"
    )


if __name__ == "__main__":
    main()
