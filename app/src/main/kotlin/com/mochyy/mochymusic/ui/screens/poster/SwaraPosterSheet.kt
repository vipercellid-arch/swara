package com.mochyy.mochymusic.ui.screens.poster

import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Camera
import android.graphics.Canvas
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.LinearGradient
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas as ComposeCanvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path as ComposePath
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import com.mochyy.mochymusic.R
import com.mochyy.mochymusic.db.entities.PlaylistSong
import com.mochyy.mochymusic.ui.component.PopupSheetState
import com.mochyy.mochymusic.ui.component.TopToaster
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.net.URL
import kotlin.math.PI
import kotlin.math.sin

data class PosterSongItem(
    val id: String,
    val title: String,
    val artist: String,
    val thumbnailUrl: String?,
)

private enum class PosterTab(val label: String) {
    PHOTO("Foto"),
    CARD("Kartu"),
    STYLE("Gaya kartu"),
    EFFECT("Efek"),
    STICKER("Stiker"),
    SONGS("Lagu"),
}

private enum class CardArrangement(val label: String) {
    ORBIT("Orbit"),
    STACK("Tumpuk"),
    ROW("Deret"),
    COLUMN("Kolom"),
    COLLAGE("Kolase"),
    HERO("Satu besar"),
}

private enum class PosterAspectRatio(val label: String, val ratio: Float, val exportW: Int, val exportH: Int) {
    TIKTOK_9_16("9:16 TikTok", 9f / 16f, 1080, 1920),
    YOUTUBE_16_9("16:9 YouTube", 16f / 9f, 1920, 1080),
    INSTAGRAM_4_5("4:5 IG", 4f / 5f, 1080, 1350),
    SQUARE_1_1("1:1", 1f, 1080, 1080),
}

private enum class CardVisualStyle(val label: String) {
    SMOKED("Kaca asap"),
    CLEAR("Kaca bening"),
    FROSTED("Kaca susu"),
    DARK("Gelap"),
}

private enum class PosterColorFilter(val label: String) {
    ORIGINAL("Asli"),
    WARM("Hangat"),
    COOL("Dingin"),
    NEON("Neon"),
    FILM("Film"),
}

private data class CardSlot(
    val xFrac: Float,
    val yFrac: Float,
    val rotDeg: Float,
    val scale: Float = 1.0f,
    val tiltY: Float = 12f,
    val tiltX: Float = 0f,
    val widthScale: Float = 1.0f,
    val heightScale: Float = 1.0f,
)

private enum class BuiltinStickerKind(val label: String, val resId: Int) {
    BIRD("Burung", R.drawable.swara_sticker_bird),
    BOW("Pita", R.drawable.swara_sticker_bow),
    KISS("Bibir", R.drawable.swara_sticker_kiss),
    HEARTHANDS("Hati", R.drawable.swara_sticker_hearthands),
    PLANE("Pesawat", R.drawable.swara_sticker_plane),
    WHERETONEXT("Where to next?", R.drawable.swara_sticker_wheretonext),
}

private data class PosterStickerItem(
    val id: Long,
    val glyph: String? = null,
    val drawableRes: Int? = null,
    val customBitmap: Bitmap? = null,
    val isSparkleVector: Boolean = false,
    val xFrac: Float = 0.42f,
    val yFrac: Float = 0.36f,
    val scale: Float = 1.0f,
    val rotationDeg: Float = 0f,
    val mirrored: Boolean = false,
)

private val GlowPalette = listOf(
    0xFFFFFFFF.toInt(),
    0xFF9FC6E2.toInt(),
    0xFFFCA5A5.toInt(),
    0xFFFDE68A.toInt(),
    0xFF86EFAC.toInt(),
    0xFFC4B5FD.toInt(),
    0xFFF9A8D4.toInt(),
)

fun PopupSheetState.showSwaraPosterSheetFromSongs(songs: List<com.mochyy.mochymusic.db.entities.Song>) {
    val popup = this
    val items = songs.map { s ->
        PosterSongItem(
            id = s.id,
            title = s.song.title,
            artist = s.artists.joinToString(", ") { it.name }.ifBlank { "Swara" },
            thumbnailUrl = s.song.thumbnailUrl,
        )
    }
    show(locked = true, fullBleed = true) {
        SwaraPosterFlow(allSongs = items, onClose = popup::dismiss)
    }
}

fun PopupSheetState.showSwaraPosterSheet(songs: List<PlaylistSong>) {
    val popup = this
    val items = songs.map { ps ->
        PosterSongItem(
            id = ps.song.id,
            title = ps.song.song.title,
            artist = ps.song.artists.joinToString(", ") { it.name }.ifBlank { "Swara" },
            thumbnailUrl = ps.song.song.thumbnailUrl,
        )
    }
    show(locked = true, fullBleed = true) {
        SwaraPosterFlow(allSongs = items, onClose = popup::dismiss)
    }
}

@Composable
private fun SwaraPosterFlow(
    allSongs: List<PosterSongItem>,
    onClose: () -> Unit,
) {
    val selectedIds = remember { mutableStateListOf<String>() }
    var editing by remember { mutableStateOf(false) }

    Dialog(
        onDismissRequest = { if (!editing) onClose() },
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false),
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color(0xFF0A0A0D))
                .statusBarsPadding(),
        ) {
            if (!editing) {
                SwaraPosterPickerStep(
                    allSongs = allSongs,
                    selectedIds = selectedIds,
                    onBack = onClose,
                    onNext = { if (selectedIds.isNotEmpty()) editing = true },
                )
            } else {
                val picked = remember(allSongs, selectedIds.toList()) {
                    selectedIds.mapNotNull { id -> allSongs.firstOrNull { it.id == id } }
                }
                SwaraPosterEditorStep(
                    initialSongs = picked,
                    onBack = { editing = false },
                    onClose = onClose,
                )
            }
        }
    }
}

