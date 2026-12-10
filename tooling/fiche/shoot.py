# -*- coding: utf-8 -*-
"""Les huit captures de la fiche Play Store, dans une langue.

    python tooling/fiche/shoot.py --language fr --work <dossier> [--reseed]

`--reseed` refait le semis par l'import d'archive, puis fige la base obtenue.
Sans lui, la base figee est reposee telle quelle : le selecteur de documents
sort de la boucle, et un tir dure une minute au lieu de trois.

**L'ordre est celui de la fiche, pas celui de la navigation.** Les deux ou trois
premieres captures decident : l'IA gratuite et la simplicite d'abord, puis le jeu
(ce qui pousse), puis la precision (l'hexagone et le reste).
"""

from __future__ import annotations

import argparse
import re
import sys
import time
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parent))

from driver import PACKAGE, Driver, NotFound  # noqa: E402
from flows import (  # noqa: E402
    LABELS,
    dismiss_tour,
    import_archive,
    open_analysis,
    push_analysis_photo,
    restore_data,
    snapshot_data,
)

LOCALES = {"fr": "fr-FR", "en": "en-GB"}

# Les lignes de la bulle d'un quartier : « 5,4 g », « 0,1 g ». L'en-tete dit
# « 12,7 g sur 30 g » et ne correspond pas, les barres de macro non plus.
BUBBLE_ROW = re.compile(r"^\d+(?:[.,]\d+)?\s*g$")

# Le recul de l'ecran de validation. Le formulaire est plus long que l'ecran et
# la barre Annuler/Enregistrer le recouvre : a cette position, la photo reste
# entiere et aucune valeur n'est tranchee en plein chiffre.
EDIT_SCROLL = 220

# Les sondes de recherche. Le francais montre au passage que « creme » trouve
# « creme brulee » : la recherche compare des formes sans accent des deux cotes.
# L'anglais n'a pas de quoi le montrer -- les libelles de la table y sont
# sans diacritiques -- donc il montre simplement l'etendue du catalogue.
SEARCH_PROBE = {"fr": "creme", "en": "chicken"}

# Le plat ouvert pour montrer l'ecran de validation : celui du midi, celui qui
# vient d'une analyse photo.
LUNCH = {"fr": "Déjeuner", "en": "Lunch"}


