# 资源包 180MB 上传与分层增量方案（v5）

> 与 [backup-split-and-robustness-plan.md](./backup-split-and-robustness-plan.md)（v3 基线：参数包/资源包独立化与链路健壮性修复）互补。本稿聚焦**资源包穿不过通道上限**与**改一张图不重传整层**。

## 0. 修订记录

### v4 → v5（2026-11-30，按二次 `/ponytail-review` 收口）

1. **§3.5 陈旧包清理收紧边界**：改为本轮全部应传层均成功后执行一次；用精确正则区分带后缀与无后缀（防空设备名串删其他设备）；自动清理仅删同设备旧单包 `backup_assets-<device>.zip` 与已废弃层名，**绝不自动删用户主动关闭的 L4 历史包**；设备改名遗留的旧后缀包按跨设备处理，不自动删（对齐 §8.2 #7）。
2. **§5 `appThemeKits` 移出真 `overlay` 组**：虽然调用 `restorePackageDirectory`（`:1641`），但其全部方案索引都在单个 `kits.json`（`AppearanceKitManager.indexFile`），`copyDir` 仍会整文件覆盖导致本地方案从列表消失；归入单索引覆盖组，并从 §5.3 CHANGELOG 文案移除"外观套件"。
3. **§3.8 保留 `backupAssetsSeparately` 开关**：不强制锁死开启，避免误伤本地单包归档、S3 直连和小体积用户；改为关闭状态下超阈值或上传报 413 时给出明确失败提示并引导开启独立资源包。

### v3 → v4

1. 保留 §1.3 递归统计（`walkTopDown()`）；§3.4 记账重置改为建议删除（`Restore.kt:578-579`、`:803-804`）；纠正清理函数名为 `AppCloudStorage.deleteOldBackups`（`:303`）；澄清现状为 7 类 journal 替换 + 8 类已是 `copyDir` 叠加；修正 §7.1 `S3Signer` 跨 2 文件约 10 行工程量；新增 §3.7 部分失败汇总语义。

### v2 → v3
- §1.3 取证脚本修目录统计 bug；补新旧包共存优先级；`readMenuIcons` 从 L4 挪入 L2（主包 `readMenuCustomButtons.json` 引用，默认关闭会丢图标）；补 `Restore` 记账重置点；收敛 overlay 边界并删掉多余 `PreferKey`；`S3Signer` 改流式 SHA-256 而非 `UNSIGNED-PAYLOAD`。

### v1 → v2
- 校正前提：通道是自建 Workers WebDAV 网关 + R2（不切 S3 直连），180MB 当下已超限，先取证再分层，暂不上全新格式。
- 淘汰方案 B（WebDAV 下 2000+ 平铺对象打崩列目录/dedupe）；方案 A 降为第二步可选演进；砍掉自动分卷与 `size + mtime` 缓存；补齐按层 dedupe 记账与两阶段本地形态。

---

## 1. 前提校正

### 1.1 通道事实

| 项 | 值 |
|---|---|
| 云端 | 自建 WebDAV 服务，部署在 Cloudflare Workers，bucket 用 R2 |
| 协议 | WebDAV（`PUT` / `PROPFIND` / `MOVE`），无分片语义 |
| 单次请求体上限 | **由 Workers 网关决定，100MB 量级**（与 R2 原生 S3 单 PUT 5GB 无关） |
| 资源包实测体积 | **180MB**（单文件） |
| 已确认的方向 | 不做 S3 直连，优化对象是 **WebDAV 这条链路** |

结论：**"180MB 单 zip"这条路在当前网关上走不通，与增量与否无关。** 这决定了顺序——先让体积可分次通过，再谈"少传"。

### 1.2 一个必须先排除的误判

180MB > 100MB，理论上 `PUT` 会拿到 413（或网关自定义错误）。但现有代码有多层 `runCatching` + 失败只 toast，用户侧表现可能是"备份成功但资源没上去"。所以**不要从"备份按钮没报错"推断资源包已上传**。

