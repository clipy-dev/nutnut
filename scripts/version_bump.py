#!/usr/bin/env python3
"""Read and bump nutnutVersion / nutnutVersionCode in app/build.gradle.kts.

Release kind follows conventional commits:
  major — a subject with ! or a BREAKING CHANGE footer
  minor — feat
  patch — anything else, including commits that are not conventional
"""

from __future__ import annotations

import argparse
import json
import os
import re
import sys
from pathlib import Path

GRADLE = Path("app/build.gradle.kts")
VERSION_RE = re.compile(r'val nutnutVersion = "(\d+)\.(\d+)\.(\d+)"')
CODE_RE = re.compile(r"val nutnutVersionCode = (\d+)")
SUBJECT_RE = re.compile(r"^(?P<type>[a-zA-Z]+)(?:\([^)]*\))?(?P<breaking>!)?:")


def parse_version(text: str) -> tuple[tuple[int, int, int], int]:
    version = VERSION_RE.search(text)
    code = CODE_RE.search(text)
    if version is None or code is None:
        raise SystemExit("nutnutVersion or nutnutVersionCode was not found")
    parsed = (int(version.group(1)), int(version.group(2)), int(version.group(3)))
    return parsed, int(code.group(1))


def format_version(version: tuple[int, int, int]) -> str:
    return f"{version[0]}.{version[1]}.{version[2]}"


def bump(version: tuple[int, int, int], kind: str) -> tuple[int, int, int]:
    major, minor, patch = version
    if kind == "major":
        return (major + 1, 0, 0)
    if kind == "minor":
        return (major, minor + 1, 0)
    if kind == "patch":
        return (major, minor, patch + 1)
    raise SystemExit(f"unknown bump kind: {kind}")


def classify(messages: str) -> str:
    kind = "patch"
    for message in messages.split("\x1e"):
        lines = [line.strip() for line in message.splitlines() if line.strip()]
        if not lines:
            continue
        subject = SUBJECT_RE.match(lines[0])
        breaking = any(line.startswith("BREAKING CHANGE") for line in lines)
        if subject and subject.group("breaking"):
            breaking = True
        if breaking:
            return "major"
        if subject and subject.group("type") == "feat":
            kind = "minor"
    return kind


def decode_text(raw: str) -> str:
    stripped = raw.strip()
    if not stripped:
        return ""
    if stripped[0] in "\"[{":
        try:
            loaded = json.loads(stripped)
        except json.JSONDecodeError:
            return raw
        if loaded is None:
            return ""
        if isinstance(loaded, str):
            return loaded
    return raw


def messages_from_payload(raw: str) -> str:
    stripped = raw.strip()
    if not stripped:
        return ""
    try:
        data = json.loads(stripped)
    except json.JSONDecodeError:
        return raw
    if data is None:
        return ""
    parts: list[str] = []
    if isinstance(data, list):
        for item in data:
            if isinstance(item, str):
                parts.append(item)
            elif isinstance(item, dict):
                parts.append(str(item.get("message", "")))
    elif isinstance(data, str):
        parts.append(data)
    return "\x1e".join(part for part in parts if part)


def rewrite(text: str, version: tuple[int, int, int], code: int) -> str:
    replaced, version_count = VERSION_RE.subn(
        f'val nutnutVersion = "{format_version(version)}"',
        text,
        count=1,
    )
    replaced, code_count = CODE_RE.subn(
        f"val nutnutVersionCode = {code}",
        replaced,
        count=1,
    )
    if version_count != 1 or code_count != 1:
        raise SystemExit("failed to rewrite version fields")
    return replaced


def apply_to_file(path: Path, messages: str) -> str:
    text = path.read_text(encoding="utf-8")
    version, code = parse_version(text)
    kind = classify(messages)
    updated = bump(version, kind)
    path.write_text(rewrite(text, updated, code + 1), encoding="utf-8")
    return format_version(updated)


def _add_common(parser: argparse.ArgumentParser) -> None:
    parser.add_argument("--gradle", type=Path, default=GRADLE)
    parser.add_argument("--commits-json", default="")
    parser.add_argument("--head-message", default="")
    parser.add_argument("--from-env", action="store_true")


def main(argv: list[str] | None = None) -> None:
    parser = argparse.ArgumentParser()
    sub = parser.add_subparsers(dest="command", required=True)
    for name in ("apply", "classify"):
        _add_common(sub.add_parser(name))
    args = parser.parse_args(sys.argv[1:] if argv is None else argv)
    commits_json = os.environ.get("COMMITS_JSON", "") if args.from_env else args.commits_json
    head_message = os.environ.get("HEAD_MESSAGE", "") if args.from_env else args.head_message
    messages = "\x1e".join(
        part
        for part in (messages_from_payload(commits_json), decode_text(head_message))
        if part
    )
    if args.command == "classify":
        print(classify(messages))
        return
    print(apply_to_file(args.gradle, messages))


if __name__ == "__main__":
    main()
