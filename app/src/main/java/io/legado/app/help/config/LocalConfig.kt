package io.legado.app.help.config

import android.content.Context
import android.content.SharedPreferences
import androidx.core.content.edit
import io.legado.app.utils.getBoolean
import io.legado.app.utils.putBoolean
import io.legado.app.utils.putInt
import io.legado.app.utils.putLong
import io.legado.app.utils.putString
import io.legado.app.utils.remove
import org.json.JSONObject
import splitties.init.appCtx

@Suppress("ConstPropertyName")
object LocalConfig : SharedPreferences
by appCtx.getSharedPreferences("local", Context.MODE_PRIVATE) {

    private const val versionCodeKey = "appVersionCode"

    /**
     * 本地密码,用来对需要备份的敏感信息加密,如 webdav 配置等
     */
    var password: String?
        get() = getString("password", null)
        set(value) {
            if (value != null) {
                putString("password", value)
            } else {
                remove("password")
            }
        }

    var lastBackup: Long
        get() = getLong("lastBackup", 0)
        set(value) {
            putLong("lastBackup", value)
        }

    /**
     * 上次记账时书架的**在线书身份键集合**（「书架变动时自动备份」的增删判据）。
     *
     * ⚠️ 必须放在 `LocalConfig`（独立的 "local" pref 文件），不能放进 `AppConfig`：
     * `AppConfig` 走 `defaultSharedPreferences`，会被 `Backup` 全量写进 config.xml
     * 并在恢复时带回本机——那会把本机的判据基线"校准"成另一台设备的状态，
     * 使自动备份的增删判定静默失准。这是本机运行态，不是用户配置。
     *
     * ⚠️ 写入时点必须在**备份成功之后**（见 `Backup.autoBackupOnShelfChangeIfNeeded`）。
     */
    var lastShelfKeys: String?
        get() = getString("lastShelfKeys", null)
        set(value) {
            if (value != null) {
                putString("lastShelfKeys", value)
            } else {
                remove("lastShelfKeys")
            }
        }

    /** 上次成功备份的资源源文件指纹（路径+大小+mtime），未变化时跳过打包与上传 */
    var lastAssetsFingerprint: String?
        get() = getString("lastAssetsFingerprint", null)
        set(value) {
            if (value != null) {
                putString("lastAssetsFingerprint", value)
            } else {
                remove("lastAssetsFingerprint")
            }
        }

    /** 上次资源包备份目标（云类型+文件名），与指纹配套判定是否可跳过 */
    var lastAssetsTarget: String?
        get() = getString("lastAssetsTarget", null)
        set(value) {
            if (value != null) {
                putString("lastAssetsTarget", value)
            } else {
                remove("lastAssetsTarget")
            }
        }

    /** 按资源层拆分的上次成功备份源文件指纹映射（layerKey -> 指纹） */
    var lastAssetsLayerFingerprints: Map<String, String>
        get() = getStringMap("lastAssetsLayerFingerprints")
        set(value) = putStringMap("lastAssetsLayerFingerprints", value)

    /** 按资源层拆分的上次成功备份目标映射（layerKey -> 云类型+文件名） */
    var lastAssetsLayerTargets: Map<String, String>
        get() = getStringMap("lastAssetsLayerTargets")
        set(value) = putStringMap("lastAssetsLayerTargets", value)

    private fun getStringMap(key: String): Map<String, String> {
        val raw = getString(key, null)
        if (raw.isNullOrBlank()) return emptyMap()
        return runCatching {
            val json = JSONObject(raw)
            val result = LinkedHashMap<String, String>(json.length())
            val keys = json.keys()
            while (keys.hasNext()) {
                val k = keys.next()
                if (!json.isNull(k)) {
                    result[k] = json.optString(k, "")
                }
            }
            result
        }.getOrElse { emptyMap() }
    }

    private fun putStringMap(key: String, value: Map<String, String>) {
        if (value.isEmpty()) {
            remove(key)
            return
        }
        val json = JSONObject()
        value.forEach { (k, v) -> json.put(k, v) }
        putString(key, json.toString())
    }

    /**
     * 「离线快照里发评要先开离线评论模式」的一次性提示是否已展示。
     * 属于本机引导状态，不进备份（AppConfig 会被写进 config.xml 带回别处）。
     */
    var reviewSnapshotOfflineHintShown: Boolean
        get() = getBoolean("reviewSnapshotOfflineHintShown", false)
        set(value) {
            putBoolean("reviewSnapshotOfflineHintShown", value)
        }

    var privacyPolicyOk: Boolean
        get() = getBoolean("privacyPolicyOk")
        set(value) {
            putBoolean("privacyPolicyOk", value)
        }

    val readHelpVersionIsLast: Boolean
        get() = isLastVersion(1, "readHelpVersion", "firstRead")

    val backupHelpVersionIsLast: Boolean
        get() = isLastVersion(1, "backupHelpVersion", "firstBackup")

    val readMenuHelpVersionIsLast: Boolean
        get() = isLastVersion(1, "readMenuHelpVersion", "firstReadMenu")

    val bookSourcesHelpVersionIsLast: Boolean
        get() = isLastVersion(1, "bookSourceHelpVersion", "firstOpenBookSources")

    val webDavBookHelpVersionIsLast: Boolean
        get() = isLastVersion(1, "webDavBookHelpVersion", "firstOpenWebDavBook")

    val ruleHelpVersionIsLast: Boolean
        get() = isLastVersion(1, "ruleHelpVersion")

    val needUpHttpTTS: Boolean
        get() = !isLastVersion(6, "httpTtsVersion")

    val needUpTxtTocRule: Boolean
        get() = !isLastVersion(3, "txtTocRuleVersion")

    val needUpRssSources: Boolean
        get() = !isLastVersion(6, "rssSourceVersion")

    val needUpDictRule: Boolean
        get() = !isLastVersion(2, "needUpDictRule")

    var versionCode
        get() = getLong(versionCodeKey, 0)
        set(value) {
            edit { putLong(versionCodeKey, value) }
        }
    var lastCheckUpdate: Long
        get() = getLong("lastCheckUpdate", 0)
        set(value) {
            putLong("lastCheckUpdate", value)
        }

    val isFirstOpenApp: Boolean
        get() {
            val value = getBoolean("firstOpen", true)
            if (value) {
                edit { putBoolean("firstOpen", false) }
            }
            return value
        }

    @Suppress("SameParameterValue")
    private fun isLastVersion(
        lastVersion: Int,
        versionKey: String,
        firstOpenKey: String? = null
    ): Boolean {
        var version = getInt(versionKey, 0)
        if (version == 0 && firstOpenKey != null) {
            if (!getBoolean(firstOpenKey, true)) {
                version = 1
            }
        }
        if (version < lastVersion) {
            edit { putInt(versionKey, lastVersion) }
            return false
        }
        return true
    }

    var bookInfoDeleteAlert: Boolean
        get() = getBoolean("bookInfoDeleteAlert", true)
        set(value) {
            putBoolean("bookInfoDeleteAlert", value)
        }

    var deleteBookOriginal: Boolean
        get() = getBoolean("deleteBookOriginal")
        set(value) {
            putBoolean("deleteBookOriginal", value)
        }

    /** Last interval used by the per-book scheduled update dialog. */
    var bookAutoTaskIntervalHours: Int
        get() = getInt("bookAutoTaskIntervalHours", 1)
        set(value) {
            putInt("bookAutoTaskIntervalHours", value)
        }

    var appCrash: Boolean
        get() = getBoolean("appCrash")
        set(value) {
            putBoolean("appCrash", value)
        }

    /**
     * 上次崩溃时的前台页面（Activity 全限定名）。
     *
     * 崩溃往往发生在后台线程或 WebView 回调里，栈顶未必是页面类，
     * 所以由 [io.legado.app.help.LifecycleHelp] 在崩溃瞬间记下当前前台页面，
     * 供下次启动的崩溃提示直接告诉用户"崩在哪一页"。
     */
    var crashPage: String
        get() = getString("crashPage", "") ?: ""
        set(value) {
            putString("crashPage", value)
        }

    /**
     * 上次崩溃的一行摘要：时间 + 页面 + 异常类型 + 消息。
     *
     * 崩溃详情在 externalCache/crash 的日志文件里，但弹窗需要立刻能展示的内容，
     * 所以在写文件的同时把可读摘要也留一份。
     */
    var crashSummary: String
        get() = getString("crashSummary", "") ?: ""
        set(value) {
            putString("crashSummary", value)
        }

    /**
     * 书源管理页的上次排序方式（BookSourceSort.name）。
     *
     * 排序是高频个人习惯（常按更新时间/权重看源），每次进页面都回到手动排序
     * 意味着用户要重新设置一遍；存名字而不是序号，枚举成员调整时不会错位。
     */
    var bookSourceSortName: String
        get() = getString("bookSourceSortName", "") ?: ""
        set(value) {
            putString("bookSourceSortName", value)
        }

    /** 书源管理页：上次排序是否为降序 */
    var bookSourceSortAscending: Boolean
        get() = getBoolean("bookSourceSortAscending", true)
        set(value) {
            putBoolean("bookSourceSortAscending", value)
        }

    /** 书源管理页：上次是否按域名分组显示 */
    var bookSourceGroupByDomain: Boolean
        get() = getBoolean("bookSourceGroupByDomain")
        set(value) {
            putBoolean("bookSourceGroupByDomain", value)
        }

}
