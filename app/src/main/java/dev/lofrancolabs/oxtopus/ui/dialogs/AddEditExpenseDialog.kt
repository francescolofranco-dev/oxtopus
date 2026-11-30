package dev.lofrancolabs.oxtopus.ui.dialogs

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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import dev.lofrancolabs.oxtopus.domain.CurrencyFormatter
import dev.lofrancolabs.oxtopus.domain.SplitCalculationResult
import dev.lofrancolabs.oxtopus.domain.SplitCalculator
import dev.lofrancolabs.oxtopus.model.ActivityItemUiModel
import dev.lofrancolabs.oxtopus.model.CurrencyOption
import dev.lofrancolabs.oxtopus.model.GroupSummary
import dev.lofrancolabs.oxtopus.model.IconKey
import dev.lofrancolabs.oxtopus.model.SplitType
import dev.lofrancolabs.oxtopus.ui.components.ShareMigoButton
import dev.lofrancolabs.oxtopus.ui.icons.ShareMigoIcons
import dev.lofrancolabs.oxtopus.ui.theme.ShareMigoTheme
import java.math.BigDecimal
import java.math.RoundingMode
import java.util.Locale

private val expenseCategoryIcons = listOf(
    IconKey.RECEIPT to "Receipt",
    IconKey.COFFEE to "Coffee",
    IconKey.PLANE to "Trip",
    IconKey.HOME to "Home",
    IconKey.USERS to "Shared"
)

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun AddEditExpenseDialog(
    groups: List<GroupSummary>,
    initialGroupId: Long?,
    editingExpense: ActivityItemUiModel? = null,
    onDismiss: () -> Unit,
    onSave: (
        expenseId: Long?,
        groupId: Long,
        description: String,
        totalAmountCents: Long,
        paidByMemberId: Long,
        splitType: SplitType,
        categoryIcon: IconKey,
        splitsByMember: Map<Long, Long>,
        notes: String,
        createdAtEpochMs: Long?
    ) -> Unit
) {
    val c = ShareMigoTheme.colors
    val initialGroup = groups.firstOrNull { it.id == (editingExpense?.groupId ?: initialGroupId) }
        ?: groups.first()

    var selectedGroupId by remember { mutableStateOf(initialGroup.id) }
    val selectedGroup = groups.firstOrNull { it.id == selectedGroupId } ?: initialGroup
    val currency = selectedGroup.currency
    val groupSelfId = selectedGroup.identityMemberId

    var description by remember { mutableStateOf(editingExpense?.description ?: "") }
    var amountText by remember {
        mutableStateOf(
            editingExpense?.let { CurrencyFormatter.centsToInputString(it.totalAmountCents, initialGroup.currency) } ?: ""
        )
    }
    var notes by remember { mutableStateOf(editingExpense?.notes ?: "") }

    var paidByMemberId by remember {
        mutableStateOf(editingExpense?.paidByMemberId ?: groupSelfId)
    }
    if (selectedGroup.members.none { it.id == paidByMemberId }) {
        paidByMemberId = selectedGroup.members.firstOrNull { it.id == groupSelfId }?.id
            ?: selectedGroup.members.first().id
    }

    var splitType by remember { mutableStateOf(editingExpense?.splitType ?: SplitType.EQUAL) }
    var categoryIcon by remember { mutableStateOf(editingExpense?.categoryIcon ?: IconKey.RECEIPT) }

    val equalIncluded = remember(selectedGroupId, editingExpense) {
        mutableStateMapOf<Long, Boolean>().apply {
            val existingIds = editingExpense?.shares?.map { it.member.id }?.toSet()
            selectedGroup.members.forEach { member ->
                this[member.id] = existingIds?.contains(member.id) ?: true
            }
        }
    }

    val exactInputs = remember(selectedGroupId, editingExpense) {
        mutableStateMapOf<Long, String>().apply {
            val existingMap = editingExpense?.shares?.associate { it.member.id to it.owedAmountCents }.orEmpty()
            selectedGroup.members.forEach { member ->
                val cents = existingMap[member.id] ?: 0L
                this[member.id] = if (cents > 0L) CurrencyFormatter.centsToInputString(cents, currency) else ""
            }
        }
    }

    val percentInputs = remember(selectedGroupId, editingExpense) {
        mutableStateMapOf<Long, String>().apply {
            val n = selectedGroup.members.size.coerceAtLeast(1)
            val basePct = 100.0 / n
            selectedGroup.members.forEachIndexed { idx, member ->
                val pct = if (idx == 0) 100.0 - basePct * (n - 1) else basePct
                this[member.id] = String.format(Locale.US, "%.2f", pct).trimEnd('0').trimEnd('.')
            }
        }
    }

    val shareInputs = remember(selectedGroupId) {
        mutableStateMapOf<Long, String>().apply {
            selectedGroup.members.forEach { member -> this[member.id] = "1" }
        }
    }

    var groupMenuExpanded by remember { mutableStateOf(false) }
    var payerMenuExpanded by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    val parsedTotalCents = CurrencyFormatter.parseInputToCents(amountText, currency)

    val livePreviewResult = parsedTotalCents?.let { totalCents ->
        when (splitType) {
            SplitType.EQUAL -> {
                val ids = selectedGroup.members.filter { equalIncluded[it.id] == true }.map { it.id }
                SplitCalculator.calculateEqualSplits(totalCents, ids, paidByMemberId)
            }
            SplitType.EXACT -> {
                val map = selectedGroup.members.associate { member ->
                    val raw = exactInputs[member.id].orEmpty()
                    val cents = CurrencyFormatter.parseInputToCents(raw, currency) ?: 0L
                    member.id to cents
                }
                SplitCalculator.validateAndBuildExactSplits(totalCents, map)
            }
            SplitType.PERCENT -> {
                val map = selectedGroup.members.associate { member ->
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
                val map = selectedGroup.members.associate { member ->
                    val shares = shareInputs[member.id].orEmpty().trim().toIntOrNull() ?: 0
                    member.id to shares
                }
                SplitCalculator.validateAndBuildShareSplits(totalCents, map)
            }
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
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
                    text = "Split fairly between trip members.",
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

                // Category icons
                Text("Category", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = c.muted)
                Spacer(modifier = Modifier.height(6.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    expenseCategoryIcons.forEach { (iconKey, label) ->
                        val selected = categoryIcon == iconKey
                        Surface(
                            modifier = Modifier
                                .clip(RoundedCornerShape(12.dp))
                                .clickable { categoryIcon = iconKey },
                            shape = RoundedCornerShape(12.dp),
                            color = if (selected) c.mint else c.bg,
                            border = BorderStroke(1.dp, if (selected) c.primary else c.line)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = ShareMigoIcons.forKey(iconKey),
                                    contentDescription = label,
                                    tint = if (selected) c.primary else c.muted,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = label,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = if (selected) c.primary else c.muted
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                // Group dropdown
                ExposedDropdownMenuBox(
                    expanded = groupMenuExpanded,
                    onExpandedChange = { groupMenuExpanded = !groupMenuExpanded }
                ) {
                    OutlinedTextField(
                        value = selectedGroup.name,
                        onValueChange = {},
                        readOnly = true,
                        label = { Text("Trip") },
                        trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = groupMenuExpanded) },
                        modifier = Modifier
                            .menuAnchor(ExposedDropdownMenuAnchorType.PrimaryNotEditable)
                            .fillMaxWidth()
                    )
                    ExposedDropdownMenu(
                        expanded = groupMenuExpanded,
                        onDismissRequest = { groupMenuExpanded = false }
                    ) {
                        groups.forEach { group ->
                            DropdownMenuItem(
                                text = { Text(group.name) },
                                onClick = {
                                    selectedGroupId = group.id
                                    groupMenuExpanded = false
                                }
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                // Paid by dropdown
                val payerMember = selectedGroup.members.firstOrNull { it.id == paidByMemberId }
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
                        selectedGroup.members.forEach { member ->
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
                            androidx.compose.foundation.layout.Box(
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
                        selectedGroup.members.forEach { member ->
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
                        onClick = onDismiss,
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
                                    onSave(
                                        editingExpense?.id,
                                        selectedGroup.id,
                                        description.trim(),
                                        parsedTotalCents,
                                        paidByMemberId,
                                        splitType,
                                        categoryIcon,
                                        res.splits,
                                        notes.trim(),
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
}
