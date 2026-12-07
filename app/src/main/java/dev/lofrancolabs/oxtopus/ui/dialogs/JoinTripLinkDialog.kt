package dev.lofrancolabs.oxtopus.ui.dialogs

import android.content.ClipboardManager
import android.content.Context
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import dev.lofrancolabs.oxtopus.domain.InviteDecodeResult
import dev.lofrancolabs.oxtopus.domain.InviteLinkCodec
import dev.lofrancolabs.oxtopus.domain.ProfileHelper
import dev.lofrancolabs.oxtopus.domain.SharedTripPayload
import dev.lofrancolabs.oxtopus.model.GroupThemeColor
import dev.lofrancolabs.oxtopus.model.IconKey
import dev.lofrancolabs.oxtopus.model.Member
import dev.lofrancolabs.oxtopus.ui.components.CategoryTile
import dev.lofrancolabs.oxtopus.ui.components.MemberAvatar
import dev.lofrancolabs.oxtopus.ui.components.ShareMigoButton
import dev.lofrancolabs.oxtopus.ui.components.SoftPillBadge
import dev.lofrancolabs.oxtopus.ui.theme.ShareMigoTheme

@Composable
fun JoinTripLinkDialog(
    initialPayload: SharedTripPayload?,
    defaultUserName: String,
    initialError: String? = null,
    findExistingGroupId: (String) -> Long? = { null },
    onOpenExistingTrip: (Long) -> Unit = {},
    onDismiss: () -> Unit,
    onJoinTrip: (
        payload: SharedTripPayload,
        claimedMemberSyncKey: String?,
        newMemberName: String?,
        newMemberColor: GroupThemeColor
    ) -> Unit
) {
    val c = ShareMigoTheme.colors
    val context = LocalContext.current

    var decodedPayload by remember(initialPayload) { mutableStateOf(initialPayload) }
    var rawLinkInput by remember { mutableStateOf("") }
    var errorMessage by remember(initialError) { mutableStateOf(initialError) }
    var isLinkError by remember(initialError, initialPayload) {
        mutableStateOf(initialError != null && initialPayload == null)
    }
    var isNameError by remember(decodedPayload) { mutableStateOf(false) }
    var showCancelConfirm by remember { mutableStateOf(false) }
    var isSubmitting by remember(decodedPayload) { mutableStateOf(false) }
    val existingGroupId = decodedPayload?.let { findExistingGroupId(it.shareToken) }

    val configuredName = remember(defaultUserName) {
        defaultUserName.trim().takeIf { it.isNotBlank() && !it.equals("You", ignoreCase = true) }
    }
    var newNameInput by remember(decodedPayload, configuredName) {
        mutableStateOf(configuredName ?: "")
    }

    Dialog(
        onDismissRequest = {
            if (decodedPayload != null && existingGroupId == null) {
                showCancelConfirm = true
            } else {
                onDismiss()
            }
        },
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
                val payload = decodedPayload
                if (payload == null) {
                    Text(
                        text = "Join Trip",
                        style = MaterialTheme.typography.titleMedium,
                        color = c.ink
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "Paste an Oxtopus invite link sent by a friend.",
                        style = MaterialTheme.typography.bodySmall,
                        color = c.muted
                    )

                    Spacer(modifier = Modifier.height(14.dp))

                    OutlinedTextField(
                        value = rawLinkInput,
                        onValueChange = {
                            rawLinkInput = it
                            errorMessage = null
                            isLinkError = false
                        },
                        label = { Text("Invite link") },
                        placeholder = { Text("https://lofrancolabs.dev/o?…") },
                        isError = isLinkError,
                        minLines = 2,
                        maxLines = 4,
                        modifier = Modifier.fillMaxWidth()
                    )

                    Spacer(modifier = Modifier.height(10.dp))

                    SoftPillBadge(
                        text = "Paste from clipboard",
                        containerColor = c.mint,
                        contentColor = c.primary,
                        onClick = {
                            val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                            val clipText = clipboard.primaryClip?.getItemAt(0)?.coerceToText(context)?.toString().orEmpty()
                            if (clipText.isNotBlank()) {
                                rawLinkInput = clipText
                                errorMessage = null
                                isLinkError = false
                            } else {
                                errorMessage = "Clipboard is empty."
                            }
                        }
                    )

                    if (errorMessage != null) {
                        Spacer(modifier = Modifier.height(10.dp))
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
                            onClick = onDismiss,
                            modifier = Modifier.weight(1f)
                        )
                        ShareMigoButton(
                            text = "Continue",
                            onClick = {
                                when (val result = InviteLinkCodec.decodeFromAnyText(rawLinkInput)) {
                                    is InviteDecodeResult.Success -> {
                                        decodedPayload = result.payload
                                        errorMessage = null
                                        isLinkError = false
                                    }
                                    is InviteDecodeResult.Error -> {
                                        errorMessage = result.message
                                        isLinkError = true
                                    }
                                }
                            },
                            modifier = Modifier.weight(1f)
                        )
                    }
                } else {
                    Text(
                        text = "Join Trip",
                        style = MaterialTheme.typography.titleMedium,
                        color = c.ink
                    )
                    Spacer(modifier = Modifier.height(12.dp))

                    // Mint trip summary card
                    val peopleLabel = if (payload.members.size == 1) "1 person" else "${payload.members.size} people"
                    val expenseLabel = if (payload.expenses.size == 1) "1 expense" else "${payload.expenses.size} expenses"
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = c.mint,
                        border = BorderStroke(1.dp, c.mintBorder),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                CategoryTile(
                                    iconKey = IconKey.fromName(payload.iconKey, IconKey.PLANE),
                                    colorTheme = GroupThemeColor.entries.firstOrNull {
                                        it.name.equals(payload.colorKey, ignoreCase = true)
                                    } ?: GroupThemeColor.SAND,
                                    size = 44.dp
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = payload.groupName,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 15.sp,
                                        color = c.ink
                                    )
                                    if (payload.sharedByName.isNotBlank()) {
                                        Text(
                                            text = "Invited by ${payload.sharedByName}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = c.muted
                                        )
                                    }
                                    Text(
                                        text = "$peopleLabel · $expenseLabel",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = c.muted
                                    )
                                }
                            }
                            if (payload.members.isNotEmpty()) {
                                Spacer(modifier = Modifier.height(10.dp))
                                Text(
                                    text = "Already in trip: ${payload.members.joinToString(", ") { it.name }}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = c.muted
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(16.dp))

                    if (existingGroupId != null) {
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = c.bg,
                            border = BorderStroke(1.dp, c.line),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = "You're already in this trip.",
                                fontSize = 14.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = c.ink,
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp)
                            )
                        }
                    } else if (configuredName != null) {
                        val previewMember = Member(
                            id = 0L,
                            name = configuredName,
                            isCurrentUser = true
                        )
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = c.bg,
                            border = BorderStroke(1.dp, c.line),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                MemberAvatar(
                                    initials = previewMember.initials,
                                    colorTheme = GroupThemeColor.MINT,
                                    size = 34.dp
                                )
                                Text(
                                    text = "You will join as $configuredName",
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = c.ink
                                )
                            }
                        }
                    } else {
                        OutlinedTextField(
                            value = newNameInput,
                            onValueChange = {
                                newNameInput = it
                                errorMessage = null
                                isNameError = false
                            },
                            label = { Text("Your name") },
                            placeholder = { Text("e.g. Elena") },
                            isError = isNameError,
                            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }

                    if (errorMessage != null) {
                        Spacer(modifier = Modifier.height(10.dp))
                        Text(
                            text = errorMessage!!,
                            color = c.debt,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }

                    Spacer(modifier = Modifier.height(18.dp))

                    if (existingGroupId != null) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            ShareMigoButton(
                                text = "Close",
                                isSecondary = true,
                                onClick = onDismiss,
                                modifier = Modifier.weight(1f)
                            )
                            ShareMigoButton(
                                text = "Open Trip",
                                onClick = { onOpenExistingTrip(existingGroupId) },
                                modifier = Modifier.weight(1f)
                            )
                        }
                    } else {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            ShareMigoButton(
                                text = "Cancel",
                                isSecondary = true,
                                onClick = { showCancelConfirm = true },
                                modifier = Modifier.weight(1f)
                            )
                            ShareMigoButton(
                                text = "Join Trip",
                                onClick = {
                                    if (isSubmitting) return@ShareMigoButton
                                    val joinName = (configuredName ?: newNameInput).trim()
                                    val nameError = ProfileHelper.validateDisplayName(joinName)
                                    if (nameError != null) {
                                        errorMessage = nameError
                                        isNameError = true
                                        return@ShareMigoButton
                                    }
                                    isSubmitting = true
                                    onJoinTrip(
                                        payload,
                                        null,
                                        joinName,
                                        GroupThemeColor.MINT
                                    )
                                },
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            }
        }
    }

    if (showCancelConfirm && decodedPayload != null) {
        AlertDialog(
            onDismissRequest = { showCancelConfirm = false },
            title = { Text("Cancel joining?") },
            text = {
                Text(
                    "If you cancel, you'll need to tap the invite link again to join \"${decodedPayload!!.groupName}\". Invite links don't expire."
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showCancelConfirm = false
                        onDismiss()
                    }
                ) {
                    Text("Cancel joining")
                }
            },
            dismissButton = {
                TextButton(onClick = { showCancelConfirm = false }) {
                    Text("Stay")
                }
            }
        )
    }
}
