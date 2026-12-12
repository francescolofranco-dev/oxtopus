package dev.lofrancolabs.oxtopus.ui.screens

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import kotlinx.coroutines.launch
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import dev.lofrancolabs.oxtopus.domain.CurrencyConverter
import dev.lofrancolabs.oxtopus.domain.CurrencyFormatter
import dev.lofrancolabs.oxtopus.domain.ExchangeRateTable
import dev.lofrancolabs.oxtopus.domain.ProfileHelper
import dev.lofrancolabs.oxtopus.domain.TripDateFormatter
import dev.lofrancolabs.oxtopus.model.ActivityItemUiModel
import dev.lofrancolabs.oxtopus.model.CurrencyOption
import dev.lofrancolabs.oxtopus.model.GroupDetailUiModel
import dev.lofrancolabs.oxtopus.model.GroupThemeColor
import dev.lofrancolabs.oxtopus.model.IconKey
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

internal data class TripSettlementOptions(
    val isTripSettled: Boolean,
    val myTransfers: List<SuggestedTransfer>,
    val otherTransfers: List<SuggestedTransfer>,
    val canSettleMyPart: Boolean,
    val canSettleWholeTrip: Boolean,
    val canReopenTrip: Boolean
)

internal fun computeTripSettlementOptions(detail: GroupDetailUiModel): TripSettlementOptions {
    val isTripSettled = detail.summary.isSettled
    val myTransfers = detail.suggestedTransfers.filter { it.involvesCurrentUser }
    val otherTransfers = detail.suggestedTransfers.filterNot { it.involvesCurrentUser }
    val canSettleMyPart = !isTripSettled && myTransfers.isNotEmpty()
    val canSettleWholeTrip = !isTripSettled
    val canReopenTrip = isTripSettled &&
        detail.summary.isManuallySettled &&
        (detail.summary.members.size <= 1 || detail.summary.expenseCount == 0)
    return TripSettlementOptions(
        isTripSettled = isTripSettled,
        myTransfers = myTransfers,
        otherTransfers = otherTransfers,
        canSettleMyPart = canSettleMyPart,
        canSettleWholeTrip = canSettleWholeTrip,
        canReopenTrip = canReopenTrip
    )
}

internal fun formatTransferHeadline(
    transfer: SuggestedTransfer,
    identityMemberId: Long
): String = when {
    transfer.fromMemberId == identityMemberId ->
        "You owe ${TripDateFormatter.shortMemberName(transfer.toMemberName)}"
    transfer.toMemberId == identityMemberId ->
        "${TripDateFormatter.shortMemberName(transfer.fromMemberName)} owes you"
    else ->
        "${TripDateFormatter.shortMemberName(transfer.fromMemberName)} owes ${TripDateFormatter.shortMemberName(transfer.toMemberName)}"
}

