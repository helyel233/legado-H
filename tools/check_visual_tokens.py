#!/usr/bin/env python3
"""统一视觉 Token 漂移棘轮门禁（零依赖）。

覆盖 3 类视觉漂移规则（范围：app/src/main/java/io/legado/app/ui/**/*.kt，含 ui/widget/compose/）：
- HARDCODED_COLOR: 拦截 Color(0x...) 与 0xXXXXXXXX.toInt()（5 个色板/调色盘/预览画布文件内建白名单）
- HARDCODED_RADIUS: 拦截 RoundedCornerShape(N.dp) 且 N >= 6.0（含 999.dp 提示改用 CircleShape）
- HARDCODED_FONT_SIZE: 拦截 fontSize = N.sp（仅 AppUiTokens.kt 排版真源定义自身豁免）

用法：
  python3 tools/check_visual_tokens.py [--root PATH] [--report-only | --baseline PATH | --write-baseline [PATH] | --strict]
"""

from __future__ import annotations

import argparse
import json
import re
import sys
from collections import Counter
from pathlib import Path

DEFAULT_BASELINE_REL = "tools/visual_token_baseline.json"

# 仅豁免 HARDCODED_COLOR（仍受 HARDCODED_FONT_SIZE / HARDCODED_RADIUS 约束）
COLOR_WHITELIST_SUFFIXES = (
    "ui/config/ColorPaletteHelper.kt",
    "ui/main/GlassMaterialPreset.kt",
    "ui/config/ComposeColorPickerDialog.kt",
    "ui/config/ArtFontPreviewComponents.kt",
    "ui/config/ArtWallpaperPreviewComponents.kt",
)

# 仅豁免 HARDCODED_FONT_SIZE（AppTypography 唯一真源定义所在）
FONT_SIZE_WHITELIST_SUFFIXES = (
    "ui/widget/compose/AppUiTokens.kt",
)

COLOR_COMPOSE_RE = re.compile(r"\bColor\s*\(\s*0[xX][0-9a-fA-F]{6,8}[uUlL]?\s*\)")
COLOR_HEX_INT_RE = re.compile(r"(?<![A-Za-z0-9_])0[xX][0-9a-fA-F]{8}[uUlL]?\.toInt\s*\(\s*\)")
RADIUS_DP_RE = re.compile(r"\bRoundedCornerShape\s*\(\s*(\d+(?:\.\d+)?)\.dp\s*\)")
FONT_SIZE_SP_RE = re.compile(r"\bfontSize(?:\s*:\s*TextUnit)?\s*=.*\b\d+(?:\.\d+)?\.sp\b")
FONT_SIZE_MULTILINE_START_RE = re.compile(r"\bfontSize(?:\s*:\s*TextUnit)?\s*=\s*(?:when\b|if\b|\(|$)")
SP_LITERAL_RE = re.compile(r"\b\d+(?:\.\d+)?\.sp\b")
IGNORE_MARKER_RE = re.compile(r"visual-token-ignore(?::|\b)")

# 纯位掩码（如 and 0x00FFFFFF.toInt() / or 0xFF000000.toInt()）不属硬编码业务色
BITMASK_OP_PREFIX_RE = re.compile(r"\b(?:and|or|xor)\s+$")


def strip_comments_and_strings_preserve_lines(text: str) -> list[str]:
    """Strip /* ... */, // ..., and string literals while keeping 1:1 line count."""
    out: list[str] = []
    i = 0
    n = len(text)
    in_block_comment = False
    in_string = False
    in_triple_string = False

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

        if in_triple_string:
            if text[i : i + 3] == '"""':
                out.append("   ")
                i += 3
                in_triple_string = False
            elif ch == "\n":
                out.append("\n")
                i += 1
            else:
                out.append(" ")
                i += 1
            continue

        if in_string:
            if ch == "\\" and i + 1 < n:
                out.append("  ")
                i += 2
                continue
            if ch == '"':
                out.append(" ")
                i += 1
                in_string = False
            elif ch == "\n":
                out.append("\n")
                i += 1
                in_string = False
            else:
                out.append(" ")
                i += 1
            continue

        if text[i : i + 3] == '"""':
            out.append("   ")
            i += 3
            in_triple_string = True
            continue
        if ch == '"':
            out.append(" ")
            i += 1
            in_string = True
            continue
        if nxt == "/*":
            out.append("  ")
            i += 2
            in_block_comment = True
            continue
        if nxt == "//":
            while i < n and text[i] != "\n":
                out.append(" ")
                i += 1
            continue

        out.append(ch)
        i += 1

    return "".join(out).splitlines()


