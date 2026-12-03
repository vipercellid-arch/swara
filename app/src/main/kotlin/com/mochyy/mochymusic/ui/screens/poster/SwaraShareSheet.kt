package com.mochyy.mochymusic.ui.screens.poster

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.FileProvider
import androidx.core.graphics.drawable.toBitmap
import java.io.File

private val FACEBOOK_PKGS = listOf("com.facebook.katana", "com.facebook.lite")

/**
 * Panel Pop-up Bagikan Swara Wrap bergaya sama persis dengan Panel Bagikan Lirik (SongShareSendPage):
 * - Kartu pratinjau melayang bersih di atas backdrop gelap (tanpa terkurung dalam bingkai kaku)
 * - Panel kontrol mengambang terpisah bergaya PopupSheet Swara (di kanan pada Tablet Landscape, di bawah pada HP Portrait)
 */
@Composable
fun SwaraUnifiedShareDialog(
    previewBitmap: Bitmap?,
    busy: Boolean,
    showVideoOption: Boolean = false,
    headerExtra: (@Composable () -> Unit)? = null,
    onShareTo: (targetPackages: List<String>, highRes4k: Boolean, asVideo: Boolean) -> Unit,
    onSaveGallery: (highRes4k: Boolean) -> Unit,
    onDismiss: () -> Unit,
) {
    var highRes4k by remember { mutableStateOf(false) }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false, dismissOnClickOutside = true),
    ) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.86f))
                .clickable(onClick = onDismiss)
                .padding(horizontal = 20.dp, vertical = 18.dp),
            contentAlignment = Alignment.Center,
        ) {
            val isWide = maxWidth >= 600.dp

            if (isWide) {
                // TABLET LANDSCAPE: Floating preview card on left + Floating Lyrics-Share PopupSheet on right
                Row(
                    modifier = Modifier
                        .widthIn(max = 860.dp)
                        .heightIn(max = (maxHeight * 0.88f).coerceAtMost(560.dp)),
                    horizontalArrangement = Arrangement.spacedBy(24.dp, Alignment.CenterHorizontally),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    // Floating standalone card preview
                    Box(
                        modifier = Modifier
                            .fillMaxHeight()
                            .aspectRatio(9f / 16f)
                            .shadow(24.dp, RoundedCornerShape(24.dp))
                            .clip(RoundedCornerShape(24.dp))
                            .background(Color(0xFF141418))
                            .clickable(enabled = false) {},
                        contentAlignment = Alignment.Center,
                    ) {
                        PreviewBitmapBody(previewBitmap)
                    }

                    // Separate floating PopupSheet control card (matches Lyrics Share sheet)
                    Column(
                        modifier = Modifier
                            .widthIn(min = 310.dp, max = 380.dp)
                            .shadow(20.dp, RoundedCornerShape(28.dp))
                            .clip(RoundedCornerShape(28.dp))
                            .background(Color(0xFF141418))
                            .border(1.dp, Color(0xFF26262E), RoundedCornerShape(28.dp))
                            .clickable(enabled = false) {}
                            .verticalScroll(rememberScrollState())
                            .padding(horizontal = 20.dp, vertical = 18.dp),
                        verticalArrangement = Arrangement.spacedBy(16.dp),
                    ) {
                        SheetControlsContent(
                            previewReady = previewBitmap != null,
                            busy = busy,
                            highRes4k = highRes4k,
                            onQualityChange = { highRes4k = it },
                            headerExtra = headerExtra,
                            onShareTo = { pkgs -> onShareTo(pkgs, highRes4k, false) },
                            onSaveGallery = { onSaveGallery(highRes4k) },
                            onDismiss = onDismiss,
                        )
                    }
                }
            } else {
                // PHONE PORTRAIT: Floating preview above + Floating PopupSheet anchored at bottom
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .navigationBarsPadding(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.SpaceBetween,
                ) {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .padding(vertical = 10.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxHeight()
                                .aspectRatio(9f / 16f)
                                .shadow(24.dp, RoundedCornerShape(22.dp))
                                .clip(RoundedCornerShape(22.dp))
                                .background(Color(0xFF141418))
                                .clickable(enabled = false) {},
                            contentAlignment = Alignment.Center,
                        ) {
                            PreviewBitmapBody(previewBitmap)
                        }
                    }

                    // Bottom floating Lyrics-Share style PopupSheet
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .widthIn(max = 430.dp)
                            .shadow(20.dp, RoundedCornerShape(28.dp))
                            .clip(RoundedCornerShape(28.dp))
                            .background(Color(0xFF141418))
                            .border(1.dp, Color(0xFF26262E), RoundedCornerShape(28.dp))
                            .clickable(enabled = false) {}
                            .padding(horizontal = 18.dp, vertical = 16.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp),
                    ) {
                        // Subtle top drag-handle pill like PopupSheet
                        Box(
                            modifier = Modifier
                                .align(Alignment.CenterHorizontally)
                                .width(36.dp)
                                .height(4.dp)
                                .clip(CircleShape)
                                .background(Color.White.copy(alpha = 0.22f)),
                        )
                        SheetControlsContent(
                            previewReady = previewBitmap != null,
                            busy = busy,
                            highRes4k = highRes4k,
                            onQualityChange = { highRes4k = it },
                            headerExtra = headerExtra,
                            onShareTo = { pkgs -> onShareTo(pkgs, highRes4k, false) },
                            onSaveGallery = { onSaveGallery(highRes4k) },
                            onDismiss = onDismiss,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun PreviewBitmapBody(previewBitmap: Bitmap?) {
    if (previewBitmap != null) {
        Image(
            bitmap = previewBitmap.asImageBitmap(),
            contentDescription = "Pratinjau Swara Wrap",
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize(),
        )
    } else {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            CircularProgressIndicator(
                modifier = Modifier.size(26.dp),
                strokeWidth = 2.5.dp,
                color = Color.White,
            )
            Text("Menyiapkan…", color = Color.White.copy(alpha = 0.72f), fontSize = 12.sp)
        }
    }
}

@Composable
private fun SheetControlsContent(
    previewReady: Boolean,
    busy: Boolean,
    highRes4k: Boolean,
    onQualityChange: (Boolean) -> Unit,
    headerExtra: (@Composable () -> Unit)?,
    onShareTo: (List<String>) -> Unit,
    onSaveGallery: () -> Unit,
    onDismiss: () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text("Bagikan Swara Wrap", color = Color.White, fontSize = 17.sp, fontWeight = FontWeight.Bold)
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(32.dp)
                .clip(CircleShape)
                .background(Color(0xFF23232A))
                .clickable(onClick = onDismiss),
        ) {
            Text("✕", color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Bold)
        }
    }

    if (headerExtra != null) {
        headerExtra()
    }

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceEvenly,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        ShareAppIconButton(
            label = "Instagram",
            packages = SwaraShareHelper.INSTAGRAM_PKGS,
            fallbackGlyph = "IG",
            fallbackBrush = Brush.linearGradient(listOf(Color(0xFFF58529), Color(0xFFDD2A7B), Color(0xFF8134AF))),
            enabled = !busy && previewReady,
            onClick = { onShareTo(SwaraShareHelper.INSTAGRAM_PKGS) },
        )
        ShareAppIconButton(
            label = "WhatsApp",
            packages = SwaraShareHelper.WHATSAPP_PKGS,
            fallbackGlyph = "WA",
            fallbackBrush = Brush.linearGradient(listOf(Color(0xFF25D366), Color(0xFF128C7E))),
            enabled = !busy && previewReady,
            onClick = { onShareTo(SwaraShareHelper.WHATSAPP_PKGS) },
        )
        ShareAppIconButton(
            label = "Facebook",
            packages = FACEBOOK_PKGS,
            fallbackGlyph = "f",
            fallbackBrush = Brush.linearGradient(listOf(Color(0xFF1877F2), Color(0xFF0E5AC2))),
            enabled = !busy && previewReady,
            onClick = { onShareTo(FACEBOOK_PKGS) },
        )
    }

    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Text("Kualitas", color = Color.White.copy(alpha = 0.7f), fontSize = 12.5.sp)
        QualityChip("1080p", selected = !highRes4k) { onQualityChange(false) }
        QualityChip("4K", selected = highRes4k) { onQualityChange(true) }
    }

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .weight(1f)
                .height(46.dp)
                .clip(RoundedCornerShape(999.dp))
                .background(Color.White)
                .clickable(enabled = !busy && previewReady, onClick = onSaveGallery),
        ) {
            Text(
                text = if (busy) "Menyimpan…" else "Simpan ke Galeri",
                color = Color.Black,
                fontSize = 13.5.sp,
                fontWeight = FontWeight.Bold,
            )
        }
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .height(46.dp)
                .clip(RoundedCornerShape(999.dp))
                .background(Color(0xFF222229))
                .border(1.dp, Color(0xFF34343E), RoundedCornerShape(999.dp))
                .clickable(enabled = !busy && previewReady) { onShareTo(emptyList()) }
                .padding(horizontal = 16.dp),
        ) {
            Text("Lainnya", color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
        }
    }
}

