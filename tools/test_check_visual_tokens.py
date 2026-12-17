#!/usr/bin/env python3
"""Self-check tests for tools/check_visual_tokens.py."""

from __future__ import annotations

import json
import subprocess
import sys
import tempfile
from pathlib import Path

SCRIPT = Path(__file__).resolve().parent / "check_visual_tokens.py"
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

        # 1. Color(0xFF...) & 0xXXXXXXXX.toInt() caught in --strict mode.
        write_sample(
            root,
            "val a = Color(0xFF123456)\nval b = 0xFF654321.toInt()\n",
        )
        res = run_gate(root, "--strict")
        assert res.returncode == 1, res.stdout + res.stderr
        assert res.stdout.count("[REPORT][HARDCODED_COLOR]") == 2, res.stdout
        assert "发现 2 条待核查项" in res.stdout, res.stdout

        # 2. Same-line and immediately-preceding-line visual-token-ignore exempt;
        #    2 lines away or wrong keyword (visual-token-exempt) must NOT exempt.
        write_sample(
            root,
            "\n".join([
                "val okSame = Color(0xFF111111) // visual-token-ignore: brand",
                "// visual-token-ignore: brand",
                "val okPrev = Color(0xFF222222)",
                "// visual-token-ignore: too-far",
                "val unrelated = 1",
                "val failFar = Color(0xFF333333)",
                "// visual-token-exempt: wrong-keyword",
                "val failKeyword = Color(0xFF444444)",
            ]) + "\n",
        )
        res = run_gate(root, "--strict")
        assert res.returncode == 1, res.stdout + res.stderr
        assert "failFar" in res.stdout and "failKeyword" in res.stdout, res.stdout
        assert "okSame" not in res.stdout and "okPrev" not in res.stdout, res.stdout
        assert "发现 2 条待核查项（已豁免 2 条）" in res.stdout, res.stdout

        # 3. Color whitelist file (ColorPaletteHelper.kt) exempts HARDCODED_COLOR only, not fontSize.
        write_sample(root, "")
        write_sample(
            root,
            "val c = Color(0xFFABCDEF)\nval t = Text(fontSize = 14.sp)\n",
            rel_name="config/ColorPaletteHelper.kt",
        )
        res = run_gate(root, "--strict")
        assert res.returncode == 1, res.stdout + res.stderr
        assert "[REPORT][HARDCODED_COLOR]" not in res.stdout, res.stdout
        assert "[REPORT][HARDCODED_FONT_SIZE]" in res.stdout, res.stdout

        # 4. ui/widget/compose/ IS scanned, while AppUiTokens.kt exempts HARDCODED_FONT_SIZE.
        write_sample(root, "", rel_name="config/ColorPaletteHelper.kt")
        write_sample(
            root,
            "val s = RoundedCornerShape(12.dp)\n",
            rel_name="widget/compose/CustomCard.kt",
        )
        write_sample(
            root,
            "val t = Text(fontSize = 14.sp)\n",
            rel_name="widget/compose/AppUiTokens.kt",
        )
        res = run_gate(root, "--strict")
        assert res.returncode == 1, res.stdout + res.stderr
        assert "CustomCard.kt" in res.stdout and "AppUiTokens.kt" not in res.stdout, res.stdout
        assert "发现 1 条待核查项" in res.stdout, res.stdout

        # 5. RoundedCornerShape >= 6.dp & 999.dp caught; <= 5.dp & RoundedCornerShape(50) allowed.
        write_sample(root, "", rel_name="widget/compose/CustomCard.kt")
        write_sample(
            root,
            "\n".join([
                "val okSmall = RoundedCornerShape(4.dp)",
                "val okFive = RoundedCornerShape(5.dp)",
                "val okPct = RoundedCornerShape(50)",
                "val failSix = RoundedCornerShape(6.dp)",
                "val failPill = RoundedCornerShape(999.dp)",
            ]) + "\n",
        )
        res = run_gate(root, "--strict")
        assert res.returncode == 1, res.stdout + res.stderr
        assert res.stdout.count("[REPORT][HARDCODED_RADIUS]") == 2, res.stdout
        assert "failSix" in res.stdout and "failPill" in res.stdout, res.stdout

        # 6. Literal, conditional, default-param, and multi-line fontSize = when { ... .sp } all caught.
        write_sample(
            root,
            "\n".join([
                "val a = Text(fontSize = 13.5.sp)",
                "val b = Text(fontSize = if (compact) 13.sp else 14.sp)",
                "fun f(fontSize: TextUnit = 15.sp) = fontSize",
                "val d = Text(",
                "    fontSize = when {",
                "        compact -> 12.sp",
                "        else -> 14.sp",
                "    }",
                ")",
                "val c = Text(style = MaterialTheme.typography.bodyMedium)",
            ]) + "\n",
        )
        res = run_gate(root, "--strict")
        assert res.returncode == 1, res.stdout + res.stderr
        assert res.stdout.count("[REPORT][HARDCODED_FONT_SIZE]") == 4, res.stdout

        # 7. Comments containing Color/fontSize/RoundedCornerShape are stripped and ignored.
        write_sample(
            root,
            "\n".join([
                "// Color(0xFF123456) RoundedCornerShape(12.dp) fontSize = 14.sp",
                "/* Color(0xFF654321)",
                "   fontSize = 16.sp */",
                "val clean = MaterialTheme.colorScheme.surface",
            ]) + "\n",
        )
        res = run_gate(root, "--strict")
        assert res.returncode == 0, res.stdout + res.stderr
        assert "发现 0 条待核查项" in res.stdout, res.stdout

        # 8. --write-baseline + --baseline regression check.
        write_sample(root, "val x = RoundedCornerShape(16.dp)\n")
        baseline = (root / "baseline.json").resolve()
        res = run_gate(root, "--write-baseline", str(baseline))
        assert res.returncode == 0, res.stdout + res.stderr
        data = json.loads(baseline.read_text(encoding="utf-8"))
        assert len(data) == 1, data

        res = run_gate(root, "--baseline", str(baseline))
        assert res.returncode == 0, res.stdout + res.stderr
        assert "新增回归 0 条" in res.stdout, res.stdout

        write_sample(root, "val x = RoundedCornerShape(16.dp)\nval y = Color(0xFF010203)\n")
        res = run_gate(root, "--baseline", str(baseline))
        assert res.returncode == 1, res.stdout + res.stderr
        assert "[REGRESSION][HARDCODED_COLOR]" in res.stdout, res.stdout
        assert "新增回归 1 条" in res.stdout, res.stdout

    print("[PASS] tools/test_check_visual_tokens.py: all 8 test groups passed.")
    return 0


if __name__ == "__main__":
    sys.exit(main())
