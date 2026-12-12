package dev.lofrancolabs.oxtopus.ui.components

import android.graphics.BitmapFactory
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.lofrancolabs.oxtopus.domain.CurrencyFormatter
import dev.lofrancolabs.oxtopus.model.ActivityItemUiModel
import dev.lofrancolabs.oxtopus.model.CurrencyOption
import dev.lofrancolabs.oxtopus.model.GroupSummary
import dev.lofrancolabs.oxtopus.model.GroupThemeColor
import dev.lofrancolabs.oxtopus.model.IconKey
import dev.lofrancolabs.oxtopus.model.MainTab
import dev.lofrancolabs.oxtopus.ui.icons.ShareMigoIcons
import dev.lofrancolabs.oxtopus.ui.theme.ShareMigoTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

@Composable
fun themeTileColors(colorTheme: GroupThemeColor): Pair<Color, Color> {
    val c = ShareMigoTheme.colors
    return when (colorTheme) {
        GroupThemeColor.MINT -> c.mint to c.primary
        GroupThemeColor.SAND -> c.sandBg to c.sandFg
        GroupThemeColor.LILAC -> c.lilacBg to c.lilacFg
        GroupThemeColor.SKY -> c.skyBg to c.skyFg
        GroupThemeColor.CORAL -> c.coralBg to c.coralFg
    }
}

@Composable
fun rememberLocalPhotoBitmap(path: String?): ImageBitmap? {
    val bitmap by produceState<ImageBitmap?>(initialValue = null, key1 = path) {
        value = if (path.isNullOrBlank()) {
            null
        } else {
            withContext(Dispatchers.IO) {
                try {
                    val file = File(path)
                    if (file.exists()) {
                        BitmapFactory.decodeFile(file.absolutePath)?.asImageBitmap()
                    } else {
                        null
                    }
                } catch (_: Exception) {
                    null
                }
            }
        }
    }
    return bitmap
}

@Composable
fun TopBrandBar(
    initials: String,
    avatarPhotoPath: String? = null,
    onAvatarClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val c = ShareMigoTheme.colors
    val avatarBitmap = rememberLocalPhotoBitmap(avatarPhotoPath)
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(bottom = 18.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(RoundedCornerShape(13.dp))
                    .background(c.primary),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = ShareMigoIcons.Octopus,
                    contentDescription = "Oxtopus",
                    tint = c.mint,
                    modifier = Modifier.size(34.dp)
                )
            }
            Text(
                text = "Oxtopus",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.ExtraBold,
                color = c.ink
            )
        }

        Box(
            modifier = Modifier
                .size(40.dp)
                .clip(CircleShape)
                .background(c.avatarBg)
                .clickable(onClick = onAvatarClick),
            contentAlignment = Alignment.Center
        ) {
            if (avatarBitmap != null) {
                Image(
                    bitmap = avatarBitmap,
                    contentDescription = "Settings and profile",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                Text(
                    text = initials,
                    color = c.avatarFg,
                    fontWeight = FontWeight.Bold,
                    fontSize = 13.sp
                )
            }
        }
    }
}

@Composable
fun ScreenHeader(
    eyebrow: String,
    title: String,
    subtitle: String,
    modifier: Modifier = Modifier
) {
    val c = ShareMigoTheme.colors
    Column(modifier = modifier) {
        Text(
            text = eyebrow.uppercase(),
            style = MaterialTheme.typography.labelMedium,
            color = c.muted
        )
        Spacer(modifier = Modifier.height(5.dp))
        Text(
            text = title,
            style = MaterialTheme.typography.headlineLarge,
            color = c.ink
        )
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = subtitle,
            style = MaterialTheme.typography.bodyLarge,
            color = c.muted
        )
    }
}

