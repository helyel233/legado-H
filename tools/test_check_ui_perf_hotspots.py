#!/usr/bin/env python3
"""Self-check tests for tools/check_ui_perf_hotspots.py."""

from __future__ import annotations

import subprocess
import sys
import tempfile
from pathlib import Path

SCRIPT = Path(__file__).resolve().parent / "check_ui_perf_hotspots.py"
APP_REL = Path("app/src/main/java/io/legado/app")


def run_gate(root: Path) -> subprocess.CompletedProcess[str]:
    return subprocess.run(
        [sys.executable, str(SCRIPT), "--root", str(root), "--strict"],
        capture_output=True,
        text=True,
    )


def write_sample(root: Path, rel_name: str, content: str) -> Path:
    sample = root / APP_REL / rel_name
    sample.parent.mkdir(parents=True, exist_ok=True)
    sample.write_text(content, encoding="utf-8")
    return sample


def main() -> int:
    with tempfile.TemporaryDirectory() as tmp:
        root = Path(tmp)

        # 1. REMEMBER_APP_DB catches remember(key) { appDb... } inside ui/.
        write_sample(
            root,
            "ui/SampleScreen.kt",
            "val x = remember(id) { appDb.bookDao.getBook(id) }\n",
        )
        res = run_gate(root)
        assert res.returncode == 1, res.stdout + res.stderr
        assert "[REMEMBER_APP_DB]" in res.stdout, res.stdout

        # 2. perf-token-ignore on preceding line exempts REMEMBER_APP_DB.
        write_sample(
            root,
            "ui/SampleScreen.kt",
            "// perf-token-ignore: test\nval x = remember { appDb.bookDao.all }\n",
        )
        res = run_gate(root)
        assert res.returncode == 0, res.stdout + res.stderr

        # 3. RAW_SIMPLE_DATE_FORMAT catches direct call and Kotlin ${...} interpolation.
        write_sample(
            root,
            "utils/SampleTime.kt",
            'val a = SimpleDateFormat("HH:mm")\nval b = "${SimpleDateFormat("yyyy-MM-dd")}"\n',
        )
        res = run_gate(root)
        assert res.returncode == 1, res.stdout + res.stderr
        assert res.stdout.count("[RAW_SIMPLE_DATE_FORMAT]") == 2, res.stdout

        # 4. Whitelisted DateFormatPool.kt and string literals (non-interpolated) pass.
        write_sample(
            root,
            "utils/SampleTime.kt",
            'val literal = "SimpleDateFormat(HH:mm)"\n',
        )
        write_sample(
            root,
            "utils/DateFormatPool.kt",
            'val f = SimpleDateFormat("HH:mm")\n',
        )
        res = run_gate(root)
        assert res.returncode == 0, res.stdout + res.stderr

        # 5. perf-token-ignore on same line exempts RAW_SIMPLE_DATE_FORMAT.
        write_sample(
            root,
            "utils/SampleTime.kt",
            'val f = SimpleDateFormat("HH:mm") // perf-token-ignore: legacy\n',
        )
        res = run_gate(root)
        assert res.returncode == 0, res.stdout + res.stderr

    print("[PASS] tools/test_check_ui_perf_hotspots.py: all 5 cases passed.")
    return 0


if __name__ == "__main__":
    sys.exit(main())
