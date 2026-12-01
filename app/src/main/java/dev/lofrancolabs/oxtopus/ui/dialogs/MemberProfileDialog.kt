package dev.lofrancolabs.oxtopus.ui.dialogs

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import dev.lofrancolabs.oxtopus.domain.CurrencyFormatter
import dev.lofrancolabs.oxtopus.domain.MemberRemovalCheck
import dev.lofrancolabs.oxtopus.domain.TripAdminRules
import dev.lofrancolabs.oxtopus.model.GroupDetailUiModel
import dev.lofrancolabs.oxtopus.model.GroupSummary
import dev.lofrancolabs.oxtopus.model.Member
import dev.lofrancolabs.oxtopus.model.SuggestedTransfer
import dev.lofrancolabs.oxtopus.ui.components.CardListContainer
import dev.lofrancolabs.oxtopus.ui.components.CardRowDivider
import dev.lofrancolabs.oxtopus.ui.components.CategoryTile
import dev.lofrancolabs.oxtopus.ui.components.MemberAvatar
import dev.lofrancolabs.oxtopus.ui.components.ShareMigoButton
import dev.lofrancolabs.oxtopus.ui.components.SoftPillBadge
import dev.lofrancolabs.oxtopus.ui.components.rememberLocalPhotoBitmap
import dev.lofrancolabs.oxtopus.ui.icons.ShareMigoIcons
import dev.lofrancolabs.oxtopus.ui.theme.ShareMigoTheme

