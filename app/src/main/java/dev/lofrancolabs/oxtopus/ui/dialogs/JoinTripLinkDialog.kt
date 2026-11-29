package dev.lofrancolabs.oxtopus.ui.dialogs

import android.content.ClipboardManager
import android.content.Context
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import dev.lofrancolabs.oxtopus.domain.InviteDecodeResult
import dev.lofrancolabs.oxtopus.domain.InviteLinkCodec
import dev.lofrancolabs.oxtopus.domain.SharedTripPayload
import dev.lofrancolabs.oxtopus.model.GroupThemeColor
import dev.lofrancolabs.oxtopus.model.IconKey
import dev.lofrancolabs.oxtopus.model.Member
import dev.lofrancolabs.oxtopus.ui.components.CategoryTile
import dev.lofrancolabs.oxtopus.ui.components.MemberAvatar
import dev.lofrancolabs.oxtopus.ui.components.ShareMigoButton
import dev.lofrancolabs.oxtopus.ui.components.SoftPillBadge
import dev.lofrancolabs.oxtopus.ui.icons.ShareMigoIcons
import dev.lofrancolabs.oxtopus.ui.theme.ShareMigoTheme

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun JoinTripLinkDialog(
    initialPayload: SharedTripPayload?,
    defaultUserName: String,
    initialError: String? = null,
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

    // Selection state once a trip payload is available:
    // null = "join as new participant"; non-null = existing member's syncKey
    var selectedExistingSyncKey by remember(decodedPayload) {
        mutableStateOf<String?>(null)
    }
    var joinAsNew by remember(decodedPayload) {
        mutableStateOf(decodedPayload?.members?.isEmpty() == true)
    }
    var newNameInput by remember(decodedPayload) {
        mutableStateOf(
            if (defaultUserName.equals("You", ignoreCase = true) ||
                decodedPayload?.members?.any { it.name.equals(defaultUserName, ignoreCase = true) } == true
            ) {
                ""
            } else {
                defaultUserName
            }
        )
    }
    var newMemberColor by remember { mutableStateOf(GroupThemeColor.MINT) }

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
                val payload = decodedPayload
                if (payload == null) {
                    Text(
                        text = "NO ACCOUNT NEEDED",
                        style = MaterialTheme.typography.labelMedium,
                        color = c.primary
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "Join a shared trip",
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
                        },
                        label = { Text("Invite link") },
                        placeholder = { Text("oxtopus://join?d=…") },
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
                                    }
                                    is InviteDecodeResult.Error -> {
                                        errorMessage = result.message
                                    }
                                }
                            },
                            modifier = Modifier.weight(1f)
                        )
                    }
                } else {
                    Text(
                        text = "NO LOGIN REQUIRED",
                        style = MaterialTheme.typography.labelMedium,
                        color = c.primary
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "Join \"${payload.groupName}\"",
                        style = MaterialTheme.typography.titleMedium,
                        color = c.ink
                    )
                    Spacer(modifier = Modifier.height(12.dp))

                    // Mint trip summary card
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = c.mint,
                        border = BorderStroke(1.dp, c.mintBorder),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(14.dp),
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
                                    text = "Shared by ${payload.sharedByName}",
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 14.sp,
                                    color = c.ink
                                )
                                Text(
                                    text = "${payload.members.size} people · ${payload.expenses.size} expenses · Instant access",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = c.muted
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(16.dp))
                    Text(
                        text = "Who are you in this trip?",
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        color = c.ink
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "Tap your name if you're already listed, or join with a new name.",
                        style = MaterialTheme.typography.bodySmall,
                        color = c.muted
                    )
                    Spacer(modifier = Modifier.height(10.dp))

                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        payload.members.forEach { member ->
                            val selected = !joinAsNew && selectedExistingSyncKey == member.syncKey
                            val colorEnum = GroupThemeColor.entries.firstOrNull {
                                it.name.equals(member.avatarColorKey, ignoreCase = true)
                            } ?: GroupThemeColor.SAND
                            val previewMember = Member(
                                id = 0L,
                                name = member.name,
                                isCurrentUser = false,
                                avatarColorKey = colorEnum
                            )
                            Surface(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(14.dp))
                                    .clickable {
                                        selectedExistingSyncKey = member.syncKey
                                        joinAsNew = false
                                        errorMessage = null
                                    },
                                shape = RoundedCornerShape(14.dp),
                                color = if (selected) c.mint else c.bg,
                                border = BorderStroke(
                                    width = if (selected) 1.5.dp else 1.dp,
                                    color = if (selected) c.primary else c.line
                                )
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    MemberAvatar(
                                        initials = previewMember.initials,
                                        colorTheme = colorEnum,
                                        size = 36.dp
                                    )
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = member.name,
                                            fontSize = 14.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = c.ink
                                        )
                                        Text(
                                            text = "Existing participant",
                                            fontSize = 11.sp,
                                            color = c.muted
                                        )
                                    }
                                    if (selected) {
                                        Icon(
                                            imageVector = ShareMigoIcons.Check,
                                            contentDescription = "Selected",
                                            tint = c.primary,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }
                            }
                        }

                        // Option to join as a brand new participant
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .clickable {
                                    joinAsNew = true
                                    selectedExistingSyncKey = null
                                    errorMessage = null
                                },
                            shape = RoundedCornerShape(14.dp),
                            color = if (joinAsNew) c.mint else c.bg,
                            border = BorderStroke(
                                width = if (joinAsNew) 1.5.dp else 1.dp,
                                color = if (joinAsNew) c.primary else c.line
                            )
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 11.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                CategoryTile(
                                    iconKey = IconKey.PLUS,
                                    colorTheme = GroupThemeColor.MINT,
                                    size = 36.dp,
                                    cornerRadius = 18.dp,
                                    iconSize = 18.dp
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "I'm not on this list — join with my name",
                                        fontSize = 14.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = c.ink
                                    )
                                    Text(
                                        text = "Adds you to \"${payload.groupName}\" immediately",
                                        fontSize = 11.sp,
                                        color = c.muted
                                    )
                                }
                                if (joinAsNew) {
                                    Icon(
                                        imageVector = ShareMigoIcons.Check,
                                        contentDescription = "Selected",
                                        tint = c.primary,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }
                    }

                    if (joinAsNew) {
                        Spacer(modifier = Modifier.height(12.dp))
                        OutlinedTextField(
                            value = newNameInput,
                            onValueChange = {
                                newNameInput = it
                                errorMessage = null
                            },
                            label = { Text("Your name") },
                            placeholder = { Text("e.g. Elena") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            GroupThemeColor.entries.forEach { colorOption ->
                                val selected = colorOption == newMemberColor
                                SoftPillBadge(
                                    text = colorOption.label,
                                    containerColor = if (selected) c.mint else c.bg,
                                    contentColor = if (selected) c.primary else c.muted,
                                    onClick = { newMemberColor = colorOption }
                                )
                            }
                        }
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
                            text = "Join trip",
                            onClick = {
                                if (!joinAsNew && selectedExistingSyncKey == null) {
                                    errorMessage = "Pick your name above or choose \"join with my name\"."
                                    return@ShareMigoButton
                                }
                                if (joinAsNew && newNameInput.isBlank()) {
                                    errorMessage = "Enter your name to join the trip."
                                    return@ShareMigoButton
                                }
                                onJoinTrip(
                                    payload,
                                    if (joinAsNew) null else selectedExistingSyncKey,
                                    if (joinAsNew) newNameInput.trim() else null,
                                    newMemberColor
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
