package io.legado.app.ui.book.character

import io.legado.app.ui.widget.compose.LegadoComposeTheme
import android.app.Activity
import android.os.Bundle
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.lifecycle.lifecycleScope
import androidx.viewbinding.ViewBinding
import io.legado.app.base.BaseActivity
import io.legado.app.data.appDb
import io.legado.app.data.entities.Book
import io.legado.app.data.entities.BookCharacter
import io.legado.app.help.character.BookCharacterIdentityMigrator
import io.legado.app.help.readaloud.ReadAloudConfigChangeNotifier
import io.legado.app.model.ReadBook
import io.legado.app.ui.book.character.compose.CharacterManageScreen
import io.legado.app.ui.widget.compose.showComposeConfirmDialog
import io.legado.app.utils.startActivity
import io.legado.app.utils.toastOnUi
import kotlinx.coroutines.Dispatchers.IO
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import io.legado.app.R
import splitties.init.appCtx

class BookCharacterManageActivity : BaseActivity<ViewBinding>(
    fullScreen = false,
    imageBg = false
) {

    private lateinit var composeView: ComposeView
    override val binding: ViewBinding by lazy {
        composeView = ComposeView(this)
        SimpleViewBinding(composeView)
    }

    private var bookUrl: String = ""
    private var characterBookKey: String = ""
    private var book by mutableStateOf<Book?>(null)
    private var characters by mutableStateOf<List<BookCharacter>>(emptyList())

    override fun onActivityCreated(savedInstanceState: Bundle?) {
        bookUrl = intent.getStringExtra(EXTRA_BOOK_URL)
            ?: ReadBook.book?.bookUrl
            ?: ""
        composeView.setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed)
        composeView.setContent {
            LegadoComposeTheme {
            CharacterManageScreen(
                bookName = book?.name.orEmpty(),
                characters = characters,
                onBack = ::finish,
                onAdd = { openEdit() },
                onOpenCard = { openCard(it.id) },
                onEdit = { openEdit(it.id) },
                onDelete = ::delete,
                onOpenRelations = ::openRelations
            )
                    }
        }
        load()
    }

    override fun onResume() {
        super.onResume()
        load()
    }

    private fun load() {
        if (bookUrl.isBlank()) {
            characters = emptyList()
            return
        }
        lifecycleScope.launch {
            val data = withContext(IO) {
                val loadedBook = book ?: appDb.bookDao.getBook(bookUrl)
                val key = BookCharacterIdentityMigrator.migrate(loadedBook)
                Triple(loadedBook, key, appDb.bookCharacterDao.characters(key))
            }
            book = data.first
            characterBookKey = data.second
            characters = data.third
        }
    }

    private fun openCard(id: Long) {
        if (bookUrl.isBlank() || id <= 0L) {
            toastOnUi(appCtx.getString(R.string.bchar_current_character_not_found))
            return
        }
        startActivity<BookCharacterCardActivity> {
            putExtra(EXTRA_BOOK_URL, bookUrl)
            putExtra(EXTRA_CHARACTER_BOOK_KEY, characterBookKey)
            putExtra(EXTRA_CHARACTER_ID, id)
        }
    }

    private fun openEdit(id: Long = 0L) {
        if (bookUrl.isBlank()) {
            toastOnUi(appCtx.getString(R.string.bchar_current_book_not_found))
            return
        }
        startActivity<BookCharacterEditActivity> {
            putExtra(EXTRA_BOOK_URL, bookUrl)
            putExtra(EXTRA_CHARACTER_BOOK_KEY, characterBookKey)
            if (id > 0) putExtra(EXTRA_CHARACTER_ID, id)
        }
    }

    private fun openRelations() {
        if (characters.size < 2) {
            toastOnUi(appCtx.getString(R.string.bchar_at_least_two_characters_needed))
            return
        }
        startActivity<BookCharacterRelationActivity> {
            putExtra(EXTRA_BOOK_URL, bookUrl)
            putExtra(EXTRA_CHARACTER_BOOK_KEY, characterBookKey)
        }
    }

    private fun delete(character: BookCharacter) {
        showComposeConfirmDialog(
            title = appCtx.getString(R.string.bchar_delete_character),
            message = appCtx.getString(R.string.bchar_delete_related_relations_will_also, character.displayName()),
            positiveText = getString(R.string.yes),
            negativeText = getString(R.string.no),
            dangerPositive = true,
            onPositive = {
                lifecycleScope.launch {
                    withContext(IO) {
                        appDb.bookCharacterDao.deleteCharacterWithRelations(character)
                    }
                    ReadAloudConfigChangeNotifier.notifySpeech()
                    load()
                    setResult(Activity.RESULT_OK)
                }
            }
        )
    }

    companion object {
        const val EXTRA_BOOK_URL = "bookUrl"
        const val EXTRA_CHARACTER_BOOK_KEY = "characterBookKey"
        const val EXTRA_CHARACTER_ID = "characterId"
    }
}
