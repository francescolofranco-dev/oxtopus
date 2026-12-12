package dev.lofrancolabs.oxtopus.ui.screens

import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.lofrancolabs.oxtopus.data.PhotoStorageHelper
import dev.lofrancolabs.oxtopus.domain.AmountInputResult
import dev.lofrancolabs.oxtopus.domain.CurrencyFormatter
import dev.lofrancolabs.oxtopus.domain.ExpenseBalanceImpact
import dev.lofrancolabs.oxtopus.domain.ExpenseComposerHelper
import dev.lofrancolabs.oxtopus.domain.ProfileHelper
import dev.lofrancolabs.oxtopus.domain.SplitCalculationResult
import dev.lofrancolabs.oxtopus.domain.SplitCalculator
import dev.lofrancolabs.oxtopus.model.ActivityItemUiModel
import dev.lofrancolabs.oxtopus.model.CurrencyOption
import dev.lofrancolabs.oxtopus.model.GroupSummary
import dev.lofrancolabs.oxtopus.model.IconKey
import dev.lofrancolabs.oxtopus.model.Member
import dev.lofrancolabs.oxtopus.model.SplitType
import dev.lofrancolabs.oxtopus.ui.components.MemberAvatar
import dev.lofrancolabs.oxtopus.ui.components.ShareMigoButton
import dev.lofrancolabs.oxtopus.ui.components.SoftPillBadge
import dev.lofrancolabs.oxtopus.ui.components.rememberLocalPhotoBitmap
import dev.lofrancolabs.oxtopus.ui.dialogs.ReceiptLightboxDialog
import dev.lofrancolabs.oxtopus.ui.dialogs.ReceiptPhotoAdjustDialog
import dev.lofrancolabs.oxtopus.ui.icons.ShareMigoIcons
import dev.lofrancolabs.oxtopus.ui.theme.ShareMigoFontFamily
import dev.lofrancolabs.oxtopus.ui.theme.ShareMigoTheme
import java.math.BigDecimal
import java.math.RoundingMode
import java.time.Instant
import java.time.ZoneId
import java.util.Locale

