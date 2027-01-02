package com.swara.music.ui.component

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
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
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage

data class EditableHomeCategory(
    val id: String,
    val label: String,
)

val DefaultEditableHomeCategories: List<EditableHomeCategory> = listOf(
    EditableHomeCategory("recently_played", "Baru saja diputar"),
    EditableHomeCategory("pinned", "Disematkan"),
    EditableHomeCategory("most_played", "Paling sering diputar"),
    EditableHomeCategory("history", "Riwayat"),
    EditableHomeCategory("from_the_community", "Dari komunitas"),
    EditableHomeCategory("artist_list", "Daftar artis"),
    EditableHomeCategory("account_playlists", "Daftar putar Anda"),
    EditableHomeCategory("dont_forget_these_songs", "Jangan lupakan lagu-lagu ini"),
    EditableHomeCategory("music_videos", "Video musik untuk Anda"),
    EditableHomeCategory("live_shows", "Pertunjukan langsung"),
    EditableHomeCategory("all_time_hits", "Hit sepanjang masa"),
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
    val isDark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    val glassBg = if (isDark) Color(0xEB181B22) else Color(0xF5FFFFFF)
    val glassBorder = if (isDark) Color.White.copy(alpha = 0.14f) else Color.Black.copy(alpha = 0.08f)
    val ink = if (isDark) Color.White else Color(0xFF14161C)
    val rowBg = if (isDark) Color.White.copy(alpha = 0.07f) else Color.Black.copy(alpha = 0.05f)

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
                    .clip(RoundedCornerShape(26.dp))
                    .background(glassBg)
                    .border(1.dp, glassBorder, RoundedCornerShape(26.dp))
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
                                .border(1.5.dp, glassBorder, CircleShape),
                        )
                    } else {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(56.dp)
                                .clip(CircleShape)
                                .background(rowBg),
                        ) {
                            Icon(Icons.Rounded.Person, contentDescription = null, tint = ink, modifier = Modifier.size(28.dp))
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = displayName.ifBlank { "Pengguna Swara" },
                        color = ink,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Spacer(Modifier.height(6.dp))
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .background(rowBg)
                            .border(1.dp, glassBorder, RoundedCornerShape(50))
                            .padding(horizontal = 14.dp, vertical = 4.dp),
                    ) {
                        Text("Profil", color = ink.copy(alpha = 0.85f), fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                    }
                }

                HorizontalDivider(color = glassBorder)

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(rowBg)
                        .clickable {
                            onDismiss()
                            onOpenEditHome()
                        }
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Icon(Icons.Rounded.Edit, contentDescription = null, tint = ink, modifier = Modifier.size(18.dp))
                    Text("Edit Beranda", color = ink, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(rowBg)
                        .clickable {
                            onDismiss()
                            onOpenSettings()
                        }
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Icon(Icons.Rounded.Settings, contentDescription = null, tint = ink, modifier = Modifier.size(18.dp))
                    Text("Pengaturan", color = ink, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                }
            }
        }
    }
}

