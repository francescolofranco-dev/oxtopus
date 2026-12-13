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
import androidx.core.app.ActivityCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import dev.lofrancolabs.oxtopus.BuildConfig
import dev.lofrancolabs.oxtopus.model.GroupThemeColor
import dev.lofrancolabs.oxtopus.model.NotificationEventType
import dev.lofrancolabs.oxtopus.model.ShareMigoUiState
import dev.lofrancolabs.oxtopus.model.SplitType
import dev.lofrancolabs.oxtopus.model.ThemeMode
import dev.lofrancolabs.oxtopus.ui.components.CardListContainer
import dev.lofrancolabs.oxtopus.ui.components.CardRowDivider
import dev.lofrancolabs.oxtopus.ui.components.ScreenHeader
import dev.lofrancolabs.oxtopus.ui.components.SectionHeader
import dev.lofrancolabs.oxtopus.ui.components.themeTileColors
import dev.lofrancolabs.oxtopus.ui.icons.ShareMigoIcons
import dev.lofrancolabs.oxtopus.ui.theme.ShareMigoTheme

@Composable
fun SettingsScreen(
    uiState: ShareMigoUiState,
    hasReviewedApp: Boolean,
    onRateApp: () -> Unit,
    onOpenTipJar: () -> Unit,
    onUpdateTheme: (ThemeMode) -> Unit,
    onUpdateDefaultSplit: (SplitType) -> Unit,
    onToggleSimplifyDebts: (Boolean) -> Unit,
    onTogglePushNotifications: (Boolean) -> Unit,
    onToggleEmailNotifications: (Boolean) -> Unit,
    onOpenProfile: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val c = ShareMigoTheme.colors
    val context = LocalContext.current
    val prefs = uiState.preferences

    var showThemeDialog by remember { mutableStateOf(false) }
    var showDefaultSplitDialog by remember { mutableStateOf(false) }
    var showNotificationsSettingsDialog by remember { mutableStateOf(false) }
    var pendingEnableAfterSettings by remember { mutableStateOf(false) }

    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner, prefs.pushNotificationsEnabled) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                val granted = ContextCompat.checkSelfPermission(
                    context,
                    Manifest.permission.POST_NOTIFICATIONS
                ) == PackageManager.PERMISSION_GRANTED
                if (!granted && prefs.pushNotificationsEnabled) {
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

    Column(modifier = modifier.fillMaxWidth()) {
        ScreenHeader(
            eyebrow = "Preferences",
            title = "Settings",
            subtitle = "Personalize your trip defaults and preferences."
        )

        SectionHeader(title = "General")

        CardListContainer {
            PreferenceRow(
                icon = ShareMigoIcons.Appearance,
                colorTheme = GroupThemeColor.LILAC,
                title = "Appearance",
                subtitle = prefs.themeMode.label,
                trailingText = "Change",
                onClick = { showThemeDialog = true }
            )
            CardRowDivider()
            PreferenceRow(
                icon = ShareMigoIcons.PieChart,
                colorTheme = GroupThemeColor.MINT,
                title = "Default split",
                subtitle = prefs.defaultSplitType.defaultSummary,
                trailingText = "Change",
                onClick = { showDefaultSplitDialog = true }
            )
            CardRowDivider()
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                SettingsIconBadge(
                    icon = ShareMigoIcons.SimplifyDebts,
                    colorTheme = GroupThemeColor.SKY
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Simplify trip debts (default)",
                        fontWeight = FontWeight.Bold,
                        fontSize = 14.sp,
                        color = c.ink
                    )
                    Text(
                        text = "Enabled by default for newly created trips — can be overridden per trip",
                        style = MaterialTheme.typography.bodySmall,
                        color = c.muted
                    )
                }
                Switch(
                    checked = prefs.simplifyDebts,
                    onCheckedChange = onToggleSimplifyDebts,
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = c.onPrimary,
                        checkedTrackColor = c.primary,
                        uncheckedThumbColor = c.muted,
                        uncheckedTrackColor = c.bg
                    )
                )
            }
        }

        SectionHeader(title = "Notifications")

        val totalNotificationEvents = NotificationEventType.entries.size

        CardListContainer {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                SettingsIconBadge(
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
                        text = if (prefs.pushNotificationsEnabled) {
                            "${prefs.pushNotificationPreferences.enabledCount} of $totalNotificationEvents alerts enabled"
                        } else {
                            "Real-time alerts when someone adds an expense, settles up, or joins"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = c.muted
                    )
                }
                Switch(
                    checked = prefs.pushNotificationsEnabled,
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
                SettingsIconBadge(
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
                        text = if (prefs.userEmail.isBlank()) {
                            "Add an optional email in Profile to receive email alerts"
                        } else if (prefs.emailNotificationsEnabled) {
                            "${prefs.emailNotificationPreferences.enabledCount} of $totalNotificationEvents alerts enabled · ${prefs.userEmail}"
                        } else {
                            "Email alerts paused for ${prefs.userEmail}"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = c.muted
                    )
                }
                Switch(
                    checked = prefs.emailNotificationsEnabled,
                    onCheckedChange = onToggleEmailNotifications,
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = c.onPrimary,
                        checkedTrackColor = c.primary,
                        uncheckedThumbColor = c.muted,
                        uncheckedTrackColor = c.bg
                    )
                )
            }
            if (onOpenProfile != null) {
                CardRowDivider()
                PreferenceRow(
                    icon = ShareMigoIcons.Sliders,
                    colorTheme = GroupThemeColor.MINT,
                    title = "Customize notifications",
                    subtitle = "Choose which push and email alerts you receive",
                    trailingText = "Profile",
                    onClick = onOpenProfile
                )
            }
        }

        SectionHeader(title = "About")

        CardListContainer {
            PreferenceRow(
                icon = ShareMigoIcons.Star,
                colorTheme = GroupThemeColor.SAND,
                title = "Rate Oxtopus",
                subtitle = if (hasReviewedApp) {
                    "Thanks for supporting Oxtopus"
                } else {
                    "Enjoying Oxtopus? Leave a review on Google Play"
                },
                trailingText = if (hasReviewedApp) "Open" else "Rate",
                onClick = onRateApp
            )
            CardRowDivider()
            PreferenceRow(
                icon = ShareMigoIcons.Coffee,
                colorTheme = GroupThemeColor.CORAL,
                title = "Buy me a coffee",
                subtitle = "Support independent development with an optional tip",
                trailingText = "Tip",
                onClick = onOpenTipJar
            )
            CardRowDivider()
            PreferenceRow(
                icon = ShareMigoIcons.Shield,
                colorTheme = GroupThemeColor.LILAC,
                title = "Privacy policy",
                subtitle = "lofrancolabs.dev/privacy.html",
                trailingText = "Open",
                onClick = {
                    val intent = Intent(
                        Intent.ACTION_VIEW,
                        Uri.parse("https://lofrancolabs.dev/privacy.html")
                    )
                    context.startActivity(intent)
                }
            )
        }

        Spacer(modifier = Modifier.height(20.dp))
        Text(
            text = if (uiState.isCloudSyncConnected) {
                "Oxtopus v${BuildConfig.VERSION_NAME} · Cloud sync active"
            } else {
                "Oxtopus v${BuildConfig.VERSION_NAME} · Offline-first · Connect Firebase for live sync"
            },
            style = MaterialTheme.typography.labelSmall,
            color = c.muted,
            modifier = Modifier.align(Alignment.CenterHorizontally)
        )
    }

    if (showThemeDialog) {
        AlertDialog(
            onDismissRequest = { showThemeDialog = false },
            containerColor = c.card,
            title = { Text("Appearance", color = c.ink, fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    ThemeMode.entries.forEach { mode ->
                        val selected = mode == prefs.themeMode
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .clickable {
                                    onUpdateTheme(mode)
                                    showThemeDialog = false
                                },
                            shape = RoundedCornerShape(12.dp),
                            color = if (selected) c.mint else c.bg,
                            border = BorderStroke(1.dp, if (selected) c.primary else c.line)
                        ) {
                            Row(
                                modifier = Modifier.padding(14.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(mode.label, color = c.ink, fontWeight = FontWeight.SemiBold)
                                if (selected) {
                                    Icon(
                                        imageVector = ShareMigoIcons.Check,
                                        contentDescription = null,
                                        tint = c.primary,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showThemeDialog = false }) {
                    Text("Close", color = c.muted)
                }
            }
        )
    }

    if (showDefaultSplitDialog) {
        AlertDialog(
            onDismissRequest = { showDefaultSplitDialog = false },
            containerColor = c.card,
            title = { Text("Default split", color = c.ink, fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "New expenses you add will default to this setting. This is a personal preference, not trip-wide.",
                        style = MaterialTheme.typography.bodySmall,
                        color = c.muted
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    SplitType.entries.forEach { mode ->
                        val selected = mode == prefs.defaultSplitType
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .clickable {
                                    onUpdateDefaultSplit(mode)
                                    showDefaultSplitDialog = false
                                },
                            shape = RoundedCornerShape(12.dp),
                            color = if (selected) c.mint else c.bg,
                            border = BorderStroke(1.dp, if (selected) c.primary else c.line)
                        ) {
                            Row(
                                modifier = Modifier.padding(14.dp),
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = mode.defaultSummary,
                                        color = c.ink,
                                        fontWeight = FontWeight.SemiBold,
                                        fontSize = 14.sp
                                    )
                                    Text(
                                        text = mode.defaultDescription,
                                        color = c.muted,
                                        style = MaterialTheme.typography.bodySmall
                                    )
                                }
                                if (selected) {
                                    Icon(
                                        imageVector = ShareMigoIcons.Check,
                                        contentDescription = null,
                                        tint = c.primary,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showDefaultSplitDialog = false }) {
                    Text("Close", color = c.muted)
                }
            }
        )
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
private fun SettingsIconBadge(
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
private fun PreferenceRow(
    icon: ImageVector,
    colorTheme: GroupThemeColor,
    title: String,
    subtitle: String,
    trailingText: String,
    onClick: () -> Unit
) {
    val c = ShareMigoTheme.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(16.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        SettingsIconBadge(icon = icon, colorTheme = colorTheme)
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                fontWeight = FontWeight.Bold,
                fontSize = 14.sp,
                color = c.ink
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = c.muted
            )
        }
        Text(
            text = trailingText,
            color = c.primary,
            fontWeight = FontWeight.SemiBold,
            fontSize = 13.sp
        )
    }
}
