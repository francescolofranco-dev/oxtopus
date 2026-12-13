package dev.lofrancolabs.oxtopus.ui.screens

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import dev.lofrancolabs.oxtopus.model.GroupThemeColor
import dev.lofrancolabs.oxtopus.model.NotificationEventType
import dev.lofrancolabs.oxtopus.model.UserPreferences
import dev.lofrancolabs.oxtopus.ui.components.CardListContainer
import dev.lofrancolabs.oxtopus.ui.components.CardRowDivider
import dev.lofrancolabs.oxtopus.ui.components.SectionHeader
import dev.lofrancolabs.oxtopus.ui.components.themeTileColors
import dev.lofrancolabs.oxtopus.ui.icons.ShareMigoIcons
import dev.lofrancolabs.oxtopus.ui.theme.ShareMigoTheme

private enum class NotificationChannel {
    PUSH,
    EMAIL
}

@Composable
fun NotificationSettingsScreen(
    preferences: UserPreferences,
    onBack: () -> Unit,
    onTogglePushNotifications: (Boolean) -> Unit,
    onToggleEmailNotifications: (Boolean) -> Unit,
    onTogglePushNotificationEvent: (NotificationEventType, Boolean) -> Unit,
    onToggleEmailNotificationEvent: (NotificationEventType, Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    val c = ShareMigoTheme.colors
    val context = LocalContext.current

    var selectedChannel by remember { mutableStateOf(NotificationChannel.PUSH) }
    var showNotificationsSettingsDialog by remember { mutableStateOf(false) }
    var pendingEnableAfterSettings by remember { mutableStateOf(false) }

    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner, preferences.pushNotificationsEnabled) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                val granted = ContextCompat.checkSelfPermission(
                    context,
                    Manifest.permission.POST_NOTIFICATIONS
                ) == PackageManager.PERMISSION_GRANTED
                if (!granted && preferences.pushNotificationsEnabled) {
                    onTogglePushNotifications(false)
                } else if (granted && pendingEnableAfterSettings) {
                    pendingEnableAfterSettings = false
                    onTogglePushNotifications(true)
                }
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        onTogglePushNotifications(granted)
        if (!granted && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val canAskAgain = (context as? Activity)?.let {
                ActivityCompat.shouldShowRequestPermissionRationale(it, Manifest.permission.POST_NOTIFICATIONS)
            } ?: false
            if (!canAskAgain) {
                showNotificationsSettingsDialog = true
            }
        }
    }

    val totalEvents = NotificationEventType.entries.size
    val trimmedEmail = preferences.userEmail.trim()
    val isPushTab = selectedChannel == NotificationChannel.PUSH
    val channelMasterEnabled = if (isPushTab) preferences.pushNotificationsEnabled else preferences.emailNotificationsEnabled
    val activePrefs = if (isPushTab) preferences.pushNotificationPreferences else preferences.emailNotificationPreferences
    val pushChipLabel = if (preferences.pushNotificationsEnabled) {
        "Push · ${preferences.pushNotificationPreferences.enabledCount}/$totalEvents"
    } else {
        "Push · Off"
    }
    val emailChipLabel = if (preferences.emailNotificationsEnabled) {
        "Email · ${preferences.emailNotificationPreferences.enabledCount}/$totalEvents"
    } else {
        "Email · Off"
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .statusBarsPadding()
            .padding(bottom = 32.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Surface(
                shape = CircleShape,
                color = c.card,
                border = BorderStroke(1.dp, c.line),
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .clickable(onClick = onBack)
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
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = "Notifications",
                    fontSize = 21.sp,
                    fontWeight = FontWeight.Bold,
                    color = c.ink,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "Choose how and when Oxtopus alerts you",
                    fontSize = 13.sp,
                    color = c.muted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 22.dp)
        ) {
            SectionHeader(title = "Channels")

            CardListContainer {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    NotificationIconBadge(
                        icon = ShareMigoIcons.Bell,
                        colorTheme = GroupThemeColor.CORAL
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Push notifications",
                            fontWeight = FontWeight.Bold,
                            fontSize = 14.sp,
                            color = c.ink
                        )
                        Text(
                            text = if (preferences.pushNotificationsEnabled) {
                                "${preferences.pushNotificationPreferences.enabledCount} of $totalEvents alerts enabled"
                            } else {
                                "Real-time alerts on this device"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = c.muted
                        )
                    }
                    Switch(
                        checked = preferences.pushNotificationsEnabled,
                        onCheckedChange = { enabled ->
                            if (enabled && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                val granted = ContextCompat.checkSelfPermission(
                                    context,
                                    Manifest.permission.POST_NOTIFICATIONS
                                ) == PackageManager.PERMISSION_GRANTED
                                if (granted) {
                                    onTogglePushNotifications(true)
                                } else {
                                    notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                }
                            } else {
                                onTogglePushNotifications(enabled)
                            }
                        },
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = c.onPrimary,
                            checkedTrackColor = c.primary,
                            uncheckedThumbColor = c.muted,
                            uncheckedTrackColor = c.bg
                        )
                    )
                }

                CardRowDivider()

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    NotificationIconBadge(
                        icon = ShareMigoIcons.Mail,
                        colorTheme = GroupThemeColor.SKY
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Email alerts",
                            fontWeight = FontWeight.Bold,
                            fontSize = 14.sp,
                            color = c.ink
                        )
                        Text(
                            text = if (trimmedEmail.isEmpty()) {
                                "Add an optional email in Profile to receive email alerts"
                            } else if (preferences.emailNotificationsEnabled) {
                                "${preferences.emailNotificationPreferences.enabledCount} of $totalEvents alerts enabled · $trimmedEmail"
                            } else {
                                "Email alerts paused for $trimmedEmail"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = c.muted
                        )
                    }
                    Switch(
                        checked = preferences.emailNotificationsEnabled,
                        onCheckedChange = onToggleEmailNotifications,
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = c.onPrimary,
                            checkedTrackColor = c.primary,
                            uncheckedThumbColor = c.muted,
                            uncheckedTrackColor = c.bg
                        )
                    )
                }
            }

            SectionHeader(title = "Alert types")

            CardListContainer {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    NotificationChannelChip(
                        label = pushChipLabel,
                        selected = isPushTab,
                        onClick = { selectedChannel = NotificationChannel.PUSH },
                        modifier = Modifier.weight(1f)
                    )
                    NotificationChannelChip(
                        label = emailChipLabel,
                        selected = !isPushTab,
                        onClick = { selectedChannel = NotificationChannel.EMAIL },
                        modifier = Modifier.weight(1f)
                    )
                }

                NotificationEventType.entries.forEach { event ->
                    CardRowDivider()
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .alpha(if (channelMasterEnabled) 1f else 0.5f)
                        ) {
                            Text(
                                text = event.label,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 14.sp,
                                color = c.ink
                            )
                            Text(
                                text = event.description,
                                style = MaterialTheme.typography.bodySmall,
                                color = c.muted
                            )
                        }
                        Switch(
                            checked = activePrefs.isEnabled(event),
                            enabled = channelMasterEnabled,
                            onCheckedChange = { enabled ->
                                if (isPushTab) {
                                    onTogglePushNotificationEvent(event, enabled)
                                } else {
                                    onToggleEmailNotificationEvent(event, enabled)
                                }
                            },
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = c.onPrimary,
                                checkedTrackColor = c.primary,
                                uncheckedThumbColor = c.muted,
                                uncheckedTrackColor = c.bg
                            )
                        )
                    }
                }
            }
        }
    }

    if (showNotificationsSettingsDialog) {
        AlertDialog(
            onDismissRequest = { showNotificationsSettingsDialog = false },
            containerColor = c.card,
            title = {
                Text(
                    text = "Notifications disabled",
                    color = c.ink,
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Text(
                    text = "Push notifications are currently disabled for Oxtopus. Enable them in Android Settings to receive real-time trip updates.",
                    color = c.muted
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showNotificationsSettingsDialog = false
                        pendingEnableAfterSettings = true
                        val intent = Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
                            putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
                        }
                        runCatching { context.startActivity(intent) }.onFailure {
                            val fallback = Intent(
                                Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                                Uri.fromParts("package", context.packageName, null)
                            )
                            context.startActivity(fallback)
                        }
                    }
                ) {
                    Text("Open Settings", color = c.primary, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showNotificationsSettingsDialog = false }) {
                    Text("Cancel", color = c.muted)
                }
            }
        )
    }
}

@Composable
private fun NotificationIconBadge(
    icon: ImageVector,
    colorTheme: GroupThemeColor
) {
    val (bg, fg) = themeTileColors(colorTheme)
    Box(
        modifier = Modifier
            .size(36.dp)
            .clip(RoundedCornerShape(11.dp))
            .background(bg),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = fg,
            modifier = Modifier.size(18.dp)
        )
    }
}

@Composable
private fun NotificationChannelChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val c = ShareMigoTheme.colors
    Surface(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(12.dp),
        color = if (selected) c.mint else c.bg,
        border = BorderStroke(1.dp, if (selected) c.primary else c.line)
    ) {
        Box(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = label,
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold,
                color = if (selected) c.primary else c.muted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
