# 备份/恢复分包独立化与链路健壮性改造方案（v3）

> v3 修订（2026-11-29）：按 `/ponytail-review` 核对结果修正 4 处逻辑漏洞与 3 处边界细节，见 §0。文中行号为修订当日快照，改代码后会漂移，**以符号名为准**。

## 0. 修订记录

### v3 相对 v2
1. **P1-1 改用 `AssetsBackupManager.awaitIdle()`**：保留 `isRestoring = true` 在 `Backup.mutex` 内部（避免双恢复取消时把 `isRestoring` 置回 `false`），在锁内置完 `isRestoring = true` 后调用 `AssetsBackupManager.awaitIdle()`（即 `assetsMutex.withLock {}`），彻底封住打包/上传并发窗口且不打断手动上传。
2. **修齐 §3.2 `assetsOnly` 的执行顺序与路径纠偏**：显式用 `if (!assetsOnly)` 跳过 Phase 1 开头配置段（`:284-344`）、`restoreBookFiles`（`:351`）与 `servers/cookies` 解密（`:360-363`）；把 `restoreCoversFromBackup`、`restoreReadingBackgrounds(allowCloudFallback = !assetsOnly)`、`normalizeBackgroundPrefs`、`normalizeUiFontPathPrefs` 纳入 `assetsOnly` 路径，保证跨设备单恢复资源包时背景图与 UI 字体路径生效。已核对 `ReaderDataRepair.repairAfterRestore()` 不碰 SQLite，在 `assetsOnly` 收尾调用安全。
3. **补齐 §3.2.4 `routePackageType` 二级目录与 SAF 文件名传递**：`entries` 收集顶层条目名 + `unifiedPackages/*` 二级子目录名；本地 SAF 恢复在解压前先取原始文件名传入路由。
4. **补齐 P1-3 SAF 不支持 `renameDocument` 时的降级分支**：`renameDocument(oldDoc -> .bak)` 失败时改为原地 `openOutputStream(oldDoc.uri, "wt")` 覆写（或在复制失败时保留 `tmpDoc`）；云端与本地列表统一用 `.endsWith(".zip", ignoreCase = true)` 过滤 `.bak`/`.tmp`。
5. **补 3 处边界细节**：`enqueueInternal` 合并请求时做 `force = prev.force || incoming.force`；云端 `restoreAssetsOnly` 明确复用 `findAssetLocation` 跨桶定位；P1-2 的 `warnings` 改为 `restoreLocked` 内局部变量透传，不挂在单例 `object Restore` 上。

### v2 相对 v1
1. **原 P0-4 降级为 P1-5**：补齐快照并明确 **Phase 2 事务提交后不再回滚文件**，避免“库新、文件旧”。
2. **删除平行的 `restoreAssetsOnly` 函数**：改为 `Restore.restore(path, assetsOnly)` 单入口。
3. **重述资源恢复的不变量**：显式列出允许的路径纠偏与 UI 偏好刷新，并明确**资源恢复不联网**（不触发 `downBgs`）。
4. **P0-2 修法改写**：改为「主包设备后缀 → 本机期望名 → 无后缀」三级候选匹配。
5. **UI 保留单击 = 备份全部**：分包入口走长按/次级动作。

---

## 1. 背景与目标

当前仓库已通过 `backupAssetsSeparately`（默认 `true`，`AppConfig.kt:1569`）把备份拆分为**主参数包**（`Backup.kt`）与**资源包**（`AssetsBackupManager.kt`），但仍处于"主包捆绑触发资源包"的状态，存在两类问题：

1. **分包能力未闭环**：无法单独备份资源包（或失败后单独重试），云端无法单独恢复资源包，本地直接选 `backup_assets*.zip` 恢复会触发全量恢复的偏好对账与强制重启副作用。
2. **链路存在 P0/P1 健壮性缺陷**：S3 资源包去重绑定错了容器 Scope、默认 `onlyLatestBackup=true` 下本地恢复漏匹配带设备名的资源包、恢复后明文临时文件未清理、快照回滚存在盲区与回滚时机错误、`SharedPreferences` 内存脏缓存、资源包异步打包与恢复并发竞态等。