### 1.3 先取证，再动手（半天）

1. 触发一次带资源包的备份，查 `AppLog` 里资源包上传那条的响应码 / 异常类型。要点：是 413、连接被重置，还是写入后 size 对不上。
2. 在 `collectArtAndMediaSources()` 返回后临时加 10 行聚合日志，拿到**按 `entryRoot` 的真实字节分布**（`ZipSource.file` 可能是目录，必须递归累加）：

```kotlin
val sources = collectArtAndMediaSources(context)
sources.groupBy { it.entryRoot }
    .mapValues { (_, list) ->
        list.sumOf { src ->
            src.file.walkTopDown().filter { it.isFile }.sumOf { it.length() }
        }
    }
    .toList().sortedByDescending { it.second }
    .forEach { (root, bytes) -> AppLog.d("assets-size", "$root = ${bytes / 1024 / 1024}MB") }
```

3. 顺手确认云端是否存在一个 180MB 的 `backup_assets*.zip`（若存在且能下载，说明网关上限比假设宽，分层优先级可降）。

**这三步的产出直接决定 §3 的切法**。不要跳过。

---

## 2. 三个被推翻的假设

### 2.1 方案 B（CAS 逐文件 blob 池）不适用于 WebDAV

v1 说 B"代码量最少、零临时空间"，只把频控写成"三阶风险"。实际成本被低估：

- 2000+ 个 `assets_blobs/<sha256>` 平铺对象，每次备份都要判断哪些已存在 → 要么 `PROPFIND` 整目录（一次拿回 2000 条，解析成本高），要么逐文件 `HEAD`（2000 次往返）。
- 现有 `assetsBackupExists` 的语义是"一次 `listFiles` 看名字"（`AppCloudStorage.kt:265-277`），分层后仍然是常量级往返；换 B 就变成数千级，**先崩的是 dedupe 与"恢复前检查有没有资源包"这类交互**。
- 坚果云类 WebDAV 还有单目录 700 文件上限，得再加 `blobs/ab/cd/<hash>` 分片，写侧/列侧/GC 三处都要改。

**判定：出局。** 不是"以后再优化"的问题，是协议不匹配。

### 2.2 "只解压缺失条目到落点"在现有代码里不成立

`Restore.restorePackageDirectory`（定义 `Restore.kt:1475`）走 `AdvancedTitleDirectoryRestorer` + `verifyEquivalent(sourceDir, target)`：**把目标目录整体替换成源目录**（带 journal 与回滚），再做等价校验。喂给它一棵"只含缺失文件"的树，结果是目标目录被替换成这棵树，其余已有文件全丢。

因此任何"按条目补齐"的方案，落地形态只能是：

```
下载所需条目 → 解压到暂存目录 → 重建一棵"本机现状 + 缺失文件"的完整树
            → 交给 Restore.restore(assetsOnly = true)
```

代价要认：**暂存树磁盘峰值 ≈ 全量**，A 方案宣称的"零临时空间"在 WebDAV 上不成立。若真要省空间，得把 12 个 `restore*` 改成接受"blob 源"，属于大改，不在本方案范围。

### 2.3 不做 `size + mtime` 缓存

现有指纹函数（`AssetsBackupManager.kt:497-518`，常量 `:74`）对 ≤256KB 文件算内容哈希、大文件只用 `length:lastModified`——这在**判断"要不要整体传一次"**的场景可以接受（错了就多重传一次），但作为**逐文件 blob 的寻址依据**不可接受：同 size 同 mtime 不同内容会永久引用错误 blob，远端看起来一切正常，恢复出来是坏图。

第一版规则：**逐文件始终算 SHA-256**。180MB 全量哈希在手机上约数秒到十几秒，作为手动触发的备份可以接受。等有实测数据（文件数、单文件分布、耗时）再考虑缓存，且缓存必须带 `inode + size + mtime + 抽样哈希` 的失效条件。

