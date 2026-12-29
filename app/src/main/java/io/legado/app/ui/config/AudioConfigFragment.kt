package io.legado.app.ui.config

import io.legado.app.R
import io.legado.app.constant.EventBus
import io.legado.app.constant.PreferKey
import io.legado.app.lib.permission.Permissions
import io.legado.app.lib.permission.PermissionsCompat
import io.legado.app.model.ReadAloud
import io.legado.app.service.BaseReadAloudService
import io.legado.app.ui.book.read.config.ReadAloudConfigDialog
import io.legado.app.ui.book.read.config.ReadAloudConfigGroup
import io.legado.app.ui.book.read.config.SpeakEngineDialog
import io.legado.app.ui.config.compose.ComposeSettingFragment
import io.legado.app.ui.config.compose.SettingActionSpec
import io.legado.app.ui.config.compose.SettingPageSpec
import io.legado.app.ui.config.compose.SettingSectionSpec
import io.legado.app.ui.config.compose.SettingSwitchSpec
import io.legado.app.utils.postEvent
import io.legado.app.utils.showDialogFragment

/**
 * 朗读与音频：把「听书」这条链路上的配置从阅读页的弹窗里提到全局设置。
 *
 * 这些开关原本只在两处可达：阅读页朗读面板 › 设置弹窗（四组 Tab），
 * 以及音频播放页的三点菜单。两者都不是设置页，用户要改「朗读时要不要唤醒锁」
 * 得先打开一本书、开始朗读、再进弹窗，而且搜不到。
 *
 * 这里收的是**全局项**（存 PreferKey）。按书保存的播放模式、倍速、跳片头尾
 * 仍然留在播放页菜单里——全局页无法替某一本书做决定，硬搬过来只会让人
 * 在设置页改完发现对当前书无效。这一点写进「音频播放」区的说明里。
 *
 * 多角色、配乐、提示词、发言人等成组的进阶项仍走原弹窗，避免把上百项
 * 摊平到一页；弹窗入口作为普通 action 参与搜索。
 */
class AudioConfigFragment : ComposeSettingFragment() {

    override val titleRes: Int = R.string.audio_config_title

    override fun buildPageSpec(): SettingPageSpec {
        return SettingPageSpec(
            titleRes = titleRes,
            sections = listOf(
                SettingSectionSpec(
                    title = str(R.string.read_aloud),
                    items = buildList {
                        add(
                            SettingActionSpec(
                                key = KEY_READ_ALOUD_DETAIL,
                                navigates = true,
                                title = str(R.string.read_aloud_detail_entry),
                                summary = str(R.string.read_aloud_detail_entry_summary),
                                searchKeys = listOf(
                                    "多角色", "AI 朗读", "配乐", "音效", "提示词",
                                    "发言人", "预处理", "朗读配置"
                                ),
                                onClick = { showDialogFragment(ReadAloudConfigDialog()) }
                            )
                        )
                        addAll(
                            ReadAloudCommonSettingItems.buildAudioBehaviorItems(
                                context = ctx,
                                readBool = ::booleanSetting,
                                writeBool = ::updateBooleanSetting,
                                onFloatingBallChange = ::setFloatingBallEnabled
                            )
                        )
                        addAll(
                            ReadAloudCommonSettingItems.buildReadingPlaybackItems(
                                context = ctx,
                                readBool = ::booleanSetting,
                                writeBool = ::updateBooleanSetting,
                                writeInt = ::updateIntSetting
                            )
                        )
                        add(
                            SettingActionSpec(
                                key = PreferKey.ttsEngine,
                                title = str(R.string.speak_engine),
                                summary = str(R.string.speak_engine_summary),
                                searchKeys = listOf("TTS", "语音引擎", "HTTP TTS", "系统语音"),
                                onClick = { showDialogFragment(SpeakEngineDialog()) }
                            )
                        )
                    }
                ),
                // 三枚媒体键原本散落在「高级设置 › 媒体按键」和朗读弹窗两处，
                // 加上音频播放器的唤醒锁，四者在语义上都是「播放过程中系统/硬件
                // 怎么响应」，合成一区；单项独占一个分区标题不值当
                SettingSectionSpec(
                    title = str(R.string.audio_section_play_controls),
                    items = buildList {
                        addAll(
                            ReadAloudCommonSettingItems.buildMediaButtonItems(
                                context = ctx,
                                readBool = ::booleanSetting,
                                writeBool = ::updateBooleanSetting
                            )
                        )
                        add(
                            toggle(
                                key = PreferKey.audioPlayWakeLock,
                                title = str(R.string.audio_play_wake_lock),
                                summary = str(R.string.audio_play_wake_lock_summary),
                                defaultValue = false,
                                // 播放模式 / 倍速 / 跳片头尾按书保存在 Book 实体上，
                                // 全局页给不了统一值；把这些词挂在这里，搜索「播放模式」
                                // 至少能落到本区，再由音频播放页的菜单去改
                                searchKeys = listOf(
                                    "音频播放器", "播放模式", "播放速度", "倍速",
                                    "跳过片头片尾", "唤醒锁"
                                )
                            )
                        )
                    }
                )
            )
        )
    }

