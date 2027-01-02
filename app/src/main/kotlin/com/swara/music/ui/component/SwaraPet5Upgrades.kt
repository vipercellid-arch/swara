package com.swara.music.ui.component

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Shader
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Checkroom
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Headphones
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.core.content.FileProvider
import java.io.File
import java.io.FileOutputStream
import kotlin.math.sin

/**
 * Pure accessory-only icon (no repeated Pet face) for Swara Pet 5.0 Sanctuary outfit picker.
 */
@Composable
fun SwaraPetAccessoryOnlyIcon(
    outfit: SwaraPetOutfit,
    accent: Color,
    tint: Color,
    size: Dp = 36.dp,
) {
    val name = outfit.name.uppercase()
    Canvas(modifier = Modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height
        val cx = w / 2f
        val cy = h / 2f
        when {
            name.contains("HEADPHONE") -> {
                drawArc(
                    color = accent,
                    startAngle = 180f,
                    sweepAngle = 180f,
                    useCenter = false,
                    topLeft = Offset(w * 0.16f, h * 0.16f),
                    size = Size(w * 0.68f, h * 0.68f),
                    style = Stroke(width = w * 0.10f, cap = StrokeCap.Round),
                )
                drawRoundRect(
                    color = tint,
                    topLeft = Offset(w * 0.12f, h * 0.46f),
                    size = Size(w * 0.20f, h * 0.34f),
                    cornerRadius = CornerRadius(w * 0.08f, w * 0.08f),
                )
                drawRoundRect(
                    color = tint,
                    topLeft = Offset(w * 0.68f, h * 0.46f),
                    size = Size(w * 0.20f, h * 0.34f),
                    cornerRadius = CornerRadius(w * 0.08f, w * 0.08f),
                )
            }
            name.contains("CROWN") || name.contains("MAHKOTA") -> {
                val path = Path().apply {
                    moveTo(w * 0.14f, h * 0.72f)
                    lineTo(w * 0.20f, h * 0.30f)
                    lineTo(w * 0.38f, h * 0.50f)
                    lineTo(cx, h * 0.22f)
                    lineTo(w * 0.62f, h * 0.50f)
                    lineTo(w * 0.80f, h * 0.30f)
                    lineTo(w * 0.86f, h * 0.72f)
                    close()
                }
                drawPath(path, Color(0xFFFFD166))
                drawRoundRect(
                    color = Color(0xFFF59E0B),
                    topLeft = Offset(w * 0.14f, h * 0.70f),
                    size = Size(w * 0.72f, h * 0.12f),
                    cornerRadius = CornerRadius(w * 0.06f, w * 0.06f),
                )
            }
            name.contains("GLASS") || name.contains("SHADE") || name.contains("KACA") -> {
                drawRoundRect(
                    color = Color(0xFF1F2937),
                    topLeft = Offset(w * 0.10f, h * 0.36f),
                    size = Size(w * 0.34f, h * 0.28f),
                    cornerRadius = CornerRadius(w * 0.10f, w * 0.10f),
                )
                drawRoundRect(
                    color = Color(0xFF1F2937),
                    topLeft = Offset(w * 0.56f, h * 0.36f),
                    size = Size(w * 0.34f, h * 0.28f),
                    cornerRadius = CornerRadius(w * 0.10f, w * 0.10f),
                )
                drawRoundRect(
                    color = accent,
                    topLeft = Offset(w * 0.10f, h * 0.36f),
                    size = Size(w * 0.34f, h * 0.28f),
                    cornerRadius = CornerRadius(w * 0.10f, w * 0.10f),
                    style = Stroke(width = w * 0.06f),
                )
                drawRoundRect(
                    color = accent,
                    topLeft = Offset(w * 0.56f, h * 0.36f),
                    size = Size(w * 0.34f, h * 0.28f),
                    cornerRadius = CornerRadius(w * 0.10f, w * 0.10f),
                    style = Stroke(width = w * 0.06f),
                )
                drawLine(accent, Offset(w * 0.44f, h * 0.48f), Offset(w * 0.56f, h * 0.48f), strokeWidth = w * 0.06f)
            }
            name.contains("SCARF") || name.contains("SYAL") -> {
                drawRoundRect(
                    color = Color(0xFFEF4444),
                    topLeft = Offset(w * 0.14f, h * 0.26f),
                    size = Size(w * 0.72f, h * 0.22f),
                    cornerRadius = CornerRadius(w * 0.11f, w * 0.11f),
                )
                drawRoundRect(
                    color = Color(0xFFDC2626),
                    topLeft = Offset(w * 0.52f, h * 0.40f),
                    size = Size(w * 0.22f, h * 0.42f),
                    cornerRadius = CornerRadius(w * 0.08f, w * 0.08f),
                )
                drawLine(Color(0xFFFCA5A5), Offset(w * 0.24f, h * 0.37f), Offset(w * 0.76f, h * 0.37f), strokeWidth = w * 0.05f, cap = StrokeCap.Round)
            }
            name.contains("BEANIE") || name.contains("HAT") || name.contains("TOPI") -> {
                drawCircle(color = accent, radius = w * 0.09f, center = Offset(cx, h * 0.20f))
                drawArc(
                    color = accent,
                    startAngle = 180f,
                    sweepAngle = 180f,
                    useCenter = true,
                    topLeft = Offset(w * 0.16f, h * 0.24f),
                    size = Size(w * 0.68f, h * 0.72f),
                )
                drawRoundRect(
                    color = tint.copy(alpha = 0.85f),
                    topLeft = Offset(w * 0.12f, h * 0.56f),
                    size = Size(w * 0.76f, h * 0.20f),
                    cornerRadius = CornerRadius(w * 0.10f, w * 0.10f),
                )
            }
            else -> {
                drawCircle(
                    color = accent.copy(alpha = 0.28f),
                    radius = w * 0.34f,
                    center = Offset(cx, cy),
                    style = Stroke(width = w * 0.08f),
                )
                drawCircle(
                    color = accent,
                    radius = w * 0.10f,
                    center = Offset(cx, cy),
                )
            }
        }
    }
}

