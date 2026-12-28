package io.legado.app

import android.app.Application
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.content.pm.ApplicationInfo
import android.content.res.Configuration
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.StrictMode
import android.util.Log
import com.bumptech.glide.Glide
import com.github.liuyueyi.quick.transfer.constants.TransType
import com.jeremyliao.liveeventbus.LiveEventBus
import com.jeremyliao.liveeventbus.logger.DefaultLogger
import com.script.rhino.ReadOnlyJavaObject
import com.script.rhino.RhinoScriptEngine
import com.script.rhino.RhinoWrapFactory
import io.legado.app.base.AppContextWrapper
import io.legado.app.constant.AppConst.channelIdDownload
import io.legado.app.constant.AppConst.channelIdAiTask
import io.legado.app.constant.AppConst.channelIdReadAloud
import io.legado.app.constant.AppConst.channelIdWeb
import io.legado.app.constant.PreferKey
import io.legado.app.constant.AppLog
import io.legado.app.constant.EventBus
import io.legado.app.data.appDb
import io.legado.app.data.entities.Book
import io.legado.app.data.entities.BookChapter
import io.legado.app.data.entities.BookSource
import io.legado.app.data.entities.HttpTTS
import io.legado.app.data.entities.RssSource
import io.legado.app.data.entities.rule.BookInfoRule
import io.legado.app.data.entities.rule.ContentRule
import io.legado.app.data.entities.rule.ExploreRule
import io.legado.app.data.entities.rule.SearchRule
import io.legado.app.help.AppFreezeMonitor
import io.legado.app.help.AppCloudStorage
import io.legado.app.help.AppMemoryTrimPolicy
import io.legado.app.help.CrashHandler
import io.legado.app.help.DefaultData
import io.legado.app.help.MemoryTrimTier
import io.legado.app.help.StartupMaintenanceGate
import io.legado.app.ui.debuglog.DebugFloatingBallManager
import io.legado.app.ui.main.explore.ExploreInfoMapStore
import io.legado.app.help.DispatchersMonitor
import io.legado.app.help.LifecycleHelp
import io.legado.app.help.RuleBigDataHelp
import io.legado.app.help.UiPerfMetrics
import io.legado.app.help.book.BookHelp
import io.legado.app.help.book.BookshelfMatcher
import io.legado.app.help.config.AppConfig
import io.legado.app.help.config.AppearanceKitManager
import io.legado.app.help.config.CoverCollectionManager
import io.legado.app.help.config.ReadBookConfig
import io.legado.app.help.config.SecurePrefs
import io.legado.app.help.config.ThemeConfig
import io.legado.app.help.config.ThemeConfig.applyDayNight
import io.legado.app.help.config.ThemeConfig.applyDayNightInit
import io.legado.app.help.config.pkg.LegacyPackageMigrator
import io.legado.app.lib.theme.ThemeRuntimeKeys
import io.legado.app.lib.theme.prewarmUiTypefaces
import io.legado.app.help.coroutine.Coroutine
import io.legado.app.help.http.Cronet
import io.legado.app.help.http.ObsoleteUrlFactory
import io.legado.app.help.http.okHttpClient
import io.legado.app.help.rhino.NativeBaseSource
import io.legado.app.help.source.SourceHelp
import io.legado.app.help.source.SourceRecycleBinHelp
import io.legado.app.help.storage.Backup
import io.legado.app.help.storage.ReaderDataRepair
import io.legado.app.help.storage.RestoreSnapshot
import io.legado.app.model.BookCover
import io.legado.app.service.AutoTaskService
import io.legado.app.utils.ChineseUtils
import io.legado.app.utils.LogUtils
import io.legado.app.utils.postEvent
import io.legado.app.utils.defaultSharedPreferences
import io.legado.app.utils.getPrefBoolean
import io.legado.app.utils.getPrefLong
import io.legado.app.utils.isDebuggable
import io.legado.app.utils.putPrefLong
import kotlinx.coroutines.launch
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.withContext
import org.chromium.base.ThreadUtils
import splitties.init.appCtx
import splitties.systemservices.notificationManager
import java.net.URL
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicLong
import java.util.logging.Level

