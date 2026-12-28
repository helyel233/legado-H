#!/usr/bin/env python3
"""Static performance hotspot gate (zero third-party dependencies).

Rules:
- REMEMBER_APP_DB: scans app/src/main/java/io/legado/app/ui/**/*.kt for
  `remember(...) { ... appDb.* }` synchronous database access during composition.
- REMEMBER_SYNC_HEAVY_IO: scans app/src/main/java/io/legado/app/ui/**/*.kt for
  `remember(...) { ... }` calling synchronous blur or file-stream probing
  (`ImageTypeUtils.isAnimatedImage(`, `stackBlurSoftware(`, `buildContentGlassBackdrop(`,
  `MainThemeBackgroundState.from(`).
- UI_SYNC_COVER_THUMB_EXISTING: scans app/src/main/java/io/legado/app/ui/**/*.kt for
  synchronous `CoverThumbnailCache.existing(` calls (use `existingOnIo` / `peekExisting`).
- RAW_SIMPLE_DATE_FORMAT: scans app/src/main/java/io/legado/app/**/*.kt for
  direct `SimpleDateFormat(` instantiation outside DateFormatPool.kt and frozen files.

Exemption: `// perf-token-ignore: <reason>` on the same or immediately preceding line.

Usage:
  python3 tools/check_ui_perf_hotspots.py [--root PATH] [--strict | --report-only]
"""

from __future__ import annotations

import argparse
import re
import sys
from pathlib import Path

RAW_SDF_WHITELIST_SUFFIXES = (
    "utils/DateFormatPool.kt",
    "help/storage/Restore.kt",
    "ui/widget/dialog/BottomWebViewDialog.kt",
    "model/ReadBook.kt",
    "ui/book/read/ReadBookActivity.kt",
    "ui/book/read/epub/EpubDirectWebLayer.kt",
    "ui/book/read/page/provider/TextChapterLayout.kt",
)

IGNORE_MARKER_RE = re.compile(r"perf-token-ignore(?::|\b)")
RAW_SDF_RE = re.compile(r"\bSimpleDateFormat\s*\(")
REMEMBER_START_RE = re.compile(r"\bremember\b")
APP_DB_RE = re.compile(r"\bappDb\.")
REMEMBER_HEAVY_IO_RE = re.compile(
    r"\b(?:ImageTypeUtils\.isAnimatedImage|stackBlurSoftware|buildContentGlassBackdrop|MainThemeBackgroundState\.from)\s*\("
)
UI_SYNC_COVER_THUMB_RE = re.compile(r"\bCoverThumbnailCache\.existing\s*\(")
FROZEN_UI_SUFFIXES = (
    "ui/widget/dialog/BottomWebViewDialog.kt",
    "ui/book/read/ReadBookActivity.kt",
    "ui/book/read/epub/EpubDirectWebLayer.kt",
    "ui/book/read/page/provider/TextChapterLayout.kt",
)