@Composable
fun TripDetailScreen(
    detail: GroupDetailUiModel,
    onBack: () -> Unit,
    onAddExpense: () -> Unit,
    onShareTrip: () -> Unit,
    onOpenTripSettings: () -> Unit,
    onSettleTransfer: (SuggestedTransfer?) -> Unit,
    onSettleMyPart: () -> Unit,
    onSettleWholeTrip: () -> Unit,
    onReopenTrip: () -> Unit,
    onClickActivity: (ActivityItemUiModel) -> Unit,
    onClickMember: (Member) -> Unit,
    onFetchExchangeRates: suspend () -> ExchangeRateTable = { CurrencyConverter.FALLBACK_RATES },
    onConvertTripToCurrency: (CurrencyOption, ExchangeRateTable) -> Unit = { _, _ -> },
    highlightedExpenseId: Long? = null,
    modifier: Modifier = Modifier
) {
    val c = ShareMigoTheme.colors
    val trip = detail.summary
    val currency = trip.currency
    var showSettlementsDialog by remember { mutableStateOf(false) }
    var showTotalsDialog by remember { mutableStateOf(false) }
    var showMembersDialog by remember { mutableStateOf(false) }
    val tripPhotoBitmap = rememberLocalPhotoBitmap(trip.customPhotoPath)

    Column(modifier = modifier.fillMaxWidth()) {
        // Full-bleed edge-to-edge hero cover header (Splitwise-inspired)
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(248.dp)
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
            if (tripPhotoBitmap != null) {
                Image(
                    bitmap = tripPhotoBitmap,
                    contentDescription = "${trip.name} background",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                Icon(
                    imageVector = ShareMigoIcons.Plane,
                    contentDescription = null,
                    tint = Color.White.copy(alpha = 0.14f),
                    modifier = Modifier
                        .align(Alignment.CenterEnd)
                        .padding(end = 28.dp)
                        .size(110.dp)
                )
            }

            // Smooth top & bottom gradient scrims for crisp legibility over any cover photo
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(
                                Color.Black.copy(alpha = 0.28f),
                                Color.Transparent,
                                Color.Black.copy(alpha = 0.78f)
                            )
                        )
                    )
            )

            // Back and Settings translucent icon buttons
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                HeroCircleIconButton(
                    icon = ShareMigoIcons.ArrowLeft,
                    contentDescription = "Back",
                    onClick = onBack
                )
                HeroCircleIconButton(
                    icon = ShareMigoIcons.Settings,
                    contentDescription = "Trip settings",
                    onClick = onOpenTripSettings
                )
            }

            // Trip title and frosted date / people chips
            Column(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(horizontal = 18.dp, vertical = 16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = trip.name,
                    fontSize = 28.sp,
                    lineHeight = 32.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color.White,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )

                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (trip.dateRangeLabel.isNotBlank()) {
                        HeroFrostedChip(
                            icon = ShareMigoIcons.Calendar,
                            label = trip.dateRangeLabel
                        )
                    }
                    HeroFrostedChip(
                        icon = ShareMigoIcons.Users,
                        label = "${trip.members.size} ${if (trip.members.size == 1) "person" else "people"}",
                        onClick = { showMembersDialog = true }
                    )
                    if (trip.isSettled) {
                        HeroFrostedChip(
                            icon = ShareMigoIcons.Check,
                            label = "Settled"
                        )
                    }
                }
            }
        }

        // Concise Splitwise-style balance headline directly below cover
        val userTransfers = detail.suggestedTransfers.filter { it.involvesCurrentUser }
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            when {
                trip.isSettled -> {
                    Text(
                        text = "This trip is settled",
                        fontSize = 18.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = c.primary,
                        modifier = Modifier.clickable { showSettlementsDialog = true }
                    )
                    if (trip.totalSpentCents > 0L) {
                        val spentText = if (trip.isMultiCurrency) {
                            CurrencyConverter.formatMultiCurrencyAmounts(trip.totalSpentByCurrency, currency)
                        } else {
                            CurrencyFormatter.format(trip.totalSpentCents, currency)
                        }
                        Text(
                            text = "Total trip spend $spentText · All payments sorted out",
                            fontSize = 13.sp,
                            color = c.muted
                        )
                    }
                }

                trip.members.size <= 1 -> {
                    if (trip.totalSpentCents > 0L) {
                        val spentText = if (trip.isMultiCurrency) {
                            CurrencyConverter.formatMultiCurrencyAmounts(trip.totalSpentByCurrency, currency)
                        } else {
                            CurrencyFormatter.format(trip.totalSpentCents, currency)
                        }
                        Text(
                            text = buildAnnotatedString {
                                withStyle(SpanStyle(color = c.ink)) {
                                    append("Total trip spend ")
                                }
                                withStyle(SpanStyle(color = c.primary, fontWeight = FontWeight.Bold)) {
                                    append(spentText)
                                }
                            },
                            fontSize = 18.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = "Only you in this trip so far · Invite friends to split expenses",
                            fontSize = 13.sp,
                            color = c.muted
                        )
                    } else {
                        Text(
                            text = "Invite friends or add your first expense",
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Medium,
                            color = c.muted
                        )
                    }
                }

                userTransfers.size == 1 -> {
                    val t = userTransfers.first()
                    Text(
                        text = buildAnnotatedString {
                            if (t.currentUserIsPayer) {
                                withStyle(SpanStyle(color = c.ink)) {
                                    append("You owe ${TripDateFormatter.shortMemberName(t.toMemberName)} ")
                                }
                                withStyle(SpanStyle(color = c.debt, fontWeight = FontWeight.Bold)) {
                                    append(CurrencyFormatter.format(t.amountCents, t.currency))
                                }
                            } else {
                                withStyle(SpanStyle(color = c.ink)) {
                                    append("${TripDateFormatter.shortMemberName(t.fromMemberName)} owes you ")
                                }
                                withStyle(SpanStyle(color = c.primary, fontWeight = FontWeight.Bold)) {
                                    append(CurrencyFormatter.format(t.amountCents, t.currency))
                                }
                            }
                        },
                        fontSize = 18.sp,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.clickable { onSettleTransfer(t) }
                    )
                }

                userTransfers.size > 1 -> {
                    if (trip.isMultiCurrency) {
                        val owedMap = trip.currentUserBalancesByCurrency.filterValues { it > 0L }
                        val oweMap = trip.currentUserBalancesByCurrency.filterValues { it < 0L }.mapValues { -it.value }
                        Text(
                            text = buildAnnotatedString {
                                when {
                                    owedMap.isNotEmpty() && oweMap.isEmpty() -> {
                                        withStyle(SpanStyle(color = c.ink)) { append("Overall, you are owed ") }
                                        withStyle(SpanStyle(color = c.primary, fontWeight = FontWeight.Bold)) {
                                            append(CurrencyConverter.formatMultiCurrencyAmounts(owedMap, currency))
                                        }
                                    }
                                    oweMap.isNotEmpty() && owedMap.isEmpty() -> {
                                        withStyle(SpanStyle(color = c.ink)) { append("Overall, you owe ") }
                                        withStyle(SpanStyle(color = c.debt, fontWeight = FontWeight.Bold)) {
                                            append(CurrencyConverter.formatMultiCurrencyAmounts(oweMap, currency))
                                        }
                                    }
                                    owedMap.isNotEmpty() && oweMap.isNotEmpty() -> {
                                        withStyle(SpanStyle(color = c.ink)) { append("Overall: ") }
                                        withStyle(SpanStyle(color = c.primary, fontWeight = FontWeight.Bold)) {
                                            append("+${CurrencyConverter.formatMultiCurrencyAmounts(owedMap, currency)}")
                                        }
                                        withStyle(SpanStyle(color = c.muted)) { append(" · ") }
                                        withStyle(SpanStyle(color = c.debt, fontWeight = FontWeight.Bold)) {
                                            append("−${CurrencyConverter.formatMultiCurrencyAmounts(oweMap, currency)}")
                                        }
                                    }
                                    else -> {
                                        withStyle(SpanStyle(color = c.ink)) { append("Your trip balances offset") }
                                    }
                                }
                            },
                            fontSize = 18.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    } else {
                        val netCents = trip.owedToYouCents - trip.youOweCents
                        Text(
                            text = buildAnnotatedString {
                                when {
                                    netCents > 0L -> {
                                        withStyle(SpanStyle(color = c.ink)) { append("Overall, you are owed ") }
                                        withStyle(SpanStyle(color = c.primary, fontWeight = FontWeight.Bold)) {
                                            append(CurrencyFormatter.format(netCents, currency))
                                        }
                                    }
                                    netCents < 0L -> {
                                        withStyle(SpanStyle(color = c.ink)) { append("Overall, you owe ") }
                                        withStyle(SpanStyle(color = c.debt, fontWeight = FontWeight.Bold)) {
                                            append(CurrencyFormatter.format(-netCents, currency))
                                        }
                                    }
                                    else -> {
                                        withStyle(SpanStyle(color = c.ink)) { append("Your trip balances offset") }
                                    }
                                }
                            },
                            fontSize = 18.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        userTransfers.take(4).forEach { transfer ->
                            Text(
                                text = buildAnnotatedString {
                                    if (transfer.currentUserIsPayer) {
                                        withStyle(SpanStyle(color = c.muted)) {
                                            append("You owe ${TripDateFormatter.shortMemberName(transfer.toMemberName)} ")
                                        }
                                        withStyle(SpanStyle(color = c.debt, fontWeight = FontWeight.SemiBold)) {
                                            append(CurrencyFormatter.format(transfer.amountCents, transfer.currency))
                                        }
                                    } else {
                                        withStyle(SpanStyle(color = c.muted)) {
                                            append("${TripDateFormatter.shortMemberName(transfer.fromMemberName)} owes you ")
                                        }
                                        withStyle(SpanStyle(color = c.primary, fontWeight = FontWeight.SemiBold)) {
                                            append(CurrencyFormatter.format(transfer.amountCents, transfer.currency))
                                        }
                                    }
                                },
                                fontSize = 13.sp,
                                modifier = Modifier.clickable { onSettleTransfer(transfer) }
                            )
                        }
                    }
                }

                else -> {
                    when {
                        detail.suggestedTransfers.isNotEmpty() -> {
                            val firstOther = detail.suggestedTransfers.first()
                            Text(
                                text = "You are settled up",
                                fontSize = 17.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = c.primary
                            )
                            Text(
                                text = "${TripDateFormatter.shortMemberName(firstOther.fromMemberName)} owes ${TripDateFormatter.shortMemberName(firstOther.toMemberName)} ${CurrencyFormatter.format(firstOther.amountCents, firstOther.currency)}",
                                fontSize = 13.sp,
                                color = c.muted,
                                modifier = Modifier.clickable { showSettlementsDialog = true }
                            )
                        }
                        trip.expenseCount == 0 -> {
                            Text(
                                text = "No expenses yet",
                                fontSize = 16.sp,
                                fontWeight = FontWeight.Medium,
                                color = c.muted
                            )
                        }
                        else -> {
                            Text(
                                text = "You are all settled up",
                                fontSize = 17.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = c.primary
                            )
                        }
                    }
                }
            }
        }

        // Horizontal scrollable pill action bar (Invite friends, Totals, People)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 18.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            ActionPillChip(
                label = "Invite friends",
                filled = false,
                onClick = onShareTrip
            )
            ActionPillChip(
                label = "Totals",
                filled = false,
                onClick = { showTotalsDialog = true }
            )
            ActionPillChip(
                label = "People (${trip.members.size})",
                filled = false,
                onClick = { showMembersDialog = true }
            )
        }

        Spacer(modifier = Modifier.height(8.dp))

        // Chronological expense rows matching Splitwise layout
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 96.dp)
        ) {
            if (detail.activities.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 18.dp, vertical = 14.dp)
                ) {
                    CardListContainer {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(20.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = "No expenses yet",
                                style = MaterialTheme.typography.titleMedium,
                                color = c.ink
                            )
                            Text(
                                text = "Tap Add expense below to record the first shared expense in this trip.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = c.muted
                            )
                        }
                    }
                }
            } else {
                detail.activities.forEach { item ->
                    SplitwiseExpenseRow(
                        item = item,
                        currency = item.currency,
                        identityMemberId = trip.identityMemberId,
                        isHighlighted = item.id == highlightedExpenseId,
                        onClick = { onClickActivity(item) }
                    )
                }
            }

            if (detail.activities.isNotEmpty() || trip.isSettled) {
                val isSoloTrip = trip.members.size <= 1
                SettleTripFooterButton(
                    isSettled = trip.isSettled,
                    isSoloTrip = isSoloTrip,
                    onClick = { showSettlementsDialog = true },
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 18.dp)
                        .padding(top = 16.dp)
                )
                if (isSoloTrip && !trip.isSettled) {
                    Text(
                        text = "Invite friends to settle balances, or tap above to mark this trip as settled",
                        fontSize = 12.sp,
                        color = c.muted,
                        textAlign = TextAlign.Center,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 24.dp, vertical = 6.dp)
                    )
                }
            }
        }
    }

    if (showSettlementsDialog) {
        TripSettlementsDialog(
            detail = detail,
            onDismiss = { showSettlementsDialog = false },
            onSettleTransfer = { transfer ->
                showSettlementsDialog = false
                onSettleTransfer(transfer)
            },
            onSettleMyPart = {
                showSettlementsDialog = false
                onSettleMyPart()
            },
            onSettleWholeTrip = {
                showSettlementsDialog = false
                onSettleWholeTrip()
            },
            onReopenTrip = {
                showSettlementsDialog = false
                onReopenTrip()
            },
            onClickSettlementActivity = { item ->
                showSettlementsDialog = false
                onClickActivity(item)
            },
            onFetchExchangeRates = onFetchExchangeRates,
            onConvertTripToCurrency = onConvertTripToCurrency
        )
    }

    if (showTotalsDialog) {
        TripTotalsDialog(
            detail = detail,
            onDismiss = { showTotalsDialog = false }
        )
    }

    if (showMembersDialog) {
        TripMembersDialog(
            detail = detail,
            onDismiss = { showMembersDialog = false },
            onInvite = {
                showMembersDialog = false
                onShareTrip()
            },
            onClickMember = { member ->
                showMembersDialog = false
                onClickMember(member)
            }
        )
    }
}

