package io.legado.app.ui.book

import android.content.Context
import android.content.Intent
import io.legado.app.R
import io.legado.app.constant.BookSourceType
import io.legado.app.constant.BookType
import io.legado.app.data.appDb
import io.legado.app.data.entities.SearchBook
import io.legado.app.ui.book.info.BookInfoActivity
import io.legado.app.utils.toastOnUi

object SearchBookOpenHelper {

    fun open(context: Context, book: SearchBook, isVideo: Boolean) {
        // 视频/音频书功能已移除, 仅提示不再打开播放界面
        if (isVideo || isAudioResult(book)) {
            context.toastOnUi(R.string.media_play_removed)
            return
        }
        context.startActivity(Intent(context, BookInfoActivity::class.java).apply {
            putExtra("name", book.name)
            putExtra("author", book.author)
            putExtra("bookUrl", book.bookUrl)
            putExtra("origin", book.origin)
            putExtra("originName", book.originName)
        })
    }

    fun isVideoResult(book: SearchBook, sourceTypeHint: Int? = null): Boolean {
        return book.type and BookType.video > 0 ||
                sourceTypeHint == BookSourceType.video ||
                appDb.bookSourceDao.getBookSource(book.origin)?.bookSourceType == BookSourceType.video
    }

    fun isAudioResult(book: SearchBook, sourceTypeHint: Int? = null): Boolean {
        return book.type and BookType.audio > 0 ||
                sourceTypeHint == BookSourceType.audio ||
                appDb.bookSourceDao.getBookSource(book.origin)?.bookSourceType == BookSourceType.audio
    }
}
