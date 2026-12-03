package io.legado.app.ui.config

import android.content.Context
import android.net.Uri
import android.os.Bundle
import android.provider.DocumentsContract
import android.view.Menu
import android.view.MenuInflater
import android.view.MenuItem
import android.view.View
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.edit
import androidx.core.net.toUri
import androidx.core.view.MenuProvider
import androidx.documentfile.provider.DocumentFile
import androidx.fragment.app.activityViewModels
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import io.legado.app.R
import io.legado.app.constant.AppConst
import io.legado.app.constant.AppLog
import io.legado.app.constant.NotificationId
import io.legado.app.constant.PreferKey
import io.legado.app.exception.NoStackTraceException
import io.legado.app.help.AppCloudStorage
import io.legado.app.help.LifecycleHelp
import io.legado.app.lib.cloud.CloudStorageFile
import io.legado.app.lib.cloud.CloudStorageType
import io.legado.app.lib.cloud.S3CapacityFullException
import io.legado.app.lib.dialogs.SelectItem
import io.legado.app.help.config.AppConfig
import io.legado.app.help.config.LocalConfig
import io.legado.app.help.config.SecurePrefs
import io.legado.app.help.coroutine.Coroutine
import io.legado.app.help.storage.AssetLayer
import io.legado.app.help.storage.AssetsBackupManager
import io.legado.app.help.storage.Backup
import io.legado.app.help.storage.BackupConfig
import io.legado.app.help.storage.BackupProgress
import io.legado.app.help.storage.BackupProgressHolder
import io.legado.app.help.storage.BackupStage
import io.legado.app.help.storage.ImportOldData
import io.legado.app.help.storage.Restore
import io.legado.app.help.storage.WebDavPayloadTooLargeException
import io.legado.app.lib.permission.Permissions
import io.legado.app.lib.permission.PermissionsCompat
import io.legado.app.ui.about.AppLogDialog
import io.legado.app.ui.config.compose.ComposeSettingFragment
import io.legado.app.ui.config.compose.SettingActionSpec
import io.legado.app.ui.config.compose.SettingChoiceOption
import io.legado.app.ui.config.compose.SettingChoiceSpec
import io.legado.app.ui.config.compose.SettingPageSpec
import io.legado.app.ui.config.compose.SettingSectionSpec
import io.legado.app.ui.config.compose.SettingSwitchSpec
import io.legado.app.ui.file.HandleFileContract
import io.legado.app.ui.widget.dialog.BackupProgressDialog
import io.legado.app.ui.widget.dialog.WaitDialog
import io.legado.app.ui.widget.compose.showComposeChoiceListDialog
import io.legado.app.ui.widget.compose.showComposeConfirmDialog
import io.legado.app.ui.widget.compose.showComposeMultiChoiceDialog
import io.legado.app.ui.widget.compose.showComposeTextFormDialog
import io.legado.app.ui.widget.compose.showComposeTextInputDialog
import io.legado.app.utils.FileDoc
import io.legado.app.utils.applyTint
import io.legado.app.utils.checkWrite
import io.legado.app.utils.defaultSharedPreferences
import io.legado.app.utils.getPrefString
import io.legado.app.utils.isContentScheme
import io.legado.app.utils.launch
import io.legado.app.utils.putPrefBoolean
import io.legado.app.utils.showDialogFragment
import io.legado.app.utils.showHelp
import io.legado.app.utils.startActivity
import io.legado.app.utils.toastOnUi
import kotlinx.coroutines.Dispatchers.IO
import kotlinx.coroutines.Dispatchers.Main
import kotlinx.coroutines.Job
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import splitties.init.appCtx
import java.io.File

class BackupConfigFragment : ComposeSettingFragment(), MenuProvider {

    private companion object {
        const val KEY_WEB_DAV_ACCOUNT_MANAGE = "webDavAccountManage"
        const val KEY_S3_CONTAINER_MANAGE = "s3ContainerManage"
        const val KEY_LIBRARY_CONTAINER_MANAGE = "libraryContainerManage"
        const val KEY_WEB_DAV_BACKUP = "web_dav_backup"
        const val KEY_WEB_DAV_RESTORE = "web_dav_restore"
        const val KEY_IMPORT_OLD = "import_old"
    }

    private enum class PendingBackupMode {
        ALL,
        PARAMS_ONLY,
        ASSETS_ONLY
    }

    private val viewModel by activityViewModels<ConfigViewModel>()
    private var _waitDialog: WaitDialog? = null
    private var _backupProgressDialog: BackupProgressDialog? = null
    private var restoreJob: Job? = null
    private var activeBackupPath: String? = null
    private var pendingS3FullBackupPath: String? = null
    private var pendingBackupMode = PendingBackupMode.ALL
    private var assetsBackupState: AssetsBackupManager.AssetsBackupState =
        AssetsBackupManager.state.value

    /**
     * 旧版数据选择器：默认选数据目录，附加动作可选旧版备份压缩包(zip)
     * 或单个旧版 json 文件（myBookShelf.json 等）。
     */
    private val restoreOldParam: HandleFileContract.HandleFileParam.() -> Unit = {
        title = str(R.string.menu_import_old_version)
        mode = HandleFileContract.DIR
        allowExtensions = arrayOf("zip", "json")
        otherActions = arrayListOf(
            SelectItem(str(R.string.select_zip_backup), HandleFileContract.FILE)
        )
    }

    private val selectBackupPath = registerForActivityResult(HandleFileContract()) {
        it.uri?.let { uri ->
            if (uri.isContentScheme()) {
                AppConfig.backupPath = uri.toString()
            } else {
                AppConfig.backupPath = uri.path
            }
        }
    }
    private val backupDir = registerForActivityResult(HandleFileContract()) { result ->
        val mode = pendingBackupMode
        pendingBackupMode = PendingBackupMode.ALL
        result.uri?.let { uri ->
            if (uri.isContentScheme()) {
                AppConfig.backupPath = uri.toString()
                dispatchBackupAfterDir(uri.toString(), mode)
            } else {
                uri.path?.let { path ->
                    AppConfig.backupPath = path
                    dispatchBackupAfterDir(path, mode)
                }
            }
        }
    }
    private val restoreDoc = registerForActivityResult(HandleFileContract()) {
        it.uri?.let { uri ->
            val selectedName = Restore.resolveUriFileName(appCtx, uri)
            if (selectedName?.startsWith("backup_assets", ignoreCase = true) == true) {
                confirmLocalAssetsOnlyRestore(uri, selectedName)
                return@let
            }
            obtainWaitDialog().setText(R.string.restore)
            obtainWaitDialog().show()
            val task = Coroutine.async(Coroutine.defaultScope) {
                val packageType = Restore.peekPackageType(appCtx, uri)
                val assetsUris = if (packageType == Restore.PackageType.FULL) {
                    findLocalAssetsUris(uri)
                } else {
                    emptyList()
                }
                packageType to assetsUris
            }.onSuccess { (packageType, assetsUris) ->
                _waitDialog?.dismiss()
                when (packageType) {
                    Restore.PackageType.ASSETS_ONLY -> {
                        confirmLocalAssetsOnlyRestore(uri, selectedName)
                    }
                    Restore.PackageType.UNKNOWN -> {
                        view?.post {
                            showComposeConfirmDialog(
                                title = str(R.string.restore),
                                message = str(R.string.restore_unknown_package_confirm),
                                onPositive = {
                                    startLocalRestore(uri, emptyList(), assetsOnly = false)
                                }
                            )
                        }
                    }
                    Restore.PackageType.FULL -> {
                        askLocalRestore(uri, assetsUris)
                    }
                }
            }.onError {
                _waitDialog?.dismiss()
                askLocalRestore(uri, emptyList(), assetsOnly = null)
            }
            obtainWaitDialog().setOnCancelListener {
                task.cancel()
            }
        }
    }
    private val restoreOld = registerForActivityResult(HandleFileContract()) {
        it.uri?.let { uri ->
            obtainWaitDialog().setText(R.string.loading)
            obtainWaitDialog().show()
            val task = Coroutine.async(Coroutine.defaultScope) {
                ImportOldData.importUri(appCtx, uri)
            }.onSuccess { summary ->
                _waitDialog?.dismiss()
                appCtx.toastOnUi(summary)
            }.onError {
                _waitDialog?.dismiss()
                AppLog.put(appCtx.getString(R.string.backup_legacy_import_fail, it.localizedMessage), it)
                appCtx.toastOnUi(appCtx.getString(R.string.backup_legacy_import_fail, it.localizedMessage))
            }
            obtainWaitDialog().setOnCancelListener {
                task.cancel()
            }
        }
    }