@Composable
private fun HeroCircleIconButton(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .size(40.dp)
            .clip(CircleShape)
            .background(Color.Black.copy(alpha = 0.48f))
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = Color.White,
            modifier = Modifier.size(20.dp)
        )
    }
}

@Composable
private fun HeroFrostedChip(
    icon: ImageVector,
    label: String,
    onClick: (() -> Unit)? = null
) {
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .background(Color.Black.copy(alpha = 0.48f))
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(horizontal = 11.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = Color.White,
            modifier = Modifier.size(14.dp)
        )
        Text(
            text = label,
            color = Color.White,
            fontSize = 12.sp,
            fontWeight = FontWeight.Medium
        )
    }
}

@Composable
private fun ActionPillChip(
    label: String,
    filled: Boolean,
    onClick: () -> Unit
) {
    val c = ShareMigoTheme.colors
    Surface(
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(50),
        color = if (filled) c.primary else c.card,
        border = if (filled) null else BorderStroke(1.dp, c.line)
    ) {
        Text(
            text = label,
            fontSize = 13.sp,
            fontWeight = FontWeight.SemiBold,
            color = if (filled) c.onPrimary else c.ink,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 9.dp)
        )
    }
}

@Composable
private fun SettleTripFooterButton(
    isSettled: Boolean,
    isSoloTrip: Boolean = false,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val c = ShareMigoTheme.colors
    val mutedAppearance = isSettled || isSoloTrip
    Surface(
        modifier = modifier
            .height(48.dp)
            .clip(RoundedCornerShape(15.dp))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(15.dp),
        color = if (mutedAppearance) c.card else c.mint,
        border = BorderStroke(1.dp, if (mutedAppearance) c.line else c.mintBorder)
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = if (isSettled) ShareMigoIcons.Check else ShareMigoIcons.Transfer,
                contentDescription = null,
                tint = if (mutedAppearance) c.muted else c.primary,
                modifier = Modifier.size(18.dp)
            )
            Text(
                text = if (isSettled) "View settlements" else "Settle up",
                fontSize = 14.sp,
                fontWeight = if (mutedAppearance) FontWeight.SemiBold else FontWeight.Bold,
                color = if (mutedAppearance) c.muted else c.primary
            )
        }
    }
}

