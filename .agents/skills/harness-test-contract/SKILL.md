---
name: harness-test-contract
version: 1.0.0
display_name: 多 harness 测试分工契约
display_name_en: Multi-Harness Test Contract
description: Use BEFORE any agent (DSH/Antigravity/Copilot/Codex/Claude/Gemini/WorkBuddy/…) reviews, verifies or releases code in a multi-harness flow, or when the same party is about to both write and referee. Enforces the test pipeline order (compile→gates→unit→integration→full regression→E2E→benchmark→smoke), the four-role separation, and HARD-STOPS on self-review ("athlete = referee"): stop, show the standard prompt, and wait for explicit human confirmation before proceeding. Trigger: deciding which tests to run after coding; doing review/acceptance/release; spotting that the author is also the judge.
description_zh: 多 harness 测试分工契约。写完代码决定跑哪些测试、做 review/验收/发版、或发现「写代码的人自己去审/去验/去发版」时加载。强制测试流水线顺序（编译→门禁→单测→集成→全量回归→E2E→基准→冒烟）、四角色不可合并；命中「运动员=裁判」红线必须先停下按标准模板提示并等待用户明确坚持，才允许执行。
description_en: Multi-harness test contract. Load when deciding which tests to run after coding, doing review/acceptance/release, or spotting author-as-judge. Enforces pipeline order, four-role separation, and hard-stops on self-review until the human explicitly overrides.
agent_created: true
---

# 多 harness 测试分工契约

若当前仓库存在 `docs/harness-test-contract.md`，以该文件为权威规范（含项目专属红线与命令映射）；本 Skill 提供跨项目通用的执行摘要。

## 流水线与角色边界

- **流水线（便宜先跑，红灯即停）**：`编译 → 静态门禁 → 定向单测 → 集成 → 全量单测(回归) → E2E/真机 → 基准 → 冒烟/验收`
- **四角色不可合并（换工具可以，合并角色不行）**：
  - **计划者**：定验收标准与测试清单，不改代码、不跑命令
  - **执行者**：编译、门禁、定向单测、提交前全量单测，不审自己
  - **审查者**：独立覆盖「证据真伪 / 逻辑正确 / 需求覆盖」三视角之一，不重复跑全量、不与被审方同身份
  - **发版者**：只守最小安全网（编译 + 门禁 + 全量单测）+ 提交推送 + 产物校验，不做功能/真机验收

## 裁判自检五问（进入 review / 验收 / 发版前逐条答）

1. 这段代码是我（或我这个会话）写的吗？
2. 依据是原始证据（命令原文、输出摘要、原始报告数字）还是执行者自述？
3. 审查方与执行方是不是同一 harness 的同一上下文？
4. 有没有跳过全量单测直接交付/发版？
5. 发版动作有没有超出最小安全网（编译 + 门禁 + 全量单测）？

命中任一通用红线（自审 / 仅凭自述签收 / 跳全量单测 / 发版越界 / 三视角合同一上下文）或仓库 `docs/harness-test-contract.md` 声明的专属红线 → **立即 STOP，输出下方模板并等待用户回复**：

```text
⚠️ 测试角色冲突：运动员与裁判是同一人

- 执行方：<harness:会话>
- 裁判方：<同一方 / 同一上下文 / 仅凭其自述>
- 命中红线：R-<n> <简述>
- 风险：<一句话，说明本次审查/验收为何不具独立性>

请选择：
  A) 换独立方（推荐：<具体建议>）
  B) 我坚持合并执行 —— 我会在交付物与台账里标注「用户授权合并」
  C) 取消
```

**仅当用户明确选 B 才可继续**，且必须在交付物或工作台账「产物 / 证据」列留痕：

```text
[角色合并] <YYYY-MM-DD> 用户明确授权 <harness:会话> 自审（命中 R-<n>，已告知风险）
```

## 交接证据标准（缺一不可）

1. **命令原文**（可复现）
2. **输出摘要**（通过/失败/耗时）
3. **原始报告数字**（如 JUnit XML 的 tests/failures/errors/skipped）

只交「我跑过了/全绿」的不得签收。