class App : Application() {

    private lateinit var oldConfig: Configuration
    private val themeConfigurationScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var themeConfigurationJob: Job? = null
    private val themeConfigurationMutex = Mutex()
    private val themeConfigurationGeneration = AtomicLong()

    override fun onCreate() {
        UiPerfMetrics.markAppColdStartBegin()
        super.onCreate()
        CrashHandler(this)
        if (isDebuggable) {
            ThreadUtils.setThreadAssertsDisabledForTesting(true)
            // debug 构建暴露主线程磁盘 IO（penaltyLog 不中断运行），防止启动/滑动卡顿问题长期隐藏
            StrictMode.setThreadPolicy(
                StrictMode.ThreadPolicy.Builder()
                    .detectDiskReads()
                    .detectDiskWrites()
                    .detectNetwork()
                    .penaltyLog()
                    .build()
            )
            StrictMode.setVmPolicy(
                StrictMode.VmPolicy.Builder()
                    .detectLeakedClosableObjects()
                    .penaltyLog()
                    .build()
            )
        }
        repairReaderDataBeforeUi()
        oldConfig = Configuration(resources.configuration)
        applyDayNightInit(this)
        registerActivityLifecycleCallbacks(LifecycleHelp)
        DebugFloatingBallManager.init()
        defaultSharedPreferences.registerOnSharedPreferenceChangeListener(AppConfig)
        Coroutine.async(Coroutine.defaultScope) {
            // Prewarm wallpaper bitmap+blur, wallpaper file meta, and custom UI typeface on IO before Activity first draw.
            launch { ThemeConfig.prewarmBgImage(this@App) }
            launch { runCatching { io.legado.app.ui.main.MainThemeBackgroundMetaCache.prewarm(this@App) } }
            launch { runCatching { this@App.prewarmUiTypefaces() } }
            // Silently disassemble legacy packages into Art + Param packages once on upgrade.
            if (!getPrefBoolean(PreferKey.useLegacyPackageManager, false)) {
                launch {
                    runCatching { LegacyPackageMigrator.migrateLocalPackagesIfNeeded(this@App) }
                }
            }
            // 敏感凭据（WebDav 密码/S3 密钥/AI Key/Web 口令）明文遗留迁移为密文，
            // 幂等：已是密文或无数据时为空操作；首次启动只付一次 KeyStore 加解密成本
            runCatching {
                SecurePrefs.migrateIfNeeded(*SecurePrefs.migrateKeys)
            }
            // 数据库预热从主线程移到 IO 线程：Room 打开有毫秒级开销，
            // 放在后台最早位置，绝大多数 UI 读取发生在其完成之后
            runCatching {
                appDb.openHelper.writableDatabase
            }.onFailure {
                Log.e("App", "open database in background failed", it)
            }
            RestoreSnapshot.cleanupOrphans()
            LogUtils.init(this@App)
            LogUtils.d("App", "onCreate")
            LogUtils.logDeviceInfo()
            createNotificationChannels()
            LiveEventBus.config()
                .lifecycleObserverAlwaysActive(true)
                .autoClear(false)
                .enableLogger(AppConfig.recordLog)
                .setLogger(EventLogger())
            DefaultData.upVersion()
            AppFreezeMonitor.init(this@App)
            DispatchersMonitor.init()
            URL.setURLStreamHandlerFactory(ObsoleteUrlFactory(okHttpClient))
            launch { installGmsTlsProvider(appCtx) }
            initRhino()
            //初始化封面
            BookCover.toString()
            CoverCollectionManager.preloadSelectedIndexAsync()
            CoverCollectionManager.preloadSelectedAssignmentsAsync()
            //启动书架状态匹配器（聚合主页等页面判断书籍是否在书架）
            BookshelfMatcher.start()
            AutoTaskService.restoreSchedule(appCtx)

            // 延后非首屏任务：避开首屏书架 Room 查询与封面解码高峰
            launch(Dispatchers.IO) {
                delay(2_000L)
                runCatching { Cronet.preDownload() }
                runCatching {
                    when (AppConfig.chineseConverterType) {
                        1 -> {
                            ChineseUtils.fixT2sDict()
                            ChineseUtils.preLoad(true, TransType.TRADITIONAL_TO_SIMPLE)
                        }

                        2 -> ChineseUtils.preLoad(true, TransType.SIMPLE_TO_TRADITIONAL)
                    }
                }
                if (AppConfig.syncBookProgress) {
                    runCatching { AppCloudStorage.downloadAllBookProgress() }
                        .onFailure {
                            if (it is CancellationException) throw it
                            AppLog.put("启动同步阅读进度失败\n${it.localizedMessage}", it)
                        }
                }
            }

            // 每日维护层：错峰 4 秒 + 24 小时节流，避开首屏锁竞争（手动清缓存不受节流影响）
            launch(Dispatchers.IO) {
                delay(4_000L)
                val nowMs = System.currentTimeMillis()
                val lastRunAtMs = getPrefLong(PREF_LAST_MAINTENANCE_RUN_AT, 0L)
                if (!StartupMaintenanceGate.shouldRun(lastRunAtMs, nowMs)) return@launch
                runCatching {
                    appDb.cacheDao.clearDeadline(nowMs)
                    if (getPrefBoolean(PreferKey.autoClearExpired, true)) {
                        val clearTime = nowMs - TimeUnit.DAYS.toMillis(1)
                        appDb.searchBookDao.clearExpired(clearTime)
                    }
                    appDb.searchBookDao.clearUnsafeRows()
                    RuleBigDataHelp.clearInvalid()
                    BookHelp.clearInvalidCache()
                    Backup.clearCache()
                    SourceRecycleBinHelp.cleanupExpired()
                    ReadBookConfig.clearBgAndCache()
                    SourceHelp.adjustSortNumber()
                    putPrefLong(PREF_LAST_MAINTENANCE_RUN_AT, System.currentTimeMillis())
                }.onFailure {
                    if (it is CancellationException) throw it
                    AppLog.put("启动定时维护任务失败\n${it.localizedMessage}", it)
                }
            }
        }
        UiPerfMetrics.markAppColdStartEnd()
    }

