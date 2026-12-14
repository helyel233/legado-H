#!/usr/bin/env python3
"""UI 组件收口治理棘轮门禁（零依赖）。

对应台账 UI-CONV 收口方案（已结项，结项依据见 docs/agent-work-ledger.md），锁住 12 类
裸 Material3 / 旧弹窗 / 旧 XML Activity 存量：
- 默认模式（--baseline）：任意签名命中次数只许持平或下降，新增即失败；
- --write-baseline：生成或更新命中级基线 JSON（<相对路径>::<规则ID>::<片段>）；
- --strict：全仓清零后启用，任何未豁免命中均返回 1；
- --report-only：仅输出统计与明细，返回 0。
"""

from __future__ import annotations

import argparse
import json
import re
import sys
from collections import Counter
from pathlib import Path

DEFAULT_BASELINE_REL = "tools/ui_component_baseline.json"

EXCLUDED_PREFIXES = (
    "app/src/main/java/io/legado/app/ui/widget/compose/",
    "app/src/main/java/io/legado/app/ui/config/compose/",
    "app/src/main/java/io/legado/app/lib/dialogs/",
)

EXEMPT_XML_ACTIVITIES = frozenset({
    "ReadBookActivity",
    "BaseReadBookActivity",
    "ReadMangaActivity",
    "VideoPlayerActivity",
    "AudioPlayActivity",
    "WebViewActivity",
    "ReadRssActivity",
    "ImageCropActivity",
    "QrCodeActivity",
    "CodeEditActivity",
    "WelcomeActivity",
    "FileAssociationActivity",
    "OnLineImportActivity",
    "OpenUrlConfirmActivity",
    "VerificationCodeActivity",
    "SourceLoginActivity",
    "HandleFileActivity",
})

FRAME_HELPERS = (
    "AppDialogFrame",
    "AppSheetFrame",
    "AppBottomSheetFrame",
    "AppFloatingSheetFrame",
    "AppSurfaceShell",
)

IMPORT_RE = re.compile(r"^\s*import\s+([A-Za-z0-9_.*]+)(?:\s+as\s+([A-Za-z0-9_]+))?")

ALERT_DIALOG_CALL_RE = re.compile(r"\bAlertDialog\s*\(")
MODAL_BOTTOM_SHEET_RE = re.compile(r"\bModalBottomSheet\s*\(")
COMPOSE_DIALOG_CALL_RE = re.compile(r"(?<![A-Za-z0-9_.])Dialog\s*\(")
FQ_COMPOSE_DIALOG_RE = re.compile(r"androidx\.compose\.ui\.window\.Dialog\s*\(")
ANDROID_DIALOG_CALL_RE = re.compile(r"(?:(?<![A-Za-z0-9_.])Dialog\s*\(|:\s*Dialog\s*\()")
FQ_ANDROID_DIALOG_RE = re.compile(r"android\.app\.Dialog\s*\(")
VIEW_ALERT_BUILDER_RE = re.compile(r"\b(?:AlertDialog\.Builder|MaterialAlertDialogBuilder)\s*\(")
SWITCH_CALL_RE = re.compile(r"(?<![A-Za-z0-9_.])Switch\s*\(")
SLIDER_CALL_RE = re.compile(r"(?<![A-Za-z0-9_.])Slider\s*\(")
ALERT_DSL_CALL_RE = re.compile(r"(?<![A-Za-z0-9_])alert\s*(?:\(|\{)")

CLASS_DECL_RE = re.compile(
    r"(?:^|\n)[ \t]*(?!(?:[A-Za-z_ ]*\b)?abstract\b)"
    r"(?:(?:public|internal|private|open|final)\s+)*"
    r"class\s+(\w+)",
    re.MULTILINE,
)

BASE_DIALOG_SUPER_RE = re.compile(r"\bBaseDialogFragment\s*\(")
XML_ACTIVITY_SUPER_RE = re.compile(
    r"\b(?:VMBaseActivity|BaseActivity|AppCompatActivity|ComponentActivity|FragmentActivity)\b"
)

SET_CONTENT_RE = re.compile(r"\b(?:setContent|setComposeContent)\s*(?:\{|\()")


