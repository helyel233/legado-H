# G2 挂起小任务：`Restore` 纯策略抽离（待真机验收窗口）

> **状态**：`搁置`（对应台账 `G2-RESTORE`）。本任务单仅引用文件名与符号名，不写死行号；动工前须用 `grep -n` 实测符号位置。

## 目标文件

- `app/src/main/java/io/legado/app/help/storage/Restore.kt`（约 2760 行）

## 可抽离符号（全部零外部引用，已由 `grep -rn` 核实）

- `mergeWithIdRemap`
- `mergeBatchByNaturalKey`
- 9 个 `*NaturalKey` 函数
- `sanitizeBookJson`
- `sanitizeReadConfigJson`
- `isValidLocalDateJson`
- `getIntOrNull`
- `readConfigBgFileName`
- `remapFilePathByName`

## 预期效果

- 预期净减：约 **204 行**。
- **不以「移出 1200 行基线」为目标**：抽离后 `Restore.kt` 仍约 2556 行，仅通过 `tools/check_file_size.py --update` 下调 `tools/file_size_baseline.json` 中的对应行数上限。

## 必须同步处理的连带项

1. `mergeBatchByNaturalKey` 依赖 `Restore` 内的私有常量 `RESTORE_INSERT_BATCH_SIZE`（`private const`），逐字搬移会报 unresolved reference，必须同步调整可见性或迁入目标策略对象并复用。
2. `Restore` 内部约 **28 处**对上述符号的调用点必须同步改写为限定调用。

## 阻塞条件（为什么当前搁置）

- `Restore.kt` 属于备份与恢复核心链路（Phase1 覆盖磁盘 / Phase2 单事务整库回滚 / Phase3 偏好收口），任何语义漂移都会造成用户数据损坏。
- 按 2026-12-14 用户决策：**必须具备完整真机验收窗口后才允许开工**，当前保持冻结，不得提前动工。
