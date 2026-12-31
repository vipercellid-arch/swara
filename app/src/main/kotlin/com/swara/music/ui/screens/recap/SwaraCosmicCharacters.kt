// SwaraCosmicCharacters.kt — Swara v2.4.0 8 Karakter Kosmik Pendengar Swara Wrap
package com.swara.music.ui.screens.recap

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.swara.music.ui.theme.InterFontFamily
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

enum class SwaraCosmicId {
    SANG_FAJAR,
    SANG_MATAHARI,
    SANG_KOMET,
    SANG_AURORA,
    SANG_SENJA,
    SANG_BINTANG,
    SANG_BULAN,
    SANG_GERHANA,
}

data class SwaraCosmicCharacter(
    val id: SwaraCosmicId,
    val name: String,
    val subtitle: String,
    val peakWindow: String,
    val description: String,
    val traits: List<String>,
    val primaryColor: Color,
    val secondaryColor: Color,
)

/**
 * Resolves one of Swara's 8 original Cosmic Characters based on the listener's peak hour (0..23).
 */
fun resolveCosmicCharacter(peakHour: Int): SwaraCosmicCharacter {
    val h = peakHour.coerceIn(0, 23)
    return when (h) {
        in 4..6 -> SwaraCosmicCharacter(
            id = SwaraCosmicId.SANG_FAJAR,
            name = "Sang Fajar",
            subtitle = "Penyambut Cahaya Pertama",
            peakWindow = "04:00 – 06:59",
            description = "Musikmu menyala sebelum dunia sepenuhnya terbangun. Tenang, segar, dan penuh harapan baru.",
            traits = listOf("Pembangun Hari", "Segar", "Konsisten"),
            primaryColor = Color(0xFFFF9E7D),
            secondaryColor = Color(0xFFFDE047),
        )
        in 7..11 -> SwaraCosmicCharacter(
            id = SwaraCosmicId.SANG_MATAHARI,
            name = "Sang Matahari",
            subtitle = "Energi Pagi yang Cerah",
            peakWindow = "07:00 – 11:59",
            description = "Deretan lagu favoritmu memancarkan semangat dan menjaga ritme pagimu tetap menyala.",
            traits = listOf("Penuh Energi", "Cerah", "Fokus Pagi"),
            primaryColor = Color(0xFFFBBF24),
            secondaryColor = Color(0xFFF97316),
        )
        in 12..14 -> SwaraCosmicCharacter(
            id = SwaraCosmicId.SANG_KOMET,
            name = "Sang Komet",
            subtitle = "Melaju Cepat di Puncak Hari",
            peakWindow = "12:00 – 14:59",
            description = "Ritme cepat dan tak terhentikan. Siang harimu selalu bergerak seiring beat musik yang dinamis.",
            traits = listOf("Ritme Cepat", "Produktif", "Dinamis"),
            primaryColor = Color(0xFF38BDF8),
            secondaryColor = Color(0xFF6366F1),
        )
        in 15..16 -> SwaraCosmicCharacter(
            id = SwaraCosmicId.SANG_AURORA,
            name = "Sang Aurora",
            subtitle = "Spektrum Warna Sore",
            peakWindow = "15:00 – 16:59",
            description = "Seleramu penuh warna dan imajinasi—selalu menemukan harmoni baru di sela-sela waktu sore.",
            traits = listOf("Kreatif", "Penjelajah", "Berwarna"),
            primaryColor = Color(0xFF2DD4BF),
            secondaryColor = Color(0xFFA855F7),
        )
        in 17..19 -> SwaraCosmicCharacter(
            id = SwaraCosmicId.SANG_SENJA,
            name = "Sang Senja",
            subtitle = "Penikmat Langit Keemasan",
            peakWindow = "17:00 – 19:59",
            description = "Sore menuju malam adalah ruang terbaikmu melepas penat dengan melodi hangat dan penuh nostalgia.",
            traits = listOf("Penikmat Sore", "Hangat", "Nostalgia"),
            primaryColor = Color(0xFFFB7185),
            secondaryColor = Color(0xFFF59E0B),
        )
        in 20..21 -> SwaraCosmicCharacter(
            id = SwaraCosmicId.SANG_BINTANG,
            name = "Sang Bintang",
            subtitle = "Harmoni Malam yang Tenang",
            peakWindow = "20:00 – 21:59",
            description = "Malam cerahmu terasa utuh bersama daftar putar yang rapi, nyaman, dan menenangkan pikiran.",
            traits = listOf("Harmonis", "Santai", "Malam Cerah"),
            primaryColor = Color(0xFF818CF8),
            secondaryColor = Color(0xFFFCD34D),
        )
        in 22..23, 0 -> SwaraCosmicCharacter(
            id = SwaraCosmicId.SANG_BULAN,
            name = "Sang Bulan",
            subtitle = "Penjaga Hening Tengah Malam",
            peakWindow = "22:00 – 00:59",
            description = "Saat dunia mulai sunyi, setiap lirik dan nada justru terasa paling dalam di telingamu.",
            traits = listOf("Tenang", "Mendalam", "Reflektif"),
            primaryColor = Color(0xFFC4B5FD),
            secondaryColor = Color(0xFF60A5FA),
        )
        else -> SwaraCosmicCharacter(
            id = SwaraCosmicId.SANG_GERHANA,
            name = "Sang Gerhana",
            subtitle = "Aura Misterius Dini Hari",
            peakWindow = "01:00 – 03:59",
            description = "Larut malam adalah panggung pribadimu—fokus total, hening, dan tenggelam sepenuhnya dalam musik.",
            traits = listOf("Larut Malam", "Misterius", "Fokus Total"),
            primaryColor = Color(0xFFF43F5E),
            secondaryColor = Color(0xFF7C3AED),
        )
    }
}