@Composable
fun MemberProfileDialog(
    member: Member,
    isSelf: Boolean,
    contextTripDetail: GroupDetailUiModel?,
    allTrips: List<GroupSummary>,
    onDismiss: () -> Unit,
    onOpenTrip: (Long) -> Unit,
    onSettleWithMember: ((Long, SuggestedTransfer) -> Unit)? = null,
    onPickNewSelfPhoto: (() -> Unit)? = null,
    onRemoveSelfPhoto: (() -> Unit)? = null,
    onUpdateSelfName: ((String) -> Unit)? = null,
    onRemoveFromTrip: (() -> Unit)? = null
) {
    val c = ShareMigoTheme.colors
    var expandedPhoto by remember(member.avatarPhotoPath) { mutableStateOf(false) }
    var showEditNameDialog by remember { mutableStateOf(false) }
    var showRemoveConfirmDialog by remember { mutableStateOf(false) }
    var showRemovePhotoConfirmDialog by remember { mutableStateOf(false) }
    var removalBlockedReason by remember { mutableStateOf<String?>(null) }
    val photoBitmap = rememberLocalPhotoBitmap(member.avatarPhotoPath)
    val memberTrips = remember(allTrips, member.id) {
        allTrips.filter { trip -> trip.members.any { it.id == member.id } }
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
                    .padding(22.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                if (expandedPhoto && photoBitmap != null) {
                    Image(
                        bitmap = photoBitmap,
                        contentDescription = "${member.name} photo",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .size(260.dp)
                            .clip(RoundedCornerShape(24.dp))
                            .clickable { expandedPhoto = false }
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "Tap photo to shrink",
                        style = MaterialTheme.typography.bodySmall,
                        color = c.muted
                    )
                } else {
                    MemberAvatar(
                        initials = member.initials,
                        colorTheme = member.avatarColorKey,
                        size = 124.dp,
                        avatarPhotoPath = member.avatarPhotoPath,
                        modifier = if (photoBitmap != null) {
                            Modifier.clickable { expandedPhoto = true }
                        } else {
                            Modifier
                        }
                    )
                    if (photoBitmap != null) {
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = "Tap photo to expand",
                            style = MaterialTheme.typography.bodySmall,
                            color = c.muted
                        )
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                Text(
                    text = member.name,
                    style = MaterialTheme.typography.titleLarge,
                    color = c.ink
                )
                Spacer(modifier = Modifier.height(6.dp))
                SoftPillBadge(
                    text = when {
                        isSelf && contextTripDetail != null -> "Your profile · Admin"
                        isSelf -> "Your profile"
                        contextTripDetail != null -> "Trip member · Admin"
                        else -> "Trip member"
                    },
                    containerColor = if (isSelf) c.mint else c.bg,
                    contentColor = if (isSelf) c.primary else c.muted
                )

                if (isSelf) {
                    Spacer(modifier = Modifier.height(14.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (onPickNewSelfPhoto != null) {
                            SoftPillBadge(
                                text = if (member.avatarPhotoPath == null) "Upload photo" else "Change photo",
                                containerColor = c.mint,
                                contentColor = c.primary,
                                onClick = onPickNewSelfPhoto
                            )
                        }
                        if (onUpdateSelfName != null) {
                            SoftPillBadge(
                                text = "Edit name",
                                containerColor = c.bg,
                                contentColor = c.ink,
                                onClick = { showEditNameDialog = true }
                            )
                        }
                        if (member.avatarPhotoPath != null && onRemoveSelfPhoto != null) {
                            SoftPillBadge(
                                text = "Remove photo",
                                containerColor = c.bg,
                                contentColor = c.muted,
                                onClick = { showRemovePhotoConfirmDialog = true }
                            )
                        }
                    }
                }

                if (contextTripDetail != null && contextTripDetail.summary.members.any { it.id == member.id }) {
                    val trip = contextTripDetail.summary
                    val currency = trip.currency
                    val memberBalance = contextTripDetail.memberBalances[member.id] ?: 0L
                    val paidExpenses = contextTripDetail.activities.filter {
                        !it.isSettlement && it.paidByMemberId == member.id
                    }
                    val totalPaidCents = paidExpenses.sumOf { it.totalAmountCents }
                    val matchingTransfer = if (!isSelf) {
                        contextTripDetail.suggestedTransfers.firstOrNull {
                            (it.fromMemberId == trip.identityMemberId && it.toMemberId == member.id) ||
                                (it.toMemberId == trip.identityMemberId && it.fromMemberId == member.id)
                        }
                    } else {
                        null
                    }

                    Spacer(modifier = Modifier.height(18.dp))
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(18.dp),
                        color = c.mint,
                        border = BorderStroke(1.dp, c.mintBorder)
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = "In ${trip.name}",
                                fontWeight = FontWeight.Bold,
                                fontSize = 14.sp,
                                color = c.ink
                            )
                            Text(
                                text = when {
                                    memberBalance > 0L -> "Owed ${CurrencyFormatter.format(memberBalance, currency)}"
                                    memberBalance < 0L -> "Owes ${CurrencyFormatter.format(-memberBalance, currency)}"
                                    else -> "Settled in this trip"
                                },
                                fontWeight = FontWeight.Bold,
                                fontSize = 15.sp,
                                color = when {
                                    memberBalance > 0L -> c.primary
                                    memberBalance < 0L -> c.debt
                                    else -> c.muted
                                }
                            )
                            Text(
                                text = "${paidExpenses.size} ${if (paidExpenses.size == 1) "expense" else "expenses"} paid · ${CurrencyFormatter.format(totalPaidCents, currency)}",
                                style = MaterialTheme.typography.bodySmall,
                                color = c.muted
                            )
                            if (matchingTransfer != null && onSettleWithMember != null) {
                                Spacer(modifier = Modifier.height(6.dp))
                                ShareMigoButton(
                                    text = "Settle up",
                                    icon = ShareMigoIcons.Transfer,
                                    onClick = { onSettleWithMember(trip.id, matchingTransfer) },
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                            if (!isSelf && onRemoveFromTrip != null) {
                                Spacer(modifier = Modifier.height(6.dp))
                                val removalCheck = TripAdminRules.checkCanRemoveMember(member, contextTripDetail)
                                ShareMigoButton(
                                    text = "Remove from trip",
                                    icon = ShareMigoIcons.Trash,
                                    isSecondary = true,
                                    onClick = {
                                        when (removalCheck) {
                                            is MemberRemovalCheck.Allowed -> showRemoveConfirmDialog = true
                                            is MemberRemovalCheck.Blocked -> removalBlockedReason = removalCheck.reason
                                        }
                                    },
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(18.dp))
                Text(
                    text = "Trips (${memberTrips.size})",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    color = c.muted,
                    modifier = Modifier.align(Alignment.Start)
                )
                Spacer(modifier = Modifier.height(8.dp))

                CardListContainer {
                    if (memberTrips.isEmpty()) {
                        Text(
                            text = "No trips yet.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = c.muted,
                            modifier = Modifier.padding(16.dp)
                        )
                    } else {
                        memberTrips.forEachIndexed { idx, trip ->
                            if (idx > 0) CardRowDivider()
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { onOpenTrip(trip.id) }
                                    .padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                CategoryTile(
                                    iconKey = trip.icon,
                                    colorTheme = trip.colorTheme,
                                    customPhotoPath = trip.customPhotoPath,
                                    size = 36.dp,
                                    cornerRadius = 11.dp,
                                    iconSize = 18.dp
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = trip.name,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 14.sp,
                                        color = c.ink
                                    )
                                    Text(
                                        text = "${trip.currency.code} · ${if (trip.isSettled) "Settled" else "Open"}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = c.muted
                                    )
                                }
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(18.dp))

                ShareMigoButton(
                    text = "Close",
                    isSecondary = true,
                    onClick = onDismiss,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
    }

    if (showEditNameDialog && onUpdateSelfName != null) {
        var nameInput by remember(member.name) { mutableStateOf(member.name) }
        AlertDialog(
            onDismissRequest = { showEditNameDialog = false },
            containerColor = c.card,
            title = { Text("Your display name", color = c.ink, fontWeight = FontWeight.Bold) },
            text = {
                OutlinedTextField(
                    value = nameInput,
                    onValueChange = { nameInput = it },
                    label = { Text("Name") },
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        if (nameInput.isNotBlank()) {
                            onUpdateSelfName(nameInput.trim())
                            showEditNameDialog = false
                        }
                    }
                ) { Text("Save", color = c.primary, fontWeight = FontWeight.Bold) }
            },
            dismissButton = {
                TextButton(onClick = { showEditNameDialog = false }) {
                    Text("Cancel", color = c.muted)
                }
            }
        )
    }

    if (showRemoveConfirmDialog && contextTripDetail != null && onRemoveFromTrip != null) {
        AlertDialog(
            onDismissRequest = { showRemoveConfirmDialog = false },
            containerColor = c.card,
            title = { Text("Remove ${member.name}?", color = c.ink, fontWeight = FontWeight.Bold) },
            text = {
                Text(
                    "Remove ${member.name} from \"${contextTripDetail.summary.name}\"?",
                    color = c.muted
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showRemoveConfirmDialog = false
                        onRemoveFromTrip()
                    }
                ) { Text("Remove", color = c.debt, fontWeight = FontWeight.Bold) }
            },
            dismissButton = {
                TextButton(onClick = { showRemoveConfirmDialog = false }) {
                    Text("Cancel", color = c.muted)
                }
            }
        )
    }

    removalBlockedReason?.let { reason ->
        AlertDialog(
            onDismissRequest = { removalBlockedReason = null },
            containerColor = c.card,
            title = { Text("Cannot remove ${member.firstName}", color = c.ink, fontWeight = FontWeight.Bold) },
            text = { Text(reason, color = c.muted) },
            confirmButton = {
                TextButton(onClick = { removalBlockedReason = null }) {
                    Text("OK", color = c.primary, fontWeight = FontWeight.Bold)
                }
            }
        )
    }

    if (showRemovePhotoConfirmDialog && member.avatarPhotoPath != null && onRemoveSelfPhoto != null) {
        AlertDialog(
            onDismissRequest = { showRemovePhotoConfirmDialog = false },
            containerColor = c.card,
            title = { Text("Remove profile photo?", color = c.ink, fontWeight = FontWeight.Bold) },
            text = {
                Text(
                    "Your profile will return to showing your initials.",
                    color = c.muted
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showRemovePhotoConfirmDialog = false
                        expandedPhoto = false
                        onRemoveSelfPhoto()
                    }
                ) { Text("Remove", color = c.debt, fontWeight = FontWeight.Bold) }
            },
            dismissButton = {
                TextButton(onClick = { showRemovePhotoConfirmDialog = false }) {
                    Text("Cancel", color = c.muted)
                }
            }
        )
    }
}