---

## 3. 第一步：分层（L1–L4）

目标不是"真增量"，而是**让 180MB 拆成 3–4 次可成功的 PUT，且换壁纸只重传一层**。不动 zip 格式、不动恢复路径、不改 manifest。

### 3.1 分层原则

按**变更频率**切，不按业务名切。名字以 `Backup` 里的 `entryRoot` 为准（不是磁盘目录名）。落点建议：新增 `AssetLayer` 枚举 + `AssetLayer.of(entryRoot)`，并让 `Restore.knownAssetEntryNames`（`:217-238`）从同一枚举派生（或加一个覆盖测试），避免"分层清单"与"资源识别清单"两份定义漂移。

### 3.2 分层表

| 层 | entryRoot（`collectArtAndMediaSources` 实际产出） | 冷热 | 说明 |
|---|---|---|---|
| **L1 字体** `fonts` | `fonts`（含阅读字体 / UI 字体 / 标题字体，由 `collectReaderFontSources` 一并写入） | 极冷 | 单个中文字体 10–30MB，最容易单独立顶到上限 |
| **L2 外观** `ui` | `unifiedPackages/art`、`unifiedPackages/cover_slot`、`themePackages`、`navigationBarPackages`、`topBarPackages`、`coverCollections`、`appThemeKits`、`advancedTitlePackages`、`bubblePackages`、`readerAssets`、`readMenuIcons` | 温 | 换主题 / UI 包 / 菜单自定义图标才动（`readMenuIcons` 体积极小且被主包 `readMenuCustomButtons.json` 引用——`Backup.kt:388` 写入、`Restore.kt:2284` 读取——不能放进默认关闭的 L4） |
| **L3 背景与封面** `media` | 10 个背景键目录（`bgImage`、`bgImageN`、`bookInfoBgImage`、`bookInfoBgImageN`、`panelBgImage`、`panelBgImageN`、`topBarBgImage`、`topBarBgImageN`、`welcomeImage`、`welcomeImageDark`）、`bg`、`covers`、`bookCharacterAvatars` | 温偏热，**体积最易失控** | `covers` 可上千张；换一张壁纸只重传这层 |
| **L4 可选大媒体**（开关，默认关） | `ai_images`、`readAloudAudio`、`illustrations` | 热 | 真正的大体积媒体，由 `collectAdditionalMediaSources()` 拆出独立开关控制 |

命名：`backup_assets_<layer>-<device>.zip`，例如 `backup_assets_fonts-Pixel-9.zip`。`ASSETS_BACKUP_PREFIX` 前缀不变，`isAssetsZipName`（`:115`）已是前缀匹配，判定函数本身无需改。

### 3.3 边界规则（关键：不做自动分卷）

- 每层目标 **≤ 80MB**，给网关 100MB 留 20% 余量（WebDAV `PUT` 带 chunked/重试时实际 body 可能略大）。
- **只有当某一层自己超 80MB 时**，才把该层里**最大的 `entryRoot` 摘成独立包**（例：`covers` 若 90MB → `backup_assets_covers-*.zip`）。
- **不引入** `part1/part2` + `meta.json` 那套多卷状态（卷数校验、删多余尾卷、部分卷缺失的告警）。等实测出"单层摘完仍超 80MB"再谈。
- L4 默认关时实际是 3 个包；L3 若摘层则 4 个。

### 3.4 分层不是"改个名字"：dedupe 记账必须跟着改

现有去重是**单值**：

- `LocalConfig.lastAssetsFingerprint`（单 String）、`LocalConfig.lastAssetsTarget`（单 String），使用点 `AssetsBackupManager.kt:210-285`；
- `getAssetsZipFileName()`（`:368`）返回**单个**名字；`localAssetsZipExists()` / `assetsBackupExists()` 都是按单名判断；
- 恢复完成后有**两处**清空这两个字段：`Restore.kt:578-579`（资源包路径）与 `:803-804`（全量路径）。

