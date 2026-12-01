package dev.lofrancolabs.oxtopus.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import dev.lofrancolabs.oxtopus.domain.CurrencyFormatter
import dev.lofrancolabs.oxtopus.domain.TripActionCheck
import dev.lofrancolabs.oxtopus.domain.TripAdminRules
import dev.lofrancolabs.oxtopus.model.CurrencyOption
import dev.lofrancolabs.oxtopus.model.GroupDetailUiModel
import dev.lofrancolabs.oxtopus.model.GroupThemeColor
import dev.lofrancolabs.oxtopus.model.Member
import dev.lofrancolabs.oxtopus.ui.components.CategoryTile
import dev.lofrancolabs.oxtopus.ui.components.MemberAvatar
import dev.lofrancolabs.oxtopus.ui.components.ShareMigoButton
import dev.lofrancolabs.oxtopus.ui.components.SoftPillBadge
import dev.lofrancolabs.oxtopus.ui.dialogs.EditTripDetailsDialog
import dev.lofrancolabs.oxtopus.ui.icons.ShareMigoIcons
import dev.lofrancolabs.oxtopus.ui.theme.ShareMigoTheme

@Composable
fun TripSettingsScreen(
    detail: GroupDetailUiModel,
    allMembers: List<Member>,
    onBack: () -> Unit,
    onSaveTripDetails: (name: String, currency: CurrencyOption, customPhotoPath: String?) -> Unit,
    onAddNewMember: (name: String, avatarColor: GroupThemeColor) -> Unit,
    onAddExistingMember: (Long) -> Unit,
    onInviteViaLink: () -> Unit,
    onClickMember: (Member) -> Unit,
    onToggleSimplifyDebts: (Boolean) -> Unit,
    onSwitchIdentity: (Long) -> Unit,
    onLeaveTrip: () -> Unit,
    onDeleteTrip: () -> Unit,
    modifier: Modifier = Modifier
) {
    val c = ShareMigoTheme.colors
    val trip = detail.summary
    val currency = trip.currency

    var showEditDetailsDialog by remember { mutableStateOf(false) }
    var showAddPeopleDialog by remember { mutableStateOf(false) }
    var showLearnMoreDialog by remember { mutableStateOf(false) }
    var showSwitchIdentityDialog by remember { mutableStateOf(false) }
    var showLeaveConfirmDialog by remember { mutableStateOf(false) }
    var showDeleteConfirmDialog by remember { mutableStateOf(false) }
    var blockedNotice by remember { mutableStateOf<Pair<String, String>?>(null) }

    val orderedMembers = remember(trip.members, trip.identityMemberId) {
        trip.members.sortedWith(
            compareByDescending<Member> { it.id == trip.identityMemberId }
                .thenBy { it.name.lowercase() }
        )
    }

    val paidExpenseCountByMember = remember(detail.activities) {
        detail.activities
            .filterNot { it.isSettlement }
            .groupingBy { it.paidByMemberId }
            .eachCount()
    }

    val addableExistingMembers = remember(allMembers, trip.members) {
        val currentIds = trip.members.map { it.id }.toSet()
        allMembers.filter { it.id !in currentIds }
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(bottom = 32.dp)
    ) {
        // Top bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .clickable(onClick = onBack),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = ShareMigoIcons.ArrowLeft,
                    contentDescription = "Back",
                    tint = c.ink,
                    modifier = Modifier.size(22.dp)
                )
            }
            Text(
                text = "Trip settings",
                fontSize = 20.sp,
                fontWeight = FontWeight.SemiBold,
                color = c.ink
            )
        }

        // Compact Trip Header Card (edit photo, trip name, currency)
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp, vertical = 6.dp)
                .clip(RoundedCornerShape(16.dp))
                .clickable { showEditDetailsDialog = true },
            shape = RoundedCornerShape(16.dp),
            color = c.card,
            border = BorderStroke(1.dp, c.line)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                CategoryTile(
                    iconKey = trip.icon,
                    colorTheme = trip.colorTheme,
                    customPhotoPath = trip.customPhotoPath,
                    size = 46.dp,
                    cornerRadius = 13.dp,
                    iconSize = 22.dp
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = trip.name,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = c.ink,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "${currency.code} · ${trip.members.size} ${if (trip.members.size == 1) "person" else "people"}",
                        fontSize = 13.sp,
                        color = c.muted
                    )
                }
                Icon(
                    imageVector = ShareMigoIcons.Edit,
                    contentDescription = "Edit trip details",
                    tint = c.muted,
                    modifier = Modifier.size(18.dp)
                )
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        // Section: Trip members
        Text(
            text = "Trip members",
            fontSize = 13.sp,
            fontWeight = FontWeight.SemiBold,
            color = c.muted,
            modifier = Modifier.padding(horizontal = 18.dp, vertical = 6.dp)
        )

        SettingsActionRow(
            icon = ShareMigoIcons.UserPlus,
            iconTint = c.ink,
            label = "Add people to trip",
            labelColor = c.ink,
            onClick = { showAddPeopleDialog = true }
        )

        SettingsActionRow(
            icon = ShareMigoIcons.Link,
            iconTint = c.ink,
            label = "Invite via link",
            labelColor = c.ink,
            onClick = onInviteViaLink
        )

        orderedMembers.forEach { member ->
            val isSelf = member.id == trip.identityMemberId
            val displayName = if (isSelf) {
                if (member.name.equals("You", ignoreCase = true)) "You" else "${member.name} (you)"
            } else {
                member.name
            }
            val paidCount = paidExpenseCountByMember[member.id] ?: 0
            val subtitle = when {
                paidCount > 0 && isSelf -> "Admin · Paid $paidCount ${if (paidCount == 1) "expense" else "expenses"}"
                paidCount > 0 -> "Paid $paidCount ${if (paidCount == 1) "expense" else "expenses"}"
                isSelf -> "Admin"
                else -> "Trip member"
            }
            val balance = detail.memberBalances[member.id] ?: 0L

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onClickMember(member) }
                    .padding(horizontal = 18.dp, vertical = 11.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                MemberAvatar(
                    initials = member.initials,
                    colorTheme = member.avatarColorKey,
                    size = 40.dp,
                    avatarPhotoPath = member.avatarPhotoPath
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = displayName,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Medium,
                        color = c.ink,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = subtitle,
                        fontSize = 13.sp,
                        color = c.muted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                if (balance != 0L) {
                    Column(horizontalAlignment = Alignment.End) {
                        Text(
                            text = if (balance < 0L) "owes" else "gets back",
                            fontSize = 12.sp,
                            color = if (balance < 0L) c.debt else c.primary
                        )
                        Text(
                            text = CurrencyFormatter.format(kotlin.math.abs(balance), currency),
                            fontSize = 15.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = if (balance < 0L) c.debt else c.primary
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        // Section: Advanced settings
        Text(
            text = "Advanced settings",
            fontSize = 13.sp,
            fontWeight = FontWeight.SemiBold,
            color = c.muted,
            modifier = Modifier.padding(horizontal = 18.dp, vertical = 6.dp)
        )

        // Simplify trip debts row
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp, vertical = 12.dp),
            verticalAlignment = Alignment.Top,
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Box(
                modifier = Modifier
                    .width(40.dp)
                    .padding(top = 2.dp),
                contentAlignment = Alignment.CenterStart
            ) {
                Icon(
                    imageVector = ShareMigoIcons.SimplifyDebts,
                    contentDescription = null,
                    tint = c.muted,
                    modifier = Modifier.size(22.dp)
                )
            }
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = "Simplify trip debts",
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Medium,
                    color = c.ink
                )
                Text(
                    text = buildAnnotatedString {
                        append("Automatically combines debts to reduce the total number of repayments between trip members. ")
                        withStyle(SpanStyle(color = c.primary, fontWeight = FontWeight.SemiBold)) {
                            append("Learn more")
                        }
                    },
                    fontSize = 13.sp,
                    lineHeight = 18.sp,
                    color = c.muted,
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .clickable { showLearnMoreDialog = true }
                )
            }
            Switch(
                checked = trip.simplifyDebts,
                onCheckedChange = onToggleSimplifyDebts,
                colors = SwitchDefaults.colors(
                    checkedThumbColor = c.onPrimary,
                    checkedTrackColor = c.primary,
                    uncheckedThumbColor = c.muted,
                    uncheckedTrackColor = c.card
                )
            )
        }

        if (trip.members.size > 1) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { showSwitchIdentityDialog = true }
                    .padding(horizontal = 18.dp, vertical = 13.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Box(
                    modifier = Modifier.width(40.dp),
                    contentAlignment = Alignment.CenterStart
                ) {
                    Icon(
                        imageVector = ShareMigoIcons.Person,
                        contentDescription = null,
                        tint = c.muted,
                        modifier = Modifier.size(22.dp)
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Viewing as ${trip.identityMemberName}",
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Medium,
                        color = c.ink
                    )
                    Text(
                        text = "Switch whose balances are shown as yours",
                        fontSize = 13.sp,
                        color = c.muted
                    )
                }
            }
        }

        SettingsActionRow(
            icon = ShareMigoIcons.LogOut,
            iconTint = c.debt,
            label = "Leave trip",
            labelColor = c.debt,
            onClick = {
                when (val check = TripAdminRules.checkCanLeaveTrip(detail)) {
                    is TripActionCheck.Allowed -> showLeaveConfirmDialog = true
                    is TripActionCheck.Blocked -> blockedNotice = "Cannot leave trip" to check.reason
                }
            }
        )

        SettingsActionRow(
            icon = ShareMigoIcons.Trash,
            iconTint = c.debt,
            label = "Delete trip",
            labelColor = c.debt,
            onClick = {
                when (val check = TripAdminRules.checkCanDeleteTrip(detail)) {
                    is TripActionCheck.Allowed -> showDeleteConfirmDialog = true
                    is TripActionCheck.Blocked -> blockedNotice = "Cannot delete trip" to check.reason
                }
            }
        )
    }

    if (showEditDetailsDialog) {
        EditTripDetailsDialog(
            trip = trip,
            onDismiss = { showEditDetailsDialog = false },
            onSave = { name, updatedCurrency, customPhotoPath ->
                showEditDetailsDialog = false
                onSaveTripDetails(name, updatedCurrency, customPhotoPath)
            }
        )
    }

    if (showAddPeopleDialog) {
        AddPeopleToTripDialog(
            tripName = trip.name,
            existingMemberNames = trip.members.map { it.name },
            addableExistingMembers = addableExistingMembers,
            onDismiss = { showAddPeopleDialog = false },
            onAddNewMember = { name, color ->
                onAddNewMember(name, color)
                showAddPeopleDialog = false
            },
            onAddExistingMember = { memberId ->
                onAddExistingMember(memberId)
                showAddPeopleDialog = false
            }
        )
    }

    if (showLearnMoreDialog) {
        AlertDialog(
            onDismissRequest = { showLearnMoreDialog = false },
            containerColor = c.card,
            title = {
                Text(
                    text = "Simplify trip debts",
                    color = c.ink,
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Text(
                    text = "When enabled, Oxtopus combines overlapping debts across everyone in the trip into the fewest possible repayments without changing anyone's net balance.",
                    color = c.muted
                )
            },
            confirmButton = {
                TextButton(onClick = { showLearnMoreDialog = false }) {
                    Text("Got it", color = c.primary, fontWeight = FontWeight.Bold)
                }
            }
        )
    }

    if (showSwitchIdentityDialog) {
        AlertDialog(
            onDismissRequest = { showSwitchIdentityDialog = false },
            containerColor = c.card,
            title = {
                Text(
                    text = "Who are you in this trip?",
                    color = c.ink,
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    trip.members.forEach { member ->
                        val selected = member.id == trip.identityMemberId
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = if (selected) c.mint else c.bg,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .clickable {
                                    onSwitchIdentity(member.id)
                                    showSwitchIdentityDialog = false
                                }
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 14.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = member.name,
                                    fontWeight = FontWeight.SemiBold,
                                    color = c.ink
                                )
                                if (selected) {
                                    Text(
                                        text = "Active",
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = c.primary
                                    )
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showSwitchIdentityDialog = false }) {
                    Text("Close", color = c.primary)
                }
            }
        )
    }

    if (showLeaveConfirmDialog) {
        AlertDialog(
            onDismissRequest = { showLeaveConfirmDialog = false },
            containerColor = c.card,
            title = {
                Text(
                    text = "Leave trip?",
                    color = c.ink,
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Text(
                    text = "Leave \"${trip.name}\"? This removes the trip and its local expenses from this device.",
                    color = c.muted
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showLeaveConfirmDialog = false
                        onLeaveTrip()
                    }
                ) {
                    Text("Leave", color = c.debt, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showLeaveConfirmDialog = false }) {
                    Text("Cancel", color = c.primary)
                }
            }
        )
    }

    if (showDeleteConfirmDialog) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirmDialog = false },
            containerColor = c.card,
            title = {
                Text(
                    text = "Delete trip?",
                    color = c.ink,
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Text(
                    text = "Delete \"${trip.name}\"? This cannot be undone.",
                    color = c.muted
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showDeleteConfirmDialog = false
                        onDeleteTrip()
                    }
                ) {
                    Text("Delete", color = c.debt, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteConfirmDialog = false }) {
                    Text("Cancel", color = c.primary)
                }
            }
        )
    }

    blockedNotice?.let { (title, message) ->
        AlertDialog(
            onDismissRequest = { blockedNotice = null },
            containerColor = c.card,
            title = {
                Text(
                    text = title,
                    color = c.ink,
                    fontWeight = FontWeight.Bold
                )
            },
            text = { Text(text = message, color = c.muted) },
            confirmButton = {
                TextButton(onClick = { blockedNotice = null }) {
                    Text("OK", color = c.primary, fontWeight = FontWeight.Bold)
                }
            }
        )
    }
}

