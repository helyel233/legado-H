#!/usr/bin/env python3
"""UI 空间契约巡检脚本（report-only 默认不阻断，支持 --strict）。

检查两个 M1-M4 空间规范回退风险：
1. 交互控件/列表行误用固定 `.height(N.dp)`（大字号 `fontScale > 1.3x` 下易裁切文字），
   推荐改用 `.heightIn(min = ...)` 或 `.defaultMinSize(minHeight = ...)`；
2. 设置/我的模块中残留的 `Spacer(...height(8.dp))`（需人工甄别是合法项间距还是旧版主副标题间距）。

用法：
  python3 tools/check_ui_layout_tokens.py [--root /path/to/repo] [--strict]
退出码：
  默认 report-only：目录存在时恒为 0；
  --strict：发现未豁免项时返回 1。
"""

from __future__ import annotations

import argparse
import json
import re
import sys
from collections import Counter
from pathlib import Path

FIXED_HEIGHT_DP = re.compile(r"\.height\(\s*(\d+(?:\.\d+)?)\.dp\s*\)")
SPACER_8DP = re.compile(r"Spacer\s*\([^)]*\.height\(\s*8\.dp\s*\)")
SHADOW_ELEVATION_ASSIGN = re.compile(r"\bshadowElevation\s*(?::\s*Dp\s*)?=")
MODIFIER_SHADOW_CALL = re.compile(r"\.shadow\s*\(")
BORDER_STROKE_CALL = re.compile(r"\bBorderStroke\s*\(")
MODIFIER_BORDER_CALL = re.compile(r"\.border\s*\(")
STROKE_WIDTH_ARG = re.compile(r"^width\s*=\s*(.+)$", re.DOTALL)
RAW_DIALOG_CALL = re.compile(r"(?<![.\w])(?:AlertDialog|Dialog)\s*\(")
RAW_M3_CHECKBOX = re.compile(r"(?<![.\w])Checkbox\s*\(")
RAW_M3_RADIO = re.compile(r"(?<![.\w])RadioButton\s*\(")
RAW_M3_ICON_BUTTON = re.compile(
    r"(?<![.\w])(?:IconButton|FilledIconButton|FilledTonalIconButton|OutlinedIconButton)\s*\("
)
RAW_M3_TEXT_FIELD = re.compile(r"(?<![.\w])(?:OutlinedTextField|TextField)\s*\(")
DP_LITERAL = re.compile(r"\b(\d+(?:\.\d+)?)\.dp\b")
SHADOW_ELEVATION_ARG = re.compile(r"^elevation\s*=\s*(.+)$", re.DOTALL)

# 小于等于 28dp 通常是分割线/进度条/小图标；较大尺寸或明确非文本容器（Spacer/图标/滑杆/封面预览）放行
EXEMPT_LINE_KEYWORDS = (
    "Spacer(",
    "Divider",
    "HorizontalDivider",
    "DividerDefaults",
    "trackHeight",
    "thumb",
    "Icon(",
    "Image(",
    "shimmer",
    "ProgressIndicator",
    "ui-token-ignore",
)

# 仅针对典型交互控件/行/输入槽高度区间做提醒（dp）
SUSPECT_CONTROL_HEIGHT_MIN = 30.0
SUSPECT_CONTROL_HEIGHT_MAX = 80.0


def _strip_line_comment(line: str) -> str:
    idx = line.find("//")
    return line[:idx] if idx >= 0 else line


def _has_nonzero_dp(expr: str) -> bool:
    return any(float(m.group(1)) > 0.0 for m in DP_LITERAL.finditer(expr))


def _split_top_level_args(text: str) -> list[str]:
    args: list[str] = []
    depth = 0
    start = 0
    for i, ch in enumerate(text):
        if ch in "([{":
            depth += 1
        elif ch in ")]}":
            if depth > 0:
                depth -= 1
        elif ch == "," and depth == 0:
            args.append(text[start:i].strip())
            start = i + 1
    tail = text[start:].strip()
    if tail:
        args.append(tail)
    return args


def _extract_balanced_call_args(lines: list[str], start_idx: int, open_paren_col: int) -> str:
    buf: list[str] = []
    depth = 0
    for offset in range(0, min(8, len(lines) - start_idx)):
        segment = _strip_line_comment(lines[start_idx + offset])
        if offset == 0:
            segment = segment[open_paren_col:]
        for ch in segment:
            if ch == "(":
                depth += 1
                if depth == 1:
                    continue
            elif ch == ")":
                depth -= 1
                if depth == 0:
                    return "".join(buf)
            if depth >= 1:
                buf.append(ch)
        buf.append(" ")
    return "".join(buf)


def _extract_elevation_from_shadow_call(args_text: str) -> str:
    args = _split_top_level_args(args_text)
    if not args:
        return ""
    for arg in args:
        m = SHADOW_ELEVATION_ARG.match(arg)
        if m:
            return m.group(1).strip()
    return args[0]