@Composable
private fun SwaraPosterPickerStep(
    allSongs: List<PosterSongItem>,
    selectedIds: MutableList<String>,
    onBack: () -> Unit,
    onNext: () -> Unit,
) {
    BackHandler { onBack() }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .fillMaxSize()
            .navigationBarsPadding()
            .padding(horizontal = 20.dp, vertical = 12.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text("Pilih lagu untuk poster", color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.Bold)
            Box(
                modifier = Modifier
                    .clip(CircleShape)
                    .background(Color.White.copy(alpha = 0.12f))
                    .clickable {
                        selectedIds.clear()
                        selectedIds.addAll(allSongs.take(5).map { it.id })
                    }
                    .padding(horizontal = 14.dp, vertical = 7.dp),
            ) {
                Text("Pilih 5 pertama", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
            }
        }
        Spacer(Modifier.height(4.dp))
        Text("${selectedIds.size} dari 5 dipilih", color = Color.White.copy(alpha = 0.6f), fontSize = 13.sp)
        Spacer(Modifier.height(12.dp))

        LazyColumn(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            items(allSongs, key = { it.id }) { song ->
                val isSelected = song.id in selectedIds
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(if (isSelected) Color.White.copy(alpha = 0.14f) else Color(0xFF141418))
                        .clickable {
                            if (isSelected) selectedIds.remove(song.id)
                            else if (selectedIds.size < 5) selectedIds.add(song.id)
                        }
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                ) {
                    AsyncImage(
                        model = song.thumbnailUrl,
                        contentDescription = song.title,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.size(44.dp).clip(RoundedCornerShape(10.dp)).background(Color(0xFF23232A)),
                    )
                    Spacer(Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(song.title, color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(song.artist, color = Color.White.copy(alpha = 0.6f), fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    Box(
                        modifier = Modifier
                            .size(24.dp)
                            .clip(CircleShape)
                            .background(if (isSelected) Color.White else Color.Transparent)
                            .border(1.5.dp, if (isSelected) Color.White else Color.White.copy(alpha = 0.35f), CircleShape),
                        contentAlignment = Alignment.Center,
                    ) {
                        if (isSelected) {
                            Icon(painterResource(R.drawable.check), contentDescription = null, tint = Color.Black, modifier = Modifier.size(14.dp))
                        }
                    }
                }
            }
        }

        Spacer(Modifier.height(12.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier.weight(1f).height(48.dp).clip(CircleShape).background(Color.White.copy(alpha = 0.10f)).clickable(onClick = onBack),
            ) {
                Text("Batal", color = Color.White, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
            }
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .weight(1.4f)
                    .height(48.dp)
                    .clip(CircleShape)
                    .background(if (selectedIds.isNotEmpty()) Color.White else Color.White.copy(alpha = 0.25f))
                    .clickable(enabled = selectedIds.isNotEmpty(), onClick = onNext),
            ) {
                Text("Lanjut", color = Color.Black, fontWeight = FontWeight.Bold, fontSize = 14.sp)
            }
        }
    }
}

@Composable
private fun SwaraPosterEditorStep(
    initialSongs: List<PosterSongItem>,
    onBack: () -> Unit,
    onClose: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    val songs = remember { mutableStateListOf<PosterSongItem>().apply { addAll(initialSongs) } }
    var activeTab by remember { mutableStateOf(PosterTab.PHOTO) }

    var photoBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var cutoutData by remember { mutableStateOf<SubjectCutoutData?>(null) }
    var cutoutBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var segmentProgress by remember { mutableIntStateOf(-1) } // -1 = idle, 0..100 = segmenting
    var subjectInFront by remember { mutableStateOf(true) }
    var subjectThreshold by remember { mutableFloatStateOf(0.42f) }

    // Manual subject transform is OPTIONAL (locked 1:1 to photo by default so zero double-subject!)
    var enableManualSubject by remember { mutableStateOf(false) }
    var subjectScale by remember { mutableFloatStateOf(1f) }
    var subjectOffsetX by remember { mutableFloatStateOf(0f) }
    var subjectOffsetY by remember { mutableFloatStateOf(0f) }

    var photoScale by remember { mutableFloatStateOf(1f) }
    var photoOffsetX by remember { mutableFloatStateOf(0f) }
    var photoOffsetY by remember { mutableFloatStateOf(0f) }
    var photoRotation by remember { mutableFloatStateOf(0f) }
    var photoMirrored by remember { mutableStateOf(false) }

    // Card controls (matching reference video)
    var posterAspect by remember { mutableStateOf(PosterAspectRatio.TIKTOK_9_16) }
    var arrangement by remember { mutableStateOf(CardArrangement.ORBIT) }
    val cardSlots = remember { mutableStateListOf<CardSlot>().apply { addAll(cardSlotsFor(initialSongs.size, CardArrangement.ORBIT)) } }
    var selectedCardIdx by remember { mutableIntStateOf(0) }
    var cardScale by remember { mutableFloatStateOf(1f) }
    var cardTiltY by remember { mutableFloatStateOf(14f) } // Miring datar 3D
    var cardCornerFrac by remember { mutableFloatStateOf(0.5f) }
    var cardThickness by remember { mutableFloatStateOf(0.4f) }
    var cardStyle by remember { mutableStateOf(CardVisualStyle.SMOKED) }
    var cardGlow by remember { mutableFloatStateOf(0.40f) }
    var glowColorInt by remember { mutableIntStateOf(GlowPalette.first()) }

    // Effect controls
    var colorFilter by remember { mutableStateOf(PosterColorFilter.ORIGINAL) }
    var bgDarken by remember { mutableFloatStateOf(0.18f) }
    var bgBlur by remember { mutableFloatStateOf(0f) }
    var sparkleEnabled by remember { mutableStateOf(true) }
    var sparkleIntensity by remember { mutableFloatStateOf(0.85f) }

    // Stickers (5 built-in + permanent saved "Stiker Saya" in filesDir/swara_stickers + custom emoji)
    val stickers = remember { mutableStateListOf<PosterStickerItem>() }
    val savedUserStickers = remember { mutableStateListOf<Pair<File, Bitmap>>() }
    var selectedStickerId by remember { mutableStateOf<Long?>(null) }
    var customEmojiText by remember { mutableStateOf("") }

    LaunchedEffect(Unit) {
        withContext(Dispatchers.IO) {
            val dir = File(context.filesDir, "swara_stickers").apply { mkdirs() }
            val loaded = dir.listFiles()?.sortedByDescending { it.lastModified() }?.mapNotNull { f ->
                runCatching { BitmapFactory.decodeFile(f.absolutePath)?.let { f to it } }.getOrNull()
            }.orEmpty()
            withContext(Dispatchers.Main) {
                savedUserStickers.clear()
                savedUserStickers.addAll(loaded)
            }
        }
    }

    var previewSize by remember { mutableStateOf(IntSize(1, 1)) }
    var isInteractingPreview by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    var showCloseConfirm by remember { mutableStateOf(false) }
    var showUnifiedShare by remember { mutableStateOf(false) }
    var sharePreviewBmp by remember { mutableStateOf<Bitmap?>(null) }

    BackHandler {
        if (showUnifiedShare) {
            showUnifiedShare = false
        } else if (photoBitmap != null || stickers.isNotEmpty()) {
            showCloseConfirm = true
        } else {
            onBack()
        }
    }

    LaunchedEffect(photoBitmap, cutoutData, subjectThreshold) {
        val bmp = photoBitmap
        val data = cutoutData
        if (bmp != null && data != null && data.hasSubject) {
            cutoutBitmap = SwaraSubjectCutout.buildCutoutBitmap(bmp, data, subjectThreshold)
        }
    }

    val photoPicker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri: Uri? ->
        if (uri != null) {
            scope.launch(Dispatchers.IO) {
                val bmp = runCatching {
                    context.contentResolver.openInputStream(uri)?.use { stream ->
                        val opts = BitmapFactory.Options().apply { inPreferredConfig = Bitmap.Config.ARGB_8888 }
                        val decoded = BitmapFactory.decodeStream(stream, null, opts)
                        if (decoded != null && (decoded.width > 1440 || decoded.height > 1440)) {
                            val ratio = minOf(1440f / decoded.width, 1440f / decoded.height)
                            Bitmap.createScaledBitmap(decoded, (decoded.width * ratio).toInt().coerceAtLeast(1), (decoded.height * ratio).toInt().coerceAtLeast(1), true)
                        } else decoded
                    }
                }.getOrNull()
                if (bmp != null) {
                    withContext(Dispatchers.Main) {
                        photoBitmap = bmp
                        cutoutData = null
                        cutoutBitmap = null
                        subjectScale = 1f
                        subjectOffsetX = 0f
                        subjectOffsetY = 0f
                        segmentProgress = 12
                    }
                    // Smooth progress ticker while offline ML Kit cuts out the subject
                    val ticker = launch(Dispatchers.Main) {
                        while (segmentProgress in 0..88) {
                            delay(90L)
                            segmentProgress = (segmentProgress + 9).coerceAtMost(90)
                        }
                    }
                    val data = SwaraSubjectCutout.analyzeSubject(bmp)
                    val fg = if (data != null && data.hasSubject) {
                        SwaraSubjectCutout.buildCutoutBitmap(bmp, data, subjectThreshold)
                    } else null
                    ticker.cancel()
                    withContext(Dispatchers.Main) {
                        cutoutData = data
                        cutoutBitmap = fg
                        segmentProgress = 100
                        delay(260L)
                        segmentProgress = -1
                    }
                }
            }
        }
    }

    val stickerImagePicker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri: Uri? ->
        if (uri != null) {
            scope.launch(Dispatchers.IO) {
                val bmp = runCatching {
                    context.contentResolver.openInputStream(uri)?.use { stream ->
                        val decoded = BitmapFactory.decodeStream(stream)
                        if (decoded != null && (decoded.width > 512 || decoded.height > 512)) {
                            val r = minOf(512f / decoded.width, 512f / decoded.height)
                            Bitmap.createScaledBitmap(decoded, (decoded.width * r).toInt().coerceAtLeast(1), (decoded.height * r).toInt().coerceAtLeast(1), true)
                        } else decoded
                    }
                }.getOrNull()
                if (bmp != null) {
                    val cutoutSticker = runCatching {
                        val seg = SwaraSubjectCutout.analyzeSubject(bmp)
                        if (seg != null && seg.hasSubject) {
                            SwaraSubjectCutout.buildCutoutBitmap(bmp, seg, 0.40f)
                        } else {
                            autoRemoveSolidBorderBg(bmp)
                        }
                    }.getOrNull() ?: bmp
                    val savedFile = runCatching {
                        val dir = File(context.filesDir, "swara_stickers").apply { mkdirs() }
                        val f = File(dir, "sticker_${System.currentTimeMillis()}.png")
                        FileOutputStream(f).use { cutoutSticker.compress(Bitmap.CompressFormat.PNG, 100, it) }
                        f
                    }.getOrNull()
                    withContext(Dispatchers.Main) {
                        if (savedFile != null) savedUserStickers.add(0, savedFile to cutoutSticker)
                        val id = System.nanoTime()
                        stickers.add(PosterStickerItem(id = id, customBitmap = cutoutSticker))
                        selectedStickerId = id
                    }
                }
            }
        }
    }

    suspend fun renderCurrentPng(highRes4k: Boolean = false): Bitmap = renderPosterBitmap(
        context = context,
        songs = songs.toList(),
        slots = cardSlots.toList(),
        stickers = stickers.toList(),
        photo = photoBitmap,
        cutout = if (subjectInFront) cutoutBitmap else null,
        photoScale = photoScale,
        photoOffsetX = photoOffsetX,
        photoOffsetY = photoOffsetY,
        photoRotation = photoRotation,
        photoMirrored = photoMirrored,
        subjectScale = if (enableManualSubject) subjectScale else 1f,
        subjectOffsetX = if (enableManualSubject) subjectOffsetX else 0f,
        subjectOffsetY = if (enableManualSubject) subjectOffsetY else 0f,
        colorFilter = colorFilter,
        bgDarken = bgDarken,
        sparkleEnabled = sparkleEnabled,
        sparkleIntensity = sparkleIntensity,
        cardGlow = cardGlow,
        glowColorInt = glowColorInt,
        cardScale = cardScale,
        cardStyle = cardStyle,
        cardCornerFrac = cardCornerFrac,
        cardThickness = cardThickness,
        aspect = posterAspect,
        highRes4k = highRes4k,
    )

    Box(modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState(), enabled = !isInteractingPreview)
                .navigationBarsPadding()
                .padding(horizontal = 18.dp, vertical = 10.dp),
        ) {
            // Top Bar (matches clean Swara style)
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.clickable {
                        if (photoBitmap != null || stickers.isNotEmpty()) showCloseConfirm = true else onBack()
                    },
                ) {
                    Icon(painterResource(R.drawable.arrow_back), contentDescription = "Kembali", tint = Color.White, modifier = Modifier.size(20.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Poster lagu", color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = 0.12f))
                            .clickable(enabled = !busy) {
                                showUnifiedShare = true
                                scope.launch { sharePreviewBmp = renderCurrentPng(highRes4k = false) }
                            }
                            .padding(horizontal = 14.dp, vertical = 8.dp),
                    ) {
                        Text("Bagikan", color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                    }
                    Box(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(Color.White)
                            .clickable(enabled = !busy) {
                                busy = true
                                scope.launch {
                                    val bmp = renderCurrentPng(highRes4k = false)
                                    val ok = savePosterToGallery(context, bmp)
                                    busy = false
                                    TopToaster.show(text = if (ok) "Poster tersimpan ke Galeri" else "Gagal menyimpan poster", iconRes = R.drawable.ic_mochy_mark)
                                }
                            }
                            .padding(horizontal = 16.dp, vertical = 8.dp),
                    ) {
                        Text(if (busy) "Menyimpan…" else "Simpan", color = Color.Black, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }

            if (showCloseConfirm) {
                Spacer(Modifier.height(10.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(Color(0xFF26161A))
                        .border(1.dp, Color(0xFFFCA5A5).copy(alpha = 0.35f), RoundedCornerShape(16.dp))
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                ) {
                    Text("Tutup editor poster?", color = Color.White, fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        PosterPillBtn("Lanjut Edit") { showCloseConfirm = false }
                        Box(
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(Color(0xFFEF4444))
                                .clickable { showCloseConfirm = false; onClose() }
                                .padding(horizontal = 12.dp, vertical = 8.dp),
                        ) {
                            Text("Tutup", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }

            Spacer(Modifier.height(10.dp))

            // Live Interactive Preview (supports 9:16, 16:9, 4:5, 1:1)
            val previewWidthFrac = when (posterAspect) {
                PosterAspectRatio.TIKTOK_9_16 -> 0.72f
                PosterAspectRatio.INSTAGRAM_4_5 -> 0.84f
                PosterAspectRatio.SQUARE_1_1 -> 0.88f
                PosterAspectRatio.YOUTUBE_16_9 -> 0.98f
            }
            Box(
                modifier = Modifier
                    .fillMaxWidth(previewWidthFrac)
                    .aspectRatio(posterAspect.ratio)
                    .align(Alignment.CenterHorizontally)
                    .clip(RoundedCornerShape(24.dp))
                    .background(Color(0xFF0A0A0E))
                    .border(1.dp, Color.White.copy(alpha = 0.14f), RoundedCornerShape(24.dp))
                    .onSizeChanged { previewSize = it },
            ) {
                // Layer 1: Background Photo
                if (photoBitmap != null) {
                    Image(
                        bitmap = photoBitmap!!.asImageBitmap(),
                        contentDescription = "Latar Poster",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .fillMaxSize()
                            .then(if (bgBlur > 0.05f) Modifier.blur((bgBlur * 16f).dp) else Modifier)
                            .graphicsLayer {
                                scaleX = photoScale * if (photoMirrored) -1f else 1f
                                scaleY = photoScale
                                translationX = photoOffsetX * previewSize.width * 0.35f
                                translationY = photoOffsetY * previewSize.height * 0.35f
                                rotationZ = photoRotation
                            },
                    )
                } else {
                    Box(Modifier.fillMaxSize().background(Brush.radialGradient(listOf(Color(glowColorInt).copy(alpha = 0.24f), Color(0xFF07070A)))))
                }

                // Color tint + darken scrim
                val tintColor = when (colorFilter) {
                    PosterColorFilter.ORIGINAL -> Color.Transparent
                    PosterColorFilter.WARM -> Color(0x28F59E0B)
                    PosterColorFilter.COOL -> Color(0x2838BDF8)
                    PosterColorFilter.NEON -> Color(0x2CA855F7)
                    PosterColorFilter.FILM -> Color(0x28A8A29E)
                }
                if (tintColor != Color.Transparent) {
                    Box(Modifier.fillMaxSize().background(tintColor))
                }
                Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = bgDarken)))

                // Layer 2: 100% WYSIWYG Tap-to-select, Drag, Edge-Resize (Lebar/Panjang/Ukuran) & 3D Tilt Song Cards
                val localDensity = LocalDensity.current
                val minDimPx = minOf(previewSize.width, previewSize.height).coerceAtLeast(1).toFloat()
                songs.forEachIndexed { idx, song ->
                    val slot = cardSlots.getOrElse(idx) { CardSlot(0.25f, 0.25f, 0f) }
                    val isSelectedCard = idx == selectedCardIdx && activeTab == PosterTab.CARD
                    val maxWPx = (previewSize.width * 0.90f).coerceAtLeast(80f)
                    val maxHPx = (previewSize.height * 0.90f).coerceAtLeast(110f)
                    val cWPx = (minDimPx * 0.40f * cardScale * slot.scale * slot.widthScale).coerceIn(60f, maxWPx)
                    val cHPx = (minDimPx * 0.40f * 1.62f * cardScale * slot.scale * slot.heightScale).coerceIn(110f, maxHPx)
                    val cWDp = with(localDensity) { cWPx.toDp() }
                    val cHDp = with(localDensity) { cHPx.toDp() }

                    Box(
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .size(width = cWDp, height = cHDp)
                            .graphicsLayer {
                                translationX = slot.xFrac * previewSize.width
                                translationY = slot.yFrac * previewSize.height
                                rotationZ = slot.rotDeg
                                rotationY = slot.tiltY
                                rotationX = slot.tiltX
                                cameraDistance = 14f * density
                            }
                            .clickable {
                                selectedCardIdx = idx
                                activeTab = PosterTab.CARD
                            }
                            .pointerInput(idx, previewSize) {
                                detectTransformGestures { _, pan, zoom, rotation ->
                                    selectedCardIdx = idx
                                    val w = previewSize.width.coerceAtLeast(1).toFloat()
                                    val h = previewSize.height.coerceAtLeast(1).toFloat()
                                    val cur = cardSlots.getOrElse(idx) { CardSlot(0.25f, 0.25f, 0f) }
                                    if (idx < cardSlots.size) {
                                        cardSlots[idx] = cur.copy(
                                            xFrac = (cur.xFrac + pan.x / w).coerceIn(-0.15f, 0.80f),
                                            yFrac = (cur.yFrac + pan.y / h).coerceIn(-0.08f, 0.82f),
                                            scale = (cur.scale * zoom).coerceIn(0.55f, 1.55f),
                                            rotDeg = (cur.rotDeg + rotation).coerceIn(-45f, 45f),
                                        )
                                    }
                                }
                            },
                    ) {
                        PosterMiniCardPreview(
                            song = song,
                            style = cardStyle,
                            glowColor = Color(glowColorInt),
                            glowStrength = cardGlow,
                            cornerFrac = cardCornerFrac,
                            thickness = cardThickness,
                            selectedOutline = isSelectedCard,
                            modifier = Modifier.fillMaxSize(),
                        )
                        if (isSelectedCard) {
                            // Right edge handle -> Resize Width (Lebar) directly on preview
                            Box(
                                modifier = Modifier
                                    .align(Alignment.CenterEnd)
                                    .size(width = 14.dp, height = 34.dp)
                                    .clip(CircleShape)
                                    .background(Color.White)
                                    .border(1.5.dp, Color.Black, CircleShape)
                                    .pointerInput(idx, previewSize) {
                                        detectDragGestures(
                                            onDragStart = { isInteractingPreview = true },
                                            onDragEnd = { isInteractingPreview = false },
                                            onDragCancel = { isInteractingPreview = false },
                                        ) { change, drag ->
                                            change.consume()
                                            val cur = cardSlots.getOrElse(idx) { return@detectDragGestures }
                                            val delta = drag.x / (minDimPx * 0.35f)
                                            cardSlots[idx] = cur.copy(widthScale = (cur.widthScale + delta).coerceIn(0.65f, 1.45f))
                                        }
                                    },
                            )
                            // Bottom edge handle -> Resize Height (Panjang) directly on preview
                            Box(
                                modifier = Modifier
                                    .align(Alignment.BottomCenter)
                                    .size(width = 34.dp, height = 14.dp)
                                    .clip(CircleShape)
                                    .background(Color.White)
                                    .border(1.5.dp, Color.Black, CircleShape)
                                    .pointerInput(idx, previewSize) {
                                        detectDragGestures(
                                            onDragStart = { isInteractingPreview = true },
                                            onDragEnd = { isInteractingPreview = false },
                                            onDragCancel = { isInteractingPreview = false },
                                        ) { change, drag ->
                                            change.consume()
                                            val cur = cardSlots.getOrElse(idx) { return@detectDragGestures }
                                            val delta = drag.y / (minDimPx * 0.45f)
                                            cardSlots[idx] = cur.copy(heightScale = (cur.heightScale + delta).coerceIn(0.65f, 1.45f))
                                        }
                                    },
                            )
                            // Bottom-right corner handle -> Uniform Scale directly on preview
                            Box(
                                modifier = Modifier
                                    .align(Alignment.BottomEnd)
                                    .size(18.dp)
                                    .clip(CircleShape)
                                    .background(Color(0xFF4ADE80))
                                    .border(1.5.dp, Color.White, CircleShape)
                                    .pointerInput(idx, previewSize) {
                                        detectDragGestures(
                                            onDragStart = { isInteractingPreview = true },
                                            onDragEnd = { isInteractingPreview = false },
                                            onDragCancel = { isInteractingPreview = false },
                                        ) { change, drag ->
                                            change.consume()
                                            val cur = cardSlots.getOrElse(idx) { return@detectDragGestures }
                                            val delta = (drag.x + drag.y) / (minDimPx * 0.65f)
                                            cardSlots[idx] = cur.copy(scale = (cur.scale + delta).coerceIn(0.55f, 1.55f))
                                        }
                                    },
                            )
                        }
                    }
                }

                // Layer 2.5: 4-Point Sparkle Glints
                if (sparkleEnabled && sparkleIntensity > 0.05f) {
                    ComposeCanvas(modifier = Modifier.fillMaxSize()) {
                        val cardW = size.width * 0.41f * cardScale
                        val cardH = cardW * 1.48f
                        cardSlots.take(songs.size).forEachIndexed { i, slot ->
                            val left = slot.xFrac * size.width
                            val top = slot.yFrac * size.height
                            val sx = if (i % 2 == 0) left + cardW * 0.90f else left + cardW * 0.12f
                            val sy = top + cardH * 0.06f
                            drawComposeSparkle(Offset(sx, sy), size.width * 0.09f * sparkleIntensity, sparkleIntensity)
                        }
                    }
                }

                // Layer 3: Foreground Person Cutout (LOCKED 1:1 with photo by default -> ZERO double-subject!)
                if (subjectInFront && cutoutBitmap != null) {
                    val sScale = if (enableManualSubject) subjectScale else 1f
                    val sOffX = if (enableManualSubject) subjectOffsetX else 0f
                    val sOffY = if (enableManualSubject) subjectOffsetY else 0f
                    Image(
                        bitmap = cutoutBitmap!!.asImageBitmap(),
                        contentDescription = "Subjek Depan",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .fillMaxSize()
                            .graphicsLayer {
                                val totalScale = photoScale * sScale
                                scaleX = totalScale * if (photoMirrored) -1f else 1f
                                scaleY = totalScale
                                translationX = (photoOffsetX + sOffX) * previewSize.width * 0.35f
                                translationY = (photoOffsetY + sOffY) * previewSize.height * 0.35f
                                rotationZ = photoRotation
                            },
                    )
                }

                // Layer 4: Draggable & Selectable Stickers
                stickers.forEachIndexed { sIdx, st ->
                    val isSel = st.id == selectedStickerId
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .graphicsLayer {
                                translationX = st.xFrac * previewSize.width
                                translationY = st.yFrac * previewSize.height
                                rotationZ = st.rotationDeg
                                scaleX = if (st.mirrored) -1f else 1f
                            }
                            .then(
                                if (isSel) Modifier.border(1.dp, Color.White.copy(alpha = 0.85f), RoundedCornerShape(6.dp))
                                else Modifier,
                            )
                            .pointerInput(st.id, previewSize) {
                                detectDragGestures(
                                    onDragStart = { selectedStickerId = st.id },
                                ) { change, dragAmount ->
                                    change.consume()
                                    val w = previewSize.width.coerceAtLeast(1).toFloat()
                                    val h = previewSize.height.coerceAtLeast(1).toFloat()
                                    val cur = stickers.getOrNull(sIdx) ?: return@detectDragGestures
                                    stickers[sIdx] = cur.copy(
                                        xFrac = (cur.xFrac + dragAmount.x / w).coerceIn(-0.05f, 0.88f),
                                        yFrac = (cur.yFrac + dragAmount.y / h).coerceIn(-0.05f, 0.88f),
                                    )
                                }
                            }
                            .clickable { selectedStickerId = st.id }
                            .padding(4.dp),
                    ) {
                        when {
                            st.customBitmap != null -> Image(
                                bitmap = st.customBitmap.asImageBitmap(),
                                contentDescription = "Stiker",
                                contentScale = ContentScale.Fit,
                                modifier = Modifier.size((56f * st.scale).dp),
                            )
                            st.drawableRes != null -> Image(
                                painter = painterResource(st.drawableRes),
                                contentDescription = "Stiker",
                                contentScale = ContentScale.Fit,
                                modifier = Modifier.size((62f * st.scale).dp),
                            )
                            st.isSparkleVector -> ComposeCanvas(modifier = Modifier.size((46f * st.scale).dp)) {
                                drawComposeSparkle(Offset(size.width / 2f, size.height / 2f), size.minDimension * 0.48f, 1f)
                            }
                            else -> Text(st.glyph.orEmpty(), fontSize = (30f * st.scale).sp, color = Color.White)
                        }
                    }
                }

                // Progress Pill ("Memotong latar… XX%") matching reference video
                if (segmentProgress in 0..100) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.TopCenter)
                            .padding(top = 10.dp)
                            .clip(CircleShape)
                            .background(Color(0xDD0B0C10))
                            .border(1.dp, Color.White.copy(alpha = 0.16f), CircleShape)
                            .padding(horizontal = 14.dp, vertical = 6.dp),
                    ) {
                        Text("Memotong latar… $segmentProgress%", color = Color.White, fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold)
                    }
                }

                // Quick On-Preview Card Controls (Gaya · Arah · Ukuran) when editing cards
                if (songs.isNotEmpty() && activeTab == PosterTab.CARD) {
                    val safeIdx = selectedCardIdx.coerceIn(0, songs.lastIndex)
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .align(Alignment.TopCenter)
                            .padding(top = 10.dp)
                            .clip(CircleShape)
                            .background(Color(0xD90A0B0F))
                            .border(1.dp, Color.White.copy(alpha = 0.18f), CircleShape)
                            .padding(horizontal = 10.dp, vertical = 5.dp),
                    ) {
                        Text(
                            text = cardStyle.label,
                            color = Color.White,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.clickable {
                                val list = CardVisualStyle.entries
                                cardStyle = list[(list.indexOf(cardStyle) + 1) % list.size]
                            }.padding(horizontal = 4.dp, vertical = 2.dp),
                        )
                        Text("·", color = Color.White.copy(alpha = 0.4f), fontSize = 10.sp)
                        Text(
                            text = "↺",
                            color = Color.White,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.clickable {
                                if (safeIdx < cardSlots.size) {
                                    val c = cardSlots[safeIdx]
                                    cardSlots[safeIdx] = c.copy(rotDeg = (c.rotDeg - 10f).coerceIn(-45f, 45f))
                                }
                            }.padding(horizontal = 4.dp),
                        )
                        Text(
                            text = "↻",
                            color = Color.White,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.clickable {
                                if (safeIdx < cardSlots.size) {
                                    val c = cardSlots[safeIdx]
                                    cardSlots[safeIdx] = c.copy(rotDeg = (c.rotDeg + 10f).coerceIn(-45f, 45f))
                                }
                            }.padding(horizontal = 4.dp),
                        )
                        Text("·", color = Color.White.copy(alpha = 0.4f), fontSize = 10.sp)
                        Text(
                            text = "−",
                            color = Color.White,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.clickable {
                                if (safeIdx < cardSlots.size) {
                                    val c = cardSlots[safeIdx]
                                    cardSlots[safeIdx] = c.copy(scale = (c.scale - 0.1f).coerceIn(0.60f, 1.55f))
                                }
                            }.padding(horizontal = 4.dp),
                        )
                        Text(
                            text = "+",
                            color = Color.White,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.clickable {
                                if (safeIdx < cardSlots.size) {
                                    val c = cardSlots[safeIdx]
                                    cardSlots[safeIdx] = c.copy(scale = (c.scale + 0.1f).coerceIn(0.60f, 1.55f))
                                }
                            }.padding(horizontal = 4.dp),
                        )
                    }
                }

                // Official Swara Icon + "Swara" Watermark
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                    modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 12.dp),
                ) {
                    Icon(painter = painterResource(R.drawable.ic_mochy_mark), contentDescription = "Swara", tint = Color.White.copy(alpha = 0.94f), modifier = Modifier.size(14.dp))
                    Text("Swara", color = Color.White.copy(alpha = 0.94f), fontSize = 11.5.sp, fontWeight = FontWeight.Bold)
                }
            }

            Spacer(Modifier.height(12.dp))

            // Quick Aspect Ratio + Acak Desain + Susun Ulang pill row (matches reference video)
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            ) {
                PosterAspectRatio.entries.forEach { ratio ->
                    val sel = ratio == posterAspect
                    Box(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(if (sel) Color.White else Color(0xFF18181E))
                            .border(1.dp, if (sel) Color.White else Color.White.copy(alpha = 0.14f), CircleShape)
                            .clickable { posterAspect = ratio }
                            .padding(horizontal = 12.dp, vertical = 7.dp),
                    ) {
                        Text(ratio.label, color = if (sel) Color.Black else Color.White, fontSize = 11.5.sp, fontWeight = FontWeight.Bold)
                    }
                }
                Box(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(Color(0xFF232432))
                        .border(1.dp, Color.White.copy(alpha = 0.20f), CircleShape)
                        .clickable {
                            val nextArr = CardArrangement.entries.random()
                            arrangement = nextArr
                            cardStyle = CardVisualStyle.entries.random()
                            glowColorInt = GlowPalette.random()
                            sparkleEnabled = true
                            cardSlots.clear()
                            cardSlots.addAll(cardSlotsFor(songs.size, nextArr))
                        }
                        .padding(horizontal = 12.dp, vertical = 7.dp),
                ) {
                    Text("✦ Acak desain", color = Color.White, fontSize = 11.5.sp, fontWeight = FontWeight.Bold)
                }
                Box(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(Color(0xFF18181E))
                        .border(1.dp, Color.White.copy(alpha = 0.14f), CircleShape)
                        .clickable {
                            cardSlots.clear()
                            cardSlots.addAll(cardSlotsFor(songs.size, arrangement))
                        }
                        .padding(horizontal = 12.dp, vertical = 7.dp),
                ) {
                    Text("↻ Susun ulang", color = Color.White, fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold)
                }
            }

            Spacer(Modifier.height(12.dp))

            // 6 Control Tabs (Foto · Kartu · Gaya kartu · Efek · Stiker · Lagu)
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            ) {
                PosterTab.entries.forEach { tab ->
                    val sel = tab == activeTab
                    Box(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(if (sel) Color.White else Color(0xFF18181E))
                            .clickable { activeTab = tab }
                            .padding(horizontal = 15.dp, vertical = 9.dp),
                    ) {
                        Text(tab.label, color = if (sel) Color.Black else Color.White, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }

            Spacer(Modifier.height(14.dp))

            when (activeTab) {
                PosterTab.PHOTO -> {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
                        PosterPillBtn(if (photoBitmap == null) "Pilih foto" else "Ganti foto") { photoPicker.launch("image/*") }
                        if (photoBitmap != null) {
                            PosterPillBtn(if (subjectInFront) "Subjek otomatis: ON" else "Subjek otomatis: OFF") { subjectInFront = !subjectInFront }
                            PosterPillBtn("Putar") { photoRotation = (photoRotation + 90f) % 360f }
                            PosterPillBtn("Cermin") { photoMirrored = !photoMirrored }
                            PosterPillBtn("Hapus foto") { photoBitmap = null; cutoutData = null; cutoutBitmap = null }
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    PosterSliderRow("Ukuran", photoScale, 0.5f..2.2f, "${(photoScale * 100).toInt()}%") { photoScale = it }
                    PosterSliderRow("Geser kiri-kanan", photoOffsetX, -1f..1f, "${(photoOffsetX * 100).toInt()}%") { photoOffsetX = it }
                    PosterSliderRow("Geser atas-bawah", photoOffsetY, -1f..1f, "${(photoOffsetY * 100).toInt()}%") { photoOffsetY = it }
                    if (photoBitmap != null && cutoutData?.hasSubject == true && subjectInFront) {
                        PosterSliderRow("Sensitivitas potong subjek", 1f - subjectThreshold, 0.25f..0.80f, "${((1f - subjectThreshold) * 100).toInt()}%") { v ->
                            subjectThreshold = (1f - v).coerceIn(0.20f, 0.75f)
                        }
                        Spacer(Modifier.height(4.dp))
                        PosterPillBtn(if (enableManualSubject) "Sesuaikan subjek manual: ON" else "Sesuaikan subjek manual (opsional)") {
                            enableManualSubject = !enableManualSubject
                            if (!enableManualSubject) { subjectScale = 1f; subjectOffsetX = 0f; subjectOffsetY = 0f }
                        }
                        if (enableManualSubject) {
                            Spacer(Modifier.height(8.dp))
                            PosterSliderRow("Ukuran subjek", subjectScale, 0.6f..1.6f, "${(subjectScale * 100).toInt()}%") { subjectScale = it }
                            PosterSliderRow("Geser subjek X", subjectOffsetX, -0.8f..0.8f, "${(subjectOffsetX * 100).toInt()}%") { subjectOffsetX = it }
                            PosterSliderRow("Geser subjek Y", subjectOffsetY, -0.8f..0.8f, "${(subjectOffsetY * 100).toInt()}%") { subjectOffsetY = it }
                        }
                    }
                }
                PosterTab.CARD -> {
                    Text("Susunan", color = Color.White.copy(alpha = 0.7f), fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
                        CardArrangement.entries.forEach { arr ->
                            val sel = arr == arrangement
                            Box(
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .background(if (sel) Color.White else Color(0xFF18181E))
                                    .clickable {
                                        arrangement = arr
                                        cardSlots.clear()
                                        cardSlots.addAll(cardSlotsFor(songs.size, arr))
                                    }
                                    .padding(horizontal = 14.dp, vertical = 8.dp),
                            ) {
                                Text(arr.label, color = if (sel) Color.Black else Color.White, fontSize = 12.5.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                    Spacer(Modifier.height(12.dp))
                    if (songs.isNotEmpty()) {
                        val safeIdx = selectedCardIdx.coerceIn(0, songs.lastIndex)
                        val activeSlot = cardSlots.getOrElse(safeIdx) { CardSlot(0.25f, 0.25f, 0f) }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text(
                                "Atur kartu #${safeIdx + 1}: ${songs[safeIdx].title}",
                                color = Color.White,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f),
                            )
                            Spacer(Modifier.width(8.dp))
                            PosterPillBtn("Samakan semua") {
                                for (i in cardSlots.indices) {
                                    cardSlots[i] = cardSlots[i].copy(
                                        scale = activeSlot.scale,
                                        widthScale = activeSlot.widthScale,
                                        heightScale = activeSlot.heightScale,
                                        tiltY = activeSlot.tiltY,
                                        tiltX = activeSlot.tiltX,
                                    )
                                }
                            }
                        }
                        Spacer(Modifier.height(6.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
                            songs.forEachIndexed { idx, s ->
                                val sel = idx == safeIdx
                                Box(
                                    modifier = Modifier
                                        .clip(CircleShape)
                                        .background(if (sel) Color.White else Color(0xFF18181E))
                                        .clickable { selectedCardIdx = idx }
                                        .padding(horizontal = 11.dp, vertical = 6.dp),
                                ) {
                                    Text("${idx + 1}. ${s.title.take(12)}", color = if (sel) Color.Black else Color.White, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                                }
                            }
                        }
                        Spacer(Modifier.height(8.dp))
                        PosterSliderRow("Ukuran kartu #${safeIdx + 1}", activeSlot.scale, 0.55f..1.55f, "${(activeSlot.scale * 100).toInt()}%") { v ->
                            if (safeIdx < cardSlots.size) cardSlots[safeIdx] = cardSlots[safeIdx].copy(scale = v)
                        }
                        PosterSliderRow("Lebar kartu #${safeIdx + 1}", activeSlot.widthScale, 0.65f..1.45f, "${(activeSlot.widthScale * 100).toInt()}%") { v ->
                            if (safeIdx < cardSlots.size) cardSlots[safeIdx] = cardSlots[safeIdx].copy(widthScale = v)
                        }
                        PosterSliderRow("Panjang kartu #${safeIdx + 1}", activeSlot.heightScale, 0.65f..1.45f, "${(activeSlot.heightScale * 100).toInt()}%") { v ->
                            if (safeIdx < cardSlots.size) cardSlots[safeIdx] = cardSlots[safeIdx].copy(heightScale = v)
                        }
                        PosterSliderRow("Putar kartu #${safeIdx + 1}", activeSlot.rotDeg, -45f..45f, "${activeSlot.rotDeg.toInt()}°") { v ->
                            if (safeIdx < cardSlots.size) cardSlots[safeIdx] = cardSlots[safeIdx].copy(rotDeg = v)
                        }
                        PosterSliderRow("Hadap kiri-kanan (3D) #${safeIdx + 1}", activeSlot.tiltY, -40f..40f, "${activeSlot.tiltY.toInt()}°") { v ->
                            if (safeIdx < cardSlots.size) cardSlots[safeIdx] = cardSlots[safeIdx].copy(tiltY = v)
                        }
                        PosterSliderRow("Kedalaman atas-bawah (3D) #${safeIdx + 1}", activeSlot.tiltX, -30f..30f, "${activeSlot.tiltX.toInt()}°") { v ->
                            if (safeIdx < cardSlots.size) cardSlots[safeIdx] = cardSlots[safeIdx].copy(tiltX = v)
                        }
                    }
                    PosterSliderRow("Cahaya kartu", cardGlow, 0f..1f, "${(cardGlow * 100).toInt()}%") { cardGlow = it }
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        GlowPalette.forEach { argb ->
                            val picked = argb == glowColorInt
                            Box(
                                modifier = Modifier
                                    .size(28.dp)
                                    .clip(CircleShape)
                                    .background(Color(argb))
                                    .border(if (picked) 2.5.dp else 1.dp, if (picked) Color.White else Color.White.copy(alpha = 0.25f), CircleShape)
                                    .clickable { glowColorInt = argb },
                            )
                        }
                    }
                }
                PosterTab.STYLE -> {
                    Text("Kaca", color = Color.White.copy(alpha = 0.7f), fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
                        CardVisualStyle.entries.forEach { st ->
                            val sel = st == cardStyle
                            Box(
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .background(if (sel) Color.White else Color(0xFF18181E))
                                    .clickable { cardStyle = st }
                                    .padding(horizontal = 14.dp, vertical = 9.dp),
                            ) {
                                Text(st.label, color = if (sel) Color.Black else Color.White, fontSize = 12.5.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    PosterSliderRow("Ketebalan tepi", cardThickness, 0.1f..1.0f, "${(cardThickness * 100).toInt()}%") { cardThickness = it }
                    PosterSliderRow("Sudut membulat", cardCornerFrac, 0.15f..1.0f, "${(cardCornerFrac * 100).toInt()}%") { cardCornerFrac = it }
                }
                PosterTab.EFFECT -> {
                    Text("Gaya cepat", color = Color.White.copy(alpha = 0.7f), fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                    Spacer(Modifier.height(6.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
                        PosterPillBtn("✦ Cerah") { colorFilter = PosterColorFilter.ORIGINAL; bgDarken = 0.08f; bgBlur = 0f; sparkleEnabled = true; sparkleIntensity = 1.0f }
                        PosterPillBtn("🎬 Sinema") { colorFilter = PosterColorFilter.COOL; bgDarken = 0.28f; bgBlur = 0.12f; sparkleEnabled = true; sparkleIntensity = 0.75f }
                        PosterPillBtn("🎞️ Film lawas") { colorFilter = PosterColorFilter.FILM; bgDarken = 0.22f; bgBlur = 0.05f; sparkleEnabled = false }
                    }
                    Spacer(Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
                        PosterColorFilter.entries.forEach { cf ->
                            val sel = cf == colorFilter
                            Box(
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .background(if (sel) Color.White else Color(0xFF18181E))
                                    .clickable { colorFilter = cf }
                                    .padding(horizontal = 14.dp, vertical = 8.dp),
                            ) {
                                Text(cf.label, color = if (sel) Color.Black else Color.White, fontSize = 12.5.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    PosterPillBtn(if (sparkleEnabled) "✦ Kilau bintang: ON" else "✦ Kilau bintang: OFF") { sparkleEnabled = !sparkleEnabled }
                    Spacer(Modifier.height(8.dp))
                    if (sparkleEnabled) {
                        PosterSliderRow("Kilau", sparkleIntensity, 0.15f..1.4f, "${(sparkleIntensity * 100).toInt()}%") { sparkleIntensity = it }
                    }
                    PosterSliderRow("Gelap latar", bgDarken, 0f..0.85f, "${(bgDarken * 100).toInt()}%") { bgDarken = it }
                    PosterSliderRow("Kabur latar", bgBlur, 0f..1f, "${(bgBlur * 100).toInt()}%") { bgBlur = it }
                }
                PosterTab.STICKER -> {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(Color.White)
                                .clickable { stickerImagePicker.launch("image/*") }
                                .padding(horizontal = 14.dp, vertical = 9.dp),
                        ) {
                            Text("+ Tambah stiker", color = Color.Black, fontSize = 12.5.sp, fontWeight = FontWeight.Bold)
                        }
                        Text("${stickers.size} dari 30", color = Color.White.copy(alpha = 0.55f), fontSize = 12.sp)
                    }
                    Spacer(Modifier.height(10.dp))
                    // 5 Stiker PNG Transparan Baru (Pita, Bibir, Hati, Pesawat, Where to next?)
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    ) {
                        BuiltinStickerKind.entries.forEach { bk ->
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(16.dp))
                                    .background(Color(0xFF18181E))
                                    .border(1.dp, Color.White.copy(alpha = 0.12f), RoundedCornerShape(16.dp))
                                    .clickable {
                                        if (stickers.size < 30) {
                                            val id = System.nanoTime()
                                            stickers.add(PosterStickerItem(id = id, drawableRes = bk.resId))
                                            selectedStickerId = id
                                        }
                                    }
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                            ) {
                                Image(
                                    painter = painterResource(bk.resId),
                                    contentDescription = bk.label,
                                    contentScale = ContentScale.Fit,
                                    modifier = Modifier.size(38.dp),
                                )
                                Spacer(Modifier.height(4.dp))
                                Text(bk.label, color = Color.White.copy(alpha = 0.82f), fontSize = 10.5.sp)
                            }
                        }
                    }
                    if (savedUserStickers.isNotEmpty()) {
                        Spacer(Modifier.height(10.dp))
                        Text("Stiker saya (tersimpan permanen)", color = Color.White.copy(alpha = 0.7f), fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold)
                        Spacer(Modifier.height(6.dp))
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        ) {
                            savedUserStickers.forEach { (file, bmp) ->
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(14.dp))
                                        .background(Color(0xFF18181E))
                                        .border(1.dp, Color.White.copy(alpha = 0.14f), RoundedCornerShape(14.dp))
                                        .clickable {
                                            if (stickers.size < 30) {
                                                val id = System.nanoTime()
                                                stickers.add(PosterStickerItem(id = id, customBitmap = bmp))
                                                selectedStickerId = id
                                            }
                                        }
                                        .padding(8.dp),
                                ) {
                                    Image(
                                        bitmap = bmp.asImageBitmap(),
                                        contentDescription = file.name,
                                        contentScale = ContentScale.Fit,
                                        modifier = Modifier.size(40.dp),
                                    )
                                }
                            }
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = customEmojiText,
                            onValueChange = { if (it.length <= 4) customEmojiText = it },
                            placeholder = { Text("Impor emoji kustom…", color = Color.White.copy(alpha = 0.45f), fontSize = 13.sp) },
                            singleLine = true,
                            modifier = Modifier.weight(1f),
                        )
                        PosterPillBtn("Tambah") {
                            val clean = customEmojiText.trim()
                            if (clean.isNotEmpty() && stickers.size < 30) {
                                val id = System.nanoTime()
                                stickers.add(PosterStickerItem(id = id, glyph = clean))
                                selectedStickerId = id
                                customEmojiText = ""
                            }
                        }
                    }
                    val selIdx = stickers.indexOfFirst { it.id == selectedStickerId }
                    if (selIdx >= 0) {
                        val cur = stickers[selIdx]
                        Spacer(Modifier.height(10.dp))
                        PosterSliderRow("Ukuran stiker", cur.scale, 0.5f..2.4f, "${(cur.scale * 100).toInt()}%") { v ->
                            stickers[selIdx] = stickers[selIdx].copy(scale = v)
                        }
                        PosterSliderRow("Putar stiker", cur.rotationDeg, -180f..180f, "${cur.rotationDeg.toInt()}°") { v ->
                            stickers[selIdx] = stickers[selIdx].copy(rotationDeg = v)
                        }
                        Spacer(Modifier.height(6.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            PosterPillBtn("Cermin") { stickers[selIdx] = stickers[selIdx].copy(mirrored = !cur.mirrored) }
                            PosterPillBtn("Gandakan") {
                                if (stickers.size < 30) {
                                    val copyId = System.nanoTime()
                                    stickers.add(cur.copy(id = copyId, xFrac = (cur.xFrac + 0.06f).coerceAtMost(0.85f)))
                                    selectedStickerId = copyId
                                }
                            }
                            PosterPillBtn("Hapus") {
                                stickers.removeAt(selIdx)
                                selectedStickerId = null
                            }
                        }
                    }
                }
                PosterTab.SONGS -> {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        songs.forEachIndexed { idx, song ->
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(Color(0xFF15161D))
                                    .padding(horizontal = 10.dp, vertical = 8.dp),
                            ) {
                                AsyncImage(
                                    model = song.thumbnailUrl,
                                    contentDescription = song.title,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.size(38.dp).clip(RoundedCornerShape(8.dp)),
                                )
                                Spacer(Modifier.width(10.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(song.title, color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text(song.artist, color = Color.White.copy(alpha = 0.6f), fontSize = 11.5.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                                if (idx > 0) {
                                    PosterPillBtn("↑") {
                                        val tmp = songs[idx - 1]; songs[idx - 1] = songs[idx]; songs[idx] = tmp
                                    }
                                    Spacer(Modifier.width(4.dp))
                                }
                                if (idx < songs.lastIndex) {
                                    PosterPillBtn("↓") {
                                        val tmp = songs[idx + 1]; songs[idx + 1] = songs[idx]; songs[idx] = tmp
                                    }
                                    Spacer(Modifier.width(4.dp))
                                }
                                if (songs.size > 1) {
                                    PosterPillBtn("✕") {
                                        songs.removeAt(idx)
                                        if (idx < cardSlots.size) cardSlots.removeAt(idx)
                                    }
                                }
                            }
                        }
                    }
                }
            }

            Spacer(Modifier.height(14.dp))
        }

        // Unified Lyric-Share style "Bagikan ke" Sheet
        if (showUnifiedShare) {
            SwaraUnifiedShareDialog(
                previewBitmap = sharePreviewBmp,
                busy = busy,
                showVideoOption = true,
                onShareTo = { targetPkgs, highRes4k, asVideo ->
                    scope.launch {
                        busy = true
                        if (asVideo) {
                            val artBitmaps = withContext(Dispatchers.IO) {
                                songs.map { s -> s.thumbnailUrl?.let { u -> runCatching { BitmapFactory.decodeStream(URL(u).openStream()) }.getOrNull() } }
                            }
                            val markBmp = SwaraShareHelper.loadSwaraMarkBitmap(context, 36)
                            val slotsSnap = cardSlots.toList()
                            val stSnap = stickers.toList()
                            val mp4 = SwaraPosterVideoExporter.exportAnimatedMp4(context) { canvas, w, h, p ->
                                drawPosterOnCanvas(
                                    canvas = canvas, w = w, h = h, songs = songs.toList(), artBitmaps = artBitmaps,
                                    slots = slotsSnap, stickers = stSnap, photo = photoBitmap,
                                    cutout = if (subjectInFront) cutoutBitmap else null,
                                    photoScale = photoScale, photoOffsetX = photoOffsetX, photoOffsetY = photoOffsetY,
                                    photoRotation = photoRotation, photoMirrored = photoMirrored,
                                    subjectScale = if (enableManualSubject) subjectScale else 1f,
                                    subjectOffsetX = if (enableManualSubject) subjectOffsetX else 0f,
                                    subjectOffsetY = if (enableManualSubject) subjectOffsetY else 0f,
                                    colorFilter = colorFilter, bgDarken = bgDarken,
                                    sparkleEnabled = sparkleEnabled, sparkleIntensity = sparkleIntensity,
                                    cardGlow = cardGlow, glowColorInt = glowColorInt, cardScale = cardScale,
                                    cardStyle = cardStyle, cardCornerFrac = cardCornerFrac, cardThickness = cardThickness,
                                    markBitmap = markBmp, animPhase01 = p,
                                )
                            }
                            busy = false
                            if (mp4 != null) SwaraShareHelper.shareFile(context, mp4, "video/mp4", "Bagikan Video Poster Swara", targetPkgs)
                            else TopToaster.show(text = "Gagal mengekspor video MP4", iconRes = R.drawable.ic_mochy_mark)
                        } else {
                            val bmp = renderCurrentPng(highRes4k = highRes4k)
                            val file = writeTempPng(context, bmp)
                            busy = false
                            if (file != null) SwaraShareHelper.shareFile(context, file, "image/png", "Bagikan Poster Swara", targetPkgs)
                        }
                    }
                },
                onSaveGallery = { highRes4k ->
                    scope.launch {
                        busy = true
                        val bmp = renderCurrentPng(highRes4k = highRes4k)
                        val ok = savePosterToGallery(context, bmp)
                        busy = false
                        TopToaster.show(text = if (ok) "Poster tersimpan ke Galeri" else "Gagal menyimpan poster", iconRes = R.drawable.ic_mochy_mark)
                    }
                },
                onDismiss = { showUnifiedShare = false },
            )
        }
    }
}

private fun DrawScope.drawComposeSparkle(center: Offset, radius: Float, alpha: Float) {
    val clamped = alpha.coerceIn(0f, 1f)
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(Color.White.copy(alpha = 0.85f * clamped), Color.White.copy(alpha = 0.18f * clamped), Color.Transparent),
            center = center,
            radius = radius * 0.72f,
        ),
        radius = radius * 0.72f,
        center = center,
    )
    val inner = radius * 0.030f
    val path = ComposePath().apply {
        moveTo(center.x, center.y - radius)
        lineTo(center.x + inner, center.y - inner)
        lineTo(center.x + radius, center.y)
        lineTo(center.x + inner, center.y + inner)
        lineTo(center.x, center.y + radius)
        lineTo(center.x - inner, center.y + inner)
        lineTo(center.x - radius, center.y)
        lineTo(center.x - inner, center.y - inner)
        close()
    }
    drawPath(path, color = Color.White.copy(alpha = 0.96f * clamped))
    val diag = radius * 0.44f
    val dIn = radius * 0.022f
    val dPath = ComposePath().apply {
        moveTo(center.x - diag, center.y - diag)
        lineTo(center.x + dIn, center.y - dIn)
        lineTo(center.x + diag, center.y + diag)
        lineTo(center.x - dIn, center.y + dIn)
        close()
        moveTo(center.x + diag, center.y - diag)
        lineTo(center.x + dIn, center.y + dIn)
        lineTo(center.x - diag, center.y + diag)
        lineTo(center.x - dIn, center.y - dIn)
        close()
    }
    drawPath(dPath, color = Color.White.copy(alpha = 0.55f * clamped))
    drawCircle(color = Color.White.copy(alpha = clamped), radius = radius * 0.09f, center = center)
}

@Composable
private fun PosterPillBtn(label: String, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .clip(CircleShape)
            .background(Color(0xFF1D1D24))
            .clickable(onClick = onClick)
            .padding(horizontal = 13.dp, vertical = 8.dp),
    ) {
        Text(label, color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
private fun PosterSliderRow(
    label: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    display: String,
    onChange: (Float) -> Unit,
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(label, color = Color.White.copy(alpha = 0.8f), fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
            Text(display, color = Color.White.copy(alpha = 0.6f), fontSize = 12.sp)
        }
        Slider(
            value = value,
            onValueChange = onChange,
            valueRange = range,
            colors = SliderDefaults.colors(thumbColor = Color.White, activeTrackColor = Color.White, inactiveTrackColor = Color.White.copy(alpha = 0.2f)),
        )
    }
}

@Composable
private fun PosterMiniCardPreview(
    song: PosterSongItem,
    style: CardVisualStyle,
    glowColor: Color,
    glowStrength: Float,
    cornerFrac: Float,
    thickness: Float,
    selectedOutline: Boolean = false,
    modifier: Modifier = Modifier,
) {
    val bg = when (style) {
        CardVisualStyle.SMOKED -> Color(0xA61E222D)
        CardVisualStyle.CLEAR -> Color(0x52202430)
        CardVisualStyle.FROSTED -> Color(0xCCECEEF4)
        CardVisualStyle.DARK -> Color(0xEE08080C)
    }
    val fg = if (style == CardVisualStyle.FROSTED) Color.Black else Color.White
    val cornerDp = (8f + cornerFrac * 14f).dp
    val borderBrush = Brush.linearGradient(
        listOf(
            glowColor.copy(alpha = 0.65f + glowStrength * 0.3f),
            glowColor.copy(alpha = 0.16f),
            glowColor.copy(alpha = 0.50f),
        ),
    )
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(cornerDp))
            .background(bg)
            .border((0.8f + thickness * 1.4f).dp, borderBrush, RoundedCornerShape(cornerDp))
            .then(if (selectedOutline) Modifier.border(2.dp, Color.White, RoundedCornerShape(cornerDp)) else Modifier)
            .padding(horizontal = 8.dp, vertical = 7.dp),
    ) {
        AsyncImage(
            model = song.thumbnailUrl,
            contentDescription = song.title,
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f, fill = true)
                .clip(RoundedCornerShape(11.dp))
                .background(Color(0xFF22222A)),
        )
        Spacer(Modifier.height(6.dp))
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                    Icon(
                        painter = painterResource(R.drawable.ic_mochy_mark),
                        contentDescription = "Swara",
                        tint = fg.copy(alpha = 0.65f),
                        modifier = Modifier.size(7.5.dp),
                    )
                    Text("Swara", color = fg.copy(alpha = 0.65f), fontSize = 6.2.sp, fontWeight = FontWeight.SemiBold)
                }
                Text(song.title, color = fg, fontSize = 9.2.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(song.artist, color = fg.copy(alpha = 0.72f), fontSize = 7.0.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            Text("♡", color = fg.copy(alpha = 0.85f), fontSize = 11.sp, fontWeight = FontWeight.Normal)
        }
        Spacer(Modifier.height(5.dp))
        Box(contentAlignment = Alignment.CenterStart, modifier = Modifier.fillMaxWidth()) {
            Box(Modifier.fillMaxWidth().height(2.4.dp).clip(CircleShape).background(fg.copy(alpha = 0.25f))) {
                Box(Modifier.fillMaxWidth(0.56f).height(2.4.dp).background(fg))
            }
            Box(Modifier.fillMaxWidth(0.56f), contentAlignment = Alignment.CenterEnd) {
                Box(Modifier.size(5.dp).clip(CircleShape).background(fg))
            }
        }
        Row(modifier = Modifier.fillMaxWidth().padding(top = 2.dp), horizontalArrangement = Arrangement.SpaceBetween) {
            Text("1:53", color = fg.copy(alpha = 0.60f), fontSize = 5.8.sp)
            Text("-1:20", color = fg.copy(alpha = 0.60f), fontSize = 5.8.sp)
        }
        Spacer(Modifier.height(4.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(painter = painterResource(R.drawable.skip_previous), contentDescription = null, tint = fg, modifier = Modifier.size(13.dp))
            Icon(painter = painterResource(R.drawable.pause), contentDescription = null, tint = fg, modifier = Modifier.size(16.dp))
            Icon(painter = painterResource(R.drawable.skip_next), contentDescription = null, tint = fg, modifier = Modifier.size(13.dp))
        }
        Spacer(Modifier.height(5.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Icon(painter = painterResource(R.drawable.volume_up), contentDescription = null, tint = fg.copy(alpha = 0.65f), modifier = Modifier.size(7.dp))
            Box(Modifier.weight(1f).height(2.dp).clip(CircleShape).background(fg.copy(alpha = 0.25f))) {
                Box(Modifier.fillMaxWidth(0.76f).height(2.dp).background(fg.copy(alpha = 0.9f)))
            }
            Icon(painter = painterResource(R.drawable.volume_up), contentDescription = null, tint = fg.copy(alpha = 0.85f), modifier = Modifier.size(8.5.dp))
        }
    }
}

private fun cardSlotsFor(count: Int, arrangement: CardArrangement): List<CardSlot> = when (arrangement) {
    CardArrangement.STACK -> List(count.coerceAtLeast(1)) { i -> CardSlot(0.24f + i * 0.03f, 0.16f + i * 0.08f, -4f + i * 2.5f, 1.0f, if (i % 2 == 0) 10f else -10f) }
    CardArrangement.ROW -> List(count.coerceAtLeast(1)) { i -> CardSlot(0.05f + i * 0.22f, 0.28f, -3f + (i % 2) * 6f, 0.92f, 8f) }
    CardArrangement.COLUMN -> List(count.coerceAtLeast(1)) { i -> CardSlot(0.28f, 0.08f + i * 0.16f, if (i % 2 == 0) -2f else 2f, 0.94f, if (i % 2 == 0) 10f else -10f) }
    CardArrangement.COLLAGE -> List(count.coerceAtLeast(1)) { i ->
        val col = i % 2
        val row = i / 2
        CardSlot(0.06f + col * 0.46f, 0.08f + row * 0.27f, if (col == 0) -6f else 6f, 0.95f, if (col == 0) 14f else -14f)
    }
    CardArrangement.HERO -> List(count.coerceAtLeast(1)) { i ->
        if (i == 0) CardSlot(0.18f, 0.12f, -3f, 1.25f, 8f)
        else CardSlot(0.05f + ((i - 1) * 0.26f).coerceAtMost(0.56f), 0.56f, -5f + i * 4f, 0.78f, if (i % 2 == 0) -12f else 12f)
    }
    CardArrangement.ORBIT -> when (count) {
        1 -> listOf(CardSlot(0.10f, 0.16f, -5f, 1.08f, 12f))
        2 -> listOf(CardSlot(0.06f, 0.12f, -5f, 1.0f, 14f), CardSlot(0.51f, 0.34f, 4f, 1.0f, -14f))
        3 -> listOf(CardSlot(0.05f, 0.09f, -5f, 1.0f, 14f), CardSlot(0.52f, 0.18f, 4f, 0.96f, -14f), CardSlot(0.24f, 0.50f, -2f, 0.96f, 10f))
        4 -> listOf(CardSlot(0.06f, 0.09f, -4f, 0.96f, 14f), CardSlot(0.52f, 0.10f, 4f, 0.96f, -14f), CardSlot(0.05f, 0.50f, 3f, 0.94f, 12f), CardSlot(0.52f, 0.50f, -4f, 0.94f, -12f))
        else -> listOf(CardSlot(0.04f, 0.06f, -5f, 0.94f, 14f), CardSlot(0.53f, 0.09f, 4f, 0.94f, -14f), CardSlot(0.27f, 0.30f, -2f, 0.98f, 8f), CardSlot(0.05f, 0.56f, 3f, 0.92f, 12f), CardSlot(0.52f, 0.58f, -4f, 0.92f, -12f))
    }
}

private fun drawTransformedBitmap(
    canvas: Canvas,
    bmp: Bitmap,
    w: Int,
    h: Int,
    photoScale: Float,
    photoOffsetX: Float,
    photoOffsetY: Float,
    photoRotation: Float,
    photoMirrored: Boolean,
    paint: Paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG),
) {
    val m = Matrix()
    val baseScale = maxOf(w.toFloat() / bmp.width, h.toFloat() / bmp.height) * photoScale
    m.postTranslate(-bmp.width / 2f, -bmp.height / 2f)
    m.postScale(if (photoMirrored) -baseScale else baseScale, baseScale)
    m.postRotate(photoRotation)
    m.postTranslate(w / 2f + photoOffsetX * w * 0.35f, h / 2f + photoOffsetY * h * 0.35f)
    canvas.drawBitmap(bmp, m, paint)
}

private fun drawCanvasSparkle(canvas: Canvas, cx: Float, cy: Float, radius: Float, alpha: Float) {
    val a = (alpha.coerceIn(0f, 1f) * 255).toInt()
    val haloPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        shader = RadialGradient(
            cx, cy, radius * 0.72f,
            intArrayOf(
                android.graphics.Color.argb((a * 0.85f).toInt(), 255, 255, 255),
                android.graphics.Color.argb((a * 0.22f).toInt(), 255, 255, 255),
                android.graphics.Color.TRANSPARENT,
            ),
            floatArrayOf(0f, 0.45f, 1f),
            Shader.TileMode.CLAMP,
        )
    }
    canvas.drawCircle(cx, cy, radius * 0.72f, haloPaint)

    val inner = radius * 0.030f
    val path = Path().apply {
        moveTo(cx, cy - radius)
        lineTo(cx + inner, cy - inner)
        lineTo(cx + radius, cy)
        lineTo(cx + inner, cy + inner)
        lineTo(cx, cy + radius)
        lineTo(cx - inner, cy + inner)
        lineTo(cx - radius, cy)
        lineTo(cx - inner, cy - inner)
        close()
    }
    canvas.drawPath(path, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = android.graphics.Color.argb(a, 255, 255, 255) })
    val diag = radius * 0.44f
    val dIn = radius * 0.022f
    val dPath = Path().apply {
        moveTo(cx - diag, cy - diag)
        lineTo(cx + dIn, cy - dIn)
        lineTo(cx + diag, cy + diag)
        lineTo(cx - dIn, cy + dIn)
        close()
        moveTo(cx + diag, cy - diag)
        lineTo(cx + dIn, cy + dIn)
        lineTo(cx - diag, cy + diag)
        lineTo(cx - dIn, cy - dIn)
        close()
    }
    canvas.drawPath(dPath, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = android.graphics.Color.argb((a * 0.55f).toInt(), 255, 255, 255) })
    canvas.drawCircle(cx, cy, radius * 0.09f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = android.graphics.Color.argb(a, 255, 255, 255) })
}

private fun drawPosterOnCanvas(
    canvas: Canvas,
    w: Int,
    h: Int,
    songs: List<PosterSongItem>,
    artBitmaps: List<Bitmap?>,
    slots: List<CardSlot>,
    stickers: List<PosterStickerItem>,
    photo: Bitmap?,
    cutout: Bitmap?,
    photoScale: Float,
    photoOffsetX: Float,
    photoOffsetY: Float,
    photoRotation: Float,
    photoMirrored: Boolean,
    subjectScale: Float,
    subjectOffsetX: Float,
    subjectOffsetY: Float,
    colorFilter: PosterColorFilter,
    bgDarken: Float,
    sparkleEnabled: Boolean,
    sparkleIntensity: Float,
    cardGlow: Float,
    glowColorInt: Int,
    cardScale: Float,
    cardStyle: CardVisualStyle,
    cardCornerFrac: Float,
    cardThickness: Float,
    markBitmap: Bitmap?,
    animPhase01: Float = 0f,
) {
    val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        shader = LinearGradient(0f, 0f, w.toFloat(), h.toFloat(), 0xFF14141C.toInt(), 0xFF060609.toInt(), Shader.TileMode.CLAMP)
    }
    canvas.drawRect(0f, 0f, w.toFloat(), h.toFloat(), bgPaint)

    if (photo != null) {
        val pPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
        if (colorFilter == PosterColorFilter.FILM) {
            val cm = ColorMatrix().apply { setSaturation(0.75f) }
            pPaint.colorFilter = ColorMatrixColorFilter(cm)
        }
        drawTransformedBitmap(canvas, photo, w, h, photoScale, photoOffsetX, photoOffsetY, photoRotation, photoMirrored, pPaint)
    }
    val tintArgb = when (colorFilter) {
        PosterColorFilter.ORIGINAL -> 0
        PosterColorFilter.WARM -> 0x26F59E0B
        PosterColorFilter.COOL -> 0x2638BDF8
        PosterColorFilter.NEON -> 0x2AA855F7
        PosterColorFilter.FILM -> 0x24A8A29E
    }
    if (tintArgb != 0) canvas.drawColor(tintArgb)
    canvas.drawColor(android.graphics.Color.argb((bgDarken * 255f).toInt().coerceIn(0, 255), 0, 0, 0))

    val minDim = minOf(w, h).toFloat()
    val cardW = minDim * 0.40f * cardScale
    val cardH = cardW * 1.62f
    val pad = cardW * 0.072f
    val bgCol = when (cardStyle) {
        CardVisualStyle.SMOKED -> 0xB41E222D.toInt()
        CardVisualStyle.CLEAR -> 0x66202430.toInt()
        CardVisualStyle.FROSTED -> 0xD8ECEEF4.toInt()
        CardVisualStyle.DARK -> 0xF208080C.toInt()
    }
    val fgCol = if (cardStyle == CardVisualStyle.FROSTED) 0xFF09090B.toInt() else 0xFFFFFFFF.toInt()
    val subCol = if (cardStyle == CardVisualStyle.FROSTED) 0xAA09090B.toInt() else 0xBBFFFFFF.toInt()
    val angle = animPhase01 * 2.0 * PI

    songs.forEachIndexed { idx, song ->
        val slot = slots.getOrElse(idx) { CardSlot(0.25f, 0.25f, 0f) }
        val cScale = slot.scale.coerceIn(0.55f, 1.55f)
        val wScale = slot.widthScale.coerceIn(0.65f, 1.45f)
        val hScale = slot.heightScale.coerceIn(0.65f, 1.45f)
        val cW = cardW * cScale * wScale
        val cH = cardH * cScale * hScale
        val floatDy = if (animPhase01 > 0f) (sin(angle + idx * 1.2) * h * 0.012).toFloat() else 0f
        val floatRot = if (animPhase01 > 0f) (sin(angle + idx * 0.9) * 1.4).toFloat() else 0f
        val cx = slot.xFrac * w + cW / 2f
        val cy = slot.yFrac * h + cH / 2f + floatDy
        val artBmp = artBitmaps.getOrNull(idx)

        // Apply exact 3D perspective matching Compose graphicsLayer (rotationX, rotationY, rotationZ)
        val cam = Camera()
        val camMatrix = Matrix()
        cam.save()
        cam.setLocation(0f, 0f, -14f)
        cam.rotateX(slot.tiltX)
        cam.rotateY(slot.tiltY)
        cam.getMatrix(camMatrix)
        cam.restore()

        canvas.save()
        canvas.translate(cx, cy)
        canvas.concat(camMatrix)
        canvas.rotate(slot.rotDeg + floatRot)
        canvas.scale(cScale * wScale, cScale * hScale)
        val rect = RectF(-cardW / 2f, -cardH / 2f, cardW / 2f, cardH / 2f)
        val corner = w * (0.018f + cardCornerFrac * 0.025f)

        canvas.drawRoundRect(rect, corner, corner, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = bgCol })

        val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = (w * 0.0025f) + cardThickness * (w * 0.005f)
            shader = LinearGradient(
                rect.left, rect.top, rect.right, rect.bottom,
                android.graphics.Color.argb((160 + cardGlow * 85).toInt().coerceIn(0, 255), android.graphics.Color.red(glowColorInt), android.graphics.Color.green(glowColorInt), android.graphics.Color.blue(glowColorInt)),
                android.graphics.Color.argb(65, 255, 255, 255),
                Shader.TileMode.CLAMP,
            )
        }
        canvas.drawRoundRect(rect, corner, corner, borderPaint)

        val artW = cardW - pad * 2
        val artH = (cardH * 0.56f).coerceAtMost(artW)
        val artSize = artW
        val artTop = rect.top + pad
        val artRect = RectF(rect.left + pad, artTop, rect.left + pad + artW, artTop + artH)
        val artCorner = w * 0.024f
        if (artBmp != null) {
            val clipPath = Path().apply { addRoundRect(artRect, artCorner, artCorner, Path.Direction.CW) }
            canvas.save()
            canvas.clipPath(clipPath)
            canvas.drawBitmap(artBmp, null, artRect, Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG))
            canvas.restore()
        } else {
            canvas.drawRoundRect(artRect, artCorner, artCorner, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFF262630.toInt() })
        }

        val brandY = artRect.bottom + pad * 0.65f
        val brandPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = subCol; textSize = cardW * 0.048f; isFakeBoldText = true }
        if (markBitmap != null) {
            val mSz = cardW * 0.052f
            canvas.drawBitmap(markBitmap, null, RectF(artRect.left, brandY - mSz * 0.8f, artRect.left + mSz, brandY + mSz * 0.2f), Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG))
            canvas.drawText("Swara", artRect.left + mSz + cardW * 0.02f, brandY, brandPaint)
        } else {
            canvas.drawText("Swara", artRect.left, brandY, brandPaint)
        }

        val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = fgCol; textSize = cardW * 0.078f; isFakeBoldText = true }
        val artistPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = subCol; textSize = cardW * 0.058f }
        val timePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = subCol; textSize = cardW * 0.046f }
        val ty = brandY + cardW * 0.088f
        canvas.drawText(ellipsizeText(song.title, titlePaint, artSize * 0.84f), artRect.left, ty, titlePaint)
        canvas.drawText(ellipsizeText(song.artist, artistPaint, artSize * 0.84f), artRect.left, ty + cardW * 0.078f, artistPaint)
        val heartPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = fgCol; textSize = cardW * 0.092f; alpha = 215 }
        canvas.drawText("♡", artRect.right - heartPaint.measureText("♡"), ty + cardW * 0.015f, heartPaint)

        val barY = ty + cardW * 0.135f
        val barH = w * 0.0052f
        canvas.drawRoundRect(RectF(artRect.left, barY, artRect.right, barY + barH), barH / 2f, barH / 2f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = subCol; alpha = 75 })
        canvas.drawRoundRect(RectF(artRect.left, barY, artRect.left + artSize * 0.56f, barY + barH), barH / 2f, barH / 2f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = fgCol })
        canvas.drawCircle(artRect.left + artSize * 0.56f, barY + barH / 2f, barH * 1.25f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = fgCol })
        canvas.drawText("1:53", artRect.left, barY + cardW * 0.065f, timePaint)
        val rTime = "-1:20"
        canvas.drawText(rTime, artRect.right - timePaint.measureText(rTime), barY + cardW * 0.065f, timePaint)

        val ctrlY = barY + cardW * 0.145f
        val ctrlPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = fgCol; style = Paint.Style.FILL }
        val iconR = cardW * 0.052f
        val barW = iconR * 0.42f
        val barGap = iconR * 0.34f
        canvas.drawRoundRect(RectF(-barGap - barW, ctrlY - iconR, -barGap, ctrlY + iconR), barW * 0.35f, barW * 0.35f, ctrlPaint)
        canvas.drawRoundRect(RectF(barGap, ctrlY - iconR, barGap + barW, ctrlY + iconR), barW * 0.35f, barW * 0.35f, ctrlPaint)
        val prevX = -artSize * 0.28f
        for (k in 0..1) {
            val ox = prevX + k * iconR * 0.82f
            val tp = Path().apply {
                moveTo(ox - iconR * 0.72f, ctrlY)
                lineTo(ox + iconR * 0.18f, ctrlY - iconR * 0.68f)
                lineTo(ox + iconR * 0.18f, ctrlY + iconR * 0.68f)
                close()
            }
            canvas.drawPath(tp, ctrlPaint)
        }
        val nextX = artSize * 0.28f
        for (k in 0..1) {
            val ox = nextX - k * iconR * 0.82f
            val tp = Path().apply {
                moveTo(ox + iconR * 0.72f, ctrlY)
                lineTo(ox - iconR * 0.18f, ctrlY - iconR * 0.68f)
                lineTo(ox - iconR * 0.18f, ctrlY + iconR * 0.68f)
                close()
            }
            canvas.drawPath(tp, ctrlPaint)
        }

        val volY = ctrlY + cardW * 0.115f
        val volH = w * 0.0044f
        val volLeft = artRect.left + artSize * 0.08f
        val volRight = artRect.right - artSize * 0.08f
        canvas.drawRoundRect(RectF(volLeft, volY, volRight, volY + volH), volH / 2f, volH / 2f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = subCol; alpha = 75 })
        canvas.drawRoundRect(RectF(volLeft, volY, volLeft + (volRight - volLeft) * 0.76f, volY + volH), volH / 2f, volH / 2f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = fgCol; alpha = 225 })
        canvas.drawCircle(volLeft + (volRight - volLeft) * 0.76f, volY + volH / 2f, volH * 1.4f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = fgCol })
        canvas.restore()
    }

    if (sparkleEnabled && sparkleIntensity > 0.05f) {
        slots.take(songs.size).forEachIndexed { i, slot ->
            val twinkle = if (animPhase01 > 0f) (0.72f + 0.28f * sin(angle * 2.0 + i * 1.5).toFloat()) else 1f
            val floatDy = if (animPhase01 > 0f) (sin(angle + i * 1.2) * h * 0.012).toFloat() else 0f
            val left = slot.xFrac * w
            val top = slot.yFrac * h + floatDy
            val sx = if (i % 2 == 0) left + cardW * 0.90f else left + cardW * 0.12f
            val sy = top + cardH * 0.06f
            drawCanvasSparkle(canvas, sx, sy, w * 0.09f * sparkleIntensity * twinkle, sparkleIntensity * twinkle)
        }
    }

    if (cutout != null) {
        drawTransformedBitmap(
            canvas, cutout, w, h,
            photoScale * subjectScale,
            photoOffsetX + subjectOffsetX,
            photoOffsetY + subjectOffsetY,
            photoRotation, photoMirrored,
        )
    }

    // Draw Stickers (custom bitmap, sparkle vector, or glyph)
    stickers.forEach { st ->
        val sx = st.xFrac * w
        val sy = st.yFrac * h
        canvas.save()
        canvas.translate(sx, sy)
        canvas.rotate(st.rotationDeg)
        if (st.mirrored) canvas.scale(-1f, 1f)
        when {
            st.customBitmap != null -> {
                val sz = w * 0.16f * st.scale
                canvas.drawBitmap(st.customBitmap, null, RectF(0f, 0f, sz, sz), Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG))
            }
            st.isSparkleVector -> {
                val r = w * 0.095f * st.scale
                drawCanvasSparkle(canvas, r, r, r, 1f)
            }
            else -> {
                val ep = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = android.graphics.Color.WHITE; textSize = w * 0.10f * st.scale }
                canvas.drawText(st.glyph.orEmpty(), 0f, w * 0.10f * st.scale, ep)
            }
        }
        canvas.restore()
    }

    // Official Swara Icon + "Swara" Watermark
    val wmSize = w * 0.034f
    val wmPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xF0FFFFFF.toInt(); textSize = wmSize; isFakeBoldText = true }
    val labelW = wmPaint.measureText("Swara")
    val iconSize = (wmSize * 1.15f).toInt()
    val gap = w * 0.012f
    val totalW = (if (markBitmap != null) iconSize + gap else 0f) + labelW
    val startX = (w - totalW) / 2f
    val baseY = h - h * 0.030f
    if (markBitmap != null) {
        canvas.drawBitmap(markBitmap, null, RectF(startX, baseY - iconSize * 0.82f, startX + iconSize, baseY + iconSize * 0.18f), Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG))
        canvas.drawText("Swara", startX + iconSize + gap, baseY, wmPaint)
    } else {
        canvas.drawText("Swara", startX, baseY, wmPaint)
    }
}