    private fun setFloatingBallEnabled(enabled: Boolean) {
        if (!enabled) {
            updateBooleanSetting(PreferKey.showReadAloudFloatingBall, false)
            return
        }
        PermissionsCompat.Builder()
            .addPermissions(Permissions.SYSTEM_ALERT_WINDOW)
            .rationale(R.string.read_aloud_floating_ball_permission_rationale)
            .onGranted {
                updateBooleanSetting(PreferKey.showReadAloudFloatingBall, true)
            }
            .onDenied {
                updateBooleanSetting(PreferKey.showReadAloudFloatingBall, false)
            }
            .onError {
                updateBooleanSetting(PreferKey.showReadAloudFloatingBall, false)
            }
            .request()
    }

    private fun toggle(
        key: String,
        title: String,
        summary: String? = null,
        defaultValue: Boolean = false,
        enabled: Boolean = true,
        searchKeys: List<String> = emptyList()
    ): SettingSwitchSpec {
        return SettingSwitchSpec(
            key = key,
            title = title,
            summary = summary,
            checked = booleanSetting(key, defaultValue),
            enabled = enabled,
            searchKeys = searchKeys,
            onCheckedChange = { updateBooleanSetting(key, it) }
        )
    }

    /**
     * 朗读正在跑的时候改这些项要立刻生效，否则用户改完语速发现要等下一章。
     * 与朗读弹窗里的处理保持一致，避免同一个 key 在两处改出两种行为。
     */
    override fun onSettingPreferenceChanged(key: String) {
        when (key) {
            PreferKey.readAloudByPage, PreferKey.streamReadAloudAudio -> {
                if (BaseReadAloudService.isRun) {
                    postEvent(EventBus.MEDIA_BUTTON, false)
                }
            }

            PreferKey.ttsFollowSys, PreferKey.ttsSpeechRate -> {
                ReadAloud.upTtsSpeechRate(ctx)
                if (!BaseReadAloudService.pause) {
                    ReadAloud.pause(ctx)
                    ReadAloud.resume(ctx)
                }
            }
        }
    }

    /**
     * 搜索命中弹窗里的项（多角色、配乐、提示词、发言人…）时，本页 spec 里没有这个 key。
     * 直接打开弹窗并切到对应分组，用户才能落到自己搜的那一项；否则点了结果只会停在
     * 一个没有任何高亮的页面上。
     */
    override fun onTargetKeyUnresolved(rawKey: String) {
        if (ReadAloudConfigGroup.groupOfKey(rawKey) == null) return
        showDialogFragment(ReadAloudConfigDialog.newInstance(rawKey))
    }

    companion object {
        /**
         * 朗读弹窗入口的 key。它不是某个偏好项（弹窗自己管一堆 key），
         * 但搜索索引需要一个稳定标识来深链到这一行。
         */
        private const val KEY_READ_ALOUD_DETAIL = "readAloudDetail"
    }

}
