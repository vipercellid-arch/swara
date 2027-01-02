package com.swara.music.ui.component

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.DragHandle
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.zIndex
import coil3.compose.AsyncImage

data class EditableHomeCategory(
    val id: String,
    val labelId: String,
    val labelEn: String,
) {
    fun localized(isId: Boolean): String = if (isId) labelId else labelEn
}

val DefaultEditableHomeCategories: List<EditableHomeCategory> = listOf(
    EditableHomeCategory("recently_played", "Baru saja diputar", "Recently played"),
    EditableHomeCategory("pinned", "Disematkan", "Pinned"),
    EditableHomeCategory("most_played", "Paling sering diputar", "Most played"),
    EditableHomeCategory("history", "Riwayat", "History"),
    EditableHomeCategory("from_the_community", "Dari komunitas", "From the community"),
    EditableHomeCategory("artist_list", "Daftar artis", "Artist list"),
    EditableHomeCategory("account_playlists", "Daftar putar Anda", "Your playlists"),
    EditableHomeCategory("dont_forget_these_songs", "Jangan lupakan lagu-lagu ini", "Forgotten favorites"),
    EditableHomeCategory("music_videos", "Video musik untuk Anda", "Music videos for you"),
    EditableHomeCategory("live_shows", "Pertunjukan langsung", "Live performances"),
    EditableHomeCategory("all_time_hits", "Hit sepanjang masa", "All-time hits"),
)

fun <T> applyCustomHomeSectionOrder(
    sections: List<T>,
    idOf: (T) -> String,
    savedOrderCsv: String,
    savedHiddenCsv: String,
): List<T> {
    val hidden = savedHiddenCsv.split(",").map { it.trim() }.filter { it.isNotEmpty() }.toSet()
    val visible = if (hidden.isEmpty()) sections else sections.filterNot { idOf(it) in hidden }
    val orderList = savedOrderCsv.split(",").map { it.trim() }.filter { it.isNotEmpty() }
    if (orderList.isEmpty()) return visible
    val rank = orderList.withIndex().associate { (idx, key) -> key to idx }
    return visible.sortedWith(compareBy<T> { rank[idOf(it)] ?: Int.MAX_VALUE })
}

@Composable
fun HomeProfilePopoverOverlay(
    visible: Boolean,
    displayName: String,
    avatarModel: Any?,
    onDismiss: () -> Unit,
    onOpenProfile: () -> Unit,
    onOpenEditHome: () -> Unit,
    onOpenSettings: () -> Unit,
) {
    val tokens = rememberSwaraGlassTokens()
    val isId = isSwaraIndonesian()

    AnimatedVisibility(
        visible = visible,
        enter = fadeIn() + scaleIn(initialScale = 0.92f, transformOrigin = TransformOrigin(1f, 0f)),
        exit = fadeOut() + scaleOut(targetScale = 0.94f, transformOrigin = TransformOrigin(1f, 0f)),
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.30f))
                .clickable(onClick = onDismiss),
        ) {
            Column(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .statusBarsPadding()
                    .padding(top = 56.dp, end = 16.dp)
                    .width(248.dp)
                    .swaraLiquidGlass(shape = RoundedCornerShape(26.dp), elevated = true)
                    .clickable(enabled = false) {}
                    .padding(14.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(18.dp))
                        .clickable {
                            onDismiss()
                            onOpenProfile()
                        }
                        .padding(vertical = 8.dp),
                ) {
                    if (avatarModel != null) {
                        AsyncImage(
                            model = avatarModel,
                            contentDescription = displayName,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .size(56.dp)
                                .clip(CircleShape)
                                .border(1.5.dp, tokens.divider, CircleShape),
                        )
                    } else {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(56.dp)
                                .clip(CircleShape)
                                .background(tokens.fieldFill),
                        ) {
                            Icon(Icons.Rounded.Person, contentDescription = null, tint = tokens.inkPrimary, modifier = Modifier.size(28.dp))
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = displayName.ifBlank { if (isId) "Pengguna Swara" else "Swara User" },
                        color = tokens.inkPrimary,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Spacer(Modifier.height(6.dp))
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .background(tokens.fieldFill)
                            .border(1.dp, tokens.divider, RoundedCornerShape(50))
                            .padding(horizontal = 14.dp, vertical = 4.dp),
                    ) {
                        Text(if (isId) "Profil" else "Profile", color = tokens.inkSecondary, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                    }
                }

                HorizontalDivider(color = tokens.divider)

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(tokens.fieldFill)
                        .clickable {
                            onDismiss()
                            onOpenEditHome()
                        }
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Icon(Icons.Rounded.Edit, contentDescription = null, tint = tokens.inkPrimary, modifier = Modifier.size(18.dp))
                    Text(if (isId) "Edit Beranda" else "Edit Home", color = tokens.inkPrimary, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(tokens.fieldFill)
                        .clickable {
                            onDismiss()
                            onOpenSettings()
                        }
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Icon(Icons.Rounded.Settings, contentDescription = null, tint = tokens.inkPrimary, modifier = Modifier.size(18.dp))
                    Text(if (isId) "Pengaturan" else "Settings", color = tokens.inkPrimary, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                }
            }
        }
    }
}

