// SwaraSettingsHeaderCards.kt — Swara v2.4.0 Top Google Drive Card, Kaca Swara & Cahaya Sampul, Tanya Swara Entry
package com.swara.music.ui.screens.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.CloudSync
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material3.Icon
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.navigation.NavController
import com.swara.music.backup.CloudBackupStep
import com.swara.music.backup.CloudKind
import com.swara.music.constants.AmbientGlowModeKey
import com.swara.music.constants.SwaraGlassClarityKey
import com.swara.music.constants.SwaraGlassModeKey
import com.swara.music.ui.component.LocalMenuState
import com.swara.music.ui.screens.assistant.showTanyaSwaraSheet
import com.swara.music.ui.screens.settings.integrations.backup.BackupRoute
import com.swara.music.ui.theme.activeSwaraFontFamily
import com.swara.music.ui.theme.rememberSwaraPalette
import com.swara.music.utils.rememberPreference
import com.swara.music.viewmodels.CloudBackupViewModel

@Composable
internal fun SwaraSettingsOverviewCards(
    navController: NavController,
    openRoute: (String) -> Unit,
) {
    val pal = rememberSwaraPalette()
    val font = activeSwaraFontFamily()
    val menuState = LocalMenuState.current
    val backupVm: CloudBackupViewModel = hiltViewModel()
    val account by backupVm.account.collectAsState()
    val step by backupVm.step.collectAsState()
    val busy = step != CloudBackupStep.Idle
    val driveConnected = account?.kind == CloudKind.GoogleDrive

    val (glassMode, setGlassMode) = rememberPreference(SwaraGlassModeKey, defaultValue = "glass")
    val (glassClarity, setGlassClarity) = rememberPreference(SwaraGlassClarityKey, defaultValue = 0.55f)
    val (glowMode, setGlowMode) = rememberPreference(AmbientGlowModeKey, defaultValue = "subtle")

    val cardBg = if (pal.isLight) Color.White.copy(alpha = 0.90f) else pal.card.copy(alpha = 0.88f)

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        // 1. Top Google Drive 1-File Cloud Sync Card
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(24.dp))
                .background(cardBg)
                .border(1.dp, pal.cardBorder, RoundedCornerShape(24.dp))
                .clickable { openRoute(BackupRoute) }
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(42.dp)
                        .clip(CircleShape)
                        .background(
                            if (driveConnected) Color(0xFF10B981).copy(alpha = 0.16f)
                            else pal.cardElevated,
                        ),
                ) {
                    Icon(
                        imageVector = if (driveConnected) Icons.Rounded.CloudDone else Icons.Rounded.CloudSync,
                        contentDescription = null,
                        tint = if (driveConnected) Color(0xFF10B981) else pal.textPrimary,
                        modifier = Modifier.size(21.dp),
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Cadangan Google Drive",
                        fontFamily = font,
                        fontWeight = FontWeight.Bold,
                        fontSize = 15.5.sp,
                        color = pal.textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = if (driveConnected) {
                            account?.name?.takeIf { it.isNotBlank() }?.let { "$it · 1 File Sinkronisasi Otomatis" } ?: "Terhubung · 1 File Sinkronisasi Otomatis"
                        } else {
                            "Belum terhubung · Ketuk untuk masuk Google Drive"
                        },
                        fontFamily = font,
                        fontSize = 12.sp,
                        color = pal.textSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }

            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(999.dp))
                        .background(pal.accentBg)
                        .clickable(enabled = !busy) {
                            if (driveConnected) backupVm.backUpNow()
                            else openRoute(BackupRoute)
                        }
                        .padding(vertical = 10.dp),
                ) {
                    Text(
                        text = if (busy) "Memproses..." else if (driveConnected) "Cadangkan" else "Hubungkan",
                        fontFamily = font,
                        fontWeight = FontWeight.Bold,
                        fontSize = 13.sp,
                        color = pal.accentText,
                    )
                }
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(999.dp))
                        .background(pal.cardElevated)
                        .border(1.dp, pal.cardBorder, RoundedCornerShape(999.dp))
                        .clickable(enabled = !busy) { openRoute(BackupRoute) }
                        .padding(vertical = 10.dp),
                ) {
                    Text(
                        text = "Pulihkan",
                        fontFamily = font,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 13.sp,
                        color = pal.textPrimary,
                    )
                }
            }
        }

        // 2. Asisten "Tanya Swara" Entry Card (100% Lokal & Gratis)
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(22.dp))
                .background(
                    Brush.horizontalGradient(
                        if (pal.isLight) {
                            listOf(Color(0xFFEEF2FF), Color(0xFFFDF2F8))
                        } else {
                            listOf(Color(0xFF1E1B4B), Color(0xFF3B0764))
                        },
                    ),
                )
                .border(1.dp, pal.cardBorder, RoundedCornerShape(22.dp))
                .clickable { menuState.showTanyaSwaraSheet(navController) }
                .padding(horizontal = 16.dp, vertical = 14.dp),
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(Brush.linearGradient(listOf(Color(0xFF6366F1), Color(0xFFEC4899)))),
            ) {
                Icon(
                    imageVector = Icons.Rounded.AutoAwesome,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(20.dp),
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Tanya Swara",
                    fontFamily = font,
                    fontWeight = FontWeight.Bold,
                    fontSize = 15.5.sp,
                    color = pal.textPrimary,
                )
                Text(
                    text = "Asisten musik lokal · Timer tidur, playlist instan & statistik",
                    fontFamily = font,
                    fontSize = 12.sp,
                    color = pal.textSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }

        // 3. Kaca Swara (Liquid Glass) & Cahaya Sampul (Top & Bottom Only) Control Card
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(24.dp))
                .background(cardBg)
                .border(1.dp, pal.cardBorder, RoundedCornerShape(24.dp))
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Layers,
                    contentDescription = null,
                    tint = pal.textPrimary,
                    modifier = Modifier.size(20.dp),
                )
                Text(
                    text = "Kaca Swara & Cahaya Sampul",
                    fontFamily = font,
                    fontWeight = FontWeight.Bold,
                    fontSize = 15.sp,
                    color = pal.textPrimary,
                )
            }

            // Gaya Permukaan: Kaca vs Padat
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                SwaraSegmentChip(
                    label = "Kaca (Liquid Glass)",
                    selected = glassMode != "solid",
                    onClick = { setGlassMode("glass") },
                    modifier = Modifier.weight(1f),
                )
                SwaraSegmentChip(
                    label = "Padat",
                    selected = glassMode == "solid",
                    onClick = { setGlassMode("solid") },
                    modifier = Modifier.weight(1f),
                )
            }

            if (glassMode != "solid") {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Row(
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text("Bening", fontFamily = font, fontSize = 11.5.sp, color = pal.textSecondary)
                        Text(
                            text = "Kejernihan Kaca · ${(glassClarity * 100).toInt()}%",
                            fontFamily = font,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 11.5.sp,
                            color = pal.textPrimary,
                        )
                        Text("Buram", fontFamily = font, fontSize = 11.5.sp, color = pal.textSecondary)
                    }
                    Slider(
                        value = glassClarity,
                        onValueChange = { setGlassClarity(it) },
                        valueRange = 0f..1f,
                        colors = SliderDefaults.colors(
                            thumbColor = pal.textPrimary,
                            activeTrackColor = pal.textPrimary,
                            inactiveTrackColor = pal.cardBorder,
                        ),
                    )
                }
            }

            // Cahaya Sampul (Hanya Atas & Bawah)
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = "Cahaya Sampul (Atas & Bawah Layar)",
                    fontFamily = font,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 12.5.sp,
                    color = pal.textSecondary,
                )
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    SwaraSegmentChip(
                        label = "Mati",
                        selected = glowMode == "off",
                        onClick = { setGlowMode("off") },
                        modifier = Modifier.weight(1f),
                    )
                    SwaraSegmentChip(
                        label = "Tipis",
                        selected = glowMode == "subtle",
                        onClick = { setGlowMode("subtle") },
                        modifier = Modifier.weight(1f),
                    )
                    SwaraSegmentChip(
                        label = "Penuh",
                        selected = glowMode == "full",
                        onClick = { setGlowMode("full") },
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }
    }
}

@Composable
private fun SwaraSegmentChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val pal = rememberSwaraPalette()
    val font = activeSwaraFontFamily()
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .clip(RoundedCornerShape(999.dp))
            .background(if (selected) pal.accentBg else pal.cardElevated)
            .border(
                width = 1.dp,
                color = if (selected) Color.Transparent else pal.cardBorder,
                shape = RoundedCornerShape(999.dp),
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 8.dp),
    ) {
        Text(
            text = label,
            fontFamily = font,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            fontSize = 12.sp,
            color = if (selected) pal.accentText else pal.textPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}