**改造原则（最小改动）**：复用现有 `Backup`、`AssetsBackupManager`、`Restore`、`AppCloudStorage` 架构与目录约定，不引入新格式、新状态机或新依赖，只补齐独立入口与修复链路缺口。**不新增源文件**，改动集中在 6 个文件。

---

## 2. 包边界约定（保持不变，明确真相源）

| 包类型 | 文件命名 | 包含内容 | 负责人 |
| --- | --- | --- | --- |
| **参数包** | 云端：`backupYYYY-MM-DD[-设备名].zip`<br>本地覆盖：`backup.zip` | 全部数据库 JSON、`config.xml`、`videoConfig.xml`、`sourceConfig.xml`、排版/主题/封面规则、`highlightRules`、`unifiedPackages/param`、`unifiedPackages/active_prefs.json`、可选 `book_cache` | `Backup.kt` |
| **资源包** | `backup_assets-<设备名>.zip`（`webDavDeviceName` 默认取 `Build.MODEL`，恒非空） | `unifiedPackages/art`、`unifiedPackages/cover_slot`、10 类 UI 视觉目录、角色头像、字体库、`bg/`、10 项背景图、`covers/`、插图/菜单图标/听书音效/AI 图库 | `AssetsBackupManager.kt` |

补充事实：**本地主包名与云端主包名不同**。`backup()` 里 `backupFileName` 在 `onlyLatestBackup` 时是 `backup.zip`，而云端上传用的是 `getNowZipFileName()`（带日期）。这正是 P0-2 只在本地复现的原因。

---

## 3. 需求改造：参数包与资源包独立备份 / 独立恢复

### 3.1 独立备份

- **底层改动**：
  - `Backup.backupLocked(...)`（`Backup.kt:325`）新增参数 `includeAssets: Boolean = true`：`false` 时只跑参数包、不入队资源包。**默认值不取 `AppConfig.backupAssetsSeparately`**——该配置判断已在方法内，参数只表达"本次是否要求入队资源包"。
    注：`backupAssetsSeparately = false` 时资源本来就在 `backup()` 内并入主包（`Backup.kt:535-538`），此参数不影响该分支。
  - `AssetsBackupManager.enqueueAsync(...)`（`:114`）新增 `force: Boolean = false`。**完整语义**：`force = true` 时**同时**跳过两个判据——
    - `needLocalSave`（`:200-201`）：即使指纹一致且本地包存在，也重新打包落盘；
    - `needCloudUpload`（`:202-206`）：不再因 `lastAssetsTarget` 相同或 `assetsBackupExists()` 命中而跳过，直接覆盖上传。
    - `enqueueInternal`（`:133-147`）合并待执行请求时必须做 `force = prev.force || incoming.force`（与 `showUserFeedback` 同理），防止并发自动备份请求把手动强制重传冲掉。
    成功后照常写 `LocalConfig.lastAssetsFingerprint` / `lastAssetsTarget`。`uploadCloud = false` 的纯本地模式补一条成功提示——现有 toast 只在 `cloudUploaded` 时发（`:275-277`），纯本地会静默。
- **UI 入口**（`BackupConfigFragment.kt`）：
  - **单击「备份」= 备份全部**（现行行为，不弹窗、不多一次点击）。
  - **长按「备份」**（仅 `backupAssetsSeparately == true`）弹出 2 项：
    1. **仅备份参数包** → `backupLocked(..., includeAssets = false)`；
    2. **仅备份资源包** → 校验备份路径/权限后 `AssetsBackupManager.enqueueAsync(..., force = true, showUserFeedback = true)`；进度与结果沿用现有 `AssetsBackupManager.state` 收集（`BackupConfigFragment.kt:189`）+ 设置页状态行，不新造进度 UI。
  - `backupAssetsSeparately == false` 时长按不弹窗（无资源包可单独出）。
  - 自动备份（`autoBack`、`autoBackupOnShelfChangeIfNeeded`）保持现有行为不变。
  - 新增 3 条 `R.string`（两个选项 + 纯本地资源包备份成功），按现有 `values/values-zh` 惯例补齐。

