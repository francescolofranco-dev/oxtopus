package dev.lofrancolabs.oxtopus.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import dev.lofrancolabs.oxtopus.domain.CurrencyFormatter
import dev.lofrancolabs.oxtopus.domain.MemberRemovalCheck
import dev.lofrancolabs.oxtopus.domain.ProfileHelper
import dev.lofrancolabs.oxtopus.domain.TripAdminRules
import dev.lofrancolabs.oxtopus.model.GroupDetailUiModel
import dev.lofrancolabs.oxtopus.model.GroupSummary
import dev.lofrancolabs.oxtopus.model.Member
import dev.lofrancolabs.oxtopus.model.SuggestedTransfer
import dev.lofrancolabs.oxtopus.ui.components.CardListContainer
import dev.lofrancolabs.oxtopus.ui.components.CardRowDivider
import dev.lofrancolabs.oxtopus.ui.components.CategoryTile
import dev.lofrancolabs.oxtopus.ui.components.MemberAvatar
import dev.lofrancolabs.oxtopus.ui.components.ShareMigoButton
import dev.lofrancolabs.oxtopus.ui.components.rememberLocalPhotoBitmap
import dev.lofrancolabs.oxtopus.ui.icons.ShareMigoIcons
import dev.lofrancolabs.oxtopus.ui.theme.ShareMigoFontFamily
import dev.lofrancolabs.oxtopus.ui.theme.ShareMigoTheme

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MemberProfileScreen(
    member: Member,
    isSelf: Boolean,
    userEmail: String,
    contextTripDetail: GroupDetailUiModel?,
    allTrips: List<GroupSummary>,
    onDismiss: () -> Unit,
    onOpenTrip: (Long) -> Unit,
    onSettleWithMember: ((Long, SuggestedTransfer) -> Unit)? = null,
    onPickNewSelfPhoto: (() -> Unit)? = null,
    onRemoveSelfPhoto: (() -> Unit)? = null,
    onSaveSelfProfile: ((name: String, email: String) -> Unit)? = null,
    onRemoveFromTrip: (() -> Unit)? = null
) {
    val c = ShareMigoTheme.colors
    val focusManager = LocalFocusManager.current

    var nameInput by remember(member.id, member.name) { mutableStateOf(member.name) }
    var emailInput by remember(member.id, userEmail) { mutableStateOf(userEmail) }
    var isNameFocused by remember { mutableStateOf(false) }
    var isEmailFocused by remember { mutableStateOf(false) }
    var errorText by remember { mutableStateOf<String?>(null) }
    var isNameError by remember { mutableStateOf(false) }
    var isEmailError by remember { mutableStateOf(false) }

    var showPhotoOptionsSheet by remember { mutableStateOf(false) }
    var showFullPhotoPreview by remember { mutableStateOf(false) }
    var showRemovePhotoConfirmDialog by remember { mutableStateOf(false) }
    var showRemoveConfirmDialog by remember { mutableStateOf(false) }
    var removalBlockedReason by remember { mutableStateOf<String?>(null) }

    val nameFocusRequester = remember { FocusRequester() }
    val emailFocusRequester = remember { FocusRequester() }
    val photoBitmap = rememberLocalPhotoBitmap(member.avatarPhotoPath)

    val memberTrips = remember(allTrips, member.id) {
        allTrips.filter { trip -> trip.members.any { it.id == member.id } }
    }
    val selfStats = remember(memberTrips, isSelf) {
        if (isSelf) ProfileHelper.computeSelfStats(memberTrips) else null
    }

    val canSave = nameInput.trim().isNotEmpty()

    val attemptSave = {
        val trimmedName = nameInput.trim()
        val trimmedEmail = emailInput.trim()
        val nameError = ProfileHelper.validateDisplayName(trimmedName)
        val emailError = ProfileHelper.validateOptionalEmail(trimmedEmail)
        when {
            nameError != null -> {
                isNameError = true
                isEmailError = false
                errorText = nameError
                nameFocusRequester.requestFocus()
            }
            emailError != null -> {
                isEmailError = true
                isNameError = false
                errorText = emailError
                emailFocusRequester.requestFocus()
            }
            else -> {
                onSaveSelfProfile?.invoke(trimmedName, trimmedEmail)
                onDismiss()
            }
        }
    }

    val onAvatarClick: () -> Unit = {
        if (isSelf) {
            if (member.avatarPhotoPath == null) {
                onPickNewSelfPhoto?.invoke()
            } else {
                showPhotoOptionsSheet = true
            }
        } else if (photoBitmap != null) {
            showFullPhotoPreview = true
        }
    }

    BackHandler {
        when {
            showFullPhotoPreview -> showFullPhotoPreview = false
            showPhotoOptionsSheet -> showPhotoOptionsSheet = false
            else -> onDismiss()
        }
    }

    Surface(
        modifier = Modifier.fillMaxSize(),
        color = c.bg
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .navigationBarsPadding()
                .imePadding()
                .verticalScroll(rememberScrollState()),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Mint Header Band + Overlapping Ringed Avatar
            Box(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 44.dp)
                        .background(c.mint),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Row(
                        modifier = Modifier
                            .widthIn(max = 560.dp)
                            .fillMaxWidth()
                            .statusBarsPadding()
                            .padding(horizontal = 18.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Surface(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(CircleShape)
                                .clickable(onClick = onDismiss),
                            shape = CircleShape,
                            color = c.card,
                            border = BorderStroke(1.dp, c.mintBorder)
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

                        Text(
                            text = if (isSelf) "Profile" else "Member",
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold,
                            color = c.ink
                        )

                        if (isSelf && onSaveSelfProfile != null) {
                            Surface(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(50))
                                    .clickable { attemptSave() },
                                shape = RoundedCornerShape(50),
                                color = if (canSave) c.primary else c.card,
                                border = if (canSave) null else BorderStroke(1.dp, c.mintBorder)
                            ) {
                                Text(
                                    text = "Save",
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = if (canSave) c.onPrimary else c.muted,
                                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                                )
                            }
                        } else {
                            Spacer(modifier = Modifier.size(38.dp))
                        }
                    }

                    Spacer(modifier = Modifier.height(48.dp))
                    HorizontalDivider(thickness = 1.dp, color = c.mintBorder)
                }

                // Overlapping Ringed Avatar + Camera Badge
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .size(92.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(88.dp)
                            .align(Alignment.Center)
                            .clip(CircleShape)
                            .border(3.dp, c.bg, CircleShape)
                            .then(
                                if (isSelf || photoBitmap != null) {
                                    Modifier.clickable(onClick = onAvatarClick)
                                } else {
                                    Modifier
                                }
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        MemberAvatar(
                            initials = member.initials,
                            colorTheme = member.avatarColorKey,
                            size = 82.dp,
                            avatarPhotoPath = member.avatarPhotoPath
                        )
                    }

                    if (isSelf && onPickNewSelfPhoto != null) {
                        Box(
                            modifier = Modifier
                                .size(28.dp)
                                .align(Alignment.BottomEnd)
                                .clip(CircleShape)
                                .background(c.primary)
                                .border(2.dp, c.bg, CircleShape)
                                .clickable(onClick = onAvatarClick),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = ShareMigoIcons.Camera,
                                contentDescription = if (member.avatarPhotoPath == null) "Add profile photo" else "Change profile photo",
                                tint = c.onPrimary,
                                modifier = Modifier.size(14.dp)
                            )
                        }
                    }
                }
            }

            // Main Body Content
            Column(
                modifier = Modifier
                    .widthIn(max = 560.dp)
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                // Centered Identity
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    Text(
                        text = if (isSelf) nameInput.trim().ifEmpty { member.name } else member.name,
                        fontSize = 20.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = c.ink,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = if (isSelf) {
                            emailInput.trim().ifEmpty { "No email added yet" }
                        } else {
                            contextTripDetail?.let { "In ${it.summary.name}" } ?: "Trip member"
                        },
                        fontSize = 13.sp,
                        color = c.muted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                // Stats Strip
                if (isSelf && selfStats != null) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        ProfileStatTile(
                            value = selfStats.tripCount.toString(),
                            label = if (selfStats.tripCount == 1) "Trip" else "Trips",
                            valueColor = c.ink,
                            modifier = Modifier.weight(1f)
                        )
                        ProfileStatTile(
                            value = selfStats.paidValue,
                            label = selfStats.paidLabel,
                            valueColor = c.ink,
                            modifier = Modifier.weight(1f)
                        )
                        ProfileStatTile(
                            value = selfStats.netValue,
                            label = selfStats.netLabel,
                            valueColor = when {
                                selfStats.netSign > 0 -> c.primary
                                selfStats.netSign < 0 -> c.debt
                                else -> c.muted
                            },
                            modifier = Modifier.weight(1f)
                        )
                    }
                } else if (!isSelf && contextTripDetail != null && contextTripDetail.summary.members.any { it.id == member.id }) {
                    val trip = contextTripDetail.summary
                    val currency = trip.currency
                    val memberBalance = contextTripDetail.memberBalances[member.id] ?: 0L
                    val paidExpenses = contextTripDetail.activities.filter {
                        !it.isSettlement && it.paidByMemberId == member.id
                    }
                    val totalPaidCents = paidExpenses.sumOf { it.totalAmountCents }
                    val matchingTransfer = contextTripDetail.suggestedTransfers.firstOrNull {
                        (it.fromMemberId == trip.identityMemberId && it.toMemberId == member.id) ||
                            (it.toMemberId == trip.identityMemberId && it.fromMemberId == member.id)
                    }

                    val (balanceText, balanceColor) = when {
                        matchingTransfer != null -> {
                            val fmt = CurrencyFormatter.format(matchingTransfer.amountCents, currency)
                            if (!matchingTransfer.currentUserIsPayer) {
                                "Owes you $fmt" to c.primary
                            } else {
                                "You owe $fmt" to c.debt
                            }
                        }
                        memberBalance > 0L -> "Gets back ${CurrencyFormatter.format(memberBalance, currency)}" to c.primary
                        memberBalance < 0L -> "Owes ${CurrencyFormatter.format(-memberBalance, currency)}" to c.debt
                        else -> "Settled" to c.muted
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Surface(
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(18.dp),
                            color = c.card,
                            border = BorderStroke(1.dp, c.line)
                        ) {
                            Column(
                                modifier = Modifier.padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(3.dp)
                            ) {
                                Text(
                                    text = "BALANCE",
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    letterSpacing = 0.5.sp,
                                    color = c.muted
                                )
                                Text(
                                    text = balanceText,
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = balanceColor,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }

                        Surface(
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(18.dp),
                            color = c.card,
                            border = BorderStroke(1.dp, c.line)
                        ) {
                            Column(
                                modifier = Modifier.padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(3.dp)
                            ) {
                                Text(
                                    text = "PAID",
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    letterSpacing = 0.5.sp,
                                    color = c.muted
                                )
                                Text(
                                    text = CurrencyFormatter.format(totalPaidCents, currency),
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = c.ink,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "${paidExpenses.size} ${if (paidExpenses.size == 1) "expense" else "expenses"}",
                                    fontSize = 11.sp,
                                    color = c.muted
                                )
                            }
                        }
                    }

                    if (matchingTransfer != null && onSettleWithMember != null) {
                        ShareMigoButton(
                            text = "Settle up with ${member.firstName}",
                            icon = ShareMigoIcons.Transfer,
                            onClick = { onSettleWithMember(trip.id, matchingTransfer) },
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }

                // Inline Editable Account Card (Self Only)
                if (isSelf && onSaveSelfProfile != null) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(20.dp),
                            color = c.card,
                            border = BorderStroke(
                                width = if (isNameError || isEmailError) 1.5.dp else 1.dp,
                                color = if (isNameError || isEmailError) c.debt else c.line
                            )
                        ) {
                            Column(modifier = Modifier.fillMaxWidth()) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .background(if (isNameError) c.coralBg.copy(alpha = 0.45f) else Color.Transparent)
                                        .clickable { nameFocusRequester.requestFocus() }
                                        .padding(horizontal = 16.dp, vertical = 13.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "NAME",
                                            fontSize = 10.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            letterSpacing = 0.6.sp,
                                            color = when {
                                                isNameError -> c.debt
                                                isNameFocused -> c.primary
                                                else -> c.muted
                                            }
                                        )
                                        Spacer(modifier = Modifier.height(4.dp))
                                        Box {
                                            if (nameInput.isEmpty()) {
                                                Text(
                                                    text = "Your name",
                                                    fontSize = 15.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    color = if (isNameError) c.debt.copy(alpha = 0.7f) else c.muted.copy(alpha = 0.55f)
                                                )
                                            }
                                            BasicTextField(
                                                value = nameInput,
                                                onValueChange = {
                                                    nameInput = it
                                                    isNameError = false
                                                    errorText = null
                                                },
                                                singleLine = true,
                                                textStyle = TextStyle(
                                                    fontFamily = ShareMigoFontFamily,
                                                    fontSize = 15.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    color = c.ink
                                                ),
                                                cursorBrush = SolidColor(if (isNameError) c.debt else c.primary),
                                                keyboardOptions = KeyboardOptions(
                                                    capitalization = KeyboardCapitalization.Words,
                                                    imeAction = ImeAction.Next
                                                ),
                                                keyboardActions = KeyboardActions(
                                                    onNext = { emailFocusRequester.requestFocus() }
                                                ),
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .focusRequester(nameFocusRequester)
                                                    .onFocusChanged { isNameFocused = it.isFocused }
                                            )
                                        }
                                    }
                                    Icon(
                                        imageVector = ShareMigoIcons.Edit,
                                        contentDescription = "Edit display name",
                                        tint = when {
                                            isNameError -> c.debt
                                            isNameFocused -> c.primary
                                            else -> c.muted
                                        },
                                        modifier = Modifier.size(16.dp)
                                    )
                                }

                                HorizontalDivider(thickness = 1.dp, color = c.line)

                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .background(if (isEmailError) c.coralBg.copy(alpha = 0.45f) else Color.Transparent)
                                        .clickable { emailFocusRequester.requestFocus() }
                                        .padding(horizontal = 16.dp, vertical = 13.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "EMAIL (OPTIONAL)",
                                            fontSize = 10.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            letterSpacing = 0.6.sp,
                                            color = when {
                                                isEmailError -> c.debt
                                                isEmailFocused -> c.primary
                                                else -> c.muted
                                            }
                                        )
                                        Spacer(modifier = Modifier.height(4.dp))
                                        Box {
                                            if (emailInput.isEmpty()) {
                                                Text(
                                                    text = "Add email for expense updates",
                                                    fontSize = 14.sp,
                                                    fontWeight = FontWeight.SemiBold,
                                                    color = if (isEmailError) c.debt.copy(alpha = 0.7f) else c.muted.copy(alpha = 0.55f)
                                                )
                                            }
                                            BasicTextField(
                                                value = emailInput,
                                                onValueChange = {
                                                    emailInput = it
                                                    isEmailError = false
                                                    errorText = null
                                                },
                                                singleLine = true,
                                                textStyle = TextStyle(
                                                    fontFamily = ShareMigoFontFamily,
                                                    fontSize = 14.sp,
                                                    fontWeight = FontWeight.SemiBold,
                                                    color = c.ink
                                                ),
                                                cursorBrush = SolidColor(if (isEmailError) c.debt else c.primary),
                                                keyboardOptions = KeyboardOptions(
                                                    keyboardType = KeyboardType.Email,
                                                    imeAction = ImeAction.Done
                                                ),
                                                keyboardActions = KeyboardActions(
                                                    onDone = { focusManager.clearFocus() }
                                                ),
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .focusRequester(emailFocusRequester)
                                                    .onFocusChanged { isEmailFocused = it.isFocused }
                                            )
                                        }
                                    }
                                    Icon(
                                        imageVector = ShareMigoIcons.Edit,
                                        contentDescription = "Edit optional email",
                                        tint = when {
                                            isEmailError -> c.debt
                                            isEmailFocused -> c.primary
                                            else -> c.muted
                                        },
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }
                        }

                        if (errorText != null) {
                            Text(
                                text = errorText!!,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = c.debt,
                                modifier = Modifier.padding(horizontal = 4.dp)
                            )
                        }

                        Text(
                            text = "Optional · Used for expense, settlement, and trip email alerts.",
                            fontSize = 12.sp,
                            color = c.muted,
                            modifier = Modifier.padding(horizontal = 4.dp)
                        )
                    }
                }

                // Trips List
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = if (isSelf) "Your trips (${memberTrips.size})" else "Shared trips (${memberTrips.size})",
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = c.muted,
                        modifier = Modifier.padding(horizontal = 4.dp)
                    )

                    CardListContainer {
                        if (memberTrips.isEmpty()) {
                            Text(
                                text = "No trips yet.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = c.muted,
                                modifier = Modifier.padding(16.dp)
                            )
                        } else {
                            memberTrips.forEachIndexed { idx, trip ->
                                if (idx > 0) CardRowDivider()
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable { onOpenTrip(trip.id) }
                                        .padding(14.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    CategoryTile(
                                        iconKey = trip.icon,
                                        colorTheme = trip.colorTheme,
                                        customPhotoPath = trip.customPhotoPath,
                                        size = 38.dp,
                                        cornerRadius = 11.dp,
                                        iconSize = 18.dp
                                    )
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = trip.name,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 14.sp,
                                            color = c.ink,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = "${trip.currency.code} · ${if (trip.isSettled) "Settled" else "Open"}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = c.muted
                                        )
                                    }
                                    if (isSelf) {
                                        val (statusText, statusColor) = when {
                                            trip.isSettled -> "Settled" to c.muted
                                            trip.currentUserBalanceCents == 0L -> "Even" to c.muted
                                            trip.currentUserBalanceCents < 0L -> CurrencyFormatter.formatSigned(trip.currentUserBalanceCents, trip.currency) to c.debt
                                            else -> CurrencyFormatter.formatSigned(trip.currentUserBalanceCents, trip.currency) to c.primary
                                        }
                                        Text(
                                            text = statusText,
                                            fontSize = 13.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = statusColor
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // Remove from Trip Action (Friend in Trip Context Only)
                if (!isSelf && contextTripDetail != null && onRemoveFromTrip != null) {
                    val removalCheck = TripAdminRules.checkCanRemoveMember(member, contextTripDetail)
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .clip(RoundedCornerShape(16.dp))
                            .clickable {
                                when (removalCheck) {
                                    is MemberRemovalCheck.Allowed -> showRemoveConfirmDialog = true
                                    is MemberRemovalCheck.Blocked -> removalBlockedReason = removalCheck.reason
                                }
                            },
                        shape = RoundedCornerShape(16.dp),
                        color = c.card,
                        border = BorderStroke(1.dp, c.line)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxSize(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally)
                        ) {
                            Icon(
                                imageVector = ShareMigoIcons.Trash,
                                contentDescription = null,
                                tint = c.debt,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = "Remove from trip",
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold,
                                color = c.debt
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))
            }
        }
    }

    if (showPhotoOptionsSheet && isSelf) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { showPhotoOptionsSheet = false },
            sheetState = sheetState,
            containerColor = c.card,
            contentColor = c.ink
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = "Profile photo",
                    fontSize = 17.sp,
                    fontWeight = FontWeight.Bold,
                    color = c.ink
                )
                if (onPickNewSelfPhoto != null) {
                    ShareMigoButton(
                        text = "Change photo",
                        icon = ShareMigoIcons.Camera,
                        onClick = {
                            showPhotoOptionsSheet = false
                            onPickNewSelfPhoto()
                        },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                if (photoBitmap != null) {
                    ShareMigoButton(
                        text = "View full photo",
                        icon = ShareMigoIcons.Eye,
                        isSecondary = true,
                        onClick = {
                            showPhotoOptionsSheet = false
                            showFullPhotoPreview = true
                        },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                if (member.avatarPhotoPath != null && onRemoveSelfPhoto != null) {
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .clip(RoundedCornerShape(15.dp))
                            .clickable {
                                showPhotoOptionsSheet = false
                                showRemovePhotoConfirmDialog = true
                            },
                        shape = RoundedCornerShape(15.dp),
                        color = c.bg,
                        border = BorderStroke(1.dp, c.line)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxSize(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally)
                        ) {
                            Icon(
                                imageVector = ShareMigoIcons.Trash,
                                contentDescription = null,
                                tint = c.debt,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = "Remove photo",
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold,
                                color = c.debt
                            )
                        }
                    }
                }
            }
        }
    }

    if (showFullPhotoPreview && photoBitmap != null) {
        Dialog(onDismissRequest = { showFullPhotoPreview = false }) {
            Surface(
                shape = RoundedCornerShape(24.dp),
                color = c.card,
                border = BorderStroke(1.dp, c.line)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Image(
                        bitmap = photoBitmap,
                        contentDescription = "${member.name} photo",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .size(280.dp)
                            .clip(RoundedCornerShape(18.dp))
                            .clickable { showFullPhotoPreview = false }
                    )
                    Text(
                        text = "Tap photo to close",
                        style = MaterialTheme.typography.bodySmall,
                        color = c.muted
                    )
                }
            }
        }
    }

    if (showRemovePhotoConfirmDialog && member.avatarPhotoPath != null && onRemoveSelfPhoto != null) {
        AlertDialog(
            onDismissRequest = { showRemovePhotoConfirmDialog = false },
            containerColor = c.card,
            title = { Text("Remove profile photo?", color = c.ink, fontWeight = FontWeight.Bold) },
            text = {
                Text(
                    "Your profile will return to showing your initials.",
                    color = c.muted
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showRemovePhotoConfirmDialog = false
                        showFullPhotoPreview = false
                        onRemoveSelfPhoto()
                    }
                ) { Text("Remove", color = c.debt, fontWeight = FontWeight.Bold) }
            },
            dismissButton = {
                TextButton(onClick = { showRemovePhotoConfirmDialog = false }) {
                    Text("Cancel", color = c.muted)
                }
            }
        )
    }

    if (showRemoveConfirmDialog && contextTripDetail != null && onRemoveFromTrip != null) {
        AlertDialog(
            onDismissRequest = { showRemoveConfirmDialog = false },
            containerColor = c.card,
            title = { Text("Remove ${member.name}?", color = c.ink, fontWeight = FontWeight.Bold) },
            text = {
                Text(
                    "Remove ${member.name} from \"${contextTripDetail.summary.name}\"?",
                    color = c.muted
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showRemoveConfirmDialog = false
                        onRemoveFromTrip()
                    }
                ) { Text("Remove", color = c.debt, fontWeight = FontWeight.Bold) }
            },
            dismissButton = {
                TextButton(onClick = { showRemoveConfirmDialog = false }) {
                    Text("Cancel", color = c.muted)
                }
            }
        )
    }

    removalBlockedReason?.let { reason ->
        AlertDialog(
            onDismissRequest = { removalBlockedReason = null },
            containerColor = c.card,
            title = { Text("Cannot remove ${member.firstName}", color = c.ink, fontWeight = FontWeight.Bold) },
            text = { Text(reason, color = c.muted) },
            confirmButton = {
                TextButton(onClick = { removalBlockedReason = null }) {
                    Text("OK", color = c.primary, fontWeight = FontWeight.Bold)
                }
            }
        )
    }
}

@Composable
private fun ProfileStatTile(
    value: String,
    label: String,
    valueColor: Color,
    modifier: Modifier = Modifier
) {
    val c = ShareMigoTheme.colors
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(16.dp),
        color = c.card,
        border = BorderStroke(1.dp, c.line)
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = value,
                fontSize = 15.sp,
                fontWeight = FontWeight.ExtraBold,
                color = valueColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = label,
                fontSize = 11.sp,
                color = c.muted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
