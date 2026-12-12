package dev.lofrancolabs.oxtopus.ui.dialogs

import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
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
import dev.lofrancolabs.oxtopus.ui.components.rememberLocalPhotoBitmap
import dev.lofrancolabs.oxtopus.ui.icons.ShareMigoIcons
import dev.lofrancolabs.oxtopus.ui.theme.ShareMigoTheme
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.roundToInt

private enum class CropDragTarget {
    TOP_LEFT,
    TOP_RIGHT,
    BOTTOM_LEFT,
    BOTTOM_RIGHT,
    LEFT_EDGE,
    RIGHT_EDGE,
    TOP_EDGE,
    BOTTOM_EDGE,
    MOVE
}

@Composable
fun ReceiptPhotoAdjustDialog(
    sourceUri: Uri,
    title: String,
    onDismiss: () -> Unit,
    onReceiptSaved: (String) -> Unit
) {
    val c = ShareMigoTheme.colors
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current

    var isLoading by remember(sourceUri) { mutableStateOf(true) }
    var baseBitmap by remember(sourceUri) { mutableStateOf<android.graphics.Bitmap?>(null) }

    LaunchedEffect(sourceUri) {
        isLoading = true
        baseBitmap = PhotoStorageHelper.loadOrientedBitmap(
            context = context,
            sourceUri = sourceUri,
            maxDimensionPx = 1800
        )
        isLoading = false
    }

    var quarterTurns by remember(sourceUri) { mutableIntStateOf(0) }
    var leftNorm by remember(sourceUri) { mutableFloatStateOf(0f) }
    var topNorm by remember(sourceUri) { mutableFloatStateOf(0f) }
    var rightNorm by remember(sourceUri) { mutableFloatStateOf(1f) }
    var bottomNorm by remember(sourceUri) { mutableFloatStateOf(1f) }
    var isPreviewMode by remember(sourceUri) { mutableStateOf(false) }
    var isSaving by remember { mutableStateOf(false) }
    var saveError by remember { mutableStateOf<String?>(null) }
    var stageSizePx by remember { mutableStateOf(IntSize.Zero) }

    val rotatedBitmap = remember(baseBitmap, quarterTurns) {
        baseBitmap?.let { PhotoStorageHelper.rotateBitmapQuarterTurns(it, quarterTurns) }
    }

    val previewBitmap = remember(
        rotatedBitmap,
        leftNorm,
        topNorm,
        rightNorm,
        bottomNorm,
        isPreviewMode
    ) {
        if (isPreviewMode && rotatedBitmap != null) {
            PhotoStorageHelper.createRectangularCroppedBitmap(
                rotatedBitmap = rotatedBitmap,
                leftNorm = leftNorm,
                topNorm = topNorm,
                rightNorm = rightNorm,
                bottomNorm = bottomNorm
            )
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
                    text = "Adjust receipt photo",
                    style = MaterialTheme.typography.titleMedium,
                    color = c.ink,
                    modifier = Modifier.align(Alignment.Start)
                )
                if (title.isNotBlank()) {
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = title,
                        style = MaterialTheme.typography.bodySmall,
                        color = c.muted,
                        modifier = Modifier.align(Alignment.Start)
                    )
                }
                Spacer(modifier = Modifier.height(12.dp))

                when {
                    isLoading -> {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(300.dp)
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
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            ReceiptModePill(
                                label = "Crop & Rotate",
                                selected = !isPreviewMode,
                                onClick = { isPreviewMode = false },
                                modifier = Modifier.weight(1f)
                            )
                            ReceiptModePill(
                                label = "Preview",
                                selected = isPreviewMode,
                                onClick = { isPreviewMode = true },
                                modifier = Modifier.weight(1f)
                            )
                        }

                        Spacer(modifier = Modifier.height(14.dp))

                        if (!isPreviewMode) {
                            val imageBitmap = remember(rotatedBitmap) { rotatedBitmap.asImageBitmap() }
                            val touchThresholdPx = with(density) { 28.dp.toPx() }
                            val minNormSize = 0.15f

                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(300.dp)
                                    .clip(RoundedCornerShape(20.dp))
                                    .background(Color.Black)
                                    .onSizeChanged { stageSizePx = it }
                                    .pointerInput(rotatedBitmap, stageSizePx) {
                                        if (stageSizePx.width <= 0 || stageSizePx.height <= 0) return@pointerInput
                                        val scale = CropGeometry.fitInsideStageScale(
                                            bitmapWidth = rotatedBitmap.width,
                                            bitmapHeight = rotatedBitmap.height,
                                            stageWidthPx = stageSizePx.width.toFloat(),
                                            stageHeightPx = stageSizePx.height.toFloat()
                                        )
                                        val drawnW = (rotatedBitmap.width * scale).coerceAtLeast(1f)
                                        val drawnH = (rotatedBitmap.height * scale).coerceAtLeast(1f)
                                        val imgLeft = (stageSizePx.width - drawnW) / 2f
                                        val imgTop = (stageSizePx.height - drawnH) / 2f

                                        var dragTarget: CropDragTarget? = null
                                        detectDragGestures(
                                            onDragStart = { start ->
                                                val cropL = imgLeft + leftNorm * drawnW
                                                val cropT = imgTop + topNorm * drawnH
                                                val cropR = imgLeft + rightNorm * drawnW
                                                val cropB = imgTop + bottomNorm * drawnH

                                                val dTL = hypot(start.x - cropL, start.y - cropT)
                                                val dTR = hypot(start.x - cropR, start.y - cropT)
                                                val dBL = hypot(start.x - cropL, start.y - cropB)
                                                val dBR = hypot(start.x - cropR, start.y - cropB)

                                                val nearestCorner = listOf(
                                                    CropDragTarget.TOP_LEFT to dTL,
                                                    CropDragTarget.TOP_RIGHT to dTR,
                                                    CropDragTarget.BOTTOM_LEFT to dBL,
                                                    CropDragTarget.BOTTOM_RIGHT to dBR
                                                ).minByOrNull { it.second }

                                                dragTarget = when {
                                                    nearestCorner != null && nearestCorner.second <= touchThresholdPx * 1.4f ->
                                                        nearestCorner.first
                                                    abs(start.x - cropL) <= touchThresholdPx && start.y in (cropT - touchThresholdPx)..(cropB + touchThresholdPx) ->
                                                        CropDragTarget.LEFT_EDGE
                                                    abs(start.x - cropR) <= touchThresholdPx && start.y in (cropT - touchThresholdPx)..(cropB + touchThresholdPx) ->
                                                        CropDragTarget.RIGHT_EDGE
                                                    abs(start.y - cropT) <= touchThresholdPx && start.x in (cropL - touchThresholdPx)..(cropR + touchThresholdPx) ->
                                                        CropDragTarget.TOP_EDGE
                                                    abs(start.y - cropB) <= touchThresholdPx && start.x in (cropL - touchThresholdPx)..(cropR + touchThresholdPx) ->
                                                        CropDragTarget.BOTTOM_EDGE
                                                    start.x in cropL..cropR && start.y in cropT..cropB ->
                                                        CropDragTarget.MOVE
                                                    else -> null
                                                }
                                            },
                                            onDragEnd = { dragTarget = null },
                                            onDragCancel = { dragTarget = null },
                                            onDrag = { change, dragAmount ->
                                                val target = dragTarget ?: return@detectDragGestures
                                                change.consume()
                                                val dxNorm = dragAmount.x / drawnW
                                                val dyNorm = dragAmount.y / drawnH
                                                when (target) {
                                                    CropDragTarget.TOP_LEFT -> {
                                                        leftNorm = (leftNorm + dxNorm).coerceIn(0f, rightNorm - minNormSize)
                                                        topNorm = (topNorm + dyNorm).coerceIn(0f, bottomNorm - minNormSize)
                                                    }
                                                    CropDragTarget.TOP_RIGHT -> {
                                                        rightNorm = (rightNorm + dxNorm).coerceIn(leftNorm + minNormSize, 1f)
                                                        topNorm = (topNorm + dyNorm).coerceIn(0f, bottomNorm - minNormSize)
                                                    }
                                                    CropDragTarget.BOTTOM_LEFT -> {
                                                        leftNorm = (leftNorm + dxNorm).coerceIn(0f, rightNorm - minNormSize)
                                                        bottomNorm = (bottomNorm + dyNorm).coerceIn(topNorm + minNormSize, 1f)
                                                    }
                                                    CropDragTarget.BOTTOM_RIGHT -> {
                                                        rightNorm = (rightNorm + dxNorm).coerceIn(leftNorm + minNormSize, 1f)
                                                        bottomNorm = (bottomNorm + dyNorm).coerceIn(topNorm + minNormSize, 1f)
                                                    }
                                                    CropDragTarget.LEFT_EDGE -> {
                                                        leftNorm = (leftNorm + dxNorm).coerceIn(0f, rightNorm - minNormSize)
                                                    }
                                                    CropDragTarget.RIGHT_EDGE -> {
                                                        rightNorm = (rightNorm + dxNorm).coerceIn(leftNorm + minNormSize, 1f)
                                                    }
                                                    CropDragTarget.TOP_EDGE -> {
                                                        topNorm = (topNorm + dyNorm).coerceIn(0f, bottomNorm - minNormSize)
                                                    }
                                                    CropDragTarget.BOTTOM_EDGE -> {
                                                        bottomNorm = (bottomNorm + dyNorm).coerceIn(topNorm + minNormSize, 1f)
                                                    }
                                                    CropDragTarget.MOVE -> {
                                                        val w = rightNorm - leftNorm
                                                        val h = bottomNorm - topNorm
                                                        val newL = (leftNorm + dxNorm).coerceIn(0f, 1f - w)
                                                        val newT = (topNorm + dyNorm).coerceIn(0f, 1f - h)
                                                        leftNorm = newL
                                                        rightNorm = newL + w
                                                        topNorm = newT
                                                        bottomNorm = newT + h
                                                    }
                                                }
                                            }
                                        )
                                    }
                            ) {
                                Canvas(modifier = Modifier.fillMaxSize()) {
                                    val scale = CropGeometry.fitInsideStageScale(
                                        bitmapWidth = rotatedBitmap.width,
                                        bitmapHeight = rotatedBitmap.height,
                                        stageWidthPx = size.width,
                                        stageHeightPx = size.height
                                    )
                                    val drawnW = rotatedBitmap.width * scale
                                    val drawnH = rotatedBitmap.height * scale
                                    val imgLeft = (size.width - drawnW) / 2f
                                    val imgTop = (size.height - drawnH) / 2f

                                    drawImage(
                                        image = imageBitmap,
                                        dstOffset = IntOffset(imgLeft.roundToInt(), imgTop.roundToInt()),
                                        dstSize = IntSize(drawnW.roundToInt().coerceAtLeast(1), drawnH.roundToInt().coerceAtLeast(1))
                                    )
                                }

                                Canvas(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
                                ) {
                                    val scale = CropGeometry.fitInsideStageScale(
                                        bitmapWidth = rotatedBitmap.width,
                                        bitmapHeight = rotatedBitmap.height,
                                        stageWidthPx = size.width,
                                        stageHeightPx = size.height
                                    )
                                    val drawnW = rotatedBitmap.width * scale
                                    val drawnH = rotatedBitmap.height * scale
                                    val imgLeft = (size.width - drawnW) / 2f
                                    val imgTop = (size.height - drawnH) / 2f

                                    val cropL = imgLeft + leftNorm * drawnW
                                    val cropT = imgTop + topNorm * drawnH
                                    val cropW = ((rightNorm - leftNorm) * drawnW).coerceAtLeast(1f)
                                    val cropH = ((bottomNorm - topNorm) * drawnH).coerceAtLeast(1f)
                                    val cropTopLeft = Offset(cropL, cropT)
                                    val cropSize = Size(cropW, cropH)

                                    drawRect(Color.Black.copy(alpha = 0.56f))
                                    drawRect(
                                        color = Color.Transparent,
                                        topLeft = cropTopLeft,
                                        size = cropSize,
                                        blendMode = BlendMode.Clear
                                    )
                                    drawRect(
                                        color = Color.White.copy(alpha = 0.92f),
                                        topLeft = cropTopLeft,
                                        size = cropSize,
                                        style = Stroke(width = 2.dp.toPx())
                                    )

                                    val handleRadius = 7.dp.toPx()
                                    val corners = listOf(
                                        Offset(cropL, cropT),
                                        Offset(cropL + cropW, cropT),
                                        Offset(cropL, cropT + cropH),
                                        Offset(cropL + cropW, cropT + cropH)
                                    )
                                    corners.forEach { corner ->
                                        drawCircle(
                                            color = Color.White,
                                            radius = handleRadius,
                                            center = corner
                                        )
                                    }
                                }
                            }

                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = "Drag corners or edges to crop receipt",
                                style = MaterialTheme.typography.bodySmall,
                                color = c.muted
                            )

                            Spacer(modifier = Modifier.height(12.dp))

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                ReceiptIconActionPill(
                                    icon = ShareMigoIcons.RotateLeft,
                                    label = "Rotate left",
                                    onClick = {
                                        quarterTurns = (quarterTurns + 3) % 4
                                        leftNorm = 0f
                                        topNorm = 0f
                                        rightNorm = 1f
                                        bottomNorm = 1f
                                    },
                                    modifier = Modifier.weight(1f)
                                )
                                ReceiptIconActionPill(
                                    icon = ShareMigoIcons.RotateRight,
                                    label = "Rotate right",
                                    onClick = {
                                        quarterTurns = (quarterTurns + 1) % 4
                                        leftNorm = 0f
                                        topNorm = 0f
                                        rightNorm = 1f
                                        bottomNorm = 1f
                                    },
                                    modifier = Modifier.weight(1f)
                                )
                                SoftPillBadge(
                                    text = "Reset",
                                    containerColor = c.bg,
                                    contentColor = c.muted,
                                    onClick = {
                                        quarterTurns = 0
                                        leftNorm = 0f
                                        topNorm = 0f
                                        rightNorm = 1f
                                        bottomNorm = 1f
                                    }
                                )
                            }
                        } else if (previewBitmap != null) {
                            val previewImageBitmap = remember(previewBitmap) { previewBitmap.asImageBitmap() }
                            Surface(
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(20.dp),
                                color = c.bg,
                                border = BorderStroke(1.dp, c.line)
                            ) {
                                Column(
                                    modifier = Modifier.padding(16.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Text(
                                        text = "Receipt preview",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = c.muted
                                    )
                                    Image(
                                        bitmap = previewImageBitmap,
                                        contentDescription = "Receipt preview",
                                        contentScale = ContentScale.Fit,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .heightIn(max = 320.dp)
                                            .clip(RoundedCornerShape(14.dp))
                                    )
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
                                text = if (isSaving) "Saving…" else "Save receipt",
                                enabled = !isSaving,
                                onClick = {
                                    isSaving = true
                                    saveError = null
                                    scope.launch {
                                        val finalBitmap = previewBitmap ?: PhotoStorageHelper.createRectangularCroppedBitmap(
                                            rotatedBitmap = rotatedBitmap,
                                            leftNorm = leftNorm,
                                            topNorm = topNorm,
                                            rightNorm = rightNorm,
                                            bottomNorm = bottomNorm
                                        )
                                        val savedPath = PhotoStorageHelper.saveBitmapToInternalStorage(
                                            context = context,
                                            bitmap = finalBitmap,
                                            prefix = "receipt"
                                        )
                                        isSaving = false
                                        if (savedPath != null) {
                                            onReceiptSaved(savedPath)
                                        } else {
                                            saveError = "Failed to save receipt photo."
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
fun ReceiptLightboxDialog(
    receiptPhotoPath: String,
    title: String,
    onDismiss: () -> Unit
) {
    val c = ShareMigoTheme.colors
    val receiptBitmap = rememberLocalPhotoBitmap(receiptPhotoPath)
    var zoom by remember(receiptPhotoPath) { mutableFloatStateOf(1f) }
    var panOffset by remember(receiptPhotoPath) { mutableStateOf(Offset.Zero) }

    Dialog(
        onDismissRequest = onDismiss,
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
                modifier = Modifier.padding(20.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = title.ifBlank { "Receipt" },
                            style = MaterialTheme.typography.titleMedium,
                            color = c.ink
                        )
                        Text(
                            text = "Pinch to zoom receipt",
                            style = MaterialTheme.typography.bodySmall,
                            color = c.muted
                        )
                    }
                    if (zoom > 1.02f) {
                        SoftPillBadge(
                            text = "Reset zoom",
                            containerColor = c.bg,
                            contentColor = c.primary,
                            onClick = {
                                zoom = 1f
                                panOffset = Offset.Zero
                            }
                        )
                    }
                }

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(420.dp)
                        .clip(RoundedCornerShape(20.dp))
                        .background(Color.Black)
                        .pointerInput(receiptPhotoPath) {
                            detectTransformGestures { _, pan, gestureZoom, _ ->
                                val nextZoom = (zoom * gestureZoom).coerceIn(1f, 4f)
                                if (nextZoom <= 1.01f) {
                                    zoom = 1f
                                    panOffset = Offset.Zero
                                } else {
                                    val maxX = size.width * (nextZoom - 1f) / 2f
                                    val maxY = size.height * (nextZoom - 1f) / 2f
                                    zoom = nextZoom
                                    panOffset = Offset(
                                        x = (panOffset.x + pan.x).coerceIn(-maxX, maxX),
                                        y = (panOffset.y + pan.y).coerceIn(-maxY, maxY)
                                    )
                                }
                            }
                        },
                    contentAlignment = Alignment.Center
                ) {
                    if (receiptBitmap != null) {
                        Image(
                            bitmap = receiptBitmap,
                            contentDescription = "$title receipt",
                            contentScale = ContentScale.Fit,
                            modifier = Modifier
                                .fillMaxSize()
                                .graphicsLayer {
                                    scaleX = zoom
                                    scaleY = zoom
                                    translationX = panOffset.x
                                    translationY = panOffset.y
                                }
                        )
                    } else {
                        Text(
                            text = "Receipt image unavailable",
                            style = MaterialTheme.typography.bodyMedium,
                            color = Color.White.copy(alpha = 0.7f)
                        )
                    }
                }

                ShareMigoButton(
                    text = "Close",
                    onClick = onDismiss,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
    }
}

@Composable
private fun ReceiptModePill(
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
private fun ReceiptIconActionPill(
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
