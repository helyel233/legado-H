package io.legado.app.ui.config

import android.content.Context
import io.legado.app.R
import io.legado.app.constant.PreferKey
import io.legado.app.lib.cloud.CloudStorageType
import io.legado.app.ui.config.compose.SettingActionSpec
import io.legado.app.ui.config.compose.SettingChoiceOption
import io.legado.app.ui.config.compose.SettingChoiceSpec
import io.legado.app.ui.config.compose.SettingPageSpec
import io.legado.app.ui.config.compose.SettingSectionSpec
import io.legado.app.ui.config.compose.SettingSwitchSpec

/**
 * 备份与恢复设置页的声明式 Spec 构建器。
 *
 * 将页面结构从 [BackupConfigFragment] 抽离，既保持 3 组清晰分层
 * （备份与恢复操作 / 云存储与同步 / 备份与恢复策略），也避免主 Fragment 越过行数基线。
 */
internal object BackupConfigSpecBuilder {

    const val KEY_WEB_DAV_ACCOUNT_MANAGE = "webDavAccountManage"
    const val KEY_S3_CONTAINER_MANAGE = "s3ContainerManage"
    const val KEY_LIBRARY_CONTAINER_MANAGE = "libraryContainerManage"
    const val KEY_WEB_DAV_BACKUP = "web_dav_backup"
    const val KEY_WEB_DAV_RESTORE = "web_dav_restore"
    const val KEY_IMPORT_OLD = "import_old"

    data class State(
        val cloudStorageType: CloudStorageType,
        val backupPathSummary: String,
        val backupActionSummary: String,
        val webDavAccountSummary: String,
        val webDavDirSummary: String,
        val webDavDeviceNameSummary: String?,
        val syncBookProgress: Boolean,
        val backupAssetsSeparately: Boolean,
        val readBool: (key: String, defaultValue: Boolean) -> Boolean,
        val readString: (key: String, defaultValue: String) -> String
    ) {
        val webDavVisible: Boolean get() = cloudStorageType == CloudStorageType.WEBDAV
        val s3Visible: Boolean get() = cloudStorageType == CloudStorageType.S3
    }

    data class Callbacks(
        val onSelectBackupPath: () -> Unit,
        val onBackupClick: () -> Unit,
        val onBackupLongClick: (() -> Unit)?,
        val onRestoreClick: () -> Unit,
        val onRestoreLongClick: () -> Unit,
        val onImportOld: () -> Unit,
        val onCloudStorageTypeSelected: (String) -> Unit,
        val onWebDavAccountClick: () -> Unit,
        val onWebDavDirClick: () -> Unit,
        val onWebDavDeviceNameClick: () -> Unit,
        val onS3ContainerManageClick: () -> Unit,
        val onLibraryContainerManageClick: () -> Unit,
        val onSyncThemePackagesChange: (Boolean) -> Unit,
        val onBackupIgnoreClick: () -> Unit,
        val writeBool: (key: String, value: Boolean) -> Unit
    )

