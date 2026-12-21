package com.aura.phone.ui.poster

import androidx.core.graphics.createBitmap
import com.aura.phone.core.designsystem.theme.LocalAuraPalette
import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.ImageDecoder
import android.graphics.Paint
import android.graphics.Rect
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.aura.phone.core.contacts.ContactWriteOperations
import com.aura.phone.core.designsystem.components.VicePillButton
import com.aura.phone.core.designsystem.theme.NeutralSansFamily
import com.aura.phone.core.designsystem.theme.ViceColors
import com.aura.phone.core.poster.model.PosterCuratedPalette
import com.aura.phone.core.poster.model.safeParseHexColor
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream

private enum class AvatarStyle { MONOGRAM, EMOJI, PHOTO }

private const val AVATAR_SIZE = 512

// ImageDecoder applies the source orientation. Bound the decode even for panoramas.
internal fun readAvatarPhoto(context: Context, uri: Uri): Bitmap =
    ImageDecoder.decodeBitmap(ImageDecoder.createSource(context.contentResolver, uri)) { decoder, info, _ ->
        decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
        val w = info.size.width
        val h = info.size.height
        val scale = minOf(1f, 2048f / maxOf(w, h), AVATAR_SIZE.toFloat() / minOf(w, h))
        val width = (w * scale).toInt().coerceAtLeast(1)
        val height = (h * scale).toInt().coerceAtLeast(1)
        decoder.setTargetSize(width, height)
        val side = minOf(width, height)
        val x = (width - side) / 2
        val y = (height - side) / 2
        decoder.crop = Rect(x, y, x + side, y + side)
    }

internal fun renderStudioAvatar(photo: Bitmap?, label: String, background: Int, ink: Int): Bitmap {
    val bitmap = createBitmap(AVATAR_SIZE, AVATAR_SIZE, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bitmap)
    canvas.drawColor(background)
    val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    if (photo != null) {
        canvas.drawBitmap(photo, null, Rect(0, 0, AVATAR_SIZE, AVATAR_SIZE), paint)
    }
    if (label.isNotBlank()) {
        paint.color = ink
        paint.textAlign = Paint.Align.CENTER
        paint.textSize = 210f
        val center = AVATAR_SIZE / 2f
        paint.textSize *= minOf(1f, AVATAR_SIZE * 0.8f / paint.measureText(label).coerceAtLeast(1f))
        if (photo != null) paint.setShadowLayer(8f, 0f, 2f, android.graphics.Color.BLACK)
        canvas.drawText(label, center, center - (paint.descent() + paint.ascent()) / 2f, paint)
    }
    return bitmap
}

private fun String.initials(limit: Int): String {
    val text = uppercase()
    return text.take(text.offsetByCodePoints(0, minOf(limit, text.codePointCount(0, text.length))))
}