private suspend fun renderPosterBitmap(
    context: Context,
    songs: List<PosterSongItem>,
    slots: List<CardSlot>,
    stickers: List<PosterStickerItem>,
    photo: Bitmap?,
    cutout: Bitmap?,
    photoScale: Float,
    photoOffsetX: Float,
    photoOffsetY: Float,
    photoRotation: Float,
    photoMirrored: Boolean,
    subjectScale: Float,
    subjectOffsetX: Float,
    subjectOffsetY: Float,
    colorFilter: PosterColorFilter,
    bgDarken: Float,
    sparkleEnabled: Boolean,
    sparkleIntensity: Float,
    cardGlow: Float,
    glowColorInt: Int,
    cardScale: Float,
    cardStyle: CardVisualStyle,
    cardCornerFrac: Float,
    cardThickness: Float,
    aspect: PosterAspectRatio = PosterAspectRatio.TIKTOK_9_16,
    highRes4k: Boolean = false,
): Bitmap = withContext(Dispatchers.IO) {
    val mult = if (highRes4k) 4f / 3f else 1f
    val w = (aspect.exportW * mult).toInt()
    val h = (aspect.exportH * mult).toInt()
    val out = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(out)
    val artBitmaps = songs.map { s -> s.thumbnailUrl?.let { u -> runCatching { BitmapFactory.decodeStream(URL(u).openStream()) }.getOrNull() } }
    val resolvedStickers = stickers.map { st ->
        if (st.customBitmap == null && st.drawableRes != null) {
            val bmp = runCatching { BitmapFactory.decodeResource(context.resources, st.drawableRes) }.getOrNull()
            st.copy(customBitmap = bmp)
        } else st
    }
    val markBmp = SwaraShareHelper.loadSwaraMarkBitmap(context, if (highRes4k) 64 else 48)
    drawPosterOnCanvas(
        canvas = canvas, w = w, h = h, songs = songs, artBitmaps = artBitmaps,
        slots = slots, stickers = resolvedStickers, photo = photo, cutout = cutout,
        photoScale = photoScale, photoOffsetX = photoOffsetX, photoOffsetY = photoOffsetY,
        photoRotation = photoRotation, photoMirrored = photoMirrored,
        subjectScale = subjectScale, subjectOffsetX = subjectOffsetX, subjectOffsetY = subjectOffsetY,
        colorFilter = colorFilter, bgDarken = bgDarken,
        sparkleEnabled = sparkleEnabled, sparkleIntensity = sparkleIntensity,
        cardGlow = cardGlow, glowColorInt = glowColorInt, cardScale = cardScale,
        cardStyle = cardStyle, cardCornerFrac = cardCornerFrac, cardThickness = cardThickness,
        markBitmap = markBmp,
    )
    out
}

