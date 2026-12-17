package io.legado.app.ui.about

import android.net.Uri
import androidx.annotation.StringRes
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.lifecycleScope
import io.legado.app.R
import io.legado.app.constant.AppConst.appInfo
import io.legado.app.constant.AppLog
import io.legado.app.constant.PreferKey
import io.legado.app.help.CrashHandler
import io.legado.app.help.DiagnosticExporter
import io.legado.app.help.config.AppConfig
import io.legado.app.help.coroutine.Coroutine
import io.legado.app.help.update.AppUpdate
import io.legado.app.help.update.AppUpdateConfig
import io.legado.app.ui.config.compose.ComposeSettingFragment
import io.legado.app.ui.config.compose.SettingActionSpec
import io.legado.app.ui.config.compose.SettingHeaderSpec
import io.legado.app.ui.config.compose.SettingPageSpec
import io.legado.app.ui.config.compose.SettingSectionSpec
import io.legado.app.ui.config.compose.SettingSwitchSpec
import io.legado.app.ui.debuglog.DebugFloatingBallManager
import io.legado.app.ui.glass.rememberGlassConfigSignature
import io.legado.app.ui.widget.dialog.TextDialog
import io.legado.app.ui.widget.dialog.WaitDialog
import io.legado.app.ui.widget.compose.AppManagementCard
import io.legado.app.ui.widget.compose.rememberAppManagementPalette
import io.legado.app.ui.widget.compose.rememberHasUsableBgImage
import io.legado.app.ui.widget.compose.showComposeTextFormDialogWithChecks
import io.legado.app.utils.FileDoc
import io.legado.app.utils.createFileIfNotExist
import io.legado.app.utils.createFolderIfNotExist
import io.legado.app.utils.delete
import io.legado.app.utils.externalCache
import io.legado.app.utils.find
import io.legado.app.utils.list
import io.legado.app.utils.openInputStream
import io.legado.app.utils.openOutputStream
import io.legado.app.utils.openUrl
import io.legado.app.utils.putPrefBoolean
import io.legado.app.utils.showDialogFragment
import io.legado.app.utils.toastOnUi
import kotlinx.coroutines.delay
import splitties.init.appCtx
import java.io.File

class AboutFragment : ComposeSettingFragment() {

    private val waitDialog by lazy {
        WaitDialog(requireContext())
    }

    override val titleRes: Int = R.string.about

    override val autoOpenTargetItem: Boolean = false

    override fun buildPageSpec(): SettingPageSpec {
        return SettingPageSpec(
            titleRes = titleRes,
            header = SettingHeaderSpec { AboutSummaryHeader() },
            sections = listOf(
                SettingSectionSpec(
                    items = listOf(
                        action(
                            key = KEY_CONTRIBUTORS,
                            title = getString(R.string.contributors),
                            summary = getString(R.string.contributors_summary_sigma)
                        ) {
                            openUrl(R.string.contributors_url)
                        },
                        action(
                            key = KEY_UPDATE_LOG,
                            title = getString(R.string.update_log),
                            summary = "${getString(R.string.version)} ${appInfo.versionName}"
                        ) {
                            showMdFile(getString(R.string.update_log), "updateLog.md")
                        },
                        action(
                            key = KEY_CHECK_UPDATE,
                            title = getString(R.string.check_update)
                        ) {
                            checkUpdate()
                        },
                        action(
                            key = KEY_INTERNAL_BETA,
                            title = appCtx.getString(R.string.ui_main_beta),
                            summary = internalBetaSummary()
                        ) {
                            showInternalBetaDialog()
                        },
                        action(
                            key = KEY_UPDATE_ACCELERATION,
                            title = getString(R.string.update_acceleration_manage),
                            summary = AppUpdateConfig.summary(requireContext())
                        ) {
                            showUpdateAccelerationManage()
                        }
                    )
                ),
                SettingSectionSpec(
                    title = getString(R.string.other),
                    items = listOf(
                        action(
                            key = KEY_CRASH_LOG,
                            title = getString(R.string.crash_log)
                        ) {
                            showDialogFragment<CrashLogsDialog>()
                        },
                        action(
                            key = KEY_DEBUG_LOG,
                            title = getString(R.string.debug_log)
                        ) {
                            showDialogFragment<DebugLogDialog>()
                        },
                        SettingSwitchSpec(
                            key = PreferKey.debugLogFloatingBall,
                            title = getString(R.string.debug_floating_ball),
                            summary = getString(R.string.debug_floating_ball_summary),
                            checked = AppConfig.debugLogFloatingBall,
                            onCheckedChange = { checked ->
                                requireContext().putPrefBoolean(
                                    PreferKey.debugLogFloatingBall, checked
                                )
                                DebugFloatingBallManager.updateFloatingBallState(checked)
                            }
                        ),
                        action(
                            key = KEY_SAVE_LOG,
                            title = getString(R.string.save_log)
                        ) {
                            saveLog()
                        },
                        action(
                            key = KEY_CREATE_HEAP_DUMP,
                            title = getString(R.string.create_heap_dump)
                        ) {
                            createHeapDump()
                        },
                        action(
                            key = KEY_PRIVACY_POLICY,
                            title = getString(R.string.privacy_policy)
                        ) {
                            showMdFile(getString(R.string.privacy_policy), "privacyPolicy.md")
                        },
                        action(
                            key = KEY_LICENSE,
                            title = getString(R.string.license)
                        ) {
                            showMdFile(getString(R.string.license), "LICENSE.md")
                        },
                        action(
                            key = KEY_DISCLAIMER,
                            title = getString(R.string.disclaimer)
                        ) {
                            showMdFile(getString(R.string.disclaimer), "disclaimer.md")
                        }
                    )
                )
            )
        )
    }

