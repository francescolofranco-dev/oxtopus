package dev.lofrancolabs.oxtopus.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.lofrancolabs.oxtopus.domain.CurrencyFormatter
import dev.lofrancolabs.oxtopus.model.GroupSummary
import dev.lofrancolabs.oxtopus.model.ShareMigoUiState
import dev.lofrancolabs.oxtopus.ui.components.ArchivedTripsDropdown
import dev.lofrancolabs.oxtopus.ui.components.CardListContainer
import dev.lofrancolabs.oxtopus.ui.components.CategoryTile
import dev.lofrancolabs.oxtopus.ui.components.GroupHorizontalCard
import dev.lofrancolabs.oxtopus.ui.components.ScreenHeader
import dev.lofrancolabs.oxtopus.ui.components.SectionHeader
import dev.lofrancolabs.oxtopus.ui.components.ShareMigoButton
import dev.lofrancolabs.oxtopus.ui.components.SoftPillBadge
import dev.lofrancolabs.oxtopus.ui.components.rememberLocalPhotoBitmap
import dev.lofrancolabs.oxtopus.ui.icons.ShareMigoIcons
import dev.lofrancolabs.oxtopus.ui.theme.ShareMigoTheme

@Composable
fun HomeScreen(
    uiState: ShareMigoUiState,
    onOpenTrip: (Long) -> Unit,
    onAddExpenseInTrip: (Long) -> Unit,
    onShareTrip: (Long) -> Unit,
    onNewTrip: () -> Unit,
    onJoinByLink: () -> Unit,
    modifier: Modifier = Modifier
) {
    val c = ShareMigoTheme.colors
    val activeTrips = uiState.activeGroups
    val settledTrips = uiState.settledGroups
    val showingSettledFallback = activeTrips.isEmpty() && settledTrips.isNotEmpty()

    Column(modifier = modifier.fillMaxWidth()) {
        ScreenHeader(
            eyebrow = "Your trips",
            title = if (showingSettledFallback) "Settled trips" else "Open trips",
            subtitle = if (showingSettledFallback) {
                "No open trips right now — view past trips or start a new one."
            } else {
                "Split trip expenses via link — no account needed."
            }
        )

        Spacer(modifier = Modifier.height(20.dp))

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

        when {
            activeTrips.isNotEmpty() -> {
                SectionHeader(title = "Open trips")
                Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    activeTrips.forEach { trip ->
                        OpenTripCard(
                            trip = trip,
                            onClick = { onOpenTrip(trip.id) },
                            onAddExpense = { onAddExpenseInTrip(trip.id) },
                            onInviteLink = { onShareTrip(trip.id) }
                        )
                    }
                }

                if (settledTrips.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(18.dp))
                    ArchivedTripsDropdown(
                        settledGroups = settledTrips,
                        onOpenGroup = onOpenTrip
                    )
                }
            }

            settledTrips.isNotEmpty() -> {
                SectionHeader(title = "Past settled trips")
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    settledTrips.forEach { trip ->
                        GroupHorizontalCard(
                            name = trip.name,
                            memberCount = trip.members.size,
                            balanceCents = trip.currentUserBalanceCents,
                            iconKey = trip.icon,
                            colorTheme = trip.colorTheme,
                            currency = trip.currency,
                            expenseCount = trip.expenseCount,
                            isSettled = trip.isSettled,
                            customPhotoPath = trip.customPhotoPath,
                            onClick = { onOpenTrip(trip.id) }
                        )
                    }
                }
            }

            else -> {
                Spacer(modifier = Modifier.height(22.dp))
                CardListContainer {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(24.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "No trips yet",
                            style = MaterialTheme.typography.titleMedium,
                            color = c.ink
                        )
                        Text(
                            text = "Create a trip, send your unique invite link to friends, and split shared expenses together without creating an account.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = c.muted
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun OpenTripCard(
    trip: GroupSummary,
    onClick: () -> Unit,
    onAddExpense: () -> Unit,
    onInviteLink: () -> Unit
) {
    val c = ShareMigoTheme.colors
    val currency = trip.currency
    val coverBitmap = rememberLocalPhotoBitmap(trip.customPhotoPath)
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(24.dp))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(24.dp),
        color = c.card,
        border = BorderStroke(1.dp, c.line)
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            if (coverBitmap != null) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(108.dp)
                ) {
                    Image(
                        bitmap = coverBitmap,
                        contentDescription = "${trip.name} cover",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.verticalGradient(
                                    colors = listOf(
                                        Color.Black.copy(alpha = 0.14f),
                                        Color.Black.copy(alpha = 0.72f)
                                    )
                                )
                            )
                    )
                    Row(
                        modifier = Modifier
                            .align(Alignment.BottomStart)
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.Bottom,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = trip.name,
                                style = MaterialTheme.typography.titleMedium,
                                color = Color.White,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "${trip.members.size} ${if (trip.members.size == 1) "person" else "people"} · ${currency.code}",
                                style = MaterialTheme.typography.bodySmall,
                                color = Color.White.copy(alpha = 0.85f)
                            )
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(50))
                                .background(Color.Black.copy(alpha = 0.45f))
                                .padding(horizontal = 10.dp, vertical = 5.dp)
                        ) {
                            Text(
                                text = if (trip.expenseCount == 0) "Open" else "${trip.expenseCount} entries",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = Color.White
                            )
                        }
                    }
                }
            }

            Column(modifier = Modifier.padding(18.dp)) {
                if (coverBitmap == null) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        CategoryTile(
                            iconKey = trip.icon,
                            colorTheme = trip.colorTheme,
                            customPhotoPath = null,
                            size = 46.dp
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = trip.name,
                                style = MaterialTheme.typography.titleMedium,
                                color = c.ink,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "${trip.members.size} ${if (trip.members.size == 1) "person" else "people"} · ${currency.code}",
                                style = MaterialTheme.typography.bodySmall,
                                color = c.muted
                            )
                        }
                        SoftPillBadge(
                            text = if (trip.expenseCount == 0) "Open" else "${trip.expenseCount} entries",
                            containerColor = c.mint,
                            contentColor = c.primary
                        )
                    }

                    Spacer(modifier = Modifier.height(14.dp))
                }

            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(18.dp),
                color = c.mint,
                border = BorderStroke(1.dp, c.mintBorder)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    val isSoloTrip = trip.members.size <= 1
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(IntrinsicSize.Min)
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = if (isSoloTrip) "Total spent" else "You are owed",
                                style = MaterialTheme.typography.bodySmall,
                                color = c.muted
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = CurrencyFormatter.format(
                                    if (isSoloTrip) trip.totalSpentCents else trip.owedToYouCents,
                                    currency
                                ),
                                fontWeight = FontWeight.Bold,
                                fontSize = 18.sp,
                                letterSpacing = (-0.4).sp,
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
                                text = if (isSoloTrip) "You paid" else "You owe",
                                style = MaterialTheme.typography.bodySmall,
                                color = c.muted
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = CurrencyFormatter.format(
                                    if (isSoloTrip) trip.youPaidCents else trip.youOweCents,
                                    currency
                                ),
                                fontWeight = FontWeight.Bold,
                                fontSize = 18.sp,
                                letterSpacing = (-0.4).sp,
                                color = if (isSoloTrip) c.ink else c.debt
                            )
                        }
                    }

                    if (!isSoloTrip && trip.totalSpentCents > 0L) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(1.dp)
                                .background(c.mintDivider)
                        )
                        Text(
                            text = "Total spent: ${CurrencyFormatter.format(trip.totalSpentCents, currency)} · You paid: ${CurrencyFormatter.format(trip.youPaidCents, currency)}",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Medium,
                            color = c.muted
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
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
                    onClick = onInviteLink,
                    modifier = Modifier.weight(1f)
                )
            }
            }
        }
    }
}