@Composable
fun SwaraCosmicEmblem(
    character: SwaraCosmicCharacter,
    size: Dp = 74.dp,
    modifier: Modifier = Modifier,
) {
    val c1 = character.primaryColor
    val c2 = character.secondaryColor
    Canvas(modifier = modifier.size(size)) {
        val cx = this.size.width / 2f
        val cy = this.size.height / 2f
        val r = this.size.minDimension * 0.34f

        // Soft glowing cosmic halo
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(c1.copy(alpha = 0.42f), c2.copy(alpha = 0.14f), Color.Transparent),
                center = Offset(cx, cy),
                radius = this.size.minDimension * 0.50f,
            ),
            radius = this.size.minDimension * 0.50f,
            center = Offset(cx, cy),
        )

        when (character.id) {
            SwaraCosmicId.SANG_MATAHARI -> {
                drawCircle(brush = Brush.linearGradient(listOf(c1, c2)), radius = r * 0.65f, center = Offset(cx, cy))
                for (i in 0 until 12) {
                    val angle = i * (2.0 * PI / 12.0)
                    val start = Offset(cx + (r * 0.85f * cos(angle)).toFloat(), cy + (r * 0.85f * sin(angle)).toFloat())
                    val end = Offset(cx + (r * 1.22f * cos(angle)).toFloat(), cy + (r * 1.22f * sin(angle)).toFloat())
                    drawLine(c1, start, end, strokeWidth = 3.2.dp.toPx(), cap = StrokeCap.Round)
                }
            }
            SwaraCosmicId.SANG_BULAN -> {
                drawCircle(brush = Brush.linearGradient(listOf(c1, c2)), radius = r * 0.92f, center = Offset(cx, cy))
                drawCircle(color = Color(0xFF141226), radius = r * 0.74f, center = Offset(cx + r * 0.42f, cy - r * 0.22f))
                drawCircle(color = Color.White.copy(alpha = 0.85f), radius = 2.4.dp.toPx(), center = Offset(cx + r * 0.72f, cy - r * 0.68f))
            }
            SwaraCosmicId.SANG_BINTANG -> {
                val star = Path().apply {
                    for (i in 0 until 8) {
                        val rad = if (i % 2 == 0) r * 1.15f else r * 0.36f
                        val a = i * (PI / 4.0) - PI / 2.0
                        val px = cx + (rad * cos(a)).toFloat()
                        val py = cy + (rad * sin(a)).toFloat()
                        if (i == 0) moveTo(px, py) else lineTo(px, py)
                    }
                    close()
                }
                drawPath(star, brush = Brush.linearGradient(listOf(c2, c1)))
                drawCircle(Color.White, radius = 3.dp.toPx(), center = Offset(cx, cy))
            }
            SwaraCosmicId.SANG_SENJA -> {
                drawArc(
                    brush = Brush.verticalGradient(listOf(c2, c1)),
                    startAngle = 180f,
                    sweepAngle = 180f,
                    useCenter = true,
                    topLeft = Offset(cx - r * 0.95f, cy - r * 0.55f),
                    size = Size(r * 1.9f, r * 1.9f),
                )
                drawLine(c1, Offset(cx - r * 1.15f, cy + r * 0.48f), Offset(cx + r * 1.15f, cy + r * 0.48f), strokeWidth = 3.dp.toPx(), cap = StrokeCap.Round)
                drawLine(c2.copy(alpha = 0.75f), Offset(cx - r * 0.78f, cy + r * 0.82f), Offset(cx + r * 0.78f, cy + r * 0.82f), strokeWidth = 2.5.dp.toPx(), cap = StrokeCap.Round)
            }
            SwaraCosmicId.SANG_KOMET -> {
                drawLine(
                    brush = Brush.linearGradient(listOf(Color.Transparent, c2, c1)),
                    start = Offset(cx - r * 1.1f, cy + r * 0.95f),
                    end = Offset(cx + r * 0.55f, cy - r * 0.45f),
                    strokeWidth = 7.dp.toPx(),
                    cap = StrokeCap.Round,
                )
                drawCircle(Color.White, radius = r * 0.42f, center = Offset(cx + r * 0.52f, cy - r * 0.42f))
                drawCircle(c1.copy(alpha = 0.65f), radius = r * 0.62f, center = Offset(cx + r * 0.52f, cy - r * 0.42f), style = Stroke(2.dp.toPx()))
            }
            SwaraCosmicId.SANG_AURORA -> {
                val wave1 = Path().apply {
                    moveTo(cx - r * 1.1f, cy + r * 0.35f)
                    cubicTo(cx - r * 0.4f, cy - r * 0.95f, cx + r * 0.35f, cy + r * 0.85f, cx + r * 1.1f, cy - r * 0.45f)
                }
                val wave2 = Path().apply {
                    moveTo(cx - r * 1.0f, cy + r * 0.65f)
                    cubicTo(cx - r * 0.3f, cy - r * 0.55f, cx + r * 0.45f, cy + r * 1.05f, cx + r * 1.05f, cy - r * 0.1f)
                }
                drawPath(wave1, brush = Brush.horizontalGradient(listOf(c1, c2)), style = Stroke(5.dp.toPx(), cap = StrokeCap.Round))
                drawPath(wave2, brush = Brush.horizontalGradient(listOf(c2.copy(alpha = 0.7f), c1.copy(alpha = 0.8f))), style = Stroke(3.2.dp.toPx(), cap = StrokeCap.Round))
            }
            SwaraCosmicId.SANG_GERHANA -> {
                drawCircle(
                    brush = Brush.sweepGradient(listOf(c1, c2, Color.White, c1)),
                    radius = r * 0.92f,
                    center = Offset(cx, cy),
                    style = Stroke(width = 4.2.dp.toPx()),
                )
                drawCircle(color = Color(0xFF0A0812), radius = r * 0.78f, center = Offset(cx, cy))
                drawCircle(color = Color.White, radius = 3.2.dp.toPx(), center = Offset(cx + r * 0.86f, cy - r * 0.32f))
            }
            SwaraCosmicId.SANG_FAJAR -> {
                drawArc(
                    brush = Brush.verticalGradient(listOf(c2, c1)),
                    startAngle = 180f,
                    sweepAngle = 180f,
                    useCenter = true,
                    topLeft = Offset(cx - r * 0.75f, cy - r * 0.35f),
                    size = Size(r * 1.5f, r * 1.5f),
                )
                for (i in 0..4) {
                    val a = PI + i * (PI / 4.0)
                    val s = Offset(cx + (r * 0.92f * cos(a)).toFloat(), cy + r * 0.35f + (r * 0.92f * sin(a)).toFloat())
                    val e = Offset(cx + (r * 1.24f * cos(a)).toFloat(), cy + r * 0.35f + (r * 1.24f * sin(a)).toFloat())
                    drawLine(c2, s, e, strokeWidth = 2.6.dp.toPx(), cap = StrokeCap.Round)
                }
                drawLine(c1, Offset(cx - r * 1.15f, cy + r * 0.48f), Offset(cx + r * 1.15f, cy + r * 0.48f), strokeWidth = 2.6.dp.toPx(), cap = StrokeCap.Round)
            }
        }
    }
}