### 3.2 独立恢复（单入口，不新开平行函数）

**核心决策：不新增 `Restore.restoreAssetsOnly()`**，改为在现有 `Restore.restore(path, ...)`（`:281`）上加 `assetsOnly: Boolean = false`，复用同一份资源恢复调用清单，避免两处漂移。

`Restore.restoreLocked(path, prepare, assetsOnly = false)` 透传该参数；锁、`RestoreSnapshot`、`isRestoring` 逻辑完全复用，不复制。

#### 3.2.1 `Restore.restore(path, assetsOnly)` 执行流对齐

在现有 `Restore.restore` 中按实际顺序做最小分流（不把配置段漏进 `assetsOnly`，也不把 Phase 3 资源段漏掉）：

1. **仅全量段（`if (!assetsOnly)`）**：`:284-344`（`DirectLinkUpload`、`ThemeConfig`、`BookCover`、`CoverHtmlTemplateConfig`、`EpubReaderTemplateStore`、`ReadBookConfig` 布局文件）、`:351`（`restoreBookFiles`）、`:360-363`（`servers.json` / `cookies.json` AES 解密，避免无意义的 65536 次 PBKDF2）。
2. **共用资源段（全量与 `assetsOnly` 共用）**：
   - `captureLocalUiStateSnapshot()`；
   - `restoreBackgroundAssets`、`restoreFonts`、`restoreBookCharacterAvatars`、`restoreBookIllustrationAssets`、`restoreReadMenuIconAssets`、`restoreReadAloudAudioAssets`、`restoreAiImageAssets`；
   - `restoreThemePackages`、`restoreNavigationIcons`、`restoreTopBarPackages`、`restoreCoverCollections`、`restoreAppearanceKits`、`restoreUnifiedPackages`、`restoreVisualResourcePackages`；
3. **分叉点**：
   - 若 `assetsOnly == true`：直接跳过 Phase 2 DB 事务（`:373-462`）与 `config.xml`/`videoConfig.xml`/`sourceConfig.xml`/`overwriteShelfIfNeeded`，进入下方收尾段：
     - `restoreCoversFromBackup(path)`（仅还原 `covers/` 与纠偏已有书/分组封面路径）；
     - `normalizeBackgroundPrefs(path, localUiSnapshot.backgroundPaths)` 与 `normalizeUiFontPathPrefs(backupHasFontsDir, localUiSnapshot.uiFontPaths)`（确保跨设备单恢复资源包时，10 项背景图和 UI 字体从旧设备失效路径改写到新落点）；
     - `restoreReadingBackgrounds(path, allowCloudFallback = false)`（只拷贝包内 `bg/` 并纠偏本地路径，**不联网**）；
     - 执行 §3.2.3 收尾并 `return`。
   - 若 `assetsOnly == false`：继续走现有 Phase 2 事务与 Phase 3 完整流程。

#### 3.2.2 不变量

**禁止**：任何业务数据表的增删改（书、书源、书签、阅读记录、角色、AI 记忆等）；`overwriteShelfIfNeeded`；写 `config.xml` / `videoConfig.xml` / `sourceConfig.xml`；清空 `LocalConfig.lastShelfKeys`。

**允许且必要**（否则换设备后资源引用仍是旧设备的失效绝对路径）：