    override val titleRes: Int = R.string.backup_restore

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        migrateCloudStoragePreferenceTypes()
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        activity?.addMenuProvider(this, viewLifecycleOwner)
        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                AssetsBackupManager.state.collect { state ->
                    if (assetsBackupState != state) {
                        assetsBackupState = state
                        refreshSettings()
                    }
                }
            }
        }
        if (!LocalConfig.backupHelpVersionIsLast) {
            showHelp("webDavHelp")
        }
    }

    override fun onCreateMenu(menu: Menu, menuInflater: MenuInflater) {
        menuInflater.inflate(R.menu.backup_restore, menu)
        menu.applyTint(ctx)
    }

    override fun onMenuItemSelected(menuItem: MenuItem): Boolean {
        when (menuItem.itemId) {
            R.id.menu_help -> {
                showHelp("webDavHelp")
                return true
            }

            R.id.menu_log -> showDialogFragment<AppLogDialog>()
        }
        return false
    }

    override fun buildPageSpec(): SettingPageSpec {
        val type = CloudStorageType.from(ctx.getPrefString(PreferKey.cloudStorageType))
        val webDavVisible = type == CloudStorageType.WEBDAV
        val s3Visible = type == CloudStorageType.S3
        val syncBookProgress = booleanSetting(PreferKey.syncBookProgress, true)
        return SettingPageSpec(
            titleRes = titleRes,
            sections = listOf(
                SettingSectionSpec(
                    title = str(R.string.web_dav_set),
                    items = listOf(
                        choice(
                            key = PreferKey.cloudStorageType,
                            title = str(R.string.cloud_storage),
                            entriesRes = R.array.cloud_storage_types,
                            valuesRes = R.array.cloud_storage_type_values,
                            defaultValue = CloudStorageType.WEBDAV.name
                        ),
                        SettingActionSpec(
                            key = KEY_WEB_DAV_ACCOUNT_MANAGE,
                            title = str(R.string.webdav_account_manage),
                            summary = webDavAccountSummary(),
                            visible = webDavVisible,
                            onClick = ::showWebDavAccountDialog
                        ),
                        SettingActionSpec(
                            key = PreferKey.webDavDir,
                            title = str(R.string.sub_dir),
                            summary = AppConfig.webDavDir ?: "legado",
                            visible = webDavVisible,
                            onClick = {
                                showTextSettingDialog(
                                    key = PreferKey.webDavDir,
                                    title = str(R.string.sub_dir),
                                    initialValue = AppConfig.webDavDir ?: "legado"
                                )
                            }
                        ),
                        SettingActionSpec(
                            key = PreferKey.webDavDeviceName,
                            title = str(R.string.webdav_device_name),
                            summary = ctx.getPrefString(PreferKey.webDavDeviceName),
                            onClick = {
                                showTextSettingDialog(
                                    key = PreferKey.webDavDeviceName,
                                    title = str(R.string.webdav_device_name),
                                    initialValue = AppConfig.webDavDeviceName ?: ""
                                )
                            }
                        ),
                        switch(
                            key = PreferKey.webDavDeleteOldBackup,
                            title = str(R.string.webdav_delete_old_backup_t),
                            summary = str(R.string.webdav_delete_old_backup_s),
                            defaultValue = false
                        ),
                        switch(
                            key = PreferKey.webDavBackupCover,
                            title = str(R.string.webdav_backup_cover_t),
                            summary = str(R.string.webdav_backup_cover_s),
                            defaultValue = false
                        ),
                        SettingActionSpec(
                            key = KEY_S3_CONTAINER_MANAGE,
                            navigates = true,
                            title = str(R.string.s3_container_manage),
                            summary = str(R.string.s3_container_manage_summary),
                            visible = s3Visible,
                            onClick = {
                                ctx.startActivity<S3ContainerManageActivity>()
                            }
                        ),
                        SettingActionSpec(
                            key = KEY_LIBRARY_CONTAINER_MANAGE,
                            navigates = true,
                            title = str(R.string.backup_library_container_title),
                            summary = str(R.string.backup_library_container_summary),
                            onClick = {
                                ctx.startActivity<LibraryContainerManageActivity>()
                            }
                        ),
                        SettingSwitchSpec(
                            key = PreferKey.autoSwitchS3Container,
                            title = str(R.string.s3_auto_switch_container),
                            summary = str(R.string.s3_auto_switch_container_summary),
                            checked = booleanSetting(PreferKey.autoSwitchS3Container, true),
                            visible = s3Visible,
                            onCheckedChange = {
                                updateBooleanSetting(PreferKey.autoSwitchS3Container, it)
                            }
                        ),
                        SettingSwitchSpec(
                            key = PreferKey.syncThemePackages,
                            title = str(R.string.sync_theme_packages),
                            summary = str(R.string.sync_theme_packages_summary),
                            checked = booleanSetting(PreferKey.syncThemePackages, false),
                            onCheckedChange = { checked ->
                                if (checked && !hasCloudStorageAccount()) {
                                    toastOnUi(R.string.cloud_storage_config_required)
                                } else {
                                    updateBooleanSetting(PreferKey.syncThemePackages, checked)
                                }
                            }
                        ),
                        switch(
                            key = PreferKey.syncBookProgress,
                            title = str(R.string.sync_book_progress_t),
                            summary = str(R.string.sync_book_progress_s),
                            defaultValue = true
                        ),
                        SettingSwitchSpec(
                            key = PreferKey.syncBookProgressPlus,
                            title = str(R.string.sync_book_progress_plus_t),
                            summary = str(R.string.sync_book_progress_plus_s),
                            checked = booleanSetting(PreferKey.syncBookProgressPlus, false),
                            enabled = syncBookProgress,
                            onCheckedChange = {
                                updateBooleanSetting(PreferKey.syncBookProgressPlus, it)
                            }
                        )
                    )
                ),
                SettingSectionSpec(
                    title = str(R.string.backup_restore),
                    items = listOf(
                        SettingActionSpec(
                            key = PreferKey.backupPath,
                            title = str(R.string.backup_path),
                            summary = AppConfig.backupPath ?: str(R.string.select_backup_path),
                            onClick = { selectBackupPath.launch() }
                        ),
                        SettingActionSpec(
                            key = KEY_WEB_DAV_BACKUP,
                            title = str(R.string.backup),
                            summary = backupActionSummary(),
                            onClick = { backup() },
                            onLongClick = if (AppConfig.backupAssetsSeparately) {
                                { showSplitBackupDialog() }
                            } else {
                                null
                            }
                        ),
                        SettingActionSpec(
                            key = KEY_WEB_DAV_RESTORE,
                            title = str(R.string.restore),
                            summary = str(R.string.restore_summary),
                            onClick = { restore() },
                            onLongClick = { restoreFromLocal() }
                        ),
                        SettingActionSpec(
                            key = PreferKey.restoreIgnore,
                            title = str(R.string.restore_ignore),
                            summary = str(R.string.restore_ignore_summary),
                            onClick = ::backupIgnore
                        ),
                        SettingActionSpec(
                            key = KEY_IMPORT_OLD,
                            title = str(R.string.menu_import_old_version),
                            summary = str(R.string.import_old_summary),
                            onClick = { restoreOld.launch(restoreOldParam) }
                        ),
                        switch(
                            key = PreferKey.backupBookFiles,
                            title = str(R.string.backup_book_files_t),
                            summary = str(R.string.backup_book_files_s),
                            defaultValue = false
                        ),
                        switch(
                            key = PreferKey.backupAssetsSeparately,
                            title = str(R.string.backup_assets_separately_t),
                            summary = str(R.string.backup_assets_separately_s),
                            defaultValue = true
                        ),
                        switch(
                            key = PreferKey.backupLargeMediaAssets,
                            title = str(R.string.backup_large_media_assets_t),
                            summary = str(R.string.backup_large_media_assets_s),
                            defaultValue = false
                        ),
                        switch(
                            key = PreferKey.onlyLatestBackup,
                            title = str(R.string.only_latest_backup_t),
                            summary = str(R.string.only_latest_backup_s),
                            defaultValue = true
                        ),
                        switch(
                            key = PreferKey.autoCheckNewBackup,
                            title = str(R.string.auto_check_new_backup_t),
                            summary = str(R.string.auto_check_new_backup_s),
                            defaultValue = true
                        ),
                        switch(
                            key = PreferKey.autoBackupOnShelfChange,
                            title = str(R.string.auto_backup_on_shelf_change_t),
                            summary = str(R.string.auto_backup_on_shelf_change_s),
                            defaultValue = false
                        ),
                        switch(
                            key = PreferKey.overwriteShelfOnRestore,
                            title = str(R.string.restore_overwrite_shelf_t),
                            summary = str(R.string.restore_overwrite_shelf_s),
                            defaultValue = false
                        )
                    )
                )
            )
        )
    }

    private fun migrateCloudStoragePreferenceTypes() {
        val preferences = appCtx.defaultSharedPreferences
        val booleanDefaults = mapOf(
            PreferKey.s3PathStyle to true,
            PreferKey.autoSwitchS3Container to true,
            PreferKey.s3FullWebDavFallbackNeverRemind to false
        )
        booleanDefaults.forEach { (key, defaultValue) ->
            val raw = preferences.all[key]
            if (raw != null && raw !is Boolean) {
                val value = when (raw) {
                    is String -> raw.toBooleanStrictOrNull() ?: (raw == "1")
                    is Number -> raw.toInt() != 0
                    else -> defaultValue
                }
                preferences.edit().putBoolean(key, value).apply()
            }
        }
    }

    override fun onSettingPreferenceChanged(key: String) {
        when (key) {
            PreferKey.backupPath,
            PreferKey.webDavDeviceName -> refreshSettings()

            PreferKey.cloudStorageType,
            PreferKey.webDavUrl,
            PreferKey.webDavAccount,
            PreferKey.webDavPassword,
            PreferKey.webDavDir -> view?.post {
                refreshSettings()
                viewModel.upCloudStorageConfig()
            }

            PreferKey.s3Containers,
            PreferKey.s3ContainerSelections,
            PreferKey.autoSwitchS3Container -> view?.post {
                refreshSettings()
                viewModel.upCloudStorageConfig()
            }
        }
    }

    private fun switch(
        key: String,
        title: String,
        summary: String,
        defaultValue: Boolean
    ): SettingSwitchSpec {
        return SettingSwitchSpec(
            key = key,
            title = title,
            summary = summary,
            checked = booleanSetting(key, defaultValue),
            onCheckedChange = { updateBooleanSetting(key, it) }
        )
    }

    private fun choice(
        key: String,
        title: String,
        entriesRes: Int,
        valuesRes: Int,
        defaultValue: String
    ): SettingChoiceSpec {
        val options = choiceOptions(entriesRes, valuesRes)
        return SettingChoiceSpec(
            key = key,
            title = title,
            summary = choiceLabel(options, stringSetting(key, defaultValue)),
            options = options,
            selectedValue = stringSetting(key, defaultValue),
            onSelected = { updateStringSetting(key, it) }
        )
    }

    private fun choiceOptions(
        entriesRes: Int,
        valuesRes: Int
    ): List<SettingChoiceOption> {
        val entries = ctx.resources.getStringArray(entriesRes)
        val values = ctx.resources.getStringArray(valuesRes)
        return values.mapIndexed { index, value ->
            SettingChoiceOption(
                value = value,
                label = entries.getOrElse(index) { value }
            )
        }
    }

    private fun choiceLabel(
        options: List<SettingChoiceOption>,
        selectedValue: String
    ): String {
        return options.firstOrNull { it.value == selectedValue }
            ?.label
            ?.toString()
            ?: selectedValue
    }

    private fun showTextSettingDialog(
        key: String,
        title: String,
        initialValue: String
    ) {
        showComposeTextInputDialog(
            title = title,
            hint = title,
            initialValue = initialValue,
            onPositive = {
                appCtx.defaultSharedPreferences.edit {
                    putString(key, it.trim())
                }
            }
        )
    }

    private fun hasCloudStorageAccount(): Boolean {
        return when (CloudStorageType.from(ctx.getPrefString(PreferKey.cloudStorageType))) {
            CloudStorageType.WEBDAV -> hasWebDavAccount()
            CloudStorageType.S3 -> hasS3Account()
        }
    }

    private fun hasWebDavAccount(): Boolean {
        return !ctx.getPrefString(PreferKey.webDavAccount).isNullOrBlank()
                && !SecurePrefs.read(PreferKey.webDavPassword).isNullOrBlank()
    }

    private fun hasS3Account(): Boolean {
        return AppCloudStorage.listContainers().any {
            it.enabled && it.endpoint.isNotBlank() && it.bucket.isNotBlank()
                    && it.accessKey.isNotBlank() && it.secretKey.isNotBlank()
        }
    }

    private fun backupActionSummary(): String {
        val base = str(R.string.backup_summary)
        val status = when (val state = assetsBackupState) {
            AssetsBackupManager.AssetsBackupState.Idle -> null
            AssetsBackupManager.AssetsBackupState.Checking -> str(R.string.assets_backup_status_checking)
            is AssetsBackupManager.AssetsBackupState.Packing -> {
                if (state.layerLabel.isNotBlank() && state.total > 0) {
                    str(R.string.assets_backup_status_packing_layer, state.layerLabel, state.current, state.total)
                } else {
                    str(R.string.assets_backup_status_packing)
                }
            }
            is AssetsBackupManager.AssetsBackupState.Uploading -> {
                if (state.layerLabel.isNotBlank() && state.total > 0) {
                    str(R.string.assets_backup_status_uploading_layer, state.layerLabel, state.current, state.total)
                } else {
                    str(R.string.assets_backup_status_uploading)
                }
            }
            AssetsBackupManager.AssetsBackupState.SkippedUnchanged -> str(R.string.assets_backup_status_skipped)
            is AssetsBackupManager.AssetsBackupState.Success -> when {
                state.cloudUploaded -> str(R.string.assets_backup_status_success_cloud)
                state.localSaved -> str(R.string.assets_backup_status_success_local)
                else -> str(R.string.assets_backup_synced)
            }
            is AssetsBackupManager.AssetsBackupState.Failed ->
                str(R.string.assets_backup_status_failed, state.message)
        }
        return if (status != null) "$base\n$status" else base
    }

    private fun webDavAccountSummary(): String {
        val url = ctx.getPrefString(PreferKey.webDavUrl).orEmpty()
        val account = ctx.getPrefString(PreferKey.webDavAccount).orEmpty()
        val password = SecurePrefs.read(PreferKey.webDavPassword).orEmpty()
        return when {
            url.isBlank() && account.isBlank() && password.isBlank() ->
                str(R.string.webdav_account_manage_summary)
            account.isBlank() ->
                url.ifBlank { str(R.string.webdav_account_manage_summary) }
            url.isBlank() ->
                account
            else ->
                "$url / $account"
        }
    }

    /**
     * 备份忽略设置
     */
    private fun backupIgnore() {
        val checkedIndices = BackupConfig.ignoreKeys.indices
            .filter { BackupConfig.ignoreConfig[BackupConfig.ignoreKeys[it]] ?: false }
            .toSet()
        showComposeMultiChoiceDialog(
            title = str(R.string.restore_ignore),
            labels = BackupConfig.ignoreTitle.toList(),
            checkedIndices = checkedIndices,
            negativeText = str(android.R.string.ok),
            onItemCheckedChange = { which, isChecked ->
                BackupConfig.ignoreKeys.getOrNull(which)?.let { key ->
                    BackupConfig.ignoreConfig[key] = isChecked
                    BackupConfig.saveIgnoreConfig()
                }
            }
        )
    }

    private fun showWebDavAccountDialog() {
        showComposeTextFormDialog(
            title = str(R.string.webdav_account_manage),
            labels = listOf(
                str(R.string.web_dav_url),
                str(R.string.web_dav_account),
                str(R.string.web_dav_pw)
            ),
            initialValues = listOf(
                ctx.getPrefString(PreferKey.webDavUrl).orEmpty(),
                ctx.getPrefString(PreferKey.webDavAccount).orEmpty(),
                SecurePrefs.read(PreferKey.webDavPassword).orEmpty()
            ),
            passwordFields = setOf(2),
            onPositive = { values ->
                appCtx.defaultSharedPreferences.edit {
                    putString(PreferKey.webDavUrl, values.getOrNull(0).orEmpty().trim())
                    putString(PreferKey.webDavAccount, values.getOrNull(1).orEmpty().trim())
                }
                // 与旧版一致：密码不做 trim（可能合法包含首尾空格），仅空串视为删除
                SecurePrefs.write(PreferKey.webDavPassword, values.getOrNull(2)?.ifEmpty { null })
                refreshSettings()
                viewModel.upCloudStorageConfig()
            }
        )
    }


    private fun showSplitBackupDialog() {
        val options = listOf(
            str(R.string.backup_params_only),
            str(R.string.backup_assets_only)
        )
        ctx.showComposeChoiceListDialog(
            title = str(R.string.backup),
            labels = options
        ) { index ->
            when (index) {
                0 -> backup(includeAssets = false)
                1 -> backupAssetsOnly()
            }
        }
    }

    private fun dispatchBackupAfterDir(backupPath: String, mode: PendingBackupMode) {
        when (mode) {
            PendingBackupMode.ALL -> backup(backupPath, includeAssets = true)
            PendingBackupMode.PARAMS_ONLY -> backup(backupPath, includeAssets = false)
            PendingBackupMode.ASSETS_ONLY -> enqueueAssetsOnlyBackup(backupPath)
        }
    }

    private fun backupAssetsOnly() {
        val backupPath = AppConfig.backupPath
        if (backupPath.isNullOrEmpty()) {
            pendingBackupMode = PendingBackupMode.ASSETS_ONLY
            backupDir.launch()
            return
        }
        if (backupPath.isContentScheme()) {
            lifecycleScope.launch {
                val canWrite = withContext(IO) {
                    FileDoc.fromDir(backupPath).checkWrite()
                }
                if (canWrite) {
                    enqueueAssetsOnlyBackup(backupPath)
                } else {
                    pendingBackupMode = PendingBackupMode.ASSETS_ONLY
                    backupDir.launch()
                }
            }
        } else {
            PermissionsCompat.Builder()
                .addPermissions(*Permissions.Group.STORAGE)
                .rationale(R.string.tip_perm_request_storage)
                .onGranted {
                    enqueueAssetsOnlyBackup(backupPath)
                }
                .request()
        }
    }

    private fun enqueueAssetsOnlyBackup(backupPath: String) {
        AssetsBackupManager.enqueueAsync(
            context = ctx.applicationContext,
            path = backupPath,
            uploadCloud = hasCloudStorageAccount(),
            uploadWebDavFallback = false,
            showUserFeedback = true,
            force = true
        )
    }

    fun backup(ignoreS3FullPrompt: Boolean = false, includeAssets: Boolean = true) {
        val backupPath = AppConfig.backupPath
        val mode = if (includeAssets) PendingBackupMode.ALL else PendingBackupMode.PARAMS_ONLY
        if (backupPath.isNullOrEmpty()) {
            pendingBackupMode = mode
            backupDir.launch()
        } else {
            if (backupPath.isContentScheme()) {
                lifecycleScope.launch {
                    val canWrite = withContext(IO) {
                        FileDoc.fromDir(backupPath).checkWrite()
                    }
                    if (canWrite) {
                        backup(
                            backupPath,
                            uploadCloud = true,
                            checkS3FullPrompt = !ignoreS3FullPrompt,
                            includeAssets = includeAssets
                        )
                    } else {
                        pendingBackupMode = mode
                        backupDir.launch()
                    }
                }
            } else {
                backupUsePermission(
                    backupPath,
                    checkS3FullPrompt = !ignoreS3FullPrompt,
                    includeAssets = includeAssets
                )
            }
        }
    }

    private fun backup(
        backupPath: String,
        uploadCloud: Boolean = true,
        uploadWebDavFallback: Boolean = false,
        checkS3FullPrompt: Boolean = true,
        includeAssets: Boolean = true
    ) {
        pendingBackupMode = if (includeAssets) PendingBackupMode.ALL else PendingBackupMode.PARAMS_ONLY
        if (uploadCloud && checkS3FullPrompt && shouldShowS3FullWebDavFallback()) {
            showS3FullWebDavFallbackDialog(backupPath)
            return
        }
        if (BackupProgressHolder.isRunning) {
            // 已有备份任务在后台进行，仅重新打开进度界面
            showBackupProgressDialog()
            return
        }
        activeBackupPath = backupPath
        BackupProgressHolder.update(BackupProgress(BackupStage.PREPARING))
        showBackupProgressDialog()
        val appContext = ctx.applicationContext
        // 使用全局协程：点「后台继续」或离开页面不会中断备份
        Coroutine.async(Coroutine.defaultScope) {
            Backup.backupLocked(
                context = appContext,
                path = backupPath,
                uploadCloud = uploadCloud,
                uploadWebDavFallback = uploadWebDavFallback,
                isManual = true,
                includeAssets = includeAssets
            ) { progress ->
                BackupProgressHolder.update(progress)
            }
        }.onSuccess {
            BackupProgressHolder.update(null)
            dismissBackupProgressDialog()
            notifyBackupResult(success = true, detail = null, includeAssets = includeAssets)
        }.onError { e ->
            BackupProgressHolder.update(null)
            dismissBackupProgressDialog()
            if (e is S3CapacityFullException && isAdded && showS3FullFallbackAfterFailure(backupPath)) {
                return@onError
            }
            if (e is WebDavPayloadTooLargeException && isAdded) {
                showComposeConfirmDialog(
                    title = str(R.string.backup),
                    message = e.localizedMessage,
                    positiveText = str(R.string.enable_backup_assets_separately),
                    onPositive = {
                        ctx.putPrefBoolean(PreferKey.backupAssetsSeparately, true)
                        refreshSettings()
                        backup(ignoreS3FullPrompt = true, includeAssets = true)
                    }
                )
                return@onError
            }
            val detail = e.localizedMessage.orEmpty()
            AppLog.put(appCtx.getString(R.string.backup_fail, detail), e)
            notifyBackupResult(success = false, detail = detail, includeAssets = includeAssets)
        }.onFinally {
            activeBackupPath = null
        }
    }

    /**
     * 手动备份完成提醒：按用户离开与否分流。
     * - App 仍在前台且本页挂载 → 【弹窗】（用户大概率就在等结果，弹窗最醒目）；
     * - 用户点了「后台继续」离开本页、切到别的应用或锁屏 → 【系统通知】（autoCancel 自动消失）。
     *
     * 只服务设置页手动触发的备份：自动备份走 Backup.backup() 底层，不经过此回调，
     * 不会被提醒打扰（成功/失败都提醒仅针对手动备份）。
     *
     * 这里不做前台服务保活（方案 A 边界）：进程被系统回收时备份仍会中断，通知也不会发出——
     * 这是保守方案的已知取舍，需要「保证跑完」时再升级为前台服务（方案 B）。
     */
    private fun notifyBackupResult(
        success: Boolean,
        detail: String?,
        includeAssets: Boolean = true
    ) {
        val message = if (success) {
            if (includeAssets && AppConfig.backupAssetsSeparately) {
                appCtx.getString(R.string.backup_success_async_assets)
            } else {
                appCtx.getString(R.string.backup_success)
            }
        } else {
            appCtx.getString(R.string.backup_fail, detail.orEmpty())
        }
        // 前台且本页仍挂载 → 弹窗；任何弹窗失败（如 Activity 正销毁）都降级为通知兜底
        val hostReady = activity?.let { !it.isFinishing && !it.isDestroyed } == true &&
            !childFragmentManager.isStateSaved
        val shownAsDialog = LifecycleHelp.isAppForeground() && isAdded && hostReady && runCatching {
            showComposeConfirmDialog(
                title = appCtx.getString(R.string.backup),
                message = message,
                showNegative = false,
                onPositive = {}
            )
        }.isSuccess
        if (!shownAsDialog) {
            notifyBackupComplete(message)
        }
    }

    /** 后台完成通知：不跳转（用户选择「自动消失即可」）、不常驻、点击即清除。 */
    private fun notifyBackupComplete(message: String) {
        // targetSdk 36 发通知须有 POST_NOTIFICATIONS；用 Compat 的 notify 在无权限时不崩溃，
        // 这里再显式判一次：无权限则降级为 toast，保证后台结果「一定看得见」（不静默丢失）。
        if (!NotificationManagerCompat.from(appCtx).areNotificationsEnabled()) {
            appCtx.toastOnUi(message)
            return
        }
        val notification = NotificationCompat.Builder(appCtx, AppConst.channelIdDownload)
            .setSmallIcon(R.drawable.ic_backup)
            .setContentTitle(appCtx.getString(R.string.backup))
            .setContentText(message)
            .setStyle(NotificationCompat.BigTextStyle().bigText(message))
            .setAutoCancel(true)
            .setOngoing(false)
            .setOnlyAlertOnce(true)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .build()
        NotificationManagerCompat.from(appCtx).notify(NotificationId.BackupComplete, notification)
    }

    private fun showBackupProgressDialog() {
        val dialog = obtainBackupProgressDialog()
        if (!dialog.isShowing) {
            dialog.show()
        }
    }

    private fun dismissBackupProgressDialog() {
        _backupProgressDialog?.let { dialog ->
            if (dialog.isShowing) {
                dialog.dismiss()
            }
        }
    }

    // Dialog 一经创建便绑定创建时的 Activity：宿主 Activity 重建后旧实例
    // 持有失效 window token，show 会抛 BadTokenException，须以当前 Activity 重建
    private fun obtainWaitDialog(): WaitDialog {
        val context = ctx
        var dialog = _waitDialog
        if (dialog == null || dialog.context !== context) {
            dialog = WaitDialog(context).also { _waitDialog = it }
        }
        return dialog
    }

    private fun obtainBackupProgressDialog(): BackupProgressDialog {
        val context = ctx
        var dialog = _backupProgressDialog
        if (dialog == null || dialog.context !== context) {
            dialog = BackupProgressDialog(context).also { _backupProgressDialog = it }
        }
        return dialog
    }

    private fun shouldShowS3FullWebDavFallback(): Boolean {
        if (CloudStorageType.from(ctx.getPrefString(PreferKey.cloudStorageType)) != CloudStorageType.S3) {
            return false
        }
        if (appCtx.defaultSharedPreferences.getBoolean(PreferKey.s3FullWebDavFallbackNeverRemind, false)) {
            return false
        }
        val items = AppCloudStorage.listContainers().filter { it.enabled }
        return items.isNotEmpty() && items.all { it.isFull }
    }

    private fun showS3FullFallbackAfterFailure(backupPath: String): Boolean {
        if (appCtx.defaultSharedPreferences.getBoolean(PreferKey.s3FullWebDavFallbackNeverRemind, false)) {
            return false
        }
        showS3FullWebDavFallbackDialog(backupPath)
        return true
    }

    private fun showS3FullWebDavFallbackDialog(backupPath: String) {
        pendingS3FullBackupPath = backupPath
        val hasWebDav = !ctx.getPrefString(PreferKey.webDavAccount).isNullOrBlank()
                && !SecurePrefs.read(PreferKey.webDavPassword).isNullOrBlank()
        val messageRes = if (hasWebDav) {
            R.string.s3_full_webdav_fallback_message
        } else {
            R.string.s3_full_no_webdav_fallback_message
        }
        val neverRemind = {
            appCtx.defaultSharedPreferences.edit {
                putBoolean(PreferKey.s3FullWebDavFallbackNeverRemind, true)
            }
            retryActiveBackup(uploadCloud = false, uploadWebDavFallback = false)
        }
        if (hasWebDav) {
            showComposeConfirmDialog(
                title = str(R.string.s3_full_webdav_fallback_title),
                message = str(messageRes),
                positiveText = str(R.string.s3_full_webdav_fallback_upload),
                negativeText = str(R.string.s3_full_webdav_fallback_ignore),
                neutralText = str(R.string.s3_full_webdav_fallback_never),
                onPositive = {
                    retryActiveBackup(uploadCloud = true, uploadWebDavFallback = true)
                },
                onNegative = {
                    retryActiveBackup(uploadCloud = false, uploadWebDavFallback = false)
                },
                onNeutral = neverRemind
            )
        } else {
            showComposeConfirmDialog(
                title = str(R.string.s3_full_webdav_fallback_title),
                message = str(messageRes),
                positiveText = str(R.string.s3_full_webdav_fallback_ignore),
                neutralText = str(R.string.s3_full_webdav_fallback_never),
                showNegative = false,
                onPositive = {
                    retryActiveBackup(uploadCloud = false, uploadWebDavFallback = false)
                },
                onNeutral = neverRemind
            )
        }
    }

    private fun retryActiveBackup(uploadCloud: Boolean, uploadWebDavFallback: Boolean) {
        val path = pendingS3FullBackupPath ?: activeBackupPath
        val includeAssets = pendingBackupMode != PendingBackupMode.PARAMS_ONLY
        pendingS3FullBackupPath = null
        if (path.isNullOrBlank()) {
            backup(ignoreS3FullPrompt = true, includeAssets = includeAssets)
        } else {
            backup(
                path,
                uploadCloud = uploadCloud,
                uploadWebDavFallback = uploadWebDavFallback,
                checkS3FullPrompt = false,
                includeAssets = includeAssets
            )
        }
    }
    private fun backupUsePermission(
        path: String,
        checkS3FullPrompt: Boolean = true,
        includeAssets: Boolean = true
    ) {
        PermissionsCompat.Builder()
            .addPermissions(*Permissions.Group.STORAGE)
            .rationale(R.string.tip_perm_request_storage)
            .onGranted {
                backup(
                    path,
                    uploadCloud = true,
                    checkS3FullPrompt = checkS3FullPrompt,
                    includeAssets = includeAssets
                )
            }
            .request()
    }

    fun restore() {
        obtainWaitDialog().setText(R.string.loading)
        obtainWaitDialog().setOnCancelListener {
            restoreJob?.cancel()
        }
        obtainWaitDialog().show()
        Coroutine.async(Coroutine.defaultScope) {
            restoreJob = coroutineContext[Job]
            showRestoreDialog(ctx)
        }.onError {
            AppLog.put(appCtx.getString(R.string.backup_restore_fail, it.localizedMessage), it)
            if (context == null) {
                return@onError
            }
            showComposeConfirmDialog(
                title = str(R.string.restore),
                message = "Cloud storage error\n${it.localizedMessage}\nRestore from local backup?",
                onPositive = {
                    restoreFromLocal()
                }
            )
        }.onFinally {
            _waitDialog?.dismiss()
        }
    }

    private suspend fun showRestoreDialog(context: Context) {
        val (names, assetsFiles) = withContext(IO) {
            ensureCloudStorageForRestore()
            AppCloudStorage.getBackupNames() to AppCloudStorage.listAssetsBackupFiles()
        }
        if (AppCloudStorage.isJianGuoYun && names.size > 700) {
            context.toastOnUi(str(R.string.backup_nutstore_limit))
        }
        if (names.isEmpty() && assetsFiles.isEmpty()) {
            throw NoStackTraceException("Cloud storage backup file not found")
        }
        currentCoroutineContext().ensureActive()
        withContext(Main) {
            if (assetsFiles.isNotEmpty()) {
                val labels = listOf(context.getString(R.string.restore_assets_only)) + names
                context.showComposeChoiceListDialog(
                    title = context.getString(R.string.select_restore_file),
                    labels = labels
                ) { index ->
                    if (index == 0) {
                        view?.post {
                            showCloudAssetsRestoreDialog(context, assetsFiles)
                        }
                    } else if (index in 1 until labels.size) {
                        view?.post {
                            restoreWebDav(names[index - 1])
                        }
                    }
                }
            } else {
                context.showComposeChoiceListDialog(
                    title = context.getString(R.string.select_restore_file),
                    labels = names
                ) { index ->
                    if (index in 0 until names.size) {
                        view?.post {
                            restoreWebDav(names[index])
                        }
                    }
                }
            }
        }
    }

    private fun showCloudAssetsRestoreDialog(context: Context, assetsFiles: List<CloudStorageFile>) {
        val fileByName = assetsFiles.associateBy { it.displayName }
        val itemLabels = assetsFiles.map { file ->
            AssetLayer.formatAssetLabel(context, file.displayName, file.size)
        }
        val hasAllOption = assetsFiles.size > 1
        val labels = if (hasAllOption) {
            listOf(str(R.string.restore_all_cloud_assets)) + itemLabels
        } else {
            itemLabels
        }
        fun confirmSelection(selectedNames: List<String>) {
            if (selectedNames.isEmpty()) return
            val readableList = selectedNames.joinToString("\n") { fileName ->
                AssetLayer.formatAssetLabel(context, fileName, fileByName[fileName]?.size)
            }
            view?.post {
                showComposeConfirmDialog(
                    title = str(R.string.restore_assets_only),
                    message = str(R.string.restore_assets_only_confirm, readableList),
                    advancedToggleTitle = str(R.string.restore_advanced_options),
                    advancedCheckboxLabel = str(R.string.restore_mirror_mode_label),
                    onPositiveWithCheck = { mirror ->
                        startCloudAssetsRestore(selectedNames, overlay = !mirror)
                    }
                )
            }
        }
        context.showComposeChoiceListDialog(
            title = context.getString(R.string.restore_assets_only),
            labels = labels
        ) { index ->
            if (hasAllOption && index == 0) {
                val deviceGroups = assetsFiles
                    .groupBy { AssetLayer.extractDeviceSuffix(it.displayName) }
                    .entries
                    .mapNotNull { (suffix, files) ->
                        val groupNames = files.map { it.displayName }
                        val mainName = if (suffix != null) "backup2000-01-01-$suffix.zip" else "backup.zip"
                        val matched = AppCloudStorage.filterMatchingAssets(groupNames, mainName)
                            .ifEmpty { groupNames }
                        if (matched.isEmpty()) null else suffix to matched
                    }
                if (deviceGroups.size <= 1) {
                    confirmSelection(deviceGroups.firstOrNull()?.second.orEmpty())
                } else {
                    // 云端存在多台设备资源包时先选设备，避免跨设备混压覆盖
                    val groupLabels = deviceGroups.map { (suffix, names) ->
                        val deviceLabel = suffix ?: str(R.string.assets_layer_legacy)
                        "$deviceLabel (${names.size})"
                    }
                    view?.post {
                        context.showComposeChoiceListDialog(
                            title = str(R.string.restore_all_cloud_assets),
                            labels = groupLabels
                        ) { groupIndex ->
                            deviceGroups.getOrNull(groupIndex)?.second?.let(::confirmSelection)
                        }
                    }
                }
            } else {
                val fileIndex = if (hasAllOption) index - 1 else index
                val selected = assetsFiles.getOrNull(fileIndex)?.displayName?.let(::listOf).orEmpty()
                confirmSelection(selected)
            }
        }
    }

    private fun startCloudAssetsRestore(
        assetsFileNames: List<String>,
        overlay: Boolean = true
    ) {
        obtainWaitDialog().setText(R.string.restore)
        obtainWaitDialog().show()
        val task = Coroutine.async(Coroutine.defaultScope) {
            AppCloudStorage.restoreAssetsOnly(assetsFileNames, overlay)
        }.onError {
            AppLog.put(appCtx.getString(R.string.backup_cloud_restore_fail, it.localizedMessage), it)
            appCtx.toastOnUi(appCtx.getString(R.string.backup_cloud_restore_fail, it.localizedMessage))
        }.onFinally {
            _waitDialog?.dismiss()
        }
        obtainWaitDialog().setOnCancelListener {
            task.cancel()
        }
    }

    private suspend fun ensureCloudStorageForRestore() {
        val currentType = CloudStorageType.from(ctx.getPrefString(PreferKey.cloudStorageType))
        if (currentType == CloudStorageType.S3 && hasS3Account()) {
            AppCloudStorage.upConfig()
            return
        }
        if (currentType == CloudStorageType.WEBDAV && hasWebDavAccount()) {
            AppCloudStorage.upConfig()
            return
        }
        val fallbackType = when {
            hasS3Account() -> CloudStorageType.S3
            hasWebDavAccount() -> CloudStorageType.WEBDAV
            else -> throw NoStackTraceException("Cloud storage is not configured")
        }
        appCtx.defaultSharedPreferences.edit {
            putString(PreferKey.cloudStorageType, fallbackType.name)
        }
        withContext(Main) {
            refreshSettings()
        }
        AppCloudStorage.upConfig()
    }

    private fun restoreWebDav(name: String) {
        Coroutine.async(Coroutine.defaultScope) {
            val allAssetFiles = AppCloudStorage.listAssetsBackupFiles()
            val matchedNames = AppCloudStorage.filterMatchingAssets(
                allAssetFiles.map { it.displayName },
                name
            )
            val fileByName = allAssetFiles.associateBy { it.displayName }
            matchedNames.map { matchedName ->
                matchedName to (fileByName[matchedName]?.size ?: 0L)
            }
        }.onError {
            startCloudRestore(name, emptyList())
        }.onSuccess { matchedAssets ->
            if (matchedAssets.isEmpty()) {
                startCloudRestore(name, emptyList())
            } else {
                val assetsNames = matchedAssets.map { it.first }
                view?.post {
                    val readableList = matchedAssets.joinToString("\n") { (fileName, size) ->
                        AssetLayer.formatAssetLabel(ctx, fileName, size)
                    }
                    showComposeConfirmDialog(
                        title = str(R.string.restore),
                        message = str(R.string.backup_assets_restore_message, readableList),
                        positiveText = str(R.string.ui_main_restore_all),
                        negativeText = str(R.string.ui_main_main_package_only),
                        advancedToggleTitle = str(R.string.restore_advanced_options),
                        advancedCheckboxLabel = str(R.string.restore_mirror_mode_label),
                        onPositiveWithCheck = { mirror ->
                            startCloudRestore(name, assetsNames, overlay = !mirror)
                        },
                        onNegative = { startCloudRestore(name, emptyList()) }
                    )
                }
            }
        }
    }

    private fun startCloudRestore(
        name: String,
        assetsFileNames: List<String>,
        overlay: Boolean = true
    ) {
        obtainWaitDialog().setText(R.string.restore)
        obtainWaitDialog().show()
        val task = Coroutine.async(Coroutine.defaultScope) {
            AppCloudStorage.restore(name, assetsFileNames, overlay)
        }.onError {
            AppLog.put(appCtx.getString(R.string.backup_cloud_restore_fail, it.localizedMessage), it)
            appCtx.toastOnUi(appCtx.getString(R.string.backup_cloud_restore_fail, it.localizedMessage))
        }.onFinally {
            _waitDialog?.dismiss()
        }
        obtainWaitDialog().setOnCancelListener {
            task.cancel()
        }
    }

    private fun restoreFromLocal() {
        restoreDoc.launch {
            title = str(R.string.select_restore_file)
            mode = HandleFileContract.FILE
            allowExtensions = arrayOf("zip")
        }
    }

    private fun resolveUriFileSize(uri: Uri): Long? {
        return runCatching {
            if (uri.isContentScheme()) {
                DocumentFile.fromSingleUri(appCtx, uri)?.length()?.takeIf { it > 0L }
            } else {
                uri.path?.let { File(it).length() }?.takeIf { it > 0L }
            }
        }.getOrNull()
    }

    private fun confirmLocalAssetsOnlyRestore(uri: Uri, fileName: String?) {
        val displayName = fileName ?: Restore.resolveUriFileName(appCtx, uri).orEmpty()
        val sizeBytes = resolveUriFileSize(uri)
        view?.post {
            val readableLabel = AssetLayer.formatAssetLabel(ctx, displayName, sizeBytes)
            showComposeConfirmDialog(
                title = str(R.string.restore_assets_only),
                message = str(R.string.restore_assets_only_confirm, readableLabel),
                advancedToggleTitle = str(R.string.restore_advanced_options),
                advancedCheckboxLabel = str(R.string.restore_mirror_mode_label),
                onPositiveWithCheck = { mirror ->
                    startLocalRestore(uri, emptyList(), assetsOnly = true, overlay = !mirror)
                }
            )
        }
    }

    /**
     * 本地恢复的资源包发现：优先扫描所选主包所在同级目录
     * （`file://` 直接取 `parentFile`；SAF URI 优先在已授权同级目录树查找，否则回退 `AppConfig.backupPath`），
     * 再按 [AppCloudStorage.filterMatchingAssets] 精准匹配设备后缀，防止多设备资源包混压覆盖。
     */
    private suspend fun findLocalAssetsUris(selectedUri: Uri): List<Triple<Uri, String, Long>> {
        val mainBackupName = if (selectedUri.isContentScheme()) {
            DocumentFile.fromSingleUri(appCtx, selectedUri)?.name
        } else {
            selectedUri.path?.let { File(it).name }
        }?.trim().orEmpty()
        val candidates = if (!selectedUri.isContentScheme()) {
            selectedUri.path?.let { File(it).parentFile }
                ?.takeIf { it.isDirectory }
                ?.let(::scanLocalAssetsInDir)
                .orEmpty()
        } else {
            findSafSiblingAssets(selectedUri) ?: run {
                val backupPath = AppConfig.backupPath?.takeIf { it.isNotBlank() }
                when {
                    backupPath == null -> emptyList()
                    backupPath.isContentScheme() -> scanLocalAssetsInTree(backupPath.toUri())
                    else -> scanLocalAssetsInDir(File(backupPath))
                }
            }
        }
        if (candidates.isEmpty()) return emptyList()
        val distinctCandidates = candidates
            .filter { !it.second.equals(mainBackupName, ignoreCase = true) }
            .distinctBy { it.second.lowercase() }
        if (mainBackupName.isBlank()) return distinctCandidates
        val matchedNames = AppCloudStorage.filterMatchingAssets(
            distinctCandidates.map { it.second },
            mainBackupName
        ).toSet()
        return distinctCandidates.filter { it.second in matchedNames }
    }

    private fun scanLocalAssetsInDir(dir: File): List<Triple<Uri, String, Long>> {
        if (!dir.isDirectory) return emptyList()
        return dir.listFiles()
            ?.filter { it.isFile && it.length() > 0L && AssetsBackupManager.isAssetsZipName(it.name) }
            ?.map { Triple(Uri.fromFile(it), it.name, it.length()) }
            .orEmpty()
    }

    private fun scanLocalAssetsInTree(treeUri: Uri): List<Triple<Uri, String, Long>> {
        return runCatching {
            DocumentFile.fromTreeUri(appCtx, treeUri)?.listFiles()
                ?.filter {
                    val name = it.name ?: return@filter false
                    it.isFile && it.length() > 0L && AssetsBackupManager.isAssetsZipName(name)
                }
                ?.mapNotNull { doc -> doc.name?.let { Triple(doc.uri, it, doc.length()) } }
                .orEmpty()
        }.getOrDefault(emptyList())
    }

    private fun findSafSiblingAssets(selectedUri: Uri): List<Triple<Uri, String, Long>>? {
        return runCatching {
            if (!DocumentsContract.isDocumentUri(appCtx, selectedUri)) return null
            val docId = DocumentsContract.getDocumentId(selectedUri)
            val authority = selectedUri.authority ?: return null
            appCtx.contentResolver.persistedUriPermissions.forEach { perm ->
                if (!perm.isReadPermission || perm.uri.authority != authority) return@forEach
                val treeId = runCatching { DocumentsContract.getTreeDocumentId(perm.uri) }.getOrNull()
                    ?: return@forEach
                val relative = when {
                    docId == treeId -> ""
                    treeId.endsWith(":") && docId.startsWith(treeId) -> docId.removePrefix(treeId)
                    treeId.endsWith("/") && docId.startsWith(treeId) -> docId.removePrefix(treeId)
                    docId.startsWith("$treeId/") -> docId.removePrefix("$treeId/")
                    else -> return@forEach
                }
                var dirDoc = DocumentFile.fromTreeUri(appCtx, perm.uri) ?: return@forEach
                if (relative.contains('/')) {
                    val parentSegments = relative.substringBeforeLast('/').split('/')
                    for (seg in parentSegments) {
                        if (seg.isBlank()) continue
                        dirDoc = dirDoc.findFile(seg)?.takeIf { it.isDirectory } ?: return@forEach
                    }
                }
                return dirDoc.listFiles()
                    .filter {
                        val name = it.name ?: return@filter false
                        it.isFile && it.length() > 0L && AssetsBackupManager.isAssetsZipName(name)
                    }
                    .mapNotNull { doc -> doc.name?.let { Triple(doc.uri, it, doc.length()) } }
            }
            null
        }.getOrNull()
    }

    private fun askLocalRestore(
        uri: Uri,
        assetsUris: List<Triple<Uri, String, Long>>,
        assetsOnly: Boolean? = false
    ) {
        if (assetsUris.isEmpty()) {
            startLocalRestore(uri, emptyList(), assetsOnly = assetsOnly)
            return
        }
        view?.post {
            val readableList = assetsUris.joinToString("\n") { (_, fileName, size) ->
                AssetLayer.formatAssetLabel(ctx, fileName, size)
            }
            showComposeConfirmDialog(
                title = str(R.string.restore),
                message = str(R.string.backup_assets_restore_path_message, readableList),
                positiveText = str(R.string.ui_main_restore_all),
                negativeText = str(R.string.ui_main_main_package_only),
                advancedToggleTitle = str(R.string.restore_advanced_options),
                advancedCheckboxLabel = str(R.string.restore_mirror_mode_label),
                onPositiveWithCheck = { mirror ->
                    startLocalRestore(
                        uri,
                        assetsUris.map { it.first },
                        assetsOnly = assetsOnly,
                        overlay = !mirror
                    )
                },
                onNegative = { startLocalRestore(uri, emptyList(), assetsOnly = assetsOnly) }
            )
        }
    }

    private fun startLocalRestore(
        uri: Uri,
        assetsUris: List<Uri>,
        assetsOnly: Boolean? = null,
        overlay: Boolean = true
    ) {
        obtainWaitDialog().setText(R.string.restore)
        obtainWaitDialog().show()
        val task = Coroutine.async(Coroutine.defaultScope) {
            Restore.restore(appCtx, uri, assetsUris, assetsOnly, overlay)
        }.onFinally {
            _waitDialog?.dismiss()
        }
        obtainWaitDialog().setOnCancelListener {
            task.cancel()
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        // 不走 getter：销毁阶段 requireContext 可能已不可用
        _waitDialog?.dismiss()
        _waitDialog = null
        _backupProgressDialog?.dismiss()
        _backupProgressDialog = null
    }

}
