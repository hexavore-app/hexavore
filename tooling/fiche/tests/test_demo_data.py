# -*- coding: utf-8 -*-
"""L'archive de demonstration doit se relire comme une sauvegarde de l'application.

Le decodeur ignore les champs inconnus et rabat un instant illisible sur 1970 : une
faute de frappe ici ne fait echouer aucun import, elle fausse seulement les captures.
Les champs attendus sont donc lus dans `SnapshotDto.kt`, et non recopies.
"""

from __future__ import annotations

import contextlib
import gzip
import io
import json
import re
import sys
import tempfile
import unittest
import zipfile
from datetime import date, datetime
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parents[1]))

import demo_data  # noqa: E402

REPO = Path(__file__).resolve().parents[3]
DTO = REPO / "data" / "backup" / "src" / "main" / "kotlin" / "app" / "hexavore" / "data" / "backup" / "SnapshotDto.kt"
SNAPSHOT = REPO / "domain" / "src" / "main" / "kotlin" / "app" / "hexavore" / "domain" / "backup" / "Snapshot.kt"
PROGRESS = REPO / "domain" / "src" / "main" / "kotlin" / "app" / "hexavore" / "domain" / "progress"

TODAY = date(2026, 12, 11)
COUNTERS = ("kcal", "protein", "carbs", "sugars", "fat", "fiber")
SCALARS = {"String": str, "Int": int, "Long": int, "Double": (int, float), "Boolean": bool}


def dto_classes() -> dict[str, dict[str, tuple[str, bool]]]:
    """Chaque classe de `SnapshotDto.kt` : nom du champ -> (type, obligatoire)."""
    source = DTO.read_text(encoding="utf-8")
    classes = {}
    for header in re.finditer(r"data class (\w+)\(", source):
        # Jusqu'a la parenthese qui ferme : les defauts en ouvrent d'autres.
        depth, end = 1, header.end()
        while depth:
            depth += {"(": 1, ")": -1}.get(source[end], 0)
            end += 1
        body = source[header.end():end - 1]
        fields = {}
        for field, kind, default in re.findall(r"val (\w+): (\w+(?:<[^>]*>)?\??)(\s*=\s*[^,\n]+)?", body):
            nullable = kind.endswith("?")
            fields[field] = (kind.rstrip("?"), not nullable and not default)
        classes[header.group(1)] = fields
    return classes


def format_version() -> int:
    return int(re.search(r"SNAPSHOT_FORMAT_VERSION = (\d+)", SNAPSHOT.read_text(encoding="utf-8")).group(1))