/**
 * Swara v2.7.6 Full-Overlay Edit Home Sheet rendered ABOVE Bottom Navigation Bar & Mini-Player.
 * Supports true smooth touch-and-drag reordering on the ≡ handle (zero ^/v arrows)
 * plus a dedicated bottom 'Tambahkan kembali (+)' section for hidden categories.
 */
@Composable
fun EditHomeSectionsSheet(
    visible: Boolean,
    savedOrderCsv: String,
    savedHiddenCsv: String,
    onSave: (orderCsv: String, hiddenCsv: String) -> Unit,
    onDismiss: () -> Unit,
) {
    if (!visible) return
    val tokens = rememberSwaraGlassTokens()
    val isId = isSwaraIndonesian()
    val haptic = LocalHapticFeedback.current
    val density = LocalDensity.current
    val rowHeightPx = with(density) { 58.dp.toPx() }

    var ordered by remember(savedOrderCsv) {
        val saved = savedOrderCsv.split(",").map { it.trim() }.filter { it.isNotEmpty() }
        val map = DefaultEditableHomeCategories.associateBy { it.id }
        val initial = (saved.mapNotNull { map[it] } + DefaultEditableHomeCategories.filter { it.id !in saved }).distinctBy { it.id }
        mutableStateOf(initial)
    }
    var hidden by remember(savedHiddenCsv) {
        mutableStateOf(savedHiddenCsv.split(",").map { it.trim() }.filter { it.isNotEmpty() }.toSet())
    }

    var draggingId by remember { mutableStateOf<String?>(null) }
    var dragDeltaY by remember { mutableFloatStateOf(0f) }

    val activeItems = remember(ordered, hidden) { ordered.filterNot { it.id in hidden } }
    val hiddenItems = remember(ordered, hidden) { ordered.filter { it.id in hidden } }

    Dialog(
        onDismissRequest = {
            onSave(ordered.joinToString(",") { it.id }, hidden.joinToString(","))
            onDismiss()
        },
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false,
        ),
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.56f))
                .clickable {
                    onSave(ordered.joinToString(",") { it.id }, hidden.joinToString(","))
                    onDismiss()
                },
            contentAlignment = Alignment.BottomCenter,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .fillMaxHeight(0.84f)
                    .swaraLiquidGlass(
                        shape = RoundedCornerShape(topStart = 30.dp, topEnd = 30.dp),
                        elevated = true,
                    )
                    .clickable(enabled = false) {}
                    .navigationBarsPadding()
                    .padding(horizontal = 20.dp, vertical = 16.dp),
            ) {
                Box(
                    modifier = Modifier
                        .align(Alignment.CenterHorizontally)
                        .width(42.dp)
                        .height(4.dp)
                        .clip(CircleShape)
                        .background(tokens.inkMuted.copy(alpha = 0.45f)),
                )
                Spacer(Modifier.height(14.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (isId) "Edit Beranda" else "Edit Home",
                            color = tokens.inkPrimary,
                            fontSize = 20.sp,
                            fontWeight = FontWeight.ExtraBold,
                        )
                        Text(
                            text = if (isId) "Seret ikon ≡ untuk mengurutkan kategori" else "Drag the ≡ handle to reorder sections",
                            color = tokens.inkMuted,
                            fontSize = 12.sp,
                        )
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .background(tokens.fieldFill)
                            .border(1.dp, tokens.divider, RoundedCornerShape(50))
                            .clickable {
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                ordered = DefaultEditableHomeCategories
                                hidden = emptySet()
                            }
                            .padding(horizontal = 12.dp, vertical = 7.dp),
                    ) {
                        Icon(Icons.Rounded.Refresh, contentDescription = "Reset", tint = tokens.inkPrimary, modifier = Modifier.size(15.dp))
                        Text("Reset", color = tokens.inkPrimary, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                    }
                }

                Spacer(Modifier.height(14.dp))

                LazyColumn(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    itemsIndexed(activeItems, key = { _, item -> "active_${item.id}" }) { index, item ->
                        val isDragging = draggingId == item.id
                        val elev by animateDpAsState(if (isDragging) 12.dp else 0.dp, label = "dragElev")

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            modifier = Modifier
                                .animateItem()
                                .zIndex(if (isDragging) 10f else 0f)
                                .graphicsLayer {
                                    translationY = if (isDragging) dragDeltaY else 0f
                                    scaleX = if (isDragging) 1.02f else 1f
                                    scaleY = if (isDragging) 1.02f else 1f
                                }
                                .fillMaxWidth()
                                .shadow(elev, RoundedCornerShape(18.dp))
                                .clip(RoundedCornerShape(18.dp))
                                .background(
                                    if (isDragging) MaterialTheme.colorScheme.primary.copy(alpha = 0.22f)
                                    else tokens.fieldFill,
                                )
                                .border(
                                    1.dp,
                                    if (isDragging) MaterialTheme.colorScheme.primary.copy(alpha = 0.6f) else tokens.divider,
                                    RoundedCornerShape(18.dp),
                                )
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                        ) {
                            // Hide button (-)
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .size(28.dp)
                                    .clip(CircleShape)
                                    .background(Color(0xFFEF4444).copy(alpha = 0.16f))
                                    .clickable {
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        hidden = hidden + item.id
                                    },
                            ) {
                                Icon(Icons.Rounded.Remove, contentDescription = "Hide", tint = Color(0xFFEF4444), modifier = Modifier.size(16.dp))
                            }

                            Text(
                                text = item.localized(isId),
                                color = tokens.inkPrimary,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f),
                            )

                            // Smooth Drag Handle (≡) — zero ^/v arrows
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .size(34.dp)
                                    .clip(CircleShape)
                                    .pointerInput(item.id, activeItems.size) {
                                        detectDragGestures(
                                            onDragStart = {
                                                draggingId = item.id
                                                dragDeltaY = 0f
                                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                            },
                                            onDragEnd = {
                                                draggingId = null
                                                dragDeltaY = 0f
                                            },
                                            onDragCancel = {
                                                draggingId = null
                                                dragDeltaY = 0f
                                            },
                                            onDrag = { change, dragAmount ->
                                                change.consume()
                                                dragDeltaY += dragAmount.y
                                                val currentActiveIdx = ordered.filterNot { it.id in hidden }.indexOfFirst { it.id == item.id }
                                                if (currentActiveIdx >= 0) {
                                                    if (dragDeltaY > rowHeightPx * 0.65f && currentActiveIdx < activeItems.lastIndex) {
                                                        val targetId = ordered.filterNot { it.id in hidden }[currentActiveIdx + 1].id
                                                        val fullList = ordered.toMutableList()
                                                        val a = fullList.indexOfFirst { it.id == item.id }
                                                        val b = fullList.indexOfFirst { it.id == targetId }
                                                        if (a >= 0 && b >= 0) {
                                                            val tmp = fullList[a]
                                                            fullList[a] = fullList[b]
                                                            fullList[b] = tmp
                                                            ordered = fullList
                                                            dragDeltaY -= rowHeightPx
                                                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                        }
                                                    } else if (dragDeltaY < -rowHeightPx * 0.65f && currentActiveIdx > 0) {
                                                        val targetId = ordered.filterNot { it.id in hidden }[currentActiveIdx - 1].id
                                                        val fullList = ordered.toMutableList()
                                                        val a = fullList.indexOfFirst { it.id == item.id }
                                                        val b = fullList.indexOfFirst { it.id == targetId }
                                                        if (a >= 0 && b >= 0) {
                                                            val tmp = fullList[a]
                                                            fullList[a] = fullList[b]
                                                            fullList[b] = tmp
                                                            ordered = fullList
                                                            dragDeltaY += rowHeightPx
                                                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                        }
                                                    }
                                                }
                                            },
                                        )
                                    },
                            ) {
                                Icon(
                                    Icons.Rounded.DragHandle,
                                    contentDescription = "Reorder",
                                    tint = if (isDragging) MaterialTheme.colorScheme.primary else tokens.inkSecondary,
                                    modifier = Modifier.size(22.dp),
                                )
                            }
                        }
                    }

                    if (hiddenItems.isNotEmpty()) {
                        item(key = "hidden_header") {
                            Spacer(Modifier.height(10.dp))
                            Text(
                                text = if (isId) "Tambahkan kembali" else "Add back",
                                color = tokens.inkMuted,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 4.dp, vertical = 4.dp),
                            )
                        }
                        itemsIndexed(hiddenItems, key = { _, item -> "hidden_${item.id}" }) { _, item ->
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                                modifier = Modifier
                                    .animateItem()
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(18.dp))
                                    .background(tokens.fieldFill.copy(alpha = 0.65f))
                                    .border(1.dp, tokens.divider, RoundedCornerShape(18.dp))
                                    .clickable {
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        hidden = hidden - item.id
                                    }
                                    .padding(horizontal = 14.dp, vertical = 12.dp),
                            ) {
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier
                                        .size(28.dp)
                                        .clip(CircleShape)
                                        .background(Color(0xFF22C55E).copy(alpha = 0.18f)),
                                ) {
                                    Icon(Icons.Rounded.Add, contentDescription = "Show", tint = Color(0xFF22C55E), modifier = Modifier.size(17.dp))
                                }
                                Text(
                                    text = item.localized(isId),
                                    color = tokens.inkSecondary,
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Medium,
                                    modifier = Modifier.weight(1f),
                                )
                            }
                        }
                    }
                }

                Spacer(Modifier.height(14.dp))
                SwaraGlassPillButton(
                    text = if (isId) "Selesai" else "Done",
                    primary = true,
                    accentColor = if (tokens.isLight) Color(0xFF0F172A) else Color.White,
                    onClick = {
                        onSave(ordered.joinToString(",") { it.id }, hidden.joinToString(","))
                        onDismiss()
                    },
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
    }
}
