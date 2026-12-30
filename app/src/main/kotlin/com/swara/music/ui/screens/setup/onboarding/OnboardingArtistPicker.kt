package com.swara.music.ui.screens.setup.onboarding

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.swara.music.constants.FavoriteArtistsSeedKey
import com.swara.music.ui.theme.InterFontFamily
import com.swara.music.ui.theme.rememberSwaraPalette
import com.swara.music.utils.rememberPreference

/**
 * Swara v2.3.0 — Panel Pilih Artis Favorit (Minimal 3 Artis) untuk Onboarding Awal.
 * Menyemai preferensi artis ke DataStore agar rekomendasi Beranda langsung personal.
 */
private val CuratedOnboardingArtists = listOf(
    "Tulus",
    "Nadin Amizah",
    "Hindia",
    "Sheila on 7",
    "Juicy Luicy",
    "Bernadya",
    "Sal Priadi",
    "Mahalini",
    "Tiara Andini",
    "Glenn Fredly",
    "Pamungkas",
    "Dewa 19",
    "Taylor Swift",
    "The Weeknd",
    "Billie Eilish",
    "Bruno Mars",
    "Coldplay",
    "Lauv",
    "Laufey",
    "BTS",
    "BLACKPINK",
    "NewJeans",
    "YOASOBI",
    "Fujii Kaze",
    "Arctic Monkeys",
    "Cigarettes After Sex",
    "SZA",
    "Frank Ocean",
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun OnboardingArtistPickerStep(
    onFinished: (Set<String>) -> Unit,
    onOpenImport: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val pal = rememberSwaraPalette()
    val (savedSeed, setSavedSeed) = rememberPreference(FavoriteArtistsSeedKey, "")
    var query by remember { mutableStateOf("") }
    var selected by remember(savedSeed) {
        mutableStateOf(
            savedSeed.split("|").map { it.trim() }.filter { it.isNotBlank() }.toSet(),
        )
    }

    val filtered = remember(query) {
        val q = query.trim().lowercase()
        if (q.isEmpty()) CuratedOnboardingArtists
        else CuratedOnboardingArtists.filter { it.lowercase().contains(q) }
    }
    val canFinish = selected.size >= 3

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(pal.bg)
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(horizontal = 20.dp, vertical = 16.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "Pilih Artis Favoritmu",
                fontFamily = InterFontFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 24.sp,
                color = pal.textPrimary,
            )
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
        Spacer(Modifier.height(6.dp))
        Text(
            text = "Pilih minimal 3 artis agar Beranda Swara langsung sesuai seleramu.",
            fontFamily = InterFontFamily,
            fontSize = 13.5.sp,
            color = pal.textSecondary,
        )
        Spacer(Modifier.height(14.dp))
        OutlinedTextField(
            value = query,
            onValueChange = { query = it },
            singleLine = true,
            placeholder = { Text("Cari artis Indonesia atau global...", fontSize = 13.sp) },
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier.fillMaxWidth(),
        )
        Spacer(Modifier.height(16.dp))
        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState()),
        ) {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                filtered.forEach { artist ->
                    val isPicked = artist in selected
                    val bg by animateColorAsState(
                        targetValue = if (isPicked) pal.accentBg else pal.card,
                        animationSpec = tween(160),
                        label = "artistChipBg",
                    )
                    val borderCol = if (isPicked) pal.accentBg else pal.cardBorder
                    Box(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(bg)
                            .border(1.dp, borderCol, CircleShape)
                            .clickable {
                                selected = if (isPicked) selected - artist else selected + artist
                            }
                            .padding(horizontal = 16.dp, vertical = 10.dp),
                    ) {
                        Text(
                            text = artist,
                            fontFamily = InterFontFamily,
                            fontWeight = if (isPicked) FontWeight.Bold else FontWeight.Medium,
                            fontSize = 13.5.sp,
                            color = if (isPicked) pal.accentText else pal.textPrimary,
                        )
                    }
                }
            }
            Spacer(Modifier.height(24.dp))
        }
        Spacer(Modifier.height(12.dp))
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .background(if (canFinish) pal.accentBg else pal.cardElevated)
                .clickable(enabled = canFinish) {
                    setSavedSeed(selected.joinToString("|"))
                    onFinished(selected)
                }
                .padding(vertical = 15.dp),
        ) {
            Text(
                text = if (canFinish) {
                    "Selesai & Masuk Beranda (${selected.size} dipilih)"
                } else {
                    "Pilih minimal 3 artis (${selected.size}/3)"
                },
                fontFamily = InterFontFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 14.5.sp,
                color = if (canFinish) pal.accentText else pal.textMuted,
            )
        }
    }
}
