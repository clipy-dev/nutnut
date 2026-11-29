#!/usr/bin/env python3
"""Unit tests for scripts/version_bump.py. No Android SDK required."""

from __future__ import annotations

import json
import os
import subprocess
import sys
import tempfile
import unittest
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parent))

import version_bump


SAMPLE = """
val nutnutVersion = "0.1.0"
val nutnutVersionCode = 1
archivesName.set("nutnut-$nutnutVersion")
"""


class VersionBumpTest(unittest.TestCase):
    def test_patch_minor_and_major(self) -> None:
        self.assertEqual(version_bump.bump((0, 1, 0), "patch"), (0, 1, 1))
        self.assertEqual(version_bump.bump((0, 1, 9), "minor"), (0, 2, 0))
        self.assertEqual(version_bump.bump((1, 4, 2), "major"), (2, 0, 0))

    def test_classify_conventional_commits(self) -> None:
        self.assertEqual(version_bump.classify("fix: typo"), "patch")
        self.assertEqual(version_bump.classify("chore: notes"), "patch")
        self.assertEqual(version_bump.classify(""), "patch")
        self.assertEqual(version_bump.classify("feat: add folder"), "minor")
        self.assertEqual(version_bump.classify("feat(ui): list files"), "minor")
        self.assertEqual(version_bump.classify("feat!: drop shell"), "major")
        self.assertEqual(
            version_bump.classify("fix: crash\n\nBREAKING CHANGE: rename package"),
            "major",
        )
        self.assertEqual(
            version_bump.classify("feat: one\x1efix!: two"),
            "major",
        )

    def test_payload_messages(self) -> None:
        raw = json.dumps(
            [
                {"message": "feat: providers"},
                {"message": "fix: path"},
            ]
        )
        self.assertEqual(version_bump.classify(version_bump.messages_from_payload(raw)), "minor")
        self.assertEqual(version_bump.classify(version_bump.decode_text(json.dumps("feat!: drop"))), "major")
        self.assertEqual(version_bump.messages_from_payload("null"), "")

    def test_rewrite_keeps_other_lines(self) -> None:
        with tempfile.TemporaryDirectory() as tmp:
            path = Path(tmp) / "app" / "build.gradle.kts"
            path.parent.mkdir()
            path.write_text(SAMPLE, encoding="utf-8")
            version = version_bump.apply_to_file(path, "fix: test")
            self.assertEqual(version, "0.1.1")
            text = path.read_text(encoding="utf-8")
            self.assertIn('val nutnutVersion = "0.1.1"', text)
            self.assertIn("val nutnutVersionCode = 2", text)
            self.assertIn('archivesName.set("nutnut-$nutnutVersion")', text)

    def test_cli_accepts_from_env_after_subcommand(self) -> None:
        with tempfile.TemporaryDirectory() as tmp:
            gradle = Path(tmp) / "build.gradle.kts"
            gradle.write_text(SAMPLE, encoding="utf-8")
            env = os.environ.copy()
            env["COMMITS_JSON"] = "[]"
            env["HEAD_MESSAGE"] = json.dumps("fix: cli")
            script = Path(__file__).resolve().parent / "version_bump.py"
            result = subprocess.run(
                [sys.executable, str(script), "apply", "--from-env", "--gradle", str(gradle)],
                check=True,
                capture_output=True,
                text=True,
                env=env,
            )
            self.assertEqual(result.stdout.strip(), "0.1.1")


if __name__ == "__main__":
    unittest.main()
