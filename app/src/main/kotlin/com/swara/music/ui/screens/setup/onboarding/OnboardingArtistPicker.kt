package com.swara.music.ui.screens.setup.onboarding

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import com.music.innertube.YouTube
import com.music.innertube.models.ArtistItem
import com.swara.music.LocalDatabase
import com.swara.music.constants.FavoriteArtistsSeedKey
import com.swara.music.db.entities.ArtistEntity
import com.swara.music.ui.haptics.SwaraHaptic
import com.swara.music.ui.haptics.rememberSwaraHaptics
import com.swara.music.ui.theme.InterFontFamily
import com.swara.music.ui.theme.rememberSwaraPalette
import com.swara.music.utils.rememberPreference
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import java.time.LocalDateTime

/**
 * Swara v2.3.0 — Spotify-Style Circular Artist Picker untuk Onboarding Awal.
 * - Grid foto bulat (3 kolom HP, 5+ kolom Tablet) dengan foto artis asli dari YouTube Music.
 * - Ekspansi artis terkait otomatis saat artis diketuk (seperti Spotify).
 * - Pencarian artis langsung (live YouTube Music search).
 * - Menyimpan ArtistEntity asli (UC...) ke Room MusicDatabase agar Beranda (starterSongs &
 *   rekomendasi) langsung terpersonalisasi sejak detik pertama.
 * - Layar konfirmasi "Pilihan Bagus!" dengan avatar bertumpuk sebelum masuk Beranda.
 */
internal data class PickerArtist(
    val key: String,
    val name: String,
    val ytId: String? = null,
    val thumbnailUrl: String? = null,
)

private val InitialSeedArtistNames = listOf(
    "Hindia",
    "Taylor Swift",
    "Tulus",
    "Bernadya",
    "Olivia Rodrigo",
    "Justin Bieber",
    "Ariana Grande",
    "For Revenge",
    "Sal Priadi",
    "Bruno Mars",
    "Sheila on 7",
    "Dewa 19",
    "Nadin Amizah",
    "The Weeknd",
    "BTS",
    "BLACKPINK",
    "Billie Eilish",
    "Juicy Luicy",
    "Mahalini",
    "Sabrina Carpenter",
    "Laufey",
    "Coldplay",
    "SZA",
    "YOASOBI",
    "Pamungkas",
    "Feast",
    "Reality Club",
    "Raisa",
    "Lyodra",
    "Tiara Andini",
    "Rizky Febian",
    "Noah",
    "NewJeans",
    "SEVENTEEN",
    "aespa",
    "Ed Sheeran",
    "Dua Lipa",
    "Lana Del Rey",
    "Frank Ocean",
    "Daniel Caesar",
    "Fujii Kaze",
    "Kenshi Yonezu",
    "Arctic Monkeys",
    "Post Malone",
)

private val RelatedArtistsMap: Map<String, List<String>> = mapOf(
    "Hindia" to listOf(".Feast", "Baskara Putra", "Nadin Amizah", "Reality Club"),
    "Taylor Swift" to listOf("Sabrina Carpenter", "Gracie Abrams", "Chappell Roan", "Olivia Rodrigo"),
    "Tulus" to listOf("Raisa", "Yura Yunita", "Glenn Fredly", "Afgan"),
    "Bernadya" to listOf("Fabio Asher", "Lyodra", "Tiara Andini", "Nadhif Basalamah"),
    "Olivia Rodrigo" to listOf("Conan Gray", "Gracie Abrams", "Sabrina Carpenter", "Tate McRae"),
    "Justin Bieber" to listOf("Shawn Mendes", "Charlie Puth", "Lauv", "Ed Sheeran"),
    "Ariana Grande" to listOf("Madison Beer", "SZA", "Dua Lipa", "Doja Cat"),
    "For Revenge" to listOf("Last Child", "Nidji", "Noah", "Peterpan"),
    "Sal Priadi" to listOf("Kunto Aji", "Pamungkas", "Ardhito Pramono", "Fourtwnty"),
    "Bruno Mars" to listOf("Anderson .Paak", "The Weeknd", "John Mayer", "Maroon 5"),
    "Sheila on 7" to listOf("Padi", "Ungu", "Peterpan", "Gigi"),
    "Dewa 19" to listOf("Ari Lasso", "Padi", "Slank", "Chrisye"),
    "Nadin Amizah" to listOf("Dere", "Danilla", "Feby Putri", "Fiersa Besari"),
    "The Weeknd" to listOf("Frank Ocean", "Travis Scott", "Post Malone", "Daniel Caesar"),
    "BTS" to listOf("Jung Kook", "V", "SEVENTEEN", "TOMORROW X TOGETHER"),
    "BLACKPINK" to listOf("NewJeans", "IVE", "aespa", "BABYMONSTER"),
    "Billie Eilish" to listOf("Lana Del Rey", "Lorde", "Clairo", "Cigarettes After Sex"),
    "Juicy Luicy" to listOf("Adrian Khalif", "Hivi!", "RAN", "Maliq & D'Essentials"),
    "Mahalini" to listOf("Rizky Febian", "Tiara Andini", "Ziva Magnolya", "Lyodra"),
    "Sabrina Carpenter" to listOf("Chappell Roan", "Addison Rae", "Tate McRae", "Charli xcx"),
    "Laufey" to listOf("Beabadoobee", "Clairo", "Mitski", "wave to earth"),
    "Coldplay" to listOf("Imagine Dragons", "OneRepublic", "Arctic Monkeys", "Radiohead"),
    "SZA" to listOf("Summer Walker", "Frank Ocean", "Daniel Caesar", "Kehlani"),
    "YOASOBI" to listOf("Fujii Kaze", "Ado", "Kenshi Yonezu", "Official HIGE DANdism"),
)


