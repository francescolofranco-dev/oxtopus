package dev.lofrancolabs.oxtopus.ui.screens

import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.lofrancolabs.oxtopus.data.PhotoStorageHelper
import dev.lofrancolabs.oxtopus.domain.TripNameFormatter
import dev.lofrancolabs.oxtopus.model.CurrencyOption
import dev.lofrancolabs.oxtopus.model.GroupSummary
import dev.lofrancolabs.oxtopus.ui.components.ShareMigoButton
import dev.lofrancolabs.oxtopus.ui.components.rememberLocalPhotoBitmap
import dev.lofrancolabs.oxtopus.ui.dialogs.PhotoCropAndPreviewDialog
import dev.lofrancolabs.oxtopus.ui.dialogs.PhotoCropShape
import dev.lofrancolabs.oxtopus.ui.icons.ShareMigoIcons
import dev.lofrancolabs.oxtopus.ui.theme.ShareMigoFontFamily
import dev.lofrancolabs.oxtopus.ui.theme.ShareMigoTheme

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EditTripScreen(
    trip: GroupSummary,
    onDismiss: () -> Unit,
    onSave: (
        name: String,
        currency: CurrencyOption,
        customPhotoPath: String?
    ) -> Unit
) {
    val c = ShareMigoTheme.colors
    val context = LocalContext.current
    val focusManager = LocalFocusManager.current
    val initialPhotoPath = remember(trip.id) { trip.customPhotoPath }

    var tripName by remember(trip.id) { mutableStateOf(trip.name) }
    var selectedCurrency by remember(trip.id) { mutableStateOf(trip.currency) }
    var customPhotoPath by remember(trip.id) { mutableStateOf(trip.customPhotoPath) }
    var pendingCropUri by remember { mutableStateOf<Uri?>(null) }
    var showPhotoOptionsSheet by remember { mutableStateOf(false) }
    var errorText by remember { mutableStateOf<String?>(null) }
    var isNameFocused by remember { mutableStateOf(false) }

    val nameFocusRequester = remember { FocusRequester() }
    val coverBitmap = rememberLocalPhotoBitmap(customPhotoPath)
    val canSave = tripName.trim().isNotEmpty()

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            pendingCropUri = uri
        }
    }

    val launchPhotoPicker = {
        photoPickerLauncher.launch(
            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
        )
    }

    val onPhotoTileClick = {
        if (customPhotoPath == null) {
            launchPhotoPicker()
        } else {
            showPhotoOptionsSheet = true
        }
    }

    val dismissWithoutSaving = {
        if (customPhotoPath != initialPhotoPath) {
            PhotoStorageHelper.deletePhotoIfInternal(context, customPhotoPath)
        }
        onDismiss()
    }

    val attemptSave = {
        val trimmed = TripNameFormatter.capitalizeWords(tripName).trim()
        if (trimmed.isEmpty()) {
            errorText = "Enter a trip name"
            nameFocusRequester.requestFocus()
        } else {
            if (initialPhotoPath != customPhotoPath) {
                PhotoStorageHelper.deletePhotoIfInternal(context, initialPhotoPath)
            }
            onSave(trimmed, selectedCurrency, customPhotoPath)
        }
    }

    BackHandler {
        if (showPhotoOptionsSheet) {
            showPhotoOptionsSheet = false
        } else {
            dismissWithoutSaving()
        }
    }

    Surface(
        modifier = Modifier.fillMaxSize(),
        color = c.bg
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .imePadding(),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Top Bar
            Row(
                modifier = Modifier
                    .widthIn(max = 560.dp)
                    .fillMaxWidth()
                    .padding(horizontal = 18.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Surface(
                        modifier = Modifier
                            .size(38.dp)
                            .clip(CircleShape)
                            .clickable(onClick = dismissWithoutSaving),
                        shape = CircleShape,
                        color = c.card,
                        border = BorderStroke(1.dp, c.line)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = ShareMigoIcons.ArrowLeft,
                                contentDescription = "Back",
                                tint = c.ink,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                    Text(
                        text = "Edit trip",
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold,
                        color = c.ink
                    )
                }

                Surface(
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .clickable { attemptSave() },
                    shape = RoundedCornerShape(50),
                    color = if (canSave) c.primary else c.mint,
                    border = if (canSave) null else BorderStroke(1.dp, c.mintBorder)
                ) {
                    Text(
                        text = "Save",
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        color = if (canSave) c.onPrimary else c.muted,
                        modifier = Modifier.padding(horizontal = 18.dp, vertical = 9.dp)
                    )
                }
            }

            HorizontalDivider(thickness = 1.dp, color = c.line)

            // Main Scrollable Form Content
            Column(
                modifier = Modifier
                    .weight(1f)
                    .widthIn(max = 560.dp)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp, vertical = 22.dp),
                verticalArrangement = Arrangement.spacedBy(24.dp)
            ) {
                // Splitwise-style Identity Row: Photo Tile + Camera Badge alongside Underlined Trip Name + Pencil
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    Box(modifier = Modifier.size(76.dp)) {
                        Box(
                            modifier = Modifier
                                .size(72.dp)
                                .align(Alignment.TopStart)
                                .clip(RoundedCornerShape(18.dp))
                                .border(1.dp, c.line, RoundedCornerShape(18.dp))
                                .background(
                                    Brush.linearGradient(
                                        colors = listOf(
                                            Color(0xFF102A1E),
                                            Color(0xFF1F5F3D),
                                            Color(0xFF133323)
                                        )
                                    )
                                )
                                .clickable(onClick = onPhotoTileClick),
                            contentAlignment = Alignment.Center
                        ) {
                            if (coverBitmap != null) {
                                Image(
                                    bitmap = coverBitmap,
                                    contentDescription = "Trip cover photo",
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize()
                                )
                            } else {
                                Icon(
                                    imageVector = ShareMigoIcons.forKey(trip.icon),
                                    contentDescription = "Add trip photo",
                                    tint = Color.White.copy(alpha = 0.85f),
                                    modifier = Modifier.size(28.dp)
                                )
                            }
                        }

                        Box(
                            modifier = Modifier
                                .size(26.dp)
                                .align(Alignment.BottomEnd)
                                .clip(CircleShape)
                                .background(c.primary)
                                .border(2.dp, c.bg, CircleShape)
                                .clickable(onClick = onPhotoTileClick),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = ShareMigoIcons.Camera,
                                contentDescription = if (customPhotoPath == null) "Add trip photo" else "Change trip photo",
                                tint = c.onPrimary,
                                modifier = Modifier.size(13.dp)
                            )
                        }
                    }

                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "TRIP NAME",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            letterSpacing = 0.6.sp,
                            color = when {
                                errorText != null -> c.debt
                                isNameFocused -> c.primary
                                else -> c.muted
                            }
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { nameFocusRequester.requestFocus() }
                                .padding(bottom = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Box(modifier = Modifier.weight(1f)) {
                                if (tripName.isEmpty()) {
                                    Text(
                                        text = "Enter trip name",
                                        fontSize = 20.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = if (errorText != null) c.debt.copy(alpha = 0.7f) else c.muted.copy(alpha = 0.55f)
                                    )
                                }
                                BasicTextField(
                                    value = tripName,
                                    onValueChange = { next ->
                                        tripName = TripNameFormatter.capitalizeWords(next)
                                        errorText = null
                                    },
                                    singleLine = true,
                                    textStyle = TextStyle(
                                        fontFamily = ShareMigoFontFamily,
                                        fontSize = 20.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = c.ink
                                    ),
                                    cursorBrush = SolidColor(if (errorText != null) c.debt else c.primary),
                                    keyboardOptions = KeyboardOptions(
                                        capitalization = KeyboardCapitalization.Words,
                                        imeAction = ImeAction.Done
                                    ),
                                    keyboardActions = KeyboardActions(
                                        onDone = { focusManager.clearFocus() }
                                    ),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .focusRequester(nameFocusRequester)
                                        .onFocusChanged { isNameFocused = it.isFocused }
                                )
                            }
                            Icon(
                                imageVector = ShareMigoIcons.Edit,
                                contentDescription = "Edit trip name",
                                tint = when {
                                    errorText != null -> c.debt
                                    isNameFocused -> c.primary
                                    else -> c.muted
                                },
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(if (isNameFocused || errorText != null) 2.dp else 1.5.dp)
                                .background(
                                    when {
                                        errorText != null -> c.debt
                                        isNameFocused -> c.primary
                                        else -> c.line
                                    }
                                )
                        )
                        if (errorText != null) {
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = errorText!!,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = c.debt
                            )
                        }
                    }
                }

                // Currency Grouped Radio List Card
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "Currency",
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = c.muted,
                        modifier = Modifier.padding(horizontal = 4.dp)
                    )
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(20.dp),
                        color = c.card,
                        border = BorderStroke(1.dp, c.line)
                    ) {
                        Column(modifier = Modifier.fillMaxWidth()) {
                            CurrencyOption.entries.forEachIndexed { index, option ->
                                if (index > 0) {
                                    HorizontalDivider(thickness = 1.dp, color = c.line)
                                }
                                val selected = selectedCurrency == option
                                val symbolText = option.symbol.trim()
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .background(if (selected) c.mint else Color.Transparent)
                                        .clickable { selectedCurrency = option }
                                        .padding(horizontal = 16.dp, vertical = 13.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(36.dp)
                                            .clip(CircleShape)
                                            .background(if (selected) c.primary else c.bg),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = symbolText,
                                            fontSize = if (symbolText.length > 2) 11.sp else 15.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = if (selected) c.onPrimary else c.ink,
                                            maxLines = 1
                                        )
                                    }
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = option.displayName.substringBefore(" ("),
                                            fontSize = 14.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            color = c.ink,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = option.code,
                                            fontSize = 12.sp,
                                            color = c.muted
                                        )
                                    }
                                    Box(
                                        modifier = Modifier
                                            .size(22.dp)
                                            .clip(CircleShape)
                                            .background(if (selected) c.primary else Color.Transparent)
                                            .border(
                                                width = 1.5.dp,
                                                color = if (selected) c.primary else c.line,
                                                shape = CircleShape
                                            ),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        if (selected) {
                                            Icon(
                                                imageVector = ShareMigoIcons.Check,
                                                contentDescription = "Selected",
                                                tint = c.onPrimary,
                                                modifier = Modifier.size(13.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showPhotoOptionsSheet) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { showPhotoOptionsSheet = false },
            sheetState = sheetState,
            containerColor = c.card,
            contentColor = c.ink
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = "Trip photo",
                    fontSize = 17.sp,
                    fontWeight = FontWeight.Bold,
                    color = c.ink
                )
                Text(
                    text = "Change or remove the trip cover photo.",
                    fontSize = 13.sp,
                    color = c.muted
                )
                Spacer(modifier = Modifier.height(2.dp))
                ShareMigoButton(
                    text = "Change photo",
                    icon = ShareMigoIcons.Camera,
                    onClick = {
                        showPhotoOptionsSheet = false
                        launchPhotoPicker()
                    },
                    modifier = Modifier.fillMaxWidth()
                )
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .clip(RoundedCornerShape(15.dp))
                        .clickable {
                            if (customPhotoPath != initialPhotoPath) {
                                PhotoStorageHelper.deletePhotoIfInternal(context, customPhotoPath)
                            }
                            customPhotoPath = null
                            showPhotoOptionsSheet = false
                        },
                    shape = RoundedCornerShape(15.dp),
                    color = c.bg,
                    border = BorderStroke(1.dp, c.line)
                ) {
                    Row(
                        modifier = Modifier.fillMaxSize(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally)
                    ) {
                        Icon(
                            imageVector = ShareMigoIcons.Trash,
                            contentDescription = null,
                            tint = c.debt,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = "Remove photo",
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold,
                            color = c.debt
                        )
                    }
                }
            }
        }
    }

    pendingCropUri?.let { uri ->
        PhotoCropAndPreviewDialog(
            sourceUri = uri,
            shape = PhotoCropShape.COVER_BANNER,
            previewTitle = tripName.trim().ifEmpty { trip.name },
            filePrefix = "trip",
            onDismiss = { pendingCropUri = null },
            onPhotoSaved = { savedPath ->
                if (customPhotoPath != initialPhotoPath) {
                    PhotoStorageHelper.deletePhotoIfInternal(context, customPhotoPath)
                }
                customPhotoPath = savedPath
                pendingCropUri = null
            }
        )
    }
}
