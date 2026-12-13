package dev.lofrancolabs.oxtopus.ui.dialogs

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.lofrancolabs.oxtopus.data.TipJarBillingManager
import dev.lofrancolabs.oxtopus.domain.TipProductOffer
import dev.lofrancolabs.oxtopus.domain.TipTier
import dev.lofrancolabs.oxtopus.ui.components.ShareMigoButton
import dev.lofrancolabs.oxtopus.ui.icons.ShareMigoIcons
import dev.lofrancolabs.oxtopus.ui.theme.ShareMigoTheme

@Composable
fun TipJarDialog(
    onDismiss: () -> Unit,
    onTipCompleted: (TipTier) -> Unit
) {
    val c = ShareMigoTheme.colors
    val context = LocalContext.current
    val activity = remember(context) { context.findActivity() }
    val billingManager = remember(context) { TipJarBillingManager(context) }
    val uiState by billingManager.uiState.collectAsStateWithLifecycle()

    DisposableEffect(billingManager) {
        billingManager.start()
        onDispose { billingManager.close() }
    }

    LaunchedEffect(uiState.completedTier) {
        val completed = uiState.completedTier ?: return@LaunchedEffect
        onTipCompleted(completed)
    }

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(22.dp),
            color = c.card,
            tonalElevation = 0.dp,
            shadowElevation = 12.dp
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 22.dp, vertical = 24.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                val completedTier = uiState.completedTier
                if (completedTier != null) {
                    Box(
                        modifier = Modifier
                            .size(52.dp)
                            .clip(RoundedCornerShape(16.dp))
                            .background(c.mint),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = ShareMigoIcons.Check,
                            contentDescription = null,
                            tint = c.primary,
                            modifier = Modifier.size(26.dp)
                        )
                    }

                    Spacer(modifier = Modifier.height(14.dp))

                    Text(
                        text = "Thank you so much!",
                        fontSize = 19.sp,
                        fontWeight = FontWeight.Bold,
                        color = c.ink,
                        textAlign = TextAlign.Center
                    )

                    Spacer(modifier = Modifier.height(8.dp))

                    Text(
                        text = "Your ${completedTier.title.lowercase()} keeps Oxtopus fast, free, and ad-free for everyone.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = c.muted,
                        textAlign = TextAlign.Center
                    )

                    Spacer(modifier = Modifier.height(20.dp))

                    ShareMigoButton(
                        text = "Done",
                        onClick = {
                            billingManager.dismissCompletion()
                            onDismiss()
                        },
                        modifier = Modifier.fillMaxWidth()
                    )
                } else {
                    Box(
                        modifier = Modifier
                            .size(48.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(c.mint),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = ShareMigoIcons.Coffee,
                            contentDescription = null,
                            tint = c.primary,
                            modifier = Modifier.size(24.dp)
                        )
                    }

                    Spacer(modifier = Modifier.height(14.dp))

                    Text(
                        text = "Buy me a coffee",
                        fontSize = 19.sp,
                        fontWeight = FontWeight.Bold,
                        color = c.ink,
                        textAlign = TextAlign.Center
                    )

                    Spacer(modifier = Modifier.height(8.dp))

                    Text(
                        text = "Oxtopus is free, ad-free, and built independently. If it's been helpful on your trips, you can leave an optional tip.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = c.muted,
                        textAlign = TextAlign.Center
                    )

                    Spacer(modifier = Modifier.height(18.dp))

                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        uiState.offers.forEach { offer ->
                            TipOfferCard(
                                offer = offer,
                                isPurchasing = uiState.purchasingProductId == offer.tier.productId,
                                isAnyPurchasing = uiState.purchasingProductId != null || uiState.isLoading,
                                onClick = {
                                    if (activity != null) {
                                        billingManager.launchPurchase(activity, offer.tier.productId)
                                    }
                                }
                            )
                        }
                    }

                    if (uiState.isLoading) {
                        Spacer(modifier = Modifier.height(12.dp))
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(14.dp),
                                strokeWidth = 2.dp,
                                color = c.primary
                            )
                            Text(
                                text = "Loading Google Play prices…",
                                style = MaterialTheme.typography.bodySmall,
                                color = c.muted
                            )
                        }
                    } else if (!uiState.statusMessage.isNullOrBlank()) {
                        Spacer(modifier = Modifier.height(12.dp))
                        Text(
                            text = uiState.statusMessage!!,
                            style = MaterialTheme.typography.bodySmall,
                            color = c.muted,
                            textAlign = TextAlign.Center
                        )
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceEvenly
                    ) {
                        if (!uiState.isLoading && uiState.offers.none { it.isStoreProductLoaded }) {
                            TextButton(onClick = { billingManager.start() }) {
                                Text(
                                    text = "Retry",
                                    color = c.primary,
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 13.sp
                                )
                            }
                        }
                        TextButton(onClick = onDismiss) {
                            Text(
                                text = "Close",
                                color = c.muted,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 13.sp
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TipOfferCard(
    offer: TipProductOffer,
    isPurchasing: Boolean,
    isAnyPurchasing: Boolean,
    onClick: () -> Unit
) {
    val c = ShareMigoTheme.colors
    val highlighted = offer.tier.isHighlighted
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .clickable(enabled = !isAnyPurchasing, onClick = onClick),
        shape = RoundedCornerShape(14.dp),
        color = if (highlighted) c.mint else c.bg,
        border = BorderStroke(1.dp, if (highlighted) c.primary else c.line)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = offer.tier.title,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    color = c.ink
                )
                Text(
                    text = offer.tier.subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = c.muted
                )
            }
            Spacer(modifier = Modifier.width(12.dp))
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = if (highlighted) c.primary else c.card,
                border = if (highlighted) null else BorderStroke(1.dp, c.line)
            ) {
                Box(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                    contentAlignment = Alignment.Center
                ) {
                    if (isPurchasing) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(16.dp),
                            strokeWidth = 2.dp,
                            color = if (highlighted) c.onPrimary else c.primary
                        )
                    } else {
                        Text(
                            text = offer.localizedPrice,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (highlighted) c.onPrimary else c.ink
                        )
                    }
                }
            }
        }
    }
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}