private fun ellipsizeText(text: String, paint: Paint, maxWidth: Float): String {
    if (paint.measureText(text) <= maxWidth) return text
    var end = text.length
    while (end > 1 && paint.measureText(text.substring(0, end) + "…") > maxWidth) end--
    return text.substring(0, end) + "…"
}

private suspend fun writeTempPng(context: Context, bitmap: Bitmap): File? = withContext(Dispatchers.IO) {
    runCatching {
        val dir = File(context.cacheDir, "posters").apply { mkdirs() }
        val file = File(dir, "swara_poster_${System.currentTimeMillis()}.png")
        FileOutputStream(file).use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
        file
    }.getOrNull()
}

private suspend fun savePosterToGallery(context: Context, bitmap: Bitmap): Boolean = withContext(Dispatchers.IO) {
    runCatching {
        val fileName = "Swara_Poster_${System.currentTimeMillis()}.png"
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val values = ContentValues().apply {
                put(MediaStore.Images.Media.DISPLAY_NAME, fileName)
                put(MediaStore.Images.Media.MIME_TYPE, "image/png")
                put(MediaStore.Images.Media.RELATIVE_PATH, "${Environment.DIRECTORY_PICTURES}/Swara")
                put(MediaStore.Images.Media.IS_PENDING, 1)
            }
            val uri = context.contentResolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values) ?: return@runCatching false
            context.contentResolver.openOutputStream(uri)?.use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
            values.clear()
            values.put(MediaStore.Images.Media.IS_PENDING, 0)
            context.contentResolver.update(uri, values, null, null)
        } else {
            @Suppress("DEPRECATION")
            val dir = File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_PICTURES), "Swara")
            if (!dir.exists()) dir.mkdirs()
            FileOutputStream(File(dir, fileName)).use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
        }
        true
    }.getOrDefault(false)
}

