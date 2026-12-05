package io.legado.app.help.review

import io.legado.app.help.config.AppConfig

/**
 * 评论打开方式取值归一化纯策略：
 * 独立于 [AppConfig] 单例初始化（不触发 `appCtx`），可在纯 JVM 单测中直接校验。
 */
internal object ReviewOpenModePolicy {

    /** 将历史模式取值及未知值平滑归一到两种现行模式。 */
    fun normalize(raw: String?): String = when (raw) {
        "offline" -> AppConfig.ReviewOpenMode.SNAPSHOT_FIRST
        AppConfig.ReviewOpenMode.SNAPSHOT_FIRST, "snapshot_only" -> AppConfig.ReviewOpenMode.SNAPSHOT_FIRST
        AppConfig.ReviewOpenMode.NETWORK, "network_only" -> AppConfig.ReviewOpenMode.NETWORK
        else -> AppConfig.ReviewOpenMode.NETWORK
    }
}