/**
 * Swara v2.3.2: Pre-fetcher paralel foto & ID artis onboarding (dimulai sejak WelcomeStep)
 * agar ketika user masuk ke halaman Pilih Artis, foto sudah langsung tampil tanpa menunggu 20 detik.
 */
internal object OnboardingArtistPrefetcher {
    val cache = java.util.concurrent.ConcurrentHashMap<String, PickerArtist>()
    private val sem = Semaphore(8)
    @Volatile
    private var started = false

    private fun fetchDeezerArtistThumb(name: String): String? = runCatching {
        val encoded = java.net.URLEncoder.encode(name.trim(), "UTF-8")
        val url = java.net.URL("https://api.deezer.com/search/artist?q=$encoded&limit=1")
        val conn = (url.openConnection() as java.net.HttpURLConnection).apply {
            connectTimeout = 4000
            readTimeout = 4500
            requestMethod = "GET"
            setRequestProperty("User-Agent", "SwaraMusic/2.3.4 (Android)")
        }
        try {
            if (conn.responseCode in 200..299) {
                val body = conn.inputStream.bufferedReader().use { it.readText() }
                val root = org.json.JSONObject(body)
                val arr = root.optJSONArray("data")
                if (arr != null && arr.length() > 0) {
                    val obj = arr.getJSONObject(0)
                    obj.optString("picture_medium").takeIf { it.startsWith("http") }
                        ?: obj.optString("picture_big").takeIf { it.startsWith("http") }
                        ?: obj.optString("picture").takeIf { it.startsWith("http") }
                } else null
            } else null
        } finally {
            conn.disconnect()
        }
    }.getOrNull()

    suspend fun resolveArtistReliable(name: String, key: String): PickerArtist? {
        cache[key]?.takeIf { !it.thumbnailUrl.isNullOrBlank() && !it.ytId.isNullOrBlank() }?.let { return it }
        return coroutineScope {
            val deezerDeferred = async(Dispatchers.IO) {
                withTimeoutOrNull(2800L) { fetchDeezerArtistThumb(name) }
            }
            val ytDeferred = async(Dispatchers.IO) {
                withTimeoutOrNull(2800L) {
                    runCatching {
                        YouTube.search(name, YouTube.SearchFilter.FILTER_ARTIST)
                            .getOrNull()?.items?.filterIsInstance<ArtistItem>()
                            ?.firstOrNull { !it.thumbnail.isNullOrBlank() }
                            ?: YouTube.search(name, YouTube.SearchFilter.FILTER_ARTIST)
                                .getOrNull()?.items?.filterIsInstance<ArtistItem>()?.firstOrNull()
                    }.getOrNull()
                }
            }
            val ytFound = ytDeferred.await()
            val ytId = ytFound?.id
            var thumb = ytFound?.thumbnail?.takeIf { it.isNotBlank() } ?: deezerDeferred.await()
            if (thumb.isNullOrBlank()) {
                thumb = withTimeoutOrNull(1800L) {
                    runCatching {
                        YouTube.search(name, YouTube.SearchFilter.FILTER_SONG)
                            .getOrNull()?.items?.firstOrNull()?.thumbnail?.takeIf { it.isNotBlank() }
                    }.getOrNull()
                }
            }
            if (ytId != null || !thumb.isNullOrBlank()) {
                val resolved = PickerArtist(
                    key = key,
                    name = name,
                    ytId = ytId,
                    thumbnailUrl = thumb,
                )
                cache[key] = resolved
                resolved
            } else null
        }
    }