def strip_comments_and_strings_preserve_lines(text: str) -> list[str]:
    """Strip comments and string contents while keeping Kotlin ${...} expressions and 1:1 line count."""
    out: list[str] = []
    i = 0
    n = len(text)
    in_block_comment = False
    # Stack of (mode, brace_depth) for nested string templates: mode is '"' or '"""'.
    template_stack: list[tuple[str, int]] = []
    in_string: str | None = None

    while i < n:
        ch = text[i]
        nxt = text[i : i + 2]
        if in_block_comment:
            if nxt == "*/":
                out.append("  ")
                i += 2
                in_block_comment = False
            elif ch == "\n":
                out.append("\n")
                i += 1
            else:
                out.append(" ")
                i += 1
            continue

        if in_string is not None:
            if in_string == '"' and ch == "\\" and i + 1 < n:
                out.append("  ")
                i += 2
            elif nxt == "${":
                template_stack.append((in_string, 0))
                in_string = None
                out.append("  ")
                i += 2
            elif in_string == '"""' and text[i : i + 3] == '"""':
                out.append("   ")
                i += 3
                in_string = None
            elif in_string == '"' and ch == '"':
                out.append(" ")
                i += 1
                in_string = None
            elif ch == "\n":
                out.append("\n")
                i += 1
            else:
                out.append(" ")
                i += 1
            continue

        if nxt == "/*":
            out.append("  ")
            i += 2
            in_block_comment = True
        elif nxt == "//":
            while i < n and text[i] != "\n":
                out.append(" ")
                i += 1
        elif text[i : i + 3] == '"""':
            out.append("   ")
            i += 3
            in_string = '"""'
        elif ch == '"':
            out.append(" ")
            i += 1
            in_string = '"'
        elif ch == "'":
            # Skip char literal
            out.append(" ")
            i += 1
            if i < n and text[i] == "\\" and i + 1 < n:
                out.append("  ")
                i += 2
            elif i < n and text[i] != "\n":
                out.append(" ")
                i += 1
            if i < n and text[i] == "'":
                out.append(" ")
                i += 1
        elif template_stack and ch == "{":
            mode, depth = template_stack[-1]
            template_stack[-1] = (mode, depth + 1)
            out.append(ch)
            i += 1
        elif template_stack and ch == "}":
            mode, depth = template_stack[-1]
            if depth == 0:
                template_stack.pop()
                in_string = mode
                out.append(" ")
            else:
                template_stack[-1] = (mode, depth - 1)
                out.append(ch)
            i += 1
        else:
            out.append(ch)
            i += 1

    return "".join(out).split("\n")


def is_ignored(raw_lines: list[str], line_idx: int) -> bool:
    if IGNORE_MARKER_RE.search(raw_lines[line_idx]):
        return True
    if line_idx > 0 and IGNORE_MARKER_RE.search(raw_lines[line_idx - 1]):
        return True
    return False


def find_remember_pattern_hits(
    clean_lines: list[str],
    raw_lines: list[str],
    target_re: re.Pattern[str],
) -> list[tuple[int, str]]:
    """Find `remember(...) { ... <target_re> ... }` blocks with brace-depth tracking."""
    code = "\n".join(clean_lines)
    # Build line start offsets
    offsets = [0]
    for line in clean_lines:
        offsets.append(offsets[-1] + len(line) + 1)

    def line_of(pos: int) -> int:
        lo, hi = 0, len(offsets) - 2
        while lo < hi:
            mid = (lo + hi + 1) // 2
            if offsets[mid] <= pos:
                lo = mid
            else:
                hi = mid - 1
        return lo

    hits: list[tuple[int, str]] = []
    n = len(code)
    for m in REMEMBER_START_RE.finditer(code):
        pos = m.end()
        # Skip whitespace / optional type args <...>
        while pos < n and code[pos].isspace():
            pos += 1
        if pos < n and code[pos] == "<":
            depth = 1
            pos += 1
            while pos < n and depth > 0:
                if code[pos] == "<":
                    depth += 1
                elif code[pos] == ">":
                    depth -= 1
                pos += 1
            while pos < n and code[pos].isspace():
                pos += 1
        # Optional argument list (...)
        if pos < n and code[pos] == "(":
            depth = 1
            pos += 1
            while pos < n and depth > 0:
                if code[pos] == "(":
                    depth += 1
                elif code[pos] == ")":
                    depth -= 1
                pos += 1
            while pos < n and code[pos].isspace():
                pos += 1
        # Must be followed by lambda body `{`
        if pos >= n or code[pos] != "{":
            continue
        body_start = pos + 1
        depth = 1
        pos = body_start
        while pos < n and depth > 0:
            if code[pos] == "{":
                depth += 1
            elif code[pos] == "}":
                depth -= 1
            pos += 1
        body = code[body_start : pos - 1] if depth == 0 else code[body_start:]
        target_match = target_re.search(body)
        if not target_match:
            continue
        match_line = line_of(body_start + target_match.start())
        rem_line = line_of(m.start())
        if is_ignored(raw_lines, rem_line) or is_ignored(raw_lines, match_line):
            continue
        hits.append((rem_line + 1, raw_lines[rem_line].strip()))
    return hits


