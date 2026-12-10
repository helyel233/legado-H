package io.legado.app.ui.rss.article

/**
 * 文章列表的列数策略。
 *
 * 0/1 走单列列表（不进网格），2 双列，3 横屏三列/竖屏双列，4 三列；
 * 越界样式安全回退单列。放在独立文件里，便于纯 JVM 单测锁住（RssSortScreen
 * 里的同文件函数会连带加载 Compose 相关类）。
 */
internal fun rssArticleGridColumns(articleStyle: Int, isLandscape: Boolean): Int =
    when (articleStyle) {
        2 -> 2
        3 -> if (isLandscape) 3 else 2
        4 -> 3
        else -> 1
    }
