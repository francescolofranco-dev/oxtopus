package dev.lofrancolabs.oxtopus.ui.dialogs

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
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
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import dev.lofrancolabs.oxtopus.data.PhotoStorageHelper
import dev.lofrancolabs.oxtopus.domain.TripIconResolver
import dev.lofrancolabs.oxtopus.domain.TripNameFormatter
import dev.lofrancolabs.oxtopus.model.CurrencyOption
import dev.lofrancolabs.oxtopus.model.GroupSummary
import dev.lofrancolabs.oxtopus.model.GroupThemeColor
import dev.lofrancolabs.oxtopus.ui.components.CategoryTile
import dev.lofrancolabs.oxtopus.ui.components.ShareMigoButton
import dev.lofrancolabs.oxtopus.ui.components.SoftPillBadge
import dev.lofrancolabs.oxtopus.ui.theme.ShareMigoTheme

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CreateEditGroupDialog(
    defaultSimplifyDebts: Boolean,
    editingGroup: GroupSummary? = null,
    onDismiss: () -> Unit,
    onSave: (
        groupId: Long?,
        name: String,
        currency: CurrencyOption,
        simplifyDebts: Boolean,
        customPhotoPath: String?
    ) -> Unit
) {
    val c = ShareMigoTheme.colors
    val context = LocalContext.current

    var tripName by remember { mutableStateOf(editingGroup?.name ?: "") }
    var selectedCurrency by remember { mutableStateOf(editingGroup?.currency ?: CurrencyOption.EUR) }
    var simplifyDebts by remember { mutableStateOf(editingGroup?.simplifyDebts ?: defaultSimplifyDebts) }
    var customPhotoPath by remember { mutableStateOf(editingGroup?.customPhotoPath) }
    var pendingCropUri by remember { mutableStateOf<Uri?>(null) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    val resolvedIcon = remember(tripName) { TripIconResolver.resolveFromName(tripName) }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            pendingCropUri = uri
        }
    }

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
                modifier = Modifier
                    .verticalScroll(rememberScrollState())
                    .padding(22.dp)
            ) {
                Text(
                    text = if (editingGroup == null) "Create a trip" else "Edit trip",
                    style = MaterialTheme.typography.titleMedium,
                    color = c.ink
                )
                Spacer(modifier = Modifier.height(14.dp))

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    CategoryTile(
                        iconKey = resolvedIcon,
                        colorTheme = GroupThemeColor.MINT,
                        customPhotoPath = customPhotoPath,
                        size = 56.dp,
                        cornerRadius = 18.dp,
                        iconSize = 26.dp
                    )
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            SoftPillBadge(
                                text = if (customPhotoPath == null) "Upload photo" else "Change photo",
                                containerColor = c.mint,
                                contentColor = c.primary,
                                onClick = {
                                    photoPickerLauncher.launch(
                                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                    )
                                }
                            )
                            if (customPhotoPath != null) {
                                SoftPillBadge(
                                    text = "Remove photo",
                                    containerColor = c.bg,
                                    contentColor = c.muted,
                                    onClick = {
                                        val oldPath = customPhotoPath
                                        customPhotoPath = null
                                        if (oldPath != editingGroup?.customPhotoPath) {
                                            PhotoStorageHelper.deletePhotoIfInternal(context, oldPath)
                                        }
                                    }
                                )
                            }
                        }
                        Text(
                            text = "Icon adapts automatically to your trip name, or upload a photo.",
                            style = MaterialTheme.typography.bodySmall,
                            color = c.muted
                        )
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                OutlinedTextField(
                    value = tripName,
                    onValueChange = {
                        tripName = TripNameFormatter.capitalizeWords(it)
                        errorMessage = null
                    },
                    label = { Text("Trip name") },
                    placeholder = { Text("Weekend In Lisbon, Alps Ski…") },
                    keyboardOptions = KeyboardOptions(
                        capitalization = KeyboardCapitalization.Words,
                        imeAction = ImeAction.Done
                    ),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                Spacer(modifier = Modifier.height(16.dp))
                Text("Currency", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = c.muted)
                Spacer(modifier = Modifier.height(8.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    CurrencyOption.entries.forEach { option ->
                        val selected = option == selectedCurrency
                        SoftPillBadge(
                            text = "${option.code} ${option.symbol.trim()}",
                            containerColor = if (selected) c.mint else c.bg,
                            contentColor = if (selected) c.primary else c.muted,
                            onClick = { selectedCurrency = option }
                        )
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = c.bg,
                    border = BorderStroke(1.dp, c.line),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .clickable { simplifyDebts = !simplifyDebts }
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Simplify trip debts",
                                fontWeight = FontWeight.Bold,
                                fontSize = 14.sp,
                                color = c.ink
                            )
                            Text(
                                text = "Override default debt simplification for this trip",
                                style = MaterialTheme.typography.bodySmall,
                                color = c.muted
                            )
                        }
                        Switch(
                            checked = simplifyDebts,
                            onCheckedChange = { simplifyDebts = it },
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = c.onPrimary,
                                checkedTrackColor = c.primary,
                                uncheckedThumbColor = c.muted,
                                uncheckedTrackColor = c.card
                            )
                        )
                    }
                }

                if (editingGroup == null) {
                    Spacer(modifier = Modifier.height(12.dp))
                    Text(
                        text = "Once created, share the unique invite link so friends can join directly.",
                        style = MaterialTheme.typography.bodySmall,
                        color = c.muted
                    )
                }

                if (errorMessage != null) {
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = errorMessage!!,
                        color = c.debt,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }

                Spacer(modifier = Modifier.height(18.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    ShareMigoButton(
                        text = "Cancel",
                        isSecondary = true,
                        onClick = {
                            if (customPhotoPath != editingGroup?.customPhotoPath) {
                                PhotoStorageHelper.deletePhotoIfInternal(context, customPhotoPath)
                            }
                            onDismiss()
                        },
                        modifier = Modifier.weight(1f)
                    )
                    ShareMigoButton(
                        text = if (editingGroup == null) "Create trip" else "Save",
                        onClick = {
                            if (tripName.isBlank()) {
                                errorMessage = "Enter a trip name."
                                return@ShareMigoButton
                            }
                            if (editingGroup?.customPhotoPath != null && editingGroup.customPhotoPath != customPhotoPath) {
                                PhotoStorageHelper.deletePhotoIfInternal(context, editingGroup.customPhotoPath)
                            }
                            onSave(
                                editingGroup?.id,
                                TripNameFormatter.capitalizeWords(tripName.trim()),
                                selectedCurrency,
                                simplifyDebts,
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
            shape = PhotoCropShape.ROUNDED_SQUARE,
            previewTitle = tripName.trim().ifEmpty { "New trip" },
            filePrefix = "trip",
            onDismiss = { pendingCropUri = null },
            onPhotoSaved = { savedPath ->
                val oldPath = customPhotoPath
                customPhotoPath = savedPath
                if (oldPath != editingGroup?.customPhotoPath) {
                    PhotoStorageHelper.deletePhotoIfInternal(context, oldPath)
                }
                pendingCropUri = null
            }
        )
    }
}
