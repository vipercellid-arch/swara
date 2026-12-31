// PathChangeSheet.kt — Swara v2.4.0 Full-Height Dotted-Grid Channel Switcher + Stable Confirm Dialog + Admin PIN Gate

package com.swara.music.ui.screens.update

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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Verified
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.swara.music.BuildConfig
import com.swara.music.R
import com.swara.music.ui.component.PopupSheetState
import com.swara.music.ui.component.TopToaster
import com.swara.music.ui.component.sheetHandleRoom
import com.swara.music.ui.theme.SwaraThemeState
import com.swara.music.ui.theme.activeSwaraFontFamily
import com.swara.music.ui.theme.rememberSwaraPalette

/** Panel Ubah Jalur (Stabil <-> Beta/Nightly) dengan pola dotted-grid penuh sampai bawah (Dark & Light). */
fun PopupSheetState.showPathChangeSheet(toNightly: Boolean, onConfirm: () -> Unit) {
    val popup = this
    val sheetBg = if (SwaraThemeState.isLight) Color(0xFFF5F7FA) else Color(0xFF141416)

    if (!toNightly) {
        // Kembali ke Stabil: dotted-grid penuh hingga dasar sheet + dialog konfirmasi eksplisit
        show(
            fullBleed = true,
            topFade = false,
            surface = sheetBg,
        ) {
            val pal = rememberSwaraPalette()
            val font = activeSwaraFontFamily()
            var showStableConfirmDialog by remember { mutableStateOf(false) }

            Box(modifier = Modifier.fillMaxWidth()) {
                SwaraDottedGridBackdrop(modifier = Modifier.matchParentSize())

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState())
                        .navigationBarsPadding()
                        .padding(horizontal = 22.dp)
                        .padding(top = sheetHandleRoom() + 12.dp, bottom = 26.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    PathChangeHeaderCard(toNightly = false)

                    Spacer(Modifier.height(4.dp))

                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(999.dp))
                            .background(pal.accentBg)
                            .clickable { showStableConfirmDialog = true }
                            .padding(vertical = 14.dp),
                    ) {
                        Text(
                            text = "Kembali ke Jalur Stabil",
                            fontFamily = font,
                            fontWeight = FontWeight.Bold,
                            fontSize = 14.5.sp,
                            color = pal.accentText,
                        )
                    }

                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(999.dp))
                            .background(pal.card)
                            .border(1.dp, pal.cardBorder, RoundedCornerShape(999.dp))
                            .clickable { popup.dismiss() }
                            .padding(vertical = 14.dp),
                    ) {
                        Text(
                            text = stringResource(R.string.channel_no),
                            fontFamily = font,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 14.5.sp,
                            color = pal.textPrimary,
                        )
                    }
                }
            }

            if (showStableConfirmDialog) {
                AlertDialog(
                    onDismissRequest = { showStableConfirmDialog = false },
                    containerColor = pal.card,
                    titleContentColor = pal.textPrimary,
                    textContentColor = pal.textSecondary,
                    title = {
                        Text(
                            text = "Kembali ke Jalur Stabil?",
                            fontFamily = font,
                            fontWeight = FontWeight.Bold,
                            fontSize = 18.sp,
                            color = pal.textPrimary,
                        )
                    },
                    text = {
                        Text(
                            text = "Apakah kamu yakin ingin kembali ke jalur rilis stabil?",
                            fontFamily = font,
                            fontSize = 14.sp,
                            color = pal.textSecondary,
                        )
                    },
                    confirmButton = {
                        TextButton(
                            onClick = {
                                showStableConfirmDialog = false
                                onConfirm()
                                TopToaster.show(
                                    text = "Beralih ke saluran Rilis Stabil",
                                    iconRes = R.drawable.ic_mochy_mark,
                                )
                                popup.dismiss()
                            },
                        ) {
                            Text(
                                text = "Ya, Kembali ke Stabil",
                                fontFamily = font,
                                fontWeight = FontWeight.Bold,
                                color = pal.textPrimary,
                            )
                        }
                    },
                    dismissButton = {
                        TextButton(onClick = { showStableConfirmDialog = false }) {
                            Text(
                                text = "Batal",
                                fontFamily = font,
                                color = pal.textSecondary,
                            )
                        }
                    },
                )
            }
        }
        return
    }

    // Admin PIN Gate (160810) untuk masuk ke program Beta / Nightly (full dotted-grid hingga dasar sheet)
    show(
        fullBleed = true,
        topFade = false,
        surface = sheetBg,
    ) {
        val pal = rememberSwaraPalette()
        val font = activeSwaraFontFamily()
        var pinInput by remember { mutableStateOf("") }
        var pinError by remember { mutableStateOf<String?>(null) }

        Box(modifier = Modifier.fillMaxWidth()) {
            SwaraDottedGridBackdrop(modifier = Modifier.matchParentSize())

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .navigationBarsPadding()
                    .padding(horizontal = 22.dp)
                    .padding(top = sheetHandleRoom() + 12.dp, bottom = 26.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                PathChangeHeaderCard(toNightly = true)

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(22.dp))
                        .background(pal.card)
                        .border(1.dp, pal.cardBorder, RoundedCornerShape(22.dp))
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Text(
                        text = "Verifikasi PIN Admin (Beta / Nightly)",
                        fontFamily = font,
                        color = pal.textPrimary,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        text = "Masukkan PIN Admin 6 digit untuk mengaktifkan saluran uji coba Beta/Nightly.",
                        fontFamily = font,
                        color = pal.textSecondary,
                        fontSize = 12.5.sp,
                        lineHeight = 17.sp,
                    )
                    OutlinedTextField(
                        value = pinInput,
                        onValueChange = { raw ->
                            pinInput = raw.filter { it.isDigit() }.take(8)
                            pinError = null
                        },
                        singleLine = true,
                        placeholder = {
                            Text(
                                "Masukkan PIN Admin",
                                fontFamily = font,
                                color = pal.textMuted,
                            )
                        },
                        visualTransformation = PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                        isError = pinError != null,
                        shape = RoundedCornerShape(16.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedTextColor = pal.textPrimary,
                            unfocusedTextColor = pal.textPrimary,
                            focusedBorderColor = pal.textPrimary,
                            unfocusedBorderColor = pal.cardBorder,
                            errorBorderColor = Color(0xFFE57373),
                            cursorColor = pal.textPrimary,
                            focusedContainerColor = pal.cardElevated,
                            unfocusedContainerColor = pal.cardElevated,
                        ),
                        modifier = Modifier.fillMaxWidth(),
                    )
                    if (pinError != null) {
                        Text(
                            text = pinError!!,
                            fontFamily = font,
                            color = Color(0xFFE57373),
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Medium,
                        )
                    }
                    Spacer(Modifier.height(2.dp))
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(999.dp))
                            .background(pal.accentBg)
                            .clickable {
                                if (pinInput.trim() == BuildConfig.ADMIN_BETA_PIN) {
                                    onConfirm()
                                    TopToaster.show(
                                        text = "PIN berhasil diverifikasi · Selamat bergabung di program Beta/Nightly!",
                                        iconRes = R.drawable.ic_mochy_mark,
                                    )
                                    popup.dismiss()
                                } else {
                                    pinError = "PIN Admin salah. Akses saluran Beta/Nightly hanya untuk penguji resmi."
                                }
                            }
                            .padding(vertical = 14.dp),
                    ) {
                        Text(
                            text = "Verifikasi & Aktifkan Nightly",
                            fontFamily = font,
                            fontWeight = FontWeight.Bold,
                            fontSize = 14.sp,
                            color = pal.accentText,
                        )
                    }
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(999.dp))
                            .background(pal.cardElevated)
                            .border(1.dp, pal.cardBorder, RoundedCornerShape(999.dp))
                            .clickable { popup.dismiss() }
                            .padding(vertical = 13.dp),
                    ) {
                        Text(
                            text = stringResource(R.string.channel_no),
                            fontFamily = font,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 14.sp,
                            color = pal.textPrimary,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun PathChangeHeaderCard(toNightly: Boolean) {
    val pal = rememberSwaraPalette()
    val font = activeSwaraFontFamily()
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(22.dp))
            .background(pal.card)
            .border(1.dp, pal.cardBorder, RoundedCornerShape(22.dp))
            .padding(18.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(44.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(pal.cardElevated)
                    .border(1.dp, pal.cardBorder, RoundedCornerShape(14.dp)),
            ) {
                Icon(
                    imageVector = if (toNightly) Icons.Rounded.Bolt else Icons.Rounded.Verified,
                    contentDescription = null,
                    tint = pal.textPrimary,
                    modifier = Modifier.size(22.dp),
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = if (toNightly) "Ubah Jalur ke Beta / Nightly" else "Kembali ke Jalur Stabil",
                    fontFamily = font,
                    fontWeight = FontWeight.Bold,
                    fontSize = 18.sp,
                    color = pal.textPrimary,
                )
                Text(
                    text = if (toNightly) "Saluran uji coba fitur terbaru Swara" else "Saluran rilis publik yang stabil",
                    fontFamily = font,
                    fontSize = 12.5.sp,
                    color = pal.textSecondary,
                )
            }
        }
        Text(
            text = stringResource(if (toNightly) R.string.channel_nightly_warning else R.string.channel_release_warning),
            fontFamily = font,
            fontSize = 13.5.sp,
            lineHeight = 19.sp,
            color = pal.textSecondary,
        )
    }
}

/** Pola latar belakang titik-titik khas halaman Profil Swara (titik putih di Dark, titik abu/hitam di Light). */
@Composable
private fun SwaraDottedGridBackdrop(modifier: Modifier = Modifier) {
    val isLight = SwaraThemeState.isLight
    val dotColor = if (isLight) Color(0xFF0F172A).copy(alpha = 0.12f) else Color.White.copy(alpha = 0.11f)
    Canvas(modifier = modifier.fillMaxSize()) {
        val spacing = 18.dp.toPx()
        val radius = 1.25.dp.toPx()
        var y = spacing / 2f
        while (y < size.height) {
            var x = spacing / 2f
            while (x < size.width) {
                drawCircle(color = dotColor, radius = radius, center = Offset(x, y))
                x += spacing
            }
            y += spacing
        }
    }
}