- `restoreCoversFromBackup` 内的封面路径纠偏（`bookGroupDao.update(...)`、`normalizeBookCoverPaths`）；
- `restoreFonts` 内的字体引用纠偏（`normalizeReaderFontRefs` → `ReadBookConfig.saveLayoutFiles()`），仅改写 `textFont` 中指向不存在绝对路径的项；
- `normalizeBackgroundPrefs` 与 `normalizeUiFontPathPrefs`：把失效的旧设备背景/UI 字体路径改写为刚还原的本地路径；
- `restoreUnifiedPackages` 内的资源目录覆盖与 `UnifiedPackageRepository.invalidateCache()`；
- 收尾的 `restoreAppliedUiPackages()`、`AppFont.invalidateFontList()` 与 `ReaderDataRepair.repairAfterRestore()`（已核对 `ReaderDataRepair.kt`：仅校验 SP 数值边界、重载 `ReadBookConfig` 与失效高级标题/提示缓存，**不碰 SQLite**）。

**资源恢复不联网**：`restoreReadingBackgrounds` 增加 `allowCloudFallback: Boolean = true`，`assetsOnly` 模式下传 `false`，跳过 `AppCloudStorage.downBgs(missingNames)`（`:1036`），缺失项记 `AppLog` 并计入 P1-2 的 warnings。

#### 3.2.3 收尾（不整进程重启）

`UnifiedPackageRepository.invalidateCache()` → `AppFont.invalidateFontList()` → `Glide.clearDiskCache()` → `ReaderDataRepair.repairAfterRestore()` → `restoreAppliedUiPackages()`（含 `reapplyActiveUnifiedPackagesAfterRestore(appCtx)`）。

不调 `appCtx.restart()`；界面提示"资源已恢复，如主题未生效请手动重启"（新增 string）；若 warnings 非空，提示失败项数并引导看日志。

#### 3.2.4 包类型路由（本地/云端共用）

新增**纯函数**便于单测：`Restore.routePackageType(fileName: String?, entries: Set<String>): PackageType`。

- `entries` 采集规则：收集解压目录的**顶层条目名**，以及 `unifiedPackages/` 下的**二级子目录名**（形如 `"unifiedPackages/art"`、`"unifiedPackages/cover_slot"`、`"unifiedPackages/param"`），避免仅含 `unifiedPackages/art` 的资源包因为顶层只有 `"unifiedPackages"` 而漏判。
- 本地 SAF 恢复在 `extractUriToBackupPath`（将 `uri` 拷为 `restore_<uuid>.zip`）**之前**，通过 `DocumentFile.fromSingleUri(context, uri)?.name`（或 `uri.path` 的文件名）取出原始 `fileName` 传入路由。

判定顺序（越前越可信）：

1. **文件名前缀**（主路由）：`fileName` 以 `backup_assets` 开头（忽略大小写）→ 资源包。
2. **内容嗅探（兜底，仅文件名不可用或被改名的旧包）**：含任一参数包核心文件（`bookshelf.json`、`config.xml`、`bookSource.json`、`readConfig.json`、`themeConfig.json`）→ 参数包/全量；不含核心文件且含任一已知资源条目（`fonts`、`covers`、`bg`、`unifiedPackages/art`、`unifiedPackages/cover_slot`、`themePackages` 等）→ 资源包。
3. **判不准 → 按全量恢复，且弹窗二次确认**。

#### 3.2.5 入口

- **云端**：`AppCloudStorage.restoreAssetsOnly(assetsFileName: String)`——下载单个资源包到临时 zip（S3 模式下复用 `findAssetLocation(assetsFileName)` 跨启用容器定位，避免切桶后恢复旧桶资源包 404），在 `Backup.mutex` 内解压并走 `Restore.restoreLocked(Backup.backupPath, assetsOnly = true)`。`BackupConfigFragment.showRestoreDialog` 列表顶部提供「仅恢复资源包」动作（列 `listAssetsBackupNames()`）；选参数包后保留原「全部恢复 / 仅恢复参数包」弹窗。
- **本地**：`restoreDoc` 回调中若所选文件名以 `backup_assets` 开头，直接跳过 `findLocalAssetsUris` 与弹窗，走 `Restore.restore(appCtx, uri)` 并由路由进 `assetsOnly` 分支。

---

## 4. 备份/恢复链路健壮性修复清单

### P0（必须优先修复）

