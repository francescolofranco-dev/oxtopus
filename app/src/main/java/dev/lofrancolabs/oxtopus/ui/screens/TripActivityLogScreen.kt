package dev.lofrancolabs.oxtopus.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.lofrancolabs.oxtopus.domain.CurrencyFormatter
import dev.lofrancolabs.oxtopus.domain.TripActivityLogHelper
import dev.lofrancolabs.oxtopus.model.ActivityItemUiModel
import dev.lofrancolabs.oxtopus.model.GroupDetailUiModel
import dev.lofrancolabs.oxtopus.model.GroupThemeColor
import dev.lofrancolabs.oxtopus.model.TripActivityEventType
import dev.lofrancolabs.oxtopus.model.TripActivityFilter
import dev.lofrancolabs.oxtopus.model.TripActivityLogUiModel
import dev.lofrancolabs.oxtopus.ui.components.CardListContainer
import dev.lofrancolabs.oxtopus.ui.components.CardRowDivider
import dev.lofrancolabs.oxtopus.ui.components.themeTileColors
import dev.lofrancolabs.oxtopus.ui.icons.ShareMigoIcons
import dev.lofrancolabs.oxtopus.ui.theme.ShareMigoTheme

@Composable
fun TripActivityLogScreen(
    detail: GroupDetailUiModel,
    onBack: () -> Unit,
    onClickExpense: (ActivityItemUiModel) -> Unit,
    modifier: Modifier = Modifier
) {
    val c = ShareMigoTheme.colors
    val trip = detail.summary
    var selectedFilter by remember { mutableStateOf(TripActivityFilter.ALL) }

    val activitiesById = remember(detail.activities) {
        detail.activities.associateBy { it.id }
    }
    val filteredLogs = remember(detail.activityLogs, selectedFilter) {
        TripActivityLogHelper.filterLogs(detail.activityLogs, selectedFilter)
    }
    val daySections = remember(filteredLogs) {
        TripActivityLogHelper.groupByDay(filteredLogs)
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .statusBarsPadding()
            .padding(bottom = 32.dp)
    ) {
        // Header row matching TripSettingsScreen
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Surface(
                shape = CircleShape,
                color = c.card,
                border = BorderStroke(1.dp, c.line),
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .clickable(onClick = onBack)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = ShareMigoIcons.ArrowLeft,
                        contentDescription = "Back",
                        tint = c.ink,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = "Activity log",
                    fontSize = 21.sp,
                    fontWeight = FontWeight.Bold,
                    color = c.ink,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                val countWord = if (detail.activityLogs.size == 1) "event" else "events"
                Text(
                    text = "${trip.name} · ${detail.activityLogs.size} $countWord",
                    fontSize = 13.sp,
                    color = c.muted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        // Category filter pills
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 18.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            TripActivityFilter.entries.forEach { filter ->
                val selected = filter == selectedFilter
                Surface(
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .clickable { selectedFilter = filter },
                    shape = RoundedCornerShape(50),
                    color = if (selected) c.primary else c.card,
                    border = if (selected) null else BorderStroke(1.dp, c.line)
                ) {
                    Text(
                        text = filter.label,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = if (selected) c.onPrimary else c.ink,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
                    )
                }
            }
        }

        if (daySections.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 18.dp, vertical = 18.dp)
            ) {
                CardListContainer {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(22.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(44.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(c.mint),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = ShareMigoIcons.Activity,
                                contentDescription = null,
                                tint = c.primary,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                        Text(
                            text = if (selectedFilter == TripActivityFilter.ALL) {
                                "No activity yet"
                            } else {
                                "No ${selectedFilter.label.lowercase()} activity yet"
                            },
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold,
                            color = c.ink
                        )
                        Text(
                            text = "Expenses, edits, settlements, members, and settings changes in ${trip.name} will show up here.",
                            fontSize = 13.sp,
                            lineHeight = 18.sp,
                            color = c.muted
                        )
                    }
                }
            }
        } else {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 18.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                daySections.forEach { section ->
                    Text(
                        text = section.label.uppercase(),
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 0.8.sp,
                        color = c.muted,
                        modifier = Modifier.padding(top = 14.dp, bottom = 4.dp, start = 4.dp)
                    )
                    CardListContainer(cornerRadius = 18.dp) {
                        section.items.forEachIndexed { idx, log ->
                            if (idx > 0) CardRowDivider()
                            val linkedExpense = log.relatedExpenseId?.let { activitiesById[it] }
                            TripActivityLogRow(
                                log = log,
                                fallbackCurrency = trip.currency,
                                canOpenExpense = linkedExpense != null,
                                onClick = linkedExpense?.let { exp -> { onClickExpense(exp) } }
                            )
                        }
                    }
                }
                Spacer(modifier = Modifier.height(12.dp))
            }
        }
    }
}