分层后若不改前三处，L1–L4 依次上传会互相覆盖，**只有最后一层被记账**，其余层每次全量重传。

必须同步改：

1. `getAssetsZipFileName()` → `getAssetsZipNames(): Map<AssetLayer, String>`，保留单名版本用于兼容旧调用。
2. `lastAssetsFingerprint` / `lastAssetsTarget` → 按层存（`Map<layer, value>` 序列化成 JSON 存一个 SP 字段）。
3. `assetsBackupExists` → **一次 `listFiles` 拿回全目录，本地按层比对**（当前实现本来就只有一次 `listFiles`，分层后要避免变成每层一次调用）。
4. `enqueueAsync` 的 `Request` 支持按层收集（L4 关 = 不收集）。**分层只在 `backupAssetsSeparately = true` 时成立，见 §3.8**。
5. **两处记账重置建议直接删除**（`Restore.kt:578-579`、`:803-804`），理由：
   - 恢复若改了文件，指纹（内容/大小/mtime）自然变化，下次备份会照常上传；
   - 恢复若没改文件，跳过上传本来就是对的；
   - 原逻辑只是"保险"，而分层后要做"仅清空本次恢复的层"必须把层集合从 `AppCloudStorage.restore` 一路传进 `restoreLocked`——但所有资源包是解压进同一目录后**只跑一次** `restoreLocked(assetsOnly = true)`（`AppCloudStorage.kt:118-137`），恢复内部拿不到"哪几层"，这个精确清空在当前结构下做不到。
   - 若出于保守仍要保留，就清整张按层 map（两处各一行），**不要**尝试单层精确清理。

   `shortcut: 不做按层精确清空；若将来出现"恢复后该传没传"的实测案例，再把层集合作为参数传入 restoreLocked`

### 3.5 恢复侧配套

- **`filterMatchingAssets` 改为按层返回**（`AppCloudStorage.kt:188-219`）：现在只返回单个名字（`firstNotNullOfOrNull { ... }?.let(::listOf)`），改成"设备后缀 + 层名"生成候选集合并返回多个。
  - 下游**已经就绪，不需要动**：签名本来就是 `List<String>`，`AppCloudStorage.restore(name, assetsFileNames)` 已经 `forEach` 逐个下载并追加解压（`:118-137`），弹窗文案也已 `joinToString("\n")`（`BackupConfigFragment.kt:1157`）。`MainViewModel:264`、`MainActivity:2731`、`BackupConfigFragment:1146/1222` 三处调用方只需（可选）把层名与体积展示得更清楚。
  - 弹窗按层展示（"字体包 24MB / 外观包 8MB"），比文件名可读。
- **严格排斥旧单包**：只要命中任意同设备分层包，就**忽略**云端/本地残留的旧单包 `backup_assets-<suffix>.zip`。依据：`AppCloudStorage.deleteOldBackups`（`:303`）在 `:308` 过滤掉全部 `backup_assets*`，旧包不会被自动删，不排斥就会多下一次 180MB 或让旧包覆盖新层。
- **陈旧包显式清理**（收紧边界）：
  - **触发时机**：本轮**全部应传层都上传成功**后执行一次（不在单层完成时边传边删）。
  - **精确匹配**：用严格正则区分带设备后缀（`^backup_assets_[a-z0-9_]+-<escapedSuffix>\.zip$`）与无后缀（`^backup_assets_[a-z0-9_]+\.zip$`），避免 `webDavDeviceName` 为空时串删其他设备的包。
  - **允许自动删除的范围**：① 同设备后缀的**旧单包** `backup_assets-<suffix>.zip`（或无后缀 `backup_assets.zip`），释放升级前占用的 180MB 配额；② 同设备后缀下、层名**已不在 `AssetLayer.entries` 中**的废弃层包。
  - **禁止自动删除的范围**：① 用户主动关掉 L4 开关后，云端已有的 L4 历史包**不自动删除**；② 跨设备或改设备名遗留的不同后缀包一律不碰（由用户手动清理）。
