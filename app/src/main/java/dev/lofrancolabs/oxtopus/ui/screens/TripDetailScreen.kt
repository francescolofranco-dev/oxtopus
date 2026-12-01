package dev.lofrancolabs.oxtopus.ui.screens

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
import androidx.compose.foundation.layout.aspectRatio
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
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import dev.lofrancolabs.oxtopus.domain.CurrencyFormatter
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
import dev.lofrancolabs.oxtopus.ui.components.rememberLocalPhotoBitmap
import dev.lofrancolabs.oxtopus.ui.icons.ShareMigoIcons
import dev.lofrancolabs.oxtopus.ui.theme.ShareMigoTheme

@Composable
fun TripDetailScreen(
    detail: GroupDetailUiModel,
    onBack: () -> Unit,
    onAddExpense: () -> Unit,
    onShareTrip: () -> Unit,
    onOpenTripSettings: () -> Unit,
    onSettleTransfer: (SuggestedTransfer) -> Unit,
    onClickActivity: (ActivityItemUiModel) -> Unit,
    onClickMember: (Member) -> Unit,
    modifier: Modifier = Modifier
) {
    val c = ShareMigoTheme.colors
    val trip = detail.summary
    val currency = trip.currency
    var showTripPhotoLightbox by remember { mutableStateOf(false) }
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
                .then(
                    if (tripPhotoBitmap != null) {
                        Modifier.clickable { showTripPhotoLightbox = true }
                    } else {
                        Modifier
                    }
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
                trip.members.size <= 1 -> {
                    if (trip.totalSpentCents > 0L) {
                        Text(
                            text = buildAnnotatedString {
                                withStyle(SpanStyle(color = c.ink)) {
                                    append("Total trip spend ")
                                }
                                withStyle(SpanStyle(color = c.primary, fontWeight = FontWeight.Bold)) {
                                    append(CurrencyFormatter.format(trip.totalSpentCents, currency))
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
                                    append(CurrencyFormatter.format(t.amountCents, currency))
                                }
                            } else {
                                withStyle(SpanStyle(color = c.ink)) {
                                    append("${TripDateFormatter.shortMemberName(t.fromMemberName)} owes you ")
                                }
                                withStyle(SpanStyle(color = c.primary, fontWeight = FontWeight.Bold)) {
                                    append(CurrencyFormatter.format(t.amountCents, currency))
                                }
                            }
                        },
                        fontSize = 18.sp,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.clickable { onSettleTransfer(t) }
                    )
                }

                userTransfers.size > 1 -> {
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
                    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        userTransfers.take(4).forEach { transfer ->
                            Text(
                                text = buildAnnotatedString {
                                    if (transfer.currentUserIsPayer) {
                                        withStyle(SpanStyle(color = c.muted)) {
                                            append("You owe ${TripDateFormatter.shortMemberName(transfer.toMemberName)} ")
                                        }
                                        withStyle(SpanStyle(color = c.debt, fontWeight = FontWeight.SemiBold)) {
                                            append(CurrencyFormatter.format(transfer.amountCents, currency))
                                        }
                                    } else {
                                        withStyle(SpanStyle(color = c.muted)) {
                                            append("${TripDateFormatter.shortMemberName(transfer.fromMemberName)} owes you ")
                                        }
                                        withStyle(SpanStyle(color = c.primary, fontWeight = FontWeight.SemiBold)) {
                                            append(CurrencyFormatter.format(transfer.amountCents, currency))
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
                                text = "${TripDateFormatter.shortMemberName(firstOther.fromMemberName)} owes ${TripDateFormatter.shortMemberName(firstOther.toMemberName)} ${CurrencyFormatter.format(firstOther.amountCents, currency)}",
                                fontSize = 13.sp,
                                color = c.muted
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

        // Horizontal scrollable pill action bar (Settle up, Invite friends, Totals, People)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 18.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (detail.suggestedTransfers.isNotEmpty()) {
                val firstTransfer = detail.suggestedTransfers.firstOrNull { it.involvesCurrentUser }
                    ?: detail.suggestedTransfers.first()
                ActionPillChip(
                    label = "Settle up",
                    filled = true,
                    onClick = { onSettleTransfer(firstTransfer) }
                )
                ActionPillChip(
                    label = "Invite friends",
                    filled = false,
                    onClick = onShareTrip
                )
            } else {
                ActionPillChip(
                    label = "Invite friends",
                    filled = true,
                    onClick = onShareTrip
                )
            }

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
                        currency = currency,
                        identityMemberId = trip.identityMemberId,
                        onClick = { onClickActivity(item) }
                    )
                }
            }
        }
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

    if (showTripPhotoLightbox && tripPhotoBitmap != null) {
        Dialog(
            onDismissRequest = { showTripPhotoLightbox = false },
            properties = DialogProperties(usePlatformDefaultWidth = false)
        ) {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp),
                shape = RoundedCornerShape(26.dp),
                color = c.card
            ) {
                Column(
                    modifier = Modifier.padding(20.dp),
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
                        contentDescription = "${trip.name} cover photo",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .fillMaxWidth()
                            .aspectRatio(1.6f)
                            .clip(RoundedCornerShape(20.dp))
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        ShareMigoButton(
                            text = "Trip settings",
                            isSecondary = true,
                            onClick = {
                                showTripPhotoLightbox = false
                                onOpenTripSettings()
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
private fun SplitwiseExpenseRow(
    item: ActivityItemUiModel,
    currency: CurrencyOption,
    identityMemberId: Long,
    onClick: () -> Unit
) {
    val c = ShareMigoTheme.colors
    val (monthStr, dayStr) = TripDateFormatter.formatMonthAndDay(item.createdAtEpochMs)

    Row(
        modifier = Modifier
            .fillMaxWidth()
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
            iconKey = if (item.isSettlement) IconKey.CHECK else IconKey.RECEIPT,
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
    val yourShareCents = nonSettlement.sumOf { activity ->
        activity.shares
            .filter { it.member.id == trip.identityMemberId }
            .sumOf { it.owedAmountCents }
    }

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
                        TotalSummaryRow("Total trip spend", CurrencyFormatter.format(trip.totalSpentCents, currency), c.ink)
                        HorizontalDivider(color = c.line)
                        TotalSummaryRow("Total you paid for", CurrencyFormatter.format(trip.youPaidCents, currency), c.primary)
                        HorizontalDivider(color = c.line)
                        TotalSummaryRow("Your total share", CurrencyFormatter.format(yourShareCents, currency), c.ink)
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
                                    if (member.firstName.equals("You", ignoreCase = true)) "You" else "You (${member.firstName})"
                                } else {
                                    member.name
                                }
                                val balColor = when {
                                    bal > 0L -> c.primary
                                    bal < 0L -> c.debt
                                    else -> c.muted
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
                                        text = if (bal == 0L) "Settled" else CurrencyFormatter.formatSigned(bal, currency),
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
                                if (member.firstName.equals("You", ignoreCase = true)) "You" else "You (${member.firstName})"
                            } else {
                                member.name
                            }
                            val balColor = when {
                                bal > 0L -> c.primary
                                bal < 0L -> c.debt
                                else -> c.muted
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
                                    text = if (bal == 0L) "Settled" else CurrencyFormatter.formatSigned(bal, currency),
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