NEXT_DECL_RE = re.compile(r"\n[ \t]*(?:(?:public|internal|private|protected|open|final|abstract|sealed|data|inline|value|override|suspend)\s+)*(?:class|interface|object|fun|val|var)\b")


def iter_class_supertypes(clean_text: str):
    """Yield (class_name, class_line_no, supertype_clause) with balanced parens/angles."""
    n = len(clean_text)
    for m in CLASS_DECL_RE.finditer(clean_text):
        cls_name = m.group(1)
        cls_pos = m.start(1)
        line_no = clean_text[:cls_pos].count("\n") + 1
        i = m.end()
        angle = 0
        paren = 0
        while i < n:
            ch = clean_text[i]
            if ch == "<":
                angle += 1
            elif ch == ">" and angle > 0:
                angle -= 1
            elif ch == "(":
                paren += 1
            elif ch == ")" and paren > 0:
                paren -= 1
            elif angle == 0 and paren == 0:
                if ch == ":":
                    j = i + 1
                    b_angle = 0
                    b_paren = 0
                    while j < n:
                        cj = clean_text[j]
                        if cj == "<":
                            b_angle += 1
                        elif cj == ">" and b_angle > 0:
                            b_angle -= 1
                        elif cj == "(":
                            b_paren += 1
                        elif cj == ")" and b_paren > 0:
                            b_paren -= 1
                        elif b_angle == 0 and b_paren == 0 and cj in "{;":
                            break
                        j += 1
                    yield cls_name, line_no, clean_text[i + 1 : j]
                    break
                elif ch in "{;=":
                    break
                elif ch == "\n" and NEXT_DECL_RE.match(clean_text, i):
                    break
            i += 1


def strip_comments_preserve_lines(text: str) -> list[str]:
    """Strip /* ... */ and line comments while keeping 1:1 line count."""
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
                out.append('"""')
                i += 3
                in_triple_string = False
            else:
                out.append(ch)
                i += 1
            continue

        if in_string:
            out.append(ch)
            if ch == "\\" and i + 1 < n:
                out.append(text[i + 1])
                i += 2
                continue
            if ch == '"':
                in_string = False
            elif ch == "\n":
                in_string = False
            i += 1
            continue

        if text[i : i + 3] == '"""':
            out.append('"""')
            i += 3
            in_triple_string = True
            continue
        if ch == '"':
            out.append(ch)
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


def has_ignore_marker(raw_lines: list[str], idx: int) -> bool:
    start = max(0, idx - 3)
    end = min(len(raw_lines), idx)
    return any("ui-component-ignore" in raw_lines[i] for i in range(start, end))


def parse_imports(clean_lines: list[str]) -> tuple[set[str], dict[str, str]]:
    """Return (imported_fqns, alias_to_fqn)."""
    imported: set[str] = set()
    aliases: dict[str, str] = {}
    for line in clean_lines:
        m = IMPORT_RE.match(line)
        if not m:
            continue
        fqn = m.group(1)
        alias = m.group(2)
        imported.add(fqn)
        if alias:
            aliases[alias] = fqn
    return imported, aliases


def is_decl_or_import(stripped: str) -> bool:
    return (
        stripped.startswith("import ")
        or stripped.startswith("package ")
        or re.match(r"^(?:(?:private|internal|public|protected|override|inline)\s+)*fun\s+", stripped) is not None
    )