@Composable
fun CategoryTile(
    iconKey: IconKey,
    colorTheme: GroupThemeColor = GroupThemeColor.MINT,
    size: Dp = 44.dp,
    cornerRadius: Dp = 15.dp,
    iconSize: Dp = 22.dp,
    customPhotoPath: String? = null,
    modifier: Modifier = Modifier
) {
    val (bg, fg) = themeTileColors(colorTheme)
    val photoBitmap = rememberLocalPhotoBitmap(customPhotoPath)
    Box(
        modifier = modifier
            .size(size)
            .clip(RoundedCornerShape(cornerRadius))
            .background(bg),
        contentAlignment = Alignment.Center
    ) {
        if (photoBitmap != null) {
            Image(
                bitmap = photoBitmap,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        } else {
            Icon(
                imageVector = ShareMigoIcons.forKey(iconKey),
                contentDescription = null,
                tint = fg,
                modifier = Modifier.size(iconSize)
            )
        }
    }
}

@Composable
fun MemberAvatar(
    initials: String,
    colorTheme: GroupThemeColor = GroupThemeColor.SAND,
    size: Dp = 40.dp,
    avatarPhotoPath: String? = null,
    modifier: Modifier = Modifier
) {
    val (bg, fg) = themeTileColors(colorTheme)
    val photoBitmap = rememberLocalPhotoBitmap(avatarPhotoPath)
    Box(
        modifier = modifier
            .size(size)
            .clip(CircleShape)
            .background(bg),
        contentAlignment = Alignment.Center
    ) {
        if (photoBitmap != null) {
            Image(
                bitmap = photoBitmap,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        } else {
            Text(
                text = initials,
                color = fg,
                fontWeight = FontWeight.Bold,
                fontSize = when {
                    size >= 56.dp -> 20.sp
                    size >= 40.dp -> 13.sp
                    else -> 11.sp
                }
            )
        }
    }
}

@Composable
fun SectionHeader(
    title: String,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val c = ShareMigoTheme.colors
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(top = 24.dp, bottom = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            color = c.ink
        )
        if (actionLabel != null && onAction != null) {
            Text(
                text = actionLabel,
                color = c.primary,
                fontWeight = FontWeight.SemiBold,
                fontSize = 14.sp,
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .clickable(onClick = onAction)
                    .padding(horizontal = 4.dp, vertical = 6.dp)
            )
        }
    }
}

@Composable
fun ShareMigoButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    isSecondary: Boolean = false,
    enabled: Boolean = true
) {
    val c = ShareMigoTheme.colors
    Button(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier.height(48.dp),
        shape = RoundedCornerShape(15.dp),
        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
        border = if (isSecondary) BorderStroke(1.dp, c.line) else null,
        colors = ButtonDefaults.buttonColors(
            containerColor = if (isSecondary) c.card else c.primary,
            contentColor = if (isSecondary) c.primary else c.onPrimary,
            disabledContainerColor = if (isSecondary) c.card.copy(alpha = 0.6f) else c.primary.copy(alpha = 0.45f),
            disabledContentColor = if (isSecondary) c.muted else c.onPrimary.copy(alpha = 0.7f)
        ),
        elevation = ButtonDefaults.buttonElevation(0.dp, 0.dp, 0.dp, 0.dp, 0.dp)
    ) {
        if (icon != null) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                modifier = Modifier.size(19.dp)
            )
            Spacer(modifier = Modifier.width(8.dp))
        }
        Text(
            text = text,
            fontWeight = FontWeight.Bold,
            fontSize = 14.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
fun CardListContainer(
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit
) {
    val c = ShareMigoTheme.colors
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        color = c.card,
        border = BorderStroke(1.dp, c.line)
    ) {
        Column(content = content)
    }
}

@Composable
fun CardRowDivider() {
    HorizontalDivider(thickness = 1.dp, color = ShareMigoTheme.colors.line)
}