    private fun action(
        key: String,
        title: CharSequence,
        summary: CharSequence? = null,
        onClick: () -> Unit
    ): SettingActionSpec {
        return SettingActionSpec(
            key = key,
            title = title,
            summary = summary,
            onClick = onClick
        )
    }

    private fun showUpdateAccelerationManage() {
        UpdateAcceleratorDialog.show(this) {
            refreshSettings()
        }
    }

    private fun internalBetaSummary(): String {
        val enabled = AppUpdateConfig.internalBetaConfigured
        val url = AppUpdateConfig.internalBetaUrl.orEmpty()
        return if (enabled) {
            appCtx.getString(R.string.ui_main_enabled, url)
        } else {
            appCtx.getString(R.string.ui_main_not_enabled)
        }
    }

    private fun showInternalBetaDialog() {
        showComposeTextFormDialogWithChecks(
            title = appCtx.getString(R.string.ui_main_beta_updates),
            labels = listOf("下载密钥", appCtx.getString(R.string.ui_main_download_url)),
            initialValues = listOf(
                AppUpdateConfig.internalBetaKey.orEmpty(),
                AppUpdateConfig.internalBetaUrl.orEmpty()
            ),
            passwordFields = setOf(0),
            checkboxLabels = listOf("启用内测版更新"),
            checkedIndices = if (AppUpdateConfig.internalBetaEnabled) setOf(0) else emptySet(),
            message = appCtx.getString(R.string.ui_main_when_enabled_update_checks_compare),
            validateInput = { values ->
                val key = values.getOrNull(0).orEmpty().trim()
                val url = values.getOrNull(1).orEmpty().trim()
                val hasAny = key.isNotBlank() || url.isNotBlank()
                !hasAny || (key.isNotBlank() && (url.startsWith("https://") || url.startsWith("http://")))
            },
            onPositive = { values, checked ->
                val key = values.getOrNull(0).orEmpty().trim()
                val url = values.getOrNull(1).orEmpty().trim()
                val valid = key.isNotBlank() && (url.startsWith("https://") || url.startsWith("http://"))
                AppUpdateConfig.internalBetaKey = key
                AppUpdateConfig.internalBetaUrl = url
                AppUpdateConfig.internalBetaEnabled = checked.getOrNull(0) == true && valid
                refreshSettings()
            }
        )
    }

    @Suppress("SameParameterValue")
    private fun openUrl(@StringRes addressID: Int) {
        requireContext().openUrl(getString(addressID))
    }

    /**
     * 显示md文件
     */
    private fun showMdFile(title: String, fileName: String) {
        val mdText = String(requireContext().assets.open(fileName).readBytes())
        showDialogFragment(TextDialog(title, mdText, TextDialog.Mode.MD))
    }

    /**
     * 检测更新
     */
    private fun checkUpdate() {
        waitDialog.show()
        AppUpdate.preferredUpdate.run {
            check(lifecycleScope)
                .onSuccess {
                    showDialogFragment(
                        UpdateDialog(it)
                    )
                }.onError {
                    showDialogFragment(
                        TextDialog(
                            getString(R.string.check_update),
                            if (AppUpdate.isLatestVersionError(it)) {
                                getString(R.string.update_no_new_version)
                            } else {
                                it.localizedMessage ?: getString(R.string.check_update)
                            },
                            TextDialog.Mode.TEXT
                        )
                    )
                }.onFinally {
                    waitDialog.dismiss()
                }
        }
    }

