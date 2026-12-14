package dev.lofrancolabs.oxtopus.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.lofrancolabs.oxtopus.domain.CurrencyConverter
import dev.lofrancolabs.oxtopus.domain.CurrencyFormatter
import dev.lofrancolabs.oxtopus.model.GroupSummary
import dev.lofrancolabs.oxtopus.model.Member
import dev.lofrancolabs.oxtopus.model.ShareMigoUiState
import dev.lofrancolabs.oxtopus.ui.components.CardListContainer
import dev.lofrancolabs.oxtopus.ui.components.ShareMigoButton
import dev.lofrancolabs.oxtopus.ui.components.SoftPillBadge
import dev.lofrancolabs.oxtopus.ui.components.rememberLocalPhotoBitmap
import dev.lofrancolabs.oxtopus.ui.components.themeTileColors
import dev.lofrancolabs.oxtopus.ui.icons.ShareMigoIcons
import dev.lofrancolabs.oxtopus.ui.theme.ShareMigoTheme

private enum class HomeTripFilter {
    OPEN,
    SETTLED
}

internal fun formatTripEntryLabel(expenseCount: Int): String = when {
    expenseCount <= 0 -> "Open"
    expenseCount == 1 -> "1 entry"
    else -> "$expenseCount entries"
}

@Composable
fun HomeScreen(
    uiState: ShareMigoUiState,
    onOpenTrip: (Long) -> Unit,
    onAddExpenseInTrip: (Long) -> Unit,
    onShareTrip: (Long) -> Unit,
    onNewTrip: () -> Unit,
    onJoinByLink: () -> Unit,
    onOpenOnboardingWizard: () -> Unit,
    modifier: Modifier = Modifier
) {
    val c = ShareMigoTheme.colors
    val activeTrips = uiState.activeGroups
    val settledTrips = uiState.settledGroups
    val hasAnyTrips = uiState.groups.isNotEmpty()
    var selectedFilter by rememberSaveable {
        mutableStateOf(
            if (activeTrips.isEmpty() && settledTrips.isNotEmpty()) {
                HomeTripFilter.SETTLED
            } else {
                HomeTripFilter.OPEN
            }
        )
    }

    Column(modifier = modifier.fillMaxWidth()) {
        TripFilterSegmentedControl(
            openCount = activeTrips.size,
            settledCount = settledTrips.size,
            selected = selectedFilter,
            onSelect = { selectedFilter = it }
        )

        Spacer(modifier = Modifier.height(14.dp))

        if (!hasAnyTrips) {
            CardListContainer {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    if (selectedFilter == HomeTripFilter.OPEN) {
                        Box(
                            modifier = Modifier
                                .size(52.dp)
                                .clip(RoundedCornerShape(16.dp))
                                .background(c.mint),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = ShareMigoIcons.Plane,
                                contentDescription = null,
                                tint = c.primary,
                                modifier = Modifier.size(24.dp)
                            )
                        }
                        Text(
                            text = "Split trip expenses via link",
                            style = MaterialTheme.typography.titleMedium,
                            color = c.ink,
                            textAlign = TextAlign.Center
                        )
                        Text(
                            text = "Create a trip, share your invite link with friends, and track shared expenses together — no account needed.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = c.muted,
                            textAlign = TextAlign.Center
                        )
                    } else {
                        Text(
                            text = "No settled trips yet",
                            style = MaterialTheme.typography.titleMedium,
                            color = c.ink,
                            textAlign = TextAlign.Center
                        )
                        Text(
                            text = "Once all balances in a trip are settled up, it will appear here.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = c.muted,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                ShareMigoButton(
                    text = "New trip",
                    icon = ShareMigoIcons.Plus,
                    onClick = onNewTrip,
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

            Spacer(modifier = Modifier.height(14.dp))

            Box(
                modifier = Modifier.fillMaxWidth(),
                contentAlignment = Alignment.Center
            ) {
                Surface(
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .clickable(onClick = onOpenOnboardingWizard),
                    shape = RoundedCornerShape(50),
                    color = c.card,
                    border = BorderStroke(1.dp, c.line)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 9.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(7.dp)
                    ) {
                        Icon(
                            imageVector = ShareMigoIcons.BookOpen,
                            contentDescription = null,
                            tint = c.primary,
                            modifier = Modifier.size(15.dp)
                        )
                        Text(
                            text = "How Oxtopus works",
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = c.primary
                        )
                    }
                }
            }
        } else {
            when (selectedFilter) {
                HomeTripFilter.OPEN -> {
                    if (activeTrips.isNotEmpty()) {
                        Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                            activeTrips.forEach { trip ->
                                SleekTripCard(
                                    trip = trip,
                                    onClick = { onOpenTrip(trip.id) },
                                    onAddExpense = { onAddExpenseInTrip(trip.id) },
                                    onInviteLink = { onShareTrip(trip.id) }
                                )
                            }
                        }
                    } else {
                        CardListContainer {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(22.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = "No open trips",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = c.ink
                                )
                                Text(
                                    text = "All your trips are settled. Tap New trip below to start another.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = c.muted
                                )
                            }
                        }
                    }
                }

                HomeTripFilter.SETTLED -> {
                    if (settledTrips.isNotEmpty()) {
                        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            settledTrips.forEach { trip ->
                                SettledTripCard(
                                    trip = trip,
                                    onClick = { onOpenTrip(trip.id) }
                                )
                            }
                        }
                    } else {
                        CardListContainer {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(22.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = "No settled trips yet",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = c.ink
                                )
                                Text(
                                    text = "Once all balances in a trip are settled up, it will appear here.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = c.muted
                                )
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(18.dp))

            Box(
                modifier = Modifier.fillMaxWidth(),
                contentAlignment = Alignment.Center
            ) {
                Surface(
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .clickable(onClick = onJoinByLink),
                    shape = RoundedCornerShape(50),
                    color = c.card,
                    border = BorderStroke(1.dp, c.line)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 9.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(7.dp)
                    ) {
                        Icon(
                            imageVector = ShareMigoIcons.Link,
                            contentDescription = null,
                            tint = c.primary,
                            modifier = Modifier.size(15.dp)
                        )
                        Text(
                            text = "Join a trip via link",
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = c.primary
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(84.dp))
        }
    }
}

@Composable
private fun TripFilterSegmentedControl(
    openCount: Int,
    settledCount: Int,
    selected: HomeTripFilter,
    onSelect: (HomeTripFilter) -> Unit
) {
    val c = ShareMigoTheme.colors
    Surface(
        shape = RoundedCornerShape(50),
        color = c.card,
        border = BorderStroke(1.dp, c.line)
    ) {
        Row(
            modifier = Modifier.padding(4.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            FilterPillButton(
                label = "Open ($openCount)",
                selected = selected == HomeTripFilter.OPEN,
                onClick = { onSelect(HomeTripFilter.OPEN) }
            )
            FilterPillButton(
                label = "Settled ($settledCount)",
                selected = selected == HomeTripFilter.SETTLED,
                onClick = { onSelect(HomeTripFilter.SETTLED) }
            )
        }
    }
}

@Composable
private fun FilterPillButton(
    label: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    val c = ShareMigoTheme.colors
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .background(if (selected) c.primary else Color.Transparent)
            .clickable(onClick = onClick)
            .padding(horizontal = 15.dp, vertical = 7.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            fontSize = 13.sp,
            fontWeight = FontWeight.Bold,
            color = if (selected) c.onPrimary else c.muted
        )
    }
}

@Composable
private fun SleekTripCard(
    trip: GroupSummary,
    onClick: () -> Unit,
    onAddExpense: () -> Unit,
    onInviteLink: () -> Unit
) {
    val c = ShareMigoTheme.colors
    val currency = trip.currency
    val coverBitmap = rememberLocalPhotoBitmap(trip.customPhotoPath)
    val isSoloTrip = trip.members.size <= 1
    val netCents = trip.owedToYouCents - trip.youOweCents

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(22.dp))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(22.dp),
        color = c.card,
        border = BorderStroke(1.dp, c.line)
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(114.dp)
                    .background(
                        Brush.linearGradient(
                            colors = listOf(
                                Color(0xFF102A1E),
                                Color(0xFF1F5F3D),
                                Color(0xFF133323)
                            )
                        )
                    )
            ) {
                if (coverBitmap != null) {
                    Image(
                        bitmap = coverBitmap,
                        contentDescription = "${trip.name} cover",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    Icon(
                        imageVector = ShareMigoIcons.Plane,
                        contentDescription = null,
                        tint = Color.White.copy(alpha = 0.14f),
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(top = 12.dp, end = 16.dp)
                            .size(56.dp)
                    )
                }

                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                colors = listOf(
                                    Color.Black.copy(alpha = 0.16f),
                                    Color.Black.copy(alpha = 0.74f)
                                )
                            )
                        )
                )

                Row(
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (trip.dateRangeLabel.isNotBlank()) {
                        Row(
                            modifier = Modifier
                                .clip(RoundedCornerShape(50))
                                .background(Color.Black.copy(alpha = 0.42f))
                                .padding(horizontal = 9.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Icon(
                                imageVector = ShareMigoIcons.Calendar,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(12.dp)
                            )
                            Text(
                                text = trip.dateRangeLabel,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Medium,
                                color = Color.White
                            )
                        }
                    } else {
                        Spacer(modifier = Modifier.width(1.dp))
                    }

                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .background(Color.Black.copy(alpha = 0.42f))
                            .padding(horizontal = 10.dp, vertical = 4.dp)
                    ) {
                        Text(
                            text = formatTripEntryLabel(trip.expenseCount),
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = Color.White
                        )
                    }
                }

                Row(
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.Bottom,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = trip.name,
                            fontSize = 18.sp,
                            lineHeight = 22.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color.White,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        val currencySubtitle = if (trip.isMultiCurrency) {
                            trip.currenciesUsed.joinToString(" · ") { it.code }
                        } else {
                            currency.code
                        }
                        Text(
                            text = "${trip.members.size} ${if (trip.members.size == 1) "person" else "people"} · $currencySubtitle",
                            fontSize = 12.sp,
                            color = Color.White.copy(alpha = 0.85f)
                        )
                    }
                    Spacer(modifier = Modifier.width(10.dp))
                    MemberAvatarStack(members = trip.members)
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    val (balanceLabel, balanceValue, balanceColor) = if (trip.isMultiCurrency) {
                        val owedMap = trip.currentUserBalancesByCurrency.filterValues { it > 0L }
                        val oweMap = trip.currentUserBalancesByCurrency.filterValues { it < 0L }.mapValues { -it.value }
                        when {
                            isSoloTrip -> Triple(
                                "Total spent",
                                CurrencyConverter.formatMultiCurrencyAmounts(trip.totalSpentByCurrency, currency),
                                c.ink
                            )
                            owedMap.isNotEmpty() && oweMap.isEmpty() -> Triple(
                                "You are owed",
                                CurrencyConverter.formatMultiCurrencyAmounts(owedMap, currency),
                                c.primary
                            )
                            oweMap.isNotEmpty() && owedMap.isEmpty() -> Triple(
                                "You owe",
                                CurrencyConverter.formatMultiCurrencyAmounts(oweMap, currency),
                                c.debt
                            )
                            owedMap.isNotEmpty() && oweMap.isNotEmpty() -> Triple(
                                "Your balance",
                                "+${CurrencyConverter.formatMultiCurrencyAmounts(owedMap, currency)} · −${CurrencyConverter.formatMultiCurrencyAmounts(oweMap, currency)}",
                                c.ink
                            )
                            trip.expenseCount == 0 -> Triple(
                                "Balance",
                                "No expenses yet",
                                c.muted
                            )
                            else -> Triple(
                                "Your balance",
                                "Settled up",
                                c.primary
                            )
                        }
                    } else {
                        when {
                            isSoloTrip -> Triple(
                                "Total spent",
                                CurrencyFormatter.format(trip.totalSpentCents, currency),
                                c.ink
                            )
                            netCents > 0L -> Triple(
                                "You are owed",
                                CurrencyFormatter.format(netCents, currency),
                                c.primary
                            )
                            netCents < 0L -> Triple(
                                "You owe",
                                CurrencyFormatter.format(-netCents, currency),
                                c.debt
                            )
                            trip.expenseCount == 0 -> Triple(
                                "Balance",
                                "No expenses yet",
                                c.muted
                            )
                            else -> Triple(
                                "Your balance",
                                "Settled up",
                                c.primary
                            )
                        }
                    }
                    Text(
                        text = balanceLabel,
                        style = MaterialTheme.typography.bodySmall,
                        color = c.muted
                    )
                    Text(
                        text = balanceValue,
                        fontSize = if (netCents == 0L && !isSoloTrip && trip.expenseCount == 0) 15.sp else 17.sp,
                        fontWeight = if (netCents == 0L && !isSoloTrip) FontWeight.Bold else FontWeight.ExtraBold,
                        letterSpacing = (-0.4).sp,
                        color = balanceColor
                    )
                }

                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        text = if (isSoloTrip) "You paid" else "Trip total",
                        style = MaterialTheme.typography.bodySmall,
                        color = c.muted
                    )
                    Text(
                        text = if (trip.isMultiCurrency) {
                            CurrencyConverter.formatMultiCurrencyAmounts(
                                if (isSoloTrip) trip.youPaidByCurrency else trip.totalSpentByCurrency,
                                currency
                            )
                        } else {
                            CurrencyFormatter.format(
                                if (isSoloTrip) trip.youPaidCents else trip.totalSpentCents,
                                currency
                            )
                        },
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                        color = c.ink
                    )
                }
            }

            HorizontalDivider(thickness = 1.dp, color = c.line)

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(IntrinsicSize.Min),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .clickable(onClick = onAddExpense)
                        .padding(vertical = 12.dp),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = ShareMigoIcons.Plus,
                        contentDescription = null,
                        tint = c.primary,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "Add expense",
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        color = c.primary
                    )
                }

                Box(
                    modifier = Modifier
                        .width(1.dp)
                        .height(20.dp)
                        .background(c.line)
                )

                Row(
                    modifier = Modifier
                        .weight(1f)
                        .clickable(onClick = onInviteLink)
                        .padding(vertical = 12.dp),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = ShareMigoIcons.Share,
                        contentDescription = null,
                        tint = c.ink,
                        modifier = Modifier.size(15.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "Invite link",
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = c.ink
                    )
                }
            }
        }
    }
}