@Composable
fun ActivityRowItem(
    item: ActivityItemUiModel,
    currency: CurrencyOption,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val c = ShareMigoTheme.colors
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        CategoryTile(
            iconKey = if (item.isSettlement) IconKey.CHECK else IconKey.RECEIPT,
            colorTheme = GroupThemeColor.MINT,
            customPhotoPath = if (item.isSettlement) null else item.receiptPhotoPath,
            size = 40.dp,
            cornerRadius = 13.dp,
            iconSize = 20.dp
        )
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = item.description,
                fontWeight = FontWeight.Bold,
                fontSize = 14.sp,
                color = c.ink,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            val subtitle = buildString {
                append("${item.groupName} · ${item.paidByLabel}")
                if (!item.isSettlement && !item.receiptPhotoPath.isNullOrBlank()) {
                    append(" · Receipt")
                }
            }
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = c.muted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Column(horizontalAlignment = Alignment.End) {
            val deltaColor = when {
                item.currentUserDeltaCents < 0L -> c.debt
                item.currentUserDeltaCents > 0L -> c.primary
                else -> c.muted
            }
            Text(
                text = if (item.currentUserDeltaCents == 0L) {
                    CurrencyFormatter.format(item.totalAmountCents, currency)
                } else {
                    CurrencyFormatter.formatSigned(item.currentUserDeltaCents, currency)
                },
                fontWeight = FontWeight.Bold,
                fontSize = 14.sp,
                color = deltaColor
            )
            if (item.currentUserDeltaCents != 0L && item.totalAmountCents != kotlin.math.abs(item.currentUserDeltaCents)) {
                Text(
                    text = "of ${CurrencyFormatter.format(item.totalAmountCents, currency)}",
                    fontSize = 11.sp,
                    color = c.muted
                )
            }
        }
    }
}

@Composable
fun BottomNavBar(
    currentTab: MainTab,
    onSelectTab: (MainTab) -> Unit,
    modifier: Modifier = Modifier
) {
    val c = ShareMigoTheme.colors
    val items = listOf(
        Triple(MainTab.HOME, "Trips", ShareMigoIcons.Plane),
        Triple(MainTab.SETTINGS, "Settings", ShareMigoIcons.Settings)
    )

    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(c.card)
    ) {
        HorizontalDivider(thickness = 1.dp, color = c.line)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.SpaceAround,
            verticalAlignment = Alignment.CenterVertically
        ) {
            items.forEach { (tab, label, icon) ->
                val selected = tab == currentTab
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(12.dp))
                        .clickable { onSelectTab(tab) }
                        .padding(vertical = 2.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .width(45.dp)
                            .height(32.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(if (selected) c.mint else Color.Transparent),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = icon,
                            contentDescription = label,
                            tint = if (selected) c.primary else c.muted,
                            modifier = Modifier.size(21.dp)
                        )
                    }
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelSmall,
                        color = if (selected) c.primary else c.muted
                    )
                }
            }
        }
    }
}

@Composable
private fun groupStatusTextAndColor(
    balanceCents: Long,
    expenseCount: Int,
    isSettled: Boolean,
    currency: CurrencyOption
): Pair<String, Color> {
    val c = ShareMigoTheme.colors
    return when {
        isSettled -> "Settled" to c.muted
        expenseCount == 0 -> "No expenses" to c.muted
        balanceCents == 0L -> "Even" to c.muted
        balanceCents < 0L -> CurrencyFormatter.formatSigned(balanceCents, currency) to c.debt
        else -> CurrencyFormatter.formatSigned(balanceCents, currency) to c.primary
    }
}

@Composable
fun GroupGridCard(
    name: String,
    memberCount: Int,
    balanceCents: Long,
    iconKey: IconKey,
    colorTheme: GroupThemeColor,
    currency: CurrencyOption,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    expenseCount: Int = 0,
    isSettled: Boolean = false
) {
    val c = ShareMigoTheme.colors
    val (statusText, statusColor) = groupStatusTextAndColor(
        balanceCents = balanceCents,
        expenseCount = expenseCount,
        isSettled = isSettled,
        currency = currency
    )
    Surface(
        modifier = modifier
            .clip(RoundedCornerShape(20.dp))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(20.dp),
        color = c.card,
        border = BorderStroke(1.dp, c.line)
    ) {
        Column(modifier = Modifier.padding(15.dp)) {
            CategoryTile(iconKey = iconKey, colorTheme = colorTheme)
            Spacer(modifier = Modifier.height(12.dp))
            Text(
                text = name,
                style = MaterialTheme.typography.titleSmall,
                color = c.ink,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = "$memberCount friends",
                style = MaterialTheme.typography.bodySmall,
                color = c.muted
            )
            Spacer(modifier = Modifier.height(11.dp))
            Text(
                text = statusText,
                fontWeight = FontWeight.Bold,
                fontSize = 15.sp,
                color = statusColor
            )
        }
    }
}

