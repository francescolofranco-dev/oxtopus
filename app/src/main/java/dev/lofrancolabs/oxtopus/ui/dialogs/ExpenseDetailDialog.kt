package dev.lofrancolabs.oxtopus.ui.dialogs

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import dev.lofrancolabs.oxtopus.domain.CurrencyFormatter
import dev.lofrancolabs.oxtopus.domain.ProfileHelper
import dev.lofrancolabs.oxtopus.model.ActivityItemUiModel
import dev.lofrancolabs.oxtopus.model.CurrencyOption
import dev.lofrancolabs.oxtopus.model.GroupThemeColor
import dev.lofrancolabs.oxtopus.model.IconKey
import dev.lofrancolabs.oxtopus.model.Member
import dev.lofrancolabs.oxtopus.ui.components.CategoryTile
import dev.lofrancolabs.oxtopus.ui.components.MemberAvatar
import dev.lofrancolabs.oxtopus.ui.components.ShareMigoButton
import dev.lofrancolabs.oxtopus.ui.components.rememberLocalPhotoBitmap
import dev.lofrancolabs.oxtopus.ui.icons.ShareMigoIcons
import dev.lofrancolabs.oxtopus.ui.theme.ShareMigoTheme
import java.text.DateFormat
import java.util.Date

@Composable
fun ExpenseDetailDialog(
    item: ActivityItemUiModel,
    currency: CurrencyOption,
    onDismiss: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    onClickMember: (Member) -> Unit
) {
    val c = ShareMigoTheme.colors
    val formattedDate = DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT)
        .format(Date(item.createdAtEpochMs))
    var showReceiptLightbox by remember(item.receiptPhotoPath) { mutableStateOf(false) }
    var showDeleteConfirmDialog by remember(item.id) { mutableStateOf(false) }
    val receiptBitmap = rememberLocalPhotoBitmap(item.receiptPhotoPath)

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
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    CategoryTile(
                        iconKey = if (item.isSettlement) IconKey.CHECK else IconKey.RECEIPT,
                        colorTheme = GroupThemeColor.MINT,
                        customPhotoPath = if (item.isSettlement) null else item.receiptPhotoPath,
                        size = 46.dp
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = item.description,
                            style = MaterialTheme.typography.titleMedium,
                            color = c.ink
                        )
                        Text(
                            text = "${item.groupName} · $formattedDate",
                            style = MaterialTheme.typography.bodySmall,
                            color = c.muted
                        )
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = c.mint,
                    border = BorderStroke(1.dp, c.mintBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text(
                            text = if (item.isSettlement) "Settlement amount" else "Total expense (${item.splitType.label})",
                            style = MaterialTheme.typography.bodySmall,
                            color = c.muted
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = CurrencyFormatter.format(item.totalAmountCents, currency),
                            fontSize = 26.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = c.primary
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = item.paidByLabel,
                            style = MaterialTheme.typography.bodySmall,
                            color = c.ink,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }

                if (item.notes.isNotBlank()) {
                    Spacer(modifier = Modifier.height(12.dp))
                    Text(
                        text = item.notes,
                        style = MaterialTheme.typography.bodySmall,
                        color = c.muted
                    )
                }

                if (!item.isSettlement && !item.receiptPhotoPath.isNullOrBlank()) {
                    Spacer(modifier = Modifier.height(14.dp))
                    Text(
                        text = "Receipt",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        color = c.muted
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = c.bg,
                        border = BorderStroke(1.dp, c.line),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .clickable { showReceiptLightbox = true }
                    ) {
                        Column(
                            modifier = Modifier.padding(10.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            if (receiptBitmap != null) {
                                Image(
                                    bitmap = receiptBitmap,
                                    contentDescription = "${item.description} receipt",
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(max = 190.dp)
                                        .clip(RoundedCornerShape(12.dp))
                                )
                            }
                            Text(
                                text = "Tap to inspect & zoom receipt",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = c.primary
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))
                Text(
                    text = if (item.isSettlement) "Received by" else "Split breakdown",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    color = c.muted
                )
                Spacer(modifier = Modifier.height(8.dp))

                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = c.bg,
                    border = BorderStroke(1.dp, c.line),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column {
                        item.shares.forEachIndexed { idx, share ->
                            if (idx > 0) HorizontalDivider(thickness = 1.dp, color = c.line)
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { onClickMember(share.member) }
                                    .padding(horizontal = 14.dp, vertical = 11.dp),
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                MemberAvatar(
                                    initials = share.member.initials,
                                    colorTheme = share.member.avatarColorKey,
                                    size = 28.dp,
                                    avatarPhotoPath = share.member.avatarPhotoPath
                                )
                                Text(
                                    text = if (share.member.isCurrentUser) ProfileHelper.formatCurrentUserLabel(share.member.firstName) else share.member.name,
                                    fontSize = 14.sp,
                                    color = c.ink,
                                    fontWeight = FontWeight.Medium,
                                    modifier = Modifier.weight(1f)
                                )
                                Text(
                                    text = CurrencyFormatter.format(share.owedAmountCents, currency),
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = c.ink
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(18.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    ShareMigoButton(
                        text = "Delete",
                        icon = ShareMigoIcons.Trash,
                        isSecondary = true,
                        onClick = { showDeleteConfirmDialog = true },
                        modifier = Modifier.weight(1f)
                    )
                    if (!item.isSettlement) {
                        ShareMigoButton(
                            text = "Edit",
                            icon = ShareMigoIcons.Edit,
                            onClick = onEdit,
                            modifier = Modifier.weight(1f)
                        )
                    } else {
                        ShareMigoButton(
                            text = "Close",
                            onClick = onDismiss,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }
    }

    if (showReceiptLightbox && !item.receiptPhotoPath.isNullOrBlank()) {
        ReceiptLightboxDialog(
            receiptPhotoPath = item.receiptPhotoPath,
            title = item.description,
            onDismiss = { showReceiptLightbox = false }
        )
    }

    if (showDeleteConfirmDialog) {
        val itemLabel = if (item.isSettlement) "settlement" else "expense"
        AlertDialog(
            onDismissRequest = { showDeleteConfirmDialog = false },
            containerColor = c.card,
            title = {
                Text(
                    text = if (item.isSettlement) "Delete settlement?" else "Delete expense?",
                    color = c.ink,
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Text(
                    text = "Delete \"${item.description}\" (${CurrencyFormatter.format(item.totalAmountCents, currency)})? This $itemLabel will be permanently removed and balances will be updated.",
                    color = c.muted
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showDeleteConfirmDialog = false
                        onDelete()
                    }
                ) {
                    Text("Delete", color = c.debt, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteConfirmDialog = false }) {
                    Text("Cancel", color = c.muted)
                }
            }
        )
    }
}