class DemoArchiveTest(unittest.TestCase):
    @classmethod
    def setUpClass(cls) -> None:
        cls.classes = dto_classes()
        cls.snapshots = {language: demo_data.build(language, TODAY) for language in ("fr", "en")}

    def check(self, value: object, kind: str, where: str) -> None:
        """Verifie une valeur contre un type Kotlin du DTO, recursivement."""
        if kind.startswith("List<"):
            self.assertIsInstance(value, list, where)
            for index, item in enumerate(value):
                self.check(item, kind[5:-1], f"{where}[{index}]")
        elif kind.startswith("Map<"):
            self.assertIsInstance(value, dict, where)
        elif kind in SCALARS:
            self.assertIsInstance(value, SCALARS[kind], where)
            if kind != "Boolean":
                # En Python, True est un int : un booleen passerait pour un nombre.
                self.assertNotIsInstance(value, bool, where)
        else:
            self.check_object(value, kind, where)

    def check_object(self, value: object, kind: str, where: str) -> None:
        self.assertIn(kind, self.classes, f"{where} : classe {kind} introuvable dans SnapshotDto.kt")
        self.assertIsInstance(value, dict, where)
        fields = self.classes[kind]
        unknown = set(value) - set(fields)
        self.assertFalse(unknown, f"{where} : champs que l'import ignorerait {sorted(unknown)}")
        for field, (field_kind, required) in fields.items():
            if value.get(field) is None:
                self.assertFalse(required, f"{where}.{field} manque")
                continue
            self.check(value[field], field_kind, f"{where}.{field}")

    def test_le_journal_suit_le_format_d_import(self) -> None:
        declared = DTO.read_text(encoding="utf-8").count("data class ")
        self.assertEqual(declared, len(self.classes), "une classe de SnapshotDto.kt n'a pas ete lue")
        self.assertTrue(all(self.classes.values()), "une classe sans champ lu")
        for language, snapshot in self.snapshots.items():
            with self.subTest(language=language):
                self.check_object(snapshot, "SnapshotDto", language)
                self.assertEqual(format_version(), snapshot["formatVersion"])

    def test_dates_et_instants_se_relisent(self) -> None:
        snapshot = self.snapshots["fr"]
        for dish in snapshot["dishes"]:
            date.fromisoformat(dish["date"])
            self.assertTrue(dish["loggedAt"].endswith("Z"), dish["loggedAt"])
            datetime.fromisoformat(dish["loggedAt"].replace("Z", "+00:00"))
        for weight in snapshot["weights"]:
            date.fromisoformat(weight["date"])
        for food in snapshot["foods"]:
            for field in ("fetchedAt", "lastUsedAt"):
                datetime.fromisoformat(food[field].replace("Z", "+00:00"))

    def test_chaque_reference_designe_un_enregistrement(self) -> None:
        snapshot = self.snapshots["fr"]
        dishes = {dish["id"] for dish in snapshot["dishes"]}
        foods = {food["id"] for food in snapshot["foods"]}
        favorites = {favorite["id"] for favorite in snapshot["favorites"]}

        for entry in snapshot["entries"]:
            self.assertIn(entry["dishId"], dishes)
            self.assertIn(entry["foodId"], foods)
        for dish in snapshot["dishes"]:
            if dish["favoriteId"] is not None:
                self.assertIn(dish["favoriteId"], favorites)
        self.assertEqual(len(dishes), len(snapshot["dishes"]), "identifiants de plat en double")

    def test_chaque_ligne_vaut_ses_grammes_de_l_aliment(self) -> None:
        snapshot = self.snapshots["fr"]
        foods = {food["id"]: food for food in snapshot["foods"]}
        for entry in snapshot["entries"]:
            food = foods[entry["foodId"]]
            for counter in COUNTERS:
                if food[counter] is None:
                    continue
                expected = food[counter] * entry["grams"] / 100
                self.assertAlmostEqual(expected, entry[counter], delta=0.01, msg=f"{entry['id']} {counter}")

    def test_l_archive_porte_le_journal_en_premier_puis_les_photos(self) -> None:
        snapshot = self.snapshots["fr"]
        dish = snapshot["dishes"][0]["id"]
        with tempfile.TemporaryDirectory() as folder:
            photo = Path(folder) / "photo.jpg"
            photo.write_bytes(b"\xff\xd8\xff")
            archive = Path(folder) / "demo.zip"
            demo_data.write_archive(snapshot, archive, {dish: photo})

            with zipfile.ZipFile(archive) as zipped:
                names = zipped.namelist()
                journal = json.loads(gzip.decompress(zipped.read(names[0])))

        self.assertEqual(["hexavore.json.gz", f"photos/{dish}.jpg"], names)
        self.assertEqual(snapshot, journal)

    def test_les_compteurs_imprimes_sont_ceux_de_la_journee(self) -> None:
        snapshot = self.snapshots["fr"]
        today = {dish["id"] for dish in snapshot["dishes"] if dish["date"] == TODAY.isoformat()}
        totals = {counter: 0.0 for counter in COUNTERS}
        for entry in snapshot["entries"]:
            if entry["dishId"] in today:
                for counter in COUNTERS:
                    totals[counter] += entry[counter] or 0.0
        goal = snapshot["goals"][0]

        printed = io.StringIO()
        with contextlib.redirect_stdout(printed):
            demo_data.summarise(snapshot, TODAY)
        lines = printed.getvalue()

        self.assertTrue(today, "aucun plat ce jour-la")
        for counter in COUNTERS:
            with self.subTest(counter=counter):
                shown = re.search(rf"^\s+{counter}\s+([\d.]+) /\s+(\d+)", lines, re.M)
                self.assertIsNotNone(shown, lines)
                self.assertAlmostEqual(totals[counter], float(shown.group(1)), delta=0.05)
                self.assertEqual(round(goal[counter]), int(shown.group(2)))
        rest = re.search(r"reste\s+(-?\d+) kcal", lines)
        self.assertEqual(round(goal["kcal"] - totals["kcal"]), int(rest.group(1)))


def kotlin_const(file: Path, name: str) -> float:
    """La valeur d'une constante `const val NAME = ...` du source Kotlin."""
    found = re.search(rf"const val {name}(?:: \w+)? = ([\d.]+)L?", file.read_text(encoding="utf-8"))
    if found is None:
        raise AssertionError(f"{name} introuvable dans {file.name}")
    return float(found.group(1))


