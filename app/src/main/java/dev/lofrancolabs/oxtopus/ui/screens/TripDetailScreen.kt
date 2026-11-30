package dev.lofrancolabs.oxtopus.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import dev.lofrancolabs.oxtopus.domain.CurrencyFormatter
import dev.lofrancolabs.oxtopus.domain.TripAdminRules
import dev.lofrancolabs.oxtopus.model.ActivityItemUiModel
import dev.lofrancolabs.oxtopus.model.GroupDetailUiModel
import dev.lofrancolabs.oxtopus.model.GroupThemeColor
import dev.lofrancolabs.oxtopus.model.IconKey
import dev.lofrancolabs.oxtopus.model.Member
import dev.lofrancolabs.oxtopus.model.SuggestedTransfer
import dev.lofrancolabs.oxtopus.ui.components.ActivityRowItem
import dev.lofrancolabs.oxtopus.ui.components.CardListContainer
import dev.lofrancolabs.oxtopus.ui.components.CardRowDivider
import dev.lofrancolabs.oxtopus.ui.components.CategoryTile
import dev.lofrancolabs.oxtopus.ui.components.MemberAvatar
import dev.lofrancolabs.oxtopus.ui.components.SectionHeader
import dev.lofrancolabs.oxtopus.ui.components.ShareMigoButton
import dev.lofrancolabs.oxtopus.ui.components.SoftPillBadge
import dev.lofrancolabs.oxtopus.ui.components.rememberLocalPhotoBitmap
import dev.lofrancolabs.oxtopus.ui.icons.ShareMigoIcons
import dev.lofrancolabs.oxtopus.ui.theme.ShareMigoTheme

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TripDetailScreen(
    detail: GroupDetailUiModel,
    onBack: () -> Unit,
    onAddExpense: () -> Unit,
    onShareTrip: () -> Unit,
    onSwitchIdentity: (Long) -> Unit,
    onEditTrip: () -> Unit,
    onDeleteTrip: () -> Unit,
    onToggleSimplifyDebts: (Boolean) -> Unit,
    onSettleTransfer: (SuggestedTransfer) -> Unit,
    onClickActivity: (ActivityItemUiModel) -> Unit,
    onClickMember: (Member) -> Unit,
    modifier: Modifier = Modifier
) {
    val c = ShareMigoTheme.colors
    val trip = detail.summary
    val currency = trip.currency
    var showSwitchIdentityDialog by remember { mutableStateOf(false) }
    var showDeleteConfirmDialog by remember { mutableStateOf(false) }
    var showTripPhotoLightbox by remember { mutableStateOf(false) }
    val tripPhotoBitmap = rememberLocalPhotoBitmap(trip.customPhotoPath)

    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .clip(RoundedCornerShape(8.dp))
                .clickable(onClick = onBack)
                .padding(vertical = 6.dp, horizontal = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(
                imageVector = ShareMigoIcons.ArrowLeft,
                contentDescription = "Back",
                tint = c.primary,
                modifier = Modifier.size(18.dp)
            )
            Text(
                text = "All trips",
                color = c.primary,
                fontWeight = FontWeight.Bold,
                fontSize = 14.sp
            )
        }

        Spacer(modifier = Modifier.height(12.dp))

        // Trip header summary card
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(24.dp),
            color = c.card,
            border = BorderStroke(1.dp, c.line)
        ) {
            Column(modifier = Modifier.padding(18.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    CategoryTile(
                        iconKey = trip.icon,
                        colorTheme = trip.colorTheme,
                        customPhotoPath = trip.customPhotoPath,
                        size = 50.dp,
                        modifier = if (tripPhotoBitmap != null) {
                            Modifier.clickable { showTripPhotoLightbox = true }
                        } else {
                            Modifier
                        }
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = trip.name,
                            style = MaterialTheme.typography.titleLarge,
                            color = c.ink
                        )
                        Text(
                            text = "${trip.members.size} ${if (trip.members.size == 1) "person" else "people"} · ${currency.code} · ${trip.expenseCount} entries",
                            style = MaterialTheme.typography.bodySmall,
                            color = c.muted
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        BoxIconButton(
                            icon = ShareMigoIcons.Edit,
                            contentDescription = "Edit trip",
                            onClick = onEditTrip
                        )
                        if (TripAdminRules.canDeleteTrip(trip.members.size)) {
                            BoxIconButton(
                                icon = ShareMigoIcons.Trash,
                                contentDescription = "Delete trip",
                                tint = c.debt,
                                onClick = { showDeleteConfirmDialog = true }
                            )
                        }
                    }
                }

                if (trip.isSettled) {
                    Spacer(modifier = Modifier.height(10.dp))
                    SoftPillBadge(
                        text = "Settled · Archived",
                        containerColor = c.mint,
                        contentColor = c.primary
                    )
                }

                Spacer(modifier = Modifier.height(14.dp))

                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(18.dp),
                    color = c.mint,
                    border = BorderStroke(1.dp, c.mintBorder)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(IntrinsicSize.Min)
                            .padding(horizontal = 16.dp, vertical = 14.dp)
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "You are owed",
                                style = MaterialTheme.typography.bodySmall,
                                color = c.muted
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = CurrencyFormatter.format(trip.owedToYouCents, currency),
                                fontWeight = FontWeight.Bold,
                                fontSize = 18.sp,
                                color = c.primary
                            )
                        }
                        Box(
                            modifier = Modifier
                                .fillMaxHeight()
                                .width(1.dp)
                                .background(c.mintDivider)
                        )
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .padding(start = 16.dp)
                        ) {
                            Text(
                                text = "You owe",
                                style = MaterialTheme.typography.bodySmall,
                                color = c.muted
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = CurrencyFormatter.format(trip.youOweCents, currency),
                                fontWeight = FontWeight.Bold,
                                fontSize = 18.sp,
                                color = c.debt
                            )
                        }
                    }
                }

                if (trip.members.size > 1) {
                    Spacer(modifier = Modifier.height(14.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "Viewing as: ${trip.identityMemberName}",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = c.muted
                        )
                        SoftPillBadge(
                            text = "Switch person",
                            containerColor = c.bg,
                            contentColor = c.primary,
                            onClick = { showSwitchIdentityDialog = true }
                        )
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    trip.members.forEach { member ->
                        val bal = detail.memberBalances[member.id] ?: 0L
                        val isActiveSelf = member.id == trip.identityMemberId
                        val label = if (isActiveSelf) {
                            if (member.firstName.equals("You", ignoreCase = true)) "You" else "You (${member.firstName})"
                        } else {
                            member.firstName
                        }
                        val pillContainer = when {
                            bal > 0L -> c.mint
                            bal < 0L -> c.coralBg
                            else -> c.bg
                        }
                        val pillContent = when {
                            bal > 0L -> c.primary
                            bal < 0L -> c.debt
                            else -> c.muted
                        }
                        val pillShape = RoundedCornerShape(12.dp)
                        Row(
                            modifier = Modifier
                                .clip(pillShape)
                                .background(pillContainer)
                                .clickable { onClickMember(member) }
                                .border(1.dp, pillContent.copy(alpha = 0.16f), pillShape)
                                .padding(start = 6.dp, end = 10.dp, top = 5.dp, bottom = 5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            MemberAvatar(
                                initials = member.initials,
                                colorTheme = member.avatarColorKey,
                                size = 22.dp,
                                avatarPhotoPath = member.avatarPhotoPath
                            )
                            Text(
                                text = if (bal == 0L) label else "$label (${CurrencyFormatter.formatSigned(bal, currency)})",
                                color = pillContent,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    ShareMigoButton(
                        text = "Add expense",
                        icon = ShareMigoIcons.Plus,
                        onClick = onAddExpense,
                        modifier = Modifier.weight(1f)
                    )
                    ShareMigoButton(
                        text = "Invite link",
                        icon = ShareMigoIcons.Share,
                        isSecondary = true,
                        onClick = onShareTrip,
                        modifier = Modifier.weight(1f)
                    )
                }

                if (detail.suggestedTransfers.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(10.dp))
                    val firstTransfer = detail.suggestedTransfers.firstOrNull { it.involvesCurrentUser }
                        ?: detail.suggestedTransfers.first()
                    ShareMigoButton(
                        text = "Settle up",
                        icon = ShareMigoIcons.Transfer,
                        isSecondary = true,
                        onClick = { onSettleTransfer(firstTransfer) },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }

        // Settlements section with per-trip simplify toggle
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 24.dp, bottom = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = if (trip.simplifyDebts) "Suggested settlements" else "Direct balances",
                style = MaterialTheme.typography.titleMedium,
                color = c.ink
            )
            SoftPillBadge(
                text = if (trip.simplifyDebts) "Simplified · Change" else "Direct · Change",
                containerColor = c.bg,
                contentColor = c.primary,
                onClick = { onToggleSimplifyDebts(!trip.simplifyDebts) }
            )
        }

        CardListContainer {
            if (detail.suggestedTransfers.isEmpty()) {
                Row(
                    modifier = Modifier.padding(18.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    CategoryTile(
                        iconKey = if (trip.members.size <= 1) IconKey.USERS else IconKey.CHECK,
                        colorTheme = GroupThemeColor.MINT,
                        size = 38.dp,
                        cornerRadius = 12.dp,
                        iconSize = 18.dp
                    )
                    Text(
                        text = if (trip.members.size <= 1) {
                            "Invite friends with your unique trip link so they can join."
                        } else {
                            "Everyone in this trip is settled up."
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = c.muted
                    )
                }
            } else {
                detail.suggestedTransfers.forEachIndexed { index, transfer ->
                    if (index > 0) CardRowDivider()
                    val targetMember = trip.members.firstOrNull {
                        it.id == if (transfer.fromMemberId == trip.identityMemberId) transfer.toMemberId else transfer.fromMemberId
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .then(
                                if (targetMember != null) {
                                    Modifier.clickable { onClickMember(targetMember) }
                                } else {
                                    Modifier
                                }
                            )
                            .padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        if (targetMember != null) {
                            MemberAvatar(
                                initials = targetMember.initials,
                                colorTheme = if (transfer.currentUserIsPayer) GroupThemeColor.CORAL else GroupThemeColor.MINT,
                                size = 38.dp,
                                avatarPhotoPath = targetMember.avatarPhotoPath
                            )
                        } else {
                            CategoryTile(
                                iconKey = IconKey.TRANSFER,
                                colorTheme = if (transfer.currentUserIsPayer) GroupThemeColor.CORAL else GroupThemeColor.MINT,
                                size = 38.dp,
                                cornerRadius = 12.dp,
                                iconSize = 18.dp
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "${transfer.fromMemberName} owes ${transfer.toMemberName}",
                                fontWeight = FontWeight.Bold,
                                fontSize = 14.sp,
                                color = c.ink
                            )
                            Text(
                                text = CurrencyFormatter.format(transfer.amountCents, currency),
                                fontWeight = FontWeight.Bold,
                                fontSize = 13.sp,
                                color = if (transfer.currentUserIsPayer) c.debt else c.primary
                            )
                        }
                        SoftPillBadge(
                            text = "Settle",
                            containerColor = c.mint,
                            contentColor = c.primary,
                            onClick = { onSettleTransfer(transfer) }
                        )
                    }
                }
            }
        }

        SectionHeader(
            title = "Expenses",
            actionLabel = "+ Expense",
            onAction = onAddExpense
        )
        CardListContainer {
            if (detail.activities.isEmpty()) {
                Text(
                    text = "No expenses yet.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = c.muted,
                    modifier = Modifier.padding(24.dp)
                )
            } else {
                detail.activities.forEachIndexed { index, item ->
                    if (index > 0) CardRowDivider()
                    ActivityRowItem(
                        item = item,
                        currency = currency,
                        onClick = { onClickActivity(item) }
                    )
                }
            }
        }
    }

    if (showSwitchIdentityDialog) {
        AlertDialog(
            onDismissRequest = { showSwitchIdentityDialog = false },
            containerColor = c.card,
            title = { Text("Who are you in ${trip.name}?", color = c.ink, fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    trip.members.forEach { member ->
                        val selected = member.id == trip.identityMemberId
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .clickable {
                                    onSwitchIdentity(member.id)
                                    showSwitchIdentityDialog = false
                                },
                            shape = RoundedCornerShape(12.dp),
                            color = if (selected) c.mint else c.bg,
                            border = BorderStroke(1.dp, if (selected) c.primary else c.line)
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(member.name, color = c.ink, fontWeight = FontWeight.SemiBold)
                                if (selected) {
                                    Icon(
                                        imageVector = ShareMigoIcons.Check,
                                        contentDescription = null,
                                        tint = c.primary,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showSwitchIdentityDialog = false }) {
                    Text("Close", color = c.muted)
                }
            }
        )
    }

    if (showDeleteConfirmDialog) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirmDialog = false },
            containerColor = c.card,
            title = { Text("Delete \"${trip.name}\"?", color = c.ink, fontWeight = FontWeight.Bold) },
            text = {
                Text(
                    "This permanently removes this trip and its expenses from this device.",
                    color = c.muted
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showDeleteConfirmDialog = false
                        onDeleteTrip()
                    }
                ) { Text("Delete", color = c.debt, fontWeight = FontWeight.Bold) }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteConfirmDialog = false }) {
                    Text("Cancel", color = c.muted)
                }
            }
        )
    }

    if (showTripPhotoLightbox && tripPhotoBitmap != null) {
        Dialog(
            onDismissRequest = { showTripPhotoLightbox = false },
            properties = DialogProperties(usePlatformDefaultWidth = false)
        ) {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp),
                shape = RoundedCornerShape(26.dp),
                color = c.card
            ) {
                Column(
                    modifier = Modifier.padding(22.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Text(
                        text = trip.name,
                        style = MaterialTheme.typography.titleMedium,
                        color = c.ink
                    )
                    Image(
                        bitmap = tripPhotoBitmap,
                        contentDescription = "${trip.name} photo",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .size(280.dp)
                            .clip(RoundedCornerShape(24.dp))
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        ShareMigoButton(
                            text = "Edit photo",
                            isSecondary = true,
                            onClick = {
                                showTripPhotoLightbox = false
                                onEditTrip()
                            },
                            modifier = Modifier.weight(1f)
                        )
                        ShareMigoButton(
                            text = "Close",
                            onClick = { showTripPhotoLightbox = false },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun BoxIconButton(
    icon: ImageVector,
    contentDescription: String,
    tint: Color = ShareMigoTheme.colors.muted,
    onClick: () -> Unit
) {
    val c = ShareMigoTheme.colors
    Surface(
        modifier = Modifier
            .size(36.dp)
            .clip(RoundedCornerShape(11.dp))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(11.dp),
        color = c.bg,
        border = BorderStroke(1.dp, c.line)
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                tint = tint,
                modifier = Modifier.size(18.dp)
            )
        }
    }
}