private enum class ExpenseSheet {
    CATEGORY,
    CURRENCY,
    PAYER,
    SPLIT,
    RECEIPT,
    NOTE
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddEditExpenseScreen(
    trip: GroupSummary,
    editingExpense: ActivityItemUiModel? = null,
    defaultSplitType: SplitType = SplitType.EQUAL,
    onDismiss: () -> Unit,
    onSave: (
        expenseId: Long?,
        groupId: Long,
        description: String,
        totalAmountCents: Long,
        paidByMemberId: Long,
        splitType: SplitType,
        categoryIconKey: IconKey,
        splitsByMember: Map<Long, Long>,
        notes: String,
        receiptPhotoPath: String?,
        createdAtEpochMs: Long?,
        currency: CurrencyOption
    ) -> Unit
) {
    val c = ShareMigoTheme.colors
    val context = LocalContext.current
    var selectedCurrency by remember(trip.id, editingExpense?.id) {
        mutableStateOf(editingExpense?.currency ?: trip.currency)
    }
    val currency = selectedCurrency
    val groupSelfId = trip.identityMemberId

    val initialReceiptPath = remember(editingExpense?.id) { editingExpense?.receiptPhotoPath }

    var description by remember(editingExpense?.id) { mutableStateOf(editingExpense?.description ?: "") }
    var amountText by remember(editingExpense?.id) {
        mutableStateOf(
            editingExpense?.let { CurrencyFormatter.centsToInputString(it.totalAmountCents, currency) } ?: ""
        )
    }
    var notes by remember(editingExpense?.id) { mutableStateOf(editingExpense?.notes ?: "") }
    var receiptPhotoPath by remember(editingExpense?.id) { mutableStateOf(editingExpense?.receiptPhotoPath) }
    var pendingReceiptUri by remember { mutableStateOf<Uri?>(null) }
    var pendingCameraUri by remember { mutableStateOf<Uri?>(null) }
    var showReceiptLightbox by remember { mutableStateOf(false) }

    var categoryIcon by remember(editingExpense?.id) {
        mutableStateOf(editingExpense?.categoryIcon ?: IconKey.RECEIPT)
    }
    var categoryPinned by remember(editingExpense?.id) {
        mutableStateOf(editingExpense != null)
    }
    var selectedDateEpochMs by remember(editingExpense?.id) {
        mutableLongStateOf(editingExpense?.createdAtEpochMs ?: System.currentTimeMillis())
    }

    var paidByMemberId by remember(trip.id, editingExpense?.id) {
        mutableLongStateOf(editingExpense?.paidByMemberId ?: groupSelfId)
    }
    if (trip.members.none { it.id == paidByMemberId }) {
        paidByMemberId = trip.members.firstOrNull { it.id == groupSelfId }?.id
            ?: trip.members.first().id
    }

    var splitType by remember(trip.id, editingExpense?.id, defaultSplitType) {
        mutableStateOf(editingExpense?.splitType ?: defaultSplitType)
    }

    val equalIncluded = remember(trip.id, editingExpense) {
        mutableStateMapOf<Long, Boolean>().apply {
            val existingIds = editingExpense?.shares?.map { it.member.id }?.toSet()
            trip.members.forEach { member ->
                this[member.id] = existingIds?.contains(member.id) ?: true
            }
        }
    }

    val exactInputs = remember(trip.id, editingExpense) {
        mutableStateMapOf<Long, String>().apply {
            val existingMap = editingExpense?.shares?.associate { it.member.id to it.owedAmountCents }.orEmpty()
            trip.members.forEach { member ->
                val cents = existingMap[member.id] ?: 0L
                this[member.id] = if (cents > 0L) CurrencyFormatter.centsToInputString(cents, currency) else ""
            }
        }
    }

    val percentInputs = remember(trip.id, editingExpense) {
        mutableStateMapOf<Long, String>().apply {
            val existingTotal = editingExpense?.totalAmountCents ?: 0L
            if (editingExpense?.splitType == SplitType.PERCENT && existingTotal > 0L) {
                val existingMap = editingExpense.shares.associate { it.member.id to it.owedAmountCents }
                trip.members.forEach { member ->
                    val pct = (existingMap[member.id] ?: 0L) * 100.0 / existingTotal.toDouble()
                    this[member.id] = String.format(Locale.US, "%.2f", pct).trimEnd('0').trimEnd('.')
                }
            } else {
                val n = trip.members.size.coerceAtLeast(1)
                val basePct = 100.0 / n
                trip.members.forEachIndexed { idx, member ->
                    val pct = if (idx == 0) 100.0 - basePct * (n - 1) else basePct
                    this[member.id] = String.format(Locale.US, "%.2f", pct).trimEnd('0').trimEnd('.')
                }
            }
        }
    }

    val shareInputs = remember(trip.id, editingExpense) {
        mutableStateMapOf<Long, Int>().apply {
            val existingIds = editingExpense?.shares?.map { it.member.id }?.toSet()
            trip.members.forEach { member ->
                this[member.id] = if (existingIds == null || member.id in existingIds) 1 else 0
            }
        }
    }

    var activeSheet by remember { mutableStateOf<ExpenseSheet?>(null) }
    var showDatePicker by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var isDescriptionError by remember { mutableStateOf(false) }
    var isAmountError by remember { mutableStateOf(false) }

    val descriptionFocusRequester = remember { FocusRequester() }
    val amountFocusRequester = remember { FocusRequester() }

    LaunchedEffect(editingExpense?.id) {
        if (editingExpense == null) {
            descriptionFocusRequester.requestFocus()
        }
    }

    val receiptGalleryLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            pendingReceiptUri = uri
            activeSheet = null
            errorMessage = null
        }
    }

    val receiptCameraLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicture()
    ) { success ->
        val capturedUri = pendingCameraUri
        pendingCameraUri = null
        if (success && capturedUri != null) {
            pendingReceiptUri = capturedUri
            activeSheet = null
            errorMessage = null
        }
    }

    val launchCamera = {
        val tempUri = PhotoStorageHelper.createTempCameraUri(context)
        if (tempUri == null) {
            errorMessage = "Camera unavailable on this device."
        } else {
            pendingCameraUri = tempUri
            try {
                receiptCameraLauncher.launch(tempUri)
            } catch (_: Exception) {
                pendingCameraUri = null
                errorMessage = "Camera unavailable on this device."
            }
        }
    }

    val launchGallery = {
        receiptGalleryLauncher.launch(
            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
        )
    }

    val dismissWithoutSaving = {
        if (receiptPhotoPath != initialReceiptPath) {
            PhotoStorageHelper.deletePhotoIfInternal(context, receiptPhotoPath)
        }
        onDismiss()
    }

    BackHandler {
        if (activeSheet != null) {
            activeSheet = null
        } else {
            dismissWithoutSaving()
        }
    }

    val amountValidation = CurrencyFormatter.validateAndParseInput(amountText, currency)
    val parsedTotalCents = (amountValidation as? AmountInputResult.Valid)?.cents
    val liveAmountWarning = if (
        amountText.isNotBlank() &&
        amountValidation is AmountInputResult.Invalid &&
        (amountText.trim().replace(',', '.').toBigDecimalOrNull()?.let { it > BigDecimal.ZERO } == true)
    ) {
        amountValidation.message
    } else {
        null
    }

    val livePreviewResult = parsedTotalCents?.let { totalCents ->
        when (splitType) {
            SplitType.EQUAL -> {
                val ids = trip.members.filter { equalIncluded[it.id] == true }.map { it.id }
                SplitCalculator.calculateEqualSplits(totalCents, ids, paidByMemberId)
            }
            SplitType.EXACT -> {
                var invalidExactMessage: String? = null
                val map = trip.members.associate { member ->
                    val raw = exactInputs[member.id].orEmpty()
                    val normalized = raw.trim().replace(',', '.')
                    val cents = if (normalized.isEmpty() || normalized.toBigDecimalOrNull()?.compareTo(BigDecimal.ZERO) == 0) {
                        0L
                    } else {
                        when (val res = CurrencyFormatter.validateAndParseInput(raw, currency)) {
                            is AmountInputResult.Valid -> res.cents
                            is AmountInputResult.Invalid -> {
                                if (invalidExactMessage == null) invalidExactMessage = res.message
                                0L
                            }
                        }
                    }
                    member.id to cents
                }
                invalidExactMessage?.let { SplitCalculationResult.Error(it) }
                    ?: SplitCalculator.validateAndBuildExactSplits(totalCents, map)
            }
            SplitType.PERCENT -> {
                val map = trip.members.associate { member ->
                    val raw = percentInputs[member.id].orEmpty().trim().replace(',', '.')
                    val bp = raw.toBigDecimalOrNull()
                        ?.multiply(BigDecimal(100))
                        ?.setScale(0, RoundingMode.HALF_UP)
                        ?.toInt() ?: 0
                    member.id to bp
                }
                SplitCalculator.validateAndBuildPercentSplits(totalCents, map)
            }
            SplitType.SHARES -> {
                val map = trip.members.associate { member ->
                    member.id to (shareInputs[member.id] ?: 0)
                }
                SplitCalculator.validateAndBuildShareSplits(totalCents, map)
            }
        }
    }

    val includedCount = trip.members.count { equalIncluded[it.id] == true }
    val payer = trip.members.firstOrNull { it.id == paidByMemberId } ?: trip.members.first()
    val canSave = description.isNotBlank() &&
        parsedTotalCents != null &&
        livePreviewResult is SplitCalculationResult.Success

    val attemptSave = {
        val descMissing = description.isBlank()
        val amountInvalid = parsedTotalCents == null
        when {
            descMissing || amountInvalid -> {
                isDescriptionError = descMissing
                isAmountError = amountInvalid
                if (descMissing) {
                    errorMessage = "Enter a description."
                    descriptionFocusRequester.requestFocus()
                } else {
                    errorMessage = (amountValidation as? AmountInputResult.Invalid)?.message
                        ?: "Enter a valid amount greater than zero."
                    amountFocusRequester.requestFocus()
                }
            }
            livePreviewResult is SplitCalculationResult.Error -> {
                errorMessage = livePreviewResult.message
                activeSheet = ExpenseSheet.SPLIT
            }
            livePreviewResult is SplitCalculationResult.Success -> {
                if (initialReceiptPath != null && initialReceiptPath != receiptPhotoPath) {
                    PhotoStorageHelper.deletePhotoIfInternal(context, initialReceiptPath)
                }
                onSave(
                    editingExpense?.id,
                    trip.id,
                    description.trim(),
                    parsedTotalCents,
                    paidByMemberId,
                    splitType,
                    categoryIcon,
                    livePreviewResult.splits,
                    notes.trim(),
                    receiptPhotoPath,
                    selectedDateEpochMs,
                    selectedCurrency
                )
            }
            else -> errorMessage = "Enter a valid amount."
        }
    }

    Surface(
        modifier = Modifier.fillMaxSize(),
        color = c.bg
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .imePadding(),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Top Bar
            Row(
                modifier = Modifier
                    .widthIn(max = 560.dp)
                    .fillMaxWidth()
                    .padding(horizontal = 18.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Surface(
                        modifier = Modifier
                            .size(38.dp)
                            .clip(CircleShape)
                            .clickable(onClick = dismissWithoutSaving),
                        shape = CircleShape,
                        color = c.card,
                        border = BorderStroke(1.dp, c.line)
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

                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (editingExpense == null) "Add expense" else "Edit expense",
                            fontSize = 17.sp,
                            fontWeight = FontWeight.Bold,
                            color = c.ink
                        )
                        Text(
                            text = "${trip.name} · ${currency.code}",
                            fontSize = 12.sp,
                            color = c.muted,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                Spacer(modifier = Modifier.width(10.dp))

                Surface(
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .clickable { attemptSave() },
                    shape = RoundedCornerShape(50),
                    color = if (canSave) c.primary else c.mint,
                    border = if (canSave) null else BorderStroke(1.dp, c.mintBorder)
                ) {
                    Text(
                        text = "Save",
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        color = if (canSave) c.onPrimary else c.muted,
                        modifier = Modifier.padding(horizontal = 18.dp, vertical = 9.dp)
                    )
                }
            }

            // Main Scrollable Form Content
            Column(
                modifier = Modifier
                    .weight(1f)
                    .widthIn(max = 560.dp)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 18.dp, vertical = 6.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Unified Entry Card
                Surface(
                    shape = RoundedCornerShape(22.dp),
                    color = c.card,
                    border = BorderStroke(
                        width = if (isDescriptionError || isAmountError) 1.5.dp else 1.dp,
                        color = if (isDescriptionError || isAmountError) c.debt else c.line
                    ),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(if (isDescriptionError) c.coralBg.copy(alpha = 0.45f) else Color.Transparent)
                                .padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Surface(
                                    modifier = Modifier
                                        .size(44.dp)
                                        .clip(RoundedCornerShape(14.dp))
                                        .clickable { activeSheet = ExpenseSheet.CATEGORY },
                                    shape = RoundedCornerShape(14.dp),
                                    color = c.mint,
                                    border = BorderStroke(1.dp, c.mintBorder)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            imageVector = ShareMigoIcons.forKey(categoryIcon),
                                            contentDescription = "Choose category",
                                            tint = c.primary,
                                            modifier = Modifier.size(20.dp)
                                        )
                                    }
                                }

                                Box(modifier = Modifier.weight(1f)) {
                                    if (description.isEmpty()) {
                                        Text(
                                            text = "Enter a description",
                                            fontSize = 16.sp,
                                            fontWeight = FontWeight.Medium,
                                            color = if (isDescriptionError) c.debt else c.muted.copy(alpha = 0.7f)
                                        )
                                    }
                                    BasicTextField(
                                        value = description,
                                        onValueChange = { next ->
                                            description = next
                                            isDescriptionError = false
                                            errorMessage = null
                                            if (!categoryPinned) {
                                                categoryIcon = ExpenseComposerHelper.inferCategoryIcon(next)
                                            }
                                        },
                                        singleLine = true,
                                        textStyle = TextStyle(
                                            fontFamily = ShareMigoFontFamily,
                                            fontSize = 16.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            color = c.ink
                                        ),
                                        cursorBrush = SolidColor(if (isDescriptionError) c.debt else c.primary),
                                        keyboardOptions = KeyboardOptions(
                                            capitalization = KeyboardCapitalization.Sentences,
                                            imeAction = ImeAction.Next
                                        ),
                                        keyboardActions = KeyboardActions(
                                            onNext = { amountFocusRequester.requestFocus() }
                                        ),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .focusRequester(descriptionFocusRequester)
                                    )
                                }
                            }

                            if (description.isBlank() && editingExpense == null) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    ExpenseComposerHelper.QUICK_EXPENSE_SUGGESTIONS.forEach { suggestion ->
                                        Surface(
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(50))
                                                .clickable {
                                                    description = suggestion.label
                                                    categoryIcon = suggestion.icon
                                                    categoryPinned = true
                                                    isDescriptionError = false
                                                    errorMessage = null
                                                    amountFocusRequester.requestFocus()
                                                },
                                            shape = RoundedCornerShape(50),
                                            color = c.bg,
                                            border = BorderStroke(1.dp, c.line)
                                        ) {
                                            Text(
                                                text = "+ ${suggestion.label}",
                                                fontSize = 12.sp,
                                                fontWeight = FontWeight.SemiBold,
                                                color = c.muted,
                                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        HorizontalDivider(
                            thickness = 1.dp,
                            color = if (isDescriptionError || isAmountError) c.debt.copy(alpha = 0.5f) else c.line
                        )

                        // Amount Row + Live Balance Impact Badge
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(if (isAmountError) c.coralBg.copy(alpha = 0.45f) else Color.Transparent)
                                .padding(horizontal = 14.dp, vertical = 14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Surface(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable { activeSheet = ExpenseSheet.CURRENCY },
                                shape = RoundedCornerShape(12.dp),
                                color = c.mint,
                                border = BorderStroke(1.dp, c.mintBorder)
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Text(
                                        text = currency.symbol.trim(),
                                        fontSize = 18.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = if (isAmountError) c.debt else c.primary
                                    )
                                    Icon(
                                        imageVector = ShareMigoIcons.ChevronDown,
                                        contentDescription = "Change currency",
                                        tint = if (isAmountError) c.debt else c.primary,
                                        modifier = Modifier.size(14.dp)
                                    )
                                }
                            }

                            Box(modifier = Modifier.weight(1f)) {
                                if (amountText.isEmpty()) {
                                    Text(
                                        text = if (currency.decimalDigits == 0) "0" else "0.00",
                                        fontSize = 30.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = if (isAmountError) c.debt.copy(alpha = 0.7f) else c.muted.copy(alpha = 0.5f)
                                    )
                                }
                                BasicTextField(
                                    value = amountText,
                                    onValueChange = { next ->
                                        amountText = next
                                        isAmountError = false
                                        errorMessage = null
                                    },
                                    singleLine = true,
                                    textStyle = TextStyle(
                                        fontFamily = ShareMigoFontFamily,
                                        fontSize = 30.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = c.ink,
                                        fontFeatureSettings = "tnum"
                                    ),
                                    cursorBrush = SolidColor(if (isAmountError) c.debt else c.primary),
                                    keyboardOptions = KeyboardOptions(
                                        keyboardType = KeyboardType.Decimal,
                                        imeAction = ImeAction.Done
                                    ),
                                    keyboardActions = KeyboardActions(
                                        onDone = { attemptSave() }
                                    ),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .focusRequester(amountFocusRequester)
                                )
                            }

                            BalanceImpactChip(
                                totalCents = parsedTotalCents,
                                paidByMemberId = paidByMemberId,
                                currentUserMemberId = groupSelfId,
                                previewResult = livePreviewResult,
                                currency = currency
                            )
                        }
                    }
                }

                // Side-by-Side Payer & Split Selector Tiles
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    val splitHasError = livePreviewResult is SplitCalculationResult.Error
                    Surface(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(18.dp))
                            .clickable { activeSheet = ExpenseSheet.PAYER },
                        shape = RoundedCornerShape(18.dp),
                        color = c.card,
                        border = BorderStroke(1.dp, c.line)
                    ) {
                        Column(
                            modifier = Modifier.padding(13.dp),
                            verticalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Text(
                                text = "PAID BY",
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 0.8.sp,
                                color = c.muted
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(7.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    MemberAvatar(
                                        initials = payer.initials,
                                        colorTheme = payer.avatarColorKey,
                                        size = 24.dp,
                                        avatarPhotoPath = payer.avatarPhotoPath
                                    )
                                    Text(
                                        text = if (payer.id == groupSelfId) "You" else payer.firstName,
                                        fontSize = 14.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = c.ink,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Icon(
                                    imageVector = ShareMigoIcons.ChevronDown,
                                    contentDescription = null,
                                    tint = c.muted,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                            Text(
                                text = if (payer.id == groupSelfId) "Paid out of pocket" else "Paid for group",
                                fontSize = 11.sp,
                                color = c.muted,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    Surface(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(18.dp))
                            .clickable { activeSheet = ExpenseSheet.SPLIT },
                        shape = RoundedCornerShape(18.dp),
                        color = c.card,
                        border = BorderStroke(1.dp, if (splitHasError) c.debt else c.line)
                    ) {
                        Column(
                            modifier = Modifier.padding(13.dp),
                            verticalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Text(
                                text = "SPLIT",
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 0.8.sp,
                                color = c.muted
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = ExpenseComposerHelper.formatSplitTileTitle(splitType, includedCount),
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = c.ink,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                                Icon(
                                    imageVector = ShareMigoIcons.ChevronDown,
                                    contentDescription = null,
                                    tint = c.muted,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                            Text(
                                text = if (splitHasError) {
                                    "Check split"
                                } else {
                                    ExpenseComposerHelper.formatSplitTileSubtitle(
                                        splitType = splitType,
                                        totalCents = parsedTotalCents,
                                        includedCount = includedCount,
                                        totalMembers = trip.members.size,
                                        currency = currency
                                    )
                                },
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = when {
                                    splitHasError -> c.debt
                                    parsedTotalCents != null -> c.primary
                                    else -> c.muted
                                },
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }

                // Compact inline receipt preview if attached
                if (receiptPhotoPath != null) {
                    val receiptBitmap = rememberLocalPhotoBitmap(receiptPhotoPath)
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = c.card,
                        border = BorderStroke(1.dp, c.line),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(width = 46.dp, height = 54.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(c.mint)
                                    .clickable { showReceiptLightbox = true },
                                contentAlignment = Alignment.Center
                            ) {
                                if (receiptBitmap != null) {
                                    Image(
                                        bitmap = receiptBitmap,
                                        contentDescription = "Receipt thumbnail",
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier.matchParentSize()
                                    )
                                } else {
                                    Icon(
                                        imageVector = ShareMigoIcons.Receipt,
                                        contentDescription = null,
                                        tint = c.primary,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            }
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text(
                                    text = "Receipt attached · Tap to view",
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = c.ink,
                                    modifier = Modifier.clickable { showReceiptLightbox = true }
                                )
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    SoftPillBadge(
                                        text = "Change",
                                        containerColor = c.mint,
                                        contentColor = c.primary,
                                        onClick = { activeSheet = ExpenseSheet.RECEIPT }
                                    )
                                    SoftPillBadge(
                                        text = "Remove",
                                        containerColor = c.bg,
                                        contentColor = c.debt,
                                        onClick = {
                                            val oldPath = receiptPhotoPath
                                            receiptPhotoPath = null
                                            if (oldPath != initialReceiptPath) {
                                                PhotoStorageHelper.deletePhotoIfInternal(context, oldPath)
                                            }
                                        }
                                    )
                                }
                            }
                        }
                    }
                }

                // Compact inline note preview if present
                if (notes.isNotBlank()) {
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .clickable { activeSheet = ExpenseSheet.NOTE },
                        shape = RoundedCornerShape(16.dp),
                        color = c.card,
                        border = BorderStroke(1.dp, c.line)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 11.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                imageVector = ShareMigoIcons.Edit,
                                contentDescription = null,
                                tint = c.primary,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = notes.trim(),
                                fontSize = 13.sp,
                                color = c.ink,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            Text(
                                text = "Edit",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = c.primary
                            )
                        }
                    }
                }

                val displayedError = errorMessage ?: liveAmountWarning
                if (displayedError != null) {
                    Text(
                        text = displayedError,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = c.debt,
                        modifier = Modifier.padding(horizontal = 4.dp)
                    )
                }

                Spacer(modifier = Modifier.height(6.dp))
            }

            // Keyboard-Docked Accessory Bar
            Surface(
                modifier = Modifier.fillMaxWidth(),
                color = c.card
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    HorizontalDivider(thickness = 1.dp, color = c.line)
                    Row(
                        modifier = Modifier
                            .widthIn(max = 560.dp)
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        AccessoryPillButton(
                            icon = ShareMigoIcons.Calendar,
                            label = ExpenseComposerHelper.formatExpenseDateChip(selectedDateEpochMs),
                            highlighted = false,
                            showDot = false,
                            iconTint = c.primary,
                            onClick = { showDatePicker = true }
                        )

                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            AccessoryPillButton(
                                icon = ShareMigoIcons.Camera,
                                label = "Receipt",
                                highlighted = receiptPhotoPath != null,
                                showDot = receiptPhotoPath != null,
                                iconTint = if (receiptPhotoPath != null) c.primary else c.muted,
                                onClick = { activeSheet = ExpenseSheet.RECEIPT }
                            )
                            AccessoryPillButton(
                                icon = ShareMigoIcons.Edit,
                                label = "Note",
                                highlighted = notes.isNotBlank(),
                                showDot = notes.isNotBlank(),
                                iconTint = if (notes.isNotBlank()) c.primary else c.muted,
                                onClick = { activeSheet = ExpenseSheet.NOTE }
                            )
                        }
                    }
                }
            }
        }
    }

    // Modal Bottom Sheets
    activeSheet?.let { sheet ->
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { activeSheet = null },
            sheetState = sheetState,
            containerColor = c.card,
            contentColor = c.ink
        ) {
            when (sheet) {
                ExpenseSheet.CATEGORY -> CategoryPickerSheetContent(
                    selected = categoryIcon,
                    onSelect = { icon ->
                        categoryIcon = icon
                        categoryPinned = true
                        activeSheet = null
                    },
                    onClose = { activeSheet = null }
                )

                ExpenseSheet.CURRENCY -> Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp)
                        .padding(bottom = 26.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "Expense currency",
                        fontSize = 17.sp,
                        fontWeight = FontWeight.Bold,
                        color = c.ink
                    )
                    Text(
                        text = "Changing currency keeps the entered amount as-is.",
                        fontSize = 12.sp,
                        color = c.muted
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    CurrencyOption.entries.forEach { option ->
                        val isSelected = option == selectedCurrency
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .clickable {
                                    selectedCurrency = option
                                    activeSheet = null
                                },
                            shape = RoundedCornerShape(14.dp),
                            color = if (isSelected) c.mint else c.bg,
                            border = BorderStroke(1.dp, if (isSelected) c.primary else c.line)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 14.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = "${option.symbol.trim()}  ${option.displayName}",
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = if (isSelected) c.primary else c.ink
                                )
                                if (isSelected) {
                                    Icon(
                                        imageVector = ShareMigoIcons.Check,
                                        contentDescription = "Selected",
                                        tint = c.primary,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }
                    }
                }

                ExpenseSheet.PAYER -> PayerPickerSheetContent(
                    members = trip.members,
                    groupSelfId = groupSelfId,
                    selectedMemberId = paidByMemberId,
                    onSelect = { memberId ->
                        paidByMemberId = memberId
                        errorMessage = null
                        activeSheet = null
                    },
                    onClose = { activeSheet = null }
                )

                ExpenseSheet.SPLIT -> SplitOptionsSheetContent(
                    members = trip.members,
                    groupSelfId = groupSelfId,
                    currency = currency,
                    parsedTotalCents = parsedTotalCents,
                    splitType = splitType,
                    onChangeSplitType = {
                        splitType = it
                        errorMessage = null
                    },
                    equalIncluded = equalIncluded,
                    exactInputs = exactInputs,
                    percentInputs = percentInputs,
                    shareInputs = shareInputs,
                    livePreviewResult = livePreviewResult,
                    onClearError = { errorMessage = null },
                    onDone = { activeSheet = null }
                )

                ExpenseSheet.RECEIPT -> ReceiptPickerSheetContent(
                    hasReceipt = receiptPhotoPath != null,
                    onTakePhoto = launchCamera,
                    onPickGallery = launchGallery,
                    onViewReceipt = {
                        activeSheet = null
                        showReceiptLightbox = true
                    },
                    onRemoveReceipt = {
                        val oldPath = receiptPhotoPath
                        receiptPhotoPath = null
                        if (oldPath != initialReceiptPath) {
                            PhotoStorageHelper.deletePhotoIfInternal(context, oldPath)
                        }
                        activeSheet = null
                    }
                )

                ExpenseSheet.NOTE -> NoteEditorSheetContent(
                    notes = notes,
                    onNotesChange = { notes = it },
                    onClear = {
                        notes = ""
                        activeSheet = null
                    },
                    onDone = { activeSheet = null }
                )
            }
        }
    }

    if (showDatePicker) {
        val zoneId = ZoneId.systemDefault()
        val initialDate = remember(selectedDateEpochMs) {
            Instant.ofEpochMilli(selectedDateEpochMs).atZone(zoneId).toLocalDate()
        }
        val datePickerState = rememberDatePickerState(
            initialSelectedDateMillis = ExpenseComposerHelper.localDateToUtcMidnightMillis(initialDate)
        )
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        datePickerState.selectedDateMillis?.let { utcMillis ->
                            selectedDateEpochMs = ExpenseComposerHelper.utcMidnightMillisToLocalEpochMs(
                                utcMidnightMs = utcMillis,
                                existingTimeEpochMs = selectedDateEpochMs,
                                zoneId = zoneId
                            )
                        }
                        showDatePicker = false
                    }
                ) {
                    Text("Done", color = c.primary, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showDatePicker = false }) {
                    Text("Cancel", color = c.muted)
                }
            }
        ) {
            DatePicker(state = datePickerState)
        }
    }

    pendingReceiptUri?.let { uri ->
        ReceiptPhotoAdjustDialog(
            sourceUri = uri,
            title = description.trim().ifEmpty { trip.name },
            onDismiss = { pendingReceiptUri = null },
            onReceiptSaved = { savedPath ->
                val oldPath = receiptPhotoPath
                receiptPhotoPath = savedPath
                if (oldPath != initialReceiptPath) {
                    PhotoStorageHelper.deletePhotoIfInternal(context, oldPath)
                }
                pendingReceiptUri = null
            }
        )
    }

    if (showReceiptLightbox && receiptPhotoPath != null) {
        ReceiptLightboxDialog(
            receiptPhotoPath = receiptPhotoPath!!,
            title = description.trim().ifEmpty { "Receipt" },
            onDismiss = { showReceiptLightbox = false }
        )
    }
}

