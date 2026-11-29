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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import dev.lofrancolabs.oxtopus.model.GroupSummary
import dev.lofrancolabs.oxtopus.model.GroupThemeColor
import dev.lofrancolabs.oxtopus.model.IconKey
import dev.lofrancolabs.oxtopus.model.Member
import dev.lofrancolabs.oxtopus.ui.components.ShareMigoButton
import dev.lofrancolabs.oxtopus.ui.components.SoftPillBadge
import dev.lofrancolabs.oxtopus.ui.components.themeTileColors
import dev.lofrancolabs.oxtopus.ui.icons.ShareMigoIcons
import dev.lofrancolabs.oxtopus.ui.theme.ShareMigoTheme

private val groupIconOptions = listOf(
    IconKey.USERS,
    IconKey.PLANE,
    IconKey.HOME,
    IconKey.COFFEE,
    IconKey.RECEIPT
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CreateEditGroupDialog(
    allMembers: List<Member>,
    editingGroup: GroupSummary? = null,
    onDismiss: () -> Unit,
    onAddFriend: (String, GroupThemeColor) -> Unit,
    onSave: (
        groupId: Long?,
        name: String,
        icon: IconKey,
        colorTheme: GroupThemeColor,
        memberIds: List<Long>
    ) -> Unit
) {
    val c = ShareMigoTheme.colors
    var groupName by remember { mutableStateOf(editingGroup?.name ?: "") }
    var selectedIcon by remember { mutableStateOf(editingGroup?.icon ?: IconKey.USERS) }
    var selectedColor by remember { mutableStateOf(editingGroup?.colorTheme ?: GroupThemeColor.MINT) }
    var newFriendName by remember { mutableStateOf("") }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    val selectedMembers = remember(editingGroup) {
        mutableStateMapOf<Long, Boolean>().apply {
            val initialIds = editingGroup?.members?.map { it.id }?.toSet()
            allMembers.forEach { member ->
                this[member.id] = member.isCurrentUser || (initialIds?.contains(member.id) ?: false)
            }
        }
    }

    // Ensure newly added friends appear selected automatically
    allMembers.forEach { member ->
        if (member.id !in selectedMembers) {
            selectedMembers[member.id] = true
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
                    text = if (editingGroup == null) "Create a group" else "Edit group",
                    style = MaterialTheme.typography.titleMedium,
                    color = c.ink
                )
                Spacer(modifier = Modifier.height(12.dp))

                OutlinedTextField(
                    value = groupName,
                    onValueChange = {
                        groupName = it
                        errorMessage = null
                    },
                    label = { Text("Group name") },
                    placeholder = { Text("Summer trip") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                Spacer(modifier = Modifier.height(14.dp))
                Text("Icon", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = c.muted)
                Spacer(modifier = Modifier.height(6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    groupIconOptions.forEach { iconKey ->
                        val selected = selectedIcon == iconKey
                        val (bg, fg) = themeTileColors(selectedColor)
                        Surface(
                            modifier = Modifier
                                .size(44.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .clickable { selectedIcon = iconKey },
                            shape = RoundedCornerShape(14.dp),
                            color = if (selected) bg else c.bg,
                            border = BorderStroke(1.5.dp, if (selected) fg else c.line)
                        ) {
                            androidx.compose.foundation.layout.Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = ShareMigoIcons.forKey(iconKey),
                                    contentDescription = iconKey.name,
                                    tint = if (selected) fg else c.muted,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))
                Text("Color", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = c.muted)
                Spacer(modifier = Modifier.height(6.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    GroupThemeColor.entries.forEach { colorOption ->
                        val selected = selectedColor == colorOption
                        val (bg, fg) = themeTileColors(colorOption)
                        SoftPillBadge(
                            text = colorOption.label,
                            containerColor = if (selected) bg else c.bg,
                            contentColor = if (selected) fg else c.muted,
                            onClick = { selectedColor = colorOption }
                        )
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))
                Text("Members (select at least 2)", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = c.muted)
                Spacer(modifier = Modifier.height(6.dp))
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = c.bg,
                    border = BorderStroke(1.dp, c.line),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(8.dp)) {
                        allMembers.forEach { member ->
                            val checked = selectedMembers[member.id] == true
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(10.dp))
                                    .clickable(enabled = !member.isCurrentUser) {
                                        selectedMembers[member.id] = !checked
                                        errorMessage = null
                                    }
                                    .padding(vertical = 2.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Checkbox(
                                    checked = checked,
                                    enabled = !member.isCurrentUser,
                                    onCheckedChange = {
                                        selectedMembers[member.id] = it
                                        errorMessage = null
                                    },
                                    colors = CheckboxDefaults.colors(checkedColor = c.primary)
                                )
                                Text(
                                    text = if (member.isCurrentUser) {
                                        if (member.name.equals("You", ignoreCase = true)) "You" else "${member.name} (You)"
                                    } else {
                                        member.name
                                    },
                                    fontSize = 14.sp,
                                    color = c.ink
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(6.dp))
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 6.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedTextField(
                                value = newFriendName,
                                onValueChange = { newFriendName = it },
                                placeholder = { Text("Add new friend…") },
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                            SoftPillBadge(
                                text = "+ Add",
                                containerColor = c.mint,
                                contentColor = c.primary,
                                onClick = {
                                    if (newFriendName.isNotBlank()) {
                                        onAddFriend(newFriendName.trim(), selectedColor)
                                        newFriendName = ""
                                    }
                                }
                            )
                        }
                    }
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
                        text = if (editingGroup == null) "Create" else "Save",
                        onClick = {
                            if (groupName.isBlank()) {
                                errorMessage = "Enter a group name."
                                return@ShareMigoButton
                            }
                            val chosenIds = allMembers.filter { selectedMembers[it.id] == true }.map { it.id }
                            if (chosenIds.size < 2) {
                                errorMessage = "Select at least 2 members."
                                return@ShareMigoButton
                            }
                            onSave(editingGroup?.id, groupName.trim(), selectedIcon, selectedColor, chosenIds)
                        },
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }
    }
}