- **本地 SAF 选包恢复**：用户可能只选其中一层。恢复逻辑接受"资源包不完整"（缺的层即未恢复，不是失败），结果里说明恢复了哪几层。
- `routePackageType` 按 `backup_assets` 前缀判 `ASSETS_ONLY`（`Restore.kt:240`），分层后天然命中。

### 3.6 分层能解决 / 不解决

- **解决**：180MB 单文件传不上去；换壁纸只重传 L3；字体（最大单体）独立，重装 App 后不必重传。
- **不解决**：L3 内部改一张图仍要重打整层（`covers` 若 90MB 就是 90MB）。这正是第二步 A 的动机。

### 3.7 分层后的失败语义

单包时代是"全有全无"，分层后必然出现部分成功：

- 每层独立打包、独立上传、独立记账。L3 失败不影响 L1/L2 已上传的包，下次备份因按层指纹只会重传 L3——这是分层的附带收益，不要用"任一层失败就整体回滚"抵消它。
- UI 必须是**汇总态**：`已备份 3/4 层，背景与封面层失败`，而不是单一 toast。现有 `notifyBackupResult` / `restore_assets_success` 这类单结果文案要相应调整。
- 恢复侧同理：`assetsFileNames` 里的某个包下载失败只记 warning（现有实现已如此，`:129-134`），不要中断主包恢复。

### 3.8 `backupAssetsSeparately = false` 的边界处理

`Backup.kt:539-540`：该开关关闭时，`collectArtAndMediaSources()` 的产物直接进主参数包，不会走分层。

- **保留开关（默认 `true`）**：本地单文件归档、S3 直连、以及资源仅几 MB 的用户关闭该开关打单 `backup.zip` 是合理场景，不能一刀切禁用。
- **显式失败引导**：关闭状态下若 WebDAV 上传返回 413/请求体超限（或单包体积超过网关安全阈值），弹出明确错误并引导用户开启"资源文件单独备份"，消除静默失败。

---

## 4. 第二步（可选）：A 的 WebDAV 形态（增量 pack + manifest）

只有当 §3 落地后，实测"换一张图仍要等几十 MB"不可接受时才做。

### 4.1 三件事，不多做

1. **pack = 一次变更打一个包**：`pack_<内容hash前16>.zip`，只装本次新增/变更的文件，保留原 `entryPath`。首次全量就是按层切出的几个大 pack（≤80MB）。
2. **manifest 最后上传，作为原子提交点**：`backup_assets_manifest-<device>.json`，记 `entryPath → { sha256, size, pack }`。任意中断，旧 manifest 不动，零脏备份。
3. **恢复端不新开分支**：按 manifest 找出缺失条目 → 下载涉及的 pack → 解压到暂存目录**重建完整树** → 复用 `Restore.restore(assetsOnly = true)`（见 §2.2）。

### 4.2 第一版明确不做

- **不做 Compaction**：`shortcut: pack 长期零碎增长，pack 数 > 60 或总字节翻倍时再做合并`。第一版宁可多几个小 pack。
- **不做跨设备 GC**：WebDAV 上要 `PROPFIND` 全部设备目录取并集，成本与误删风险都不划算。孤儿 pack 在"删除该设备备份"时一并清。
- **不做 `size + mtime` 缓存**（§2.3）。

### 4.3 前置条件

- §3 已经落地（分层即 pack 的天然分组，不是两套东西）。
- 现有"本地选 zip 恢复"入口已按 §3.5 改成"可接受部分层"。上 A 之前先把入口抽象成"选一组文件"，避免两次重写。

---

