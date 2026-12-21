# legado-H Workspace Rules

> Authoritative detailed conventions live in `docs/development-playbook.md` and `docs/change-safety.md`. Keep this file concise; do not duplicate those docs.

## Work Ledger (mandatory for every harness)

- **`docs/agent-work-ledger.md` is the single cross-harness source of truth for "who is doing what".** Before starting work, find your row and fill `认领者` / `状态` / `最后更新`; before finishing, advance the status and record the commit/PR in `产物 / 证据`. Read-only participation does not count.
- Per-harness private memory (DSH `memory` tool, `.workbuddy/memory/`) is visible only to the harness that wrote it and **never** replaces the ledger.
- Statuses, owner naming, conflict rules and the row format are defined inside the ledger — do not invent new values.
- Validate before delivery: `python3 tools/check_work_ledger.py` (checks table structure, source links, **and** that every harness entry file still points at the ledger). After editing the checker itself, also run its unit tests: `python3 tools/test_check_work_ledger.py`.
- Commit the ledger edit together with the work it describes (at most one trailing docs commit).

## Test Role Contract (athlete ≠ referee)

- **Tests are responsibilities, not a checklist everyone re-runs.** Pipeline: compile → static gates → targeted unit → integration → **full unit (regression)** → E2E/device → benchmark → smoke. Stop at the first red.
- **Never let the author be the judge.** The party that wrote the code must not sign off its own review/acceptance/release. Hitting any red line (R-1..R-7 in [`docs/harness-test-contract.md`](docs/harness-test-contract.md)) → **STOP, show the §5 conflict prompt, wait for explicit human confirmation**; on override record the exact `[角色合并]` tag required by §6 in the ledger.
- Full contract: [`docs/harness-test-contract.md`](docs/harness-test-contract.md); cross-project summary in the `harness-test-contract` skill.

## Build, Static Gates & Delivery

- **Kotlin compile check**: Use `./gradlew :app:compileAppDebugKotlin` (flavor is `app`).
- **Run relevant static gates before delivery** (fast Python scripts, no APK build/device needed):
  - `python3 tools/check_settings_mapping.py` — whenever adding or modifying settings/preference rows (`PreferKey` / `BackupConfigFragment` / `SettingsSearchIndex`).
  - `python3 tools/check_r58_resources.py` — whenever editing `strings.xml` resources.
  - `python3 tools/check_glass_governance.py` — whenever editing `ui/glass/`, `BitmapUtils`, `ColorUtils`, or `shl 24` alpha bit shifts.
  - `python3 tools/check_ui_component_governance.py` — whenever adding/modifying Activities, dialogs, or Compose UI components (12 rules lock raw Material3 / legacy dialogs / XML Activities against `tools/ui_component_baseline.json`; a ratchet regression means the touched violating line must be migrated or the baseline explicitly updated).
  - `python3 tools/check_ui_perf_hotspots.py --strict` — whenever touching Compose UI code or date formatting (blocks `remember { appDb.* }` queries and raw `SimpleDateFormat` outside the allowlist).
- **String locales**: Default `app/src/main/res/values/strings.xml` MUST be English; `app/src/main/res/values-zh/strings.xml` MUST be Chinese.
- **Commit hygiene**: Keep functional code commits separate from `CHANGELOG.md` / `app/src/main/assets/updateLog.md` release-log commits.
- **计划与评审文档禁止只写行号区间**：引用代码位置必须给「文件名 + 符号名」，并在写计划时用 `grep -n` 实测一次；`file:123-456` 这类区间只能作为实测结果的附注，不能作为唯一定位依据（2026-12-14 三份 G2 计划因行号估算产生 12 处事实错误、其中 6 处会编译失败）。

## Backup & Restore Invariants

- **Single source of truth for asset roots**: `AssetLayer` (`app/src/main/java/io/legado/app/help/storage/AssetLayer.kt`) owns all asset `entryRoot` definitions; `Restore.knownAssetEntryNames` derives from `AssetLayer.allEntryRoots`. Because `ZipUtils.ZipSource.entryRoot` carries nested paths (e.g. `themePackages/<name>`, `unifiedPackages/art/<name>`, `readerAssets/files`), layer matching MUST prefix-match, never exact-match only.
- **L2 vs. L4 boundary**: `readMenuIcons` is referenced by `readMenuCustomButtons.json` in the main package and MUST remain in L2 (`AssetLayer.UI`), never in optional L4 (`AssetLayer.LARGE_MEDIA`).
- **Restore `overlay` boundary**: `Restore` `overlay` mode applies ONLY to the 6 journaled package categories (`themePackages`, `navigationBarPackages`, `topBarPackages`, `bubblePackages`, `coverCollections`, `unifiedPackages/{art,cover_slot}`) and the 10 `backgroundAssetDirNames`.
  - Keep `appThemeKits` (`kits.json` single-index), `readerAssets`, `advancedTitlePackages`, and `unifiedPackages/param` at `overlay = false`.
  - The 8 `copyDir`/per-file groups (`covers`, `bg`, `fonts`, `bookCharacterAvatars`, `illustrations`, `readMenuIcons`, `readAloudAudio`, `ai_images`) never delete extra local files.
- **Stale package cleanup**: Run local/cloud stale asset zip cleanup ONLY after all planned layers succeed. Use strict anchored device-suffix regexes (empty `webDavDeviceName` must never match suffixed packages of other devices), and never auto-delete `AssetLayer.LARGE_MEDIA` history or other devices' packages.
- **S3 large-file signing**: `S3CloudStorageBackend.upload(path, file, ...)` must compute SHA-256 via streaming `S3Signer.sha256Hex(file)` and pass `payloadHash` to `request()` instead of buffering the request body in memory.
