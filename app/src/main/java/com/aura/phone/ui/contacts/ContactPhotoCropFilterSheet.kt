package com.aura.phone.ui.contacts

import androidx.core.graphics.withTranslation
import androidx.core.graphics.createBitmap
import com.aura.phone.core.designsystem.theme.accentStyle
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.Paint
import android.net.Uri
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.aura.phone.core.designsystem.components.VicePillButton
import com.aura.phone.core.designsystem.components.modalTouchBoundary
import com.aura.phone.core.designsystem.theme.LocalAuraPalette
import com.aura.phone.core.designsystem.theme.NeutralSansFamily
import com.aura.phone.core.designsystem.theme.vicePageBackground
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import androidx.compose.ui.graphics.ColorMatrix as ComposeColorMatrix

/** R11 Photo filter presets matching contact photo crop & filter suggestions. */
enum class PhotoFilterPreset(val label: String) {
    ORIGINAL("Original"),
    VIVID("Vivid"),
    WARM("Warm"),
    COOL("Cool"),
    MONO("Studio"),
    NOIR("Noir")
}

private fun androidColorMatrixForPreset(preset: PhotoFilterPreset): ColorMatrix? = when (preset) {
    PhotoFilterPreset.ORIGINAL -> null
    PhotoFilterPreset.VIVID -> ColorMatrix().apply { setSaturation(1.38f) }
    PhotoFilterPreset.WARM -> ColorMatrix(
        floatArrayOf(
            1.12f, 0f, 0f, 0f, 8f,
            0f, 1.03f, 0f, 0f, 4f,
            0f, 0f, 0.90f, 0f, 0f,
            0f, 0f, 0f, 1f, 0f
        )
    )
    PhotoFilterPreset.COOL -> ColorMatrix(
        floatArrayOf(
            0.92f, 0f, 0f, 0f, 0f,
            0f, 1.02f, 0f, 0f, 4f,
            0f, 0f, 1.15f, 0f, 10f,
            0f, 0f, 0f, 1f, 0f
        )
    )
    PhotoFilterPreset.MONO -> ColorMatrix().apply { setSaturation(0f) }
    PhotoFilterPreset.NOIR -> ColorMatrix().apply {
        setSaturation(0f)
        postConcat(
            ColorMatrix(
                floatArrayOf(
                    1.28f, 0f, 0f, 0f, -26f,
                    0f, 1.28f, 0f, 0f, -26f,
                    0f, 0f, 1.28f, 0f, -26f,
                    0f, 0f, 0f, 1f, 0f
                )
            )
        )
    }
}

private fun composeColorFilterForPreset(preset: PhotoFilterPreset): ColorFilter? {
    val native = androidColorMatrixForPreset(preset) ?: return null
    return ColorFilter.colorMatrix(ComposeColorMatrix(native.array))
}

internal fun decodePreviewBitmapFromUri(context: Context, uri: Uri, maxDimPx: Int = 960): Bitmap? =
    runCatching {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
        val maxSide = maxOf(bounds.outWidth, bounds.outHeight)
        var sample = 1
        while (maxSide / sample > maxDimPx * 2) sample *= 2
        val opts = BitmapFactory.Options().apply { inSampleSize = sample }
        context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, opts) }
    }.getOrNull()

internal fun renderCroppedFilteredPhoto(
    context: Context,
    source: Bitmap,
    preset: PhotoFilterPreset,
    scale: Float,
    offsetX: Float,
    offsetY: Float,
    outputSizePx: Int = 512
): Pair<ByteArray, String?> {
    val output = createBitmap(outputSizePx, outputSizePx, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(output)
    val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    androidColorMatrixForPreset(preset)?.let { paint.colorFilter = ColorMatrixColorFilter(it) }

    val baseScale = maxOf(
        outputSizePx.toFloat() / source.width.coerceAtLeast(1),
        outputSizePx.toFloat() / source.height.coerceAtLeast(1)
    )
    val totalScale = baseScale * scale.coerceIn(1f, 4f)
    val drawW = source.width * totalScale
    val drawH = source.height * totalScale
    val normShiftFactor = outputSizePx.toFloat() / 640f
    val left = (outputSizePx - drawW) / 2f + offsetX * normShiftFactor
    val top = (outputSizePx - drawH) / 2f + offsetY * normShiftFactor

    canvas.withTranslation(left, top) {
        scale(totalScale, totalScale)
        drawBitmap(source, 0f, 0f, paint)
    }

    val jpegOut = ByteArrayOutputStream()
    output.compress(Bitmap.CompressFormat.JPEG, 88, jpegOut)
    val previewFile = runCatching {
        val dir = File(context.cacheDir, "contact_photos").apply { mkdirs() }
        val f = File(dir, "crop_${System.currentTimeMillis()}.jpg")
        FileOutputStream(f).use { output.compress(Bitmap.CompressFormat.JPEG, 90, it) }
        Uri.fromFile(f).toString()
    }.getOrNull()
    output.recycle()
    return jpegOut.toByteArray() to previewFile
}

/** Renders a monogram or emoji badge centered on a 512x512 JPEG contact photo. */
internal fun renderTextBadgeAvatarJpeg(
    context: Context,
    text: String,
    backgroundArgb: Int,
    textArgb: Int = android.graphics.Color.WHITE,
    fontSizePx: Float = 240f
): Pair<ByteArray, String?> {
    val size = 512
    val bmp = createBitmap(size, size, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bmp)
    canvas.drawColor(backgroundArgb)
    val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = textArgb
        textSize = fontSizePx
        textAlign = Paint.Align.CENTER
    }
    val y = size / 2f - (paint.descent() + paint.ascent()) / 2f
    canvas.drawText(text, size / 2f, y, paint)
    val out = ByteArrayOutputStream()
    bmp.compress(Bitmap.CompressFormat.JPEG, 90, out)
    val fileUri = runCatching {
        val dir = File(context.cacheDir, "contact_photos").apply { mkdirs() }
        val file = File(dir, "badge_${System.currentTimeMillis()}.jpg")
        FileOutputStream(file).use { bmp.compress(Bitmap.CompressFormat.JPEG, 92, it) }
        Uri.fromFile(file).toString()
    }.getOrNull()
    bmp.recycle()
    return out.toByteArray() to fileUri
}

