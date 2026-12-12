package dev.lofrancolabs.oxtopus.ui.dialogs

import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import dev.lofrancolabs.oxtopus.data.PhotoStorageHelper
import dev.lofrancolabs.oxtopus.domain.CropGeometry
import dev.lofrancolabs.oxtopus.ui.components.ShareMigoButton
import dev.lofrancolabs.oxtopus.ui.components.SoftPillBadge
import dev.lofrancolabs.oxtopus.ui.icons.ShareMigoIcons
import dev.lofrancolabs.oxtopus.ui.theme.ShareMigoTheme
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

enum class PhotoCropShape {
    CIRCLE,
    ROUNDED_SQUARE,
    COVER_BANNER
}

@Composable
fun PhotoCropAndPreviewDialog(
    sourceUri: Uri,
    shape: PhotoCropShape,
    previewTitle: String,
    filePrefix: String,
    onDismiss: () -> Unit,
    onPhotoSaved: (String) -> Unit
) {
    val c = ShareMigoTheme.colors
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val stageSizeDp = 260.dp
    val viewportPx = with(LocalDensity.current) { stageSizeDp.toPx() }

    var isLoading by remember(sourceUri) { mutableStateOf(true) }
    var baseBitmap by remember(sourceUri) { mutableStateOf<android.graphics.Bitmap?>(null) }

    LaunchedEffect(sourceUri) {
        isLoading = true
        baseBitmap = PhotoStorageHelper.loadOrientedBitmap(context, sourceUri)
        isLoading = false
    }

    var quarterTurns by remember(sourceUri) { mutableIntStateOf(0) }
    var zoom by remember(sourceUri) { mutableFloatStateOf(1f) }
    var panOffset by remember(sourceUri) { mutableStateOf(Offset.Zero) }
    var isPreviewMode by remember(sourceUri) { mutableStateOf(false) }
    var previewFullSquare by remember { mutableStateOf(false) }
    var isSaving by remember { mutableStateOf(false) }
    var saveError by remember { mutableStateOf<String?>(null) }
    var bannerStageSizePx by remember { mutableStateOf(IntSize.Zero) }

    val stageWidthPx = if (shape == PhotoCropShape.COVER_BANNER) {
        if (bannerStageSizePx.width > 0) bannerStageSizePx.width.toFloat() else viewportPx
    } else {
        viewportPx
    }
    val stageHeightPx = if (shape == PhotoCropShape.COVER_BANNER) {
        if (bannerStageSizePx.height > 0) bannerStageSizePx.height.toFloat() else viewportPx / 1.6f
    } else {
        viewportPx
    }

    val rotatedBitmap = remember(baseBitmap, quarterTurns) {
        baseBitmap?.let { PhotoStorageHelper.rotateBitmapQuarterTurns(it, quarterTurns) }
    }

    val previewBitmap = remember(
        rotatedBitmap,
        stageWidthPx,
        stageHeightPx,
        zoom,
        panOffset,
        isPreviewMode,
        shape
    ) {
        if (isPreviewMode && rotatedBitmap != null) {
            if (shape == PhotoCropShape.COVER_BANNER) {
                PhotoStorageHelper.createAspectCroppedBitmap(
                    rotatedBitmap = rotatedBitmap,
                    viewportWidthPx = stageWidthPx,
                    viewportHeightPx = stageHeightPx,
                    zoom = zoom,
                    offsetX = panOffset.x,
                    offsetY = panOffset.y
                )
            } else {
                PhotoStorageHelper.createCroppedBitmap(
                    rotatedBitmap = rotatedBitmap,
                    viewportPx = viewportPx,
                    zoom = zoom,
                    offsetX = panOffset.x,
                    offsetY = panOffset.y
                )
            }
        } else {
            null
        }
    }

    Dialog(
        onDismissRequest = { if (!isSaving) onDismiss() },
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 24.dp),
            shape = RoundedCornerShape(26.dp),
            color = c.card
        ) {
            Column(
                modifier = Modifier
                    .verticalScroll(rememberScrollState())
                    .padding(22.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = when (shape) {
                        PhotoCropShape.CIRCLE -> "Adjust profile photo"
                        PhotoCropShape.ROUNDED_SQUARE -> "Adjust trip photo"
                        PhotoCropShape.COVER_BANNER -> "Adjust trip background"
                    },
                    style = MaterialTheme.typography.titleMedium,
                    color = c.ink,
                    modifier = Modifier.align(Alignment.Start)
                )
                Spacer(modifier = Modifier.height(12.dp))

                when {
                    isLoading -> {
                        Box(
                            modifier = Modifier
                                .size(stageSizeDp)
                                .clip(RoundedCornerShape(20.dp))
                                .background(c.bg),
                            contentAlignment = Alignment.Center
                        ) {
                            CircularProgressIndicator(color = c.primary)
                        }
                        Spacer(modifier = Modifier.height(16.dp))
                        ShareMigoButton(
                            text = "Cancel",
                            isSecondary = true,
                            onClick = onDismiss,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }

                    rotatedBitmap == null -> {
                        Text(
                            text = "Could not load that image. Please choose another photo.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = c.debt
                        )
                        Spacer(modifier = Modifier.height(16.dp))
                        ShareMigoButton(
                            text = "Close",
                            isSecondary = true,
                            onClick = onDismiss,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }

                    else -> {
                        // Mode switcher: Crop & Rotate | Preview
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            ModePill(
                                label = "Crop & Rotate",
                                selected = !isPreviewMode,
                                onClick = { isPreviewMode = false },
                                modifier = Modifier.weight(1f)
                            )
                            ModePill(
                                label = "Preview",
                                selected = isPreviewMode,
                                onClick = { isPreviewMode = true },
                                modifier = Modifier.weight(1f)
                            )
                        }

                        Spacer(modifier = Modifier.height(16.dp))

                        if (!isPreviewMode) {
                            val imageBitmap = remember(rotatedBitmap) { rotatedBitmap.asImageBitmap() }
                            val stageModifier = if (shape == PhotoCropShape.COVER_BANNER) {
                                Modifier
                                    .fillMaxWidth()
                                    .aspectRatio(1.6f)
                                    .onSizeChanged { bannerStageSizePx = it }
                            } else {
                                Modifier.size(stageSizeDp)
                            }

                            Box(
                                modifier = stageModifier
                                    .clip(RoundedCornerShape(20.dp))
                                    .background(Color.Black)
                                    .pointerInput(rotatedBitmap, stageWidthPx, stageHeightPx) {
                                        detectTransformGestures { _, pan, gestureZoom, _ ->
                                            val nextZoom = (zoom * gestureZoom).coerceIn(1f, 4f)
                                            val (clampedX, clampedY) = CropGeometry.clampAspectPanOffset(
                                                offsetX = panOffset.x + pan.x,
                                                offsetY = panOffset.y + pan.y,
                                                bitmapWidth = rotatedBitmap.width,
                                                bitmapHeight = rotatedBitmap.height,
                                                viewportWidthPx = stageWidthPx,
                                                viewportHeightPx = stageHeightPx,
                                                zoom = nextZoom
                                            )
                                            zoom = nextZoom
                                            panOffset = Offset(clampedX, clampedY)
                                        }
                                    }
                            ) {
                                Canvas(modifier = Modifier.fillMaxSize()) {
                                    val w = size.width
                                    val h = size.height
                                    val scale = CropGeometry.baseAspectFitScale(
                                        rotatedBitmap.width,
                                        rotatedBitmap.height,
                                        w,
                                        h
                                    ) * zoom
                                    val (clampedX, clampedY) = CropGeometry.clampAspectPanOffset(
                                        offsetX = panOffset.x,
                                        offsetY = panOffset.y,
                                        bitmapWidth = rotatedBitmap.width,
                                        bitmapHeight = rotatedBitmap.height,
                                        viewportWidthPx = w,
                                        viewportHeightPx = h,
                                        zoom = zoom
                                    )
                                    val scaledW = rotatedBitmap.width * scale
                                    val scaledH = rotatedBitmap.height * scale
                                    val imgLeft = (w - scaledW) / 2f + clampedX
                                    val imgTop = (h - scaledH) / 2f + clampedY

                                    drawImage(
                                        image = imageBitmap,
                                        dstOffset = IntOffset(imgLeft.roundToInt(), imgTop.roundToInt()),
                                        dstSize = IntSize(scaledW.roundToInt(), scaledH.roundToInt())
                                    )
                                }

                                // Crop mask + guide lines
                                Canvas(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
                                ) {
                                    drawRect(Color.Black.copy(alpha = 0.56f))
                                    val cornerPx = if (shape == PhotoCropShape.COVER_BANNER) 20.dp.toPx() else 28.dp.toPx()
                                    if (shape == PhotoCropShape.CIRCLE) {
                                        drawCircle(
                                            color = Color.Transparent,
                                            radius = size.minDimension / 2f,
                                            center = center,
                                            blendMode = BlendMode.Clear
                                        )
                                        drawCircle(
                                            color = Color.White.copy(alpha = 0.85f),
                                            radius = size.minDimension / 2f,
                                            center = center,
                                            style = Stroke(width = 2.dp.toPx())
                                        )
                                    } else {
                                        drawRoundRect(
                                            color = Color.Transparent,
                                            cornerRadius = CornerRadius(cornerPx, cornerPx),
                                            blendMode = BlendMode.Clear
                                        )
                                        drawRoundRect(
                                            color = Color.White.copy(alpha = 0.85f),
                                            cornerRadius = CornerRadius(cornerPx, cornerPx),
                                            style = Stroke(width = 2.dp.toPx())
                                        )
                                    }

                                    // Rule-of-thirds guides
                                    val thirdW = size.width / 3f
                                    val thirdH = size.height / 3f
                                    val guideColor = Color.White.copy(alpha = 0.24f)
                                    val strokePx = 1.dp.toPx()
                                    drawLine(guideColor, Offset(thirdW, 0f), Offset(thirdW, size.height), strokePx)
                                    drawLine(guideColor, Offset(thirdW * 2f, 0f), Offset(thirdW * 2f, size.height), strokePx)
                                    drawLine(guideColor, Offset(0f, thirdH), Offset(size.width, thirdH), strokePx)
                                    drawLine(guideColor, Offset(0f, thirdH * 2f), Offset(size.width, thirdH * 2f), strokePx)
                                }
                            }

                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = "Pinch or drag to position",
                                style = MaterialTheme.typography.bodySmall,
                                color = c.muted
                            )

                            Spacer(modifier = Modifier.height(12.dp))

                            // Rotate left / right / reset controls
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                IconActionPill(
                                    icon = ShareMigoIcons.RotateLeft,
                                    label = "Rotate left",
                                    onClick = {
                                        quarterTurns = (quarterTurns + 3) % 4
                                        zoom = 1f
                                        panOffset = Offset.Zero
                                    },
                                    modifier = Modifier.weight(1f)
                                )
                                IconActionPill(
                                    icon = ShareMigoIcons.RotateRight,
                                    label = "Rotate right",
                                    onClick = {
                                        quarterTurns = (quarterTurns + 1) % 4
                                        zoom = 1f
                                        panOffset = Offset.Zero
                                    },
                                    modifier = Modifier.weight(1f)
                                )
                                SoftPillBadge(
                                    text = "Reset",
                                    containerColor = c.bg,
                                    contentColor = c.muted,
                                    onClick = {
                                        quarterTurns = 0
                                        zoom = 1f
                                        panOffset = Offset.Zero
                                    }
                                )
                            }

                            Spacer(modifier = Modifier.height(8.dp))

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Text(
                                    text = "Zoom",
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = c.muted
                                )
                                Slider(
                                    value = zoom,
                                    onValueChange = { nextZoom ->
                                        val (clampedX, clampedY) = CropGeometry.clampAspectPanOffset(
                                            offsetX = panOffset.x,
                                            offsetY = panOffset.y,
                                            bitmapWidth = rotatedBitmap.width,
                                            bitmapHeight = rotatedBitmap.height,
                                            viewportWidthPx = stageWidthPx,
                                            viewportHeightPx = stageHeightPx,
                                            zoom = nextZoom
                                        )
                                        zoom = nextZoom
                                        panOffset = Offset(clampedX, clampedY)
                                    },
                                    valueRange = 1f..4f,
                                    colors = SliderDefaults.colors(
                                        thumbColor = c.primary,
                                        activeTrackColor = c.primary
                                    ),
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        } else if (previewBitmap != null) {
                            val previewImageBitmap = remember(previewBitmap) { previewBitmap.asImageBitmap() }
                            if (shape == PhotoCropShape.COVER_BANNER) {
                                Surface(
                                    modifier = Modifier.fillMaxWidth(),
                                    shape = RoundedCornerShape(20.dp),
                                    color = c.bg,
                                    border = BorderStroke(1.dp, c.line)
                                ) {
                                    Column(
                                        modifier = Modifier.padding(14.dp),
                                        verticalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        Text(
                                            text = "How your trip header will look",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = c.muted
                                        )
                                        Box(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .aspectRatio(1.6f)
                                                .clip(RoundedCornerShape(18.dp))
                                        ) {
                                            Image(
                                                bitmap = previewImageBitmap,
                                                contentDescription = "Trip background preview",
                                                contentScale = ContentScale.Crop,
                                                modifier = Modifier.fillMaxSize()
                                            )
                                            Box(
                                                modifier = Modifier
                                                    .fillMaxSize()
                                                    .background(
                                                        Brush.verticalGradient(
                                                            colors = listOf(
                                                                Color.Black.copy(alpha = 0.18f),
                                                                Color.Transparent,
                                                                Color.Black.copy(alpha = 0.72f)
                                                            )
                                                        )
                                                    )
                                            )
                                            Row(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .padding(12.dp),
                                                horizontalArrangement = Arrangement.SpaceBetween
                                            ) {
                                                Box(
                                                    modifier = Modifier
                                                        .size(30.dp)
                                                        .clip(CircleShape)
                                                        .background(Color.Black.copy(alpha = 0.45f)),
                                                    contentAlignment = Alignment.Center
                                                ) {
                                                    Icon(
                                                        imageVector = ShareMigoIcons.ArrowLeft,
                                                        contentDescription = null,
                                                        tint = Color.White,
                                                        modifier = Modifier.size(15.dp)
                                                    )
                                                }
                                                Box(
                                                    modifier = Modifier
                                                        .size(30.dp)
                                                        .clip(CircleShape)
                                                        .background(Color.Black.copy(alpha = 0.45f)),
                                                    contentAlignment = Alignment.Center
                                                ) {
                                                    Icon(
                                                        imageVector = ShareMigoIcons.Settings,
                                                        contentDescription = null,
                                                        tint = Color.White,
                                                        modifier = Modifier.size(15.dp)
                                                    )
                                                }
                                            }
                                            Column(
                                                modifier = Modifier
                                                    .align(Alignment.BottomStart)
                                                    .padding(14.dp),
                                                verticalArrangement = Arrangement.spacedBy(6.dp)
                                            ) {
                                                Text(
                                                    text = previewTitle.ifBlank { "New Trip" },
                                                    fontSize = 20.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    color = Color.White
                                                )
                                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                                    Row(
                                                        modifier = Modifier
                                                            .clip(RoundedCornerShape(50))
                                                            .background(Color.Black.copy(alpha = 0.48f))
                                                            .padding(horizontal = 8.dp, vertical = 4.dp),
                                                        verticalAlignment = Alignment.CenterVertically,
                                                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                                                    ) {
                                                        Icon(
                                                            imageVector = ShareMigoIcons.Calendar,
                                                            contentDescription = null,
                                                            tint = Color.White,
                                                            modifier = Modifier.size(11.dp)
                                                        )
                                                        Text(
                                                            text = "Trip dates",
                                                            fontSize = 11.sp,
                                                            color = Color.White
                                                        )
                                                    }
                                                    Row(
                                                        modifier = Modifier
                                                            .clip(RoundedCornerShape(50))
                                                            .background(Color.Black.copy(alpha = 0.48f))
                                                            .padding(horizontal = 8.dp, vertical = 4.dp),
                                                        verticalAlignment = Alignment.CenterVertically,
                                                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                                                    ) {
                                                        Icon(
                                                            imageVector = ShareMigoIcons.Users,
                                                            contentDescription = null,
                                                            tint = Color.White,
                                                            modifier = Modifier.size(11.dp)
                                                        )
                                                        Text(
                                                            text = "People",
                                                            fontSize = 11.sp,
                                                            color = Color.White
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            } else {
                                Surface(
                                    modifier = Modifier.fillMaxWidth(),
                                    shape = RoundedCornerShape(20.dp),
                                    color = c.bg,
                                    border = BorderStroke(1.dp, c.line)
                                ) {
                                    Column(
                                        modifier = Modifier.padding(18.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.spacedBy(12.dp)
                                    ) {
                                        Text(
                                            text = if (shape == PhotoCropShape.CIRCLE) {
                                                "How others see your opened profile"
                                            } else {
                                                "How your trip photo appears"
                                            },
                                            style = MaterialTheme.typography.bodySmall,
                                            color = c.muted
                                        )

                                        val largeShape = when {
                                            shape == PhotoCropShape.CIRCLE && !previewFullSquare -> CircleShape
                                            else -> RoundedCornerShape(24.dp)
                                        }

                                        Image(
                                            bitmap = previewImageBitmap,
                                            contentDescription = "Photo preview",
                                            contentScale = ContentScale.Crop,
                                            modifier = Modifier
                                                .size(180.dp)
                                                .clip(largeShape)
                                        )

                                        Text(
                                            text = previewTitle,
                                            style = MaterialTheme.typography.titleMedium,
                                            color = c.ink
                                        )

                                        if (shape == PhotoCropShape.CIRCLE) {
                                            SoftPillBadge(
                                                text = if (previewFullSquare) "View circle avatar" else "View expanded square",
                                                containerColor = c.mint,
                                                contentColor = c.primary,
                                                onClick = { previewFullSquare = !previewFullSquare }
                                            )
                                        }

                                        // Compact badge preview (header / trip list)
                                        Surface(
                                            modifier = Modifier.fillMaxWidth(),
                                            shape = RoundedCornerShape(14.dp),
                                            color = c.card,
                                            border = BorderStroke(1.dp, c.line)
                                        ) {
                                            Row(
                                                modifier = Modifier.padding(12.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                                            ) {
                                                Image(
                                                    bitmap = previewImageBitmap,
                                                    contentDescription = null,
                                                    contentScale = ContentScale.Crop,
                                                    modifier = Modifier
                                                        .size(40.dp)
                                                        .clip(
                                                            if (shape == PhotoCropShape.CIRCLE) CircleShape
                                                            else RoundedCornerShape(13.dp)
                                                        )
                                                )
                                                Column {
                                                    Text(
                                                        text = previewTitle,
                                                        fontWeight = FontWeight.Bold,
                                                        fontSize = 14.sp,
                                                        color = c.ink
                                                    )
                                                    Text(
                                                        text = if (shape == PhotoCropShape.CIRCLE) {
                                                            "Header & trip member badge"
                                                        } else {
                                                            "Trip card icon"
                                                        },
                                                        style = MaterialTheme.typography.bodySmall,
                                                        color = c.muted
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        if (saveError != null) {
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = saveError!!,
                                color = c.debt,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }

                        Spacer(modifier = Modifier.height(16.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            ShareMigoButton(
                                text = if (isPreviewMode) "Back to crop" else "Cancel",
                                isSecondary = true,
                                enabled = !isSaving,
                                onClick = {
                                    if (isPreviewMode) {
                                        isPreviewMode = false
                                    } else {
                                        onDismiss()
                                    }
                                },
                                modifier = Modifier.weight(1f)
                            )
                            ShareMigoButton(
                                text = if (isSaving) "Saving…" else "Save photo",
                                enabled = !isSaving,
                                onClick = {
                                    isSaving = true
                                    saveError = null
                                    scope.launch {
                                        val finalBitmap = previewBitmap ?: if (shape == PhotoCropShape.COVER_BANNER) {
                                            PhotoStorageHelper.createAspectCroppedBitmap(
                                                rotatedBitmap = rotatedBitmap,
                                                viewportWidthPx = stageWidthPx,
                                                viewportHeightPx = stageHeightPx,
                                                zoom = zoom,
                                                offsetX = panOffset.x,
                                                offsetY = panOffset.y
                                            )
                                        } else {
                                            PhotoStorageHelper.createCroppedBitmap(
                                                rotatedBitmap = rotatedBitmap,
                                                viewportPx = viewportPx,
                                                zoom = zoom,
                                                offsetX = panOffset.x,
                                                offsetY = panOffset.y
                                            )
                                        }
                                        val savedPath = PhotoStorageHelper.saveBitmapToInternalStorage(
                                            context = context,
                                            bitmap = finalBitmap,
                                            prefix = filePrefix
                                        )
                                        isSaving = false
                                        if (savedPath != null) {
                                            onPhotoSaved(savedPath)
                                        } else {
                                            saveError = "Failed to save photo."
                                        }
                                    }
                                },
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ModePill(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val c = ShareMigoTheme.colors
    Surface(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(12.dp),
        color = if (selected) c.mint else c.bg,
        border = BorderStroke(1.dp, if (selected) c.primary else c.line)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 9.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = label,
                fontSize = 13.sp,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.SemiBold,
                color = if (selected) c.primary else c.muted
            )
        }
    }
}

@Composable
private fun IconActionPill(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val c = ShareMigoTheme.colors
    Surface(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(10.dp),
        color = c.bg,
        border = BorderStroke(1.dp, c.line)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = c.primary,
                modifier = Modifier.size(16.dp)
            )
            Spacer(modifier = Modifier.size(6.dp))
            Text(
                text = label,
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold,
                color = c.ink
            )
        }
    }
}
