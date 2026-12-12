---
description: 强制读写项目工作台账 docs/agent-work-ledger.md（跨 harness 状态追踪）
trigger: always_on
---

# 工作台账（强制）

本项目的「谁在做什么」只有一份真相：**`docs/agent-work-ledger.md`**。

**开工前**：读它，找到你的工作项；若 `认领者` 是 `未认领`，先填 `<harness>:<标识>`
（Antigravity 用 `antigravity:<会话或任务标识>`），`状态` 改 `进行中`，`最后更新` 写今天。

**收尾前**：`状态` 推进到 `待评审` 或 `完成`，在 `产物 / 证据` 填 commit / PR / 报告路径，
`最后更新` 写今天；台账改动与本批改动放在同一个提交里。

**不要**自造状态值、**不要**改别人的认领（先按台账 §4 冲突规则协商）。

## 测试角色纪律（强制）

运动员 ≠ 裁判：写代码的一方不得给自己做 review/验收/发版签字。进入 review/验收/发版前，
按 [`docs/harness-test-contract.md`](../../docs/harness-test-contract.md) 过自检五问与 R-1..R-7 红线
（可执行摘要见 `harness-test-contract` skill）；命中红线必须停下按 §5 模板询问用户，仅用户明确坚持时按 §6 留痕执行。

本项目的其余规则（构建、静态门禁、备份不变量）见根目录 `AGENTS.md`；
`docs/agent-work-ledger.md` 不重复它们。