@Composable
internal fun StudioAvatarEditor(contactName: String, contactId: Long?, modifier: Modifier) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var style by rememberSaveable { mutableStateOf(AvatarStyle.MONOGRAM) }
    var initials by rememberSaveable {
        mutableStateOf(contactName.trim().split(Regex("\\s+")).take(2)
            .joinToString("") { it.initials(1) }.ifBlank { "LN" })
    }
    var emoji by rememberSaveable { mutableStateOf("🌴") }
    var background by rememberSaveable { mutableStateOf("#291B49") }
    var ink by rememberSaveable { mutableStateOf<String?>(null) }
    var overlay by rememberSaveable { mutableStateOf(false) }
    var photoUri by rememberSaveable { mutableStateOf<Uri?>(null) }
    var pending by rememberSaveable { mutableStateOf<Uri?>(null) }
    var photo by remember { mutableStateOf<Bitmap?>(null) }
    var writing by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) pending = uri
    }
    LaunchedEffect(pending, photoUri) {
        val uri = pending ?: photoUri?.takeIf { photo == null } ?: return@LaunchedEffect
        try {
            photo = withContext(Dispatchers.IO) { readAvatarPhoto(context, uri) }
            photoUri = uri
            if (pending != null) style = AvatarStyle.PHOTO
            error = null
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            if (pending == null) {
                photoUri = null
                if (style == AvatarStyle.PHOTO) style = AvatarStyle.MONOGRAM
            }
            error = "Couldn’t open that photo. Choose another image."
        }
        pending = null
    }

    val isPhoto = style == AvatarStyle.PHOTO
    val hasInitials = style == AvatarStyle.MONOGRAM || (isPhoto && overlay)
    val text = when {
        hasInitials -> initials.trim()
        style == AvatarStyle.EMOJI -> emoji
        else -> ""
    }
    val bg = safeParseHexColor(background, ViceColors.DeepAubergine)
    val defaultInk = if (isPhoto || bg.luminance() < 0.18f) "#FFFFFF" else "#000000"
    val fg = safeParseHexColor(ink ?: defaultInk, Color.White)
    val image = if (isPhoto) photo else null
    val preview = remember(image, text, bg, fg) {
        renderStudioAvatar(image, text, bg.toArgb(), fg.toArgb())
    }
    val ready = !writing && pending == null && (!isPhoto || image != null) && (!hasInitials || text.isNotBlank())

    fun applyPhoto() {
        if (!ready || writing || contactId == null || contactId <= 0) return
        writing = true
        error = null
        scope.launch {
            try {
                val success = withContext(Dispatchers.IO) {
                    val output = ByteArrayOutputStream()
                    check(preview.compress(Bitmap.CompressFormat.JPEG, 92, output))
                    ContactWriteOperations.updateContactPhoto(context, contactId, output.toByteArray())
                }
                if (success) Toast.makeText(context, "Contact photo updated", Toast.LENGTH_SHORT).show()
                else error = "Couldn’t update this contact. Check that it’s writable."
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                error = "Couldn’t update this contact. Try again."
            } finally {
                writing = false
            }
        }
    }
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) applyPhoto() else error = "Allow Contacts access to apply this photo."
    }

    Column(
        modifier.navigationBarsPadding().imePadding().verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Image(
            preview.asImageBitmap(), "Avatar preview",
            Modifier.size(164.dp).clip(CircleShape).border(1.5.dp, ViceColors.SubtleOutline, CircleShape)
        )
        Row(Modifier.horizontalScroll(rememberScrollState()), verticalAlignment = Alignment.CenterVertically) {
            StudioChoice("Monogram", style == AvatarStyle.MONOGRAM) { style = AvatarStyle.MONOGRAM }
            StudioChoice("Emoji", style == AvatarStyle.EMOJI) { style = AvatarStyle.EMOJI }
            if (photo != null) StudioChoice("Photo", isPhoto) { style = AvatarStyle.PHOTO }
            VicePillButton(
                label = "Gallery",
                enabled = pending == null && !writing,
                onClick = {
                    try {
                        picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                    } catch (_: android.content.ActivityNotFoundException) {
                        error = "No photo picker is available."
                    }
                }
            )
        }
        if (pending != null || (isPhoto && photo == null)) Text("Loading photo…", color = studioInk)
        if (isPhoto) {
            Row(Modifier.horizontalScroll(rememberScrollState())) {
                StudioChoice("Photo only", !overlay) { overlay = false }
                StudioChoice("With initials", overlay) { overlay = true }
            }
        }
        if (hasInitials) {
            Row(
                Modifier.clip(RoundedCornerShape(16.dp)).background(LocalAuraPalette.current.primarySurface)
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text("Initials", color = LocalAuraPalette.current.secondaryText, fontSize = 13.sp)
                BasicTextField(
                    value = initials,
                    onValueChange = { initials = it.initials(3) },
                    singleLine = true,
                    textStyle = TextStyle(fontSize = 18.sp, color = studioInk),
                    cursorBrush = SolidColor(studioAccent),
                    modifier = Modifier.width(68.dp)
                )
            }
        } else if (style == AvatarStyle.EMOJI) {
            listOf("🌴", "🕶️", "⚡", "🔥", "🎧", "💎", "🌊", "💜", "👑", "🚀", "🎸", "🌙")
                .chunked(6).forEach { row ->
                    Row(Modifier.horizontalScroll(rememberScrollState())) {
                        row.forEach { item -> StudioChoice(item, item == emoji) { emoji = item } }
                    }
                }
        }
        if (!isPhoto) {
            CuratedColorEditor("Background", PosterCuratedPalette.BACKGROUND_SWATCHES, background) {
                background = it
            }
        }
        if (hasInitials) {
            CuratedColorEditor("Initials color", PosterCuratedPalette.INK_SWATCHES, ink ?: defaultInk) {
                ink = it
            }
        }
        error?.let { Text(it, color = ViceColors.EndCallRed, fontSize = 13.sp) }
        if (contactId != null && contactId > 0) {
            VicePillButton(
                label = if (writing) "Applying…" else "Apply to Contact Photo",
                enabled = ready,
                containerColor = LocalAuraPalette.current.accentOrchid,
                contentColor = LocalAuraPalette.current.callBackground,
                showBorder = false,
                onClick = {
                    if (context.checkSelfPermission(Manifest.permission.WRITE_CONTACTS) == PackageManager.PERMISSION_GRANTED) {
                        applyPhoto()
                    } else permission.launch(Manifest.permission.WRITE_CONTACTS)
                }
            )
        } else {
            Text("Open Poster Studio from a contact to apply this avatar.", color = LocalAuraPalette.current.secondaryText,
                fontFamily = NeutralSansFamily, fontSize = 13.sp)
        }
    }
}
