package dev.lofrancolabs.oxtopus.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.lofrancolabs.oxtopus.domain.CurrencyFormatter
import dev.lofrancolabs.oxtopus.model.ActivityItemUiModel
import dev.lofrancolabs.oxtopus.model.FriendBalance
import dev.lofrancolabs.oxtopus.model.ShareMigoUiState
import dev.lofrancolabs.oxtopus.ui.components.ActivityRowItem
import dev.lofrancolabs.oxtopus.ui.components.ArchivedTripsDropdown
import dev.lofrancolabs.oxtopus.ui.components.CardListContainer
import dev.lofrancolabs.oxtopus.ui.components.CardRowDivider
import dev.lofrancolabs.oxtopus.ui.components.GroupHorizontalCard
import dev.lofrancolabs.oxtopus.ui.components.MemberAvatar
import dev.lofrancolabs.oxtopus.ui.components.ScreenHeader
import dev.lofrancolabs.oxtopus.ui.components.SectionHeader
import dev.lofrancolabs.oxtopus.ui.components.ShareMigoButton
import dev.lofrancolabs.oxtopus.ui.components.SoftPillBadge
import dev.lofrancolabs.oxtopus.ui.icons.ShareMigoIcons
import dev.lofrancolabs.oxtopus.ui.theme.ShareMigoTheme

@Composable
fun HomeScreen(
    uiState: ShareMigoUiState,
    onAddExpense: () -> Unit,
    onSettleUp: () -> Unit,
    onOpenGroup: (Long) -> Unit,
    onNewGroup: () -> Unit,
    onJoinByLink: () -> Unit,
    onSeeAllActivity: () -> Unit,
    onClickActivity: (ActivityItemUiModel) -> Unit,
    onSettleFriend: (FriendBalance) -> Unit,
    modifier: Modifier = Modifier
) {
    val c = ShareMigoTheme.colors
    val currency = uiState.preferences.currency
    val activeGroups = uiState.activeGroups
    val settledGroups = uiState.settledGroups

    Column(modifier = modifier.fillMaxWidth()) {
        ScreenHeader(
            eyebrow = "Your trips",
            title = "Good times.\nFair shares.",
            subtitle = "Track active trips and split expenses."
        )

        Spacer(modifier = Modifier.height(22.dp))

        // Mint hero balance card
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(26.dp),
            color = c.mint,
            border = BorderStroke(1.dp, c.mintBorder)
        ) {
            Column(modifier = Modifier.padding(22.dp)) {
                Text(
                    text = "Your total balance",
                    style = MaterialTheme.typography.bodySmall,
                    color = c.muted
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = CurrencyFormatter.formatSigned(uiState.netBalanceCents, currency),
                    style = MaterialTheme.typography.displayLarge,
                    color = if (uiState.netBalanceCents >= 0L) c.primary else c.debt
                )
                Spacer(modifier = Modifier.height(20.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(IntrinsicSize.Min)
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "You are owed",
                            style = MaterialTheme.typography.bodySmall,
                            color = c.muted
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = CurrencyFormatter.format(uiState.totalOwedToYouCents, currency),
                            fontWeight = FontWeight.Bold,
                            fontSize = 20.sp,
                            letterSpacing = (-0.5).sp,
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
                            text = CurrencyFormatter.format(uiState.totalYouOweCents, currency),
                            fontWeight = FontWeight.Bold,
                            fontSize = 20.sp,
                            letterSpacing = (-0.5).sp,
                            color = c.debt
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(24.dp))

        // Primary actions: contextual New trip / Join via link / Add expense / Settle up
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            when {
                activeGroups.isEmpty() -> {
                    ShareMigoButton(
                        text = "New trip",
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
                !uiState.hasUnsettledTransfers -> {
                    ShareMigoButton(
                        text = "Add expense",
                        icon = ShareMigoIcons.Plus,
                        onClick = onAddExpense,
                        modifier = Modifier.weight(1f)
                    )
                    ShareMigoButton(
                        text = "New trip",
                        icon = ShareMigoIcons.Plus,
                        isSecondary = true,
                        onClick = onNewGroup,
                        modifier = Modifier.weight(1f)
                    )
                }
                else -> {
                    ShareMigoButton(
                        text = "Add expense",
                        icon = ShareMigoIcons.Plus,
                        onClick = onAddExpense,
                        modifier = Modifier.weight(1f)
                    )
                    ShareMigoButton(
                        text = "Settle up",
                        icon = ShareMigoIcons.Transfer,
                        isSecondary = true,
                        onClick = onSettleUp,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        // Active trips (latest first, unsettled) + Archived settled trips dropdown
        SectionHeader(
            title = "Active trips",
            actionLabel = "+ New trip",
            onAction = onNewGroup
        )

        if (activeGroups.isEmpty()) {
            CardListContainer {
                Text(
                    text = if (settledGroups.isNotEmpty()) {
                        "All trips are settled. Start a new trip or open your archived trips below."
                    } else {
                        "No active trips yet. Tap \"New trip\" to start one or join via invite link."
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = c.muted,
                    modifier = Modifier.padding(20.dp)
                )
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
                        onClick = { onOpenGroup(group.id) }
                    )
                }
            }
        }

        if (settledGroups.isNotEmpty()) {
            Spacer(modifier = Modifier.height(14.dp))
            ArchivedTripsDropdown(
                settledGroups = settledGroups,
                currency = currency,
                onOpenGroup = onOpenGroup
            )
        }

        // Friends net balances (Splitwise person-to-person balances across groups)
        val activeFriends = uiState.friendBalances.filter { it.netBalanceCents != 0L }
        if (activeFriends.isNotEmpty()) {
            SectionHeader(title = "Friends")
            CardListContainer {
                activeFriends.forEachIndexed { index, friendBalance ->
                    if (index > 0) CardRowDivider()
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onSettleFriend(friendBalance) }
                            .padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        MemberAvatar(
                            initials = friendBalance.member.initials,
                            colorTheme = friendBalance.member.avatarColorKey
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = friendBalance.member.name,
                                fontWeight = FontWeight.Bold,
                                fontSize = 14.sp,
                                color = c.ink
                            )
                            Text(
                                text = if (friendBalance.netBalanceCents > 0L) "owes you" else "you owe",
                                style = MaterialTheme.typography.bodySmall,
                                color = c.muted
                            )
                        }
                        SoftPillBadge(
                            text = CurrencyFormatter.formatSigned(friendBalance.netBalanceCents, currency),
                            containerColor = if (friendBalance.netBalanceCents > 0L) c.mint else c.coralBg,
                            contentColor = if (friendBalance.netBalanceCents > 0L) c.primary else c.debt
                        )
                    }
                }
            }
        }

        // Recent activity (top 3 matching HTML template)
        SectionHeader(
            title = "Recent activity",
            actionLabel = "See all",
            onAction = onSeeAllActivity
        )

        val recent = uiState.allActivities.take(3)
        CardListContainer {
            if (recent.isEmpty()) {
                Text(
                    text = if (uiState.groups.isEmpty()) {
                        "Create a group to start tracking shared expenses."
                    } else {
                        "No expenses yet. Tap \"Add expense\" to get started."
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = c.muted,
                    modifier = Modifier.padding(22.dp)
                )
            } else {
                recent.forEachIndexed { index, item ->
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
}
