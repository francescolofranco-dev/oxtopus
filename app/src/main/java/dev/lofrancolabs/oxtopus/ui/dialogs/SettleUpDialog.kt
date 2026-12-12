package dev.lofrancolabs.oxtopus.ui.dialogs

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuAnchorType
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import dev.lofrancolabs.oxtopus.domain.CurrencyFormatter
import dev.lofrancolabs.oxtopus.domain.ProfileHelper
import dev.lofrancolabs.oxtopus.model.CurrencyOption
import dev.lofrancolabs.oxtopus.model.GroupDetailUiModel
import dev.lofrancolabs.oxtopus.model.SuggestedTransfer
import dev.lofrancolabs.oxtopus.ui.components.ShareMigoButton
import dev.lofrancolabs.oxtopus.ui.components.SoftPillBadge
import dev.lofrancolabs.oxtopus.ui.icons.ShareMigoIcons
import dev.lofrancolabs.oxtopus.ui.theme.ShareMigoTheme

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun SettleUpDialog(
    groupDetails: List<GroupDetailUiModel>,
    initialGroupId: Long? = null,
    initialTransfer: SuggestedTransfer? = null,
    onInviteFriends: ((Long) -> Unit)? = null,
    onDismiss: () -> Unit,
    onConfirmSettlement: (
        groupId: Long,
        payerMemberId: Long,
        receiverMemberId: Long,
        amountCents: Long,
        notes: String,
        currency: CurrencyOption
    ) -> Unit
) {
    val c = ShareMigoTheme.colors
    val initialDetail = groupDetails.firstOrNull { it.summary.id == initialGroupId }
        ?: groupDetails.firstOrNull { it.suggestedTransfers.isNotEmpty() }
        ?: groupDetails.first()

    var selectedGroupId by remember { mutableStateOf(initialDetail.summary.id) }
    val activeDetail = groupDetails.firstOrNull { it.summary.id == selectedGroupId } ?: initialDetail
    val members = activeDetail.summary.members
    val isSoloTrip = members.size <= 1
    val groupSelfId = activeDetail.summary.identityMemberId

    val defaultTransfer = initialTransfer ?: activeDetail.suggestedTransfers.firstOrNull { it.involvesCurrentUser }
        ?: activeDetail.suggestedTransfers.firstOrNull()

    var selectedCurrency by remember(selectedGroupId) {
        mutableStateOf(defaultTransfer?.currency ?: activeDetail.summary.currency)
    }
    val currency = selectedCurrency

    var payerId by remember {
        mutableStateOf(defaultTransfer?.fromMemberId ?: groupSelfId)
    }
    var receiverId by remember {
        mutableStateOf(
            defaultTransfer?.toMemberId
                ?: members.firstOrNull { it.id != payerId }?.id
                ?: groupSelfId
        )
    }
    var amountText by remember {
        mutableStateOf(
            defaultTransfer?.let { CurrencyFormatter.centsToInputString(it.amountCents, initialDetail.summary.currency) } ?: ""
        )
    }
    var notes by remember { mutableStateOf("") }

    var groupMenuExpanded by remember { mutableStateOf(false) }
    var payerMenuExpanded by remember { mutableStateOf(false) }
    var receiverMenuExpanded by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var isMemberError by remember { mutableStateOf(false) }
    var isAmountError by remember { mutableStateOf(false) }

    val parsedAmount = CurrencyFormatter.parseInputToCents(amountText, currency)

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
                    text = "Record a settlement",
                    style = MaterialTheme.typography.titleMedium,
                    color = c.ink
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "This records a balance adjustment only. No payment is sent.",
                    style = MaterialTheme.typography.bodySmall,
                    color = c.muted
                )

                Spacer(modifier = Modifier.height(14.dp))

                ExposedDropdownMenuBox(
                    expanded = groupMenuExpanded,
                    onExpandedChange = { groupMenuExpanded = !groupMenuExpanded }
                ) {
                    OutlinedTextField(
                        value = activeDetail.summary.name,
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
                        groupDetails.forEach { detail ->
                            DropdownMenuItem(
                                text = { Text(detail.summary.name) },
                                onClick = {
                                    selectedGroupId = detail.summary.id
                                    val nextCurrency = detail.summary.currency
                                    val first = detail.suggestedTransfers.firstOrNull()
                                    if (first != null) {
                                        payerId = first.fromMemberId
                                        receiverId = first.toMemberId
                                        amountText = CurrencyFormatter.centsToInputString(first.amountCents, first.currency)
                                        selectedCurrency = first.currency
                                    } else {
                                        val nextSelfId = detail.summary.identityMemberId
                                        payerId = nextSelfId
                                        receiverId = detail.summary.members.firstOrNull { it.id != nextSelfId }?.id ?: nextSelfId
                                        amountText = ""
                                        selectedCurrency = nextCurrency
                                    }
                                    groupMenuExpanded = false
                                    errorMessage = null
                                    isMemberError = false
                                    isAmountError = false
                                }
                            )
                        }
                    }
                }

                if (isSoloTrip) {
                    Spacer(modifier = Modifier.height(12.dp))
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = c.bg,
                        border = BorderStroke(1.dp, c.line),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "Add another person to record a person-to-person payment, or use Settle whole trip from the trip screen.",
                            style = MaterialTheme.typography.bodySmall,
                            color = c.muted,
                            modifier = Modifier.padding(12.dp)
                        )
                    }
                    Spacer(modifier = Modifier.height(18.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        ShareMigoButton(
                            text = "Close",
                            isSecondary = true,
                            onClick = onDismiss,
                            modifier = Modifier.weight(1f)
                        )
                        if (onInviteFriends != null) {
                            ShareMigoButton(
                                text = "Invite friends",
                                icon = ShareMigoIcons.Share,
                                onClick = { onInviteFriends(activeDetail.summary.id) },
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                } else {
                    if (activeDetail.suggestedTransfers.isNotEmpty()) {
                        Spacer(modifier = Modifier.height(12.dp))
                        Text("Suggested balances", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = c.muted)
                        Spacer(modifier = Modifier.height(6.dp))
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            activeDetail.suggestedTransfers.forEach { transfer ->
                                val isSelected = payerId == transfer.fromMemberId &&
                                    receiverId == transfer.toMemberId &&
                                    selectedCurrency == transfer.currency
                                SoftPillBadge(
                                    text = "${transfer.fromMemberName.substringBefore(' ')} → ${transfer.toMemberName.substringBefore(' ')} (${CurrencyFormatter.format(transfer.amountCents, transfer.currency)})",
                                    containerColor = if (isSelected) c.mint else c.bg,
                                    contentColor = if (isSelected) c.primary else c.muted,
                                    onClick = {
                                        payerId = transfer.fromMemberId
                                        receiverId = transfer.toMemberId
                                        selectedCurrency = transfer.currency
                                        amountText = CurrencyFormatter.centsToInputString(transfer.amountCents, transfer.currency)
                                        errorMessage = null
                                        isMemberError = false
                                        isAmountError = false
                                    }
                                )
                            }
                        }
                    } else {
                        Spacer(modifier = Modifier.height(10.dp))
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = c.bg,
                            border = BorderStroke(1.dp, c.line),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = if (activeDetail.summary.expenseCount == 0) {
                                    "No expenses in this trip yet. You can still record a manual payment below."
                                } else {
                                    "This trip is already settled. You can still record a custom payment below."
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = c.muted,
                                modifier = Modifier.padding(12.dp)
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    val payerMember = members.firstOrNull { it.id == payerId }
                    ExposedDropdownMenuBox(
                        expanded = payerMenuExpanded,
                        onExpandedChange = { payerMenuExpanded = !payerMenuExpanded }
                    ) {
                        OutlinedTextField(
                            value = if (payerMember?.id == groupSelfId) ProfileHelper.formatCurrentUserLabel(payerMember.name) else payerMember?.name.orEmpty(),
                            onValueChange = {},
                            readOnly = true,
                            isError = isMemberError,
                            label = { Text("Who paid") },
                            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = payerMenuExpanded) },
                            modifier = Modifier
                                .menuAnchor(ExposedDropdownMenuAnchorType.PrimaryNotEditable)
                                .fillMaxWidth()
                        )
                        ExposedDropdownMenu(
                            expanded = payerMenuExpanded,
                            onDismissRequest = { payerMenuExpanded = false }
                        ) {
                            members.forEach { member ->
                                DropdownMenuItem(
                                    text = { Text(if (member.id == groupSelfId) ProfileHelper.formatCurrentUserLabel(member.name) else member.name) },
                                    onClick = {
                                        payerId = member.id
                                        if (receiverId == payerId) {
                                            receiverId = members.firstOrNull { it.id != payerId }?.id ?: payerId
                                        }
                                        payerMenuExpanded = false
                                        errorMessage = null
                                        isMemberError = false
                                    }
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    val receiverMember = members.firstOrNull { it.id == receiverId }
                    ExposedDropdownMenuBox(
                        expanded = receiverMenuExpanded,
                        onExpandedChange = { receiverMenuExpanded = !receiverMenuExpanded }
                    ) {
                        OutlinedTextField(
                            value = if (receiverMember?.id == groupSelfId) ProfileHelper.formatCurrentUserLabel(receiverMember.name) else receiverMember?.name.orEmpty(),
                            onValueChange = {},
                            readOnly = true,
                            isError = isMemberError,
                            label = { Text("Paid to") },
                            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = receiverMenuExpanded) },
                            modifier = Modifier
                                .menuAnchor(ExposedDropdownMenuAnchorType.PrimaryNotEditable)
                                .fillMaxWidth()
                        )
                        ExposedDropdownMenu(
                            expanded = receiverMenuExpanded,
                            onDismissRequest = { receiverMenuExpanded = false }
                        ) {
                            members.forEach { member ->
                                DropdownMenuItem(
                                    text = { Text(if (member.id == groupSelfId) ProfileHelper.formatCurrentUserLabel(member.name) else member.name) },
                                    onClick = {
                                        receiverId = member.id
                                        receiverMenuExpanded = false
                                        errorMessage = null
                                        isMemberError = false
                                    }
                                )
                            }
                        }
                    }

                    if (activeDetail.summary.currenciesUsed.size > 1) {
                        Spacer(modifier = Modifier.height(10.dp))
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            activeDetail.summary.currenciesUsed.forEach { curOption ->
                                val selected = curOption == selectedCurrency
                                SoftPillBadge(
                                    text = "${curOption.code} ${curOption.symbol.trim()}",
                                    containerColor = if (selected) c.mint else c.bg,
                                    contentColor = if (selected) c.primary else c.muted,
                                    onClick = { selectedCurrency = curOption }
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    OutlinedTextField(
                        value = amountText,
                        onValueChange = {
                            amountText = it
                            errorMessage = null
                            isAmountError = false
                        },
                        isError = isAmountError,
                        label = { Text("Amount (${currency.symbol.trim()})") },
                        placeholder = { Text("0.00") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )

                    if (activeDetail.summary.currenciesUsed.size > 1) {
                        Spacer(modifier = Modifier.height(10.dp))
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            activeDetail.summary.currenciesUsed.forEach { curOption ->
                                val selected = curOption == selectedCurrency
                                SoftPillBadge(
                                    text = "${curOption.code} ${curOption.symbol.trim()}",
                                    containerColor = if (selected) c.mint else c.bg,
                                    contentColor = if (selected) c.primary else c.muted,
                                    onClick = { selectedCurrency = curOption }
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    OutlinedTextField(
                        value = notes,
                        onValueChange = { notes = it },
                        label = { Text("Note (optional)") },
                        placeholder = { Text("Bank transfer, cash…") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )

                    if (parsedAmount != null && payerMember != null && receiverMember != null && payerId != receiverId) {
                        Spacer(modifier = Modifier.height(10.dp))
                        Text(
                            text = "Record ${payerMember.firstName} paying ${receiverMember.firstName} ${CurrencyFormatter.format(parsedAmount, currency)}",
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = c.primary
                        )
                    }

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
                            text = "Record settlement",
                            onClick = {
                                if (payerId == receiverId) {
                                    isMemberError = true
                                    errorMessage = "Payer and recipient must be different people."
                                    return@ShareMigoButton
                                }
                                if (parsedAmount == null) {
                                    isAmountError = true
                                    errorMessage = CurrencyFormatter.validateAmountInput(amountText, currency)
                                        ?: "Enter a valid amount greater than zero."
                                    return@ShareMigoButton
                                }
                                onConfirmSettlement(
                                    activeDetail.summary.id,
                                    payerId,
                                    receiverId,
                                    parsedAmount,
                                    notes.trim(),
                                    selectedCurrency
                                )
                            },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }
    }
}
