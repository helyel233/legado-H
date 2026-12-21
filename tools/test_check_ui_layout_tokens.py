#!/usr/bin/env python3
"""Self-check tests for tools/check_ui_layout_tokens.py."""

from __future__ import annotations

import json
import subprocess
import sys
import tempfile
from pathlib import Path

SCRIPT = Path(__file__).resolve().parent / "check_ui_layout_tokens.py"
UI_REL = Path("app/src/main/java/io/legado/app/ui")


def run_gate(root: Path, *extra: str) -> subprocess.CompletedProcess[str]:
    return subprocess.run(
        [sys.executable, str(SCRIPT), "--root", str(root), *extra],
        capture_output=True,
        text=True,
    )


def write_sample(root: Path, content: str, rel_name: str = "SampleScreen.kt") -> Path:
    sample = root / UI_REL / rel_name
    sample.parent.mkdir(parents=True, exist_ok=True)
    sample.write_text(content, encoding="utf-8")
    return sample


def main() -> int:
    with tempfile.TemporaryDirectory() as tmp:
        root = Path(tmp)
        sample_sig = (
            f"{(UI_REL / 'SampleScreen.kt').as_posix()}"
            "::FIXED_CONTROL_HEIGHT::.height(40.dp)"
        )

        # 1. Unexempted .height(40.dp) fails in --strict mode (and wrong keyword ui-token-exempt must NOT exempt).
        write_sample(
            root,
            "val m = Modifier\n    // ui-token-exempt: wrong keyword\n    .height(40.dp)\n",
        )
        res = run_gate(root, "--strict")
        assert res.returncode == 1, res.stdout + res.stderr
        assert "[FATAL]" not in res.stderr, res.stderr
        assert "[REPORT][FIXED_CONTROL_HEIGHT]" in res.stdout, res.stdout
        assert "[STRICT]" in res.stdout and "发现 1 条待核查项" in res.stdout, res.stdout

        # 2. Same line with `// ui-token-ignore: test` within +-2 lines passes.
        write_sample(
            root,
            "val m = Modifier\n    // ui-token-ignore: test\n    .height(40.dp)\n",
        )
        res = run_gate(root, "--strict")
        assert res.returncode == 0, res.stdout + res.stderr
        assert "[FATAL]" not in res.stderr, res.stderr
        assert "[STRICT]" in res.stdout and "发现 0 条待核查项" in res.stdout, res.stdout

        # 3. Replacing with .heightIn(min = 40.dp) passes.
        write_sample(root, "val m = Modifier\n    .heightIn(min = 40.dp)\n")
        res = run_gate(root, "--strict")
        assert res.returncode == 0, res.stdout + res.stderr
        assert "发现 0 条待核查项" in res.stdout, res.stdout

        # 4. Heights outside [30.dp, 80.dp] pass.
        write_sample(
            root,
            "val a = Modifier.height(28.dp)\nval b = Modifier.height(84.dp)\n",
        )
        res = run_gate(root, "--strict")
        assert res.returncode == 0, res.stdout + res.stderr
        assert "发现 0 条待核查项" in res.stdout, res.stdout

        # 5. Baseline mode: missing key reports regression and exits 1.
        write_sample(root, "val m = Modifier\n    .height(40.dp)\n")
        baseline = (root / "baseline.json").resolve()
        baseline.write_text("{}\n", encoding="utf-8")
        res = run_gate(root, "--baseline", str(baseline))
        assert res.returncode == 1, res.stdout + res.stderr
        assert "[FATAL]" not in res.stderr, res.stderr
        assert "[REGRESSION][FIXED_CONTROL_HEIGHT]" in res.stdout, res.stdout
        assert "[BASELINE-GATE]" in res.stdout and "新增回归 1 条" in res.stdout, res.stdout

        # 6. Baseline mode: registered key passes with 0 regressions.
        baseline.write_text(json.dumps({sample_sig: 1}) + "\n", encoding="utf-8")
        res = run_gate(root, "--baseline", str(baseline))
        assert res.returncode == 0, res.stdout + res.stderr
        assert "[FATAL]" not in res.stderr, res.stderr
        assert "[BASELINE-GATE]" in res.stdout and "新增回归 0 条" in res.stdout, res.stdout

        # 7. SPACER_8DP in /ui/config/ reports updated TextMetaSpacing/CardGap guidance and clears with CardGap.
        write_sample(root, "")
        write_sample(
            root,
            "val s = Spacer(modifier = Modifier.height(8.dp))\n",
            rel_name="config/SampleConfigScreen.kt",
        )
        res = run_gate(root, "--strict")
        assert res.returncode == 1, res.stdout + res.stderr
        assert "[FATAL]" not in res.stderr, res.stderr
        assert "[REPORT][SPACER_8DP]" in res.stdout, res.stdout
        assert "AppLayoutTokens.TextMetaSpacing" in res.stdout, res.stdout
        assert "AppLayoutTokens.CardGap" in res.stdout, res.stdout
        assert "TitleToSummaryGap" not in res.stdout, res.stdout

        write_sample(
            root,
            "val s = Spacer(modifier = Modifier.height(AppLayoutTokens.CardGap))\n",
            rel_name="config/SampleConfigScreen.kt",
        )
        res = run_gate(root, "--strict")
        assert res.returncode == 0, res.stdout + res.stderr
        assert "发现 0 条待核查项" in res.stdout, res.stdout

        # 8. HARDCODED_SHADOW_DP catches single/multi-line .shadow(), default param, and multi-line if/else.
        write_sample(
            root,
            """
            @Composable
            fun Demo(selected: Boolean, shadowElevation: Dp = 12.dp) {
                val a = Modifier.shadow(8.dp, RoundedCornerShape(12.dp))
                val b = Modifier.shadow(
                    elevation = 4.dp,
                    shape = RoundedCornerShape(12.dp)
                )
                Surface(
                    shadowElevation = if (selected) {
                        8.dp
                    } else {
                        0.dp
                    }
                ) {}
                Surface(
                    shadowElevation = if (selected) 0.dp
                        else 6.dp
                ) {}
            }
            """,
            rel_name="ShadowViolations.kt",
        )
        res = run_gate(root, "--strict")
        assert res.returncode == 1, res.stdout + res.stderr
        assert res.stdout.count("[REPORT][HARDCODED_SHADOW_DP]") == 5, res.stdout

        # 9. HARDCODED_SHADOW_DP allows 0.dp, token + RoundedCornerShape(12.dp), next-line dp, AppUiTokens.kt, and ui-token-ignore.
        write_sample(
            root,
            """
            @Composable
            fun CleanDemo(selected: Boolean) {
                val a = Modifier.shadow(AppElevationTokens.Card, RoundedCornerShape(12.dp))
                val shadowElevation = 0.dp
                val next = Modifier.padding(12.dp)
                // ui-token-ignore: test
                Surface(shadowElevation = 8.dp) {}
            }
            """,
            rel_name="ShadowViolations.kt",
        )
        write_sample(
            root,
            "object AppElevationTokens { val Card = 4.dp; fun demo(shadowElevation: Dp = 4.dp) {} }\n",
            rel_name="widget/compose/AppUiTokens.kt",
        )
        res = run_gate(root, "--strict")
        assert res.returncode == 0, res.stdout + res.stderr
        assert "发现 0 条待核查项" in res.stdout, res.stdout

        # 10. HARDCODED_STROKE_DP catches BorderStroke / .border hard-coded widths and respects exemptions.
        write_sample(
            root,
            """
            @Composable
            fun StrokeViolations() {
                val a = BorderStroke(1.dp, Color.Black)
                val b = BorderStroke(
                    width = 0.75.dp,
                    color = Color.Black
                )
                val c = Modifier.border(1.5.dp, Color.Black, RoundedCornerShape(12.dp))
                val d = Modifier.border(
                    width = 2.dp,
                    color = Color.Black
                )
            }
            """,
            rel_name="StrokeViolations.kt",
        )
        res = run_gate(root, "--strict")
        assert res.returncode == 1, res.stdout + res.stderr
        assert res.stdout.count("[REPORT][HARDCODED_STROKE_DP]") == 4, res.stdout

        write_sample(
            root,
            """
            @Composable
            fun StrokeClean() {
                val a = BorderStroke(AppStrokeTokens.Standard, Color.Black)
                val b = Modifier.border(AppStrokeTokens.Standard, Color.Black, RoundedCornerShape(12.dp))
                val c = BorderStroke(0.dp, Color.Transparent)
                val d = Modifier.border(BorderStroke(AppStrokeTokens.Hairline, Color.Black))
                // ui-token-ignore: preview-canvas
                val e = BorderStroke(0.5.dp, Color.Black)
            }
            """,
            rel_name="StrokeViolations.kt",
        )
        write_sample(
            root,
            "object AppStrokeTokens { val Standard = 1.dp; val demo = BorderStroke(1.dp, Color.Black) }\n",
            rel_name="widget/compose/AppUiTokens.kt",
        )
        res = run_gate(root, "--strict")
        assert res.returncode == 0, res.stdout + res.stderr
        assert "发现 0 条待核查项" in res.stdout, res.stdout

        # 11. RAW_COMPOSE_DIALOG catches AlertDialog( / Dialog( and ignores comments, custom names, AppSheetFrame.kt, and ui-token-ignore.
        write_sample(
            root,
            """
            @Composable
            fun RawDialogs() {
                // Sample Dialog (Compose)
                AlertDialog(onDismissRequest = {}, confirmButton = {})
                Dialog(onDismissRequest = {}) {}
                MyDialog(onDismissRequest = {}) {}
                val spacer1 = 1
                val spacer2 = 2
                // ui-token-ignore: preview-canvas
                Dialog(onDismissRequest = {}) {}
            }
            """,
            rel_name="RawDialogViolations.kt",
        )
        write_sample(
            root,
            "fun host() { Dialog(onDismissRequest = {}) {} }\n",
            rel_name="widget/compose/AppSheetFrame.kt",
        )
        res = run_gate(root, "--strict")
        assert res.returncode == 1, res.stdout + res.stderr
        assert res.stdout.count("[REPORT][RAW_COMPOSE_DIALOG]") == 2, res.stdout

        # 12. RAW_M3_* rules catch bare M3 controls and ignore custom components, comments, and ui-token-ignore.
        write_sample(
            root,
            """
            @Composable
            fun RawM3Violations() {
                Checkbox(checked = true, onCheckedChange = {})
                RadioButton(selected = true, onClick = {})
                IconButton(onClick = {}) {}
                TextField(value = "", onValueChange = {})
                OutlinedTextField(value = "", onValueChange = {})
                LegadoMiuixCheckbox(checked = true, onCheckedChange = {})
                LegadoMiuixRadioButton(selected = true, onClick = {})
                AppManagementIconAction(iconRes = 0, contentDescription = "", tint = Color.Black, onClick = {})
                AppTextField(value = "", onValueChange = {})
                val spacer1 = 1
                val spacer2 = 2
                // ui-token-ignore: preview-canvas
                TextField(value = "", onValueChange = {})
            }
            """,
            rel_name="RawM3Violations.kt",
        )
        write_sample(
            root,
            "fun host() { IconButton(onClick = {}) {} }\n",
            rel_name="widget/compose/AppSettingComponents.kt",
        )
        res = run_gate(root, "--strict")
        assert res.returncode == 1, res.stdout + res.stderr
        assert res.stdout.count("[REPORT][RAW_M3_CHECKBOX]") == 1, res.stdout
        assert res.stdout.count("[REPORT][RAW_M3_RADIO]") == 1, res.stdout
        assert res.stdout.count("[REPORT][RAW_M3_ICON_BUTTON]") == 1, res.stdout
        assert res.stdout.count("[REPORT][RAW_M3_TEXT_FIELD]") == 2, res.stdout

    print("[PASS] tools/test_check_ui_layout_tokens.py: all 12 cases passed.")
    return 0


if __name__ == "__main__":
    sys.exit(main())