def has_ignore_marker(raw_lines: list[str], line_no: int) -> bool:
    """Check same line or immediately preceding line for `visual-token-ignore`."""
    idx = line_no - 1
    start = max(0, idx - 1)
    end = min(len(raw_lines), idx + 1)
    return any(IGNORE_MARKER_RE.search(raw_lines[i]) for i in range(start, end))


def scan_file(path: Path, rel: Path) -> tuple[list[tuple[int, str, str, str]], int]:
    findings: list[tuple[int, str, str, str]] = []
    ignored = 0
    try:
        raw_text = path.read_text(encoding="utf-8")
    except (UnicodeDecodeError, OSError):
        return findings, ignored

    raw_lines = raw_text.splitlines()
    clean_lines = strip_comments_and_strings_preserve_lines(raw_text)
    rel_posix = rel.as_posix()

    color_whitelisted = any(rel_posix.endswith(s) for s in COLOR_WHITELIST_SUFFIXES)
    font_whitelisted = any(rel_posix.endswith(s) for s in FONT_SIZE_WHITELIST_SUFFIXES)

    for line_no, clean_line in enumerate(clean_lines, start=1):
        stripped = clean_line.strip()
        if not stripped:
            continue

        is_ignored = has_ignore_marker(raw_lines, line_no)

        if not color_whitelisted:
            color_hit = False
            if COLOR_COMPOSE_RE.search(clean_line):
                color_hit = True
            else:
                for m in COLOR_HEX_INT_RE.finditer(clean_line):
                    prefix = clean_line[: m.start()]
                    if BITMASK_OP_PREFIX_RE.search(prefix):
                        continue
                    color_hit = True
                    break
            if color_hit:
                if is_ignored:
                    ignored += 1
                else:
                    findings.append(
                        (
                            line_no,
                            "HARDCODED_COLOR",
                            stripped,
                            f"{stripped}  (硬编码色值，请改用 ResolvedThemeTokens / MaterialTheme.colorScheme 或标注 // visual-token-ignore: <原因>)",
                        )
                    )

        for m in RADIUS_DP_RE.finditer(clean_line):
            dp_val = float(m.group(1))
            if dp_val >= 6.0:
                if is_ignored:
                    ignored += 1
                else:
                    if dp_val >= 999.0:
                        hint = "全圆胶囊禁止 RoundedCornerShape(999.dp)，请改用 CircleShape"
                    else:
                        hint = f"{m.group(0)} 请改用 MaterialTheme.shapes.medium / small"
                    findings.append(
                        (
                            line_no,
                            "HARDCODED_RADIUS",
                            stripped,
                            f"{stripped}  ({hint})",
                        )
                    )
                break

        if not font_whitelisted:
            font_hit = bool(FONT_SIZE_SP_RE.search(clean_line))
            if not font_hit and FONT_SIZE_MULTILINE_START_RE.search(clean_line):
                lookahead = clean_lines[line_no : min(len(clean_lines), line_no + 6)]
                font_hit = any(SP_LITERAL_RE.search(nxt) for nxt in lookahead)
            if font_hit:
                if is_ignored:
                    ignored += 1
                else:
                    findings.append(
                        (
                            line_no,
                            "HARDCODED_FONT_SIZE",
                            stripped,
                            f"{stripped}  (手写字号，请改用 MaterialTheme.typography.* 排版阶梯)",
                        )
                    )

    return findings, ignored


def finding_signature(rel: Path, kind: str, snippet: str) -> str:
    return f"{rel.as_posix()}::{kind}::{snippet}"


def format_rule_summary(findings: list[tuple[Path, int, str, str, str]]) -> str:
    counts = Counter(kind for _, _, kind, _, _ in findings)
    return (
        f"[SUMMARY] 规则分布："
        f"HARDCODED_COLOR={counts.get('HARDCODED_COLOR', 0)}, "
        f"HARDCODED_FONT_SIZE={counts.get('HARDCODED_FONT_SIZE', 0)}, "
        f"HARDCODED_RADIUS={counts.get('HARDCODED_RADIUS', 0)}"
    )