@Composable
private fun MemberAvatarStack(members: List<Member>) {
    val visible = members.take(4)
    val overflow = members.size - visible.size
    Row(
        horizontalArrangement = Arrangement.spacedBy((-7).dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        visible.forEach { member ->
            val (bg, fg) = themeTileColors(member.avatarColorKey)
            val photoBitmap = rememberLocalPhotoBitmap(member.avatarPhotoPath)
            Box(
                modifier = Modifier
                    .size(24.dp)
                    .clip(CircleShape)
                    .background(bg)
                    .border(1.5.dp, Color.White.copy(alpha = 0.88f), CircleShape),
                contentAlignment = Alignment.Center
            ) {
                if (photoBitmap != null) {
                    Image(
                        bitmap = photoBitmap,
                        contentDescription = member.name,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    Text(
                        text = member.initials,
                        color = fg,
                        fontSize = 9.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
        if (overflow > 0) {
            Box(
                modifier = Modifier
                    .size(24.dp)
                    .clip(CircleShape)
                    .background(Color.Black.copy(alpha = 0.55f))
                    .border(1.5.dp, Color.White.copy(alpha = 0.88f), CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "+$overflow",
                    color = Color.White,
                    fontSize = 9.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}

@Composable
private fun SettledTripCard(
    trip: GroupSummary,
    onClick: () -> Unit
) {
    val c = ShareMigoTheme.colors
    val coverBitmap = rememberLocalPhotoBitmap(trip.customPhotoPath)

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(18.dp),
        color = c.card,
        border = BorderStroke(1.dp, c.line)
    ) {
        Row(
            modifier = Modifier.padding(13.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(46.dp)
                    .clip(RoundedCornerShape(13.dp))
                    .background(
                        Brush.linearGradient(
                            colors = listOf(
                                Color(0xFF102A1E),
                                Color(0xFF1F5F3D)
                            )
                        )
                    ),
                contentAlignment = Alignment.Center
            ) {
                if (coverBitmap != null) {
                    Image(
                        bitmap = coverBitmap,
                        contentDescription = "${trip.name} cover",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    Icon(
                        imageVector = ShareMigoIcons.Plane,
                        contentDescription = null,
                        tint = Color.White.copy(alpha = 0.9f),
                        modifier = Modifier.size(20.dp)
                    )
                }
            }

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = trip.name,
                    style = MaterialTheme.typography.titleSmall,
                    color = c.ink,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                val meta = buildString {
                    append("${trip.members.size} ${if (trip.members.size == 1) "person" else "people"}")
                    if (trip.dateRangeLabel.isNotBlank()) {
                        append(" · ${trip.dateRangeLabel}")
                    }
                    append(" · ${CurrencyFormatter.format(trip.totalSpentCents, trip.currency)}")
                }
                Text(
                    text = meta,
                    style = MaterialTheme.typography.bodySmall,
                    color = c.muted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            SoftPillBadge(
                text = "Settled",
                containerColor = c.mint,
                contentColor = c.primary
            )
        }
    }
}
