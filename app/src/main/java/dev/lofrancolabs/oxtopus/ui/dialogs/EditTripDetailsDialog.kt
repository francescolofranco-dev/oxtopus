package dev.lofrancolabs.oxtopus.ui.dialogs

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import dev.lofrancolabs.oxtopus.data.PhotoStorageHelper
import dev.lofrancolabs.oxtopus.domain.TripNameFormatter
import dev.lofrancolabs.oxtopus.model.CurrencyOption
import dev.lofrancolabs.oxtopus.model.GroupSummary
import dev.lofrancolabs.oxtopus.ui.components.ShareMigoButton
import dev.lofrancolabs.oxtopus.ui.components.SoftPillBadge
import dev.lofrancolabs.oxtopus.ui.components.TripCoverPickerCard
import dev.lofrancolabs.oxtopus.ui.theme.ShareMigoTheme

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun EditTripDetailsDialog(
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
    val initialPhotoPath = remember(trip.id) { trip.customPhotoPath }

    var tripName by remember(trip.id) { mutableStateOf(trip.name) }
    var selectedCurrency by remember(trip.id) { mutableStateOf(trip.currency) }
    var customPhotoPath by remember(trip.id) { mutableStateOf(trip.customPhotoPath) }
    var pendingCropUri by remember { mutableStateOf<Uri?>(null) }
    var errorText by remember { mutableStateOf<String?>(null) }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            pendingCropUri = uri
        }
    }

    val dismissWithoutSaving = {
        if (customPhotoPath != initialPhotoPath) {
            PhotoStorageHelper.deletePhotoIfInternal(context, customPhotoPath)
        }
        onDismiss()
    }

    Dialog(onDismissRequest = dismissWithoutSaving) {
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = c.card,
            tonalElevation = 4.dp
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(20.dp)
            ) {
                Text(
                    text = "Edit trip",
                    style = MaterialTheme.typography.titleLarge,
                    color = c.ink
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "Update the cover photo, trip name, or currency.",
                    fontSize = 13.sp,
                    color = c.muted
                )

                Spacer(modifier = Modifier.height(16.dp))

                TripCoverPickerCard(
                    tripName = tripName,
                    customPhotoPath = customPhotoPath,
                    onPickPhoto = {
                        photoPickerLauncher.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                        )
                    },
                    onRemovePhoto = if (customPhotoPath != null) {
                        {
                            if (customPhotoPath != initialPhotoPath) {
                                PhotoStorageHelper.deletePhotoIfInternal(context, customPhotoPath)
                            }
                            customPhotoPath = null
                        }
                    } else {
                        null
                    }
                )

                Spacer(modifier = Modifier.height(14.dp))

                OutlinedTextField(
                    value = tripName,
                    onValueChange = {
                        tripName = TripNameFormatter.capitalizeWords(it)
                        errorText = null
                    },
                    label = { Text("Trip name") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = c.primary,
                        unfocusedBorderColor = c.line,
                        focusedLabelColor = c.primary,
                        unfocusedLabelColor = c.muted,
                        focusedTextColor = c.ink,
                        unfocusedTextColor = c.ink
                    )
                )

                Spacer(modifier = Modifier.height(14.dp))

                Text(
                    text = "Currency",
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = c.muted
                )
                Spacer(modifier = Modifier.height(8.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    CurrencyOption.entries.forEach { option ->
                        val selected = selectedCurrency == option
                        SoftPillBadge(
                            text = "${option.code} · ${option.symbol}",
                            containerColor = if (selected) c.primary else c.bg,
                            contentColor = if (selected) c.onPrimary else c.ink,
                            onClick = { selectedCurrency = option }
                        )
                    }
                }

                if (errorText != null) {
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = errorText!!,
                        fontSize = 12.sp,
                        color = c.debt
                    )
                }

                Spacer(modifier = Modifier.height(18.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    ShareMigoButton(
                        text = "Cancel",
                        onClick = dismissWithoutSaving,
                        isSecondary = true,
                        modifier = Modifier.weight(1f)
                    )
                    ShareMigoButton(
                        text = "Save",
                        onClick = {
                            val trimmed = TripNameFormatter.capitalizeWords(tripName).trim()
                            if (trimmed.isEmpty()) {
                                errorText = "Enter a trip name"
                                return@ShareMigoButton
                            }
                            if (initialPhotoPath != customPhotoPath) {
                                PhotoStorageHelper.deletePhotoIfInternal(context, initialPhotoPath)
                            }
                            onSave(
                                trimmed,
                                selectedCurrency,
                                customPhotoPath
                            )
                        },
                        modifier = Modifier.weight(1f)
                    )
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
