// TanyaSwaraAssistant.kt — Swara v2.4.0 Asisten "Tanya Swara" (100% Lokal & Gratis, Tanpa API Berbayar)
package com.swara.music.ui.screens.assistant

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.PlaylistAdd
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavController
import com.swara.music.BuildConfig
import com.swara.music.LocalDatabase
import com.swara.music.LocalPlayerConnection
import com.swara.music.R
import com.swara.music.constants.SongSortType
import com.swara.music.db.entities.PlaylistEntity
import com.swara.music.db.entities.PlaylistSongMap
import com.swara.music.db.entities.Song
import com.swara.music.extensions.toMediaItem
import com.swara.music.playback.queues.ListQueue
import com.swara.music.ui.component.PopupSheetState
import com.swara.music.ui.component.TopToaster
import com.swara.music.ui.component.sheetHandleRoom
import com.swara.music.ui.screens.devices.DeviceIntegrationRoute
import com.swara.music.ui.screens.recap.RecapRepository
import com.swara.music.ui.screens.recap.StatsRange
import com.swara.music.ui.screens.settings.integrations.backup.BackupRoute
import com.swara.music.ui.theme.SwaraThemeState
import com.swara.music.ui.theme.activeSwaraFontFamily
import com.swara.music.ui.theme.rememberSwaraPalette
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.LocalDate
import java.util.Locale

private enum class TanyaActionKind {
    NONE,
    SLEEP_TIMER,
    MOOD_PLAYLIST,
    OPEN_STATS,
    OPEN_BACKUP,
    OPEN_TV,
    OPEN_CUSTOMISE,
}

private data class TanyaMessage(
    val id: Long,
    val fromUser: Boolean,
    val text: String,
    val actionKind: TanyaActionKind = TanyaActionKind.NONE,
    val playlistTitle: String = "",
    val playlistSongs: List<Song> = emptyList(),
)

private val QuickPrompts = listOf(
    "Lagu apa ini?",
    "Pasang timer tidur",
    "Buat playlist santai",
    "Lagu teratas bulan ini",
    "Suka lagu ini",
    "Putar lagu berikutnya",
    "Siapa pembuat Swara?",
)

fun PopupSheetState.showTanyaSwaraSheet(navController: NavController) {
    val popup = this
    val surfaceColor = if (SwaraThemeState.isLight) Color(0xFFF5F7FA) else Color(0xFF131317)
    show(
        fullBleed = true,
        topFade = false,
        surface = surfaceColor,
    ) {
        TanyaSwaraContent(
            navController = navController,
            onDismiss = { popup.dismiss() },
        )
    }
}

