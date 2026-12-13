#!/usr/bin/env python3
"""Self-check tests for tools/check_file_size.py."""

from __future__ import annotations

import json
import subprocess
import sys
import tempfile
from pathlib import Path

SCRIPT = Path(__file__).resolve().parent / "check_file_size.py"


def run_gate(root: Path, *extra: str) -> subprocess.CompletedProcess[str]:
    return subprocess.run(
        [
            sys.executable,
            str(SCRIPT),
            "--root",
            str(root),
            "--scan-dir",
            "src",
            "--baseline",
            "baseline.json",
            *extra,
        ],
        capture_output=True,
        text=True,
    )


def write_lines(path: Path, count: int) -> None:
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_text("\n".join(["// line"] * count) + "\n", encoding="utf-8")


def main() -> int:
    with tempfile.TemporaryDirectory() as tmp:
        root = Path(tmp)
        big = root / "src" / "Big.kt"
        small = root / "src" / "Small.kt"
        write_lines(big, 1300)
        write_lines(small, 200)

        # 1. --write-baseline records only > max_lines files, and subsequent check passes.
        res = run_gate(root, "--write-baseline")
        assert res.returncode == 0, res.stdout + res.stderr
        data = json.loads((root / "baseline.json").read_text(encoding="utf-8"))
        assert data["max_lines"] == 1200
        assert data["files"] == {"src/Big.kt": 1300}
        assert run_gate(root).returncode == 0

        # 2. Growing a baselined file by +1 fails.
        write_lines(big, 1301)
        res = run_gate(root)
        assert res.returncode == 1, "expected violation when baselined file grows"
        assert "src/Big.kt 1301 > 1300 (+1)" in res.stdout
        write_lines(big, 1300)

        # 3. Unregistered file > max_lines fails.
        unregistered = root / "src" / "NewGiant.kt"
        write_lines(unregistered, 1300)
        res = run_gate(root)
        assert res.returncode == 1, "expected violation for unregistered giant file"
        assert "src/NewGiant.kt 1300 > 1200 (unregistered, +100)" in res.stdout
        unregistered.unlink()

        # 4. --update drops files that shrank to <= max_lines so they aren't locked below ceiling.
        write_lines(big, 900)
        assert run_gate(root, "--update").returncode == 0
        data = json.loads((root / "baseline.json").read_text(encoding="utf-8"))
        assert data["files"] == {}, f"expected graduated file removed, got {data['files']}"
        write_lines(big, 910)
        assert run_gate(root).returncode == 0, "graduated file under max_lines should pass"

        # 5. Check mode respects max_lines stored in baseline JSON when CLI omits --max-lines.
        (root / "baseline.json").write_text(
            json.dumps({"max_lines": 500, "files": {}}) + "\n",
            encoding="utf-8",
        )
        res = run_gate(root)
        assert res.returncode == 1, "expected violation against baseline JSON max_lines=500"
        assert "src/Big.kt 910 > 500" in res.stdout

    print("[PASS] tools/test_check_file_size.py: all 5 cases passed.")
    return 0


if __name__ == "__main__":
    sys.exit(main())