/**
 * Animated moving 3D stage spotlights for the Sanctuary "Panggung" room.
 */
@Composable
fun SwaraPetStageSpotlights(modifier: Modifier = Modifier) {
    val infinite = rememberInfiniteTransition(label = "stageSpotlights")
    val sweep by infinite.animateFloat(
        initialValue = -1f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(4200, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "spotlightSweep",
    )
    Canvas(modifier = modifier.fillMaxSize()) {
        val w = size.width
        val h = size.height
        val leftBeam = Path().apply {
            moveTo(w * 0.18f, 0f)
            lineTo(w * (0.28f + sweep * 0.16f), h)
            lineTo(w * (0.58f + sweep * 0.16f), h)
            close()
        }
        val rightBeam = Path().apply {
            moveTo(w * 0.82f, 0f)
            lineTo(w * (0.42f - sweep * 0.16f), h)
            lineTo(w * (0.72f - sweep * 0.16f), h)
            close()
        }
        drawPath(
            leftBeam,
            Brush.verticalGradient(listOf(Color(0x558B5CF6), Color(0x008B5CF6))),
        )
        drawPath(
            rightBeam,
            Brush.verticalGradient(listOf(Color(0x55EC4899), Color(0x00EC4899))),
        )
    }
}

/**
 * Real animated falling teardrops directly on the Pet's cheeks (replaces static crying emoji).
 */
@Composable
fun SwaraPetAnimatedTearsOverlay(modifier: Modifier = Modifier) {
    val infinite = rememberInfiniteTransition(label = "petTears")
    val drop by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(950, easing = LinearEasing), RepeatMode.Restart),
        label = "tearFall",
    )
    Canvas(modifier = modifier.size(136.dp)) {
        val w = size.width
        val h = size.height
        val leftX = w * 0.36f
        val rightX = w * 0.64f
        val startY = h * 0.48f
        val fallDist = h * 0.28f
        val alpha = (1f - drop * 0.75f).coerceIn(0.15f, 0.95f)
        val tearColor = Color(0xFF60A5FA).copy(alpha = alpha)
        val dropY1 = startY + drop * fallDist
        val dropY2 = startY + ((drop + 0.5f) % 1f) * fallDist
        drawCircle(tearColor, radius = 4.2.dp.toPx(), center = Offset(leftX, dropY1))
        drawCircle(tearColor, radius = 3.2.dp.toPx(), center = Offset(leftX - 3.dp.toPx(), dropY2))
        drawCircle(tearColor, radius = 4.2.dp.toPx(), center = Offset(rightX, dropY2))
        drawCircle(tearColor, radius = 3.2.dp.toPx(), center = Offset(rightX + 3.dp.toPx(), dropY1))
    }
}

