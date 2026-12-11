# -*- coding: utf-8 -*-
"""La base minimale doit s'ouvrir sous Room : meme schema, meme empreinte.

Une migration qui ajoute une colonne NOT NULL fait echouer `build` ici, en CI,
plutot qu'au milieu d'un tir de captures.
"""

from __future__ import annotations

import sqlite3
import sys
import tempfile
import unittest
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parents[1]))

import bootstrap_db  # noqa: E402


class BootstrapDbTest(unittest.TestCase):
    @classmethod
    def setUpClass(cls) -> None:
        cls.schema = bootstrap_db.latest_schema()
        cls.folder = tempfile.TemporaryDirectory()
        path = Path(cls.folder.name) / "hexavore.db"
        bootstrap_db.build(path)
        cls.db = sqlite3.connect(path)

    @classmethod
    def tearDownClass(cls) -> None:
        cls.db.close()
        cls.folder.cleanup()

    def test_version_et_empreinte_sont_celles_du_dernier_schema(self) -> None:
        version = self.db.execute("PRAGMA user_version").fetchone()[0]
        identity = self.db.execute("SELECT identity_hash FROM room_master_table WHERE id = 42").fetchone()[0]

        self.assertEqual(self.schema["version"], version)
        self.assertEqual(self.schema["identityHash"], identity)

    def test_chaque_table_a_les_colonnes_du_schema(self) -> None:
        for entity in self.schema["entities"]:
            with self.subTest(table=entity["tableName"]):
                columns = {row[1] for row in self.db.execute(f"PRAGMA table_info(`{entity['tableName']}`)")}
                self.assertEqual({field["columnName"] for field in entity["fields"]}, columns)

    def test_un_profil_et_un_objectif_qui_court(self) -> None:
        profiles = self.db.execute("SELECT id FROM profile").fetchall()
        goals = self.db.execute("SELECT active_key, ended_at FROM goal").fetchall()

        self.assertEqual([(bootstrap_db.SINGLETON,)], profiles)
        self.assertEqual([(bootstrap_db.ACTIVE, None)], goals)

    def test_la_base_est_integre(self) -> None:
        self.assertEqual("ok", self.db.execute("PRAGMA integrity_check").fetchone()[0])
        self.assertEqual([], self.db.execute("PRAGMA foreign_key_check").fetchall())


if __name__ == "__main__":
    unittest.main()
