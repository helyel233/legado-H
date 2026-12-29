package io.legado.app.ui.config

import android.content.Context
import io.legado.app.R
import io.legado.app.constant.PreferKey
import io.legado.app.help.config.AppConfig
import io.legado.app.ui.config.compose.SettingItemSpec
import io.legado.app.ui.config.compose.SettingSliderSpec
import io.legado.app.ui.config.compose.SettingSwitchSpec

/**
 * 朗读与音频通用设置项单一来源。
 *
 * [AudioConfigFragment]（全局设置 › 朗读与音频）与
 * [io.legado.app.ui.book.read.config.ReadAloudConfigDialog.ReadAloudPreferenceFragment]
 * （阅读页朗读面板弹窗）共享同一组偏好键与父子联动规则，避免两处重复维护产生漂移。
 */
internal object ReadAloudCommonSettingItems {

    fun formatSpeechRate(value: Int): String {
        return ((value.coerceIn(0, 45) + 5) / 10f).toString()
    }

    fun buildAudioBehaviorItems(
        context: Context,
        readBool: (key: String, defaultValue: Boolean) -> Boolean,
        writeBool: (key: String, value: Boolean) -> Unit,
        onFloatingBallChange: (Boolean) -> Unit
    ): List<SettingItemSpec> {
        fun str(resId: Int): String = context.getString(resId)
        return listOf(
            SettingSwitchSpec(
                key = PreferKey.readAloudWakeLock,
                title = str(R.string.read_aloud_wake_lock),
                summary = str(R.string.read_aloud_wake_lock_summary),
                checked = readBool(PreferKey.readAloudWakeLock, false),
                searchKeys = listOf("唤醒锁", "后台朗读"),
                onCheckedChange = { writeBool(PreferKey.readAloudWakeLock, it) }
            ),
            SettingSwitchSpec(
                key = PreferKey.ignoreAudioFocus,
                title = str(R.string.ignore_audio_focus_title),
                summary = str(R.string.ignore_audio_focus_summary),
                checked = readBool(PreferKey.ignoreAudioFocus, false),
                searchKeys = listOf("音频焦点", "打断", "混音"),
                onCheckedChange = { writeBool(PreferKey.ignoreAudioFocus, it) }
            ),
            SettingSwitchSpec(
                key = PreferKey.pauseReadAloudWhilePhoneCalls,
                title = str(R.string.pause_read_aloud_while_phone_calls_title),
                summary = str(R.string.pause_read_aloud_while_phone_calls_summary),
                checked = readBool(PreferKey.pauseReadAloudWhilePhoneCalls, false),
                enabled = AppConfig.ignoreAudioFocus,
                indentLevel = 1,
                searchKeys = listOf("来电", "通话", "暂停朗读"),
                onCheckedChange = { writeBool(PreferKey.pauseReadAloudWhilePhoneCalls, it) }
            ),
            SettingSwitchSpec(
                key = PreferKey.showReadAloudFloatingBall,
                title = str(R.string.read_aloud_floating_ball),
                summary = str(R.string.read_aloud_floating_ball_summary),
                checked = readBool(PreferKey.showReadAloudFloatingBall, true),
                searchKeys = listOf("悬浮球", "悬浮窗", "听书悬浮"),
                onCheckedChange = onFloatingBallChange
            )
        )
    }

    fun buildReadingPlaybackItems(
        context: Context,
        readBool: (key: String, defaultValue: Boolean) -> Boolean,
        writeBool: (key: String, value: Boolean) -> Unit,
        writeInt: (key: String, value: Int) -> Unit
    ): List<SettingItemSpec> {
        fun str(resId: Int): String = context.getString(resId)
        return listOf(
            SettingSwitchSpec(
                key = PreferKey.readAloudByPage,
                title = str(R.string.read_aloud_by_page),
                summary = str(R.string.read_aloud_by_page_summary),
                checked = readBool(PreferKey.readAloudByPage, false),
                searchKeys = listOf("按页朗读", "翻页朗读"),
                onCheckedChange = { writeBool(PreferKey.readAloudByPage, it) }
            ),
            SettingSwitchSpec(
                key = PreferKey.streamReadAloudAudio,
                title = str(R.string.stream_read_aloud_audio),
                summary = str(R.string.stream_read_aloud_audio_summary),
                checked = readBool(PreferKey.streamReadAloudAudio, false),
                searchKeys = listOf("流式", "边合成边播"),
                onCheckedChange = { writeBool(PreferKey.streamReadAloudAudio, it) }
            ),
            SettingSwitchSpec(
                key = PreferKey.ttsFollowSys,
                title = str(R.string.flow_sys),
                summary = str(R.string.tts_follow_sys_summary),
                checked = readBool(PreferKey.ttsFollowSys, true),
                searchKeys = listOf("语速", "系统语速"),
                onCheckedChange = { writeBool(PreferKey.ttsFollowSys, it) }
            ),
            SettingSliderSpec(
                key = PreferKey.ttsSpeechRate,
                title = str(R.string.read_aloud_speed),
                summary = null,
                value = AppConfig.ttsSpeechRate.coerceIn(0, 45),
                valueRange = 0..45,
                enabled = !AppConfig.ttsFlowSys,
                indentLevel = 1,
                valueFormatter = ::formatSpeechRate,
                onValueChange = { writeInt(PreferKey.ttsSpeechRate, it) }
            )
        )
    }

    fun buildMediaButtonItems(
        context: Context,
        readBool: (key: String, defaultValue: Boolean) -> Boolean,
        writeBool: (key: String, value: Boolean) -> Unit
    ): List<SettingItemSpec> {
        fun str(resId: Int): String = context.getString(resId)
        return listOf(
            SettingSwitchSpec(
                key = PreferKey.mediaButtonPerNext,
                title = str(R.string.pref_media_button_per_next),
                summary = str(R.string.pref_media_button_per_next_summary),
                checked = readBool(PreferKey.mediaButtonPerNext, false),
                searchKeys = listOf("媒体键", "耳机按键", "上一首", "下一首"),
                onCheckedChange = { writeBool(PreferKey.mediaButtonPerNext, it) }
            ),
            SettingSwitchSpec(
                key = PreferKey.readAloudByMediaButton,
                title = str(R.string.read_aloud_by_media_button_title),
                summary = str(R.string.read_aloud_by_media_button_summary),
                checked = readBool(PreferKey.readAloudByMediaButton, false),
                searchKeys = listOf("耳机按键", "启动朗读"),
                onCheckedChange = { writeBool(PreferKey.readAloudByMediaButton, it) }
            ),
            SettingSwitchSpec(
                key = PreferKey.mediaButtonOnExit,
                title = str(R.string.media_button_on_exit_title),
                summary = str(R.string.media_button_on_exit_summary),
                checked = readBool(PreferKey.mediaButtonOnExit, true),
                searchKeys = listOf("媒体键", "退出后响应"),
                onCheckedChange = { writeBool(PreferKey.mediaButtonOnExit, it) }
            )
        )
    }
}