def _extract_width_from_stroke_call(args_text: str) -> str:
    args = _split_top_level_args(args_text)
    if not args:
        return ""
    for arg in args:
        m = STROKE_WIDTH_ARG.match(arg)
        if m:
            return m.group(1).strip()
    first = args[0]
    if first.startswith("border") or "BorderStroke" in first:
        return ""
    return first


def _extract_assignment_rhs(lines: list[str], start_idx: int, eq_end_col: int) -> str:
    buf: list[str] = []
    depth = 0
    end_idx = min(len(lines), start_idx + 8)
    for line_idx in range(start_idx, end_idx):
        segment = _strip_line_comment(lines[line_idx])
        if line_idx == start_idx:
            segment = segment[eq_end_col:]
        segment = segment.strip()
        if not segment:
            continue
        for ch in segment:
            if ch in "([{":
                depth += 1
            elif ch in ")]}":
                if depth == 0:
                    return "".join(buf).strip()
                depth -= 1
            elif ch == "," and depth == 0:
                return "".join(buf).strip()
            buf.append(ch)
        buf.append(" ")
        if depth > 0:
            continue
        if segment.endswith("else") or re.match(r"^(?:else\s+)?if\s*\(.*\)$", segment):
            continue
        next_non_empty = ""
        for peek_idx in range(line_idx + 1, end_idx):
            peek = _strip_line_comment(lines[peek_idx]).strip()
            if peek:
                next_non_empty = peek
                break
        if next_non_empty.startswith("else"):
            continue
        break
    return "".join(buf).strip()


def scan_file(path: Path, rel: Path) -> list[tuple[int, str, str, str]]:
    findings: list[tuple[int, str, str, str]] = []
    try:
        lines = path.read_text(encoding="utf-8").splitlines()
    except (UnicodeDecodeError, OSError):
        return findings

    rel_posix = rel.as_posix()
    in_config_or_my = (
        "/ui/config/" in rel_posix or "/ui/main/my/" in rel_posix
    )
    check_shadow = rel.name != "AppUiTokens.kt"
    check_stroke = rel.name != "AppUiTokens.kt"
    check_raw_dialog = rel.name != "AppSheetFrame.kt"
    check_raw_icon_button = rel.name != "AppSettingComponents.kt"

    for idx, line in enumerate(lines, start=1):
        stripped = line.strip()
        if stripped.startswith("//") or stripped.startswith("*"):
            continue
        window = "\n".join(lines[max(0, idx - 3) : min(len(lines), idx + 2)])

        if check_shadow and "ui-token-ignore" not in window:
            code_line = _strip_line_comment(line)
            shadow_hit = False
            m_assign = SHADOW_ELEVATION_ASSIGN.search(code_line)
            if m_assign:
                rhs = _extract_assignment_rhs(lines, idx - 1, m_assign.end())
                if _has_nonzero_dp(rhs):
                    shadow_hit = True
            if not shadow_hit:
                for m_call in MODIFIER_SHADOW_CALL.finditer(code_line):
                    args_text = _extract_balanced_call_args(lines, idx - 1, m_call.end() - 1)
                    elev_expr = _extract_elevation_from_shadow_call(args_text)
                    if _has_nonzero_dp(elev_expr):
                        shadow_hit = True
                        break
            if shadow_hit:
                findings.append(
                    (
                        idx,
                        "HARDCODED_SHADOW_DP",
                        stripped,
                        f"{stripped}  (非零硬编码阴影高度，请统一改用 AppElevationTokens.Subtle/Card/Floating/Overlay 或 resolve())",
                    )
                )

        if check_stroke and "ui-token-ignore" not in window:
            code_line = _strip_line_comment(line)
            stroke_hit = False
            for pat in (BORDER_STROKE_CALL, MODIFIER_BORDER_CALL):
                for m_call in pat.finditer(code_line):
                    args_text = _extract_balanced_call_args(lines, idx - 1, m_call.end() - 1)
                    width_expr = _extract_width_from_stroke_call(args_text)
                    if width_expr and _has_nonzero_dp(width_expr):
                        stroke_hit = True
                        break
                if stroke_hit:
                    break
            if stroke_hit:
                findings.append(
                    (
                        idx,
                        "HARDCODED_STROKE_DP",
                        stripped,
                        f"{stripped}  (硬编码描边宽度，请统一改用 AppStrokeTokens.Hairline/Standard/Emphasis 或 current())",
                    )
                )

        if check_raw_dialog and "ui-token-ignore" not in window:
            code_line = _strip_line_comment(line)
            if RAW_DIALOG_CALL.search(code_line):
                findings.append(
                    (
                        idx,
                        "RAW_COMPOSE_DIALOG",
                        stripped,
                        f"{stripped}  (业务层裸 Dialog/AlertDialog，请改用 AppDialogFrame 或 AppBottomSheetFrame)",
                    )
                )

        if "ui-token-ignore" not in window:
            code_line = _strip_line_comment(line)
            if RAW_M3_CHECKBOX.search(code_line):
                findings.append(
                    (
                        idx,
                        "RAW_M3_CHECKBOX",
                        stripped,
                        f"{stripped}  (业务层裸 M3 Checkbox，请改用 LegadoMiuixCheckbox)",
                    )
                )
            if RAW_M3_RADIO.search(code_line):
                findings.append(
                    (
                        idx,
                        "RAW_M3_RADIO",
                        stripped,
                        f"{stripped}  (业务层裸 M3 RadioButton，请改用 LegadoMiuixRadioButton)",
                    )
                )
            if check_raw_icon_button and RAW_M3_ICON_BUTTON.search(code_line):
                findings.append(
                    (
                        idx,
                        "RAW_M3_ICON_BUTTON",
                        stripped,
                        f"{stripped}  (业务层裸 M3 IconButton，请改用 AppManagementIconAction)",
                    )
                )
            if RAW_M3_TEXT_FIELD.search(code_line):
                findings.append(
                    (
                        idx,
                        "RAW_M3_TEXT_FIELD",
                        stripped,
                        f"{stripped}  (业务层裸 M3 TextField/OutlinedTextField，请改用 AppTextField)",
                    )
                )

        if any(kw in window for kw in EXEMPT_LINE_KEYWORDS):
            if in_config_or_my and SPACER_8DP.search(stripped) and "ui-token-ignore" not in window:
                findings.append(
                    (
                        idx,
                        "SPACER_8DP",
                        stripped,
                        f"{stripped}  (核实是否为主副标题间距（请用 AppLayoutTokens.TextMetaSpacing）或卡片/区块间距（请用 AppLayoutTokens.CardGap）)",
                    )
                )
            continue

        for m in FIXED_HEIGHT_DP.finditer(stripped):
            dp_val = float(m.group(1))
            if SUSPECT_CONTROL_HEIGHT_MIN <= dp_val <= SUSPECT_CONTROL_HEIGHT_MAX:
                findings.append(
                    (
                        idx,
                        "FIXED_CONTROL_HEIGHT",
                        stripped,
                        f"{stripped}  ({m.group(0)} 在大字号下有裁切风险，建议 heightIn/defaultMinSize)",
                    )
                )

    return findings