def scan_file(path: Path, rel: Path) -> list[tuple[int, str, str, str]]:
    findings: list[tuple[int, str, str, str]] = []
    try:
        raw_text = path.read_text(encoding="utf-8")
    except (UnicodeDecodeError, OSError):
        return findings

    raw_lines = raw_text.splitlines()
    clean_lines = strip_comments_preserve_lines(raw_text)
    clean_text = "\n".join(clean_lines)
    imported, aliases = parse_imports(clean_lines)

    has_m3_wildcard = "androidx.compose.material3.*" in imported
    has_window_wildcard = "androidx.compose.ui.window.*" in imported
    has_dialogs_wildcard = "io.legado.app.lib.dialogs.*" in imported

    has_m3_alert_dialog = has_m3_wildcard or "androidx.compose.material3.AlertDialog" in imported
    has_compose_dialog = has_window_wildcard or "androidx.compose.ui.window.Dialog" in imported
    has_android_dialog = "android.app.Dialog" in imported
    has_m3_switch = has_m3_wildcard or "androidx.compose.material3.Switch" in imported
    has_m3_slider = has_m3_wildcard or "androidx.compose.material3.Slider" in imported
    has_alert_dsl = has_dialogs_wildcard or "io.legado.app.lib.dialogs.alert" in imported

    m3_buttons = [
        name
        for name in ("Button", "FilledTonalButton", "OutlinedButton")
        if has_m3_wildcard or f"androidx.compose.material3.{name}" in imported
    ]
    m3_text_fields = [
        name
        for name in ("TextField", "OutlinedTextField")
        if has_m3_wildcard or f"androidx.compose.material3.{name}" in imported
    ]

    # Support aliased imports just in case
    for alias, fqn in aliases.items():
        if fqn == "androidx.compose.ui.window.Dialog":
            has_compose_dialog = True
        if fqn == "io.legado.app.lib.dialogs.alert":
            has_alert_dsl = True

    for idx, clean_line in enumerate(clean_lines, start=1):
        stripped = clean_line.strip()
        if not stripped or is_decl_or_import(stripped):
            continue
        if has_ignore_marker(raw_lines, idx):
            continue
        raw_snippet = raw_lines[idx - 1].strip() if idx - 1 < len(raw_lines) else stripped

        if has_m3_alert_dialog and ALERT_DIALOG_CALL_RE.search(stripped):
            findings.append((idx, "raw-alert-dialog", raw_snippet, "改用 ComposeConfirmDialog / AppDialogFrame"))

        if MODAL_BOTTOM_SHEET_RE.search(stripped):
            findings.append((idx, "raw-modal-bottom-sheet", raw_snippet, "改用 AppBottomSheetFrame"))

        compose_dialog_hit = (
            (has_compose_dialog and COMPOSE_DIALOG_CALL_RE.search(stripped))
            or FQ_COMPOSE_DIALOG_RE.search(stripped)
        )
        if compose_dialog_hit:
            window_lines = "\n".join(clean_lines[idx - 1 : min(len(clean_lines), idx + 45)])
            if not any(h in window_lines for h in FRAME_HELPERS):
                findings.append((
                    idx,
                    "raw-compose-dialog-without-frame",
                    raw_snippet,
                    "Dialog 内未包 AppDialogFrame / AppSheetFrame",
                ))

        android_dialog_hit = (
            (has_android_dialog and ANDROID_DIALOG_CALL_RE.search(stripped))
            or FQ_ANDROID_DIALOG_RE.search(stripped)
        )
        if android_dialog_hit:
            findings.append((idx, "raw-android-dialog", raw_snippet, "改用 ComposeDialogFragment"))

        if VIEW_ALERT_BUILDER_RE.search(stripped):
            findings.append((
                idx,
                "legacy-view-alert-dialog",
                raw_snippet,
                "改用 Context.showComposeConfirmDialog / Fragment.showComposeConfirmDialog",
            ))

        if m3_buttons:
            btn_pat = re.compile(rf"(?<![A-Za-z0-9_.])(?:{'|'.join(m3_buttons)})\s*\(")
            if btn_pat.search(stripped):
                findings.append((idx, "raw-m3-button", raw_snippet, "改用 LegadoMiuixActionButton"))

        if has_m3_switch and SWITCH_CALL_RE.search(stripped):
            findings.append((idx, "raw-m3-switch", raw_snippet, "改用 LegadoMiuixSwitch / AppDialogSwitchRow"))

        if has_m3_slider and SLIDER_CALL_RE.search(stripped):
            findings.append((idx, "raw-m3-slider", raw_snippet, "改用 LegadoMiuixSlider / AppThemedStepperSlider"))

        if m3_text_fields:
            tf_pat = re.compile(rf"(?<![A-Za-z0-9_.])(?:{'|'.join(m3_text_fields)})\s*\(")
            if tf_pat.search(stripped):
                findings.append((idx, "raw-m3-text-field", raw_snippet, "改用 AppDialogTextField / AppSearchField"))

        if has_alert_dsl and ALERT_DSL_CALL_RE.search(stripped):
            findings.append((idx, "legacy-alert-dsl", raw_snippet, "改用 showComposeConfirmDialog / showComposeChoiceListDialog"))

    # Multiline class checks: legacy-base-dialog & legacy-xml-activity
    has_set_content = SET_CONTENT_RE.search(clean_text) is not None
    for cls_name, line_no, supertype_clause in iter_class_supertypes(clean_text):
        if has_ignore_marker(raw_lines, line_no):
            continue
        raw_snippet = raw_lines[line_no - 1].strip() if line_no - 1 < len(raw_lines) else cls_name
        if BASE_DIALOG_SUPER_RE.search(supertype_clause):
            findings.append((line_no, "legacy-base-dialog", raw_snippet, "迁移为 ComposeDialogFragment"))
        elif not has_set_content and XML_ACTIVITY_SUPER_RE.search(supertype_clause):
            if cls_name not in EXEMPT_XML_ACTIVITIES:
                findings.append((line_no, "legacy-xml-activity", raw_snippet, "新页面必须用 Compose / AppManagementScaffold"))

    return findings