    override fun onTrimMemory(level: Int) {
        super.onTrimMemory(level)
        val tier = AppMemoryTrimPolicy.classify(level)
        val glideTrim = {
            runCatching {
                val glide = Glide.get(this)
                glide.trimMemory(level)
                if (tier == MemoryTrimTier.AGGRESSIVE) {
                    glide.clearMemory()
                }
            }
        }
        if (Looper.myLooper() == Looper.getMainLooper()) {
            glideTrim()
        } else {
            Handler(Looper.getMainLooper()).post { glideTrim() }
        }
        if (tier != MemoryTrimTier.NONE) {
            val aggressive = tier == MemoryTrimTier.AGGRESSIVE
            ExploreInfoMapStore.trimMemory(aggressive = aggressive)
            io.legado.app.help.CoverMemoryCache.trimMemory(aggressive = aggressive)
            if (aggressive) {
                io.legado.app.help.CoverThumbnailCache.clearMemoryIndex()
            }
        }
    }

    companion object {
        private const val PREF_LAST_MAINTENANCE_RUN_AT = "startupLastMaintenanceRunAt"
    }

    private fun repairReaderDataBeforeUi() {
        // 数据修复为纯偏好/配置文件操作（repair 路径不触碰 appDb），
        // 稳态下 repairOnAppStart 因版本标记早退，仅应用升级后真正执行一次
        ReaderDataRepair.repairOnAppStart()
    }

