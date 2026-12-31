// RecapReplayShareSheet.kt
//
// Frosted-glass per-slide "Bagikan Wrap" / "Share Wrap" bottom sheet for Swara Wrap v2.2.1.
// Renders a live 9:16 high-res still preview of the active slide via GraphicsLayer capture
// and exports/saves PNGs through SwaraWrapShareRenderer.

package com.swara.music.ui.screens.recap

import android.content.Intent
import android.graphics.Bitmap
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.FileProvider
import com.swara.music.R
import com.swara.music.ui.component.TopToaster
import com.swara.music.ui.haptics.SwaraHaptic
import com.swara.music.ui.haptics.rememberSwaraHaptics
import com.swara.music.ui.theme.InterFontFamily
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
internal fun RecapReplayShareButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val haptics = rememberSwaraHaptics()
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .size(42.dp)
            .shadow(12.dp, CircleShape)
            .clip(CircleShape)
            .background(Color.White.copy(alpha = 0.16f))
            .border(
                width = 1.dp,
                brush = Brush.linearGradient(
                    listOf(
                        Color.White.copy(alpha = 0.36f),
                        Color.White.copy(alpha = 0.10f),
                    ),
                ),
                shape = CircleShape,
            )
            .clickable {
                haptics.play(SwaraHaptic.Select)
                onClick()
            },
    ) {
        Icon(
            painter = painterResource(R.drawable.ios_share),
            contentDescription = "Share Wrap",
            tint = Color.White,
            modifier = Modifier.size(19.dp),
        )
    }
}

