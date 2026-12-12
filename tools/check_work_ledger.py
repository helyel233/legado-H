#!/usr/bin/env python3
"""跨 harness 工作台账（docs/agent-work-ledger.md）结构与接线校验。

这个脚本只做两件事：
1. 校验台账本身的表格结构（列头、ID 唯一性、状态取值、日期、认领者、产物完整性）；
2. 校验「各 harness 的入口文件是否仍指向台账」——防止有人把接线静默删掉，
   那样台账就会退化成一份没人读的散文。

不校验「你今天有没有更新台账」——那件事只能靠规则约束，靠脚本只能误报。

用法：
    python3 tools/check_work_ledger.py
    python3 tools/check_work_ledger.py --quiet
    python3 tools/check_work_ledger.py --file docs/agent-work-ledger.md

退出码：0 = 通过；1 = 台账不合法。
"""

from __future__ import annotations

import argparse
import datetime as dt
import re
import subprocess
import sys
from pathlib import Path

REPO_ROOT = Path(__file__).resolve().parent.parent

LEDGER_REL = "docs/agent-work-ledger.md"
BEGIN_MARK = "<!-- ledger:workitems:begin -->"
END_MARK = "<!-- ledger:workitems:end -->"

EXPECTED_HEADERS = [
    "ID",
    "工作项",
    "状态",
    "认领者",
    "最后更新",
    "产物 / 证据",
    "来源",
]

STATUSES = {
    "待开始",
    "进行中",
    "待评审",
    "变更中",
    "阻塞",
    "待确认",
    "完成",
    "搁置",
}
# 这些状态意味着「有人（或本该有人）在负责」
ACTIVE_STATUSES = {"进行中", "待评审", "变更中", "阻塞"}
# 这些状态必须填合法认领者
OWNER_REQUIRED = ACTIVE_STATUSES | {"完成"}
# 这些状态必须有可验收的产物
ARTIFACT_REQUIRED = {"待评审", "完成"}
# 这些状态不允许挂认领者
UNOWNED_STATUSES = {"待确认"}

OWNER_RE = re.compile(
    r"^(dsh|antigravity|workbuddy|codex|claude|gemini|copilot|cursor|human):.+$"
)
ID_RE = re.compile(r"^[A-Z][A-Z0-9]*(?:-[A-Z0-9]+)*$")
DATE_RE = re.compile(r"^\d{4}-\d{2}-\d{2}$")
EMPTY_CELLS = {"", "—", "-", "–", "N/A", "n/a"}

# 各 harness 会自动加载的入口文件；每个都必须仍然指向台账与测试分工契约。
WIRING_FILES = [
    "AGENTS.md",
    ".agents/rules/work-ledger.md",
    "CLAUDE.md",
    "GEMINI.md",
    ".github/copilot-instructions.md",
]
WIRING_NEEDLE = "docs/agent-work-ledger.md"
WIRING_NEEDLES = (WIRING_NEEDLE, "docs/harness-test-contract.md")


def norm(cell: str) -> str:
    """归一化单元格：去首尾空白、合并内部空白。"""
    return re.sub(r"\s+", " ", cell.strip())


def split_row(line: str) -> list[str] | None:
    stripped = line.strip()
    if not (stripped.startswith("|") and stripped.endswith("|")):
        return None
    parts = re.split(r"(?<!\\)\|", stripped[1:-1])
    return [norm(c.replace(r"\|", "|")) for c in parts]


def is_separator(cells: list[str]) -> bool:
    """判断 markdown 表格的分隔行（|---|---|）。"""
    if not cells:
        return False
    return all(re.fullmatch(r":?-{2,}:?", c.replace(" ", "")) for c in cells)