## 5. 恢复语义：`mirror` / `overlay` 开关（可延后至阶段 3）

### 5.1 先纠正前提：现状是分裂的，不是统一 mirror

| 现状类型 | 涉及资源 | 当前行为 |
|---|---|---|
| **journal 整体替换**（可真 `overlay`） | `themePackages`(:1439)、`navigationBarPackages`(:1443)、`topBarPackages`(:1447)、`bubblePackages`(:1467)、`coverCollections`(:1626)、`unifiedPackages/{art,cover_slot}`(:1663)、10 个背景键目录(:1271) | `restorePackageDirectory` → 目标目录被整体替换，多余文件消失 |
| **`copyDir` 合并**（已是 overlay） | `covers`(:972)、`bookCharacterAvatars`(:1010)、`illustrations`(:1025)、`readMenuIcons`(:1039)、`readAloudAudio`(:1053)、`ai_images`(:1067)、`bg`(:1284) | 逐文件 `copyTo(overwrite = true)`，**从不删除** |
| **逐文件拷贝**（已是 overlay） | `fonts`（`:1387` 附近，目标目录 `externalFiles/font`，与 entryRoot `fonts` 不同名） | 覆盖同名文件，不删 |
| **单索引覆盖**（不做 JSON 合并） | `appThemeKits`（走 `restorePackageDirectory` :1641，但全部方案索引在单一 `kits.json`，`copyDir` 仍整文件覆写）、`readerAssets`（`ReaderAssets.store.restoreFrom`，:1454）、`advancedTitlePackages`（`restorePackagesFrom`，:1465） | 按备份索引覆盖列表 |

推论：

- `appThemeKits` 虽走 `restorePackageDirectory`，但 `kits.json` 是单一索引文件（`AppearanceKitManager.indexFile`），切 `copyDir` 仍会覆盖索引导致本地方案从列表消失，故归入**单索引覆盖组**。
- 8 类资源**今天就已经是 overlay**，开关对它们没有可观察变化。
- `mirror = 现状`只对第一类（6 个独立子目录类别 + 10 个背景目录）成立。

### 5.2 定义与实际边界（修订）

| 模式 | journal 组（6 类 + 背景目录） | copyDir 组（8 类） | 单索引组（3 类） |
|---|---|---|---|
| `overlay`（默认） | 改为 `copyDir` 合并，只补/覆盖，不删 | 不变（已是 overlay） | 仍按索引覆盖（不做 JSON 合并） |
| `mirror` | 现状整体替换 | **需要新增删除逻辑**才能真镜像 | 仍按索引覆盖 |

**建议：`mirror` 只对 journal 组生效，copyDir 组永远叠加。** 理由：给 8 类资源补"删除备份里不存在的本地文件"是**新增删用户文件的行为**，风险高于现状 bug，且需要二次确认 + 目录快照；不做这块，开关仍有意义（外观类资源才是用户真正在意"要不要清干净"的部分），代码量为零新增删除逻辑。

若坚持"真镜像"，必须同时补：删除前列清单二次确认、复用 `backup-split-and-robustness-plan.md` 的目录快照、以及 `mirror` 失败时"库新文件旧"的处置口径。

### 5.3 传参而非配置键（不新增 `PreferKey`）

- **不新增 `PreferKey.assetsRestoreMode`**（恢复模式不需要持久化，更不该被 `config.xml` 跨设备同步）。
- 改为恢复确认弹窗的次级折叠选项（默认选中 `overlay`），直接作为参数 `overlay: Boolean = true` 传入 `Restore.restore(..., overlay)`；`restoreLocked` 透传。
- **风险与依赖**：`overlay` 对 journal 组失去 `verifyEquivalent` 校验与目录替换的原子性，依赖 P1-5 的目录快照兜底（P1-5 必须先落）。
- **行为变更进 CHANGELOG，且只写 journal 组**："恢复默认改为合并：主题包 / 底栏 / 顶栏 / 气泡包 / 封面集合 / 统一外观包 / 背景图目录 中，本地多出的内容不再被清除"（不写外观套件，`kits.json` 仍按备份覆盖）。`covers` / `bg` / 字体 / 媒体类**行为不变**，不要写进 CHANGELOG 以免误导。

