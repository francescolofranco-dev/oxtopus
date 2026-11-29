package dev.lofrancolabs.oxtopus.ui.screens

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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.lofrancolabs.oxtopus.domain.CurrencyFormatter
import dev.lofrancolabs.oxtopus.model.ActivityItemUiModel
import dev.lofrancolabs.oxtopus.model.CurrencyOption
import dev.lofrancolabs.oxtopus.model.GroupDetailUiModel
import dev.lofrancolabs.oxtopus.model.GroupSummary
import dev.lofrancolabs.oxtopus.model.GroupThemeColor
import dev.lofrancolabs.oxtopus.model.ShareMigoUiState
import dev.lofrancolabs.oxtopus.model.SuggestedTransfer
import dev.lofrancolabs.oxtopus.ui.components.ActivityRowItem
import dev.lofrancolabs.oxtopus.ui.components.ArchivedTripsDropdown
import dev.lofrancolabs.oxtopus.ui.components.CardListContainer
import dev.lofrancolabs.oxtopus.ui.components.CardRowDivider
import dev.lofrancolabs.oxtopus.ui.components.CategoryTile
import dev.lofrancolabs.oxtopus.ui.components.GroupHorizontalCard
import dev.lofrancolabs.oxtopus.ui.components.ScreenHeader
import dev.lofrancolabs.oxtopus.ui.components.SectionHeader
import dev.lofrancolabs.oxtopus.ui.components.ShareMigoButton
import dev.lofrancolabs.oxtopus.ui.components.SoftPillBadge
import dev.lofrancolabs.oxtopus.ui.icons.ShareMigoIcons
import dev.lofrancolabs.oxtopus.ui.theme.ShareMigoTheme

