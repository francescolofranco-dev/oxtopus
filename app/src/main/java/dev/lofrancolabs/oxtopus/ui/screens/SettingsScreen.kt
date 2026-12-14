package dev.lofrancolabs.oxtopus.ui.screens

import android.content.Intent
import android.net.Uri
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
    onOpenNotificationSettings: () -> Unit,
    onOpenOnboardingWizard: () -> Unit,
    modifier: Modifier = Modifier
) {
    val c = ShareMigoTheme.colors
    val context = LocalContext.current
    val prefs = uiState.preferences

    var showThemeDialog by remember { mutableStateOf(false) }
    var showDefaultSplitDialog by remember { mutableStateOf(false) }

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
        val pushSummary = if (prefs.pushNotificationsEnabled) {
            "Push · ${prefs.pushNotificationPreferences.enabledCount}/$totalNotificationEvents"
        } else {
            "Push · Off"
        }
        val emailSummary = if (prefs.emailNotificationsEnabled) {
            "Email · ${prefs.emailNotificationPreferences.enabledCount}/$totalNotificationEvents"
        } else {
            "Email · Off"
        }

        CardListContainer {
            PreferenceRow(
                icon = ShareMigoIcons.Bell,
                colorTheme = GroupThemeColor.CORAL,
                title = "Notifications",
                subtitle = "$pushSummary · $emailSummary",
                trailingText = "Manage",
                onClick = onOpenNotificationSettings
            )
        }

        SectionHeader(title = "About")

        CardListContainer {
            PreferenceRow(
                icon = ShareMigoIcons.BookOpen,
                colorTheme = GroupThemeColor.MINT,
                title = "How Oxtopus works",
                subtitle = "Replay the quick-start guide",
                trailingText = "View",
                onClick = onOpenOnboardingWizard
            )
            CardRowDivider()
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
            text = "Oxtopus v${BuildConfig.VERSION_NAME}",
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