@Composable
fun EditHomeSectionsSheet(
    visible: Boolean,
    savedOrderCsv: String,
    savedHiddenCsv: String,
    onSave: (orderCsv: String, hiddenCsv: String) -> Unit,
    onDismiss: () -> Unit,
) {
    if (!visible) return
    val isDark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    val sheetBg = if (isDark) Color(0xF514171D) else Color(0xFAFFFFFF)
    val glassBorder = if (isDark) Color.White.copy(alpha = 0.14f) else Color.Black.copy(alpha = 0.08f)
    val rowBg = if (isDark) Color.White.copy(alpha = 0.07f) else Color.Black.copy(alpha = 0.05f)
    val ink = if (isDark) Color.White else Color(0xFF14161C)

    var ordered by remember(savedOrderCsv) {
        val saved = savedOrderCsv.split(",").map { it.trim() }.filter { it.isNotEmpty() }
        val map = DefaultEditableHomeCategories.associateBy { it.id }
        val initial = (saved.mapNotNull { map[it] } + DefaultEditableHomeCategories.filter { it.id !in saved }).distinctBy { it.id }
        mutableStateOf(initial)
    }
    var hidden by remember(savedHiddenCsv) {
        mutableStateOf(savedHiddenCsv.split(",").map { it.trim() }.filter { it.isNotEmpty() }.toSet())
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.52f))
            .clickable {
                onSave(ordered.joinToString(",") { it.id }, hidden.joinToString(","))
                onDismiss()
            },
        contentAlignment = Alignment.BottomCenter,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 600.dp)
                .clip(RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp))
                .background(sheetBg)
                .border(1.dp, glassBorder, RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp))
                .clickable(enabled = false) {}
                .navigationBarsPadding()
                .padding(horizontal = 20.dp, vertical = 18.dp),
        ) {
            Box(
                modifier = Modifier
                    .align(Alignment.CenterHorizontally)
                    .width(42.dp)
                    .height(4.dp)
                    .clip(CircleShape)
                    .background(ink.copy(alpha = 0.25f)),
            )
            Spacer(Modifier.height(14.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Edit Beranda", color = ink, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                    Text(
                        "Atur urutan kategori atau sembunyikan bagian beranda",
                        color = ink.copy(alpha = 0.60f),
                        fontSize = 12.sp,
                    )
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .background(rowBg)
                        .border(1.dp, glassBorder, RoundedCornerShape(50))
                        .clickable {
                            ordered = DefaultEditableHomeCategories
                            hidden = emptySet()
                        }
                        .padding(horizontal = 12.dp, vertical = 7.dp),
                ) {
                    Icon(Icons.Rounded.Refresh, contentDescription = null, tint = ink, modifier = Modifier.size(15.dp))
                    Text("Reset", color = ink, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                }
            }

            Spacer(Modifier.height(14.dp))

            LazyColumn(
                modifier = Modifier.weight(1f, fill = false),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                itemsIndexed(ordered, key = { _, item -> item.id }) { index, item ->
                    val isHidden = item.id in hidden
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .background(rowBg.copy(alpha = if (isHidden) 0.03f else 0.08f))
                            .border(1.dp, glassBorder, RoundedCornerShape(16.dp))
                            .pointerInput(item.id) {
                                detectDragGesturesAfterLongPress { _, dragAmount ->
                                    if (dragAmount.y < -18f && index > 0) {
                                        val mutable = ordered.toMutableList()
                                        val moved = mutable.removeAt(index)
                                        mutable.add(index - 1, moved)
                                        ordered = mutable
                                    } else if (dragAmount.y > 18f && index < ordered.lastIndex) {
                                        val mutable = ordered.toMutableList()
                                        val moved = mutable.removeAt(index)
                                        mutable.add(index + 1, moved)
                                        ordered = mutable
                                    }
                                }
                            }
                            .padding(horizontal = 10.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        IconButton(
                            onClick = {
                                hidden = if (isHidden) hidden - item.id else hidden + item.id
                            },
                            modifier = Modifier.size(30.dp),
                        ) {
                            Icon(
                                imageVector = if (isHidden) Icons.Rounded.Add else Icons.Rounded.Remove,
                                contentDescription = null,
                                tint = if (isHidden) Color(0xFF34D399) else Color(0xFFFF6B6B),
                                modifier = Modifier.size(18.dp),
                            )
                        }
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = item.label,
                            color = ink.copy(alpha = if (isHidden) 0.38f else 0.94f),
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Medium,
                            modifier = Modifier.weight(1f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        IconButton(
                            onClick = {
                                if (index > 0) {
                                    val mutable = ordered.toMutableList()
                                    val moved = mutable.removeAt(index)
                                    mutable.add(index - 1, moved)
                                    ordered = mutable
                                }
                            },
                            enabled = index > 0,
                            modifier = Modifier.size(28.dp),
                        ) {
                            Icon(
                                Icons.Rounded.KeyboardArrowUp,
                                contentDescription = "Naik",
                                tint = ink.copy(alpha = if (index > 0) 0.72f else 0.20f),
                                modifier = Modifier.size(18.dp),
                            )
                        }
                        IconButton(
                            onClick = {
                                if (index < ordered.lastIndex) {
                                    val mutable = ordered.toMutableList()
                                    val moved = mutable.removeAt(index)
                                    mutable.add(index + 1, moved)
                                    ordered = mutable
                                }
                            },
                            enabled = index < ordered.lastIndex,
                            modifier = Modifier.size(28.dp),
                        ) {
                            Icon(
                                Icons.Rounded.KeyboardArrowDown,
                                contentDescription = "Turun",
                                tint = ink.copy(alpha = if (index < ordered.lastIndex) 0.72f else 0.20f),
                                modifier = Modifier.size(18.dp),
                            )
                        }
                        Icon(
                            Icons.Rounded.DragHandle,
                            contentDescription = null,
                            tint = ink.copy(alpha = 0.45f),
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }
            }

            Spacer(Modifier.height(14.dp))
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(46.dp)
                    .clip(RoundedCornerShape(50))
                    .background(if (isDark) Color.White else Color(0xFF14161C))
                    .clickable {
                        onSave(ordered.joinToString(",") { it.id }, hidden.joinToString(","))
                        onDismiss()
                    },
            ) {
                Text(
                    "Selesai",
                    color = if (isDark) Color.Black else Color.White,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                )
            }
        }
    }
}
