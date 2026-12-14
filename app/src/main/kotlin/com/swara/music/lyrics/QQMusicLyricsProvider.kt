// QQMusicLyricsProvider.kt

package com.swara.music.lyrics

import android.content.Context
import com.music.directlyrics.QQMusic
import com.swara.music.constants.EnableQQMusicKey
import com.swara.music.utils.dataStore
import com.swara.music.utils.get

object QQMusicLyricsProvider : LyricsProvider {
    override val name = "QQMusic"
    override fun isEnabled(context: Context): Boolean = context.dataStore[EnableQQMusicKey] ?: true

    override suspend fun getLyrics(
        id: String,
        title: String,
        artist: String,
        duration: Int,
        album: String?,
    ): Result<String> = QQMusic.getLyrics(title, artist, duration)
}