@Composable
private fun SplitwiseExpenseRow(
    item: ActivityItemUiModel,
    currency: CurrencyOption,
    identityMemberId: Long,
    isHighlighted: Boolean = false,
    onClick: () -> Unit
) {
    val c = ShareMigoTheme.colors
    val (monthStr, dayStr) = TripDateFormatter.formatMonthAndDay(item.createdAtEpochMs)
    val rowBackground by animateColorAsState(
        targetValue = if (isHighlighted) c.mint.copy(alpha = 0.65f) else Color.Transparent,
        animationSpec = tween(durationMillis = 500),
        label = "expenseRowHighlight"
    )

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(rowBackground)
            .clickable(onClick = onClick)
            .padding(horizontal = 18.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Column(
            modifier = Modifier.width(34.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = monthStr,
                fontSize = 11.sp,
                lineHeight = 13.sp,
                color = c.muted
            )
            Text(
                text = dayStr,
                fontSize = 17.sp,
                lineHeight = 20.sp,
                fontWeight = FontWeight.SemiBold,
                color = c.muted
            )
        }

        CategoryTile(
            iconKey = if (item.isSettlement) IconKey.CHECK else item.categoryIcon,
            colorTheme = GroupThemeColor.MINT,
            customPhotoPath = if (item.isSettlement) null else item.receiptPhotoPath,
            size = 44.dp,
            cornerRadius = 10.dp,
            iconSize = 20.dp
        )

        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = item.description,
                fontSize = 15.sp,
                fontWeight = FontWeight.Medium,
                color = c.ink,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            val subtitle = if (item.isSettlement) {
                item.paidByLabel
            } else {
                val payerText = if (item.paidByMemberId == identityMemberId) {
                    "You"
                } else {
                    TripDateFormatter.shortMemberName(item.paidByName)
                }
                val receiptSuffix = if (!item.receiptPhotoPath.isNullOrBlank()) " · Receipt" else ""
                "$payerText paid ${CurrencyFormatter.format(item.totalAmountCents, currency)}$receiptSuffix"
            }
            Text(
                text = subtitle,
                fontSize = 13.sp,
                color = c.muted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        Column(horizontalAlignment = Alignment.End) {
            when {
                item.isSettlement -> {
                    Text(
                        text = "settled",
                        fontSize = 11.sp,
                        color = c.primary
                    )
                    Text(
                        text = CurrencyFormatter.format(item.totalAmountCents, currency),
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = c.primary
                    )
                }
                item.currentUserDeltaCents > 0L -> {
                    Text(
                        text = "you lent",
                        fontSize = 11.sp,
                        color = c.primary
                    )
                    Text(
                        text = CurrencyFormatter.format(item.currentUserDeltaCents, currency),
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = c.primary
                    )
                }
                item.currentUserDeltaCents < 0L -> {
                    Text(
                        text = "you borrowed",
                        fontSize = 11.sp,
                        color = c.debt
                    )
                    Text(
                        text = CurrencyFormatter.format(-item.currentUserDeltaCents, currency),
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = c.debt
                    )
                }
                item.paidByMemberId == identityMemberId -> {
                    Text(
                        text = "you paid",
                        fontSize = 11.sp,
                        color = c.muted
                    )
                    Text(
                        text = CurrencyFormatter.format(item.totalAmountCents, currency),
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = c.muted
                    )
                }
                else -> {
                    Text(
                        text = "not involved",
                        fontSize = 11.sp,
                        color = c.muted
                    )
                }
            }
        }
    }
}

@Composable
private fun TripTotalsDialog(
    detail: GroupDetailUiModel,
    onDismiss: () -> Unit
) {
    val c = ShareMigoTheme.colors
    val trip = detail.summary
    val currency = trip.currency
    val nonSettlement = detail.activities.filterNot { it.isSettlement }
    val yourShareByCurrency = nonSettlement
        .groupBy { it.currency }
        .mapValues { (_, list) ->
            list.sumOf { activity ->
                activity.shares
                    .filter { it.member.id == trip.identityMemberId }
                    .sumOf { it.owedAmountCents }
            }
        }
    val yourShareCents = yourShareByCurrency[currency] ?: 0L

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp),
            shape = RoundedCornerShape(24.dp),
            color = c.card
        ) {
            Column(
                modifier = Modifier.padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = "Trip totals",
                    style = MaterialTheme.typography.titleLarge,
                    color = c.ink
                )

                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = c.bg,
                    border = BorderStroke(1.dp, c.line),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        TotalSummaryRow(
                            "Total trip spend",
                            if (trip.isMultiCurrency) CurrencyConverter.formatMultiCurrencyAmounts(trip.totalSpentByCurrency, currency) else CurrencyFormatter.format(trip.totalSpentCents, currency),
                            c.ink
                        )
                        HorizontalDivider(color = c.line)
                        TotalSummaryRow(
                            "Total you paid for",
                            if (trip.isMultiCurrency) CurrencyConverter.formatMultiCurrencyAmounts(trip.youPaidByCurrency, currency) else CurrencyFormatter.format(trip.youPaidCents, currency),
                            c.primary
                        )
                        HorizontalDivider(color = c.line)
                        TotalSummaryRow(
                            "Your total share",
                            if (trip.isMultiCurrency) CurrencyConverter.formatMultiCurrencyAmounts(yourShareByCurrency, currency) else CurrencyFormatter.format(yourShareCents, currency),
                            c.ink
                        )
                    }
                }

                if (trip.members.size > 1) {
                    Text(
                        text = "Member balances",
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = c.muted
                    )
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = c.bg,
                        border = BorderStroke(1.dp, c.line),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column {
                            trip.members.forEachIndexed { idx, member ->
                                if (idx > 0) CardRowDivider()
                                val bal = detail.memberBalances[member.id] ?: 0L
                                val displayName = if (member.id == trip.identityMemberId) {
                                    ProfileHelper.formatCurrentUserLabel(member.firstName)
                                } else {
                                    member.name
                                }
                                val balColor = when {
                                    bal > 0L -> c.primary
                                    bal < 0L -> c.debt
                                    else -> c.muted
                                }
                                val memberBalancesMap = detail.memberBalancesByCurrency
                                    .mapValues { (_, map) -> map[member.id] ?: 0L }
                                    .filterValues { it != 0L }
                                val balText = if (trip.isMultiCurrency) {
                                    if (memberBalancesMap.isEmpty()) "Settled"
                                    else memberBalancesMap.entries
                                        .sortedWith(compareByDescending<Map.Entry<CurrencyOption, Long>> { it.key == currency }.thenBy { it.key.ordinal })
                                        .joinToString(" · ") { (cur, amt) -> CurrencyFormatter.formatSigned(amt, cur) }
                                } else {
                                    if (bal == 0L) "Settled" else CurrencyFormatter.formatSigned(bal, currency)
                                }
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 14.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        text = displayName,
                                        fontSize = 14.sp,
                                        fontWeight = FontWeight.Medium,
                                        color = c.ink
                                    )
                                    Text(
                                        text = balText,
                                        fontSize = 14.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = balColor
                                    )
                                }
                            }
                        }
                    }
                }

                ShareMigoButton(
                    text = "Close",
                    onClick = onDismiss,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
    }
}