/**
 * R11 Contact Photo Crop + Filter Suggestions sheet: Cancel / Choose top pills,
 * circular interactive pan/zoom crop stage, and 3-column Suggestions filter grid.
 */
@Composable
fun ContactPhotoCropFilterSheet(
    imageUri: Uri,
    onDismiss: () -> Unit,
    onChosen: (photoBytes: ByteArray, previewUri: String?) -> Unit
) {
    val palette = LocalAuraPalette.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var sourceBitmap by remember(imageUri) { mutableStateOf<Bitmap?>(null) }
    var selectedPreset by remember { mutableStateOf(PhotoFilterPreset.ORIGINAL) }
    var zoomScale by remember { mutableFloatStateOf(1f) }
    var offsetX by remember { mutableFloatStateOf(0f) }
    var offsetY by remember { mutableFloatStateOf(0f) }
    var isProcessing by remember { mutableStateOf(false) }

    LaunchedEffect(imageUri) {
        sourceBitmap = withContext(Dispatchers.IO) { decodePreviewBitmapFromUri(context, imageUri) }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .modalTouchBoundary()
            .vicePageBackground()
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(horizontal = 16.dp, vertical = 10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            VicePillButton(
                label = "Cancel",
                enabled = !isProcessing,
                onClick = onDismiss
            )
            VicePillButton(
                label = if (isProcessing) "Saving…" else "Choose",
                enabled = !isProcessing && sourceBitmap != null,
                containerColor = palette.characterPink,
                contentColor = palette.background,
                showBorder = false,
                onClick = {
                    val bmp = sourceBitmap ?: return@VicePillButton
                    isProcessing = true
                    scope.launch {
                        val (bytes, uriOut) = withContext(Dispatchers.Default) {
                            renderCroppedFilteredPhoto(
                                context = context,
                                source = bmp,
                                preset = selectedPreset,
                                scale = zoomScale,
                                offsetX = offsetX,
                                offsetY = offsetY
                            )
                        }
                        isProcessing = false
                        onChosen(bytes, uriOut)
                    }
                }
            )
        }

        Spacer(Modifier.height(14.dp))

        // Circular crop canvas (R11)
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(1f)
                .clip(CircleShape)
                .background(palette.primarySurface)
                .border(1.dp, palette.subtleOutline, CircleShape)
                .pointerInput(Unit) {
                    detectTransformGestures { _, pan, zoom, _ ->
                        zoomScale = (zoomScale * zoom).coerceIn(1f, 4f)
                        val maxShift = 220f * zoomScale
                        offsetX = (offsetX + pan.x).coerceIn(-maxShift, maxShift)
                        offsetY = (offsetY + pan.y).coerceIn(-maxShift, maxShift)
                    }
                },
            contentAlignment = Alignment.Center
        ) {
            val bmp = sourceBitmap
            if (bmp != null) {
                Image(
                    bitmap = bmp.asImageBitmap(),
                    contentDescription = "Crop and zoom contact photo",
                    contentScale = ContentScale.Crop,
                    colorFilter = composeColorFilterForPreset(selectedPreset),
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer {
                            scaleX = zoomScale
                            scaleY = zoomScale
                            translationX = offsetX
                            translationY = offsetY
                        }
                )
            } else {
                Text(
                    text = "Loading photo…",
                    fontFamily = NeutralSansFamily,
                    fontSize = 14.sp,
                    color = palette.secondaryText
                )
            }
        }

        Spacer(Modifier.height(16.dp))
        Text(
            text = "Suggestions",
            fontFamily = NeutralSansFamily,
            fontSize = 16.sp,
            fontWeight = FontWeight.SemiBold,
            style = accentStyle(palette.primaryText),
            modifier = Modifier.padding(horizontal = 4.dp)
        )
        Spacer(Modifier.height(10.dp))

        val bmp = sourceBitmap
        LazyVerticalGrid(
            columns = GridCells.Fixed(3),
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            contentPadding = PaddingValues(bottom = 12.dp)
        ) {
            items(PhotoFilterPreset.entries) { preset ->
                val isSelected = selectedPreset == preset
                Column(
                    modifier = Modifier
                        .clip(RoundedCornerShape(18.dp))
                        .background(palette.primarySurface)
                        .border(
                            width = if (isSelected) 2.dp else 0.75.dp,
                            color = if (isSelected) palette.characterPink else palette.subtleOutline,
                            shape = RoundedCornerShape(18.dp)
                        )
                        .clickable(role = Role.Button) { selectedPreset = preset }
                        .padding(8.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Box(
                        modifier = Modifier
                            .size(72.dp)
                            .clip(CircleShape)
                            .background(palette.secondarySurface),
                        contentAlignment = Alignment.Center
                    ) {
                        if (bmp != null) {
                            Image(
                                bitmap = bmp.asImageBitmap(),
                                contentDescription = preset.label,
                                contentScale = ContentScale.Crop,
                                colorFilter = composeColorFilterForPreset(preset),
                                modifier = Modifier.fillMaxSize()
                            )
                        }
                    }
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = preset.label,
                        fontFamily = NeutralSansFamily,
                        fontSize = 12.sp,
                        fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                        style = accentStyle(if (isSelected) palette.characterPink else palette.primaryText, enabled = isSelected),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}