@Composable
fun GroupHorizontalCard(
    name: String,
    memberCount: Int,
    balanceCents: Long,
    iconKey: IconKey,
    colorTheme: GroupThemeColor,
    currency: CurrencyOption,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    expenseCount: Int = 0,
    isSettled: Boolean = false,
    customPhotoPath: String? = null
) {
    val c = ShareMigoTheme.colors
    val (statusText, statusColor) = groupStatusTextAndColor(
        balanceCents = balanceCents,
        expenseCount = expenseCount,
        isSettled = isSettled,
        currency = currency
    )
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(20.dp),
        color = c.card,
        border = BorderStroke(1.dp, c.line)
    ) {
        Row(
            modifier = Modifier.padding(15.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            CategoryTile(
                iconKey = iconKey,
                colorTheme = colorTheme,
                customPhotoPath = customPhotoPath
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = name,
                    style = MaterialTheme.typography.titleSmall,
                    color = c.ink,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "$memberCount ${if (memberCount == 1) "person" else "people"} · ${currency.code}",
                    style = MaterialTheme.typography.bodySmall,
                    color = c.muted
                )
            }
            Text(
                text = statusText,
                fontWeight = FontWeight.Bold,
                fontSize = 15.sp,
                color = statusColor
            )
        }
    }
}

@Composable
fun ArchivedTripsDropdown(
    settledGroups: List<GroupSummary>,
    onOpenGroup: (Long) -> Unit,
    modifier: Modifier = Modifier
) {
    val c = ShareMigoTheme.colors
    var expanded by rememberSaveable { mutableStateOf(false) }

    Column(modifier = modifier.fillMaxWidth()) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(20.dp))
                .clickable { expanded = !expanded },
            shape = RoundedCornerShape(20.dp),
            color = c.card,
            border = BorderStroke(1.dp, c.line)
        ) {
            Row(
                modifier = Modifier.padding(14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                CategoryTile(
                    iconKey = IconKey.CHECK,
                    colorTheme = GroupThemeColor.MINT,
                    size = 38.dp,
                    cornerRadius = 12.dp,
                    iconSize = 18.dp
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Past settled trips (${settledGroups.size})",
                        fontWeight = FontWeight.Bold,
                        fontSize = 14.sp,
                        color = c.ink
                    )
                    Text(
                        text = if (expanded) "Tap to hide" else "Tap to view settled trips",
                        style = MaterialTheme.typography.bodySmall,
                        color = c.muted
                    )
                }
                Icon(
                    imageVector = if (expanded) ShareMigoIcons.ChevronUp else ShareMigoIcons.ChevronDown,
                    contentDescription = if (expanded) "Collapse settled trips" else "Expand settled trips",
                    tint = c.muted,
                    modifier = Modifier.size(20.dp)
                )
            }
        }

        AnimatedVisibility(visible = expanded) {
            Column(
                modifier = Modifier.padding(top = 10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                settledGroups.forEach { group ->
                    GroupHorizontalCard(
                        name = group.name,
                        memberCount = group.members.size,
                        balanceCents = group.currentUserBalanceCents,
                        iconKey = group.icon,
                        colorTheme = group.colorTheme,
                        currency = group.currency,
                        expenseCount = group.expenseCount,
                        isSettled = group.isSettled,
                        customPhotoPath = group.customPhotoPath,
                        onClick = { onOpenGroup(group.id) }
                    )
                }
            }
        }
    }
}

