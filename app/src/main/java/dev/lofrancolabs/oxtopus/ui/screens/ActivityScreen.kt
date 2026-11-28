package dev.lofrancolabs.oxtopus.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.text.BasicTextField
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
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.lofrancolabs.oxtopus.model.ActivityFilter
import dev.lofrancolabs.oxtopus.model.ActivityItemUiModel
import dev.lofrancolabs.oxtopus.model.ShareMigoUiState
import dev.lofrancolabs.oxtopus.ui.components.ActivityRowItem
import dev.lofrancolabs.oxtopus.ui.components.CardListContainer
import dev.lofrancolabs.oxtopus.ui.components.CardRowDivider
import dev.lofrancolabs.oxtopus.ui.components.ScreenHeader
import dev.lofrancolabs.oxtopus.ui.components.SectionHeader
import dev.lofrancolabs.oxtopus.ui.icons.ShareMigoIcons
import dev.lofrancolabs.oxtopus.ui.theme.ShareMigoTheme

@Composable
fun ActivityScreen(
    uiState: ShareMigoUiState,
    onClickActivity: (ActivityItemUiModel) -> Unit,
    modifier: Modifier = Modifier
) {
    val c = ShareMigoTheme.colors
    var query by rememberSaveable { mutableStateOf("") }
    var activeFilter by rememberSaveable { mutableStateOf(ActivityFilter.ALL) }

    val filtered = uiState.allActivities.filter { item ->
        val matchesQuery = query.isBlank() ||
            item.description.contains(query, ignoreCase = true) ||
            item.groupName.contains(query, ignoreCase = true) ||
            item.paidByName.contains(query, ignoreCase = true)

        val matchesFilter = when (activeFilter) {
            ActivityFilter.ALL -> true
            ActivityFilter.EXPENSES -> !item.isSettlement
            ActivityFilter.SETTLEMENTS -> item.isSettlement
            ActivityFilter.OWED_TO_YOU -> item.currentUserDeltaCents > 0L
            ActivityFilter.YOU_OWE -> item.currentUserDeltaCents < 0L
        }
        matchesQuery && matchesFilter
    }

    Column(modifier = modifier.fillMaxWidth()) {
        ScreenHeader(
            eyebrow = "Stay in the loop",
            title = "Activity",
            subtitle = "All your shared expenses in one place."
        )

        Spacer(modifier = Modifier.height(18.dp))

        // Search box
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(15.dp),
            color = c.card,
            border = BorderStroke(1.dp, c.line)
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(
                    imageVector = ShareMigoIcons.Search,
                    contentDescription = "Search",
                    tint = c.muted,
                    modifier = Modifier.size(18.dp)
                )
                BasicTextField(
                    value = query,
                    onValueChange = { query = it },
                    singleLine = true,
                    textStyle = TextStyle(
                        color = c.ink,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Medium
                    ),
                    cursorBrush = SolidColor(c.primary),
                    modifier = Modifier.weight(1f),
                    decorationBox = { innerTextField ->
                        if (query.isEmpty()) {
                            Text(
                                text = "Search expenses, groups or friends…",
                                color = c.muted,
                                fontSize = 14.sp
                            )
                        }
                        innerTextField()
                    }
                )
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        // Filter chips
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            ActivityFilter.entries.forEach { filter ->
                val selected = filter == activeFilter
                Surface(
                    modifier = Modifier
                        .clip(RoundedCornerShape(12.dp))
                        .clickable { activeFilter = filter },
                    shape = RoundedCornerShape(12.dp),
                    color = if (selected) c.mint else c.card,
                    border = BorderStroke(1.dp, if (selected) c.primary.copy(alpha = 0.35f) else c.line)
                ) {
                    Text(
                        text = filter.label,
                        color = if (selected) c.primary else c.muted,
                        fontWeight = if (selected) FontWeight.Bold else FontWeight.SemiBold,
                        fontSize = 13.sp,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                    )
                }
            }
        }

        SectionHeader(title = "Transactions")

        CardListContainer {
            if (filtered.isEmpty()) {
                Text(
                    text = if (uiState.allActivities.isEmpty()) {
                        "No transactions recorded yet."
                    } else {
                        "No transactions match your search or filter."
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = c.muted,
                    modifier = Modifier.padding(24.dp)
                )
            } else {
                filtered.forEachIndexed { index, item ->
                    if (index > 0) CardRowDivider()
                    ActivityRowItem(
                        item = item,
                        currency = uiState.preferences.currency,
                        onClick = { onClickActivity(item) }
                    )
                }
            }
        }
    }
}
