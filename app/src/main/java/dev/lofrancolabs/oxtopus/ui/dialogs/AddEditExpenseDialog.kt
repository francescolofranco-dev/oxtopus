package dev.lofrancolabs.oxtopus.ui.dialogs

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuAnchorType
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import dev.lofrancolabs.oxtopus.data.PhotoStorageHelper
import dev.lofrancolabs.oxtopus.domain.CurrencyFormatter
import dev.lofrancolabs.oxtopus.domain.SplitCalculationResult
import dev.lofrancolabs.oxtopus.domain.SplitCalculator
import dev.lofrancolabs.oxtopus.model.ActivityItemUiModel
import dev.lofrancolabs.oxtopus.model.GroupSummary
import dev.lofrancolabs.oxtopus.model.SplitType
import dev.lofrancolabs.oxtopus.ui.components.ShareMigoButton
import dev.lofrancolabs.oxtopus.ui.components.SoftPillBadge
import dev.lofrancolabs.oxtopus.ui.components.rememberLocalPhotoBitmap
import dev.lofrancolabs.oxtopus.ui.icons.ShareMigoIcons
import dev.lofrancolabs.oxtopus.ui.theme.ShareMigoTheme
import java.math.BigDecimal
import java.math.RoundingMode
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun AddEditExpenseDialog(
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
        splitsByMember: Map<Long, Long>,
        notes: String,
        receiptPhotoPath: String?,
        createdAtEpochMs: Long?
    ) -> Unit
) {
    val c = ShareMigoTheme.colors
    val context = LocalContext.current
    val currency = trip.currency
    val groupSelfId = trip.identityMemberId

    val initialReceiptPath = remember(editingExpense?.id) { editingExpense?.receiptPhotoPath }

    var description by remember { mutableStateOf(editingExpense?.description ?: "") }
    var amountText by remember {
        mutableStateOf(
            editingExpense?.let { CurrencyFormatter.centsToInputString(it.totalAmountCents, currency) } ?: ""
        )
    }
    var notes by remember { mutableStateOf(editingExpense?.notes ?: "") }
    var receiptPhotoPath by remember(editingExpense?.id) { mutableStateOf(editingExpense?.receiptPhotoPath) }
    var pendingReceiptUri by remember { mutableStateOf<Uri?>(null) }
    var pendingCameraUri by remember { mutableStateOf<Uri?>(null) }
    var showReceiptLightbox by remember { mutableStateOf(false) }

    var paidByMemberId by remember {
        mutableStateOf(editingExpense?.paidByMemberId ?: groupSelfId)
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

    val shareInputs = remember(trip.id) {
        mutableStateMapOf<Long, String>().apply {
            trip.members.forEach { member -> this[member.id] = "1" }
        }
    }

    var payerMenuExpanded by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    val receiptGalleryLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            pendingReceiptUri = uri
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

    val parsedTotalCents = CurrencyFormatter.parseInputToCents(amountText, currency)

    val livePreviewResult = parsedTotalCents?.let { totalCents ->
        when (splitType) {
            SplitType.EQUAL -> {
                val ids = trip.members.filter { equalIncluded[it.id] == true }.map { it.id }
                SplitCalculator.calculateEqualSplits(totalCents, ids, paidByMemberId)
            }
            SplitType.EXACT -> {
                val map = trip.members.associate { member ->
                    val raw = exactInputs[member.id].orEmpty()
                    val cents = CurrencyFormatter.parseInputToCents(raw, currency) ?: 0L
                    member.id to cents
                }
                SplitCalculator.validateAndBuildExactSplits(totalCents, map)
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
                    val shares = shareInputs[member.id].orEmpty().trim().toIntOrNull() ?: 0
                    member.id to shares
                }
                SplitCalculator.validateAndBuildShareSplits(totalCents, map)
            }
        }
    }

    Dialog(
        onDismissRequest = dismissWithoutSaving,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 24.dp),
            shape = RoundedCornerShape(26.dp),
            color = c.card
        ) {
            Column(
                modifier = Modifier
                    .verticalScroll(rememberScrollState())
                    .padding(22.dp)
            ) {
                Text(
                    text = if (editingExpense == null) "Add an expense" else "Edit expense",
                    style = MaterialTheme.typography.titleMedium,
                    color = c.ink
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "In ${trip.name} · ${currency.code}",
                    style = MaterialTheme.typography.bodySmall,
                    color = c.muted
                )

                Spacer(modifier = Modifier.height(14.dp))

                OutlinedTextField(
                    value = description,
                    onValueChange = {
                        description = it
                        errorMessage = null
                    },
                    label = { Text("Description") },
                    placeholder = { Text("Dinner, groceries…") },
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                Spacer(modifier = Modifier.height(10.dp))

                OutlinedTextField(
                    value = amountText,
                    onValueChange = {
                        amountText = it
                        errorMessage = null
                    },
                    label = { Text("Total amount (${currency.symbol.trim()})") },
                    placeholder = { Text("0.00") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                Spacer(modifier = Modifier.height(12.dp))

                // Receipt attachment (optional)
                Text("Receipt (optional)", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = c.muted)
                Spacer(modifier = Modifier.height(6.dp))
                val receiptBitmap = rememberLocalPhotoBitmap(receiptPhotoPath)
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = c.bg,
                    border = BorderStroke(1.dp, c.line),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    if (receiptPhotoPath == null) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = "Attach a receipt photo for easy checking later.",
                                style = MaterialTheme.typography.bodySmall,
                                color = c.muted
                            )
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                ReceiptSourcePill(
                                    icon = ShareMigoIcons.Receipt,
                                    label = "Upload receipt",
                                    highlighted = true,
                                    onClick = launchGallery
                                )
                                ReceiptSourcePill(
                                    icon = ShareMigoIcons.Camera,
                                    label = "Take photo",
                                    highlighted = false,
                                    onClick = launchCamera
                                )
                            }
                        }
                    } else {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(width = 56.dp, height = 68.dp)
                                    .clip(RoundedCornerShape(12.dp))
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
                                        modifier = Modifier.size(22.dp)
                                    )
                                }
                            }
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = "Receipt attached · Tap to view",
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = c.ink,
                                    modifier = Modifier.clickable { showReceiptLightbox = true }
                                )
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    SoftPillBadge(
                                        text = "Change",
                                        containerColor = c.mint,
                                        contentColor = c.primary,
                                        onClick = launchGallery
                                    )
                                    SoftPillBadge(
                                        text = "Camera",
                                        containerColor = c.card,
                                        contentColor = c.primary,
                                        onClick = launchCamera
                                    )
                                    SoftPillBadge(
                                        text = "Remove",
                                        containerColor = c.card,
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

                Spacer(modifier = Modifier.height(12.dp))

                // Paid by dropdown
                val payerMember = trip.members.firstOrNull { it.id == paidByMemberId }
                ExposedDropdownMenuBox(
                    expanded = payerMenuExpanded,
                    onExpandedChange = { payerMenuExpanded = !payerMenuExpanded }
                ) {
                    OutlinedTextField(
                        value = if (payerMember?.id == groupSelfId) "You (${payerMember.name})" else payerMember?.name.orEmpty(),
                        onValueChange = {},
                        readOnly = true,
                        label = { Text("Paid by") },
                        trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = payerMenuExpanded) },
                        modifier = Modifier
                            .menuAnchor(ExposedDropdownMenuAnchorType.PrimaryNotEditable)
                            .fillMaxWidth()
                    )
                    ExposedDropdownMenu(
                        expanded = payerMenuExpanded,
                        onDismissRequest = { payerMenuExpanded = false }
                    ) {
                        trip.members.forEach { member ->
                            DropdownMenuItem(
                                text = {
                                    Text(if (member.id == groupSelfId) "You (${member.name})" else member.name)
                                },
                                onClick = {
                                    paidByMemberId = member.id
                                    payerMenuExpanded = false
                                }
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                // Split mode selector
                Text("Split method", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = c.muted)
                Spacer(modifier = Modifier.height(6.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    SplitType.entries.forEach { mode ->
                        val selected = mode == splitType
                        Surface(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(11.dp))
                                .clickable {
                                    splitType = mode
                                    errorMessage = null
                                },
                            shape = RoundedCornerShape(11.dp),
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

                Spacer(modifier = Modifier.height(10.dp))

                // Per-member split inputs
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = c.bg,
                    border = BorderStroke(1.dp, c.line),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        val previewSplits = (livePreviewResult as? SplitCalculationResult.Success)?.splits
                        trip.members.forEach { member ->
                            val memberName = if (member.id == groupSelfId) "You (${member.firstName})" else member.name
                            when (splitType) {
                                SplitType.EQUAL -> {
                                    val checked = equalIncluded[member.id] == true
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(10.dp))
                                            .clickable { equalIncluded[member.id] = !checked }
                                            .padding(vertical = 2.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Checkbox(
                                            checked = checked,
                                            onCheckedChange = { equalIncluded[member.id] = it },
                                            colors = CheckboxDefaults.colors(checkedColor = c.primary)
                                        )
                                        Text(
                                            text = memberName,
                                            fontSize = 14.sp,
                                            color = c.ink,
                                            modifier = Modifier.weight(1f)
                                        )
                                        val share = previewSplits?.get(member.id) ?: 0L
                                        Text(
                                            text = if (checked && share > 0L) CurrencyFormatter.format(share, currency) else "—",
                                            fontSize = 13.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            color = c.muted
                                        )
                                    }
                                }
                                SplitType.EXACT -> {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        Text(memberName, fontSize = 14.sp, color = c.ink, modifier = Modifier.weight(1f))
                                        OutlinedTextField(
                                            value = exactInputs[member.id].orEmpty(),
                                            onValueChange = {
                                                exactInputs[member.id] = it
                                                errorMessage = null
                                            },
                                            placeholder = { Text("0.00") },
                                            singleLine = true,
                                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                            modifier = Modifier.width(110.dp)
                                        )
                                    }
                                }
                                SplitType.PERCENT -> {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(memberName, fontSize = 14.sp, color = c.ink)
                                            val share = previewSplits?.get(member.id)
                                            if (share != null) {
                                                Text(
                                                    text = CurrencyFormatter.format(share, currency),
                                                    fontSize = 11.sp,
                                                    color = c.muted
                                                )
                                            }
                                        }
                                        OutlinedTextField(
                                            value = percentInputs[member.id].orEmpty(),
                                            onValueChange = {
                                                percentInputs[member.id] = it
                                                errorMessage = null
                                            },
                                            suffix = { Text("%") },
                                            singleLine = true,
                                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                            modifier = Modifier.width(110.dp)
                                        )
                                    }
                                }
                                SplitType.SHARES -> {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(memberName, fontSize = 14.sp, color = c.ink)
                                            val share = previewSplits?.get(member.id)
                                            if (share != null) {
                                                Text(
                                                    text = CurrencyFormatter.format(share, currency),
                                                    fontSize = 11.sp,
                                                    color = c.muted
                                                )
                                            }
                                        }
                                        OutlinedTextField(
                                            value = shareInputs[member.id].orEmpty(),
                                            onValueChange = {
                                                shareInputs[member.id] = it.filter { ch -> ch.isDigit() }
                                                errorMessage = null
                                            },
                                            suffix = { Text("x") },
                                            singleLine = true,
                                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                            modifier = Modifier.width(96.dp)
                                        )
                                    }
                                }
                            }
                        }

                        if (livePreviewResult is SplitCalculationResult.Error) {
                            Text(
                                text = livePreviewResult.message,
                                fontSize = 12.sp,
                                color = c.debt,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = { Text("Notes (optional)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                if (errorMessage != null) {
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = errorMessage!!,
                        color = c.debt,
                        fontSize = 12.sp,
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
                        onClick = dismissWithoutSaving,
                        modifier = Modifier.weight(1f)
                    )
                    ShareMigoButton(
                        text = "Save expense",
                        onClick = {
                            if (description.isBlank()) {
                                errorMessage = "Enter a description."
                                return@ShareMigoButton
                            }
                            if (parsedTotalCents == null) {
                                errorMessage = "Enter a valid amount greater than zero."
                                return@ShareMigoButton
                            }
                            when (val res = livePreviewResult) {
                                is SplitCalculationResult.Success -> {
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
                                        res.splits,
                                        notes.trim(),
                                        receiptPhotoPath,
                                        editingExpense?.createdAtEpochMs
                                    )
                                }
                                is SplitCalculationResult.Error -> errorMessage = res.message
                                null -> errorMessage = "Enter a valid amount."
                            }
                        },
                        modifier = Modifier.weight(1f)
                    )
                }
            }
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
private fun ReceiptSourcePill(
    icon: ImageVector,
    label: String,
    highlighted: Boolean,
    onClick: () -> Unit
) {
    val c = ShareMigoTheme.colors
    Surface(
        modifier = Modifier
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(12.dp),
        color = if (highlighted) c.mint else c.card,
        border = BorderStroke(1.dp, if (highlighted) c.mintBorder else c.line)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = c.primary,
                modifier = Modifier.size(16.dp)
            )
            Text(
                text = label,
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold,
                color = c.primary
            )
        }
    }
}
