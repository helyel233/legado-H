# GitHub Copilot instructions (legado-H)

> 这里只做指针，规则本体在 `AGENTS.md`；工作状态在 `docs/agent-work-ledger.md`。

- **工作区规则**：读仓库根目录 [`AGENTS.md`](../AGENTS.md)（构建命令、静态门禁清单、
  备份/恢复不变量、字符串本地化要求）。
- **工作台账（强制）**：读 [`docs/agent-work-ledger.md`](../docs/agent-work-ledger.md)。
  开工前认领你的工作项并置为 `进行中`，收尾前推进状态并把 commit / PR 写进 `产物 / 证据`。
  认领者写 `copilot:<标识>`。只读不改等于没参与。
- 私有记忆（各 harness 自带的 memory）跨 harness 不可见，**不能**代替台账。
- **测试角色纪律（运动员 ≠ 裁判）**：写代码的一方不得给自己做 review/验收/发版签字；命中红线必须停下按模板询问用户并留痕。
  细则见 [`docs/harness-test-contract.md`](../docs/harness-test-contract.md)（可执行摘要见 `harness-test-contract` skill）。

校验：`python3 tools/check_work_ledger.py`