---

## 6. 本地备份形态：两阶段

**Phase 1（随 §3 落地）**：本地仍是 zip，一层一个（`backup_assets_fonts-*.zip` 等）。
理由：本地是用户可见目录，3–4 个可读文件远胜数千个哈希名；SAF 选包恢复只需支持"选单层或自动匹配同目录多层"。

**Phase 2（随 §4 落地）**：本地与云端**同构**（同 pack + manifest），**不额外保留标准 zip 副本**（避免双倍磁盘 + 恢复端两套格式分支）。

**要认的代价**：本地一旦变哈希名，文件管理器里无法辨认，用户只能用 App 恢复；`BackupConfigFragment` 的"选 zip 恢复"要改成"选 manifest 或选目录"。

---

## 7. 配套修复（与分层/增量解耦，可独立提交）

1. **`S3Signer.payloadHash()` 整文件读入内存导致 OOM**（`S3Signer.kt:63-73`）：
   - 现状：`request()`（`S3CloudStorageBackend.kt:274`）没有 `payloadHash` 入参，签名始终从 `RequestBody` 现算 → 整个 body 进 `Buffer` 再 `readByteArray()`。
   - 改法：`request()` 增加 `payloadHash: String? = null`，`S3Signer.sign()` 优先用它；`upload(path, file, ...)` 用 16KB 缓冲对 `File` 流式算 SHA-256 后传入。**跨 2 个文件约 10 行**，不是 5 行。
   - 覆盖范围：只修 `upload(file)`。`upload(uri)`（`:97-108`）仍走 `RequestBody`，若将来有大文件走 URI 通道，同样 OOM——现在备份走 File，先不扩大。
   - 代价：流式哈希会把文件多读一遍（80MB 包 = 160MB IO）。可接受；若嫌慢，再考虑 `UNSIGNED-PAYLOAD`（R2 原生支持，但严格模式 S3 厂商可能拒绝，故不作默认）。
2. **旧包兼容与优先级**：恢复端同时识别 `backup_assets*.zip`（v3 单包）与分层包；同设备分层包存在时忽略旧单包（§3.5）；判不准按"全量"并要求确认（沿用 `routePackageType` 保守规则）。
3. **`assetsBackupExists` 一次 `listFiles` 后按层比对**（§3.4 第 3 条）——当前已是单次 `listFiles`，改造目标是**不要因为分层而变成每层一次调用**。
4. **L4 开关的默认值写进 `AppConfig`**，UI 说明"关闭后 AI 图库 / 听书音效 / 书籍插图不进备份，恢复后需重新生成或导入"。
5. **陈旧包清理**（§3.5）：本轮全部应传层成功后，按严格正则仅清同设备旧单包与已废弃层名，不删 L4 历史包与跨设备包。

---

## 8. 落地顺序与验证

### 8.1 顺序

| 阶段 | 内容 | 可独立回滚 |
|---|---|---|
| 0 | §1.3 取证（递归统计）：413 确认 + `entryRoot` 真实体积分布 | 无代码 |
| 1 | §7.1 `request` + `S3Signer` 流式 SHA-256（独立提交，2 个文件） | 是 |
| 2 | §3 分层：`AssetLayer` + 按层收集/打包/上传 + §3.4 记账 + §3.5 匹配/清理 + §3.7 汇总反馈 + §3.8 单包超限引导 | 是（保留单包路径作 fallback） |
| 3 | §5 `mirror`/`overlay` 弹窗参数（仅 journal 组）+ §6 Phase 1 本地分层 | 是 |
| 4 | §4 A 的增量 pack（仅当阶段 2 后仍有明确痛点） | 是 |

