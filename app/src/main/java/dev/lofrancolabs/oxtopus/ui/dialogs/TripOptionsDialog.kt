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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import dev.lofrancolabs.oxtopus.data.PhotoStorageHelper
import dev.lofrancolabs.oxtopus.domain.TripAdminRules
import dev.lofrancolabs.oxtopus.domain.TripIconResolver
import dev.lofrancolabs.oxtopus.domain.TripNameFormatter
import dev.lofrancolabs.oxtopus.model.CurrencyOption
import dev.lofrancolabs.oxtopus.model.GroupSummary
import dev.lofrancolabs.oxtopus.ui.components.CategoryTile
import dev.lofrancolabs.oxtopus.ui.components.ShareMigoButton
import dev.lofrancolabs.oxtopus.ui.components.SoftPillBadge
import dev.lofrancolabs.oxtopus.ui.icons.ShareMigoIcons
import dev.lofrancolabs.oxtopus.ui.theme.ShareMigoTheme

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TripOptionsDialog(
    trip: GroupSummary,
    onDismiss: () -> Unit,
    onAddPeople: () -> Unit,
    onSwitchIdentity: (Long) -> Unit,
    onSave: (
        name: String,
        currency: CurrencyOption,
        simplifyDebts: Boolean,
        customPhotoPath: String?
    ) -> Unit,
    onDeleteTrip: () -> Unit
) {
    val c = ShareMigoTheme.colors
    val context = LocalContext.current
    val initialPhotoPath = remember(trip.id) { trip.customPhotoPath }

    var tripName by remember(trip.id) { mutableStateOf(trip.name) }
    var selectedCurrency by remember(trip.id) { mutableStateOf(trip.currency) }
    var simplifyDebts by remember(trip.id) { mutableStateOf(trip.simplifyDebts) }
    var customPhotoPath by remember(trip.id) { mutableStateOf(trip.customPhotoPath) }
    var pendingCropUri by remember { mutableStateOf<Uri?>(null) }
    var errorText by remember { mutableStateOf<String?>(null) }
    var showSwitchIdentityDialog by remember { mutableStateOf(false) }
    var showDeleteConfirmDialog by remember { mutableStateOf(false) }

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
                    text = "Trip options",
                    style = MaterialTheme.typography.titleLarge,
                    color = c.ink
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "Adjust currency, debt simplification, or people in this trip.",
                    fontSize = 13.sp,
                    color = c.muted
                )

                Spacer(modifier = Modifier.height(16.dp))

                // Trip photo picker & preview tile
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    CategoryTile(
                        iconKey = TripIconResolver.resolveFromName(tripName),
                        colorTheme = trip.colorTheme,
                        size = 56.dp,
                        cornerRadius = 18.dp,
                        iconSize = 26.dp,
                        customPhotoPath = customPhotoPath
                    )
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = "Trip photo",
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = c.ink
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            SoftPillBadge(
                                text = if (customPhotoPath == null) "Add photo" else "Change photo",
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
                                    text = "Remove",
                                    containerColor = c.bg,
                                    contentColor = c.debt,
                                    onClick = {
                                        if (customPhotoPath != initialPhotoPath) {
                                            PhotoStorageHelper.deletePhotoIfInternal(context, customPhotoPath)
                                        }
                                        customPhotoPath = null
                                    }
                                )
                            }
                        }
                    }
                }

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

                // People actions
                Text(
                    text = "People",
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = c.muted
                )
                Spacer(modifier = Modifier.height(8.dp))
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = c.bg,
                    border = BorderStroke(1.dp, c.line),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp))
                                .clickable(onClick = onAddPeople)
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = ShareMigoIcons.UserPlus,
                                    contentDescription = null,
                                    tint = c.primary,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(10.dp))
                                Column {
                                    Text(
                                        text = "Add people",
                                        fontSize = 14.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = c.ink
                                    )
                                    Text(
                                        text = "Share the short trip invite link",
                                        fontSize = 12.sp,
                                        color = c.muted
                                    )
                                }
                            }
                            SoftPillBadge(
                                text = "Invite",
                                containerColor = c.mint,
                                contentColor = c.primary,
                                onClick = onAddPeople
                            )
                        }

                        if (trip.members.size > 1) {
                            HorizontalDivider(color = c.line)
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 14.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "Viewing as: ${trip.identityMemberName}",
                                        fontSize = 14.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = c.ink
                                    )
                                    Text(
                                        text = "Change whose balances are shown as yours",
                                        fontSize = 12.sp,
                                        color = c.muted
                                    )
                                }
                                Spacer(modifier = Modifier.width(8.dp))
                                SoftPillBadge(
                                    text = "Switch",
                                    containerColor = c.card,
                                    contentColor = c.primary,
                                    onClick = { showSwitchIdentityDialog = true }
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                // Currency selector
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

                Spacer(modifier = Modifier.height(14.dp))

                // Simplify debts toggle
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = c.bg,
                    border = BorderStroke(1.dp, c.line),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Simplify debts",
                                fontSize = 14.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = c.ink
                            )
                            Text(
                                text = "Combine who owes whom into fewer transfers",
                                fontSize = 12.sp,
                                color = c.muted
                            )
                        }
                        Spacer(modifier = Modifier.width(8.dp))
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

                if (TripAdminRules.canDeleteTrip(trip.members.size)) {
                    Spacer(modifier = Modifier.height(14.dp))
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = c.coralBg,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .clickable { showDeleteConfirmDialog = true }
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = ShareMigoIcons.Trash,
                                contentDescription = null,
                                tint = c.debt,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Column {
                                Text(
                                    text = "Delete trip",
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = c.debt
                                )
                                Text(
                                    text = "Only available before other people join",
                                    fontSize = 12.sp,
                                    color = c.debt.copy(alpha = 0.85f)
                                )
                            }
                        }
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
            previewTitle = "Trip photo preview",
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

    if (showSwitchIdentityDialog) {
        AlertDialog(
            onDismissRequest = { showSwitchIdentityDialog = false },
            containerColor = c.card,
            title = {
                Text(
                    text = "Who are you in this trip?",
                    color = c.ink,
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    trip.members.forEach { member ->
                        val selected = member.id == trip.identityMemberId
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = if (selected) c.mint else c.bg,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .clickable {
                                    onSwitchIdentity(member.id)
                                    showSwitchIdentityDialog = false
                                }
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 14.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = member.name,
                                    fontWeight = FontWeight.SemiBold,
                                    color = c.ink
                                )
                                if (selected) {
                                    Text(
                                        text = "Active",
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = c.primary
                                    )
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showSwitchIdentityDialog = false }) {
                    Text("Close", color = c.primary)
                }
            }
        )
    }

    if (showDeleteConfirmDialog) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirmDialog = false },
            containerColor = c.card,
            title = {
                Text(
                    text = "Delete trip?",
                    color = c.ink,
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Text(
                    text = "Delete \"${trip.name}\"? This cannot be undone.",
                    color = c.muted
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showDeleteConfirmDialog = false
                        onDeleteTrip()
                    }
                ) {
                    Text("Delete", color = c.debt, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteConfirmDialog = false }) {
                    Text("Cancel", color = c.primary)
                }
            }
        )
    }
}