class DemoProgressTest(unittest.TestCase):
    """La progression ecrite dans l'archive, celle que l'application rangerait.

    Fausse par en dessous, l'import fait tomber des paliers et des niveaux : leurs
    celebrations masquent l'accueil pendant le tir. Fausse par au-dessus, la grille des
    trophees montre un palier que le journal ne merite pas.
    """

    def test_les_regles_recopiees_sont_celles_de_l_application(self) -> None:
        level = PROGRESS / "Level.kt"
        streaks = PROGRESS / "Streaks.kt"
        perfect = PROGRESS / "PerfectDay.kt"
        badge = PROGRESS / "Badge.kt"
        pairs = {
            "PER_DISH": (level, demo_data.POINTS_PER_DISH),
            "DISHES_PER_DAY": (level, demo_data.POINTS_DISHES_PER_DAY),
            "PER_LOGGED_DAY": (level, demo_data.POINTS_PER_LOGGED_DAY),
            "PER_PERFECT_DAY": (level, demo_data.POINTS_PER_PERFECT_DAY),
            "EARNED_EVERY": (streaks, demo_data.JOKER_EARNED_EVERY),
            "MAX_HELD": (streaks, demo_data.JOKER_MAX_HELD),
            "WIDE": (perfect, demo_data.TOLERANCE_UNDER),
            "TIGHT": (perfect, demo_data.TOLERANCE_OVER),
            "DISCOVERY_REWARD": (badge, demo_data.REWARD["DISCOVERY"]),
            "STREAK_REWARD_PER_DAY": (badge, demo_data.REWARD["STREAK_PER_DAY"]),
            "VOLUME_REWARD_PER_DISH": (badge, demo_data.REWARD["VOLUME_PER_DISH"]),
            "PERFECT_REWARD_PER_DAY": (badge, demo_data.REWARD["PERFECT_PER_DAY"]),
        }
        for name, (file, copied) in pairs.items():
            with self.subTest(constant=name):
                self.assertEqual(kotlin_const(file, name), copied)

        source = badge.read_text(encoding="utf-8")
        declared = re.findall(r"^\s+([A-Z_0-9]+)\(Family\.(\w+), threshold = (\d+)\)", source, re.M)
        self.assertEqual([(n, f, int(t)) for n, f, t in declared], demo_data.BADGES)

    def test_la_serie_casse_sans_joker_et_tient_avec(self) -> None:
        today = date(2026, 3, 20)
        week = {today - demo_data.timedelta(days=n) for n in range(1, 8)}
        # Sept jours notes donnent un joker : un trou juste avant aujourd'hui gele.
        days, frozen = demo_data.logging_run(week - {today - demo_data.timedelta(days=1)}
                                             | {today - demo_data.timedelta(days=n) for n in range(8, 10)}, today)
        self.assertEqual((days, frozen), (8, {today - demo_data.timedelta(days=1)}))
        # Un trou sans joker : la serie repart de zero, puis remonte.
        days, frozen = demo_data.logging_run({today - demo_data.timedelta(days=n) for n in (1, 2, 4, 5)}, today)
        self.assertEqual((days, frozen), (2, set()))

    def test_la_fourchette_perdre_est_large_en_dessous_et_serree_au_dessus(self) -> None:
        goal = {"kcal": 2000.0, "protein": 100.0}
        self.assertTrue(demo_data.is_perfect({"kcal": 1500.0, "protein": 100.0}, goal))
        self.assertFalse(demo_data.is_perfect({"kcal": 1499.0, "protein": 100.0}, goal))
        self.assertTrue(demo_data.is_perfect({"kcal": 2200.0, "protein": 110.0}, goal))
        self.assertFalse(demo_data.is_perfect({"kcal": 2201.0, "protein": 100.0}, goal))
        self.assertFalse(demo_data.is_perfect({"kcal": 2000.0, "protein": 100.0}, None))

    def test_l_archive_porte_chaque_palier_atteint_et_les_points_qui_vont_avec(self) -> None:
        for language in ("fr", "en"):
            with self.subTest(language=language):
                snapshot = demo_data.build(language, TODAY)
                progress = snapshot["progress"]
                badges = progress["badges"]
                # La semaine doree de la capture 3, une serie de sept semaines, trois decouvertes.
                self.assertEqual(demo_data.GOLDEN_DAYS, progress["bestPerfectStreak"])
                self.assertEqual(demo_data.HISTORY_DAYS + 1, progress["bestStreak"])
                for name in ("STREAK_30", "DISHES_100", "PERFECT_3", "FIRST_SCAN", "FIRST_PHOTO", "FIRST_TEXT"):
                    self.assertIn(name, badges)
                for name in ("STREAK_100", "DISHES_500", "PERFECT_7"):
                    self.assertNotIn(name, badges)
                for name, on in badges.items():
                    self.assertLessEqual(date.fromisoformat(on), TODAY, name)
                self.assertGreater(progress["points"], 0)


if __name__ == "__main__":
    unittest.main()