def shoot(d: Driver, language: str, out: Path) -> list[Path]:
    labels = LABELS[language]
    shots: list[Path] = []

    def snap(name: str) -> None:
        """Capturer, mais seulement une fois l'ecran arrive.

        **Sans cette attente, un tir peut rendre un ecran noir sans echouer.**
        Un changement de langue recree les activites, et une capture prise
        pendant la recreation produit un fichier parfaitement valide, simplement
        vide. Rien dans la suite ne l'aurait signale : c'est en regardant les
        images qu'on l'a vu, ce qui est exactement ce qu'une chaine est censee
        eviter.

        Ce que la capture attend est ce que l'ecran **declare**, pas un seuil de
        pixels : un fond presque noir est legitime ici.
        """
        d.wait(labels["expect"][len(shots)])
        shots.append(d.capture(out / f"{len(shots) + 1:02d}-{name}.png"))

    # 1. L'IA gratuite : l'ecran d'analyse, la photo d'une assiette et un mot pour la
    #    preciser, juste avant « Analyser ». C'est la promesse qui ouvre la fiche.
    d.launch(fresh=True, settle=5)
    open_analysis(d, language)
    snap("analyse")

    # 2. L'ecran de validation, atteint en ouvrant le plat du midi : celui ou
    #    aboutissent les quatre modes de saisie. « Tu verifies, c'est note. »
    d.launch(fresh=True, settle=4)
    d.scroll_to_end()
    time.sleep(0.8)
    d.tap(LUNCH[language], exact=True, settle=2.0)
    d.drag(EDIT_SCROLL, settle=1.2)
    snap("validation")

    # 3. Ce qui pousse : la carte en tete de la progression, ouverte par l'anneau
    #    de niveau de l'accueil.
    d.launch(fresh=True, settle=4)
    d.tap(d.wait(labels["level"]), settle=2.0)
    snap("pousse")

    # 4. L'accueil, hexagone rempli.
    d.launch(fresh=True, settle=4)
    snap("accueil")

    # 5. Un quartier touche : la bulle dit les aliments qui l'ont rempli.
    #
    #    **Le quartier de l'hexagone, pas la barre.** Ouverte depuis la barre, la
    #    bulle se pose au-dessus d'elle, donc sur l'hexagone ; ouverte depuis le
    #    quartier, elle se pose dessous et laisse la figure entiere. L'hexagone n'a
    #    pas de noeud d'accessibilite : on le situe entre deux libelles qui en
    #    ont, « Afficher le mois » au-dessus et « kcal restantes » dessous. Le
    #    quartier des fibres est en bas a droite du centre ; sa bulle ne liste que
    #    cinq aliments, sans ligne « n autres », et tient entiere en 1080x1920.
    d.wait(labels["month"])
    top = d.find(labels["month"]).bounds[3]
    bottom = d.find(labels["kcal_left"]).bounds[1]
    centre_y = (top + bottom) // 2
    d.tap_at(540 + FIBER_OFFSET[0], centre_y + FIBER_OFFSET[1], settle=1.6)
    fit_bubble(d, floor=bar_top(d, labels) - BAR_CLEARANCE)
    snap("quartier")

    # 6. La journee lue plat par plat, jusqu'au bout de la page : les plats y sont
    #    entierement lisibles, degages des boutons flottants.
    d.launch(fresh=True, settle=4)
    d.scroll_to_end()
    time.sleep(0.8)
    snap("journee")

    # 7. La recherche, hors ligne.
    d.launch(fresh=True, settle=4)
    d.tap(d.wait(labels["more_ways"]), settle=1.5)
    d.tap(labels["by_hand"], settle=2.0)
    d.tap(labels["search_field"], settle=0.8)
    d.type_text(SEARCH_PROBE[language], settle=2.0)
    # Le clavier couvre la moitie basse : un retour arriere le referme sans
    # quitter l'ecran, et les resultats reprennent la place.
    d.hide_keyboard()
    snap("recherche")
    d.back(settle=1.0)

    # **Apres chaque lancement, le premier appui attend son etiquette** : l'accueil
    # met plus ou moins longtemps a se composer, et un appui parti trop tot ne
    # trouve rien.

    # 8. Le journal de poids et sa tendance.
    d.launch(fresh=True, settle=4)
    d.tap(d.wait(labels["weight"]), settle=2.0)
    snap("poids")

    return shots


def fit_bubble(d: Driver, *, floor: int, step: int = 100, tries: int = 12) -> int:
    """Descendre juste assez pour que la bulle tienne entiere, et pas plus.

    **Mesure plutot que constante.** Un recul ecrit en dur marchait tant que la
    bulle avait cinq lignes ; un sixieme aliment fibreux la faisait deborder
    sans que rien n'echoue. Ici on descend par petits pas tant que de nouvelles
    lignes apparaissent, et on s'arrete des qu'il n'en vient plus : c'est le
    plus petit recul qui montre tout, donc celui qui ampute le moins l'hexagone.

    Il faut ce compromis parce que la Console impose du 16:9, plus court que
    n'importe quel telephone recent : sur un vrai appareil, les deux tiennent.
    """
    seen, stable = -1, 0
    for _ in range(tries):
        rows = sum(1 for node in d.tree() if BUBBLE_ROW.match(node.text.strip()))
        # **Deux lectures stables, pas une.** Un pas ne revele pas toujours une
        # ligne entiere : s'arreter au premier compte inchange laisse la bulle
        # coupee au tiers, et le tir reussit quand meme.
        stable = stable + 1 if rows == seen else 0
        if rows and stable >= 2:
            return _lift(d, rows, floor)
        seen = rows
        d.drag(step, settle=0.9)
    return seen


# Le quartier des fibres, depuis le centre de l'hexagone : en bas a droite, la ou
# son triangle est plein meme quand la journee l'a peu rempli.
FIBER_OFFSET = (80, 50)

# L'air laisse entre la derniere ligne de la bulle et le haut des boutons de la
# barre du bas : la barre deborde un peu au-dessus de ses boutons.
BAR_CLEARANCE = 48


