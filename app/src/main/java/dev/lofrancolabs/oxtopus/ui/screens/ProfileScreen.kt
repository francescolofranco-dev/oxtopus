package dev.lofrancolabs.oxtopus.ui.screens

import android.content.Intent
import android.net.Uri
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
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.lofrancolabs.oxtopus.domain.CurrencyFormatter
import dev.lofrancolabs.oxtopus.model.CurrencyOption
import dev.lofrancolabs.oxtopus.model.GroupThemeColor
import dev.lofrancolabs.oxtopus.model.ShareMigoUiState
import dev.lofrancolabs.oxtopus.model.ThemeMode
import dev.lofrancolabs.oxtopus.ui.components.CardListContainer
import dev.lofrancolabs.oxtopus.ui.components.CardRowDivider
import dev.lofrancolabs.oxtopus.ui.components.MemberAvatar
import dev.lofrancolabs.oxtopus.ui.components.ScreenHeader
import dev.lofrancolabs.oxtopus.ui.components.SectionHeader
import dev.lofrancolabs.oxtopus.ui.components.ShareMigoButton
import dev.lofrancolabs.oxtopus.ui.components.SoftPillBadge
import dev.lofrancolabs.oxtopus.ui.icons.ShareMigoIcons
import dev.lofrancolabs.oxtopus.ui.theme.ShareMigoTheme

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ProfileScreen(
    uiState: ShareMigoUiState,
    onUpdateName: (String) -> Unit,
    onUpdateCurrency: (CurrencyOption) -> Unit,
    onUpdateTheme: (ThemeMode) -> Unit,
    onToggleSimplifyDebts: (Boolean) -> Unit,
    onAddFriend: (String, GroupThemeColor) -> Unit,
    onResetDemoData: () -> Unit,
    modifier: Modifier = Modifier
) {
    val c = ShareMigoTheme.colors
    val context = LocalContext.current
    val prefs = uiState.preferences

    var showNameDialog by remember { mutableStateOf(false) }
    var showCurrencyDialog by remember { mutableStateOf(false) }
    var showThemeDialog by remember { mutableStateOf(false) }
    var showAddFriendDialog by remember { mutableStateOf(false) }
    var showResetConfirm by remember { mutableStateOf(false) }

    Column(modifier = modifier.fillMaxWidth()) {
        ScreenHeader(
            eyebrow = "Your space",
            title = "Profile",
            subtitle = "Make Oxtopus yours."
        )

        SectionHeader(title = "Preferences")

        CardListContainer {
            PreferenceRow(
                title = "Currency",
                subtitle = prefs.currency.displayName,
                trailingText = "Change",
                onClick = { showCurrencyDialog = true }
            )
            CardRowDivider()
            PreferenceRow(
                title = "Appearance",
                subtitle = prefs.themeMode.label,
                trailingText = "Change",
                onClick = { showThemeDialog = true }
            )
            CardRowDivider()
            PreferenceRow(
                title = "Default name",
                subtitle = prefs.userName,
                trailingText = "Edit",
                onClick = { showNameDialog = true }
            )
            CardRowDivider()
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Simplify group debts",
                        fontWeight = FontWeight.Bold,
                        fontSize = 14.sp,
                        color = c.ink
                    )
                    Text(
                        text = "Minimize transfers across group members",
                        style = MaterialTheme.typography.bodySmall,
                        color = c.muted
                    )
                }
                Switch(
                    checked = prefs.simplifyDebts,
                    onCheckedChange = onToggleSimplifyDebts,
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = c.onPrimary,
                        checkedTrackColor = c.primary,
                        uncheckedThumbColor = c.muted,
                        uncheckedTrackColor = c.bg
                    )
                )
            }
            CardRowDivider()
            PreferenceRow(
                title = "Privacy policy",
                subtitle = "Offline-first · lofrancolabs.dev/privacy.html",
                trailingText = "Open",
                onClick = {
                    val intent = Intent(
                        Intent.ACTION_VIEW,
                        Uri.parse("https://lofrancolabs.dev/privacy.html")
                    )
                    context.startActivity(intent)
                }
            )
        }

        SectionHeader(
            title = "Friends",
            actionLabel = "+ Add friend",
            onAction = { showAddFriendDialog = true }
        )

        val friends = uiState.friendBalances
        CardListContainer {
            if (friends.isEmpty()) {
                Text(
                    text = "No friends added yet.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = c.muted,
                    modifier = Modifier.padding(20.dp)
                )
            } else {
                friends.forEachIndexed { index, fb ->
                    if (index > 0) CardRowDivider()
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        MemberAvatar(
                            initials = fb.member.initials,
                            colorTheme = fb.member.avatarColorKey,
                            size = 38.dp
                        )
                        Text(
                            text = fb.member.name,
                            fontWeight = FontWeight.Bold,
                            fontSize = 14.sp,
                            color = c.ink,
                            modifier = Modifier.weight(1f)
                        )
                        Text(
                            text = if (fb.netBalanceCents == 0L) {
                                "Settled"
                            } else {
                                CurrencyFormatter.formatSigned(fb.netBalanceCents, prefs.currency)
                            },
                            fontWeight = FontWeight.Bold,
                            fontSize = 13.sp,
                            color = when {
                                fb.netBalanceCents > 0L -> c.primary
                                fb.netBalanceCents < 0L -> c.debt
                                else -> c.muted
                            }
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(20.dp))

        ShareMigoButton(
            text = "Reset sample data",
            icon = ShareMigoIcons.Transfer,
            isSecondary = true,
            onClick = { showResetConfirm = true },
            modifier = Modifier.fillMaxWidth()
        )

        Spacer(modifier = Modifier.height(14.dp))
        Text(
            text = "No login or account required · Local & link-shared",
            style = MaterialTheme.typography.labelSmall,
            color = c.muted,
            modifier = Modifier.align(Alignment.CenterHorizontally)
        )
    }

    if (showNameDialog) {
        var nameInput by remember { mutableStateOf(prefs.userName) }
        AlertDialog(
            onDismissRequest = { showNameDialog = false },
            containerColor = c.card,
            title = { Text("Your display name", color = c.ink, fontWeight = FontWeight.Bold) },
            text = {
                OutlinedTextField(
                    value = nameInput,
                    onValueChange = { nameInput = it },
                    label = { Text("Name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        if (nameInput.isNotBlank()) {
                            onUpdateName(nameInput.trim())
                            showNameDialog = false
                        }
                    }
                ) { Text("Save", color = c.primary, fontWeight = FontWeight.Bold) }
            },
            dismissButton = {
                TextButton(onClick = { showNameDialog = false }) {
                    Text("Cancel", color = c.muted)
                }
            }
        )
    }

    if (showCurrencyDialog) {
        AlertDialog(
            onDismissRequest = { showCurrencyDialog = false },
            containerColor = c.card,
            title = { Text("Select currency", color = c.ink, fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    CurrencyOption.entries.forEach { option ->
                        val selected = option == prefs.currency
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .clickable {
                                    onUpdateCurrency(option)
                                    showCurrencyDialog = false
                                },
                            shape = RoundedCornerShape(12.dp),
                            color = if (selected) c.mint else c.bg,
                            border = BorderStroke(1.dp, if (selected) c.primary else c.line)
                        ) {
                            Row(
                                modifier = Modifier.padding(14.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(option.displayName, color = c.ink, fontWeight = FontWeight.SemiBold)
                                Text(option.symbol.trim(), color = c.primary, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showCurrencyDialog = false }) {
                    Text("Close", color = c.muted)
                }
            }
        )
    }

    if (showThemeDialog) {
        AlertDialog(
            onDismissRequest = { showThemeDialog = false },
            containerColor = c.card,
            title = { Text("Appearance", color = c.ink, fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    ThemeMode.entries.forEach { mode ->
                        val selected = mode == prefs.themeMode
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .clickable {
                                    onUpdateTheme(mode)
                                    showThemeDialog = false
                                },
                            shape = RoundedCornerShape(12.dp),
                            color = if (selected) c.mint else c.bg,
                            border = BorderStroke(1.dp, if (selected) c.primary else c.line)
                        ) {
                            Row(
                                modifier = Modifier.padding(14.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(mode.label, color = c.ink, fontWeight = FontWeight.SemiBold)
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
                TextButton(onClick = { showThemeDialog = false }) {
                    Text("Close", color = c.muted)
                }
            }
        )
    }

    if (showAddFriendDialog) {
        var friendName by remember { mutableStateOf("") }
        var selectedColor by remember { mutableStateOf(GroupThemeColor.MINT) }
        AlertDialog(
            onDismissRequest = { showAddFriendDialog = false },
            containerColor = c.card,
            title = { Text("Add a friend", color = c.ink, fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    OutlinedTextField(
                        value = friendName,
                        onValueChange = { friendName = it },
                        label = { Text("Friend name") },
                        placeholder = { Text("Elena Vance") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Text("Badge color", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = c.muted)
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        GroupThemeColor.entries.forEach { colorOption ->
                            val selected = colorOption == selectedColor
                            SoftPillBadge(
                                text = colorOption.label,
                                containerColor = if (selected) c.mint else c.bg,
                                contentColor = if (selected) c.primary else c.muted,
                                onClick = { selectedColor = colorOption }
                            )
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        if (friendName.isNotBlank()) {
                            onAddFriend(friendName.trim(), selectedColor)
                            showAddFriendDialog = false
                        }
                    }
                ) { Text("Add", color = c.primary, fontWeight = FontWeight.Bold) }
            },
            dismissButton = {
                TextButton(onClick = { showAddFriendDialog = false }) {
                    Text("Cancel", color = c.muted)
                }
            }
        )
    }

    if (showResetConfirm) {
        AlertDialog(
            onDismissRequest = { showResetConfirm = false },
            containerColor = c.card,
            title = { Text("Reset sample data?", color = c.ink, fontWeight = FontWeight.Bold) },
            text = {
                Text(
                    "This restores the initial Lisbon & Roommates demo groups, balances, and expenses.",
                    color = c.muted
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        onResetDemoData()
                        showResetConfirm = false
                    }
                ) { Text("Reset", color = c.debt, fontWeight = FontWeight.Bold) }
            },
            dismissButton = {
                TextButton(onClick = { showResetConfirm = false }) {
                    Text("Cancel", color = c.muted)
                }
            }
        )
    }
}

@Composable
private fun PreferenceRow(
    title: String,
    subtitle: String,
    trailingText: String,
    onClick: () -> Unit
) {
    val c = ShareMigoTheme.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(16.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                fontWeight = FontWeight.Bold,
                fontSize = 14.sp,
                color = c.ink
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = c.muted
            )
        }
        Text(
            text = trailingText,
            color = c.primary,
            fontWeight = FontWeight.SemiBold,
            fontSize = 13.sp
        )
    }
}
