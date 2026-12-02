package io.legado.app.ui.book.toc.rule

import android.app.Application
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import splitties.init.injectAsAppCtx

/**
 * 规则编辑「未保存改动」判定的回归锁。
 *
 * 判定的作用是退出确认：判错成「没改动」= 手输的正则被静默丢弃；判错成「有改动」= 每次取消都多弹一次框。
 * 基准值在 [TxtTocRuleEditComposeDialog.ViewModel.original] 里快照，因此**保存失败**
 * （`toTocRule()` 已经把字段回填进实体）之后仍然算有改动——这一条最容易写反。
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [28], application = Application::class, manifest = Config.NONE)
class TxtTocRuleEditDirtyStateTest {

    private lateinit var viewModel: TxtTocRuleEditComposeDialog.ViewModel

    @Before
    fun setUp() {
        val app = RuntimeEnvironment.getApplication()
        app.injectAsAppCtx()
        viewModel = TxtTocRuleEditComposeDialog.ViewModel(app)
    }

    @Test
    fun newRuleIsCleanUntilAnyFieldFilled() {
        assertFalse(viewModel.isDirty)

        viewModel.ruleExample = "第(\\d+)章"
        assertTrue(viewModel.isDirty)

        viewModel.ruleExample = ""
        assertFalse(viewModel.isDirty)
    }

    @Test
    fun failedSaveKeepsDirtyState() {
        viewModel.ruleName = "新规则"
        viewModel.toTocRule()

        assertTrue(viewModel.isDirty)
    }

    @Test
    fun revertingAllFieldsIsNotDirty() {
        viewModel.ruleName = "a"
        viewModel.ruleRegex = "b"
        viewModel.ruleReplacement = "c"
        viewModel.ruleExample = "d"

        viewModel.ruleName = ""
        viewModel.ruleRegex = ""
        viewModel.ruleReplacement = ""
        viewModel.ruleExample = ""

        assertFalse(viewModel.isDirty)
    }
}
