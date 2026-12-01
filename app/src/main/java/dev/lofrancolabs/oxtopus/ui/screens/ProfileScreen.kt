package dev.lofrancolabs.oxtopus.ui.screens

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import androidx.core.content.ContextCompat
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.lofrancolabs.oxtopus.BuildConfig
import dev.lofrancolabs.oxtopus.data.PhotoStorageHelper
import dev.lofrancolabs.oxtopus.model.GroupThemeColor
import dev.lofrancolabs.oxtopus.model.ShareMigoUiState
import dev.lofrancolabs.oxtopus.model.SplitType
import dev.lofrancolabs.oxtopus.model.ThemeMode
import dev.lofrancolabs.oxtopus.ui.components.CardListContainer
import dev.lofrancolabs.oxtopus.ui.components.CardRowDivider
import dev.lofrancolabs.oxtopus.ui.components.MemberAvatar
import dev.lofrancolabs.oxtopus.ui.components.ScreenHeader
import dev.lofrancolabs.oxtopus.ui.components.SectionHeader
import dev.lofrancolabs.oxtopus.ui.components.SoftPillBadge
import dev.lofrancolabs.oxtopus.ui.dialogs.PhotoCropAndPreviewDialog
import dev.lofrancolabs.oxtopus.ui.dialogs.PhotoCropShape
import dev.lofrancolabs.oxtopus.ui.icons.ShareMigoIcons
import dev.lofrancolabs.oxtopus.ui.theme.ShareMigoTheme

@Composable
fun ProfileScreen(
    uiState: ShareMigoUiState,
    onUpdateName: (String) -> Unit,
    onUpdateAvatarPhoto: (String?) -> Unit,
    onUpdateTheme: (ThemeMode) -> Unit,
    onUpdateDefaultSplit: (SplitType) -> Unit,
    onToggleSimplifyDebts: (Boolean) -> Unit,
    onTogglePushNotifications: (Boolean) -> Unit,
    onToggleEmailNotifications: (Boolean) -> Unit,
    onOpenSelfProfile: () -> Unit,
    modifier: Modifier = Modifier
) {
    val c = ShareMigoTheme.colors
    val context = LocalContext.current
    val prefs = uiState.preferences
    val currentUser = uiState.currentUser

    var showNameDialog by remember { mutableStateOf(false) }
    var showThemeDialog by remember { mutableStateOf(false) }
    var showDefaultSplitDialog by remember { mutableStateOf(false) }
    var showRemovePhotoConfirmDialog by remember { mutableStateOf(false) }
    var pendingCropUri by remember { mutableStateOf<Uri?>(null) }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            pendingCropUri = uri
        }
    }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        onTogglePushNotifications(granted)
    }

    Column(modifier = modifier.fillMaxWidth()) {
        ScreenHeader(
            eyebrow = "Preferences",
            title = "Settings & Profile",
            subtitle = "Personalize your profile and trip defaults."
        )

        SectionHeader(title = "Profile")

        CardListContainer {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(onClick = onOpenSelfProfile)
                    .padding(16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                MemberAvatar(
                    initials = currentUser?.initials ?: "YO",
                    colorTheme = currentUser?.avatarColorKey ?: GroupThemeColor.SAND,
                    size = 64.dp,
                    avatarPhotoPath = prefs.avatarPhotoPath
                )
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = prefs.userName,
                        style = MaterialTheme.typography.titleMedium,
                        color = c.ink
                    )
                    Text(
                        text = prefs.userEmail.ifBlank { "Tap to edit profile & email" },
                        style = MaterialTheme.typography.bodySmall,
                        color = c.muted
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        SoftPillBadge(
                            text = if (prefs.avatarPhotoPath == null) "Upload photo" else "Change photo",
                            containerColor = c.mint,
                            contentColor = c.primary,
                            onClick = {
                                photoPickerLauncher.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                )
                            }
                        )
                        SoftPillBadge(
                            text = "View profile",
                            containerColor = c.bg,
                            contentColor = c.ink,
                            onClick = onOpenSelfProfile
                        )
                        if (prefs.avatarPhotoPath != null) {
                            SoftPillBadge(
                                text = "Remove",
                                containerColor = c.bg,
                                contentColor = c.muted,
                                onClick = { showRemovePhotoConfirmDialog = true }
                            )
                        }
                    }
                }
            }
            CardRowDivider()
            PreferenceRow(
                title = "Display name",
                subtitle = prefs.userName,
                trailingText = "Edit",
                onClick = { showNameDialog = true }
            )
        }

        SectionHeader(title = "Settings")

        CardListContainer {
            PreferenceRow(
                title = "Appearance",
                subtitle = prefs.themeMode.label,
                trailingText = "Change",
                onClick = { showThemeDialog = true }
            )
            CardRowDivider()
            PreferenceRow(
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
            CardRowDivider()
            PreferenceRow(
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

        SectionHeader(title = "Notifications")

        CardListContainer {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Push notifications",
                        fontWeight = FontWeight.Bold,
                        fontSize = 14.sp,
                        color = c.ink
                    )
                    Text(
                        text = "Real-time alerts when someone adds an expense, settles up, or joins",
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
                        } else {
                            "Sending trip activity emails to ${prefs.userEmail}"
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

    if (showNameDialog) {
        var nameInput by remember { mutableStateOf(prefs.userName) }
        AlertDialog(
            onDismissRequest = { showNameDialog = false },
            containerColor = c.card,
            title = { Text("Your display name", color = c.ink, fontWeight = FontWeight.Bold) },
            text = {
                OutlinedTextField(
                    value = nameInput,
                    onValueChange = { nameInput = it },
                    label = { Text("Name") },
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        if (nameInput.isNotBlank()) {
                            onUpdateName(nameInput.trim())
                            showNameDialog = false
                        }
                    }
                ) { Text("Save", color = c.primary, fontWeight = FontWeight.Bold) }
            },
            dismissButton = {
                TextButton(onClick = { showNameDialog = false }) {
                    Text("Cancel", color = c.muted)
                }
            }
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

    if (showRemovePhotoConfirmDialog && prefs.avatarPhotoPath != null) {
        AlertDialog(
            onDismissRequest = { showRemovePhotoConfirmDialog = false },
            containerColor = c.card,
            title = { Text("Remove profile photo?", color = c.ink, fontWeight = FontWeight.Bold) },
            text = {
                Text(
                    "Your profile will return to showing your initials.",
                    color = c.muted
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showRemovePhotoConfirmDialog = false
                        val previousPath = prefs.avatarPhotoPath
                        onUpdateAvatarPhoto(null)
                        PhotoStorageHelper.deletePhotoIfInternal(context, previousPath)
                    }
                ) { Text("Remove", color = c.debt, fontWeight = FontWeight.Bold) }
            },
            dismissButton = {
                TextButton(onClick = { showRemovePhotoConfirmDialog = false }) {
                    Text("Cancel", color = c.muted)
                }
            }
        )
    }

    pendingCropUri?.let { uri ->
        PhotoCropAndPreviewDialog(
            sourceUri = uri,
            shape = PhotoCropShape.CIRCLE,
            previewTitle = prefs.userName,
            filePrefix = "profile",
            onDismiss = { pendingCropUri = null },
            onPhotoSaved = { savedPath ->
                val previousPath = prefs.avatarPhotoPath
                onUpdateAvatarPhoto(savedPath)
                PhotoStorageHelper.deletePhotoIfInternal(context, previousPath)
                pendingCropUri = null
            }
        )
    }
}

@Composable
private fun PreferenceRow(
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
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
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
