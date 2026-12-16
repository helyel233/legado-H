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

    print("[PASS] tools/test_check_ui_layout_tokens.py: all 7 cases passed.")
    return 0


if __name__ == "__main__":
    sys.exit(main())
