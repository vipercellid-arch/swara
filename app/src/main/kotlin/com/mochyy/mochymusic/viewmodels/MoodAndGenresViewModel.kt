// MoodAndGenresViewModel.kt

package com.mochyy.mochymusic.viewmodels

import androidx.compose.runtime.mutableStateMapOf
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.music.innertube.YouTube
import com.music.innertube.models.YTItem
import com.music.innertube.pages.MoodAndGenres
import com.mochyy.mochymusic.utils.reportException
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import javax.inject.Inject

private object MoodCoverCache {
    val covers = mutableStateMapOf<String, List<String>>()
    val requested = java.util.Collections.synchronizedSet(mutableSetOf<String>())
}

fun coverKey(browseId: String, params: String?): String = "$browseId|${params.orEmpty()}"

@HiltViewModel
class MoodAndGenresViewModel
@Inject
constructor() : ViewModel() {
    val moodAndGenres = MutableStateFlow<List<MoodAndGenres>?>(null)
    val isLoading = MutableStateFlow(true)
    val hasError = MutableStateFlow(false)

    val covers = MoodCoverCache.covers

    private val gate = Semaphore(3)
    private var loadJob: Job? = null

    init {
        load()
    }

    fun load() {
        if (loadJob?.isActive == true) return
        loadJob = viewModelScope.launch(Dispatchers.IO) {
            isLoading.value = true
            hasError.value = false
            var lastErr: Throwable? = null
            for (attempt in 0 until 3) {
                val result = YouTube.moodAndGenres()
                val data = result.getOrNull()
                if (data != null && data.isNotEmpty()) {
                    moodAndGenres.value = data
                    isLoading.value = false
                    hasError.value = false
                    return@launch
                }
                lastErr = result.exceptionOrNull()
                if (attempt < 2) delay(1200L * (attempt + 1))
            }
            lastErr?.let { reportException(it) }
            isLoading.value = false
            hasError.value = moodAndGenres.value.isNullOrEmpty()
        }
    }

    fun requestCovers(browseId: String, params: String?) {
        val key = coverKey(browseId, params)
        if (!MoodCoverCache.requested.add(key)) return
        viewModelScope.launch(Dispatchers.IO) {
            gate.withPermit {
                YouTube.browse(browseId, params)
                    .onSuccess { result ->
                        val urls = result.items
                            .asSequence()
                            .flatMap { it.items.asSequence() }
                            .mapNotNull(YTItem::thumbnail)
                            .distinct()
                            .take(2)
                            .toList()
                        if (urls.isNotEmpty()) {
                            MoodCoverCache.covers[key] = urls
                        }
                    }
                    .onFailure {
                        MoodCoverCache.requested.remove(key)
                    }
            }
        }
    }
}