改动面预估：`AssetsBackupManager.kt`（主要）、`Backup.kt`（调用/清理）、`Restore.kt`（分层恢复、模式参数、删两处记账重置）、`AppCloudStorage.kt`（按层匹配与陈旧包清理）、`LocalConfig.kt`（按层记账）、`BackupConfigFragment.kt`（L4 开关与恢复弹窗文案）、`S3CloudStorageBackend.kt` + `S3Signer.kt`（流式哈希）、新增 1 个 `AssetLayer` 定义文件。约 7 个文件 + 1 个新文件。

### 8.2 验证清单

1. **体积**：每层打包后 `length()` ≤ 80MB；各层体积与阶段 0 递归统计分布一致。
2. **上限**：单层上传成功，云端 `listFiles` 能看到 3（或 4）个包，size 与本地一致。
3. **只改一层**：改一张壁纸 → 只有 L3 的 mtime/size 变化，L1/L2 上传跳过。
4. **去重记账**：连续备份两次，第二次所有层跳过（这是 §3.4 改造是否正确的关键断言）。
5. **部分失败**：只让 L3 上传失败 → UI 显示"3/4 层成功"、L1/L2 已在云端；再备份一次只重传 L3。
6. **新旧包共存**：云端同时放旧 `backup_assets-<device>.zip` 与新分层包，恢复列表只拉新分层包、不拉旧单包。
7. **陈旧包清理**：本轮全部层成功后，同设备旧单包与废弃层名被清掉；关掉 L4 后云端已有 L4 历史包不被误删；改设备名后旧设备后缀包不被误删；无后缀设备名不串删带后缀包。
8. **部分恢复**：只选 L1 恢复 → 字体生效、其余资源不变、`bookshelf.json`/书源/进度行数不变。
9. **overlay 边界**：本地多一个主题包，overlay 恢复后仍在；mirror 恢复后消失。同时确认 `covers`/`bg` 两种模式下都不删，且 `appThemeKits` 按单索引覆盖（符合 §5.2）。
10. **旧包兜底**：仅存在 v3 单包 `backup_assets*.zip` 时，仍走老路径成功恢复。
11. **关闭独立资源包**：`backupAssetsSeparately = false` 时小体积本地/S3 单包正常；WebDAV 超限/413 时给出明确失败提示并引导开启独立资源包。
12. **中断**：上传中途杀进程 → 先按同名覆盖（写进已知风险，后续按需升级临时名 + `MOVE`）。

---

## 9. 待拍板

只剩两个：

1. **L4（`ai_images`、`readAloudAudio`、`illustrations`）默认关还是开？** 倾向**关**——可立刻压低总量，且这三类用户自己清楚"要不要带走"。
2. **`mirror` 是否要做"真镜像"（对 8 类 copyDir 资源也删多余文件）？** 倾向**不做**，`mirror` 只对 journal 组生效：新增删文件的代码 + 确认 + 快照成本，换来的只是"背景/封面目录也清干净"，而这两类恰是最容易误删用户素材的。另一个选择是阶段 3 整体延后。

---

## 附：本稿未验证项

- 网关实际返回码（413 / 连接重置 / 静默截断）未实测，§1.3 第一步即为补这个。
- 各 `entryRoot` 的真实体积分布未知，§3.2 的层级归并可能需按实测调整（尤其 `covers` 是否要独立成层）。
- Workers 免费版请求体上限的具体数值未逐版本核对，按 100MB 量级设 80MB 阈值；若实测网关更宽，阈值可上调。
- `AdvancedTitlePackageManager.restorePackagesFrom` 与 `ReaderAssets.store.restoreFrom` 的内部写入细节未逐行核对，按"索引覆盖"纳入 §5.1。
- `payloadHash` 改为流式后，R2 对 `x-amz-content-sha256` 的校验行为未实测（理论上与现算一致）。