| 编号 | 问题与代码位置 | 根因 | 最小修复方案 |
| --- | --- | --- | --- |
| **P0-1** | **S3 资源包去重绑定错 Scope**<br>`AppCloudStorage.kt:270-281` vs `:233`、`:243-265` | `assetsStorageKey()` 落到 `cacheStorageKey()`（`:333-347`），S3 分支取 `CACHE` 的容器 id；而资源包上传走 `backupAssets()` → `S3ContainerScope.MAIN_BACKUP`。叠加 `assetsBackupExists()` 跨所有启用容器扫描，切主备份桶后 `lastAssetsTarget` 不变 + 旧桶命中 ⇒ 新桶永久漏传。 | 1. `assetsStorageKey()` 的 S3 分支改为 `listOf(type.name, MAIN_BACKUP.key, selectedContainerId(MAIN_BACKUP))`，不再复用 `cacheStorageKey()`；WebDAV 分支保持不变。<br>2. `assetsBackupExists()` 的 S3 分支只查当前 `MAIN_BACKUP` 目标容器，不跨桶；查询失败仍返回 `false`（保守）。<br>3. **可预期副作用**：key 变更使 `lastAssetsTarget` 与旧值不等，升级后首次备份会补传一次资源包——属修复目的，写进 CHANGELOG。 |
| **P0-2** | **默认配置下本地恢复 `backup.zip` 漏掉资源包**<br>`AppCloudStorage.kt:160-187`、`BackupConfigFragment.kt:1013-1046` | `onlyLatestBackup` 默认 `true`（`AppConfig.kt:1554`）⇒ 本地主包名 `backup.zip`；`webDavDeviceName` 默认 `Build.MODEL`（`:1533`）恒非空 ⇒ 资源包恒为 `backup_assets-<设备名>.zip`。`filterMatchingAssets()` 正则只认带日期的 `backupYYYY-MM-DD-<设备名>.zip`，`backup.zip` 落进 else 分支只找无后缀 `backup_assets.zip`，静默丢包。 | 改 `filterMatchingAssets()` 匹配顺序（不特判字符串 `"backup.zip"`）：<br>1. 能解析出主包设备后缀 ⇒ 用 `backup_assets-<后缀>.zip`（含 `normalizeFileName` 变体），未命中回退 `backup_assets.zip`；<br>2. 解析不出后缀 ⇒ 依次试 `AssetsBackupManager.getAssetsZipFileName()`（本机期望名）→ `backup_assets.zip`；<br>3. 都没命中返回空（绝不返回其他设备的资源包）。 |
| **P0-3** | **恢复完成后明文临时目录与 zip 未清理**<br>`Restore.kt:250-279`、`AppCloudStorage.kt:101-131` | `Backup` 在 `finally` 清理 `backupPath` 与 `zipFilePath`（`:570` 附近），但 `restoreLocked` 只删快照目录，解压出的明文 `bookshelf.json` / `config.xml` 与 `tmp_backup.zip` 长期残留。 | `restoreLocked` 的 `finally` 中，当 `path == Backup.backupPath` 时 `FileUtils.delete(Backup.backupPath)` + `FileUtils.delete(Backup.zipFilePath)`。成功/失败/cancel 都清。 |

### P1（建议同期修复）