def parse_workitems(text: str, problems: list[str]) -> list[dict[str, str]]:
    if BEGIN_MARK not in text or END_MARK not in text:
        problems.append(
            f"缺少台账标记：需要 `{BEGIN_MARK}` 与 `{END_MARK}` —— "
            "校验器靠这两个标记定位工作项表，不要删。"
        )
        return []

    body = text.split(BEGIN_MARK, 1)[1].split(END_MARK, 1)[0]
    rows: list[list[str]] = []
    for raw in body.splitlines():
        cells = split_row(raw)
        if cells is not None:
            rows.append(cells)

    if not rows:
        problems.append("工作项表为空：至少保留一条工作项。")
        return []

    headers = rows[0]
    if headers != EXPECTED_HEADERS:
        problems.append(
            "列头不匹配：\n"
            f"    期望 {EXPECTED_HEADERS}\n"
            f"    实际 {headers}"
        )
        return []

    data_rows = rows[1:]
    if data_rows and is_separator(data_rows[0]):
        data_rows = data_rows[1:]

    items: list[dict[str, str]] = []
    for cells in data_rows:
        if len(cells) != len(EXPECTED_HEADERS):
            problems.append(
                f"列数不对（{len(cells)} 列 ≠ {len(EXPECTED_HEADERS)} 列）：| {' | '.join(cells)} |"
            )
            continue
        items.append(dict(zip(EXPECTED_HEADERS, cells)))
    return items


def check_items(items: list[dict[str, str]], problems: list[str]) -> None:
    seen: dict[str, int] = {}
    # 容忍东半球与 UTC CI 之间的日期差（全球时区最大到 UTC+14）
    max_valid_date = dt.datetime.now(dt.timezone(dt.timedelta(hours=14))).date()

    for idx, item in enumerate(items, start=2):
        ident = item["ID"]
        where = f"第 {idx} 行"

        # ID
        if not ID_RE.match(ident):
            problems.append(f"{where}：ID `{ident}` 不合法（形如 XML-W1 / UI-CONV，大写字母数字与连字符）")
        if ident in seen:
            problems.append(f"{where}：ID `{ident}` 与第 {seen[ident]} 行重复")
        seen.setdefault(ident, idx)

        label = f"{ident}（{where}）"

        # 状态
        status = item["状态"]
        if status not in STATUSES:
            problems.append(f"{label}：状态 `{status}` 不在取值集合内 {sorted(STATUSES)}")
            continue  # 后续规则依赖状态，跳过

        # 日期
        date_text = item["最后更新"]
        if not DATE_RE.match(date_text):
            problems.append(f"{label}：最后更新 `{date_text}` 不是 YYYY-MM-DD")
        else:
            try:
                parsed = dt.date.fromisoformat(date_text)
            except ValueError:
                problems.append(f"{label}：最后更新 `{date_text}` 不是合法日期")
            else:
                if parsed > max_valid_date:
                    problems.append(f"{label}：最后更新 `{date_text}` 在未来（当前最大合法日期 {max_valid_date}）")

        # 认领者
        owner = item["认领者"]
        if status in OWNER_REQUIRED:
            if owner in EMPTY_CELLS or owner == "未认领":
                problems.append(
                    f"{label}：状态 `{status}` 必须写明认领者（`harness:标识`），当前是 `{owner}`"
                )
            elif not OWNER_RE.match(owner):
                problems.append(
                    f"{label}：认领者 `{owner}` 格式不对，应为 `harness:标识`，"
                    "harness ∈ dsh/antigravity/workbuddy/codex/claude/gemini/copilot/cursor/human"
                )
        elif status in UNOWNED_STATUSES:
            if owner not in EMPTY_CELLS and owner != "未认领":
                problems.append(
                    f"{label}：状态 `待确认` 表示等人拍板，不应挂认领者（当前 `{owner}`）"
                )
        elif owner not in EMPTY_CELLS and owner != "未认领" and not OWNER_RE.match(owner):
            problems.append(
                f"{label}：认领者 `{owner}` 格式不对，应为 `harness:标识`，"
                "harness ∈ dsh/antigravity/workbuddy/codex/claude/gemini/copilot/cursor/human"
            )

        # 产物
        if status in ARTIFACT_REQUIRED and item["产物 / 证据"] in EMPTY_CELLS:
            problems.append(f"{label}：状态 `{status}` 必须在产物列写 commit / PR / 报告路径")

        # 工作项文字
        if not item["工作项"]:
            problems.append(f"{label}：工作项为空")


def git_tracked_relpaths() -> set[str] | None:
    """已入库（git 索引已跟踪）的相对路径集合；git 不可用时返回 None。"""
    try:
        proc = subprocess.run(
            ["git", "-C", str(REPO_ROOT), "ls-files", "-z"],
            capture_output=True,
            check=True,
        )
    except (OSError, subprocess.CalledProcessError):
        return None
    return {p for p in proc.stdout.decode("utf-8", "replace").split("\0") if p}


