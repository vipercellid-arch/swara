package com.swara.music.ui.screens.profile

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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import com.swara.music.constants.InnerTubeCookieKey
import com.swara.music.constants.ProfilePicUriKey
import com.swara.music.constants.UsernameKey
import com.swara.music.ui.component.PopupSheetState
import com.swara.music.ui.screens.donate.showDonateSheet
import com.swara.music.ui.screens.update.showAboutSheet
import com.swara.music.utils.rememberPreference

/**
 * Menu Profil pojok kanan atas ala BitChord (bersih tanpa efek kartu/kotak 3D bertumpuk).
 */
fun PopupSheetState.showBitChordProfileMenu(
    onOpenProfile: () -> Unit,
    onOpenReplay: () -> Unit,
    onOpenYouTubeSignIn: () -> Unit,
    onOpenSettings: () -> Unit,
) {
    val popup = this
    show(
        fullBleed = false,
        topFade = false,
        frostedBlur = true,
    ) {
        val username by rememberPreference(UsernameKey, defaultValue = "Pendengar")
        val profilePic by rememberPreference(ProfilePicUriKey, defaultValue = "")
        val cookie by rememberPreference(InnerTubeCookieKey, defaultValue = "")
        val signedIn = cookie.isNotBlank()

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 22.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            // Header datar tanpa efek kartu
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 14.dp),
            ) {
                if (profilePic.isNotBlank()) {
                    AsyncImage(
                        model = profilePic,
                        contentDescription = username,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .size(52.dp)
                            .clip(CircleShape)
                            .border(1.dp, Color.White.copy(alpha = 0.22f), CircleShape),
                    )
                } else {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(52.dp)
                            .clip(CircleShape)
                            .background(Color(0xFFD98A4E).copy(alpha = 0.22f)),
                    ) {
                        Text(
                            text = username.firstOrNull()?.uppercase() ?: "S",
                            color = Color(0xFFD98A4E),
                            fontSize = 20.sp,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }
                Spacer(Modifier.width(14.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = username.ifBlank { "Pendengar" },
                        color = Color.White,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        text = if (signedIn) "Akun Google (YouTube Music) terhubung" else "Belum masuk akun Google",
                        color = if (signedIn) Color(0xFF4ADE80) else Color.White.copy(alpha = 0.56f),
                        fontSize = 12.5.sp,
                    )
                }
            }

            ProfileMenuRow("Swara Replay (Wrap)", "Lihat rangkuman musik bergaya story") {
                popup.dismiss()
                onOpenReplay()
            }
            ProfileMenuRow(
                if (signedIn) "Kelola Akun Google" else "Masuk Akun Google (YouTube)",
                "Sinkronisasi library & rekomendasi langsung",
            ) {
                popup.dismiss()
                onOpenYouTubeSignIn()
            }
            ProfileMenuRow("Halaman Profil", "Statistik dengar & identitas akun") {
                popup.dismiss()
                onOpenProfile()
            }
            ProfileMenuRow("Pengaturan", "Gaya UI, audio, lirik & penyimpanan") {
                popup.dismiss()
                onOpenSettings()
            }
            Spacer(Modifier.height(6.dp))
            ProfileMenuRow("Dukung Swara (Donasi)", "QRIS resmi pengembangan aplikasi") {
                popup.showDonateSheet()
            }
            ProfileMenuRow("Tentang Swara", "Versi, pembaruan & info Xelvyn") {
                popup.showAboutSheet()
            }
        }
    }
}

@Composable
private fun ProfileMenuRow(
    title: String,
    subtitle: String,
    onClick: () -> Unit,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 12.dp),
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                color = Color.White,
                fontSize = 15.sp,
                fontWeight = FontWeight.SemiBold,
            )
            Text(
                text = subtitle,
                color = Color.White.copy(alpha = 0.56f),
                fontSize = 12.sp,
            )
        }
        Text(
            text = "›",
            color = Color.White.copy(alpha = 0.4f),
            fontSize = 20.sp,
        )
    }
}