    fun warmUp(scope: kotlinx.coroutines.CoroutineScope) {
        if (started) return
        started = true
        InitialSeedArtistNames.forEach { name ->
            val key = name.lowercase()
            if (cache[key]?.thumbnailUrl?.isNotBlank() == true) return@forEach
            scope.launch(Dispatchers.IO) {
                sem.withPermit {
                    resolveArtistReliable(name, key)
                }
            }
        }
    }
}

@Composable
fun OnboardingArtistPickerStep(
    onFinished: (Set<String>) -> Unit,
    onOpenImport: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val pal = rememberSwaraPalette()
    val database = LocalDatabase.current
    val scope = rememberCoroutineScope()
    val haptics = rememberSwaraHaptics()
    val (_, setSavedSeed) = rememberPreference(FavoriteArtistsSeedKey, "")

    val displayedArtists = remember {
        mutableStateListOf<PickerArtist>().apply {
            InitialSeedArtistNames.forEach { name ->
                val key = name.lowercase()
                add(OnboardingArtistPrefetcher.cache[key] ?: PickerArtist(key = key, name = name))
            }
        }
    }
    val resolvedCache = remember {
        mutableStateMapOf<String, PickerArtist>().apply {
            putAll(OnboardingArtistPrefetcher.cache)
        }
    }
    val selectedKeys = remember { mutableStateListOf<String>() }
    var searchQuery by remember { mutableStateOf("") }
    var searchResults by remember { mutableStateOf<List<PickerArtist>>(emptyList()) }
    var isSearchingOnline by remember { mutableStateOf(false) }
    var showConfirmation by remember { mutableStateOf(false) }
    var isSaving by remember { mutableStateOf(false) }

    val resolveSemaphore = remember { Semaphore(8) }

    fun ensureResolved(artist: PickerArtist) {
        if (!artist.thumbnailUrl.isNullOrBlank() && !artist.ytId.isNullOrBlank()) return
        if (resolvedCache[artist.key]?.thumbnailUrl?.isNotBlank() == true) {
            val cached = resolvedCache[artist.key]!!
            val idx = displayedArtists.indexOfFirst { it.key == artist.key }
            if (idx >= 0 && displayedArtists[idx].thumbnailUrl.isNullOrBlank()) {
                displayedArtists[idx] = cached
            }
            return
        }
        scope.launch(Dispatchers.IO) {
            resolveSemaphore.withPermit {
                val upgraded = OnboardingArtistPrefetcher.resolveArtistReliable(artist.name, artist.key)
                    ?: run {
                        delay(450L)
                        OnboardingArtistPrefetcher.resolveArtistReliable(artist.name, artist.key)
                    }
                if (upgraded != null) {
                    withContext(Dispatchers.Main) {
                        resolvedCache[artist.key] = upgraded
                        val idx = displayedArtists.indexOfFirst { it.key == artist.key }
                        if (idx >= 0) {
                            displayedArtists[idx] = upgraded
                        }
                    }
                }
            }
        }
    }

    // Resolve initial & newly inserted related artist photos in parallel
    LaunchedEffect(displayedArtists.size) {
        displayedArtists.toList().forEach { artist ->
            if (artist.thumbnailUrl.isNullOrBlank()) ensureResolved(artist)
        }
    }

    // Live YouTube Music search when user types in search box
    LaunchedEffect(searchQuery) {
        val q = searchQuery.trim()
        if (q.length < 2) {
            searchResults = emptyList()
            isSearchingOnline = false
            return@LaunchedEffect
        }
        delay(280)
        isSearchingOnline = true
        val remote = withContext(Dispatchers.IO) {
            runCatching {
                YouTube.search(q, YouTube.SearchFilter.FILTER_ARTIST)
                    .getOrNull()?.items?.filterIsInstance<ArtistItem>()
                    ?.take(12)
                    ?.map { item ->
                        PickerArtist(
                            key = item.id.takeIf { it.isNotBlank() } ?: item.title.lowercase().trim(),
                            name = item.title,
                            ytId = item.id,
                            thumbnailUrl = item.thumbnail,
                        )
                    }
                    ?.distinctBy { (it.ytId?.takeIf { id -> id.isNotBlank() } ?: it.key).lowercase() }
                    .orEmpty()
            }.getOrDefault(emptyList())
        }
        val prioritized = remote.sortedByDescending { !it.thumbnailUrl.isNullOrBlank() }
        prioritized.forEach { resolvedCache[it.key] = it }
        searchResults = prioritized
        isSearchingOnline = false
    }

    fun toggleSelect(artist: PickerArtist) {
        haptics.play(SwaraHaptic.Select)
        val resolved = resolvedCache[artist.key] ?: artist
        if (resolved.key in selectedKeys) {
            selectedKeys.remove(resolved.key)
            return
        }
        if (selectedKeys.size >= 20) {
            haptics.play(SwaraHaptic.Tick)
            return
        }
        selectedKeys.add(resolved.key)
        if (displayedArtists.none { it.key == resolved.key }) {
            displayedArtists.add(0, resolved)
        }
        ensureResolved(resolved)

        // Spotify-style dynamic related artist expansion right beside the picked artist!
        val related = RelatedArtistsMap[resolved.name]
            ?: RelatedArtistsMap.entries.firstOrNull { it.key.equals(resolved.name, ignoreCase = true) }?.value
            ?: emptyList()
        if (related.isNotEmpty()) {
            val anchorIndex = displayedArtists.indexOfFirst { it.key == resolved.key }.coerceAtLeast(0)
            var insertAt = (anchorIndex + 1).coerceAtMost(displayedArtists.size)
            related.forEach { relName ->
                val relKey = relName.lowercase()
                if (displayedArtists.none { it.key == relKey }) {
                    val item = resolvedCache[relKey] ?: PickerArtist(key = relKey, name = relName)
                    displayedArtists.add(insertAt, item)
                    insertAt++
                    ensureResolved(item)
                }
            }
        }
    }

    fun persistAndContinue() {
        if (isSaving) return
        isSaving = true
        val pickedItems = selectedKeys.mapNotNull { k ->
            resolvedCache[k] ?: displayedArtists.firstOrNull { it.key == k }
        }
        setSavedSeed(pickedItems.joinToString("|") { it.name })
        scope.launch(Dispatchers.IO) {
            val now = LocalDateTime.now()
            val resolvedList = withTimeoutOrNull(5200L) {
                coroutineScope {
                    pickedItems.map { item ->
                        async(Dispatchers.IO) {
                            if (item.ytId != null && item.ytId.startsWith("UC")) {
                                item
                            } else {
                                val found = withTimeoutOrNull(2800L) {
                                    runCatching {
                                        YouTube.search(item.name, YouTube.SearchFilter.FILTER_ARTIST)
                                            .getOrNull()?.items?.filterIsInstance<ArtistItem>()?.firstOrNull()
                                    }.getOrNull()
                                }
                                if (found != null) {
                                    item.copy(
                                        ytId = found.id,
                                        thumbnailUrl = found.thumbnail?.takeIf { it.isNotBlank() } ?: item.thumbnailUrl,
                                    )
                                } else {
                                    item
                                }
                            }
                        }
                    }.awaitAll()
                }
            } ?: pickedItems

            resolvedList.forEach { ytArtist ->
                val entityId = ytArtist.ytId?.takeIf { it.isNotBlank() } ?: ArtistEntity.generateArtistId()
                runCatching {
                    database.query {
                        insert(
                            ArtistEntity(
                                id = entityId,
                                name = ytArtist.name,
                                thumbnailUrl = ytArtist.thumbnailUrl,
                                channelId = entityId.takeIf { it.startsWith("UC") },
                                lastUpdateTime = now,
                                bookmarkedAt = now,
                            ),
                        )
                    }
                }
            }
            withContext(Dispatchers.Main) {
                isSaving = false
                onFinished(pickedItems.map { it.name }.toSet())
            }
        }
    }

    AnimatedContent(
        targetState = showConfirmation,
        transitionSpec = { (fadeIn() + scaleIn(initialScale = 0.96f)) togetherWith fadeOut() },
        label = "artistPickerStage",
        modifier = modifier
            .fillMaxSize()
            .background(pal.bg),
    ) { confirming ->
        if (confirming) {
            val pickedItems = selectedKeys.mapNotNull { k ->
                resolvedCache[k] ?: displayedArtists.firstOrNull { it.key == k }
            }.take(5)
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
                modifier = Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
                    .navigationBarsPadding()
                    .padding(horizontal = 28.dp),
            ) {
                // Overlapping circular artist avatars (just like Spotify "Pilihan Bagus!")
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier.height(82.dp),
                ) {
                    val stepDp = 44.dp
                    val totalW = 72.dp + stepDp * (pickedItems.size - 1).coerceAtLeast(0)
                    Box(modifier = Modifier.width(totalW).height(72.dp)) {
                        pickedItems.forEachIndexed { idx, artist ->
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .offset(x = stepDp * idx)
                                    .size(72.dp)
                                    .clip(CircleShape)
                                    .background(pal.cardElevated)
                                    .border(2.5.dp, pal.bg, CircleShape),
                            ) {
                                if (!artist.thumbnailUrl.isNullOrBlank()) {
                                    AsyncImage(
                                        model = artist.thumbnailUrl,
                                        contentDescription = artist.name,
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier.fillMaxSize(),
                                    )
                                } else {
                                    Icon(
                                        imageVector = Icons.Rounded.Person,
                                        contentDescription = null,
                                        tint = pal.textSecondary,
                                        modifier = Modifier.size(30.dp),
                                    )
                                }
                            }
                        }
                    }
                }
                Spacer(Modifier.height(22.dp))
                Text(
                    text = "Pilihan Bagus!",
                    fontFamily = InterFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 26.sp,
                    color = pal.textPrimary,
                    textAlign = TextAlign.Center,
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    text = "Kami telah menyiapkan rekomendasi & Beranda sesuai artis pilihanmu untuk membantumu memulai.",
                    fontFamily = InterFontFamily,
                    fontSize = 14.sp,
                    lineHeight = 20.sp,
                    color = pal.textSecondary,
                    textAlign = TextAlign.Center,
                )
                Spacer(Modifier.height(28.dp))
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(pal.accentBg)
                        .clickable(enabled = !isSaving) { persistAndContinue() }
                        .padding(horizontal = 36.dp, vertical = 14.dp),
                ) {
                    Text(
                        text = if (isSaving) "Menyiapkan Beranda..." else "Mulai Mendengarkan",
                        fontFamily = InterFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 15.sp,
                        color = pal.accentText,
                    )
                }
                Spacer(Modifier.height(14.dp))
                Text(
                    text = "Ubah pilihan artis",
                    fontFamily = InterFontFamily,
                    fontWeight = FontWeight.Medium,
                    fontSize = 13.5.sp,
                    color = pal.textMuted,
                    modifier = Modifier
                        .clickable(enabled = !isSaving) { showConfirmation = false }
                        .padding(vertical = 8.dp, horizontal = 16.dp),
                )
            }
        } else {
            val activeList = remember(searchQuery, searchResults, displayedArtists.toList()) {
                val q = searchQuery.trim()
                val raw = if (q.length >= 2 && searchResults.isNotEmpty()) {
                    searchResults
                } else if (q.isNotEmpty()) {
                    displayedArtists.filter { it.name.contains(q, ignoreCase = true) }
                } else {
                    displayedArtists.toList()
                }
                raw.distinctBy { (it.ytId?.takeIf { id -> id.isNotBlank() } ?: it.key).lowercase() }
            }
            val canFinish = selectedKeys.size >= 3

            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
                    .navigationBarsPadding(),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 18.dp, vertical = 12.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "Pilih 3–20 artis favoritmu",
                            fontFamily = InterFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 20.sp,
                            color = pal.textPrimary,
                            modifier = Modifier.weight(1f),
                        )
                        Spacer(Modifier.width(10.dp))
                        Box(
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(pal.cardElevated)
                                .clickable(onClick = onOpenImport)
                                .padding(horizontal = 12.dp, vertical = 6.dp),
                        ) {
                            Text(
                                text = "Impor Data",
                                fontFamily = InterFontFamily,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 12.sp,
                                color = pal.textPrimary,
                            )
                        }
                    }

                    Spacer(Modifier.height(12.dp))

                    // Clean Spotify-style Search Bar
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(44.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(pal.card)
                            .border(1.dp, pal.cardBorder, RoundedCornerShape(12.dp))
                            .padding(horizontal = 12.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Search,
                            contentDescription = null,
                            tint = pal.textSecondary,
                            modifier = Modifier.size(19.dp),
                        )
                        Spacer(Modifier.width(8.dp))
                        Box(modifier = Modifier.weight(1f)) {
                            if (searchQuery.isEmpty()) {
                                Text(
                                    text = "Cari artis Indonesia atau global...",
                                    fontFamily = InterFontFamily,
                                    fontSize = 14.sp,
                                    color = pal.textMuted,
                                )
                            }
                            BasicTextField(
                                value = searchQuery,
                                onValueChange = { searchQuery = it },
                                singleLine = true,
                                textStyle = TextStyle(
                                    fontFamily = InterFontFamily,
                                    fontSize = 14.sp,
                                    color = pal.textPrimary,
                                ),
                                cursorBrush = SolidColor(pal.textPrimary),
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                        if (searchQuery.isNotEmpty()) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = "Hapus",
                                tint = pal.textSecondary,
                                modifier = Modifier
                                    .size(18.dp)
                                    .clickable { searchQuery = "" },
                            )
                        }
                    }

                    Spacer(Modifier.height(14.dp))

                    LazyVerticalGrid(
                        columns = GridCells.Adaptive(minSize = 108.dp),
                        contentPadding = PaddingValues(bottom = 96.dp),
                        horizontalArrangement = Arrangement.spacedBy(14.dp),
                        verticalArrangement = Arrangement.spacedBy(18.dp),
                        modifier = Modifier.weight(1f),
                    ) {
                        itemsIndexed(
                            activeList,
                            key = { idx, item -> item.ytId?.takeIf { it.isNotBlank() } ?: "${item.key}_$idx" },
                        ) { _, item ->
                            val resolved = resolvedCache[item.key] ?: item
                            val isPicked = resolved.key in selectedKeys
                            CircularArtistTile(
                                artist = resolved,
                                selected = isPicked,
                                textColor = pal.textPrimary,
                                placeholderBg = pal.cardElevated,
                                placeholderIcon = pal.textMuted,
                                accentRing = pal.accentBg,
                                onClick = { toggleSelect(resolved) },
                            )
                        }
                    }
                }

                // Floating Bottom Action Pill ("Selesai" when >= 3 selected, progress hint otherwise)
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(bottom = 18.dp),
                ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(if (canFinish) pal.accentBg else pal.cardElevated)
                            .border(1.dp, if (canFinish) Color.Transparent else pal.cardBorder, CircleShape)
                            .clickable(enabled = canFinish) {
                                haptics.play(SwaraHaptic.ToggleOn)
                                showConfirmation = true
                            }
                            .padding(horizontal = 32.dp, vertical = 13.dp),
                    ) {
                        Text(
                            text = if (canFinish) {
                                "Selesai (${selectedKeys.size}/20)"
                            } else {
                                "Pilih minimal 3 artis (${selectedKeys.size}/20)"
                            },
                            fontFamily = InterFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 14.5.sp,
                            color = if (canFinish) pal.accentText else pal.textMuted,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun CircularArtistTile(
    artist: PickerArtist,
    selected: Boolean,
    textColor: Color,
    placeholderBg: Color,
    placeholderIcon: Color,
    accentRing: Color,
    onClick: () -> Unit,
) {
    val scale by animateFloatAsState(
        targetValue = if (selected) 0.94f else 1f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMedium),
        label = "artistTileScale",
    )
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .fillMaxWidth()
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clickable(onClick = onClick),
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(1f),
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .fillMaxSize()
                    .clip(CircleShape)
                    .background(placeholderBg)
                    .then(
                        if (selected) Modifier.border(3.dp, accentRing, CircleShape) else Modifier,
                    ),
            ) {
                if (!artist.thumbnailUrl.isNullOrBlank()) {
                    AsyncImage(
                        model = artist.thumbnailUrl,
                        contentDescription = artist.name,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize(),
                    )
                } else {
                    Icon(
                        imageVector = Icons.Rounded.Person,
                        contentDescription = null,
                        tint = placeholderIcon,
                        modifier = Modifier.size(38.dp),
                    )
                }
            }
            this@Column.AnimatedVisibility(
                visible = selected,
                enter = scaleIn(spring(dampingRatio = 0.6f, stiffness = 500f)) + fadeIn(),
                exit = scaleOut() + fadeOut(),
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(4.dp),
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(26.dp)
                        .clip(CircleShape)
                        .background(Color.White)
                        .border(1.5.dp, Color.Black.copy(alpha = 0.15f), CircleShape),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Check,
                        contentDescription = "Dipilih",
                        tint = Color.Black,
                        modifier = Modifier.size(16.dp),
                    )
                }
            }
        }
        Spacer(Modifier.height(8.dp))
        Text(
            text = artist.name,
            fontFamily = InterFontFamily,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            fontSize = 13.sp,
            color = textColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center,
        )
    }
}