def finding_signature(rel: Path, kind: str, snippet: str) -> str:
    return f"{rel.as_posix()}::{kind}::{snippet}"


def main() -> int:
    parser = argparse.ArgumentParser(description="UI 空间契约巡检（支持基线递减严格门禁）")
    parser.add_argument("--root", default=".", help="仓库根目录")
    parser.add_argument(
        "--strict",
        action="store_true",
        help="严格模式：存在发现项时以退出码 1 结束",
    )
    parser.add_argument(
        "--baseline",
        default="",
        help="基线 JSON 路径：仅当出现基线之外的新增项时以退出码 1 结束",
    )
    parser.add_argument(
        "--write-baseline",
        default="",
        help="将当前发现项写入指定基线 JSON 文件",
    )
    args = parser.parse_args()

    root = Path(args.root)
    ui_dir = root / "app" / "src" / "main" / "java" / "io" / "legado" / "app" / "ui"
    if not ui_dir.is_dir():
        print(f"[FATAL] 找不到 UI 源码目录：{ui_dir}", file=sys.stderr)
        return 1

    all_findings: list[tuple[Path, int, str, str, str]] = []
    scanned = 0
    for kt in sorted(ui_dir.rglob("*.kt")):
        scanned += 1
        rel = kt.relative_to(root)
        for line_no, kind, snippet, msg in scan_file(kt, rel):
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
        return 0

    if args.baseline:
        base_path = Path(args.baseline)
        if not base_path.is_absolute():
            base_path = root / base_path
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

        baseline_total = sum(baseline_counts.values())
        print(
            f"[BASELINE-GATE] 扫描 {scanned} 个文件：当前 {len(all_findings)} 条，"
            f"基线 {baseline_total} 条，新增回归 {len(regressions)} 条。"
        )
        return 1 if regressions else 0

    for rel, line_no, kind, _, msg in all_findings:
        print(f"[REPORT][{kind}] {rel}:{line_no} -> {msg}")

    mode = "STRICT" if args.strict else "REPORT-ONLY"
    print(
        f"[{mode}] UI 空间契约巡检完成：扫描 {scanned} 个文件，发现 {len(all_findings)} 条待核查项。"
    )
    if args.strict and all_findings:
        return 1
    return 0


if __name__ == "__main__":
    sys.exit(main())