@Composable
fun GroupsScreen(
    uiState: ShareMigoUiState,
    selectedGroupId: Long?,
    onSelectGroup: (Long?) -> Unit,
    onNewGroup: () -> Unit,
    onJoinByLink: () -> Unit,
    onShareGroup: (Long) -> Unit,
    onSwitchIdentity: (Long, Long) -> Unit,
    onEditGroup: (GroupSummary) -> Unit,
    onDeleteGroup: (Long) -> Unit,
    onAddExpenseInGroup: (Long) -> Unit,
    onSettleTransfer: (Long, SuggestedTransfer) -> Unit,
    onClickActivity: (ActivityItemUiModel) -> Unit,
    modifier: Modifier = Modifier
) {
    val c = ShareMigoTheme.colors
    val currency = uiState.preferences.currency
    val selectedDetail = selectedGroupId?.let { uiState.groupDetails[it] }

    if (selectedDetail != null) {
        GroupDetailView(
            detail = selectedDetail,
            currency = currency,
            simplifyEnabled = uiState.preferences.simplifyDebts,
            onBack = { onSelectGroup(null) },
            onAddExpense = { onAddExpenseInGroup(selectedDetail.summary.id) },
            onShareGroup = { onShareGroup(selectedDetail.summary.id) },
            onSwitchIdentity = { memberId -> onSwitchIdentity(selectedDetail.summary.id, memberId) },
            onEditGroup = { onEditGroup(selectedDetail.summary) },
            onDeleteGroup = {
                onDeleteGroup(selectedDetail.summary.id)
                onSelectGroup(null)
            },
            onSettleTransfer = { transfer -> onSettleTransfer(selectedDetail.summary.id, transfer) },
            onClickActivity = onClickActivity,
            modifier = modifier
        )
    } else {
        Column(modifier = modifier.fillMaxWidth()) {
            ScreenHeader(
                eyebrow = "Share together",
                title = "Your groups",
                subtitle = "Trips, friends and everyday life — no login needed."
            )

            Spacer(modifier = Modifier.height(16.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                ShareMigoButton(
                    text = "New group",
                    icon = ShareMigoIcons.Plus,
                    onClick = onNewGroup,
                    modifier = Modifier.weight(1f)
                )
                ShareMigoButton(
                    text = "Join via link",
                    icon = ShareMigoIcons.Link,
                    isSecondary = true,
                    onClick = onJoinByLink,
                    modifier = Modifier.weight(1f)
                )
            }

            val activeGroups = uiState.activeGroups
            val settledGroups = uiState.settledGroups

            SectionHeader(title = "Active trips")

            if (activeGroups.isEmpty()) {
                CardListContainer {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = if (settledGroups.isNotEmpty()) "All trips are settled" else "No trips yet",
                            style = MaterialTheme.typography.titleSmall,
                            color = c.ink
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = if (settledGroups.isNotEmpty()) {
                                "Start a new trip or view your archived trips below."
                            } else {
                                "Create a group for a trip, roommates, or dinner out."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = c.muted
                        )
                        Spacer(modifier = Modifier.height(14.dp))
                        ShareMigoButton(
                            text = "Create group",
                            icon = ShareMigoIcons.Plus,
                            onClick = onNewGroup
                        )
                    }
                }
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    activeGroups.forEach { group ->
                        GroupHorizontalCard(
                            name = group.name,
                            memberCount = group.members.size,
                            balanceCents = group.currentUserBalanceCents,
                            iconKey = group.icon,
                            colorTheme = group.colorTheme,
                            currency = currency,
                            expenseCount = group.expenseCount,
                            isSettled = group.isSettled,
                            onClick = { onSelectGroup(group.id) }
                        )
                    }
                }
            }

            if (settledGroups.isNotEmpty()) {
                Spacer(modifier = Modifier.height(16.dp))
                ArchivedTripsDropdown(
                    settledGroups = settledGroups,
                    currency = currency,
                    onOpenGroup = onSelectGroup
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun GroupDetailView(
    detail: GroupDetailUiModel,
    currency: CurrencyOption,
    simplifyEnabled: Boolean,
    onBack: () -> Unit,
    onAddExpense: () -> Unit,
    onShareGroup: () -> Unit,
    onSwitchIdentity: (Long) -> Unit,
    onEditGroup: () -> Unit,
    onDeleteGroup: () -> Unit,
    onSettleTransfer: (SuggestedTransfer) -> Unit,
    onClickActivity: (ActivityItemUiModel) -> Unit,
    modifier: Modifier = Modifier
) {
    val c = ShareMigoTheme.colors
    val group = detail.summary
    var showSwitchIdentityDialog by remember { mutableStateOf(false) }

    Column(modifier = modifier.fillMaxWidth()) {
        // Back link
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
                text = "All groups",
                color = c.primary,
                fontWeight = FontWeight.Bold,
                fontSize = 14.sp
            )
        }

        Spacer(modifier = Modifier.height(12.dp))

        // Group header summary card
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
                    CategoryTile(iconKey = group.icon, colorTheme = group.colorTheme, size = 48.dp)
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = group.name,
                            style = MaterialTheme.typography.titleLarge,
                            color = c.ink
                        )
                        Text(
                            text = "${group.members.size} members · ${group.expenseCount} entries",
                            style = MaterialTheme.typography.bodySmall,
                            color = c.muted
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        BoxIconButton(icon = ShareMigoIcons.Edit, contentDescription = "Edit group", onClick = onEditGroup)
                        BoxIconButton(
                            icon = ShareMigoIcons.Trash,
                            contentDescription = "Delete group",
                            tint = c.debt,
                            onClick = onDeleteGroup
                        )
                    }
                }

                if (group.isSettled) {
                    Spacer(modifier = Modifier.height(10.dp))
                    SoftPillBadge(
                        text = "Settled · Archived",
                        containerColor = c.mint,
                        contentColor = c.primary
                    )
                }

                Spacer(modifier = Modifier.height(14.dp))

                // Per-trip identity switcher (no-login mode)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "Viewing as: ${group.identityMemberName}",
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

                Spacer(modifier = Modifier.height(10.dp))

                // Member pills
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    group.members.forEach { member ->
                        val bal = detail.memberBalances[member.id] ?: 0L
                        val isActiveSelf = member.id == group.identityMemberId
                        val label = if (isActiveSelf) {
                            if (member.firstName.equals("You", ignoreCase = true)) "You" else "You (${member.firstName})"
                        } else {
                            member.firstName
                        }
                        SoftPillBadge(
                            text = if (bal == 0L) label else "$label (${CurrencyFormatter.formatSigned(bal, currency)})",
                            containerColor = when {
                                bal > 0L -> c.mint
                                bal < 0L -> c.coralBg
                                else -> c.bg
                            },
                            contentColor = when {
                                bal > 0L -> c.primary
                                bal < 0L -> c.debt
                                else -> c.muted
                            }
                        )
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    ShareMigoButton(
                        text = "Expense",
                        icon = ShareMigoIcons.Plus,
                        onClick = onAddExpense,
                        modifier = Modifier.weight(1f)
                    )
                    ShareMigoButton(
                        text = "Share link",
                        icon = ShareMigoIcons.Share,
                        isSecondary = true,
                        onClick = onShareGroup,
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

        // Who owes whom (Debt Simplification / Pairwise)
        SectionHeader(
            title = if (simplifyEnabled) "Suggested settlements" else "Direct balances"
        )
        CardListContainer {
            if (detail.suggestedTransfers.isEmpty()) {
                Row(
                    modifier = Modifier.padding(18.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    CategoryTile(
                        iconKey = dev.lofrancolabs.oxtopus.model.IconKey.CHECK,
                        colorTheme = GroupThemeColor.MINT,
                        size = 38.dp,
                        cornerRadius = 12.dp,
                        iconSize = 18.dp
                    )
                    Text(
                        text = "Everyone in this group is settled up.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = c.muted
                    )
                }
            } else {
                detail.suggestedTransfers.forEachIndexed { index, transfer ->
                    if (index > 0) CardRowDivider()
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        CategoryTile(
                            iconKey = dev.lofrancolabs.oxtopus.model.IconKey.TRANSFER,
                            colorTheme = if (transfer.currentUserIsPayer) GroupThemeColor.CORAL else GroupThemeColor.MINT,
                            size = 38.dp,
                            cornerRadius = 12.dp,
                            iconSize = 18.dp
                        )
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

        // Expenses list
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
            title = { Text("Who are you in ${group.name}?", color = c.ink, fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    group.members.forEach { member ->
                        val selected = member.id == group.identityMemberId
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
}

@Composable
private fun BoxIconButton(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    contentDescription: String,
    tint: androidx.compose.ui.graphics.Color = ShareMigoTheme.colors.muted,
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
        androidx.compose.foundation.layout.Box(contentAlignment = Alignment.Center) {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                tint = tint,
                modifier = Modifier.size(18.dp)
            )
        }
    }
}