@Composable
private fun TotalSummaryRow(
    label: String,
    value: String,
    valueColor: Color
) {
    val c = ShareMigoTheme.colors
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(text = label, fontSize = 14.sp, color = c.muted)
        Text(text = value, fontSize = 15.sp, fontWeight = FontWeight.Bold, color = valueColor)
    }
}

@Composable
private fun TripMembersDialog(
    detail: GroupDetailUiModel,
    onDismiss: () -> Unit,
    onInvite: () -> Unit,
    onClickMember: (Member) -> Unit
) {
    val c = ShareMigoTheme.colors
    val trip = detail.summary
    val currency = trip.currency

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp),
            shape = RoundedCornerShape(24.dp),
            color = c.card
        ) {
            Column(
                modifier = Modifier.padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = "People in ${trip.name}",
                    style = MaterialTheme.typography.titleLarge,
                    color = c.ink
                )
                Text(
                    text = "Tap a person to view their profile or settle.",
                    fontSize = 13.sp,
                    color = c.muted
                )

                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = c.bg,
                    border = BorderStroke(1.dp, c.line),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column {
                        trip.members.forEachIndexed { idx, member ->
                            if (idx > 0) CardRowDivider()
                            val bal = detail.memberBalances[member.id] ?: 0L
                            val isActiveSelf = member.id == trip.identityMemberId
                            val label = if (isActiveSelf) {
                                ProfileHelper.formatCurrentUserLabel(member.firstName)
                            } else {
                                member.name
                            }
                            val balColor = when {
                                bal > 0L -> c.primary
                                bal < 0L -> c.debt
                                else -> c.muted
                            }
                            val memberBalancesMap = detail.memberBalancesByCurrency
                                .mapValues { (_, map) -> map[member.id] ?: 0L }
                                .filterValues { it != 0L }
                            val balText = if (trip.isMultiCurrency) {
                                if (memberBalancesMap.isEmpty()) "Settled"
                                else memberBalancesMap.entries
                                    .sortedWith(compareByDescending<Map.Entry<CurrencyOption, Long>> { it.key == currency }.thenBy { it.key.ordinal })
                                    .joinToString(" · ") { (cur, amt) -> CurrencyFormatter.formatSigned(amt, cur) }
                            } else {
                                if (bal == 0L) "Settled" else CurrencyFormatter.formatSigned(bal, currency)
                            }
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { onClickMember(member) }
                                    .padding(horizontal = 14.dp, vertical = 11.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                MemberAvatar(
                                    initials = member.initials,
                                    colorTheme = member.avatarColorKey,
                                    size = 34.dp,
                                    avatarPhotoPath = member.avatarPhotoPath
                                )
                                Text(
                                    text = label,
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = c.ink,
                                    modifier = Modifier.weight(1f)
                                )
                                Text(
                                    text = balText,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = balColor
                                )
                            }
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    ShareMigoButton(
                        text = "Invite",
                        icon = ShareMigoIcons.Share,
                        isSecondary = true,
                        onClick = onInvite,
                        modifier = Modifier.weight(1f)
                    )
                    ShareMigoButton(
                        text = "Close",
                        onClick = onDismiss,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }
    }
}

@Composable
private fun TripSettlementsDialog(
    detail: GroupDetailUiModel,
    onDismiss: () -> Unit,
    onSettleTransfer: (SuggestedTransfer?) -> Unit,
    onSettleMyPart: () -> Unit,
    onSettleWholeTrip: () -> Unit,
    onReopenTrip: () -> Unit,
    onClickSettlementActivity: (ActivityItemUiModel) -> Unit,
    onFetchExchangeRates: suspend () -> ExchangeRateTable = { CurrencyConverter.FALLBACK_RATES },
    onConvertTripToCurrency: (CurrencyOption, ExchangeRateTable) -> Unit = { _, _ -> }
) {
    val c = ShareMigoTheme.colors
    val scope = rememberCoroutineScope()
    val trip = detail.summary
    val currency = trip.currency
    val options = remember(detail) { computeTripSettlementOptions(detail) }
    val recordedSettlements = remember(detail.activities) {
        detail.activities.filter { it.isSettlement }
    }
    val membersById = remember(trip.members) {
        trip.members.associateBy { it.id }
    }
    val foreignCurrencies = remember(trip.currenciesUsed, currency) {
        trip.currenciesUsed.filter { it != currency }
    }

    var showSettleMyPartConfirm by remember { mutableStateOf(false) }
    var showSettleWholeTripConfirm by remember { mutableStateOf(false) }
    var isFetchingFx by remember { mutableStateOf(false) }
    var pendingConvertRates by remember { mutableStateOf<ExchangeRateTable?>(null) }

    val subtitle = when {
        options.isTripSettled -> "All balances in ${trip.name} are settled"
        detail.suggestedTransfers.isNotEmpty() -> if (trip.simplifyDebts) {
            "Simplified debts · Fewest payments needed"
        } else {
            "Direct pairwise balances"
        }
        trip.members.size <= 1 -> "1 person in trip · Ready to settle anytime"
        else -> "${trip.members.size} people · No open payments"
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 24.dp),
            shape = RoundedCornerShape(24.dp),
            color = c.card
        ) {
            Column(
                modifier = Modifier
                    .verticalScroll(rememberScrollState())
                    .padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = "Settle up",
                        style = MaterialTheme.typography.titleLarge,
                        color = c.ink
                    )
                    Text(
                        text = subtitle,
                        fontSize = 13.sp,
                        color = c.muted
                    )
                }

                if (options.isTripSettled) {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = c.bg,
                        border = BorderStroke(1.dp, c.line),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            CategoryTile(
                                iconKey = IconKey.CHECK,
                                colorTheme = GroupThemeColor.MINT,
                                size = 40.dp,
                                cornerRadius = 12.dp,
                                iconSize = 20.dp
                            )
                            Text(
                                text = "Trip settled",
                                fontSize = 15.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = c.ink
                            )
                            Text(
                                text = "All payments in ${trip.name} have been sorted out outside Oxtopus.",
                                fontSize = 13.sp,
                                lineHeight = 18.sp,
                                color = c.muted
                            )
                        }
                    }
                } else {
                    // Option 1: Settle your own part
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = c.bg,
                        border = BorderStroke(1.dp, c.line),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text(
                                text = "Settle your part",
                                fontSize = 15.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = c.ink
                            )
                            val myPartDesc = when {
                                options.myTransfers.size == 1 -> {
                                    val t = options.myTransfers.first()
                                    "${formatTransferHeadline(t, trip.identityMemberId)} ${CurrencyFormatter.format(t.amountCents, t.currency)} · Records a settlement entry so your balance becomes zero."
                                }
                                options.myTransfers.size > 1 -> {
                                    "${options.myTransfers.size} open payments involving you · Records settlement entries so your balance becomes zero."
                                }
                                options.otherTransfers.isNotEmpty() -> {
                                    "Your balance is already ${CurrencyFormatter.format(0L, currency)}. Other group members still have open balances."
                                }
                                else -> {
                                    "Your balance is already ${CurrencyFormatter.format(0L, currency)}. Nothing left for you to pay or collect."
                                }
                            }
                            Text(
                                text = myPartDesc,
                                fontSize = 13.sp,
                                lineHeight = 18.sp,
                                color = c.muted
                            )
                            ShareMigoButton(
                                text = if (options.canSettleMyPart) "Settle my part" else "Your part is settled",
                                enabled = options.canSettleMyPart,
                                isSecondary = !options.canSettleMyPart,
                                onClick = { showSettleMyPartConfirm = true },
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }

                    if (foreignCurrencies.isNotEmpty()) {
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = c.mint,
                            border = BorderStroke(1.dp, c.mintBorder),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Text(
                                    text = "Convert all to ${currency.code}",
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = c.ink
                                )
                                Text(
                                    text = "Combine ${foreignCurrencies.joinToString(", ") { it.code }} expenses into ${currency.code} using live ECB exchange rates for one unified settlement.",
                                    fontSize = 13.sp,
                                    lineHeight = 18.sp,
                                    color = c.muted
                                )
                                ShareMigoButton(
                                    text = if (isFetchingFx) "Fetching ECB rates…" else "Convert all to ${currency.code}",
                                    enabled = !isFetchingFx,
                                    onClick = {
                                        isFetchingFx = true
                                        scope.launch {
                                            val rates = onFetchExchangeRates()
                                            isFetchingFx = false
                                            pendingConvertRates = rates
                                        }
                                    },
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                        }
                    }

                    // Option 2: Settle whole trip (always available)
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = c.bg,
                        border = BorderStroke(1.dp, c.line),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text(
                                text = "Settle whole trip",
                                fontSize = 15.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = c.ink
                            )
                            val wholeTripDesc = if (detail.suggestedTransfers.isNotEmpty()) {
                                "Marks all ${detail.suggestedTransfers.size} remaining ${if (detail.suggestedTransfers.size == 1) "payment" else "payments"} as sorted out outside this app and settles the trip."
                            } else {
                                "Marks this trip as settled once all payments have been sorted out outside this app."
                            }
                            Text(
                                text = wholeTripDesc,
                                fontSize = 13.sp,
                                lineHeight = 18.sp,
                                color = c.muted
                            )
                            ShareMigoButton(
                                text = "Settle whole trip",
                                isSecondary = options.canSettleMyPart,
                                onClick = { showSettleWholeTripConfirm = true },
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }

                    if (detail.suggestedTransfers.isNotEmpty()) {
                        Text(
                            text = "Open payments (${detail.suggestedTransfers.size})",
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = c.muted
                        )
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = c.bg,
                            border = BorderStroke(1.dp, c.line),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column {
                                detail.suggestedTransfers.forEachIndexed { idx, transfer ->
                                    if (idx > 0) CardRowDivider()
                                    val counterpartyId = if (transfer.fromMemberId == trip.identityMemberId) {
                                        transfer.toMemberId
                                    } else {
                                        transfer.fromMemberId
                                    }
                                    val counterparty = membersById[counterpartyId]
                                    val amountColor = when {
                                        transfer.currentUserIsPayer -> c.debt
                                        transfer.involvesCurrentUser -> c.primary
                                        else -> c.ink
                                    }
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clickable { onSettleTransfer(transfer) }
                                            .padding(horizontal = 14.dp, vertical = 12.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        if (counterparty != null) {
                                            MemberAvatar(
                                                initials = counterparty.initials,
                                                colorTheme = counterparty.avatarColorKey,
                                                size = 36.dp,
                                                avatarPhotoPath = counterparty.avatarPhotoPath
                                            )
                                        } else {
                                            CategoryTile(
                                                iconKey = IconKey.TRANSFER,
                                                colorTheme = GroupThemeColor.MINT,
                                                size = 36.dp,
                                                cornerRadius = 11.dp,
                                                iconSize = 18.dp
                                            )
                                        }
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = formatTransferHeadline(transfer, trip.identityMemberId),
                                                fontSize = 14.sp,
                                                fontWeight = FontWeight.SemiBold,
                                                color = c.ink,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Text(
                                                text = CurrencyFormatter.format(transfer.amountCents, transfer.currency),
                                                fontSize = 14.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = amountColor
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
                    }
                }

                if (recordedSettlements.isNotEmpty()) {
                    Text(
                        text = "Recorded settlements (${recordedSettlements.size})",
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = c.muted
                    )
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = c.bg,
                        border = BorderStroke(1.dp, c.line),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column {
                            recordedSettlements.forEachIndexed { idx, item ->
                                if (idx > 0) CardRowDivider()
                                val (monthStr, dayStr) = TripDateFormatter.formatMonthAndDay(item.createdAtEpochMs)
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable { onClickSettlementActivity(item) }
                                        .padding(horizontal = 14.dp, vertical = 11.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    CategoryTile(
                                        iconKey = IconKey.CHECK,
                                        colorTheme = GroupThemeColor.MINT,
                                        size = 34.dp,
                                        cornerRadius = 10.dp,
                                        iconSize = 16.dp
                                    )
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = item.paidByLabel,
                                            fontSize = 14.sp,
                                            fontWeight = FontWeight.Medium,
                                            color = c.ink,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = "$monthStr $dayStr",
                                            fontSize = 12.sp,
                                            color = c.muted
                                        )
                                    }
                                    Text(
                                        text = CurrencyFormatter.format(item.totalAmountCents, item.currency),
                                        fontSize = 14.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = c.primary
                                    )
                                }
                            }
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    when {
                        options.isTripSettled && options.canReopenTrip -> {
                            ShareMigoButton(
                                text = "Reopen trip",
                                isSecondary = true,
                                onClick = onReopenTrip,
                                modifier = Modifier.weight(1f)
                            )
                            ShareMigoButton(
                                text = "Close",
                                onClick = onDismiss,
                                modifier = Modifier.weight(1f)
                            )
                        }
                        options.isTripSettled && trip.members.size > 1 -> {
                            ShareMigoButton(
                                text = "Custom payment",
                                isSecondary = true,
                                onClick = { onSettleTransfer(null) },
                                modifier = Modifier.weight(1f)
                            )
                            ShareMigoButton(
                                text = "Close",
                                onClick = onDismiss,
                                modifier = Modifier.weight(1f)
                            )
                        }
                        options.isTripSettled -> {
                            ShareMigoButton(
                                text = "Close",
                                onClick = onDismiss,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                        trip.members.size > 1 -> {
                            ShareMigoButton(
                                text = "Custom payment",
                                isSecondary = true,
                                onClick = { onSettleTransfer(null) },
                                modifier = Modifier.weight(1f)
                            )
                            ShareMigoButton(
                                text = "Close",
                                isSecondary = true,
                                onClick = onDismiss,
                                modifier = Modifier.weight(1f)
                            )
                        }
                        else -> {
                            ShareMigoButton(
                                text = "Close",
                                isSecondary = true,
                                onClick = onDismiss,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }
                }
            }
        }
    }

    if (showSettleMyPartConfirm) {
        val summaryLines = options.myTransfers.joinToString("\n") { t ->
            "• ${formatTransferHeadline(t, trip.identityMemberId)}: ${CurrencyFormatter.format(t.amountCents, t.currency)}"
        }
        val extraNote = if (options.otherTransfers.isNotEmpty()) {
            "\n\nOther members' remaining balances will stay open until they settle their part or the whole trip is settled."
        } else {
            ""
        }
        AlertDialog(
            onDismissRequest = { showSettleMyPartConfirm = false },
            containerColor = c.card,
            title = {
                Text(
                    text = "Settle your part?",
                    color = c.ink,
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Text(
                    text = "This confirms that your remaining payment(s) have been sorted out outside this app. Settlement entries will be added to the trip expenses so your balance becomes zero:\n\n$summaryLines$extraNote",
                    color = c.muted
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showSettleMyPartConfirm = false
                        onSettleMyPart()
                    }
                ) {
                    Text("Settle my part", color = c.primary, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showSettleMyPartConfirm = false }) {
                    Text("Cancel", color = c.muted)
                }
            }
        )
    }

    if (showSettleWholeTripConfirm) {
        val remainingText = if (detail.suggestedTransfers.isNotEmpty()) {
            val lines = detail.suggestedTransfers.joinToString("\n") { t ->
                "• ${formatTransferHeadline(t, trip.identityMemberId)}: ${CurrencyFormatter.format(t.amountCents, t.currency)}"
            }
            "\n\nSettlement entries will be added to the trip expenses so everyone's balance becomes zero:\n\n$lines"
        } else {
            ""
        }
        AlertDialog(
            onDismissRequest = { showSettleWholeTripConfirm = false },
            containerColor = c.card,
            title = {
                Text(
                    text = "Settle whole trip?",
                    color = c.ink,
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Text(
                    text = "Settling this trip means all remaining payments have been sorted out outside this app and the trip is ready to be settled.$remainingText",
                    color = c.muted
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showSettleWholeTripConfirm = false
                        onSettleWholeTrip()
                    }
                ) {
                    Text("Settle trip", color = c.primary, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showSettleWholeTripConfirm = false }) {
                    Text("Cancel", color = c.muted)
                }
            }
        )
    }

    pendingConvertRates?.let { rates ->
        val foreignCount = detail.activities.count { it.currency != currency }
        val rateLines = foreignCurrencies.joinToString("\n") { fromCur ->
            "• ${CurrencyConverter.formatRate(fromCur, currency, rates)}"
        }
        val sourceLabel = if (rates.isFallback) rates.date else "ECB rates · ${rates.date}"
        AlertDialog(
            onDismissRequest = { pendingConvertRates = null },
            containerColor = c.card,
            title = {
                Text(
                    text = "Convert all to ${currency.code}?",
                    color = c.ink,
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Text(
                    text = "$foreignCount ${if (foreignCount == 1) "entry" else "entries"} will be converted to ${currency.code} ($sourceLabel):\n\n$rateLines",
                    color = c.muted
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        pendingConvertRates = null
                        onConvertTripToCurrency(currency, rates)
                        onDismiss()
                    }
                ) {
                    Text("Convert all", color = c.primary, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingConvertRates = null }) {
                    Text("Cancel", color = c.muted)
                }
            }
        )
    }
}