@Composable
private fun QualityChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    Box(
        modifier = Modifier
            .clip(CircleShape)
            .background(if (selected) Color.White else Color(0xFF1E1E24))
            .border(1.dp, if (selected) Color.White else Color(0xFF32323B), CircleShape)
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 6.dp),
    ) {
        Text(
            text = label,
            color = if (selected) Color.Black else Color.White,
            fontSize = 12.sp,
            fontWeight = FontWeight.SemiBold,
        )
    }
}

@Composable
private fun ShareAppIconButton(
    label: String,
    packages: List<String>,
    fallbackGlyph: String,
    fallbackBrush: Brush,
    enabled: Boolean,
    onClick: () -> Unit,
) {
    val ctx = LocalContext.current
    val appIconBmp = remember(packages) {
        val pm = ctx.packageManager
        packages.firstNotNullOfOrNull { pkg ->
            runCatching { pm.getApplicationIcon(pkg).toBitmap(96, 96) }.getOrNull()
        }
    }
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier.clickable(enabled = enabled, onClick = onClick),
    ) {
        Box(
            modifier = Modifier
                .size(48.dp)
                .clip(CircleShape)
                .background(fallbackBrush),
            contentAlignment = Alignment.Center,
        ) {
            if (appIconBmp != null) {
                Image(
                    bitmap = appIconBmp.asImageBitmap(),
                    contentDescription = label,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
            } else {
                Text(fallbackGlyph, color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.Bold)
            }
        }
        Spacer(Modifier.height(6.dp))
        Text(label, color = Color.White.copy(alpha = 0.85f), fontSize = 11.5.sp)
    }
}

object SwaraShareHelper {
    val INSTAGRAM_PKGS: List<String> = listOf("com.instagram.android")
    val WHATSAPP_PKGS: List<String> = listOf("com.whatsapp", "com.whatsapp.w4b")

    fun shareFile(
        context: Context,
        file: File,
        mimeType: String,
        chooserTitle: String,
        preferredPackages: List<String> = emptyList(),
    ) {
        runCatching {
            val uri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.FileProvider",
                file,
            )
            val pm = context.packageManager
            val targetPkg = preferredPackages.firstOrNull { pkg ->
                runCatching { pm.getPackageInfo(pkg, 0); true }.getOrDefault(false)
            }
            val sendIntent = Intent(Intent.ACTION_SEND).apply {
                type = mimeType
                putExtra(Intent.EXTRA_STREAM, uri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                if (targetPkg != null) {
                    setPackage(targetPkg)
                }
            }
            val launchIntent = if (targetPkg != null) {
                sendIntent
            } else {
                Intent.createChooser(sendIntent, chooserTitle)
            }.apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(launchIntent)
        }
    }
}