def check_sources(
    items: list[dict[str, str]],
    problems: list[str],
    tracked: set[str] | None,
) -> int:
    """`来源` 列必须指向真实存在、且**已入库**的文件。

    只查「文件存在」不够：未跟踪的文件在全新 clone 上并不存在，
    台账的「来源」就成了死链——别的 harness 拉下来根本点不开。
    """
    checked = 0
    for item in items:
        src = item["来源"]
        if src in EMPTY_CELLS:
            continue
        checked += 1
        label = f"{item['ID']}（来源）"
        src_path = Path(src)
        if src_path.is_absolute():
            problems.append(f"{label}：`{src}` 必须是仓库相对路径")
            continue
        resolved = (REPO_ROOT / src_path).resolve()
        if not resolved.is_relative_to(REPO_ROOT):
            problems.append(f"{label}：`{src}` 越出仓库根目录")
            continue
        if not resolved.is_file():
            problems.append(f"{label}：`{src}` 不存在")
            continue
        if tracked is not None and src not in tracked:
            problems.append(
                f"{label}：`{src}` 尚未入库（git 未跟踪），全新 clone 上是死链 —— "
                "先 git add 并与台账同批提交"
            )
    return checked


def check_wiring(problems: list[str]) -> list[str]:
    ok_files: list[str] = []
    for rel in WIRING_FILES:
        path = REPO_ROOT / rel
        if not path.is_file():
            problems.append(f"接线缺失：`{rel}` 不存在（harness 入口文件被删了？）")
            continue
        content = path.read_text(encoding="utf-8")
        missing = [needle for needle in WIRING_NEEDLES if needle not in content]
        if missing:
            problems.append(f"接线断裂：`{rel}` 里找不到 {', '.join(f'`{m}`' for m in missing)}")
            continue
        ok_files.append(rel)
    return ok_files


def main() -> int:
    parser = argparse.ArgumentParser(description="校验跨 harness 工作台账")
    parser.add_argument("--file", default=LEDGER_REL, help=f"台账路径（默认 {LEDGER_REL}）")
    parser.add_argument("--quiet", action="store_true", help="只输出结论行")
    parser.add_argument(
        "--skip-wiring",
        action="store_true",
        help="跳过各 harness 入口文件自检（仅排查台账本身时用）",
    )
    parser.add_argument(
        "--skip-sources",
        action="store_true",
        help="跳过「来源」列的入库校验（仅排查台账本身时用）",
    )
    args = parser.parse_args()

    ledger_path = Path(args.file)
    if not ledger_path.is_absolute():
        ledger_path = REPO_ROOT / ledger_path

    problems: list[str] = []
    items: list[dict[str, str]] = []
    sources = 0
    tracked: set[str] | None = None
    if not ledger_path.is_file():
        problems.append(f"台账文件不存在：{ledger_path}")
    else:
        items = parse_workitems(ledger_path.read_text(encoding="utf-8"), problems)
        check_items(items, problems)
        if not args.skip_sources:
            tracked = git_tracked_relpaths()
            sources = check_sources(items, problems, tracked)

    wired = [] if args.skip_wiring else check_wiring(problems)

    for line in problems:
        print(f"[LEDGER][FAIL] {line}")

    if problems:
        print(f"[LEDGER] 校验失败：{len(problems)} 处问题，文件 {args.file}")
        return 1

    counts: dict[str, int] = {}
    for item in items:
        counts[item["状态"]] = counts.get(item["状态"], 0) + 1
    summary = " / ".join(f"{k} {v}" for k, v in sorted(counts.items()))
    if args.skip_sources:
        sources_text = "来源校验已跳过（--skip-sources）"
    elif tracked is None:
        sources_text = f"来源 {sources} 条均存在（git 不可用，未校验入库状态）"
    else:
        sources_text = f"来源 {sources} 条均存在且已入库"
    print(
        f"[PASS] 工作台账校验通过：{len(items)} 个工作项（{summary}）；"
        f"{sources_text}；"
        f"接线 {len(wired)} 个 harness 入口文件均指向 {WIRING_NEEDLE}"
    )
    return 0


if __name__ == "__main__":
    sys.exit(main())