    private fun saveLog() {
        Coroutine.async(Coroutine.defaultScope) {
            val backupPath = AppConfig.backupPath ?: let {
                appCtx.toastOnUi(appCtx.getString(R.string.ui_main_backup_directory_not_set))
                return@async
            }
            if (!AppConfig.recordLog) {
                appCtx.toastOnUi(appCtx.getString(R.string.ui_main_logging_disabled_enable_it_under))
                delay(3000)
            }
            val doc = FileDoc.fromUri(Uri.parse(backupPath), true)
            copyLogs(doc)
            copyHeapDump(doc)
            appCtx.toastOnUi(appCtx.getString(R.string.ui_main_saved_backup_directory))
        }.onError {
            AppLog.put("保存日志出错\n${it.localizedMessage}", it, true)
        }
    }

    private fun createHeapDump() {
        Coroutine.async(Coroutine.defaultScope) {
            val backupPath = AppConfig.backupPath ?: let {
                appCtx.toastOnUi(appCtx.getString(R.string.ui_main_backup_directory_not_set))
                return@async
            }
            if (!AppConfig.recordHeapDump) {
                appCtx.toastOnUi(appCtx.getString(R.string.ui_main_heap_dump_recording_disabled_enable))
                delay(3000)
            }
            appCtx.toastOnUi(appCtx.getString(R.string.ui_main_creating_heap_dump))
            System.gc()
            CrashHandler.doHeapDump(true)
            val doc = FileDoc.fromUri(Uri.parse(backupPath), true)
            if (!copyHeapDump(doc)) {
                appCtx.toastOnUi(appCtx.getString(R.string.ui_main_no_heap_dump_file_found))
            } else {
                appCtx.toastOnUi(appCtx.getString(R.string.ui_main_saved_backup_directory))
            }
        }.onError {
            AppLog.put("保存堆转储失败\n${it.localizedMessage}", it)
        }
    }

    private fun copyLogs(doc: FileDoc) {
        // 打包逻辑（logs + crash + logcat + 崩溃摘要）已收进 DiagnosticExporter，
        // 与崩溃提示、崩溃日志页共用同一份实现，避免同一件事有两套打包代码。
        DiagnosticExporter.exportZip(doc)
    }

    private fun copyHeapDump(doc: FileDoc): Boolean {
        val heapFile = FileDoc.fromFile(File(appCtx.externalCache, "heapDump")).list()
            ?.firstOrNull() ?: return false
        doc.find("heapDump")?.delete()
        val heapDumpDoc = doc.createFolderIfNotExist("heapDump")
        heapFile.openInputStream().getOrNull()?.use { input ->
            heapDumpDoc.createFileIfNotExist(heapFile.name).openOutputStream().getOrNull()
                ?.use {
                    input.copyTo(it)
                }
        }
        return true
    }

    companion object {
        private const val KEY_CONTRIBUTORS = "contributors"
        private const val KEY_UPDATE_LOG = "update_log"
        private const val KEY_CHECK_UPDATE = "check_update"
        private const val KEY_INTERNAL_BETA = "internal_beta"
        private const val KEY_UPDATE_ACCELERATION = "update_acceleration_manage"
        private const val KEY_LICENSE = "license"
        private const val KEY_DISCLAIMER = "disclaimer"
        private const val KEY_PRIVACY_POLICY = "privacyPolicy"
        private const val KEY_CRASH_LOG = "crashLog"
        private const val KEY_SAVE_LOG = "saveLog"
        private const val KEY_DEBUG_LOG = "debugLog"
        private const val KEY_CREATE_HEAP_DUMP = "createHeapDump"
    }

}

@Composable
private fun AboutSummaryHeader() {
    val palette = rememberAppManagementPalette()
    val wallpaperVisible = rememberHasUsableBgImage() && !AppConfig.isEInkMode
    val glassSignature = rememberGlassConfigSignature()
    val summary = stringResource(R.string.about_description_sigma)
    val gzh = stringResource(R.string.legado_gzh)
    val annotatedSummary = buildAnnotatedString {
        append(summary)
        val start = summary.indexOf(gzh)
        if (start >= 0 && gzh.isNotEmpty()) {
            addStyle(SpanStyle(color = palette.settings.accent), start, start + gzh.length)
        }
    }
    AppManagementCard(
        palette = palette,
        glassSignature = glassSignature.takeIf { wallpaperVisible },
        insidePadding = PaddingValues(12.dp)
    ) {
        Text(
            text = stringResource(R.string.app_name_sigma),
            color = palette.settings.primaryText,
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = annotatedSummary,
            color = palette.settings.secondaryText,
            style = MaterialTheme.typography.bodyMedium,
            modifier = Modifier.fillMaxWidth()
        )
    }
}
