package com.mochyy.mochymusic.ui.component

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties

/**
 * Permanent Swara Native Slide-Up Sheet Container.
 * Matches DeviceIntegrationSheet / Bagikan Lirik aesthetic:
 * - Bottom-anchored Dark OLED rounded surface with grabber handle & smooth slide-up spring
 * - Optional Expand-to-FullScreen toggle for social panels (Dengar Bersama, Obrolan Umum, Titik Temu)
 */
@Composable
fun SwaraSheetSurface(
    title: String,
    onDismiss: () -> Unit,
    subtitle: String? = null,
    badgeText: String? = null,
    allowExpandFullScreen: Boolean = false,
    startFullScreen: Boolean = false,
    headerAction: (@Composable () -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    var fullScreen by remember { mutableStateOf(startFullScreen) }
    val slide = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        slide.animateTo(1f, spring(dampingRatio = 0.86f, stiffness = 360f))
    }
    BackHandler(onBack = onDismiss)

    val topCorner by animateDpAsState(
        targetValue = if (fullScreen) 0.dp else 28.dp,
        animationSpec = tween(220),
        label = "swaraSheetCorner",
    )

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false,
            dismissOnClickOutside = true,
        ),
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.72f * slide.value))
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = onDismiss,
                ),
            contentAlignment = if (fullScreen) Alignment.TopCenter else Alignment.BottomCenter,
        ) {
            val sheetModifier = if (fullScreen) {
                Modifier
                    .fillMaxSize()
                    .background(Color(0xFF0C0C10))
                    .statusBarsPadding()
            } else {
                Modifier
                    .fillMaxWidth()
                    .widthIn(max = 520.dp)
                    .fillMaxHeight(0.88f)
                    .graphicsLayer {
                        translationY = (1f - slide.value) * 320f
                    }
                    .clip(RoundedCornerShape(topStart = topCorner, topEnd = topCorner))
                    .background(Color(0xFF101015))
                    .border(
                        width = 1.dp,
                        color = Color(0xFF23232E),
                        shape = RoundedCornerShape(topStart = topCorner, topEnd = topCorner),
                    )
            }

            Column(
                modifier = sheetModifier
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = {},
                    )
                    .padding(horizontal = 20.dp, vertical = 12.dp)
                    .navigationBarsPadding(),
            ) {
                if (!fullScreen) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.CenterHorizontally)
                            .width(38.dp)
                            .height(4.dp)
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = 0.24f)),
                    )
                    Spacer(Modifier.height(14.dp))
                } else {
                    Spacer(Modifier.height(6.dp))
                }

                // Header Row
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
                        Text(
                            text = title,
                            color = Color.White,
                            fontWeight = FontWeight.Bold,
                            fontSize = 21.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        if (!badgeText.isNullOrBlank()) {
                            Box(
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .background(Color(0xFFFACC15))
                                    .padding(horizontal = 8.dp, vertical = 2.dp),
                            ) {
                                Text(badgeText, color = Color.Black, fontSize = 10.sp, fontWeight = FontWeight.ExtraBold)
                            }
                        }
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        headerAction?.invoke()
                        if (allowExpandFullScreen) {
                            Box(
                                modifier = Modifier
                                    .size(34.dp)
                                    .clip(CircleShape)
                                    .background(Color(0xFF1D1D26))
                                    .clickable { fullScreen = !fullScreen },
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    text = if (fullScreen) "⤡" else "⤢",
                                    color = Color.White,
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Bold,
                                )
                            }
                        }
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .clip(CircleShape)
                                .background(Color(0xFF1D1D26))
                                .clickable(onClick = onDismiss),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text("✕", color = Color.White, fontSize = 14.sp)
                        }
                    }
                }

                if (!subtitle.isNullOrBlank()) {
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = subtitle,
                        color = Color(0xFF9CA3AF),
                        fontSize = 12.5.sp,
                    )
                }

                Spacer(Modifier.height(14.dp))
                content()
            }
        }
    }
}