@Composable
private fun TripActivityLogRow(
    log: TripActivityLogUiModel,
    fallbackCurrency: dev.lofrancolabs.oxtopus.model.CurrencyOption,
    canOpenExpense: Boolean,
    onClick: (() -> Unit)?
) {
    val c = ShareMigoTheme.colors
    val (icon, tileBg, tileFg) = activityVisualStyle(log.eventType)
    val timeLabel = remember(log.createdAtEpochMs) {
        TripActivityLogHelper.formatTime(log.createdAtEpochMs)
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(horizontal = 14.dp, vertical = 13.dp),
        verticalAlignment = Alignment.Top,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Box(
            modifier = Modifier
                .size(38.dp)
                .clip(RoundedCornerShape(11.dp))
                .background(tileBg),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = tileFg,
                modifier = Modifier.size(18.dp)
            )
        }

        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            Text(
                text = log.headline,
                fontSize = 14.sp,
                lineHeight = 19.sp,
                fontWeight = FontWeight.SemiBold,
                color = c.ink,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            if (log.detail.isNotBlank()) {
                Text(
                    text = log.detail,
                    fontSize = 12.5.sp,
                    lineHeight = 17.sp,
                    color = c.muted,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis
                )
            }
            val metaText = if (canOpenExpense) "$timeLabel · View expense" else timeLabel
            Text(
                text = metaText,
                fontSize = 11.5.sp,
                color = if (canOpenExpense) c.primary else c.muted,
                fontWeight = if (canOpenExpense) FontWeight.Medium else FontWeight.Normal
            )
        }

        val amount = log.amountCents
        if (amount != null && amount > 0L) {
            val resolvedCurrency = log.currency ?: fallbackCurrency
            val amountColor = when (log.eventType) {
                TripActivityEventType.EXPENSE_DELETED -> c.debt
                TripActivityEventType.SETTLEMENT_RECORDED -> c.primary
                else -> c.ink
            }
            Text(
                text = CurrencyFormatter.format(amount, resolvedCurrency),
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold,
                color = amountColor,
                modifier = Modifier.padding(top = 1.dp)
            )
        }
    }
}

@Composable
private fun activityVisualStyle(eventType: TripActivityEventType): Triple<ImageVector, Color, Color> {
    val c = ShareMigoTheme.colors
    return when (eventType) {
        TripActivityEventType.EXPENSE_ADDED -> {
            val (bg, fg) = themeTileColors(GroupThemeColor.MINT)
            Triple(ShareMigoIcons.Receipt, bg, fg)
        }
        TripActivityEventType.EXPENSE_UPDATED -> {
            val (bg, fg) = themeTileColors(GroupThemeColor.SKY)
            Triple(ShareMigoIcons.Edit, bg, fg)
        }
        TripActivityEventType.EXPENSE_DELETED -> {
            val (bg, _) = themeTileColors(GroupThemeColor.CORAL)
            Triple(ShareMigoIcons.Trash, bg, c.debt)
        }
        TripActivityEventType.SETTLEMENT_RECORDED -> {
            val (bg, fg) = themeTileColors(GroupThemeColor.MINT)
            Triple(ShareMigoIcons.Transfer, bg, fg)
        }
        TripActivityEventType.TRIP_SETTLED -> {
            val (bg, fg) = themeTileColors(GroupThemeColor.MINT)
            Triple(ShareMigoIcons.Check, bg, fg)
        }
        TripActivityEventType.TRIP_REOPENED -> {
            val (bg, fg) = themeTileColors(GroupThemeColor.SAND)
            Triple(ShareMigoIcons.RotateLeft, bg, fg)
        }
        TripActivityEventType.MEMBER_JOINED -> {
            val (bg, fg) = themeTileColors(GroupThemeColor.MINT)
            Triple(ShareMigoIcons.UserPlus, bg, fg)
        }
        TripActivityEventType.MEMBER_REMOVED,
        TripActivityEventType.MEMBER_LEFT -> {
            val (bg, _) = themeTileColors(GroupThemeColor.CORAL)
            Triple(ShareMigoIcons.LogOut, bg, c.debt)
        }
        TripActivityEventType.TRIP_CREATED -> {
            val (bg, fg) = themeTileColors(GroupThemeColor.MINT)
            Triple(ShareMigoIcons.Plane, bg, fg)
        }
        TripActivityEventType.TRIP_UPDATED -> {
            val (bg, fg) = themeTileColors(GroupThemeColor.LILAC)
            Triple(ShareMigoIcons.Settings, bg, fg)
        }
        TripActivityEventType.CURRENCY_CONVERTED -> {
            val (bg, fg) = themeTileColors(GroupThemeColor.LILAC)
            Triple(ShareMigoIcons.Transfer, bg, fg)
        }
    }
}