/**
 * Living animated Flame-Aura Swara Pet streak badge for the Profile "Hari Ini" card.
 * Flame warmth and aura scale up smoothly with streakDays.
 */
@Composable
fun SwaraPetLivingFlameStreakBadge(
    profile: SwaraPetProfile,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val days = profile.streakDays.coerceAtLeast(1)
    val intensity = (days / 14f).coerceIn(0.35f, 1f)
    val infinite = rememberInfiniteTransition(label = "petFlameStreak")
    val flicker by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 6.28318f,
        animationSpec = infiniteRepeatable(tween(1400, easing = LinearEasing), RepeatMode.Restart),
        label = "flameFlicker",
    )

    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = modifier
            .clip(RoundedCornerShape(50))
            .background(
                Brush.horizontalGradient(
                    listOf(
                        Color(0xFFFF6B2C).copy(alpha = 0.22f + intensity * 0.14f),
                        Color(0xFFFFB703).copy(alpha = 0.18f + intensity * 0.12f),
                    ),
                ),
            )
            .border(1.dp, Color(0xFFFF8C42).copy(alpha = 0.45f), RoundedCornerShape(50))
            .clickable(onClick = onClick)
            .padding(start = 6.dp, end = 12.dp, top = 4.dp, bottom = 4.dp),
    ) {
        Box(contentAlignment = Alignment.Center, modifier = Modifier.size(34.dp)) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val w = size.width
                val h = size.height
                val wave = sin(flicker) * 2.2f
                val flamePath = Path().apply {
                    moveTo(w * 0.50f, h * (0.04f - intensity * 0.03f) + wave * 0.5f)
                    cubicTo(w * 0.90f, h * 0.28f, w * 0.96f, h * 0.78f, w * 0.50f, h * 0.96f)
                    cubicTo(w * 0.04f, h * 0.78f, w * 0.10f, h * 0.28f, w * 0.50f, h * (0.04f - intensity * 0.03f) + wave * 0.5f)
                    close()
                }
                drawPath(
                    flamePath,
                    Brush.verticalGradient(listOf(Color(0xFFFFD166), Color(0xFFFF6B2C), Color(0xFFE63946))),
                )
            }
            SwaraPetAvatar(
                species = profile.species,
                stage = profile.stage,
                growthScale = 0.72f,
                isPlaying = true,
                isChilly = false,
                outfit = profile.outfit,
                interactive = false,
                size = 24.dp,
            )
        }
        Text(
            text = "$days Hari",
            color = Color(0xFFFF8C42),
            fontSize = 13.sp,
            fontWeight = FontWeight.ExtraBold,
        )
    }
}

/**
 * Interactive Visual Pet Share Card Editor (renders PNG story card like "Bagikan musik").
 */