def find_remember_app_db_hits(clean_lines: list[str], raw_lines: list[str]) -> list[tuple[int, str]]:
    return find_remember_pattern_hits(clean_lines, raw_lines, APP_DB_RE)


def find_remember_heavy_io_hits(clean_lines: list[str], raw_lines: list[str]) -> list[tuple[int, str]]:
    return find_remember_pattern_hits(clean_lines, raw_lines, REMEMBER_HEAVY_IO_RE)


def scan_repo(root: Path) -> tuple[list[tuple[str, str, int, str]], int]:
    app_pkg = root / "app/src/main/java/io/legado/app"
    if not app_pkg.is_dir():
        return [], 0
    ui_pkg = app_pkg / "ui"
    findings: list[tuple[str, str, int, str]] = []
    files_scanned = 0
    for path in sorted(app_pkg.rglob("*.kt")):
        rel = path.relative_to(root).as_posix()
        files_scanned += 1
        try:
            raw_text = path.read_text(encoding="utf-8")
        except OSError:
            continue
        raw_lines = raw_text.splitlines()
        clean_lines = strip_comments_and_strings_preserve_lines(raw_text)
        # Rule 1 & 3 & 4 (inside ui/)
        if ui_pkg in path.parents:
            for line_no, snippet in find_remember_app_db_hits(clean_lines, raw_lines):
                findings.append(("REMEMBER_APP_DB", rel, line_no, snippet))
            if not any(rel.endswith(suffix) for suffix in FROZEN_UI_SUFFIXES):
                for line_no, snippet in find_remember_heavy_io_hits(clean_lines, raw_lines):
                    findings.append(("REMEMBER_SYNC_HEAVY_IO", rel, line_no, snippet))
                for idx, clean in enumerate(clean_lines):
                    if UI_SYNC_COVER_THUMB_RE.search(clean) and not is_ignored(raw_lines, idx):
                        findings.append(("UI_SYNC_COVER_THUMB_EXISTING", rel, idx + 1, raw_lines[idx].strip()))
        # Rule 2: RAW_SIMPLE_DATE_FORMAT (entire app/)
        if not any(rel.endswith(suffix) for suffix in RAW_SDF_WHITELIST_SUFFIXES):
            for idx, clean in enumerate(clean_lines):
                if RAW_SDF_RE.search(clean) and not is_ignored(raw_lines, idx):
                    findings.append(("RAW_SIMPLE_DATE_FORMAT", rel, idx + 1, raw_lines[idx].strip()))
    return findings, files_scanned


def main() -> int:
    parser = argparse.ArgumentParser(description="Check UI/core performance hotspots.")
    parser.add_argument("--root", type=Path, default=Path(__file__).resolve().parent.parent)
    parser.add_argument("--strict", action="store_true", help="Exit 1 on any violation.")
    parser.add_argument("--report-only", action="store_true", help="Always exit 0.")
    args = parser.parse_args()

    findings, files_scanned = scan_repo(args.root)
    remember_count = sum(1 for rule, *_ in findings if rule == "REMEMBER_APP_DB")
    heavy_io_count = sum(1 for rule, *_ in findings if rule == "REMEMBER_SYNC_HEAVY_IO")
    thumb_sync_count = sum(1 for rule, *_ in findings if rule == "UI_SYNC_COVER_THUMB_EXISTING")
    sdf_count = sum(1 for rule, *_ in findings if rule == "RAW_SIMPLE_DATE_FORMAT")

    for rule, rel, line_no, snippet in findings:
        print(f"[{rule}] {rel}:{line_no}: {snippet}")

    print(
        f"check_ui_perf_hotspots: {files_scanned} files scanned, "
        f"{len(findings)} violation(s) (REMEMBER_APP_DB={remember_count}, "
        f"REMEMBER_SYNC_HEAVY_IO={heavy_io_count}, "
        f"UI_SYNC_COVER_THUMB_EXISTING={thumb_sync_count}, "
        f"RAW_SIMPLE_DATE_FORMAT={sdf_count})"
    )

    if args.report_only:
        return 0
    if args.strict and findings:
        return 1
    return 1 if findings else 0


if __name__ == "__main__":
    sys.exit(main())