def bar_top(d: Driver, labels: dict) -> int:
    """Le haut des boutons de la barre du bas, ou la page cesse d'etre visible.

    **Depuis la 1.0.0, une barre de saisie couvre le bas de l'accueil**, la ou
    il n'y avait que des boutons flottants. La bulle d'un quartier peut s'etendre
    dessous : ses lignes restent alors dans l'arbre d'accessibilite, donc
    comptees comme visibles, alors qu'on ne les voit pas. On cale donc la bulle
    sur cette barre, mesuree a chaque tir, et non sur le bas de l'ecran.
    """
    tops = [n.bounds[1] for n in d.tree() if n.desc in labels["bar_buttons"] or n.text in labels["bar_buttons"]]
    if not tops:
        raise NotFound("La barre du bas n'est pas a l'ecran")
    return min(tops)


def _lift(d: Driver, rows: int, floor: int) -> int:
    """Caler la derniere ligne de la bulle sur le bord donne, une fois la bulle entiere connue.

    La boucle depasse d'un pas -- il en faut un de plus pour savoir qu'il n'y a
    plus rien a reveler -- et ce pas est pris sur le haut de l'hexagone. Une
    fois toutes les lignes dans l'arbre, la plus basse donne le vrai bas de la
    bulle : on remonte la page si elle passe sous la barre, on la redescend s'il
    reste de la marge.
    """
    bottom = max(
        (node.bounds[3] for node in d.tree() if BUBBLE_ROW.match(node.text.strip())),
        default=0,
    )
    gap = floor - bottom
    if abs(gap) > 20:
        d.drag(-gap, settle=1.0)
    return rows


def settle_notification_question(d: Driver) -> None:
    """Repondre d'avance a la question des notifications.

    L'application la pose a l'ouverture tant qu'Android ne l'a pas
    tranchee. Sa boite systeme se poserait sur la premiere capture, ou volerait
    le premier appui du tir. Refusee et figee, comme le fait quelqu'un qui a deja
    repondu : un refus plutot qu'un accord, pour qu'aucun rappel ne s'affiche en
    plein tir.
    """
    permission = "android.permission.POST_NOTIFICATIONS"
    d.shell(f"pm revoke {PACKAGE} {permission}")
    d.shell(f"pm set-permission-flags {PACKAGE} {permission} user-set user-fixed")


def silence_ai_notice(d: Driver, language: str) -> None:
    """Eteindre la pastille « aucune IA configuree ».

    C'est un reglage de l'application, pas un trucage : quelqu'un sans cle voit
    cette pastille, et quelqu'un qui n'en veut pas l'eteint ici. Une fiche Play
    Store n'a pas a s'ouvrir sur un point rouge qui signale un reste a faire.
    """
    labels = LABELS[language]
    notices = {"fr": "Notifications", "en": "Notifications"}[language]
    d.launch(fresh=True, settle=4)
    d.tap(labels["settings"], settle=1.5)
    d.tap(notices, exact=True, settle=1.5)
    row = d.find("Pas d'IA" if language == "fr" else "No AI set up")
    # L'interrupteur est a droite de la ligne, hors de son propre libelle.
    d.tap_at(927, (row.bounds[1] + row.bounds[3]) // 2, settle=1.2)
    d.back(settle=0.8)
    d.back(settle=0.8)


def main() -> None:
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--language", required=True, choices=sorted(LOCALES))
    parser.add_argument("--work", required=True, type=Path, help="Dossier de travail")
    parser.add_argument("--reseed", action="store_true", help="Refaire le semis par l'import")
    options = parser.parse_args()

    language = options.language
    seed = options.work / "seed" / f"base-{language}"
    out = options.work / "shots" / language
    out.mkdir(parents=True, exist_ok=True)

    d = Driver()
    # Le soir : la journee visible porte son diner, a 19:55 (demo_data.py). Une
    # barre d'etat a midi au-dessus d'un diner deja mange se verrait.
    d.prepare_screen(clock="2030")
    d.set_language(LOCALES[language])
    settle_notification_question(d)
    dismiss_tour(d, language)

    if options.reseed:
        import_archive(d, language, f"hexavore-demo-{language}.zip")
        snapshot_data(d, seed)
    else:
        restore_data(d, seed)
    # Une seconde fois : si l'etat de la visite vit dans la base, le semis l'a
    # remis a neuf avec le reste.
    dismiss_tour(d, language)

    silence_ai_notice(d, language)
    push_analysis_photo(d)
    shots = shoot(d, language, out)
    for path in shots:
        print(f"  {path.name}  {path.stat().st_size // 1024} Ko")


if __name__ == "__main__":
    main()