@Composable
private fun BalanceImpactChip(
    totalCents: Long?,
    paidByMemberId: Long,
    currentUserMemberId: Long,
    previewResult: SplitCalculationResult?,
    currency: CurrencyOption
) {
    val c = ShareMigoTheme.colors
    val splits = (previewResult as? SplitCalculationResult.Success)?.splits
    if (totalCents == null || totalCents <= 0L || splits == null) {
        Text(
            text = currency.code,
            fontSize = 12.sp,
            fontWeight = FontWeight.SemiBold,
            color = c.muted
        )
        return
    }

    val impact = ExpenseComposerHelper.calculateBalanceImpact(
        totalCents = totalCents,
        paidByMemberId = paidByMemberId,
        currentUserMemberId = currentUserMemberId,
        splits = splits
    )

    val (label, bg, fg) = when (impact) {
        is ExpenseBalanceImpact.Lend -> Triple(
            "You lend ${CurrencyFormatter.format(impact.amountCents, currency)}",
            c.mint,
            c.primary
        )
        is ExpenseBalanceImpact.Owe -> Triple(
            "You owe ${CurrencyFormatter.format(impact.amountCents, currency)}",
            c.coralBg,
            c.debt
        )
        ExpenseBalanceImpact.AllYours -> Triple("All yours", c.bg, c.muted)
        ExpenseBalanceImpact.NotInvolved -> Triple("Not in split", c.bg, c.muted)
    }

    Surface(
        shape = RoundedCornerShape(50),
        color = bg
    ) {
        Text(
            text = label,
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold,
            color = fg,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
        )
    }
}