@Composable
internal fun RecapReplayShareSheet(
    visible: Boolean,
    isId: Boolean,
    slideKey: String,
    periodHeader: String,
    shareChooserTitle: String,
    accentColor: Color,
    slideGradient: List<Color>,
    fallbackStats: ListeningStats,
    fallbackUserName: String,
    fallbackKind: WrapShareCardKind,
    onDismiss: () -> Unit,
    slideStillContent: @Composable () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val haptics = rememberSwaraHaptics()
    val captureLayer = rememberGraphicsLayer()
    var busyAction by remember { mutableStateOf<String?>(null) }

    suspend fun captureSlideBitmap(): Bitmap {
        val captured = runCatching {
            if (captureLayer.size.width > 0 && captureLayer.size.height > 0) {
                val img = captureLayer.toImageBitmap()
                val raw = img.asAndroidBitmap()
                if (raw.config == Bitmap.Config.HARDWARE) {
                    raw.copy(Bitmap.Config.ARGB_8888, false) ?: raw
                } else {
                    raw
                }
            } else {
                null
            }
        }.getOrNull()

        return captured ?: SwaraWrapShareRenderer.renderCard(
            context = context,
            stats = fallbackStats,
            userName = fallbackUserName,
            kind = fallbackKind,
        )
    }

    Box(modifier = Modifier.fillMaxSize()) {
        AnimatedVisibility(
            visible = visible,
            enter = fadeIn(tween(220)),
            exit = fadeOut(tween(180)),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.62f))
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = { if (busyAction == null) onDismiss() },
                    ),
            )
        }

        AnimatedVisibility(
            visible = visible,
            enter = slideInVertically(tween(280)) { it } + fadeIn(tween(220)),
            exit = slideOutVertically(tween(220)) { it } + fadeOut(tween(160)),
            modifier = Modifier.align(Alignment.BottomCenter),
        ) {
            val sheetShape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier
                    .widthIn(max = 460.dp)
                    .fillMaxWidth()
                    .clip(sheetShape)
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(
                                Color(0xEB1A1B22),
                                Color(0xF5111217),
                            ),
                        ),
                    )
                    .background(
                        Brush.radialGradient(
                            colors = listOf(
                                accentColor.copy(alpha = 0.22f),
                                Color.Transparent,
                            ),
                        ),
                    )
                    .border(
                        width = 1.dp,
                        brush = Brush.verticalGradient(
                            colors = listOf(
                                Color.White.copy(alpha = 0.28f),
                                Color.White.copy(alpha = 0.06f),
                            ),
                        ),
                        shape = sheetShape,
                    )
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = {},
                    )
                    .navigationBarsPadding()
                    .padding(horizontal = 20.dp, vertical = 14.dp),
            ) {
                // Drag handle
                Box(
                    modifier = Modifier
                        .width(38.dp)
                        .height(4.dp)
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.28f)),
                )

                Spacer(Modifier.height(14.dp))

                // Title row
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column {
                        Text(
                            text = if (isId) "Bagikan Wrap" else "Share Wrap",
                            color = Color.White,
                            fontFamily = InterFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 18.sp,
                        )
                        Text(
                            text = if (isId) "Pratinjau slide aktif • $periodHeader" else "Active slide preview • $periodHeader",
                            color = Color.White.copy(alpha = 0.62f),
                            fontFamily = InterFontFamily,
                            fontSize = 12.sp,
                        )
                    }
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(32.dp)
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = 0.12f))
                            .clickable(enabled = busyAction == null, onClick = onDismiss),
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.close),
                            contentDescription = "Close",
                            tint = Color.White,
                            modifier = Modifier.size(16.dp),
                        )
                    }
                }

                Spacer(Modifier.height(16.dp))

                // 9:16 Active Slide Preview Card recorded cleanly into captureLayer
                // Uses proportional LocalDensity scaling (previewWidth / 380.dp) so full-screen
                // slide typography & layouts never clip or wrap awkwardly inside the mini preview.
                BoxWithConstraints(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f, fill = false)
                        .heightIn(min = 210.dp, max = 356.dp),
                ) {
                    val baseDensity = LocalDensity.current
                    val previewWidth = (maxHeight * (9f / 16f)).coerceAtMost(maxWidth)
                    val densityScale = (previewWidth / 380.dp).coerceIn(0.42f, 1f)
                    val scaledDensity = remember(baseDensity, densityScale) {
                        Density(
                            density = baseDensity.density * densityScale,
                            fontScale = baseDensity.fontScale,
                        )
                    }
                    val cardShape = RoundedCornerShape(22.dp)
                    Box(
                        modifier = Modifier
                            .fillMaxHeight()
                            .aspectRatio(9f / 16f, matchHeightConstraintsFirst = true)
                            .shadow(22.dp, cardShape)
                            .clip(cardShape)
                            .drawWithContent {
                                captureLayer.record {
                                    this@drawWithContent.drawContent()
                                }
                                drawLayer(captureLayer)
                            }
                            .background(Brush.verticalGradient(slideGradient)),
                    ) {
                        CompositionLocalProvider(
                            LocalReplayClock provides ReplayStillClock,
                            LocalDensity provides scaledDensity,
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(horizontal = 18.dp, vertical = 16.dp),
                            ) {
                                // Clean Share Card Brand Header
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    Text(
                                        text = periodHeader,
                                        color = Color.White.copy(alpha = 0.90f),
                                        fontFamily = InterFontFamily,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 11.sp,
                                    )
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                                    ) {
                                        Icon(
                                            painter = painterResource(R.drawable.ic_mochy_mark),
                                            contentDescription = null,
                                            tint = Color.White,
                                            modifier = Modifier.size(12.dp),
                                        )
                                        Text(
                                            text = "Swara",
                                            color = Color.White,
                                            fontFamily = InterFontFamily,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 11.sp,
                                        )
                                    }
                                }
                                Spacer(Modifier.height(6.dp))
                                Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                                    slideStillContent()
                                }
                            }
                        }
                    }
                }

                Spacer(Modifier.height(18.dp))

                // Save & Share Action Row
                Row(
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    // Save to Gallery
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center,
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = 0.14f))
                            .border(1.dp, Color.White.copy(alpha = 0.22f), CircleShape)
                            .clickable(enabled = busyAction == null) {
                                haptics.play(SwaraHaptic.Select)
                                busyAction = "save"
                                scope.launch {
                                    val bmp = captureSlideBitmap()
                                    val ok = withContext(Dispatchers.IO) {
                                        SwaraWrapShareRenderer.saveToGallery(
                                            context = context,
                                            bitmap = bmp,
                                            prefix = "swara_wrap_${slideKey.lowercase()}",
                                        )
                                    }
                                    busyAction = null
                                    TopToaster.show(
                                        text = if (ok) {
                                            if (isId) "Disimpan ke Galeri" else "Saved to Gallery"
                                        } else {
                                            if (isId) "Gagal menyimpan gambar" else "Failed to save image"
                                        },
                                        iconRes = R.drawable.ic_mochy_mark,
                                    )
                                }
                            },
                    ) {
                        if (busyAction == "save") {
                            CircularProgressIndicator(
                                color = Color.White,
                                strokeWidth = 2.dp,
                                modifier = Modifier.size(18.dp),
                            )
                        } else {
                            Icon(
                                painter = painterResource(R.drawable.download),
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = if (isId) "Simpan" else "Save",
                                color = Color.White,
                                fontFamily = InterFontFamily,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 14.sp,
                            )
                        }
                    }

                    // Share via Android Share Sheet
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center,
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .clip(CircleShape)
                            .background(Color.White)
                            .clickable(enabled = busyAction == null) {
                                haptics.play(SwaraHaptic.Select)
                                busyAction = "share"
                                scope.launch {
                                    val bmp = captureSlideBitmap()
                                    val file = withContext(Dispatchers.IO) {
                                        SwaraWrapShareRenderer.writeTempPng(
                                            context = context,
                                            bitmap = bmp,
                                            prefix = "swara_wrap_${slideKey.lowercase()}",
                                        )
                                    }
                                    busyAction = null
                                    if (file != null) {
                                        runCatching {
                                            val uri = FileProvider.getUriForFile(
                                                context,
                                                "${context.packageName}.FileProvider",
                                                file,
                                            )
                                            val intent = Intent(Intent.ACTION_SEND).apply {
                                                type = "image/png"
                                                putExtra(Intent.EXTRA_STREAM, uri)
                                                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                            }
                                            context.startActivity(
                                                Intent.createChooser(intent, shareChooserTitle),
                                            )
                                        }
                                    }
                                }
                            },
                    ) {
                        if (busyAction == "share") {
                            CircularProgressIndicator(
                                color = Color.Black,
                                strokeWidth = 2.dp,
                                modifier = Modifier.size(18.dp),
                            )
                        } else {
                            Icon(
                                painter = painterResource(R.drawable.ios_share),
                                contentDescription = null,
                                tint = Color.Black,
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = if (isId) "Bagikan" else "Share",
                                color = Color.Black,
                                fontFamily = InterFontFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 14.sp,
                            )
                        }
                    }
                }
            }
        }
    }
}
