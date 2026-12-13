package dev.lofrancolabs.oxtopus.ui.dialogs

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import dev.lofrancolabs.oxtopus.ui.components.ShareMigoButton
import dev.lofrancolabs.oxtopus.ui.icons.ShareMigoIcons
import dev.lofrancolabs.oxtopus.ui.theme.ShareMigoTheme

@Composable
fun RateAppDialog(
    onRateNow: () -> Unit,
    onDismissLater: () -> Unit,
    onAlreadyRated: () -> Unit
) {
    val c = ShareMigoTheme.colors

    Dialog(
        onDismissRequest = onDismissLater,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 24.dp),
            shape = RoundedCornerShape(26.dp),
            color = c.card
        ) {
            Column(
                modifier = Modifier.padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Box(
                    modifier = Modifier
                        .size(54.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .background(c.mint),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = ShareMigoIcons.Octopus,
                        contentDescription = null,
                        tint = c.primary,
                        modifier = Modifier.size(28.dp)
                    )
                }

                Spacer(modifier = Modifier.height(14.dp))

                Text(
                    text = "Enjoying Oxtopus?",
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                    color = c.ink,
                    textAlign = TextAlign.Center
                )

                Spacer(modifier = Modifier.height(6.dp))

                Text(
                    text = "If Oxtopus has made splitting trip expenses easier, a quick rating on Google Play helps others discover it.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = c.muted,
                    textAlign = TextAlign.Center
                )

                Spacer(modifier = Modifier.height(20.dp))

                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    ShareMigoButton(
                        text = "Rate on Google Play",
                        onClick = onRateNow,
                        modifier = Modifier.fillMaxWidth()
                    )
                    ShareMigoButton(
                        text = "Maybe later",
                        onClick = onDismissLater,
                        isSecondary = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    TextButton(onClick = onAlreadyRated) {
                        Text(
                            text = "I already rated",
                            style = MaterialTheme.typography.labelLarge,
                            color = c.muted
                        )
                    }
                }
            }
        }
    }
}
