package com.mochyy.mochymusic.ui.component

import androidx.compose.foundation.background
import com.mochyy.mochymusic.utils.rememberPreference
import com.mochyy.mochymusic.constants.DisableBlurKey
import androidx.compose.foundation.border
import android.os.Build
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * Unified Swara Native Zoom-Out Popup Sheet Container.
 * Delegates to [LocalZoomOutOverlayState] so every Swara social/account/tool sheet
 * shares the exact same smooth backdrop zoom-out & receding stack physics as
 * Support Swara and Created by Teves, and adapts cleanly to Light & Dark themes.
 */
@Composable
fun SwaraSheetSurface(
    title: String,
    onDismiss: () -> Unit,
    subtitle: String? = null,
    badgeText: String? = null,
    allowExpandFullScreen: Boolean = false,
    startFullScreen: Boolean = false,
    frostedBlur: Boolean = true,
    headerAction: (@Composable () -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val zoomOutState = LocalZoomOutOverlayState.current
    val isLight = MaterialTheme.colorScheme.background.luminance() > 0.5f
    val sheetBg = if (isLight) Color(0xFFFDFDFD) else Color(0xFF101015)

    val currentTitle by rememberUpdatedState(title)
    val currentSubtitle by rememberUpdatedState(subtitle)
    val currentBadgeText by rememberUpdatedState(badgeText)
    val currentAllowExpand by rememberUpdatedState(allowExpandFullScreen)
    val currentHeaderAction by rememberUpdatedState(headerAction)
    val currentContent by rememberUpdatedState(content)
    val currentOnDismiss by rememberUpdatedState(onDismiss)

    var handleRef by remember { mutableStateOf<PopupSheetHandle?>(null) }

    DisposableEffect(Unit) {
        val handle = zoomOutState.showWithHandle(
            fullBleed = false,
            surface = sheetBg,
            topFade = !frostedBlur,
            frostedBlur = frostedBlur,
            onClosed = { currentOnDismiss() },
        ) {
            val (disableBlurNow) = rememberPreference(DisableBlurKey, defaultValue = false)
            val glassNow = frostedBlur && !disableBlurNow && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
            val lightNow = MaterialTheme.colorScheme.background.luminance() > 0.5f
            val primaryText = if (lightNow) Color(0xFF111114) else Color.White
            val secondaryText = if (lightNow) Color(0xFF52525B) else Color(0xFF9CA3AF)
            val pillBg = if (glassNow) {
                if (lightNow) Color.Black.copy(alpha = 0.06f) else Color.White.copy(alpha = 0.11f)
            } else {
                if (lightNow) Color(0xFFECEEF2) else Color(0xFF1D1D26)
            }
            val pillBorder = if (glassNow) {
                if (lightNow) Color.Black.copy(alpha = 0.08f) else Color.White.copy(alpha = 0.14f)
            } else {
                Color.Transparent
            }
            var expanded by remember { mutableStateOf(startFullScreen) }

            val containerMod = if (expanded) {
                Modifier
                    .fillMaxWidth()
                    .fillMaxHeight(0.96f)
            } else if (currentAllowExpand) {
                Modifier
                    .fillMaxWidth()
                    .fillMaxHeight(0.76f)
            } else {
                Modifier.fillMaxWidth()
            }

            Column(
                modifier = containerMod
                    .padding(horizontal = 20.dp, vertical = 8.dp)
                    .navigationBarsPadding(),
            ) {
                val showHeaderRow = currentTitle.isNotBlank() ||
                    !currentBadgeText.isNullOrBlank() ||
                    currentHeaderAction != null ||
                    currentAllowExpand

                if (showHeaderRow) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.weight(1f),
                        ) {
                            if (currentTitle.isNotBlank()) {
                                Text(
                                    text = currentTitle,
                                    color = primaryText,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 21.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            val badge = currentBadgeText
                            if (!badge.isNullOrBlank()) {
                                Box(
                                    modifier = Modifier
                                        .clip(CircleShape)
                                        .background(if (lightNow) Color(0xFF111114) else Color(0xFFFACC15))
                                        .padding(horizontal = 8.dp, vertical = 2.dp),
                                ) {
                                    Text(
                                        text = badge,
                                        color = if (lightNow) Color.White else Color.Black,
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                    )
                                }
                            }
                        }

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            currentHeaderAction?.invoke()
                            if (currentAllowExpand) {
                                Box(
                                    modifier = Modifier
                                        .size(34.dp)
                                        .clip(CircleShape)
                                        .background(pillBg)
                                        .border(0.8.dp, pillBorder, CircleShape)
                                        .clickable { expanded = !expanded },
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Text(
                                        text = if (expanded) "⤡" else "⤢",
                                        color = primaryText,
                                        fontSize = 14.sp,
                                        fontWeight = FontWeight.Bold,
                                    )
                                }
                            }
                            Box(
                                modifier = Modifier
                                    .size(34.dp)
                                    .clip(CircleShape)
                                    .background(pillBg)
                                    .border(0.8.dp, pillBorder, CircleShape)
                                    .clickable { handleRef?.dismiss() ?: currentOnDismiss() },
                                contentAlignment = Alignment.Center,
                            ) {
                                Text("✕", color = primaryText, fontSize = 14.sp)
                            }
                        }
                    }
                } else {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End,
                    ) {
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .clip(CircleShape)
                                .background(pillBg)
                                .clickable { handleRef?.dismiss() ?: currentOnDismiss() },
                            contentAlignment = Alignment.Center,
                        ) {
                            Text("✕", color = primaryText, fontSize = 14.sp)
                        }
                    }
                }

                val sub = currentSubtitle
                if (!sub.isNullOrBlank()) {
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = sub,
                        color = secondaryText,
                        fontSize = 12.5.sp,
                    )
                }

                Spacer(Modifier.height(12.dp))
                currentContent()
            }
        }
        handleRef = handle
        onDispose {
            handle.dismiss()
            handleRef = null
        }
    }
}