def finding_signature(rel: Path, kind: str, snippet: str) -> str:
    return f"{rel.as_posix()}::{kind}::{snippet}"


def print_rule_summary(findings: list[tuple[Path, int, str, str, str]]) -> None:
    by_rule = Counter(kind for _, _, kind, _, _ in findings)
    if not by_rule:
        return
    summary = ", ".join(f"{k}={by_rule[k]}" for k in sorted(by_rule))
    print(f"[SUMMARY] 规则分布：{summary}")


def main() -> int:
    parser = argparse.ArgumentParser(description="UI 组件收口治理棘轮门禁")
    parser.add_argument("--root", default=".", help="仓库根目录")
    parser.add_argument(
        "--strict",
        action="store_true",
        help="严格模式：存在发现项时以退出码 1 结束",
    )
    parser.add_argument(
        "--report-only",
        action="store_true",
        help="只报告所有发现项与规则汇总，恒返回 0",
    )
    parser.add_argument(
        "--baseline",
        default="",
        help=f"基线 JSON 路径（默认 {DEFAULT_BASELINE_REL}）：新增命中时返回 1",
    )
    parser.add_argument(
        "--write-baseline",
        nargs="?",
        const=DEFAULT_BASELINE_REL,
        default="",
        help=f"将当前发现项写入基线 JSON（默认 {DEFAULT_BASELINE_REL}）",
    )
    args = parser.parse_args()

    root = Path(args.root).resolve()
    src_dir = root / "app" / "src" / "main" / "java"
    if not src_dir.is_dir():
        print(f"[FATAL] 找不到源码目录：{src_dir}", file=sys.stderr)
        return 1

    all_findings: list[tuple[Path, int, str, str, str]] = []
    scanned = 0
    for kt in sorted(src_dir.rglob("*.kt")):
        rel = kt.relative_to(root)
        rel_posix = rel.as_posix()
        if any(rel_posix.startswith(prefix) for prefix in EXCLUDED_PREFIXES):
            continue
        scanned += 1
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
        print(f"[BASELINE] 扫描 {scanned} 个文件，写入 {len(all_findings)} 条基线（{len(counts)} 个签名）到 {out_path}")
        print_rule_summary(all_findings)
        return 0

    if not args.strict and not args.report_only:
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

        baseline_total = sum(baseline_counts.values())
        print(
            f"[BASELINE-GATE] 扫描 {scanned} 个文件：当前 {len(all_findings)} 条，"
            f"基线 {baseline_total} 条，新增回归 {len(regressions)} 条。"
        )
        print_rule_summary(all_findings)
        return 1 if regressions else 0

    for rel, line_no, kind, snippet, msg in all_findings:
        print(f"[REPORT][{kind}] {rel}:{line_no} -> {snippet}  ({msg})")

    mode = "STRICT" if args.strict else "REPORT-ONLY"
    print(f"[{mode}] 扫描 {scanned} 个文件，发现 {len(all_findings)} 条待收口项。")
    print_rule_summary(all_findings)
    if args.strict and all_findings:
        return 1
    return 0


if __name__ == "__main__":
    sys.exit(main())
