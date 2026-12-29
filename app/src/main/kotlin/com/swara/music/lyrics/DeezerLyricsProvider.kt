// DeezerLyricsProvider.kt

package com.swara.music.lyrics

import android.content.Context
import com.music.directlyrics.Deezer
import com.swara.music.constants.EnableDeezerKey
import com.swara.music.utils.dataStore
import com.swara.music.utils.get

object DeezerLyricsProvider : LyricsProvider {
    override val name = "Deezer"
    override fun isEnabled(context: Context): Boolean = context.dataStore[EnableDeezerKey] ?: true

    override suspend fun getLyrics(
        id: String,
        title: String,
        artist: String,
        duration: Int,
        album: String?,
    ): Result<String> = Deezer.getLyrics(title, artist, duration)
}