def main() -> int:
    parser = argparse.ArgumentParser(description="统一视觉 Token 漂移棘轮门禁")
    parser.add_argument("--root", default=".", help="仓库根目录")
    parser.add_argument(
        "--report-only",
        action="store_true",
        help="仅输出明细与汇总，恒返回 0",
    )
    parser.add_argument(
        "--strict",
        action="store_true",
        help="严格零容忍模式：存在任何未豁免命中时返回 1",
    )
    parser.add_argument(
        "--baseline",
        default="",
        help=f"基线 JSON 路径（默认 {DEFAULT_BASELINE_REL}）：存在新增或次数超出基线时返回 1",
    )
    parser.add_argument(
        "--write-baseline",
        nargs="?",
        const=DEFAULT_BASELINE_REL,
        default="",
        help=f"将当前发现项写入基线 JSON（默认 {DEFAULT_BASELINE_REL}）",
    )
    args = parser.parse_args()

    root = Path(args.root)
    ui_dir = root / "app" / "src" / "main" / "java" / "io" / "legado" / "app" / "ui"
    if not ui_dir.is_dir():
        print(f"[FATAL] 找不到 UI 源码目录：{ui_dir}", file=sys.stderr)
        return 1

    all_findings: list[tuple[Path, int, str, str, str]] = []
    scanned = 0
    total_ignored = 0
    for kt in sorted(ui_dir.rglob("*.kt")):
        scanned += 1
        rel = kt.relative_to(root)
        file_findings, file_ignored = scan_file(kt, rel)
        total_ignored += file_ignored
        for line_no, kind, snippet, msg in file_findings:
            all_findings.append((rel, line_no, kind, snippet, msg))

    if args.write_baseline:
        counts = Counter(
            finding_signature(rel, kind, snippet)
            for rel, _, kind, snippet, _ in all_findings
        )
        out_path = Path(args.write_baseline)
        if not out_path.is_absolute():
            out_path = root / out_path
        out_path.write_text(
            json.dumps(dict(sorted(counts.items())), ensure_ascii=False, indent=2) + "\n",
            encoding="utf-8",
        )
        print(f"[BASELINE] 已写入 {len(all_findings)} 条基线（{len(counts)} 个签名）到 {out_path}")
        print(format_rule_summary(all_findings))
        return 0

    if args.report_only or args.strict:
        for rel, line_no, kind, _, msg in all_findings:
            print(f"[REPORT][{kind}] {rel}:{line_no} -> {msg}")
        print(format_rule_summary(all_findings))
        mode = "STRICT" if args.strict else "REPORT-ONLY"
        print(
            f"[{mode}] 视觉 Token 巡检完成：扫描 {scanned} 个文件，"
            f"发现 {len(all_findings)} 条待核查项（已豁免 {total_ignored} 条）。"
        )
        if args.strict and all_findings:
            return 1
        return 0

    baseline_arg = args.baseline or DEFAULT_BASELINE_REL
    base_path = Path(baseline_arg)
    if not base_path.is_absolute():
        base_path = root / base_path
    if not base_path.is_file():
        print(f"[FATAL] 找不到基线文件：{base_path}", file=sys.stderr)
        return 1

    baseline_counts: dict[str, int] = json.loads(base_path.read_text(encoding="utf-8"))
    seen_counts: Counter[str] = Counter()
    regressions: list[tuple[Path, int, str, str]] = []
    for rel, line_no, kind, snippet, msg in all_findings:
        sig = finding_signature(rel, kind, snippet)
        seen_counts[sig] += 1
        if seen_counts[sig] > baseline_counts.get(sig, 0):
            regressions.append((rel, line_no, kind, msg))

    for rel, line_no, kind, msg in regressions:
        print(f"[REGRESSION][{kind}] {rel}:{line_no} -> {msg}")

    print(format_rule_summary(all_findings))
    baseline_total = sum(baseline_counts.values())
    print(
        f"[BASELINE-GATE] 扫描 {scanned} 个文件：当前 {len(all_findings)} 条，"
        f"基线 {baseline_total} 条，新增回归 {len(regressions)} 条（已豁免 {total_ignored} 条）。"
    )
    return 1 if regressions else 0


if __name__ == "__main__":
    sys.exit(main())