@Composable
private fun AccessoryPillButton(
    icon: ImageVector,
    label: String,
    highlighted: Boolean,
    showDot: Boolean,
    iconTint: Color,
    onClick: () -> Unit
) {
    val c = ShareMigoTheme.colors
    Surface(
        modifier = Modifier
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(12.dp),
        color = if (highlighted) c.mint else c.bg,
        border = BorderStroke(1.dp, if (highlighted) c.primary else c.line)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 11.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = iconTint,
                modifier = Modifier.size(15.dp)
            )
            Text(
                text = label,
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold,
                color = if (highlighted) c.primary else c.ink
            )
            if (showDot) {
                Box(
                    modifier = Modifier
                        .size(6.dp)
                        .clip(CircleShape)
                        .background(c.primary)
                )
            }
        }
    }
}

@Composable
private fun CategoryPickerSheetContent(
    selected: IconKey,
    onSelect: (IconKey) -> Unit,
    onClose: () -> Unit
) {
    val c = ShareMigoTheme.colors
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp)
            .padding(bottom = 26.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("Category", fontSize = 17.sp, fontWeight = FontWeight.Bold, color = c.ink)
            SoftPillBadge(text = "Close", containerColor = c.bg, contentColor = c.muted, onClick = onClose)
        }

        ExpenseComposerHelper.EXPENSE_CATEGORY_OPTIONS.chunked(3).forEach { rowItems ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                rowItems.forEach { option ->
                    val isSelected = option.icon == selected
                    Surface(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(16.dp))
                            .clickable { onSelect(option.icon) },
                        shape = RoundedCornerShape(16.dp),
                        color = if (isSelected) c.mint else c.bg,
                        border = BorderStroke(1.dp, if (isSelected) c.primary else c.line)
                    ) {
                        Column(
                            modifier = Modifier.padding(vertical = 14.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = ShareMigoIcons.forKey(option.icon),
                                contentDescription = option.label,
                                tint = if (isSelected) c.primary else c.ink,
                                modifier = Modifier.size(22.dp)
                            )
                            Text(
                                text = option.label,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = if (isSelected) c.primary else c.muted
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PayerPickerSheetContent(
    members: List<Member>,
    groupSelfId: Long,
    selectedMemberId: Long,
    onSelect: (Long) -> Unit,
    onClose: () -> Unit
) {
    val c = ShareMigoTheme.colors
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp)
            .padding(bottom = 26.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("Who paid?", fontSize = 17.sp, fontWeight = FontWeight.Bold, color = c.ink)
            SoftPillBadge(text = "Close", containerColor = c.bg, contentColor = c.muted, onClick = onClose)
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 340.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            members.forEach { member ->
                val isSelected = member.id == selectedMemberId
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .clickable { onSelect(member.id) },
                    shape = RoundedCornerShape(16.dp),
                    color = if (isSelected) c.mint else c.bg,
                    border = BorderStroke(1.dp, if (isSelected) c.primary else c.line)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 11.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            MemberAvatar(
                                initials = member.initials,
                                colorTheme = member.avatarColorKey,
                                size = 32.dp,
                                avatarPhotoPath = member.avatarPhotoPath
                            )
                            Text(
                                text = if (member.id == groupSelfId) ProfileHelper.formatCurrentUserLabel(member.name) else member.name,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = c.ink
                            )
                        }
                        if (isSelected) {
                            Icon(
                                imageVector = ShareMigoIcons.Check,
                                contentDescription = "Selected",
                                tint = c.primary,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SplitOptionsSheetContent(
    members: List<Member>,
    groupSelfId: Long,
    currency: CurrencyOption,
    parsedTotalCents: Long?,
    splitType: SplitType,
    onChangeSplitType: (SplitType) -> Unit,
    equalIncluded: MutableMap<Long, Boolean>,
    exactInputs: MutableMap<Long, String>,
    percentInputs: MutableMap<Long, String>,
    shareInputs: MutableMap<Long, Int>,
    livePreviewResult: SplitCalculationResult?,
    onClearError: () -> Unit,
    onDone: () -> Unit
) {
    val c = ShareMigoTheme.colors
    val previewSplits = (livePreviewResult as? SplitCalculationResult.Success)?.splits
    val splitHasError = livePreviewResult is SplitCalculationResult.Error

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp)
            .padding(bottom = 26.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text("Split options", fontSize = 17.sp, fontWeight = FontWeight.Bold, color = c.ink)
                Text(
                    text = if (parsedTotalCents != null) {
                        "Total ${CurrencyFormatter.format(parsedTotalCents, currency)}"
                    } else {
                        "Enter an amount to preview each share"
                    },
                    fontSize = 12.sp,
                    color = c.muted
                )
            }
            Surface(
                modifier = Modifier
                    .clip(RoundedCornerShape(50))
                    .clickable(onClick = onDone),
                shape = RoundedCornerShape(50),
                color = c.primary
            ) {
                Text(
                    text = "Done",
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                    color = c.onPrimary,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                )
            }
        }

        // Split mode tabs
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            SplitType.entries.forEach { mode ->
                val selected = mode == splitType
                Surface(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(12.dp))
                        .clickable { onChangeSplitType(mode) },
                    shape = RoundedCornerShape(12.dp),
                    color = if (selected) c.mint else c.bg,
                    border = BorderStroke(1.dp, if (selected) c.primary else c.line)
                ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 9.dp)
                    ) {
                        Text(
                            text = mode.label,
                            fontSize = 12.sp,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.SemiBold,
                            color = if (selected) c.primary else c.muted
                        )
                    }
                }
            }
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 320.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            members.forEach { member ->
                val memberName = if (member.id == groupSelfId) ProfileHelper.formatCurrentUserLabel(member.firstName) else member.name
                val shareCents = previewSplits?.get(member.id)
                when (splitType) {
                    SplitType.EQUAL -> {
                        val checked = equalIncluded[member.id] == true
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .clickable {
                                    equalIncluded[member.id] = !checked
                                    onClearError()
                                },
                            shape = RoundedCornerShape(14.dp),
                            color = c.bg,
                            border = BorderStroke(1.dp, if (checked) c.mintBorder else c.line)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 10.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Checkbox(
                                    checked = checked,
                                    onCheckedChange = {
                                        equalIncluded[member.id] = it
                                        onClearError()
                                    },
                                    colors = CheckboxDefaults.colors(checkedColor = c.primary)
                                )
                                MemberAvatar(
                                    initials = member.initials,
                                    colorTheme = member.avatarColorKey,
                                    size = 28.dp,
                                    avatarPhotoPath = member.avatarPhotoPath
                                )
                                Spacer(modifier = Modifier.width(10.dp))
                                Text(
                                    text = memberName,
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Medium,
                                    color = c.ink,
                                    modifier = Modifier.weight(1f)
                                )
                                Text(
                                    text = if (checked && shareCents != null && shareCents > 0L) {
                                        CurrencyFormatter.format(shareCents, currency)
                                    } else {
                                        "—"
                                    },
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = if (checked && shareCents != null) c.ink else c.muted
                                )
                            }
                        }
                    }

                    SplitType.EXACT -> {
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = c.bg,
                            border = BorderStroke(1.dp, c.line),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                MemberAvatar(
                                    initials = member.initials,
                                    colorTheme = member.avatarColorKey,
                                    size = 28.dp,
                                    avatarPhotoPath = member.avatarPhotoPath
                                )
                                Text(
                                    text = memberName,
                                    fontSize = 14.sp,
                                    color = c.ink,
                                    modifier = Modifier.weight(1f)
                                )
                                OutlinedTextField(
                                    value = exactInputs[member.id].orEmpty(),
                                    onValueChange = {
                                        exactInputs[member.id] = it
                                        onClearError()
                                    },
                                    isError = splitHasError,
                                    placeholder = { Text("0.00") },
                                    singleLine = true,
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                    modifier = Modifier.width(110.dp)
                                )
                            }
                        }
                    }

                    SplitType.PERCENT -> {
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = c.bg,
                            border = BorderStroke(1.dp, c.line),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                MemberAvatar(
                                    initials = member.initials,
                                    colorTheme = member.avatarColorKey,
                                    size = 28.dp,
                                    avatarPhotoPath = member.avatarPhotoPath
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(memberName, fontSize = 14.sp, color = c.ink)
                                    if (shareCents != null) {
                                        Text(
                                            text = CurrencyFormatter.format(shareCents, currency),
                                            fontSize = 11.sp,
                                            color = c.muted
                                        )
                                    }
                                }
                                OutlinedTextField(
                                    value = percentInputs[member.id].orEmpty(),
                                    onValueChange = {
                                        percentInputs[member.id] = it
                                        onClearError()
                                    },
                                    isError = splitHasError,
                                    suffix = { Text("%") },
                                    singleLine = true,
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                    modifier = Modifier.width(104.dp)
                                )
                            }
                        }
                    }

                    SplitType.SHARES -> {
                        val count = shareInputs[member.id] ?: 0
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = c.bg,
                            border = BorderStroke(1.dp, c.line),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                MemberAvatar(
                                    initials = member.initials,
                                    colorTheme = member.avatarColorKey,
                                    size = 28.dp,
                                    avatarPhotoPath = member.avatarPhotoPath
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(memberName, fontSize = 14.sp, color = c.ink)
                                    if (shareCents != null) {
                                        Text(
                                            text = CurrencyFormatter.format(shareCents, currency),
                                            fontSize = 11.sp,
                                            color = c.muted
                                        )
                                    }
                                }
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    ShareStepperButton(
                                        label = "−",
                                        highlighted = false,
                                        onClick = {
                                            shareInputs[member.id] = (count - 1).coerceAtLeast(0)
                                            onClearError()
                                        }
                                    )
                                    Text(
                                        text = "${count}x",
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = c.ink
                                    )
                                    ShareStepperButton(
                                        label = "+",
                                        highlighted = true,
                                        onClick = {
                                            shareInputs[member.id] = count + 1
                                            onClearError()
                                        }
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        if (livePreviewResult is SplitCalculationResult.Error) {
            Text(
                text = livePreviewResult.message,
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold,
                color = c.debt
            )
        }
    }
}

