package dev.lofrancolabs.oxtopus.ui.dialogs

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import dev.lofrancolabs.oxtopus.domain.InviteLinkCodec
import dev.lofrancolabs.oxtopus.domain.SharedTripPayload
import dev.lofrancolabs.oxtopus.model.GroupThemeColor
import dev.lofrancolabs.oxtopus.model.IconKey
import dev.lofrancolabs.oxtopus.ui.components.CategoryTile
import dev.lofrancolabs.oxtopus.ui.components.ShareMigoButton
import dev.lofrancolabs.oxtopus.ui.icons.ShareMigoIcons
import dev.lofrancolabs.oxtopus.ui.theme.ShareMigoTheme

@Composable
fun ShareGroupLinkDialog(
    payload: SharedTripPayload,
    onDismiss: () -> Unit,
    onPreviewJoinFlow: (SharedTripPayload) -> Unit
) {
    val c = ShareMigoTheme.colors
    val context = LocalContext.current
    val deepLink = remember(payload) { InviteLinkCodec.buildDeepLink(payload) }
    val shareMessage = remember(payload) { InviteLinkCodec.buildShareMessage(payload) }
    var copied by remember { mutableStateOf(false) }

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
            Column(modifier = Modifier.padding(22.dp)) {
                Text(
                    text = "NO LOGIN REQUIRED",
                    style = MaterialTheme.typography.labelMedium,
                    color = c.primary
                )
                Spacer(modifier = Modifier.height(6.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    CategoryTile(
                        iconKey = IconKey.fromName(payload.iconKey, IconKey.USERS),
                        colorTheme = GroupThemeColor.entries.firstOrNull {
                            it.name.equals(payload.colorKey, ignoreCase = true)
                        } ?: GroupThemeColor.MINT,
                        size = 44.dp
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Invite friends to ${payload.groupName}",
                            style = MaterialTheme.typography.titleMedium,
                            color = c.ink
                        )
                        val memberLabel = if (payload.members.size == 1) "1 member" else "${payload.members.size} members"
                        val expenseLabel = if (payload.expenses.size == 1) "1 expense" else "${payload.expenses.size} expenses"
                        Text(
                            text = "$memberLabel · $expenseLabel",
                            style = MaterialTheme.typography.bodySmall,
                            color = c.muted
                        )
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))
                Text(
                    text = "Send this unique trip link to friends. If they don't have Oxtopus installed yet, opening the link prompts them to install it and join the trip \"${payload.groupName}\" directly.",
                    style = MaterialTheme.typography.bodySmall,
                    color = c.muted
                )

                Spacer(modifier = Modifier.height(14.dp))

                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = c.bg,
                    border = BorderStroke(1.dp, c.line),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = deepLink,
                        fontSize = 12.sp,
                        color = c.ink,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(12.dp)
                    )
                }

                Spacer(modifier = Modifier.height(18.dp))

                ShareMigoButton(
                    text = "Share invite link",
                    icon = ShareMigoIcons.Share,
                    onClick = {
                        val sendIntent = Intent(Intent.ACTION_SEND).apply {
                            type = "text/plain"
                            putExtra(Intent.EXTRA_SUBJECT, "Join the trip \"${payload.groupName}\" on Oxtopus")
                            putExtra(Intent.EXTRA_TEXT, shareMessage)
                        }
                        context.startActivity(
                            Intent.createChooser(sendIntent, "Share trip invite")
                        )
                    },
                    modifier = Modifier.fillMaxWidth()
                )

                Spacer(modifier = Modifier.height(10.dp))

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
                    ShareMigoButton(
                        text = if (copied) "Copied!" else "Copy link",
                        icon = if (copied) ShareMigoIcons.Check else ShareMigoIcons.Link,
                        isSecondary = true,
                        onClick = {
                            val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                            clipboard.setPrimaryClip(ClipData.newPlainText("Oxtopus trip invite", deepLink))
                            copied = true
                        },
                        modifier = Modifier.weight(1f)
                    )
                }

                Spacer(modifier = Modifier.height(12.dp))
                Text(
                    text = "Preview friend join screen",
                    color = c.primary,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier
                        .align(Alignment.CenterHorizontally)
                        .clip(RoundedCornerShape(8.dp))
                        .clickable { onPreviewJoinFlow(payload) }
                        .padding(horizontal = 10.dp, vertical = 6.dp)
                )
            }
        }
    }
}
