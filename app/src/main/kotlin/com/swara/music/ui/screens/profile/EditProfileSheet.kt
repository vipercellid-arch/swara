// EditProfileSheet.kt — Swara v2.4.0 Glass-Styled Edit Profile Sheet (Light & Dark Adaptive)

package com.swara.music.ui.screens.profile

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import com.swara.music.R
import com.swara.music.ui.component.PopupSheetHandle
import com.swara.music.ui.component.PopupSheetState
import com.swara.music.ui.component.RemoteFocus
import com.swara.music.ui.component.sheetHandleRoom
import com.swara.music.ui.screens.setup.PhotoCropperContainer
import com.swara.music.ui.theme.SwaraThemeState
import com.swara.music.ui.theme.activeSwaraFontFamily
import com.swara.music.ui.theme.rememberSwaraPalette
import kotlinx.coroutines.launch

/** Opens the glass-styled profile editor filled with the current username and avatar. */
fun PopupSheetState.showEditProfileSheet(currentName: String, currentPhoto: Any?) {
    var sheet: PopupSheetHandle? = null
    val glassSurface = if (SwaraThemeState.isLight) {
        Color(0xFFF7F8FA).copy(alpha = 0.94f)
    } else {
        Color(0xFF141418).copy(alpha = 0.92f)
    }
    sheet = showWithHandle(fullBleed = false, surface = glassSurface) {
        EditProfileContent(currentName, currentPhoto, onSaved = { sheet?.dismiss() })
    }
}

@Composable
private fun EditProfileContent(currentName: String, currentPhoto: Any?, onSaved: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val pal = rememberSwaraPalette()
    val font = activeSwaraFontFamily()
    var name by rememberSaveable { mutableStateOf(currentName) }
    var uncropped by remember { mutableStateOf<Uri?>(null) }
    var cropped by remember { mutableStateOf<Uri?>(null) }
    var saving by remember { mutableStateOf(false) }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { picked ->
        if (picked != null) uncropped = picked
    }
    fun pickPhoto() = picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))

    PhotoCropperContainer(
        uri = uncropped,
        onDone = {
            cropped = it
            uncropped = null
        },
        onCancel = { uncropped = null },
        onSelectNewImage = ::pickPhoto,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .navigationBarsPadding()
                .padding(horizontal = 22.dp)
                .padding(top = sheetHandleRoom() + 14.dp, bottom = 26.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp),
        ) {
            // Glass header badge + title
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(46.dp)
                        .clip(CircleShape)
                        .background(pal.cardElevated)
                        .border(1.dp, pal.cardBorder, CircleShape),
                ) {
                    Icon(
                        painter = painterResource(R.drawable.person),
                        contentDescription = null,
                        tint = pal.textPrimary,
                        modifier = Modifier.size(22.dp),
                    )
                }
                Text(
                    text = stringResource(R.string.profile_edit_title),
                    fontFamily = font,
                    fontSize = 26.sp,
                    fontWeight = FontWeight.Bold,
                    color = pal.textPrimary,
                )
            }

            // Glass card: Avatar + Username
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(22.dp))
                    .background(pal.card.copy(alpha = if (pal.isLight) 0.90f else 0.78f))
                    .border(1.dp, pal.cardBorder, RoundedCornerShape(22.dp))
                    .padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = stringResource(R.string.profile_username_label),
                        fontFamily = font,
                        color = pal.textSecondary,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                    OutlinedTextField(
                        value = name,
                        onValueChange = { name = it.take(32) },
                        singleLine = true,
                        placeholder = {
                            Text(
                                text = stringResource(R.string.profile_username_placeholder),
                                fontFamily = font,
                                color = pal.textMuted,
                            )
                        },
                        shape = RoundedCornerShape(16.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedTextColor = pal.textPrimary,
                            unfocusedTextColor = pal.textPrimary,
                            focusedBorderColor = pal.textPrimary,
                            unfocusedBorderColor = pal.cardBorder,
                            cursorColor = pal.textPrimary,
                            focusedContainerColor = pal.cardElevated,
                            unfocusedContainerColor = pal.cardElevated,
                        ),
                        modifier = Modifier.fillMaxWidth(),
                    )
                }

                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = stringResource(R.string.profile_picture_label),
                        fontFamily = font,
                        color = pal.textSecondary,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                    EditablePhoto(photo = cropped ?: currentPhoto, onClick = ::pickPhoto)
                }
            }

            Text(
                text = stringResource(R.string.profile_data_privacy_hint),
                fontFamily = font,
                color = pal.textMuted,
                fontSize = 12.sp,
                lineHeight = 16.sp,
                modifier = Modifier.padding(horizontal = 4.dp),
            )

            // Primary pill Save button
            val saveEnabled = name.isNotBlank() && !saving
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(999.dp))
                    .background(if (saveEnabled) pal.accentBg else pal.cardElevated)
                    .clickable(enabled = saveEnabled) {
                        saving = true
                        scope.launch {
                            val cleanName = name.trim()
                            ProfileStore.save(context, cleanName, cropped)
                            onSaved()
                        }
                    }
                    .padding(vertical = 15.dp),
            ) {
                Text(
                    text = stringResource(R.string.profile_done),
                    fontFamily = font,
                    fontWeight = FontWeight.Bold,
                    fontSize = 15.sp,
                    color = if (saveEnabled) pal.accentText else pal.textMuted,
                )
            }
        }
    }
}

/** The picture as it will be saved. Tapping it picks a new one; it dips a little while pressed. */
@Composable
private fun EditablePhoto(photo: Any?, onClick: () -> Unit) {
    val pal = rememberSwaraPalette()
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .size(100.dp)
            .graphicsLayer {
                val s = if (pressed) 0.95f else 1f
                scaleX = s
                scaleY = s
            }
            .clip(CircleShape)
            .background(pal.cardElevated)
            .border(1.5.dp, pal.cardBorder, CircleShape)
            .clickable(interactionSource = interaction, indication = RemoteFocus, onClick = onClick),
    ) {
        if (photo != null) {
            AsyncImage(
                model = photo,
                contentDescription = stringResource(R.string.profile_picture_cd),
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
        } else {
            Icon(
                painterResource(R.drawable.add),
                contentDescription = stringResource(R.string.profile_picture_add_cd),
                tint = pal.textSecondary,
                modifier = Modifier.size(34.dp),
            )
        }
    }
}