    override fun attachBaseContext(base: Context) {
        runCatching {
            ThemeRuntimeKeys.migrateLegacyNightValues(base)
        }
        super.attachBaseContext(AppContextWrapper.wrap(base))
    }

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        //只处理真正的亮暗切换，忽略车载/底座等 uiMode 类型变化，避免无谓重建
        val nightChanged = (newConfig.uiMode and Configuration.UI_MODE_NIGHT_MASK) !=
            (oldConfig.uiMode and Configuration.UI_MODE_NIGHT_MASK)
        if (nightChanged && AppConfig.themeMode == "0") {
            val expectedNight = newConfig.uiMode and Configuration.UI_MODE_NIGHT_MASK ==
                Configuration.UI_MODE_NIGHT_YES
            val generation = themeConfigurationGeneration.incrementAndGet()
            themeConfigurationJob?.cancel()
            themeConfigurationJob = themeConfigurationScope.launch {
                try {
                    themeConfigurationMutex.lock()
                    try {
                        currentCoroutineContext().ensureActive()
                        if (generation != themeConfigurationGeneration.get()) return@launch
                        // 先同步切主题、再异步投影外观套件：主界面 Manifest 拦了 uiMode，
                        // 系统切日/夜时不会自动重建，六个 Tab 只能等本链路 applyDayNight
                        // 发出 RECREATE 才重建。若等耗时的套件投影（读 kits.json、解析
                        // 主题包、写偏好）完成才切，Tab 会明显迟于系统栏与已自重建的
                        // 二级页；且投影中途 ThemeStore 写入会让 Compose Tab 先换色、
                        // View Tab 等 recreate 才换色，出现"部分 Tab 切换不一致"。
                        // 顺序与 MyFragment.setThemeMode 对齐：同步 applyDayNight
                        // 即时重建，投影只在真的改写本模式主题时补发刷新。
                        // 注意必须用 newConfig 的 expectedNight：resources.configuration
                        // 被包装上下文固定为启动模式，跟随系统切换后不更新。
                        withContext(Dispatchers.Main.immediate) {
                            if (generation == themeConfigurationGeneration.get() &&
                                AppConfig.themeMode == "0"
                            ) {
                                applyDayNight(this@App, expectedNight)
                            }
                        }
                        currentCoroutineContext().ensureActive()
                        if (generation != themeConfigurationGeneration.get()) return@launch
                        val themeChanged =
                            AppearanceKitManager.applyCurrentModeTheme(this@App, expectedNight)
                        currentCoroutineContext().ensureActive()
                        if (!themeChanged ||
                            generation != themeConfigurationGeneration.get()
                        ) return@launch
                        withContext(Dispatchers.Main.immediate) {
                            // 套件绑定的本模式主题此前未投影过（如导入套件后首次进入
                            // 该模式），偏好已被异步改写，补发刷新让界面重新应用
                            postEvent(EventBus.MAIN_THEME_BACKGROUND_CHANGED, expectedNight)
                            postEvent(EventBus.RECREATE, "")
                        }
                    } finally {
                        themeConfigurationMutex.unlock()
                    }
                } catch (_: CancellationException) {
                    // A newer system theme request superseded this one.
                } catch (e: Throwable) {
                    AppLog.put("apply system theme failed\n${e.localizedMessage}", e)
                }
            }
        }
        oldConfig = Configuration(newConfig)
    }

    /**
     * 尝试在安装了GMS的设备上(GMS或者MicroG)使用GMS内置的Conscrypt
     * 作为首选JCE提供程序，而使Okhttp在低版本Android上
     * 能够启用TLSv1.3
     * https://f-droid.org/zh_Hans/2020/05/29/android-updates-and-tls-connections.html
     * https://developer.android.google.cn/reference/javax/net/ssl/SSLSocket
     *
     * @param context
     * @return
     */
    private fun installGmsTlsProvider(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            return
        }
        try {
            val gmsPackageName = "com.google.android.gms"
            val appInfo = packageManager.getApplicationInfo(gmsPackageName, 0)
            if ((appInfo.flags and ApplicationInfo.FLAG_SYSTEM) == 0) {
                return
            }
            val gms = context.createPackageContext(
                gmsPackageName,
                CONTEXT_INCLUDE_CODE or CONTEXT_IGNORE_SECURITY
            )
            gms.classLoader
                .loadClass("com.google.android.gms.common.security.ProviderInstallerImpl")
                .getMethod("insertProvider", Context::class.java)
                .invoke(null, gms)
        } catch (e: java.lang.Exception) {
            e.printStackTrace()
        }
    }

    /**
     * 创建通知ID
     */
    private fun createNotificationChannels() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val downloadChannel = NotificationChannel(
            channelIdDownload,
            getString(R.string.action_download),
            NotificationManager.IMPORTANCE_DEFAULT
        ).apply {
            enableLights(false)
            enableVibration(false)
            setSound(null, null)
            lockscreenVisibility = Notification.VISIBILITY_PUBLIC
        }

        val readAloudChannel = NotificationChannel(
            channelIdReadAloud,
            getString(R.string.read_aloud),
            NotificationManager.IMPORTANCE_DEFAULT
        ).apply {
            enableLights(false)
            enableVibration(false)
            setSound(null, null)
            lockscreenVisibility = Notification.VISIBILITY_PUBLIC
        }

        val webChannel = NotificationChannel(
            channelIdWeb,
            getString(R.string.web_service),
            NotificationManager.IMPORTANCE_DEFAULT
        ).apply {
            enableLights(false)
            enableVibration(false)
            setSound(null, null)
            lockscreenVisibility = Notification.VISIBILITY_PUBLIC
        }

        val aiTaskChannel = NotificationChannel(
            channelIdAiTask,
            getString(R.string.ai_task_channel_name),
            NotificationManager.IMPORTANCE_LOW
        ).apply {
            enableLights(false)
            enableVibration(false)
            setSound(null, null)
            lockscreenVisibility = Notification.VISIBILITY_PUBLIC
        }

        //向notification manager 提交channel
        notificationManager.createNotificationChannels(
            listOf(
                downloadChannel,
                readAloudChannel,
                webChannel,
                aiTaskChannel
            )
        )
    }

    private fun initRhino() {
        RhinoScriptEngine
        RhinoWrapFactory.register(BookSource::class.java, NativeBaseSource.factory)
        RhinoWrapFactory.register(RssSource::class.java, NativeBaseSource.factory)
        RhinoWrapFactory.register(HttpTTS::class.java, NativeBaseSource.factory)
        RhinoWrapFactory.register(ExploreRule::class.java, ReadOnlyJavaObject.factory)
        RhinoWrapFactory.register(SearchRule::class.java, ReadOnlyJavaObject.factory)
        RhinoWrapFactory.register(BookInfoRule::class.java, ReadOnlyJavaObject.factory)
        RhinoWrapFactory.register(ContentRule::class.java, ReadOnlyJavaObject.factory)
        RhinoWrapFactory.register(BookChapter::class.java, ReadOnlyJavaObject.factory)
        RhinoWrapFactory.register(Book.ReadConfig::class.java, ReadOnlyJavaObject.factory)
    }

    class EventLogger : DefaultLogger() {

        override fun log(level: Level, msg: String) {
            super.log(level, msg)
            LogUtils.d(TAG, msg)
        }

        override fun log(level: Level, msg: String, th: Throwable?) {
            super.log(level, msg, th)
            LogUtils.d(TAG, "$msg\n${th?.stackTraceToString()}")
        }

        companion object {
            private const val TAG = "[LiveEventBus]"
        }
    }

}