@Composable
private fun SettingsActionRow(
    icon: ImageVector,
    iconTint: Color,
    label: String,
    labelColor: Color,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 18.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Box(
            modifier = Modifier.width(40.dp),
            contentAlignment = Alignment.CenterStart
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = iconTint,
                modifier = Modifier.size(22.dp)
            )
        }
        Text(
            text = label,
            fontSize = 16.sp,
            fontWeight = FontWeight.Medium,
            color = labelColor
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AddPeopleToTripDialog(
    tripName: String,
    existingMemberNames: List<String>,
    addableExistingMembers: List<Member>,
    onDismiss: () -> Unit,
    onAddNewMember: (name: String, avatarColor: GroupThemeColor) -> Unit,
    onAddExistingMember: (Long) -> Unit
) {
    val c = ShareMigoTheme.colors
    var personName by remember { mutableStateOf("") }
    var selectedColor by remember { mutableStateOf(GroupThemeColor.MINT) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 24.dp),
            shape = RoundedCornerShape(24.dp),
            color = c.card
        ) {
            Column(
                modifier = Modifier
                    .verticalScroll(rememberScrollState())
                    .padding(20.dp)
            ) {
                Text(
                    text = "Add people to $tripName",
                    style = MaterialTheme.typography.titleLarge,
                    color = c.ink
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "Add someone directly to split expenses with them.",
                    fontSize = 13.sp,
                    color = c.muted
                )

                Spacer(modifier = Modifier.height(14.dp))

                OutlinedTextField(
                    value = personName,
                    onValueChange = {
                        personName = it
                        errorMessage = null
                    },
                    label = { Text("Person's name") },
                    placeholder = { Text("Karina, Alex…") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
                    modifier = Modifier.fillMaxWidth()
                )

                Spacer(modifier = Modifier.height(12.dp))

                Text(
                    text = "Avatar color",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = c.muted
                )
                Spacer(modifier = Modifier.height(6.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    GroupThemeColor.entries.forEach { color ->
                        val selected = color == selectedColor
                        SoftPillBadge(
                            text = color.label,
                            containerColor = if (selected) c.primary else c.bg,
                            contentColor = if (selected) c.onPrimary else c.ink,
                            onClick = { selectedColor = color }
                        )
                    }
                }

                if (addableExistingMembers.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(16.dp))
                    Text(
                        text = "From your other trips",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = c.muted
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        addableExistingMembers.forEach { member ->
                            SoftPillBadge(
                                text = "+ ${member.name}",
                                containerColor = c.mint,
                                contentColor = c.primary,
                                onClick = { onAddExistingMember(member.id) }
                            )
                        }
                    }
                }

                if (errorMessage != null) {
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = errorMessage!!,
                        fontSize = 12.sp,
                        color = c.debt,
                        fontWeight = FontWeight.SemiBold
                    )
                }

                Spacer(modifier = Modifier.height(18.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    ShareMigoButton(
                        text = "Cancel",
                        isSecondary = true,
                        onClick = onDismiss,
                        modifier = Modifier.weight(1f)
                    )
                    ShareMigoButton(
                        text = "Add person",
                        onClick = {
                            val trimmed = personName.trim()
                            when {
                                trimmed.isEmpty() -> errorMessage = "Enter a name."
                                existingMemberNames.any { it.equals(trimmed, ignoreCase = true) } -> {
                                    errorMessage = "$trimmed is already in this trip."
                                }
                                else -> onAddNewMember(trimmed, selectedColor)
                            }
                        },
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }
    }
}
