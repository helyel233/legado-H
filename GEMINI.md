# GEMINI.md

本文件只是入口指针，**不承载规则**，避免与 `AGENTS.md` 漂移。

- 工作区规则（构建、静态门禁、备份不变量）：读 [`AGENTS.md`](AGENTS.md)。
- **跨 harness 工作台账（开工前必读、收尾前必更新）**：
  [`docs/agent-work-ledger.md`](docs/agent-work-ledger.md) —— 全项目所有 agent 共享的
  「谁在做什么」唯一状态源。认领者写 `gemini:<会话或任务标识>` 或 `antigravity:<...>`。

校验：`python3 tools/check_work_ledger.py`