@Composable
fun SwaraCosmicCharacterCard(
    character: SwaraCosmicCharacter,
    modifier: Modifier = Modifier,
    forceDark: Boolean = true,
) {
    val isLight = !forceDark && com.swara.music.ui.theme.SwaraThemeState.isLight
    val font = com.swara.music.ui.theme.activeSwaraFontFamily()
    val titleColor = if (isLight) Color(0xFF0F172A) else Color.White
    val subColor = if (isLight) Color(0xFF475569) else Color.White.copy(alpha = 0.78f)
    val descColor = if (isLight) Color(0xFF334155) else Color.White.copy(alpha = 0.84f)
    val bgBrush = if (isLight) {
        Brush.verticalGradient(
            listOf(
                Color.White.copy(alpha = 0.94f),
                character.primaryColor.copy(alpha = 0.14f),
            ),
        )
    } else {
        Brush.verticalGradient(
            listOf(
                character.primaryColor.copy(alpha = 0.22f),
                Color.White.copy(alpha = 0.08f),
            ),
        )
    }
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(24.dp))
            .background(bgBrush)
            .border(1.dp, character.primaryColor.copy(alpha = if (isLight) 0.40f else 0.48f), RoundedCornerShape(24.dp))
            .padding(horizontal = 16.dp, vertical = 14.dp),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.fillMaxWidth(),
        ) {
            SwaraCosmicEmblem(character = character, size = 64.dp)
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "KARAKTER MUSIKMU",
                    color = if (isLight) character.secondaryColor else character.primaryColor,
                    fontFamily = font,
                    fontWeight = FontWeight.Bold,
                    fontSize = 10.5.sp,
                    letterSpacing = 1.sp,
                )
                Text(
                    text = character.name,
                    color = titleColor,
                    fontFamily = font,
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 21.sp,
                )
                Text(
                    text = "${character.subtitle} · ${character.peakWindow}",
                    color = subColor,
                    fontFamily = font,
                    fontSize = 11.5.sp,
                )
            }
        }

        Spacer(Modifier.height(10.dp))

        Row(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier.fillMaxWidth(),
        ) {
            character.traits.forEach { trait ->
                Box(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(character.primaryColor.copy(alpha = if (isLight) 0.16f else 0.20f))
                        .border(1.dp, character.primaryColor.copy(alpha = 0.42f), CircleShape)
                        .padding(horizontal = 10.dp, vertical = 4.dp),
                ) {
                    Text(
                        text = trait,
                        color = titleColor,
                        fontFamily = font,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 11.sp,
                    )
                }
            }
        }

        Spacer(Modifier.height(8.dp))

        Text(
            text = character.description,
            color = descColor,
            fontFamily = font,
            fontSize = 12.5.sp,
            lineHeight = 17.5.sp,
            textAlign = TextAlign.Start,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}