@Composable
private fun TanyaSwaraContent(
    navController: NavController,
    onDismiss: () -> Unit,
) {
    val pal = rememberSwaraPalette()
    val font = activeSwaraFontFamily()
    val playerConnection = LocalPlayerConnection.current
    val database = LocalDatabase.current
    val scope = rememberCoroutineScope()
    val listState = rememberLazyListState()

    var input by remember { mutableStateOf("") }
    var nextId by remember { mutableStateOf(2L) }
    val messages = remember {
        mutableStateListOf(
            TanyaMessage(
                id = 1L,
                fromUser = false,
                text = "Halo! Aku Tanya Swara — asisten musik 100% lokal & gratis langsung di perangkatmu. Mau cek lagu yang diputar, pasang timer tidur, buat playlist instan, atau lihat statistik bulan ini?",
            ),
        )
    }

    LaunchedEffect(messages.size) {
        if (messages.isNotEmpty()) {
            listState.animateScrollToItem(messages.lastIndex)
        }
    }

    fun submitQuery(raw: String) {
        val q = raw.trim()
        if (q.isEmpty()) return
        messages.add(TanyaMessage(id = nextId++, fromUser = true, text = q))
        input = ""
        val lower = q.lowercase(Locale.ROOT)

        scope.launch {
            val reply = when {
                // 1. Lagu apa ini?
                lower.contains("lagu apa") || lower.contains("sedang diputar") || lower.contains("what song") || lower.contains("now playing") -> {
                    val meta = playerConnection?.mediaMetadata?.value
                    if (meta != null) {
                        val artist = meta.artists.joinToString(", ") { it.name }.ifBlank { "Artis tidak diketahui" }
                        val album = meta.album?.title?.takeIf { it.isNotBlank() }?.let { "\nAlbum: $it" } ?: ""
                        TanyaMessage(
                            id = nextId++,
                            fromUser = false,
                            text = "Sekarang sedang diputar:\n• ${meta.title}\n• $artist$album",
                        )
                    } else {
                        TanyaMessage(
                            id = nextId++,
                            fromUser = false,
                            text = "Belum ada lagu yang sedang diputar saat ini. Coba putar lagu dulu dari Beranda atau Pustaka ya!",
                        )
                    }
                }

                // 2. Suka lagu ini
                lower.contains("suka lagu") || lower.contains("favorit") || lower.contains("like this") -> {
                    val meta = playerConnection?.mediaMetadata?.value
                    if (meta != null) {
                        playerConnection.toggleLike()
                        TanyaMessage(
                            id = nextId++,
                            fromUser = false,
                            text = "Status suka untuk \"${meta.title}\" berhasil diperbarui di Lagu Disukai!",
                        )
                    } else {
                        TanyaMessage(id = nextId++, fromUser = false, text = "Tidak ada lagu yang aktif untuk disukai saat ini.")
                    }
                }

                // 3. Putar lagu berikutnya / jeda / lanjut
                lower.contains("berikutnya") || lower.contains("selanjutnya") || lower.contains("next") || lower.contains("skip") -> {
                    if (playerConnection != null) {
                        playerConnection.seekToNext()
                        TanyaMessage(id = nextId++, fromUser = false, text = "Siap! Melompat ke lagu berikutnya.")
                    } else {
                        TanyaMessage(id = nextId++, fromUser = false, text = "Pemutar belum aktif.")
                    }
                }

                lower.contains("jeda") || lower.contains("pause") || lower.contains("stop") -> {
                    playerConnection?.player?.pause()
                    TanyaMessage(id = nextId++, fromUser = false, text = "Pemutaran musik dijeda.")
                }

                lower.contains("lanjut") || lower.contains("resume") || lower == "putar" -> {
                    playerConnection?.player?.play()
                    TanyaMessage(id = nextId++, fromUser = false, text = "Pemutaran musik dilanjutkan.")
                }

                // 4. Timer tidur
                lower.contains("timer") || lower.contains("tidur") || lower.contains("sleep") -> {
                    TanyaMessage(
                        id = nextId++,
                        fromUser = false,
                        text = "Pilih durasi Timer Tidur yang kamu mau di bawah ini:",
                        actionKind = TanyaActionKind.SLEEP_TIMER,
                    )
                }

                // 5. Buat playlist (santai / semangat / fokus / malam)
                lower.contains("playlist") || lower.contains("santai") || lower.contains("semangat") || lower.contains("fokus") || lower.contains("malam") -> {
                    val mood = when {
                        lower.contains("semangat") -> "Semangat"
                        lower.contains("fokus") -> "Fokus"
                        lower.contains("malam") -> "Malam Tenang"
                        else -> "Santai"
                    }
                    val pool = withContext(Dispatchers.IO) {
                        val liked = runCatching { database.likedSongs(SongSortType.CREATE_DATE, true).first() }.getOrDefault(emptyList())
                        val all = runCatching { database.songs(SongSortType.CREATE_DATE, true).first() }.getOrDefault(emptyList())
                        (liked + all).distinctBy { it.id }.shuffled().take(15)
                    }
                    if (pool.isEmpty()) {
                        TanyaMessage(
                            id = nextId++,
                            fromUser = false,
                            text = "Pustakamu masih kosong nih. Tambahkan atau sukai beberapa lagu dulu supaya aku bisa meracik playlist $mood untukmu!",
                        )
                    } else {
                        val title = "Mix $mood Swara"
                        val preview = pool.take(4).joinToString("\n") { "• ${it.song.title}" }
                        TanyaMessage(
                            id = nextId++,
                            fromUser = false,
                            text = "Aku sudah meracik \"$title\" berisi ${pool.size} lagu dari pustakamu:\n$preview${if (pool.size > 4) "\n…dan ${pool.size - 4} lagu lainnya." else ""}",
                            actionKind = TanyaActionKind.MOOD_PLAYLIST,
                            playlistTitle = title,
                            playlistSongs = pool,
                        )
                    }
                }

                // 6. Lagu / artis teratas bulan ini
                lower.contains("teratas") || lower.contains("top") || lower.contains("statistik") || lower.contains("wrap") -> {
                    val today = LocalDate.now()
                    val stats = withContext(Dispatchers.IO) {
                        runCatching {
                            RecapRepository.load(
                                db = database,
                                range = StatsRange(StatsRange.Kind.Month, today.year, today.monthValue),
                            )
                        }.getOrNull()
                    }
                    if (stats == null || stats.isEmpty) {
                        TanyaMessage(
                            id = nextId++,
                            fromUser = false,
                            text = "Belum ada riwayat putar di bulan ini. Putar beberapa lagu dulu supaya statistik bulanmu terisi!",
                            actionKind = TanyaActionKind.OPEN_STATS,
                        )
                    } else {
                        val mins = (stats.totalMs / 60_000L).coerceAtLeast(1L)
                        val songsLine = stats.topSongs.take(3).mapIndexed { i, s -> "${i + 1}. ${s.title}" }.joinToString("\n")
                        val artistsLine = stats.topArtists.take(3).mapIndexed { i, a -> "${i + 1}. ${a.name}" }.joinToString("\n")
                        TanyaMessage(
                            id = nextId++,
                            fromUser = false,
                            text = "Ringkasan bulan ini ($mins menit didengarkan):\n\nLagu Teratas:\n$songsLine\n\nArtis Teratas:\n$artistsLine",
                            actionKind = TanyaActionKind.OPEN_STATS,
                        )
                    }
                }

                // 7. Siapa pembuat Swara?
                lower.contains("pembuat") || lower.contains("developer") || lower.contains("xelvyn") || lower.contains("siapa") || lower.contains("tentang swara") -> {
                    TanyaMessage(
                        id = nextId++,
                        fromUser = false,
                        text = "Swara v${BuildConfig.VERSION_NAME} dibuat dengan penuh dedikasi oleh Xelvyn (@xelvny) khusus untuk Android & Swara TV — 100% gratis, bebas iklan, dengan Lab Audio lengkap, Kaca Swara, Cadangan Google Drive 1 File, dan Swara Wrap Kosmik.",
                    )
                }

                // 8. Pintasan Pengaturan (Drive / TV / Kaca)
                lower.contains("drive") || lower.contains("cadang") || lower.contains("backup") -> {
                    TanyaMessage(
                        id = nextId++,
                        fromUser = false,
                        text = "Cadangan Google Drive Swara memakai 1 file tunggal (swara-cloud-sync.zip) yang otomatis diperbarui di semua perangkat dengan akun Google yang sama.",
                        actionKind = TanyaActionKind.OPEN_BACKUP,
                    )
                }

                lower.contains("tv") || lower.contains("hubungkan") -> {
                    TanyaMessage(
                        id = nextId++,
                        fromUser = false,
                        text = "Kamu bisa menghubungkan HP ini ke Swara TV dengan memasukkan kode yang tampil di layar TV.",
                        actionKind = TanyaActionKind.OPEN_TV,
                    )
                }

                lower.contains("kaca") || lower.contains("tema") || lower.contains("tampilan") || lower.contains("font") -> {
                    TanyaMessage(
                        id = nextId++,
                        fromUser = false,
                        text = "Kamu bisa mengatur Kaca Swara, Cahaya Sampul, Tema Terang/Gelap, dan Font Customizer di menu Kustomisasi.",
                        actionKind = TanyaActionKind.OPEN_CUSTOMISE,
                    )
                }

                else -> {
                    TanyaMessage(
                        id = nextId++,
                        fromUser = false,
                        text = "Aku bisa bantu banyak hal lokal langsung di perangkatmu! Coba tanya:\n• \"Lagu apa ini?\"\n• \"Pasang timer tidur\"\n• \"Buat playlist santai\"\n• \"Lagu teratas bulan ini\"\n• \"Suka lagu ini\" atau \"Putar lagu berikutnya\"",
                    )
                }
            }
            messages.add(reply)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(top = sheetHandleRoom() + 10.dp, bottom = 14.dp),
    ) {
        // Header
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp),
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(42.dp)
                    .clip(CircleShape)
                    .background(
                        Brush.linearGradient(listOf(Color(0xFF6366F1), Color(0xFFEC4899))),
                    ),
            ) {
                Icon(
                    imageVector = Icons.Rounded.AutoAwesome,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(21.dp),
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Tanya Swara",
                    fontFamily = font,
                    fontWeight = FontWeight.Bold,
                    fontSize = 19.sp,
                    color = pal.textPrimary,
                )
                Text(
                    text = "Asisten Musik Lokal · 100% Gratis & Privat",
                    fontFamily = font,
                    fontSize = 12.sp,
                    color = pal.textSecondary,
                )
            }
        }

        Spacer(Modifier.height(12.dp))

        // Quick prompt pills
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 20.dp),
        ) {
            QuickPrompts.forEach { prompt ->
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(999.dp))
                        .background(pal.card)
                        .border(1.dp, pal.cardBorder, RoundedCornerShape(999.dp))
                        .clickable { submitQuery(prompt) }
                        .padding(horizontal = 12.dp, vertical = 7.dp),
                ) {
                    Text(
                        text = prompt,
                        fontFamily = font,
                        fontWeight = FontWeight.Medium,
                        fontSize = 12.sp,
                        color = pal.textPrimary,
                    )
                }
            }
        }

        Spacer(Modifier.height(12.dp))

        // Conversation list
        LazyColumn(
            state = listState,
            verticalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 240.dp, max = 380.dp)
                .padding(horizontal = 20.dp),
        ) {
            items(messages, key = { it.id }) { msg ->
                Column(
                    horizontalAlignment = if (msg.fromUser) Alignment.End else Alignment.Start,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(18.dp))
                            .background(if (msg.fromUser) pal.accentBg else pal.card)
                            .border(
                                width = if (msg.fromUser) 0.dp else 1.dp,
                                color = if (msg.fromUser) Color.Transparent else pal.cardBorder,
                                shape = RoundedCornerShape(18.dp),
                            )
                            .padding(horizontal = 14.dp, vertical = 11.dp),
                    ) {
                        Text(
                            text = msg.text,
                            fontFamily = font,
                            fontSize = 13.5.sp,
                            lineHeight = 19.sp,
                            color = if (msg.fromUser) pal.accentText else pal.textPrimary,
                        )
                    }

                    // Interactive action chips for assistant replies
                    when (msg.actionKind) {
                        TanyaActionKind.SLEEP_TIMER -> {
                            Spacer(Modifier.height(8.dp))
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                modifier = Modifier.horizontalScroll(rememberScrollState()),
                            ) {
                                listOf(
                                    "15 mnt" to 15,
                                    "30 mnt" to 30,
                                    "1 jam" to 60,
                                    "Akhir lagu" to -1,
                                ).forEach { (label, mins) ->
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(999.dp))
                                            .background(pal.cardElevated)
                                            .border(1.dp, pal.cardBorder, RoundedCornerShape(999.dp))
                                            .clickable {
                                                playerConnection?.service?.sleepTimer?.start(mins)
                                                TopToaster.show(
                                                    text = "Timer tidur diatur: $label",
                                                    iconRes = R.drawable.ic_mochy_mark,
                                                )
                                            }
                                            .padding(horizontal = 11.dp, vertical = 7.dp),
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Bedtime,
                                            contentDescription = null,
                                            tint = pal.textPrimary,
                                            modifier = Modifier.size(14.dp),
                                        )
                                        Spacer(Modifier.width(5.dp))
                                        Text(
                                            text = label,
                                            fontFamily = font,
                                            fontWeight = FontWeight.SemiBold,
                                            fontSize = 12.sp,
                                            color = pal.textPrimary,
                                        )
                                    }
                                }
                            }
                        }

                        TanyaActionKind.MOOD_PLAYLIST -> {
                            if (msg.playlistSongs.isNotEmpty()) {
                                Spacer(Modifier.height(8.dp))
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(999.dp))
                                            .background(pal.accentBg)
                                            .clickable {
                                                playerConnection?.playQueue(
                                                    ListQueue(
                                                        title = msg.playlistTitle,
                                                        items = msg.playlistSongs.map { it.toMediaItem() },
                                                        startIndex = 0,
                                                    ),
                                                )
                                                TopToaster.show("Memutar ${msg.playlistTitle}")
                                                onDismiss()
                                            }
                                            .padding(horizontal = 14.dp, vertical = 8.dp),
                                    ) {
                                        Icon(Icons.Rounded.PlayArrow, contentDescription = null, tint = pal.accentText, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text("Putar", fontFamily = font, fontWeight = FontWeight.Bold, fontSize = 12.5.sp, color = pal.accentText)
                                    }

                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(999.dp))
                                            .background(pal.cardElevated)
                                            .border(1.dp, pal.cardBorder, RoundedCornerShape(999.dp))
                                            .clickable {
                                                scope.launch(Dispatchers.IO) {
                                                    val entity = PlaylistEntity(name = msg.playlistTitle)
                                                    database.transaction {
                                                        insert(entity)
                                                        msg.playlistSongs.forEachIndexed { idx, s ->
                                                            insert(
                                                                PlaylistSongMap(
                                                                    playlistId = entity.id,
                                                                    songId = s.id,
                                                                    position = idx,
                                                                ),
                                                            )
                                                        }
                                                    }
                                                }
                                                TopToaster.show(
                                                    text = "Playlist \"${msg.playlistTitle}\" disimpan ke Pustaka!",
                                                    iconRes = R.drawable.ic_mochy_mark,
                                                )
                                            }
                                            .padding(horizontal = 14.dp, vertical = 8.dp),
                                    ) {
                                        Icon(Icons.Rounded.PlaylistAdd, contentDescription = null, tint = pal.textPrimary, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text("+ Simpan", fontFamily = font, fontWeight = FontWeight.SemiBold, fontSize = 12.5.sp, color = pal.textPrimary)
                                    }
                                }
                            }
                        }

                        TanyaActionKind.OPEN_STATS -> {
                            Spacer(Modifier.height(8.dp))
                            TanyaShortcutChip("Buka Statistik", pal) {
                                onDismiss()
                                navController.navigate("stats")
                            }
                        }

                        TanyaActionKind.OPEN_BACKUP -> {
                            Spacer(Modifier.height(8.dp))
                            TanyaShortcutChip("Buka Cadangan Google Drive", pal) {
                                onDismiss()
                                navController.navigate(BackupRoute)
                            }
                        }

                        TanyaActionKind.OPEN_TV -> {
                            Spacer(Modifier.height(8.dp))
                            TanyaShortcutChip("Buka Hubungkan Swara TV", pal) {
                                onDismiss()
                                navController.navigate(DeviceIntegrationRoute)
                            }
                        }

                        TanyaActionKind.OPEN_CUSTOMISE -> {
                            Spacer(Modifier.height(8.dp))
                            TanyaShortcutChip("Buka Kustomisasi", pal) {
                                onDismiss()
                                navController.navigate("customisation_settings")
                            }
                        }

                        TanyaActionKind.NONE -> Unit
                    }
                }
            }
        }

        Spacer(Modifier.height(12.dp))

        // Input row
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp),
        ) {
            OutlinedTextField(
                value = input,
                onValueChange = { input = it },
                singleLine = true,
                placeholder = {
                    Text(
                        text = "Tanya apa saja ke Swara...",
                        fontFamily = font,
                        color = pal.textMuted,
                        fontSize = 13.5.sp,
                    )
                },
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                keyboardActions = KeyboardActions(onSend = { submitQuery(input) }),
                shape = RoundedCornerShape(999.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedTextColor = pal.textPrimary,
                    unfocusedTextColor = pal.textPrimary,
                    focusedBorderColor = pal.textPrimary,
                    unfocusedBorderColor = pal.cardBorder,
                    cursorColor = pal.textPrimary,
                    focusedContainerColor = pal.card,
                    unfocusedContainerColor = pal.card,
                ),
                modifier = Modifier.weight(1f),
            )
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(48.dp)
                    .clip(CircleShape)
                    .background(pal.accentBg)
                    .clickable { submitQuery(input) },
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.Send,
                    contentDescription = "Kirim",
                    tint = pal.accentText,
                    modifier = Modifier.size(20.dp),
                )
            }
        }
    }
}

@Composable
private fun TanyaShortcutChip(
    label: String,
    pal: com.swara.music.ui.theme.SwaraPalette,
    onClick: () -> Unit,
) {
    val font = activeSwaraFontFamily()
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(999.dp))
            .background(pal.accentBg)
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 8.dp),
    ) {
        Text(
            text = label,
            fontFamily = font,
            fontWeight = FontWeight.Bold,
            fontSize = 12.5.sp,
            color = pal.accentText,
        )
    }
}