    fun build(
        context: Context,
        titleRes: Int,
        state: State,
        callbacks: Callbacks
    ): SettingPageSpec {
        fun str(resId: Int): String = context.getString(resId)
        fun toggle(
            key: String,
            titleResId: Int,
            summaryResId: Int,
            defaultValue: Boolean,
            visible: Boolean = true,
            enabled: Boolean = true,
            indentLevel: Int = 0,
            fallbackTargetKey: String? = null
        ) = SettingSwitchSpec(
            key = key,
            title = str(titleResId),
            summary = str(summaryResId),
            checked = state.readBool(key, defaultValue),
            visible = visible,
            enabled = enabled,
            indentLevel = indentLevel,
            fallbackTargetKey = fallbackTargetKey,
            onCheckedChange = { callbacks.writeBool(key, it) }
        )

        val storageEntries = context.resources.getStringArray(R.array.cloud_storage_types)
        val storageValues = context.resources.getStringArray(R.array.cloud_storage_type_values)
        val storageOptions = storageValues.mapIndexed { index, value ->
            SettingChoiceOption(
                value = value,
                label = storageEntries.getOrElse(index) { value }
            )
        }

        return SettingPageSpec(
            titleRes = titleRes,
            sections = listOf(
                SettingSectionSpec(
                    title = str(R.string.backup_section_actions),
                    items = listOf(
                        SettingActionSpec(
                            key = PreferKey.backupPath,
                            title = str(R.string.backup_path),
                            summary = state.backupPathSummary,
                            onClick = callbacks.onSelectBackupPath
                        ),
                        SettingActionSpec(
                            key = KEY_WEB_DAV_BACKUP,
                            title = str(R.string.backup),
                            summary = state.backupActionSummary,
                            onClick = callbacks.onBackupClick,
                            onLongClick = callbacks.onBackupLongClick
                        ),
                        SettingActionSpec(
                            key = KEY_WEB_DAV_RESTORE,
                            title = str(R.string.restore),
                            summary = str(R.string.restore_summary),
                            onClick = callbacks.onRestoreClick,
                            onLongClick = callbacks.onRestoreLongClick
                        ),
                        SettingActionSpec(
                            key = KEY_IMPORT_OLD,
                            title = str(R.string.menu_import_old_version),
                            summary = str(R.string.import_old_summary),
                            onClick = callbacks.onImportOld
                        )
                    )
                ),
                SettingSectionSpec(
                    title = str(R.string.web_dav_set),
                    items = listOf(
                        SettingChoiceSpec(
                            key = PreferKey.cloudStorageType,
                            title = str(R.string.cloud_storage),
                            options = storageOptions,
                            selectedValue = state.readString(
                                PreferKey.cloudStorageType,
                                CloudStorageType.WEBDAV.name
                            ),
                            onSelected = callbacks.onCloudStorageTypeSelected
                        ),
                        SettingActionSpec(
                            key = KEY_WEB_DAV_ACCOUNT_MANAGE,
                            title = str(R.string.webdav_account_manage),
                            summary = state.webDavAccountSummary,
                            visible = state.webDavVisible,
                            fallbackTargetKey = PreferKey.cloudStorageType,
                            onClick = callbacks.onWebDavAccountClick
                        ),
                        SettingActionSpec(
                            key = PreferKey.webDavDir,
                            title = str(R.string.sub_dir),
                            summary = state.webDavDirSummary,
                            visible = state.webDavVisible,
                            fallbackTargetKey = PreferKey.cloudStorageType,
                            onClick = callbacks.onWebDavDirClick
                        ),
                        SettingActionSpec(
                            key = KEY_S3_CONTAINER_MANAGE,
                            navigates = true,
                            title = str(R.string.s3_container_manage),
                            summary = str(R.string.s3_container_manage_summary),
                            visible = state.s3Visible,
                            fallbackTargetKey = PreferKey.cloudStorageType,
                            onClick = callbacks.onS3ContainerManageClick
                        ),
                        toggle(
                            key = PreferKey.autoSwitchS3Container,
                            titleResId = R.string.s3_auto_switch_container,
                            summaryResId = R.string.s3_auto_switch_container_summary,
                            defaultValue = true,
                            visible = state.s3Visible,
                            fallbackTargetKey = PreferKey.cloudStorageType
                        ),
                        SettingActionSpec(
                            key = PreferKey.webDavDeviceName,
                            title = str(R.string.webdav_device_name),
                            summary = state.webDavDeviceNameSummary,
                            onClick = callbacks.onWebDavDeviceNameClick
                        ),
                        SettingActionSpec(
                            key = KEY_LIBRARY_CONTAINER_MANAGE,
                            navigates = true,
                            title = str(R.string.backup_library_container_title),
                            summary = str(R.string.backup_library_container_summary),
                            onClick = callbacks.onLibraryContainerManageClick
                        ),
                        toggle(
                            key = PreferKey.webDavDeleteOldBackup,
                            titleResId = R.string.webdav_delete_old_backup_t,
                            summaryResId = R.string.webdav_delete_old_backup_s,
                            defaultValue = false
                        ),
                        toggle(
                            key = PreferKey.webDavBackupCover,
                            titleResId = R.string.webdav_backup_cover_t,
                            summaryResId = R.string.webdav_backup_cover_s,
                            defaultValue = false
                        ),
                        SettingSwitchSpec(
                            key = PreferKey.syncThemePackages,
                            title = str(R.string.sync_theme_packages),
                            summary = str(R.string.sync_theme_packages_summary),
                            checked = state.readBool(PreferKey.syncThemePackages, false),
                            onCheckedChange = callbacks.onSyncThemePackagesChange
                        ),
                        toggle(
                            key = PreferKey.syncBookProgress,
                            titleResId = R.string.sync_book_progress_t,
                            summaryResId = R.string.sync_book_progress_s,
                            defaultValue = true
                        ),
                        toggle(
                            key = PreferKey.syncBookProgressPlus,
                            titleResId = R.string.sync_book_progress_plus_t,
                            summaryResId = R.string.sync_book_progress_plus_s,
                            defaultValue = false,
                            enabled = state.syncBookProgress,
                            indentLevel = 1
                        )
                    )
                ),
                SettingSectionSpec(
                    title = str(R.string.backup_section_policy),
                    items = listOf(
                        SettingActionSpec(
                            key = PreferKey.restoreIgnore,
                            navigates = true,
                            title = str(R.string.restore_ignore),
                            summary = str(R.string.restore_ignore_summary),
                            onClick = callbacks.onBackupIgnoreClick
                        ),
                        toggle(
                            key = PreferKey.backupBookFiles,
                            titleResId = R.string.backup_book_files_t,
                            summaryResId = R.string.backup_book_files_s,
                            defaultValue = false
                        ),
                        toggle(
                            key = PreferKey.backupAssetsSeparately,
                            titleResId = R.string.backup_assets_separately_t,
                            summaryResId = R.string.backup_assets_separately_s,
                            defaultValue = true
                        ),
                        toggle(
                            key = PreferKey.backupLargeMediaAssets,
                            titleResId = R.string.backup_large_media_assets_t,
                            summaryResId = R.string.backup_large_media_assets_s,
                            defaultValue = false,
                            enabled = state.backupAssetsSeparately,
                            indentLevel = 1
                        ),
                        toggle(
                            key = PreferKey.onlyLatestBackup,
                            titleResId = R.string.only_latest_backup_t,
                            summaryResId = R.string.only_latest_backup_s,
                            defaultValue = true
                        ),
                        toggle(
                            key = PreferKey.autoCheckNewBackup,
                            titleResId = R.string.auto_check_new_backup_t,
                            summaryResId = R.string.auto_check_new_backup_s,
                            defaultValue = true
                        ),
                        toggle(
                            key = PreferKey.autoBackupOnShelfChange,
                            titleResId = R.string.auto_backup_on_shelf_change_t,
                            summaryResId = R.string.auto_backup_on_shelf_change_s,
                            defaultValue = false
                        ),
                        toggle(
                            key = PreferKey.overwriteShelfOnRestore,
                            titleResId = R.string.restore_overwrite_shelf_t,
                            summaryResId = R.string.restore_overwrite_shelf_s,
                            defaultValue = false
                        )
                    )
                )
            )
        )
    }
}
