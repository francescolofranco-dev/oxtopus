package dev.lofrancolabs.oxtopus.ui.screens

import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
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
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.lofrancolabs.oxtopus.data.PhotoStorageHelper
import dev.lofrancolabs.oxtopus.domain.CurrencyConverter
import dev.lofrancolabs.oxtopus.domain.CurrencyFormatter
import dev.lofrancolabs.oxtopus.domain.ExchangeRateTable
import dev.lofrancolabs.oxtopus.domain.TripActionCheck
import dev.lofrancolabs.oxtopus.domain.TripAdminRules
import dev.lofrancolabs.oxtopus.domain.TripNameFormatter
import dev.lofrancolabs.oxtopus.model.CurrencyOption
import dev.lofrancolabs.oxtopus.model.GroupDetailUiModel
import dev.lofrancolabs.oxtopus.model.Member
import dev.lofrancolabs.oxtopus.ui.components.MemberAvatar
import dev.lofrancolabs.oxtopus.ui.components.ShareMigoButton
import dev.lofrancolabs.oxtopus.ui.components.rememberLocalPhotoBitmap
import dev.lofrancolabs.oxtopus.ui.dialogs.PhotoCropAndPreviewDialog
import dev.lofrancolabs.oxtopus.ui.dialogs.PhotoCropShape
import dev.lofrancolabs.oxtopus.ui.icons.ShareMigoIcons
import dev.lofrancolabs.oxtopus.ui.theme.ShareMigoFontFamily
import dev.lofrancolabs.oxtopus.ui.theme.ShareMigoTheme

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun TripSettingsScreen(
    detail: GroupDetailUiModel,
    onBack: () -> Unit,
    onSaveTripDetails: (name: String, currency: CurrencyOption, customPhotoPath: String?) -> Unit,
    onInviteViaLink: () -> Unit,
    onClickMember: (Member) -> Unit,
    onToggleSimplifyDebts: (Boolean) -> Unit,
    onSwitchIdentity: (Long) -> Unit,
    onSettleWholeTrip: () -> Unit,
    onReopenTrip: () -> Unit,
    onLeaveTrip: () -> Unit,
    onDeleteTrip: () -> Unit,
    onFetchExchangeRates: suspend () -> ExchangeRateTable = { CurrencyConverter.FALLBACK_RATES },
    onConvertTripToCurrency: (CurrencyOption, ExchangeRateTable) -> Unit = { _, _ -> },
    modifier: Modifier = Modifier
) {
    val c = ShareMigoTheme.colors
    val context = LocalContext.current
    val focusManager = LocalFocusManager.current
    val scope = rememberCoroutineScope()
    val trip = detail.summary
    val currency = trip.currency

    var tripName by remember(trip.id, trip.name) { mutableStateOf(trip.name) }
    var nameError by remember { mutableStateOf<String?>(null) }
    var isNameFocused by remember { mutableStateOf(false) }
    var pendingCropUri by remember { mutableStateOf<Uri?>(null) }
    var showPhotoOptionsSheet by remember { mutableStateOf(false) }
    val nameFocusRequester = remember { FocusRequester() }
    val coverBitmap = rememberLocalPhotoBitmap(trip.customPhotoPath)

    val trimmedName = TripNameFormatter.capitalizeWords(tripName).trim()
    val hasUnsavedName = trimmedName != trip.name
    val canSaveName = trimmedName.isNotEmpty()
    val currentValidName = { trimmedName.ifEmpty { trip.name } }

    val saveNameIfValid = {
        if (trimmedName.isEmpty()) {
            nameError = "Enter a trip name"
            nameFocusRequester.requestFocus()
        } else {
            focusManager.clearFocus()
            onSaveTripDetails(trimmedName, trip.currency, trip.customPhotoPath)
        }
    }

    val handleBack = {
        if (hasUnsavedName && canSaveName) {
            onSaveTripDetails(trimmedName, trip.currency, trip.customPhotoPath)
        }
        onBack()
    }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            pendingCropUri = uri
        }
    }

    val launchPhotoPicker = {
        photoPickerLauncher.launch(
            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
        )
    }

    val onPhotoTileClick = {
        if (trip.customPhotoPath == null) {
            launchPhotoPicker()
        } else {
            showPhotoOptionsSheet = true
        }
    }

    BackHandler(enabled = showPhotoOptionsSheet || pendingCropUri != null) {
        when {
            pendingCropUri != null -> pendingCropUri = null
            showPhotoOptionsSheet -> showPhotoOptionsSheet = false
        }
    }

    var showLearnMoreDialog by remember { mutableStateOf(false) }
    var showSwitchIdentityDialog by remember { mutableStateOf(false) }
    var showSettleWholeTripDialog by remember { mutableStateOf(false) }
    var showLeaveConfirmDialog by remember { mutableStateOf(false) }
    var showDeleteConfirmDialog by remember { mutableStateOf(false) }
    var pendingCurrencyChange by remember { mutableStateOf<CurrencyOption?>(null) }
    var isFetchingRatesForChange by remember { mutableStateOf(false) }
    var fetchedRatesForChange by remember { mutableStateOf<ExchangeRateTable?>(null) }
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
                    .clickable(onClick = handleBack),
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
                color = c.ink,
                modifier = Modifier.weight(1f)
            )
            if (hasUnsavedName) {
                Surface(
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .clickable { saveNameIfValid() },
                    shape = RoundedCornerShape(50),
                    color = if (canSaveName) c.primary else c.mint,
                    border = if (canSaveName) null else BorderStroke(1.dp, c.mintBorder)
                ) {
                    Text(
                        text = "Save",
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        color = if (canSaveName) c.onPrimary else c.muted,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                    )
                }
            }
        }

        // Unified Inline Trip Details Card (cover photo, trip name, currency)
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp, vertical = 6.dp),
            shape = RoundedCornerShape(20.dp),
            color = c.card,
            border = BorderStroke(1.dp, c.line)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    Box(modifier = Modifier.size(76.dp)) {
                        Box(
                            modifier = Modifier
                                .size(72.dp)
                                .align(Alignment.TopStart)
                                .clip(RoundedCornerShape(18.dp))
                                .border(1.dp, c.line, RoundedCornerShape(18.dp))
                                .background(
                                    Brush.linearGradient(
                                        colors = listOf(
                                            Color(0xFF102A1E),
                                            Color(0xFF1F5F3D),
                                            Color(0xFF133323)
                                        )
                                    )
                                )
                                .clickable(onClick = onPhotoTileClick),
                            contentAlignment = Alignment.Center
                        ) {
                            if (coverBitmap != null) {
                                Image(
                                    bitmap = coverBitmap,
                                    contentDescription = "Trip cover photo",
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize()
                                )
                            } else {
                                Icon(
                                    imageVector = ShareMigoIcons.forKey(trip.icon),
                                    contentDescription = "Add trip photo",
                                    tint = Color.White.copy(alpha = 0.85f),
                                    modifier = Modifier.size(28.dp)
                                )
                            }
                        }

                        Box(
                            modifier = Modifier
                                .size(26.dp)
                                .align(Alignment.BottomEnd)
                                .clip(CircleShape)
                                .background(c.primary)
                                .border(2.dp, c.card, CircleShape)
                                .clickable(onClick = onPhotoTileClick),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = ShareMigoIcons.Camera,
                                contentDescription = if (trip.customPhotoPath == null) "Add trip photo" else "Change trip photo",
                                tint = c.onPrimary,
                                modifier = Modifier.size(13.dp)
                            )
                        }
                    }

                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "TRIP NAME",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            letterSpacing = 0.6.sp,
                            color = when {
                                nameError != null -> c.debt
                                isNameFocused -> c.primary
                                else -> c.muted
                            }
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { nameFocusRequester.requestFocus() }
                                .padding(bottom = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Box(modifier = Modifier.weight(1f)) {
                                if (tripName.isEmpty()) {
                                    Text(
                                        text = "Enter trip name",
                                        fontSize = 19.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = if (nameError != null) c.debt.copy(alpha = 0.7f) else c.muted.copy(alpha = 0.55f)
                                    )
                                }
                                BasicTextField(
                                    value = tripName,
                                    onValueChange = { next ->
                                        tripName = TripNameFormatter.capitalizeWords(next)
                                        nameError = null
                                    },
                                    singleLine = true,
                                    textStyle = TextStyle(
                                        fontFamily = ShareMigoFontFamily,
                                        fontSize = 19.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = c.ink
                                    ),
                                    cursorBrush = SolidColor(if (nameError != null) c.debt else c.primary),
                                    keyboardOptions = KeyboardOptions(
                                        capitalization = KeyboardCapitalization.Words,
                                        imeAction = ImeAction.Done
                                    ),
                                    keyboardActions = KeyboardActions(
                                        onDone = { saveNameIfValid() }
                                    ),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .focusRequester(nameFocusRequester)
                                        .onFocusChanged { isNameFocused = it.isFocused }
                                )
                            }
                            Icon(
                                imageVector = ShareMigoIcons.Edit,
                                contentDescription = "Edit trip name",
                                tint = when {
                                    nameError != null -> c.debt
                                    isNameFocused -> c.primary
                                    else -> c.muted
                                },
                                modifier = Modifier.size(16.dp)
                            )
                        }
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(if (isNameFocused || nameError != null) 2.dp else 1.5.dp)
                                .background(
                                    when {
                                        nameError != null -> c.debt
                                        isNameFocused -> c.primary
                                        else -> c.line
                                    }
                                )
                        )
                        if (nameError != null) {
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = nameError!!,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = c.debt
                            )
                        }
                    }
                }

                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Currency",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = c.muted
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        CurrencyOption.entries.forEach { option ->
                            val selected = option == currency
                            Surface(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(50))
                                    .clickable {
                                        if (option == currency) return@clickable
                                        if (detail.activities.isEmpty()) {
                                            onSaveTripDetails(currentValidName(), option, trip.customPhotoPath)
                                        } else {
                                            pendingCurrencyChange = option
                                            fetchedRatesForChange = null
                                            isFetchingRatesForChange = true
                                            scope.launch {
                                                fetchedRatesForChange = onFetchExchangeRates()
                                                isFetchingRatesForChange = false
                                            }
                                        }
                                    },
                                shape = RoundedCornerShape(50),
                                color = if (selected) c.mint else c.bg,
                                border = BorderStroke(1.dp, if (selected) c.primary else c.line)
                            ) {
                                Text(
                                    text = "${option.code} ${option.symbol.trim()}",
                                    fontSize = 12.sp,
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.SemiBold,
                                    color = if (selected) c.primary else c.muted,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
                                )
                            }
                        }
                    }
                }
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
                val memberBalancesMap = detail.memberBalancesByCurrency
                    .mapValues { (_, map) -> map[member.id] ?: 0L }
                    .filterValues { it != 0L }
                if (trip.isMultiCurrency && memberBalancesMap.isNotEmpty()) {
                    val posMap = memberBalancesMap.filterValues { it > 0L }
                    val negMap = memberBalancesMap.filterValues { it < 0L }.mapValues { -it.value }
                    Column(horizontalAlignment = Alignment.End) {
                        if (posMap.isNotEmpty()) {
                            Text(
                                text = "gets back ${CurrencyConverter.formatMultiCurrencyAmounts(posMap, currency)}",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = c.primary
                            )
                        }
                        if (negMap.isNotEmpty()) {
                            Text(
                                text = "owes ${CurrencyConverter.formatMultiCurrencyAmounts(negMap, currency)}",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = c.debt
                            )
                        }
                    }
                } else if (balance != 0L) {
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

        val canReopen = trip.isSettled && trip.isManuallySettled && (trip.members.size <= 1 || trip.expenseCount == 0)
        when {
            !trip.isSettled -> {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { showSettleWholeTripDialog = true }
                        .padding(horizontal = 18.dp, vertical = 13.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Box(
                        modifier = Modifier.width(40.dp),
                        contentAlignment = Alignment.CenterStart
                    ) {
                        Icon(
                            imageVector = ShareMigoIcons.Check,
                            contentDescription = null,
                            tint = c.primary,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Settle whole trip",
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Medium,
                            color = c.primary
                        )
                        Text(
                            text = if (detail.suggestedTransfers.isEmpty()) {
                                "Mark this trip as settled once all payments are sorted out"
                            } else {
                                "Mark all ${detail.suggestedTransfers.size} remaining ${if (detail.suggestedTransfers.size == 1) "payment" else "payments"} as settled outside Oxtopus"
                            },
                            fontSize = 13.sp,
                            color = c.muted
                        )
                    }
                }
            }
            canReopen -> {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable(onClick = onReopenTrip)
                        .padding(horizontal = 18.dp, vertical = 13.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Box(
                        modifier = Modifier.width(40.dp),
                        contentAlignment = Alignment.CenterStart
                    ) {
                        Icon(
                            imageVector = ShareMigoIcons.Transfer,
                            contentDescription = null,
                            tint = c.primary,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Reopen trip",
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Medium,
                            color = c.primary
                        )
                        Text(
                            text = "Move this trip back to Open trips",
                            fontSize = 13.sp,
                            color = c.muted
                        )
                    }
                }
            }
            else -> {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 18.dp, vertical = 13.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Box(
                        modifier = Modifier.width(40.dp),
                        contentAlignment = Alignment.CenterStart
                    ) {
                        Icon(
                            imageVector = ShareMigoIcons.Check,
                            contentDescription = null,
                            tint = c.primary,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Trip settled",
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Medium,
                            color = c.ink
                        )
                        Text(
                            text = "All balances in this trip are settled",
                            fontSize = 13.sp,
                            color = c.muted
                        )
                    }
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

    if (showSettleWholeTripDialog) {
        AlertDialog(
            onDismissRequest = { showSettleWholeTripDialog = false },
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
                    text = "This will mark all remaining balances in ${trip.name} as settled outside Oxtopus.",
                    color = c.muted
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showSettleWholeTripDialog = false
                        onSettleWholeTrip()
                    }
                ) {
                    Text("Confirm", color = c.primary, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showSettleWholeTripDialog = false }) {
                    Text("Cancel", color = c.primary)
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

    pendingCurrencyChange?.let { newCurrency ->
        val rates = fetchedRatesForChange
        val rateLine = rates?.let {
            "\n\nExchange rate (${if (it.isFallback) it.date else "ECB · ${it.date}"}): ${CurrencyConverter.formatRate(currency, newCurrency, it)}"
        } ?: "\n\nFetching live ECB exchange rate…"
        AlertDialog(
            onDismissRequest = { pendingCurrencyChange = null },
            containerColor = c.card,
            title = {
                Text(
                    text = "Change trip currency?",
                    color = c.ink,
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Text(
                    text = "You can convert existing expenses to ${newCurrency.code} using ECB exchange rates, or only change the default currency for new expenses.$rateLine",
                    color = c.muted
                )
            },
            confirmButton = {
                Column(horizontalAlignment = Alignment.End) {
                    TextButton(
                        enabled = !isFetchingRatesForChange && rates != null,
                        onClick = {
                            val resolvedRates = rates ?: CurrencyConverter.FALLBACK_RATES
                            pendingCurrencyChange = null
                            onConvertTripToCurrency(newCurrency, resolvedRates)
                        }
                    ) {
                        Text(
                            "Convert all to ${newCurrency.code}",
                            color = if (!isFetchingRatesForChange && rates != null) c.primary else c.muted,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    TextButton(
                        onClick = {
                            pendingCurrencyChange = null
                            onSaveTripDetails(currentValidName(), newCurrency, trip.customPhotoPath)
                        }
                    ) {
                        Text("Only change default", color = c.ink, fontWeight = FontWeight.SemiBold)
                    }
                    TextButton(onClick = { pendingCurrencyChange = null }) {
                        Text("Cancel", color = c.muted)
                    }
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

    if (showPhotoOptionsSheet) {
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
                    text = "Trip photo",
                    fontSize = 17.sp,
                    fontWeight = FontWeight.Bold,
                    color = c.ink
                )
                Text(
                    text = "Change or remove the trip cover photo.",
                    fontSize = 13.sp,
                    color = c.muted
                )
                Spacer(modifier = Modifier.height(2.dp))
                ShareMigoButton(
                    text = "Change photo",
                    icon = ShareMigoIcons.Camera,
                    onClick = {
                        showPhotoOptionsSheet = false
                        launchPhotoPicker()
                    },
                    modifier = Modifier.fillMaxWidth()
                )
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .clip(RoundedCornerShape(15.dp))
                        .clickable {
                            PhotoStorageHelper.deletePhotoIfInternal(context, trip.customPhotoPath)
                            showPhotoOptionsSheet = false
                            onSaveTripDetails(currentValidName(), trip.currency, null)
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

    pendingCropUri?.let { uri ->
        PhotoCropAndPreviewDialog(
            sourceUri = uri,
            shape = PhotoCropShape.COVER_BANNER,
            previewTitle = currentValidName(),
            filePrefix = "trip",
            onDismiss = { pendingCropUri = null },
            onPhotoSaved = { savedPath ->
                if (trip.customPhotoPath != savedPath) {
                    PhotoStorageHelper.deletePhotoIfInternal(context, trip.customPhotoPath)
                }
                pendingCropUri = null
                onSaveTripDetails(currentValidName(), trip.currency, savedPath)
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