| 编号 | 问题与代码位置 | 根因 | 最小修复方案 |
| --- | --- | --- | --- |
| **P1-1** | **资源包异步打包/上传与恢复并发竞态**<br>`AssetsBackupManager.kt:133-288`、`Restore.kt:250-258` | `AssetsBackupManager` 持独立 `assetsMutex`，恢复持 `Backup.mutex`，两者不互斥。若资源包已进入 `zipFiles`/`copyBackupFile`/`backupAssets` 阶段，恢复会并发改写目录，打出的半混合包可能已经覆盖云端/本地（`fpFinal` 在上传后才检）。 | `isRestoring = true` **保持在 `Backup.mutex.withLock` 内部**（避免双恢复排队取消时误复位 `isRestoring = false`）。给 `AssetsBackupManager` 加一行 `internal suspend fun awaitIdle() = assetsMutex.withLock {}`；`restoreLocked` 置 `isRestoring = true` 后先调用 `AssetsBackupManager.awaitIdle()` 再执行 `prepare` 和目录写入。锁顺序恒为 `Backup.mutex -> assetsMutex`，零死锁风险、不新增 `workerJob`、也不打断正在进行的手动上传。 |
| **P1-2** | **资源恢复部分失败被吞掉，仍报「恢复成功」**<br>`AppCloudStorage.kt:124-128`、`Restore.kt:212`、`:719-803`、`:1095-1150` | 资源包解压与目录拷贝失败全部 `runCatching` 只写 `AppLog`。 | 在 `restoreLocked` 内创建局部 `val warnings = mutableListOf<String>()`（不挂在单例 `object Restore` 字段上，避免状态串扰），作为参数传给 `prepare` 与 `restore`；各资源拷贝 `onFailure` 追加条目。收尾若非空，toast 改为"恢复完成，N 项资源失败（详见日志）"；`assetsOnly` 同样适用。 |
| **P1-3** | **SAF 本地写入先删旧备份再重命名/复制，存在断电丢备份窗口**<br>`Backup.kt:795-822` | 写完 `.tmp` 后先 `oldDoc?.delete()`，若 provider 不支持 `renameDocument` 且回退复制中途失败，旧备份已删、`.tmp` 又被 `finally` 删掉，本地备份归零。 | 两条显式分支：<br>1. `renameDocument(oldDoc -> "$fileName.bak")` 成功：再将 `.tmp` 重命名或复制到 `fileName` 并校验大小 > 0，成功后删 `.bak`；失败时把 `.bak` 改回 `fileName`。<br>2. `renameDocument(oldDoc -> "$fileName.bak")` 返回 `null`（provider 不支持重命名）：直接用 `contentResolver.openOutputStream(oldDoc.uri, "wt")` 原地覆写 `oldDoc`（省去 delete+create 窗口）；若覆写抛错，**保留 `.tmp` 不删**并记日志提示，避免新旧两空。<br>同时在 `AppCloudStorage.backupFiles()`、`scanBackupIndexItems()` 与本地扫描处统一要求 `.endsWith(".zip", ignoreCase = true)`，一并过滤 `.bak`/`.tmp`。 |
| **P1-4** | **S3 `uploadMutex` 为实例锁，并发上传未互斥**<br>`S3CloudStorageBackend.kt:23,34`、`AppCloudStorage.kt:346-352` | `storage(scope)` 每次 `new S3CloudStorageBackend(scope)`，`uploadMutex` 跟实例走；并发上传会打乱 `usedBytes` 与自动切桶。 | `uploadMutex` 移到 `S3CloudStorageBackend.companion object`（进程内单例 `Mutex`）。`currentContainerId` 保持实例级。 |
| **P1-5** | **`RestoreSnapshot` 回滚盲区 + 回滚时机错误 + `SharedPreferences` 内存脏缓存**<br>`RestoreSnapshot.kt:109-183`、`Restore.kt:1368-1381`、`:373-462`、`:550` | (a) 快照漏 `fonts/`、`covers/`、`bg/`；(b) Phase 2 事务 `commit()` **之后**再回滚文件，得到"库新、文件旧"，比不回滚更糟；(c) `restoreUnifiedPackages()` 在 Phase 1 就 `commit()` 写 SP，Phase 2 失败只把 xml 拷回磁盘清不掉内存缓存。 | (a) `buildTargets()` 补 `fonts`→`externalFiles/font`、`covers`→`externalFiles/covers`、`bg`→`externalFiles/bg`；仅在备份确含该目录时快照，`book_cache/` 不做快照（留 `shortcut:` 注释）。<br>(b) 事务提交成功后置 `fileRollbackSafe = false`，`restoreLocked` 的 `catch` 只在 `fileRollbackSafe` 时 `snapshot.rollback(...)`，否则仅记录 + 提示"已恢复数据但资源未完成，请重跑"。<br>(c) `importUnifiedActivePrefs` 移到 Phase 3、`config.xml` 写入之后执行，只补齐 `config.xml` 缺失或旧包迁移所需键——顺带消除双写互相覆盖。 |

