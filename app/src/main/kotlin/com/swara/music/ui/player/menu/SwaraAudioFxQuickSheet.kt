// SwaraAudioFxQuickSheet.kt — Swara v2.7.4: Liquid Glass Quick Audio FX Sheet (2-way synced with AudioLabStore)

package com.swara.music.ui.player.menu

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.swara.music.R
import com.swara.music.di.AudioLabEntryPoint
import com.swara.music.eq.ReverbPresets
import com.swara.music.ui.component.AppSwitch
import com.swara.music.ui.haptics.SwaraHaptic
import com.swara.music.ui.haptics.rememberSwaraHaptics
import com.swara.music.ui.theme.SwaraThemeState
import com.swara.music.ui.theme.activeSwaraFontFamily
import dagger.hilt.android.EntryPointAccessors

@Composable
internal fun SwaraAudioFxQuickSheet(
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val store = remember(context) {
        EntryPointAccessors.fromApplication(
            context.applicationContext,
            AudioLabEntryPoint::class.java,
        ).audioLabStore()
    }
    val haptics = rememberSwaraHaptics()
    val font = activeSwaraFontFamily()
    val isLight = SwaraThemeState.isLight

    val reverb by store.reverb.collectAsState()
    val eightD by store.eightD.collectAsState()
    val spatial by store.spatial.collectAsState()
    val stage by store.stage.collectAsState()
    val playback by store.playback.collectAsState()

    val isNightcore = !playback.preservePitch && playback.speed >= 1.20f

    MenuSheetSurface(onDismiss = onDismiss, halfDetent = 0.78f, fullDetent = 0.92f) { _ ->
        Column(
            verticalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(top = 6.dp, bottom = 22.dp)
                .navigationBarsPadding(),
        ) {
            Text(
                text = "Efek Audio",
                fontFamily = font,
                fontWeight = FontWeight.Bold,
                fontSize = 20.sp,
                color = MenuOnSurface,
            )
            Text(
                text = "Tersinkron langsung dengan Audio Lab secara real-time",
                fontFamily = font,
                fontSize = 12.5.sp,
                color = MenuOnSurface.copy(alpha = 0.64f),
            )

            Spacer(Modifier.height(2.dp))

            // 1. Reverb + 8 Presets
            Column(
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(18.dp))
                    .background(MenuRowSurface)
                    .border(1.dp, MenuOnSurface.copy(alpha = 0.10f), RoundedCornerShape(18.dp))
                    .padding(horizontal = 14.dp, vertical = 12.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Icon(
                        painter = painterResource(R.drawable.equalizer),
                        contentDescription = null,
                        tint = MenuOnSurface,
                        modifier = Modifier.size(20.dp),
                    )
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .padding(horizontal = 12.dp),
                    ) {
                        Text(
                            text = "Reverb",
                            fontFamily = font,
                            fontWeight = FontWeight.Bold,
                            fontSize = 14.5.sp,
                            color = MenuOnSurface,
                        )
                        Text(
                            text = "Gema ruang akustik (8 preset studio)",
                            fontFamily = font,
                            fontSize = 11.5.sp,
                            color = MenuOnSurface.copy(alpha = 0.62f),
                        )
                    }
                    AppSwitch(
                        checked = reverb.enabled,
                        onCheckedChange = { on ->
                            haptics.play(SwaraHaptic.Select)
                            store.updateReverb { it.copy(enabled = on) }
                        },
                    )
                }

                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                ) {
                    ReverbPresets.All.forEach { preset ->
                        val active = reverb.enabled && reverb.presetId == preset.id
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .clip(RoundedCornerShape(50))
                                .background(
                                    if (active) MenuOnSurface
                                    else MenuOnSurface.copy(alpha = 0.08f),
                                )
                                .clickable {
                                    haptics.play(SwaraHaptic.Select)
                                    store.updateReverb {
                                        it.copy(
                                            enabled = true,
                                            presetId = preset.id,
                                            mix = preset.mix,
                                            roomSize = preset.roomSize,
                                            damping = preset.damping,
                                            wet = preset.wet,
                                            width = preset.width,
                                            preDelayMs = preset.preDelayMs,
                                            lowCutHz = preset.lowCutHz,
                                        )
                                    }
                                }
                                .padding(horizontal = 12.dp, vertical = 7.dp),
                        ) {
                            Text(
                                text = preset.name,
                                fontFamily = font,
                                fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                                fontSize = 12.sp,
                                color = if (active) {
                                    if (isLight) Color.White else Color.Black
                                } else {
                                    MenuOnSurface.copy(alpha = 0.85f)
                                },
                            )
                        }
                    }
                }
            }

            // 2. Audio 8D
            AudioFxQuickToggleRow(
                title = "Audio 8D",
                subtitle = "Rotasi suara melingkar 360°",
                checked = eightD.enabled,
                onCheckedChange = { on ->
                    haptics.play(SwaraHaptic.Select)
                    store.updateEightD { it.copy(enabled = on) }
                },
            )

            // 3. Audio Spasial
            AudioFxQuickToggleRow(
                title = "Audio Spasial",
                subtitle = "Crossfeed & panggung stereo lebar",
                checked = spatial.enabled,
                onCheckedChange = { on ->
                    haptics.play(SwaraHaptic.Select)
                    store.updateSpatial { it.copy(enabled = on) }
                },
            )

            // 4. Dolby Atmos (Surround)
            AudioFxQuickToggleRow(
                title = "Dolby Atmos",
                subtitle = "Suara surround sinematik dinamis",
                checked = spatial.enabled && spatial.surround,
                onCheckedChange = { on ->
                    haptics.play(SwaraHaptic.Select)
                    store.updateSpatial {
                        it.copy(
                            enabled = if (on) true else it.enabled,
                            surround = on,
                        )
                    }
                },
            )

            // 5. Nightcore (1.25x Pitch-Up)
            AudioFxQuickToggleRow(
                title = "Nightcore (1.25x)",
                subtitle = "Tempo cepat + pitch naik otomatis",
                checked = isNightcore,
                onCheckedChange = { on ->
                    haptics.play(SwaraHaptic.Select)
                    store.updatePlayback {
                        if (on) it.copy(speed = 1.25f, preservePitch = false)
                        else it.copy(speed = 1f, preservePitch = true, pitchSemitones = 0f)
                    }
                },
            )

            // 6. Stage 3D
            AudioFxQuickToggleRow(
                title = "Stage 3D",
                subtitle = "Simulasi akustik konser HRTF 3D",
                checked = stage.enabled,
                onCheckedChange = { on ->
                    haptics.play(SwaraHaptic.Select)
                    store.updateStage { it.copy(enabled = on) }
                },
            )
        }
    }
}

@Composable
private fun AudioFxQuickToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    val font = activeSwaraFontFamily()
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(MenuRowSurface)
            .border(1.dp, MenuOnSurface.copy(alpha = 0.10f), RoundedCornerShape(18.dp))
            .clickable { onCheckedChange(!checked) }
            .padding(horizontal = 14.dp, vertical = 12.dp),
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                fontFamily = font,
                fontWeight = FontWeight.Bold,
                fontSize = 14.5.sp,
                color = MenuOnSurface,
            )
            Text(
                text = subtitle,
                fontFamily = font,
                fontSize = 11.5.sp,
                color = MenuOnSurface.copy(alpha = 0.62f),
            )
        }
        AppSwitch(
            checked = checked,
            onCheckedChange = onCheckedChange,
        )
    }
}