private fun autoRemoveSolidBorderBg(src: Bitmap): Bitmap {
    val w = src.width
    val h = src.height
    if (w <= 2 || h <= 2) return src
    val out = src.copy(Bitmap.Config.ARGB_8888, true)
    val pixels = IntArray(w * h)
    out.getPixels(pixels, 0, w, 0, 0, w, h)
    val c0 = pixels[0]
    val br = android.graphics.Color.red(c0)
    val bg = android.graphics.Color.green(c0)
    val bb = android.graphics.Color.blue(c0)
    val tol = 46
    val visited = BooleanArray(w * h)
    val queue = IntArray(w * h)
    var head = 0
    var tail = 0

    fun isBg(idx: Int): Boolean {
        val p = pixels[idx]
        if (android.graphics.Color.alpha(p) < 20) return true
        val dr = kotlin.math.abs(android.graphics.Color.red(p) - br)
        val dg = kotlin.math.abs(android.graphics.Color.green(p) - bg)
        val db = kotlin.math.abs(android.graphics.Color.blue(p) - bb)
        return dr <= tol && dg <= tol && db <= tol
    }

    fun push(idx: Int) {
        if (!visited[idx] && isBg(idx)) {
            visited[idx] = true
            queue[tail++] = idx
        }
    }

    for (x in 0 until w) {
        push(x)
        push((h - 1) * w + x)
    }
    for (y in 0 until h) {
        push(y * w)
        push(y * w + (w - 1))
    }

    while (head < tail) {
        val idx = queue[head++]
        pixels[idx] = 0
        val x = idx % w
        val y = idx / w
        if (x > 0) push(idx - 1)
        if (x + 1 < w) push(idx + 1)
        if (y > 0) push(idx - w)
        if (y + 1 < h) push(idx + w)
    }
    out.setPixels(pixels, 0, w, 0, 0, w, h)
    return out
}