@Composable
fun SoftPillBadge(
    text: String,
    containerColor: Color,
    contentColor: Color,
    onClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val shape = RoundedCornerShape(10.dp)
    Box(
        modifier = modifier
            .clip(shape)
            .background(containerColor)
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .border(1.dp, contentColor.copy(alpha = 0.16f), shape)
            .padding(horizontal = 10.dp, vertical = 6.dp)
    ) {
        Text(
            text = text,
            color = contentColor,
            fontSize = 12.sp,
            fontWeight = FontWeight.SemiBold
        )
    }
}

@Composable
fun TripCoverPickerCard(
    tripName: String,
    customPhotoPath: String?,
    onPickPhoto: () -> Unit,
    onRemovePhoto: (() -> Unit)?,
    modifier: Modifier = Modifier
) {
    val coverBitmap = rememberLocalPhotoBitmap(customPhotoPath)
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(138.dp)
            .clip(RoundedCornerShape(18.dp))
            .background(
                Brush.linearGradient(
                    colors = listOf(
                        Color(0xFF102A1E),
                        Color(0xFF22754A)
                    )
                )
            )
            .clickable(onClick = onPickPhoto)
    ) {
        if (coverBitmap != null) {
            Image(
                bitmap = coverBitmap,
                contentDescription = "Trip background preview",
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        } else {
            Icon(
                imageVector = ShareMigoIcons.Plane,
                contentDescription = null,
                tint = Color.White.copy(alpha = 0.16f),
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(16.dp)
                    .size(58.dp)
            )
        }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            Color.Black.copy(alpha = 0.12f),
                            Color.Black.copy(alpha = 0.70f)
                        )
                    )
                )
        )

        Row(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(10.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(50))
                    .background(Color.Black.copy(alpha = 0.55f))
                    .clickable(onClick = onPickPhoto)
                    .padding(horizontal = 10.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                Icon(
                    imageVector = ShareMigoIcons.Camera,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(14.dp)
                )
                Text(
                    text = if (customPhotoPath == null) "Add cover photo" else "Change cover",
                    color = Color.White,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }
            if (onRemovePhoto != null) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .background(Color.Black.copy(alpha = 0.55f))
                        .clickable(onClick = onRemovePhoto)
                        .padding(horizontal = 10.dp, vertical = 6.dp)
                ) {
                    Text(
                        text = "Remove",
                        color = Color(0xFFFFB4A2),
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }

        Column(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(horizontal = 14.dp, vertical = 12.dp)
        ) {
            Text(
                text = tripName.trim().ifEmpty { "New Trip" },
                color = Color.White,
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = "Shown as trip header background",
                color = Color.White.copy(alpha = 0.8f),
                fontSize = 11.sp
            )
        }
    }
}

@Composable
fun ConfirmationToast(
    title: String,
    subtitle: String?,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    val c = ShareMigoTheme.colors
    val containerColor = if (c.isDark) Color(0xFF1D3328) else c.ink
    val titleColor = if (c.isDark) c.ink else Color.White
    val subtitleColor = if (c.isDark) c.muted else Color.White.copy(alpha = 0.78f)
    val badgeBg = if (c.isDark) c.primary else c.mint
    val badgeIconTint = if (c.isDark) c.onPrimary else c.primary
    val borderStroke = if (c.isDark) BorderStroke(1.dp, c.mintDivider) else null

    Surface(
        modifier = modifier
            .clip(RoundedCornerShape(18.dp))
            .clickable(onClick = onDismiss)
            .semantics(mergeDescendants = true) {
                liveRegion = LiveRegionMode.Polite
            },
        shape = RoundedCornerShape(18.dp),
        color = containerColor,
        border = borderStroke,
        shadowElevation = 8.dp
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(30.dp)
                    .clip(CircleShape)
                    .background(badgeBg),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = ShareMigoIcons.Check,
                    contentDescription = null,
                    tint = badgeIconTint,
                    modifier = Modifier.size(16.dp)
                )
            }
            Column(
                modifier = Modifier.weight(1f, fill = false),
                verticalArrangement = Arrangement.spacedBy(1.dp)
            ) {
                Text(
                    text = title,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    color = titleColor,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (!subtitle.isNullOrBlank()) {
                    Text(
                        text = subtitle,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium,
                        color = subtitleColor,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}
