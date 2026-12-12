#!/usr/bin/env python3
"""Unit tests for tools/check_work_ledger.py."""

from __future__ import annotations

import datetime as dt
import sys
import unittest
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parent))
import check_work_ledger as ledger


def _item(**overrides: str) -> dict[str, str]:
    base = {
        "ID": "TEST-1",
        "工作项": "示例任务",
        "状态": "进行中",
        "认领者": "dsh:lead",
        "最后更新": "2026-12-10",
        "产物 / 证据": "commit abc123",
        "来源": "docs/agent-work-ledger.md",
    }
    base.update(overrides)
    return base


class CheckWorkLedgerTest(unittest.TestCase):
    def test_split_row_preserves_escaped_pipe(self) -> None:
        cells = ledger.split_row(r"| ID | a \| b | 完成 |")
        self.assertEqual(cells, ["ID", "a | b", "完成"])

    def test_done_requires_owner_and_optional_owner_validates_format(self) -> None:
        problems: list[str] = []
        ledger.check_items(
            [
                _item(ID="DONE-NO-OWNER", 状态="完成", 认领者="未认领"),
                _item(ID="TODO-BAD-OWNER", 状态="待开始", 认领者="bad_owner"),
                _item(ID="TODO-UNOWNED", 状态="待开始", 认领者="未认领"),
            ],
            problems,
        )
        self.assertEqual(len(problems), 2)
        self.assertIn("DONE-NO-OWNER", problems[0])
        self.assertIn("TODO-BAD-OWNER", problems[1])

    def test_date_allows_utc_plus_14_and_rejects_beyond(self) -> None:
        max_valid = dt.datetime.now(dt.timezone(dt.timedelta(hours=14))).date()
        too_future = max_valid + dt.timedelta(days=1)

        problems: list[str] = []
        ledger.check_items(
            [
                _item(ID="DATE-OK", 最后更新=max_valid.isoformat()),
                _item(ID="DATE-FUTURE", 最后更新=too_future.isoformat()),
            ],
            problems,
        )
        self.assertEqual(len(problems), 1)
        self.assertIn("DATE-FUTURE", problems[0])

    def test_check_sources_rejects_absolute_escape_and_untracked(self) -> None:
        tracked = {"docs/agent-work-ledger.md"}
        problems: list[str] = []
        checked = ledger.check_sources(
            [
                _item(ID="SRC-OK", 来源="docs/agent-work-ledger.md"),
                _item(ID="SRC-ABS", 来源="/etc/hosts"),
                _item(ID="SRC-ESC", 来源="../outside.md"),
                _item(ID="SRC-UNTRACKED", 来源="tools/check_work_ledger.py"),
            ],
            problems,
            tracked,
        )
        self.assertEqual(checked, 4)
        self.assertEqual(len(problems), 3)
        self.assertTrue(any("SRC-ABS" in p and "相对路径" in p for p in problems))
        self.assertTrue(any("SRC-ESC" in p and "越出仓库根目录" in p for p in problems))
        self.assertTrue(any("SRC-UNTRACKED" in p and "尚未入库" in p for p in problems))

    def test_check_wiring_requires_ledger_and_test_contract(self) -> None:
        problems: list[str] = []
        wired = ledger.check_wiring(problems)
        self.assertEqual(problems, [])
        self.assertEqual(wired, ledger.WIRING_FILES)


if __name__ == "__main__":
    unittest.main()
