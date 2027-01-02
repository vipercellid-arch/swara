// OnboardingCloudRestoreSheet.kt — Swara v2.3.6 Pemulihan Cadangan Google Drive saat Onboarding

package com.swara.music.ui.screens.setup.onboarding

import android.app.Activity
import android.text.format.DateUtils
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.CloudDownload
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import com.swara.music.backup.CloudBackupStep
import com.swara.music.backup.GoogleDriveAuth
import com.swara.music.backup.GoogleDriveAuthResult
import com.swara.music.ui.component.isSwaraIndonesian
import com.swara.music.ui.component.swaraLiquidGlass
import com.swara.music.ui.screens.settings.storage.formatSize
import com.swara.music.ui.theme.activeSwaraFontFamily
import com.swara.music.ui.theme.rememberSwaraPalette
import com.swara.music.viewmodels.CloudBackupList
import com.swara.music.viewmodels.CloudBackupViewModel
import kotlinx.coroutines.launch

@Composable
fun OnboardingCloudRestoreSheet(
    onDismiss: () -> Unit,
    viewModel: CloudBackupViewModel = hiltViewModel(),
) {
    BackHandler(onBack = onDismiss)
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val pal = rememberSwaraPalette()
    val font = activeSwaraFontFamily()

    val account by viewModel.account.collectAsState()
    val step by viewModel.step.collectAsState()
    val backups by viewModel.backups.collectAsState()
    var signingIn by remember { mutableStateOf(false) }

    val consentLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartIntentSenderForResult(),
    ) { result ->
        scope.launch {
            signingIn = true
            when (val res = if (result.resultCode == Activity.RESULT_OK) {
                GoogleDriveAuth.handleConsentResult(context, result.data)
            } else {
                GoogleDriveAuthResult.Failed("Login Google Drive dibatalkan.")
            }) {
                is GoogleDriveAuthResult.Authorized -> {
                    viewModel.connectGoogleDrive(res.email, res.accessToken)
                    val greetingName = res.email.substringBefore('@')
                        .replace('.', ' ').replace('_', ' ')
                        .split(' ').firstOrNull { it.isNotBlank() }
                        ?.replaceFirstChar { it.uppercase() } ?: "Sobat"
                    Toast.makeText(context, "Selamat datang kembali, $greetingName!", Toast.LENGTH_SHORT).show()
                }
                is GoogleDriveAuthResult.Failed -> {
                    Toast.makeText(context, res.message, Toast.LENGTH_LONG).show()
                }
                is GoogleDriveAuthResult.NeedsConsent -> Unit
            }
            signingIn = false
        }
    }

    LaunchedEffect(account) {
        if (account != null) {
            viewModel.loadBackups()
        }
    }

    fun startGoogleSignIn() {
        if (signingIn) return
        scope.launch {
            signingIn = true
            when (val res = GoogleDriveAuth.authorize(context)) {
                is GoogleDriveAuthResult.Authorized -> {
                    viewModel.connectGoogleDrive(res.email, res.accessToken)
                    val greetingName = res.email.substringBefore('@')
                        .replace('.', ' ').replace('_', ' ')
                        .split(' ').firstOrNull { it.isNotBlank() }
                        ?.replaceFirstChar { it.uppercase() } ?: "Sobat"
                    Toast.makeText(context, "Selamat datang kembali, $greetingName!", Toast.LENGTH_SHORT).show()
                }
                is GoogleDriveAuthResult.NeedsConsent -> {
                    runCatching {
                        consentLauncher.launch(IntentSenderRequest.Builder(res.pendingIntent).build())
                    }.onFailure {
                        Toast.makeText(context, "Tidak bisa membuka dialog izin Google.", Toast.LENGTH_LONG).show()
                    }
                }
                is GoogleDriveAuthResult.Failed -> {
                    Toast.makeText(context, res.message, Toast.LENGTH_LONG).show()
                }
            }
            signingIn = false
        }
    }

    val isRestoring = step != CloudBackupStep.Idle

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(pal.bg)
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(horizontal = 20.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Login dengan Akun Google",
                    fontFamily = font,
                    fontWeight = FontWeight.Bold,
                    fontSize = 20.sp,
                    color = pal.textPrimary,
                )
                Text(
                    text = "Masuk ke Akun Swara untuk memulihkan pustaka, playlist, Swara Pet, statistik, & pengaturanmu secara otomatis.",
                    fontFamily = font,
                    fontSize = 12.5.sp,
                    lineHeight = 17.sp,
                    color = pal.textSecondary,
                )
            }
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(36.dp)
                    .clip(CircleShape)
                    .background(pal.cardElevated)
                    .border(1.dp, pal.cardBorder, CircleShape)
                    .clickable(enabled = !isRestoring, onClick = onDismiss),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = "Tutup",
                    tint = pal.textPrimary,
                    modifier = Modifier.size(18.dp),
                )
            }
        }

        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (account == null) {
                // Belum login Google Drive
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(22.dp))
                        .background(pal.card)
                        .border(1.dp, pal.cardBorder, RoundedCornerShape(22.dp))
                        .padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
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
                                .background(pal.cardElevated),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.CloudDownload,
                                contentDescription = null,
                                tint = pal.textPrimary,
                                modifier = Modifier.size(22.dp),
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Hubungkan Google Drive",
                                fontFamily = font,
                                fontWeight = FontWeight.Bold,
                                fontSize = 15.5.sp,
                                color = pal.textPrimary,
                            )
                            Text(
                                text = "Swara hanya membaca folder cadangan pribadimu.",
                                fontFamily = font,
                                fontSize = 12.5.sp,
                                color = pal.textSecondary,
                            )
                        }
                    }

                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .background(pal.accentBg)
                            .clickable(enabled = !signingIn) { startGoogleSignIn() }
                            .padding(vertical = 13.dp),
                    ) {
                        if (signingIn) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(18.dp),
                                strokeWidth = 2.dp,
                                color = pal.accentText,
                            )
                        } else {
                            Text(
                                text = "Masuk dengan Google",
                                fontFamily = font,
                                fontWeight = FontWeight.Bold,
                                fontSize = 14.sp,
                                color = pal.accentText,
                            )
                        }
                    }
                }
            } else {
                // Sudah login Google Drive — tampilkan daftar cadangan
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(18.dp))
                        .background(pal.card)
                        .border(1.dp, pal.cardBorder, RoundedCornerShape(18.dp))
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.CloudDone,
                        contentDescription = null,
                        tint = Color(0xFF5BD68A),
                        modifier = Modifier.size(20.dp),
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Google Drive Terhubung",
                            fontFamily = font,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 13.5.sp,
                            color = pal.textPrimary,
                        )
                        Text(
                            text = account?.name?.ifBlank { "Akun Google" } ?: "Akun Google",
                            fontFamily = font,
                            fontSize = 12.sp,
                            color = pal.textSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(34.dp)
                            .clip(CircleShape)
                            .background(pal.cardElevated)
                            .clickable(enabled = !isRestoring) { viewModel.loadBackups() },
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Refresh,
                            contentDescription = "Muat ulang",
                            tint = pal.textPrimary,
                            modifier = Modifier.size(17.dp),
                        )
                    }
                }

                if (isRestoring) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(18.dp))
                            .background(pal.cardElevated)
                            .border(1.dp, pal.cardBorder, RoundedCornerShape(18.dp))
                            .padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(20.dp),
                            strokeWidth = 2.dp,
                            color = pal.textPrimary,
                        )
                        Text(
                            text = "Mengunduh & memulihkan cadangan Swara... Aplikasi akan dimulai ulang otomatis.",
                            fontFamily = font,
                            fontSize = 13.sp,
                            color = pal.textPrimary,
                        )
                    }
                }

                var autoRestoreTriggered by remember { mutableStateOf(false) }
                LaunchedEffect(backups, isRestoring) {
                    val loaded = backups as? CloudBackupList.Found
                    val latest = loaded?.backups?.firstOrNull()
                    if (!autoRestoreTriggered && !isRestoring && latest != null) {
                        autoRestoreTriggered = true
                        viewModel.restore(latest)
                    }
                }
                if (autoRestoreTriggered && !isRestoring && backups is CloudBackupList.Found) {
                    val isId = isSwaraIndonesian()
                    val displayName = account?.name?.ifBlank { if (isId) "Sobat Swara" else "Swara Friend" } ?: if (isId) "Sobat Swara" else "Swara Friend"
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .swaraLiquidGlass(
                                shape = RoundedCornerShape(28.dp),
                                elevation = 3,
                                tintOverride = Color(0xFF5BD68A).copy(alpha = 0.10f),
                            )
                            .padding(22.dp),
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .size(54.dp)
                                    .clip(CircleShape)
                                    .background(Color(0xFF5BD68A).copy(alpha = 0.18f)),
                            ) {
                                Icon(Icons.Rounded.CloudDone, contentDescription = null, tint = Color(0xFF5BD68A), modifier = Modifier.size(30.dp))
                            }
                            Text(
                                text = if (isId) "Selamat Datang Kembali, $displayName!" else "Welcome Back, $displayName!",
                                fontFamily = font,
                                fontWeight = FontWeight.Bold,
                                fontSize = 19.sp,
                                color = pal.textPrimary,
                            )
                            Text(
                                text = if (isId) {
                                    "Data esensial (pustaka lagu, playlist, statistik, & Swara Pet) berhasil dipulihkan otomatis. Pengaturan UI & tema tetap aman."
                                } else {
                                    "Essential data (music library, playlists, stats, & Swara Pet) was restored automatically. UI & theme settings stay untouched."
                                },
                                fontFamily = font,
                                fontSize = 12.5.sp,
                                lineHeight = 18.sp,
                                color = pal.textSecondary,
                            )
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(top = 4.dp)
                                    .clip(RoundedCornerShape(999.dp))
                                    .background(pal.accentBg)
                                    .clickable(onClick = onDismiss)
                                    .padding(vertical = 12.dp),
                            ) {
                                Text(
                                    text = if (isId) "Lanjut ke Swara" else "Continue to Swara",
                                    fontFamily = font,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 14.sp,
                                    color = pal.accentText,
                                )
                            }
                        }
                    }
                }
                when (val list = backups) {
                    CloudBackupList.Loading -> {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 28.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(24.dp),
                                strokeWidth = 2.dp,
                                color = pal.textPrimary,
                            )
                        }
                    }
                    is CloudBackupList.Failed -> {
                        Text(
                            text = list.message,
                            fontFamily = font,
                            fontSize = 13.sp,
                            color = Color(0xFFE57373),
                            modifier = Modifier.padding(horizontal = 4.dp),
                        )
                    }
                    is CloudBackupList.Found -> {
                        if (list.backups.isEmpty()) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(18.dp))
                                    .background(pal.card)
                                    .border(1.dp, pal.cardBorder, RoundedCornerShape(18.dp))
                                    .padding(18.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Text(
                                    text = "Belum ada cadangan di akun ini",
                                    fontFamily = font,
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 14.5.sp,
                                    color = pal.textPrimary,
                                )
                                Text(
                                    text = "Pastikan kamu login dengan akun Google yang sebelumnya dipakai mencadangkan Swara.",
                                    fontFamily = font,
                                    fontSize = 12.5.sp,
                                    color = pal.textSecondary,
                                )
                            }
                        } else {
                            Text(
                                text = "PILIH CADANGAN UNTUK DIPULIHKAN",
                                fontFamily = font,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 11.5.sp,
                                letterSpacing = 0.8.sp,
                                color = pal.textMuted,
                                modifier = Modifier.padding(start = 4.dp, top = 4.dp),
                            )
                            list.backups.forEach { file ->
                                val timeText = DateUtils.getRelativeTimeSpanString(
                                    file.modifiedAt,
                                    System.currentTimeMillis(),
                                    DateUtils.MINUTE_IN_MILLIS,
                                ).toString()
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(18.dp))
                                        .background(pal.card)
                                        .border(1.dp, pal.cardBorder, RoundedCornerShape(18.dp))
                                        .clickable(enabled = !isRestoring) { viewModel.restore(file) }
                                        .padding(horizontal = 16.dp, vertical = 14.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                                ) {
                                    Box(
                                        contentAlignment = Alignment.Center,
                                        modifier = Modifier
                                            .size(38.dp)
                                            .clip(RoundedCornerShape(12.dp))
                                            .background(pal.cardElevated),
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.CloudDownload,
                                            contentDescription = null,
                                            tint = pal.textPrimary,
                                            modifier = Modifier.size(19.dp),
                                        )
                                    }
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = file.name.removeSuffix(".zip"),
                                            fontFamily = font,
                                            fontWeight = FontWeight.SemiBold,
                                            fontSize = 14.sp,
                                            color = pal.textPrimary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                        Text(
                                            text = "$timeText · ${formatSize(file.bytes)}",
                                            fontFamily = font,
                                            fontSize = 12.sp,
                                            color = pal.textSecondary,
                                        )
                                    }
                                    Text(
                                        text = "Pulihkan",
                                        fontFamily = font,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 12.5.sp,
                                        color = pal.textPrimary,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        Spacer(Modifier.height(4.dp))
    }
}