@Composable
private fun ShareStepperButton(
    label: String,
    highlighted: Boolean,
    onClick: () -> Unit
) {
    val c = ShareMigoTheme.colors
    Surface(
        modifier = Modifier
            .size(30.dp)
            .clip(RoundedCornerShape(9.dp))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(9.dp),
        color = if (highlighted) c.mint else c.card,
        border = BorderStroke(1.dp, if (highlighted) c.mintBorder else c.line)
    ) {
        Box(contentAlignment = Alignment.Center) {
            Text(
                text = label,
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold,
                color = if (highlighted) c.primary else c.ink
            )
        }
    }
}

@Composable
private fun ReceiptPickerSheetContent(
    hasReceipt: Boolean,
    onTakePhoto: () -> Unit,
    onPickGallery: () -> Unit,
    onViewReceipt: () -> Unit,
    onRemoveReceipt: () -> Unit
) {
    val c = ShareMigoTheme.colors
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp)
            .padding(bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Text("Receipt photo", fontSize = 17.sp, fontWeight = FontWeight.Bold, color = c.ink)
        Text(
            text = "Attach a photo of the bill so everyone in the trip can check details later.",
            fontSize = 13.sp,
            color = c.muted
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            ShareMigoButton(
                text = "Take photo",
                icon = ShareMigoIcons.Camera,
                onClick = onTakePhoto,
                modifier = Modifier.weight(1f)
            )
            ShareMigoButton(
                text = "Gallery",
                icon = ShareMigoIcons.Receipt,
                isSecondary = true,
                onClick = onPickGallery,
                modifier = Modifier.weight(1f)
            )
        }

        if (hasReceipt) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                SoftPillBadge(
                    text = "View full receipt",
                    containerColor = c.mint,
                    contentColor = c.primary,
                    onClick = onViewReceipt
                )
                SoftPillBadge(
                    text = "Remove receipt",
                    containerColor = c.coralBg,
                    contentColor = c.debt,
                    onClick = onRemoveReceipt
                )
            }
        }
    }
}

@Composable
private fun NoteEditorSheetContent(
    notes: String,
    onNotesChange: (String) -> Unit,
    onClear: () -> Unit,
    onDone: () -> Unit
) {
    val c = ShareMigoTheme.colors
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp)
            .padding(bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("Expense note", fontSize = 17.sp, fontWeight = FontWeight.Bold, color = c.ink)
            if (notes.isNotBlank()) {
                SoftPillBadge(
                    text = "Clear",
                    containerColor = c.bg,
                    contentColor = c.debt,
                    onClick = onClear
                )
            }
        }

        OutlinedTextField(
            value = notes,
            onValueChange = onNotesChange,
            placeholder = { Text("Add a short note (e.g. tip included, terrace table)…") },
            minLines = 3,
            maxLines = 5,
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
            modifier = Modifier.fillMaxWidth()
        )

        ShareMigoButton(
            text = "Done",
            onClick = onDone,
            modifier = Modifier.fillMaxWidth()
        )
    }
}
