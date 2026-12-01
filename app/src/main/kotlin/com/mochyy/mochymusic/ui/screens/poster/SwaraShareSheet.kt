package com.mochyy.mochymusic.ui.screens.poster

import android.graphics.Bitmap
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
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
import androidx.core.graphics.drawable.toBitmap

private val FACEBOOK_PKGS = listOf("com.facebook.katana", "com.facebook.lite")

/**
 * Panel "Bagikan ke" seragam bergaya Bagikan Lirik Swara:
 * - Memuat ikon aplikasi asli dari sistem (Instagram, WhatsApp, Facebook — tanpa TikTok)
 * - Pratinjau live, pilihan kualitas 1080p / 4K, Foto / Video, serta Simpan & Ekspor dan bagikan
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
    var asVideo by remember { mutableStateOf(false) }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false, dismissOnClickOutside = true),
    ) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xE6050508))
            .clickable(onClick = onDismiss),
        contentAlignment = Alignment.BottomCenter,
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp))
                .background(Color(0xFF0E0F13))
                .clickable(enabled = false) {}
                .navigationBarsPadding()
                .padding(horizontal = 22.dp, vertical = 14.dp),
        ) {
            Box(
                Modifier
                    .width(42.dp)
                    .height(4.dp)
                    .clip(CircleShape)
                    .background(Color.White.copy(alpha = 0.25f)),
            )
            Spacer(Modifier.height(14.dp))
            Text("Bagikan ke", color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.Bold)
            if (headerExtra != null) {
                Spacer(Modifier.height(10.dp))
                headerExtra()
            }
            Spacer(Modifier.height(14.dp))

            // 9:16 Live Preview
            Box(
                modifier = Modifier
                    .fillMaxWidth(0.44f)
                    .aspectRatio(9f / 16f)
                    .clip(RoundedCornerShape(20.dp))
                    .background(Color(0xFF171820))
                    .border(1.dp, Color.White.copy(alpha = 0.14f), RoundedCornerShape(20.dp)),
                contentAlignment = Alignment.Center,
            ) {
                if (previewBitmap != null) {
                    Image(
                        bitmap = previewBitmap.asImageBitmap(),
                        contentDescription = "Pratinjau",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize(),
                    )
                } else {
                    Text("Menyiapkan…", color = Color.White.copy(alpha = 0.6f), fontSize = 12.sp)
                }
            }

            Spacer(Modifier.height(16.dp))
            Text("Bagikan ke aplikasi", color = Color.White.copy(alpha = 0.65f), fontSize = 12.5.sp)
            Spacer(Modifier.height(12.dp))

            // Real App Icons Row (Instagram, WhatsApp, Facebook — TikTok removed per user request)
            Row(
                horizontalArrangement = Arrangement.spacedBy(26.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                ShareAppIconButton(
                    label = "Instagram",
                    packages = SwaraShareHelper.INSTAGRAM_PKGS,
                    fallbackGlyph = "IG",
                    fallbackBrush = Brush.linearGradient(listOf(Color(0xFFF58529), Color(0xFFDD2A7B), Color(0xFF8134AF))),
                    enabled = !busy,
                    onClick = { onShareTo(SwaraShareHelper.INSTAGRAM_PKGS, highRes4k, asVideo) },
                )
                ShareAppIconButton(
                    label = "WhatsApp",
                    packages = SwaraShareHelper.WHATSAPP_PKGS,
                    fallbackGlyph = "WA",
                    fallbackBrush = Brush.linearGradient(listOf(Color(0xFF25D366), Color(0xFF128C7E))),
                    enabled = !busy,
                    onClick = { onShareTo(SwaraShareHelper.WHATSAPP_PKGS, highRes4k, asVideo) },
                )
                ShareAppIconButton(
                    label = "Facebook",
                    packages = FACEBOOK_PKGS,
                    fallbackGlyph = "f",
                    fallbackBrush = Brush.linearGradient(listOf(Color(0xFF1877F2), Color(0xFF0E5AC2))),
                    enabled = !busy,
                    onClick = { onShareTo(FACEBOOK_PKGS, highRes4k, asVideo) },
                )
            }

            Spacer(Modifier.height(16.dp))

            // Quality & Format Row (1080p / 4K + Foto/Video)
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text("Kualitas", color = Color.White.copy(alpha = 0.7f), fontSize = 12.5.sp)
                QualityChip("4K", selected = highRes4k) { highRes4k = true }
                QualityChip("1080p", selected = !highRes4k) { highRes4k = false }
                if (showVideoOption) {
                    Spacer(Modifier.width(4.dp))
                    QualityChip("Foto", selected = !asVideo) { asVideo = false }
                    QualityChip("Video", selected = asVideo) { asVideo = true }
                }
            }

            Spacer(Modifier.height(14.dp))
            Text("atau", color = Color.White.copy(alpha = 0.5f), fontSize = 12.sp)
            Spacer(Modifier.height(12.dp))

            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .heightIn(max = 260.dp)
                        .height(48.dp)
                        .clip(CircleShape)
                        .background(Color(0xFF1E2028))
                        .clickable(enabled = !busy) { onSaveGallery(highRes4k) },
                ) {
                    Text(if (busy) "Proses…" else "Simpan", color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                }
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .weight(1.6f)
                        .height(48.dp)
                        .clip(CircleShape)
                        .background(Color.White)
                        .clickable(enabled = !busy) { onShareTo(emptyList(), highRes4k, asVideo) },
                ) {
                    Text(if (busy) "Mengekspor…" else "Ekspor dan bagikan", color = Color.Black, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                }
            }
            Spacer(Modifier.height(6.dp))
        }
    }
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
    val context = LocalContext.current
    val realIcon = remember(packages) {
        packages.firstNotNullOfOrNull { pkg ->
            runCatching {
                context.packageManager.getApplicationIcon(pkg).toBitmap(144, 144).asImageBitmap()
            }.getOrNull()
        }
    }
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(58.dp)
                .clip(RoundedCornerShape(16.dp))
                .then(
                    if (realIcon != null) Modifier.background(Color.Transparent)
                    else Modifier.background(fallbackBrush).border(1.dp, Color.White.copy(alpha = 0.16f), RoundedCornerShape(16.dp)),
                )
                .clickable(enabled = enabled, onClick = onClick),
        ) {
            if (realIcon != null) {
                Image(
                    bitmap = realIcon,
                    contentDescription = label,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
            } else {
                Text(fallbackGlyph, color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.ExtraBold)
            }
        }
        Spacer(Modifier.height(6.dp))
        Text(label, color = Color.White.copy(alpha = 0.85f), fontSize = 11.5.sp)
    }
}

@Composable
private fun QualityChip(label: String, selected: Boolean, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .clip(CircleShape)
            .background(if (selected) Color.White.copy(alpha = 0.14f) else Color.Transparent)
            .border(1.dp, if (selected) Color.White else Color.White.copy(alpha = 0.22f), CircleShape)
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 6.dp),
    ) {
        Text(label, color = if (selected) Color.White else Color.White.copy(alpha = 0.55f), fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
    }
}


object SwaraShareHelper {
    val INSTAGRAM_PKGS: List<String> = listOf("com.instagram.android")
    val WHATSAPP_PKGS: List<String> = listOf("com.whatsapp", "com.whatsapp.w4b")

    fun shareFile(
        context: android.content.Context,
        file: java.io.File,
        mimeType: String,
        chooserTitle: String,
        preferredPackages: List<String> = emptyList(),
    ) {
        runCatching {
            val uri = androidx.core.content.FileProvider.getUriForFile(
                context,
                "${context.packageName}.FileProvider",
                file,
            )
            val pm = context.packageManager
            val targetPkg = preferredPackages.firstOrNull { pkg ->
                runCatching { pm.getPackageInfo(pkg, 0); true }.getOrDefault(false)
            }
            val sendIntent = android.content.Intent(android.content.Intent.ACTION_SEND).apply {
                type = mimeType
                putExtra(android.content.Intent.EXTRA_STREAM, uri)
                addFlags(android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION)
                if (targetPkg != null) {
                    setPackage(targetPkg)
                }
            }
            val launchIntent = if (targetPkg != null) {
                sendIntent
            } else {
                android.content.Intent.createChooser(sendIntent, chooserTitle)
            }.apply {
                addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(launchIntent)
        }
    }
}
