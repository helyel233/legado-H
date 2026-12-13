#!/usr/bin/env python3
"""Kotlin source file line-count ratchet gate.

Prevents oversized Kotlin files (> max_lines) from growing further and blocks
new files from exceeding max_lines without explicit baseline registration.

Usage:
  python3 tools/check_file_size.py [--root PATH] [--scan-dir DIR]
                                   [--max-lines N] [--baseline PATH]
  python3 tools/check_file_size.py --write-baseline [...]
  python3 tools/check_file_size.py --update [...]
"""

from __future__ import annotations

import argparse
import json
import sys
from pathlib import Path

DEFAULT_SCAN_DIR = "app/src/main/java"
DEFAULT_BASELINE = "tools/file_size_baseline.json"
DEFAULT_MAX_LINES = 1200


def count_lines(path: Path) -> int:
    return len(path.read_text(encoding="utf-8").splitlines())


def scan_kotlin_files(root: Path, scan_dir: Path) -> list[tuple[str, Path]]:
    items = [
        (path.relative_to(root).as_posix(), path)
        for path in scan_dir.rglob("*.kt")
    ]
    items.sort(key=lambda item: item[0])
    return items


def write_baseline_json(baseline_path: Path, max_lines: int, files: dict[str, int]) -> None:
    payload = {
        "max_lines": max_lines,
        "files": dict(sorted(files.items())),
    }
    baseline_path.parent.mkdir(parents=True, exist_ok=True)
    baseline_path.write_text(
        json.dumps(payload, indent=2, ensure_ascii=False) + "\n",
        encoding="utf-8",
    )


def build_parser() -> argparse.ArgumentParser:
    default_root = str(Path(__file__).resolve().parent.parent)
    parser = argparse.ArgumentParser(description="Kotlin file size ratchet gate")
    parser.add_argument("--root", default=default_root, help="Repository root directory")
    parser.add_argument("--scan-dir", default=DEFAULT_SCAN_DIR, help="Directory to scan relative to --root")
    parser.add_argument(
        "--max-lines",
        type=int,
        default=None,
        help="Max allowed lines for unregistered files (defaults to baseline max_lines or 1200)",
    )
    parser.add_argument("--baseline", default=DEFAULT_BASELINE, help="Baseline JSON path")
    mode = parser.add_mutually_exclusive_group()
    mode.add_argument("--write-baseline", action="store_true", help="Write baseline JSON from files > max-lines")
    mode.add_argument("--update", action="store_true", help="Update existing baseline entries and add new > max-lines files")
    return parser


def main() -> int:
    args = build_parser().parse_args()
    root = Path(args.root).resolve()
    scan_dir = (root / args.scan_dir).resolve()
    baseline_path = root / args.baseline

    if not scan_dir.is_dir():
        print(f"[FATAL] Scan directory not found: {scan_dir}", file=sys.stderr)
        return 1

    kt_files = scan_kotlin_files(root, scan_dir)
    scanned_counts = {rel: count_lines(path) for rel, path in kt_files}

    if args.write_baseline or (args.update and not baseline_path.is_file()):
        max_lines = args.max_lines if args.max_lines is not None else DEFAULT_MAX_LINES
        files = {rel: count for rel, count in scanned_counts.items() if count > max_lines}
        write_baseline_json(baseline_path, max_lines, files)
        print(
            f"[BASELINE] Wrote {len(files)} file(s) (> {max_lines} lines) "
            f"to {baseline_path} (scanned {len(scanned_counts)} files)."
        )
        return 0

    if args.update:
        data = json.loads(baseline_path.read_text(encoding="utf-8"))
        max_lines = args.max_lines if args.max_lines is not None else data.get("max_lines", DEFAULT_MAX_LINES)
        old_files: dict[str, int] = data.get("files", {})
        new_files: dict[str, int] = {}
        for rel in old_files:
            if rel in scanned_counts:
                actual = scanned_counts[rel]
            elif (root / rel).is_file():
                actual = count_lines(root / rel)
            else:
                continue
            if actual > max_lines:
                new_files[rel] = actual
        for rel, actual in scanned_counts.items():
            if actual > max_lines:
                new_files[rel] = actual
        write_baseline_json(baseline_path, max_lines, new_files)
        print(
            f"[UPDATE] Updated baseline with {len(new_files)} file(s) "
            f"in {baseline_path} (scanned {len(scanned_counts)} files)."
        )
        return 0

    if not baseline_path.is_file():
        print(f"[FATAL] Baseline file not found: {baseline_path}", file=sys.stderr)
        return 1

    data = json.loads(baseline_path.read_text(encoding="utf-8"))
    max_lines = args.max_lines if args.max_lines is not None else data.get("max_lines", DEFAULT_MAX_LINES)
    baseline_files: dict[str, int] = data.get("files", {})
    violations: list[str] = []

    for rel, baseline_count in sorted(baseline_files.items()):
        if rel in scanned_counts:
            actual = scanned_counts[rel]
        elif (root / rel).is_file():
            actual = count_lines(root / rel)
        else:
            continue
        if actual > baseline_count:
            delta = actual - baseline_count
            violations.append(f"{rel} {actual} > {baseline_count} (+{delta})")

    for rel, actual in scanned_counts.items():
        if rel not in baseline_files and actual > max_lines:
            delta = actual - max_lines
            violations.append(f"{rel} {actual} > {max_lines} (unregistered, +{delta})")

    if violations:
        for line in violations:
            print(line)
        print(
            f"[FAIL] {len(violations)} file size violation(s) "
            f"(checked {len(scanned_counts)} files, baselined {len(baseline_files)} files, max_lines={max_lines})."
        )
        return 1

    print(
        f"[PASS] Checked {len(scanned_counts)} files, {len(baseline_files)} baselined "
        f"(max_lines={max_lines}), 0 violations."
    )
    return 0


if __name__ == "__main__":
    sys.exit(main())