### P2（顺手收敛）

1. **S3 模式清理旧主包**（`AppCloudStorage.kt:203-210`）：复用 WebDAV 过滤规则（只删 `backup*.zip`，跳过 `backup_assets*` 与当前 `fileName`），只清当前容器，不跨桶扫删。
2. **S3 模式展示设备名称**（`BackupConfigFragment.kt:252`）：移除 `PreferKey.webDavDeviceName` 的 `visible = webDavVisible` 限制，让 S3 与 WebDAV 的 UI 一致。

---

## 5. 分阶段实施顺序与验证清单

### 实施顺序

1. **第一阶段（P0 三条，风险最低、收益最高）**：P0-1 → P0-3 → P0-2。
2. **第二阶段（资源恢复单入口）**：P1-5(a)(b) 先行 → `Restore.restore(path, assetsOnly)` + `routePackageType()` → `restoreLocked` 透传 + 收尾。
3. **第三阶段（独立入口）**：`backupLocked(includeAssets)` & `enqueueAsync(force)`（含 `enqueueInternal` `force` 合并）→ `AppCloudStorage.restoreAssetsOnly`（含 `findAssetLocation`）→ `BackupConfigFragment` 长按入口与本地/云端路由接线 + string。
4. **第四阶段（收敛 P1/P2）**：P1-1（`awaitIdle()`）→ P1-2（局部 `warnings`）→ P1-3（SAF 双分支 + `.endsWith(".zip")`）→ P1-4 → P1-5(c) → P2。

提交纪律（R5）：每阶段独立可回滚；功能改动与 `CHANGELOG.md` / 定稿日志分开提交；版本号按 `docs/release-process.md` 走 minor/patch，不自动跳 major。

### 验证清单

**纯 JVM / Robolectric 单测**（`app/src/test/java/io/legado/app/help/storage/`）：

- `filterMatchingAssets`：`backup.zip` + `backup_assets-<MODEL>.zip`；`backup.zip` + `backup_assets.zip`；`backup2026-11-24-PhoneA.zip` 跨设备隔离；含空格设备名 `normalizeFileName` 变体。
- `assetsStorageKey`：切换 `MAIN_BACKUP` 容器后 key 变化；切换 `CACHE` 容器不影响资源包 key。
- `routePackageType`：文件名前缀 `backup_assets*`；纯参数包；仅含 `unifiedPackages/art` 的资源包（二级目录命中）；全量包；空目录。
- `AssetsBackupManager` 请求合并：`force = true` 与后续 `force = false` 合并后仍保持 `force = true`。
- P0-1 回归桩：`assetsBackupExists` 在"旧桶有、当前桶无"时返回 `false`。

**手工回归（真机 / 模拟器）**：

- 依次执行「仅备份参数包」「仅备份资源包」「仅恢复云端资源包」「本地直选 `backup_assets*.zip` 恢复」。
- **断言式自检**：纯资源包恢复前后记录 `bookshelf.json` 条数、`bookSource` 行数、某本书 `durChapterIndex`，恢复后必须完全一致；换设备场景下确认 10 项背景图与 UI 字体路径已生效。
- 恢复完成后 `filesDir/backup` 与 `externalFiles/tmp_backup.zip` 已清空；备份目录无 `*.bak` 残留，云端备份列表只显示 `.zip`。
- 回滚两档预期：① Phase 2 **之前**失败 → 文件回滚、库未动；② Phase 2 **之后**失败 → 库新、文件不闪回，提示"请重跑"。
- S3：切主备份桶后首次备份补传一次资源包，再切回不重复上传；切桶后从云端列表中选旧桶资源包单独恢复可正常下载。

**交付边界**：本方案的验证以文字结论交付，是否出包/装机验证由你决定（默认不打 debug 包、不跑 adb）。