@Composable
fun SwaraPetVisualShareDialog(
    profile: SwaraPetProfile,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val themes = remember {
        listOf(
            Triple("Aurora", listOf(Color(0xFF1E1B4B), Color(0xFF6D28D9), Color(0xFFEC4899)), listOf(0xFF1E1B4B.toInt(), 0xFFEC4899.toInt())),
            Triple("Midnight", listOf(Color(0xFF0B0E14), Color(0xFF1E293B), Color(0xFF0F172A)), listOf(0xFF0B0E14.toInt(), 0xFF1E293B.toInt())),
            Triple("Sunset", listOf(Color(0xFF451A03), Color(0xFFEA580C), Color(0xFFF59E0B)), listOf(0xFF451A03.toInt(), 0xFFF59E0B.toInt())),
            Triple("Pastel", listOf(Color(0xFF3B0764), Color(0xFFA855F7), Color(0xFF38BDF8)), listOf(0xFF3B0764.toInt(), 0xFF38BDF8.toInt())),
        )
    }
    var selectedTheme by remember { mutableIntStateOf(0) }
    val active = themes[selectedTheme]

    Dialog(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(28.dp))
                .background(Color(0xFF14171F))
                .border(1.dp, Color.White.copy(alpha = 0.14f), RoundedCornerShape(28.dp))
                .padding(18.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("Bagikan Kartu Swara Pet", color = Color.White, fontSize = 17.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                IconButton(onClick = onDismiss, modifier = Modifier.size(32.dp)) {
                    Icon(Icons.Rounded.Close, contentDescription = null, tint = Color.White.copy(alpha = 0.7f))
                }
            }

            // Story Card Preview
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(270.dp)
                    .clip(RoundedCornerShape(24.dp))
                    .background(Brush.linearGradient(active.second))
                    .border(1.dp, Color.White.copy(alpha = 0.22f), RoundedCornerShape(24.dp))
                    .padding(20.dp),
            ) {
                Column(
                    modifier = Modifier.fillMaxSize(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        "SWARA PET SANCTUARY",
                        color = Color.White.copy(alpha = 0.72f),
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 1.6.sp,
                    )
                    SwaraPetAvatar(
                        species = profile.species,
                        stage = profile.stage,
                        growthScale = profile.growthScale,
                        isPlaying = true,
                        isHappy = true,
                        isChilly = false,
                        outfit = profile.outfit,
                        interactive = false,
                        size = 118.dp,
                    )
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(profile.name, color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.ExtraBold)
                        Text(
                            "Level ${profile.level} • ${profile.stage.name} • ${profile.streakDays.coerceAtLeast(1)} Hari Runtunan",
                            color = Color.White.copy(alpha = 0.85f),
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Medium,
                        )
                    }
                }
            }

            // Theme selector pills
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                themes.forEachIndexed { idx, (label, colors, _) ->
                    val isSelected = idx == selectedTheme
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .weight(1f)
                            .height(34.dp)
                            .clip(RoundedCornerShape(50))
                            .background(Brush.horizontalGradient(colors))
                            .border(if (isSelected) 2.dp else 1.dp, if (isSelected) Color.White else Color.White.copy(alpha = 0.25f), RoundedCornerShape(50))
                            .clickable { selectedTheme = idx },
                    ) {
                        Text(label, color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(46.dp)
                    .clip(RoundedCornerShape(50))
                    .background(Color.White)
                    .clickable {
                        sharePetVisualCardPng(context, profile, active.third[0], active.third[1])
                        onDismiss()
                    },
            ) {
                Icon(Icons.Rounded.Share, contentDescription = null, tint = Color.Black, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text("Bagikan Gambar Kartu", color = Color.Black, fontSize = 14.sp, fontWeight = FontWeight.Bold)
            }
        }
    }
}

private fun sharePetVisualCardPng(
    context: Context,
    profile: SwaraPetProfile,
    startColor: Int,
    endColor: Int,
) {
    runCatching {
        val w = 1080
        val h = 1350
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val c = android.graphics.Canvas(bmp)
        val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(0f, 0f, w.toFloat(), h.toFloat(), startColor, endColor, Shader.TileMode.CLAMP)
        }
        c.drawRect(0f, 0f, w.toFloat(), h.toFloat(), bgPaint)

        // Glowing pet orb
        val orbPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0x33FFFFFF }
        c.drawCircle(w / 2f, h * 0.45f, 230f, orbPaint)
        val bodyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFFF472B6.toInt() }
        c.drawCircle(w / 2f, h * 0.45f, 165f, bodyPaint)
        val eyePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFF111827.toInt() }
        c.drawCircle(w / 2f - 54f, h * 0.43f, 20f, eyePaint)
        c.drawCircle(w / 2f + 54f, h * 0.43f, 20f, eyePaint)

        val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xFFFFFFFF.toInt()
            textSize = 72f
            isFakeBoldText = true
            textAlign = Paint.Align.CENTER
        }
        val subPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xDDFFFFFF.toInt()
            textSize = 40f
            textAlign = Paint.Align.CENTER
        }
        val brandPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xBBFFFFFF.toInt()
            textSize = 32f
            isFakeBoldText = true
            textAlign = Paint.Align.CENTER
        }
        c.drawText("SWARA PET SANCTUARY", w / 2f, 150f, brandPaint)
        c.drawText(profile.name, w / 2f, h * 0.74f, titlePaint)
        c.drawText("Level ${profile.level} • ${profile.streakDays.coerceAtLeast(1)} Hari Runtunan Musik", w / 2f, h * 0.80f, subPaint)
        c.drawText("swaraapp.my.id", w / 2f, h * 0.91f, brandPaint)

        val outDir = File(context.cacheDir, "shared_pet").apply { mkdirs() }
        val file = File(outDir, "swara_pet_card.png")
        FileOutputStream(file).use { bmp.compress(Bitmap.CompressFormat.PNG, 95, it) }
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.FileProvider", file)
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "image/png"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_TEXT, "Swara Pet-ku ${profile.name} (Lv.${profile.level}) di Swara! https://swaraapp.my.id")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(intent, "Bagikan Kartu Swara Pet"))
    }
}
