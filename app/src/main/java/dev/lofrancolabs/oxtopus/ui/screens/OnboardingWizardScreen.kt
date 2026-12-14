package dev.lofrancolabs.oxtopus.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.lofrancolabs.oxtopus.domain.OnboardingCompletionAction
import dev.lofrancolabs.oxtopus.domain.OnboardingWizardPolicy
import dev.lofrancolabs.oxtopus.domain.OnboardingWizardStep
import dev.lofrancolabs.oxtopus.domain.ProfileHelper
import dev.lofrancolabs.oxtopus.model.GroupThemeColor
import dev.lofrancolabs.oxtopus.ui.components.CardListContainer
import dev.lofrancolabs.oxtopus.ui.components.CardRowDivider
import dev.lofrancolabs.oxtopus.ui.components.ShareMigoButton
import dev.lofrancolabs.oxtopus.ui.components.SoftPillBadge
import dev.lofrancolabs.oxtopus.ui.components.themeTileColors
import dev.lofrancolabs.oxtopus.ui.icons.ShareMigoIcons
import dev.lofrancolabs.oxtopus.ui.theme.ShareMigoTheme

@Composable
fun OnboardingWizardScreen(
    initialName: String = "",
    needsDisplayName: Boolean,
    hasIncomingInvite: Boolean = false,
    isReplay: Boolean = false,
    onComplete: (chosenName: String?, action: OnboardingCompletionAction) -> Unit,
    onDismissReplay: () -> Unit = {}
) {
    val c = ShareMigoTheme.colors
    val steps = remember(needsDisplayName, hasIncomingInvite, isReplay) {
        OnboardingWizardPolicy.steps(
            needsDisplayName = needsDisplayName,
            hasIncomingInvite = hasIncomingInvite,
            isReplay = isReplay
        )
    }

    var currentIndex by rememberSaveable { mutableIntStateOf(0) }
    val safeIndex = currentIndex.coerceIn(0, steps.lastIndex)
    val currentStep = steps[safeIndex]

    var nameInput by rememberSaveable {
        mutableStateOf(
            if (ProfileHelper.needsDisplayName(initialName)) "" else initialName.trim()
        )
    }
    var errorText by rememberSaveable { mutableStateOf<String?>(null) }
    var navigationDirection by remember { mutableIntStateOf(1) }

    val goForwardTo: (Int) -> Unit = { target ->
        navigationDirection = 1
        currentIndex = target.coerceIn(0, steps.lastIndex)
    }

    val goBack: () -> Unit = {
        if (safeIndex > 0) {
            navigationDirection = -1
            currentIndex = safeIndex - 1
        } else if (isReplay) {
            onDismissReplay()
        }
    }

    BackHandler(enabled = safeIndex > 0 || isReplay) {
        goBack()
    }

    val committedName: String? = if (needsDisplayName) {
        nameInput.trim().takeIf { it.isNotEmpty() }
    } else {
        null
    }
    val effectiveDisplayName = committedName ?: initialName.trim()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(c.bg)
            .statusBarsPadding()
            .navigationBarsPadding()
            .imePadding(),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // Top bar: Back / Close, Progress Pills, Skip
        Row(
            modifier = Modifier
                .widthIn(max = 460.dp)
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            if (safeIndex > 0) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(c.card)
                        .clickable(onClick = goBack),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = ShareMigoIcons.ArrowLeft,
                        contentDescription = "Back",
                        tint = c.ink,
                        modifier = Modifier.size(20.dp)
                    )
                }
            } else if (isReplay) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(c.card)
                        .clickable(onClick = onDismissReplay),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = ShareMigoIcons.Close,
                        contentDescription = "Close",
                        tint = c.ink,
                        modifier = Modifier.size(18.dp)
                    )
                }
            } else {
                Spacer(modifier = Modifier.size(40.dp))
            }

            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                steps.forEachIndexed { index, _ ->
                    val isActive = index == safeIndex
                    val isCompleted = index < safeIndex
                    Box(
                        modifier = Modifier
                            .width(if (isActive) 24.dp else 8.dp)
                            .height(6.dp)
                            .clip(CircleShape)
                            .background(
                                when {
                                    isActive -> c.primary
                                    isCompleted -> c.primary.copy(alpha = 0.45f)
                                    else -> c.line
                                }
                            )
                    )
                }
            }

            val showSkip = OnboardingWizardPolicy.canSkipFrom(
                step = currentStep,
                needsDisplayName = needsDisplayName,
                isReplay = isReplay
            )
            if (showSkip) {
                TextButton(
                    onClick = {
                        val target = OnboardingWizardPolicy.skipTargetIndex(
                            steps = steps,
                            currentIndex = safeIndex,
                            needsDisplayName = needsDisplayName,
                            isReplay = isReplay
                        )
                        if (target != null) {
                            goForwardTo(target)
                        } else {
                            onDismissReplay()
                        }
                    }
                ) {
                    Text(
                        text = "Skip",
                        color = c.muted,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 14.sp
                    )
                }
            } else {
                Spacer(modifier = Modifier.width(48.dp))
            }
        }

        // Main step body
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState()),
            contentAlignment = Alignment.Center
        ) {
            AnimatedContent(
                targetState = currentStep,
                transitionSpec = {
                    val slideOffset = { fullWidth: Int ->
                        if (navigationDirection >= 0) fullWidth / 4 else -fullWidth / 4
                    }
                    (fadeIn(tween(220)) + slideInHorizontally(tween(220), initialOffsetX = slideOffset))
                        .togetherWith(
                            fadeOut(tween(180)) + slideOutHorizontally(tween(180)) { fullWidth ->
                                -slideOffset(fullWidth)
                            }
                        )
                },
                label = "onboarding_wizard_step"
            ) { step ->
                Column(
                    modifier = Modifier
                        .widthIn(max = 460.dp)
                        .fillMaxWidth()
                        .padding(horizontal = 24.dp, vertical = 16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(20.dp)
                ) {
                    when (step) {
                        OnboardingWizardStep.WELCOME -> {
                            WelcomeStepContent(
                                onContinue = { goForwardTo(safeIndex + 1) }
                            )
                        }

                        OnboardingWizardStep.HOW_IT_WORKS -> {
                            HowItWorksStepContent(
                                ctaText = if (needsDisplayName) "Set up your name" else "Continue",
                                onContinue = { goForwardTo(safeIndex + 1) }
                            )
                        }

                        OnboardingWizardStep.YOUR_NAME -> {
                            YourNameStepContent(
                                nameInput = nameInput,
                                errorText = errorText,
                                ctaText = if (hasIncomingInvite) "Continue to trip invite" else "Continue",
                                onNameChange = {
                                    nameInput = it
                                    errorText = null
                                },
                                onSubmit = {
                                    val trimmed = nameInput.trim()
                                    val validationError = ProfileHelper.validateDisplayName(trimmed)
                                    if (validationError != null) {
                                        errorText = validationError
                                    } else if (hasIncomingInvite || safeIndex >= steps.lastIndex) {
                                        onComplete(trimmed, OnboardingCompletionAction.EXPLORE)
                                    } else {
                                        goForwardTo(safeIndex + 1)
                                    }
                                }
                            )
                        }

                        OnboardingWizardStep.FIRST_ACTION -> {
                            FirstActionStepContent(
                                headline = OnboardingWizardPolicy.firstActionHeadline(
                                    displayName = effectiveDisplayName,
                                    isReplay = isReplay
                                ),
                                isReplay = isReplay,
                                onCreateTrip = {
                                    onComplete(committedName, OnboardingCompletionAction.CREATE_TRIP)
                                },
                                onJoinViaLink = {
                                    onComplete(committedName, OnboardingCompletionAction.JOIN_VIA_LINK)
                                },
                                onSecondaryDismiss = {
                                    if (isReplay) {
                                        onDismissReplay()
                                    } else {
                                        onComplete(committedName, OnboardingCompletionAction.EXPLORE)
                                    }
                                }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun WelcomeStepContent(
    onContinue: () -> Unit
) {
    val c = ShareMigoTheme.colors

    Box(
        modifier = Modifier
            .size(64.dp)
            .clip(RoundedCornerShape(20.dp))
            .background(c.primary),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = ShareMigoIcons.Octopus,
            contentDescription = "Oxtopus",
            tint = c.mint,
            modifier = Modifier.size(50.dp)
        )
    }

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text(
            text = "Welcome to Oxtopus",
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.ExtraBold,
            color = c.ink,
            textAlign = TextAlign.Center
        )
        Text(
            text = "Split group & trip expenses effortlessly — no accounts, no sign-ups, no friction.",
            style = MaterialTheme.typography.bodyMedium,
            color = c.muted,
            textAlign = TextAlign.Center
        )
    }

    CardListContainer {
        WizardFeatureRow(
            icon = ShareMigoIcons.Link,
            colorTheme = GroupThemeColor.MINT,
            title = "Share one trip link",
            description = "Invite friends via any chat app. They tap the link and join immediately."
        )
        CardRowDivider()
        WizardFeatureRow(
            icon = ShareMigoIcons.PieChart,
            colorTheme = GroupThemeColor.SKY,
            title = "Split any way you like",
            description = "Equal, exact amounts, percentages, or shares — even across multiple currencies."
        )
        CardRowDivider()
        WizardFeatureRow(
            icon = ShareMigoIcons.SimplifyDebts,
            colorTheme = GroupThemeColor.SAND,
            title = "Settle in fewer transfers",
            description = "Oxtopus simplifies group debts automatically to minimize who pays whom."
        )
    }

    ShareMigoButton(
        text = "How it works",
        icon = ShareMigoIcons.ArrowRight,
        onClick = onContinue,
        modifier = Modifier.fillMaxWidth()
    )
}

@Composable
private fun HowItWorksStepContent(
    ctaText: String,
    onContinue: () -> Unit
) {
    val c = ShareMigoTheme.colors

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text(
            text = "How a trip works",
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.ExtraBold,
            color = c.ink,
            textAlign = TextAlign.Center
        )
        Text(
            text = "From your first coffee to settling up in three simple steps.",
            style = MaterialTheme.typography.bodyMedium,
            color = c.muted,
            textAlign = TextAlign.Center
        )
    }

    CardListContainer {
        WizardNumberedStepRow(
            number = "1",
            title = "Create or join a trip",
            description = "Pick a name and currency, or open an invite link from a friend."
        )
        CardRowDivider()
        WizardNumberedStepRow(
            number = "2",
            title = "Log shared expenses",
            description = "Choose who paid and how to split. Works offline and syncs live."
        )
        CardRowDivider()
        WizardNumberedStepRow(
            number = "3",
            title = "Settle up cleanly",
            description = "See your live balance anytime and settle with one tap."
        )
    }

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        color = c.mint,
        border = BorderStroke(1.dp, c.mintBorder)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "EXAMPLE · WEEKEND IN LISBON",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 0.7.sp,
                    color = c.primary
                )
                SoftPillBadge(
                    text = "3 people",
                    containerColor = c.card,
                    contentColor = c.primary
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(c.card),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = ShareMigoIcons.Utensils,
                        contentDescription = null,
                        tint = c.primary,
                        modifier = Modifier.size(18.dp)
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Dinner at Time Out",
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                        color = c.ink
                    )
                    Text(
                        text = "Paid by Maya",
                        fontSize = 12.sp,
                        color = c.muted
                    )
                }
                Text(
                    text = "€60.00",
                    fontSize = 15.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = c.ink
                )
            }

            HorizontalDivider(thickness = 1.dp, color = c.mintDivider)

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = ShareMigoIcons.Check,
                    contentDescription = null,
                    tint = c.primary,
                    modifier = Modifier.size(16.dp)
                )
                Text(
                    text = "Alex & Sam each owe Maya €20.00",
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = c.primary
                )
            }
        }
    }

    ShareMigoButton(
        text = ctaText,
        icon = ShareMigoIcons.ArrowRight,
        onClick = onContinue,
        modifier = Modifier.fillMaxWidth()
    )
}

@Composable
private fun YourNameStepContent(
    nameInput: String,
    errorText: String?,
    ctaText: String,
    onNameChange: (String) -> Unit,
    onSubmit: () -> Unit
) {
    val c = ShareMigoTheme.colors

    Box(
        modifier = Modifier
            .size(56.dp)
            .clip(RoundedCornerShape(18.dp))
            .background(c.mint),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = ShareMigoIcons.Person,
            contentDescription = null,
            tint = c.primary,
            modifier = Modifier.size(28.dp)
        )
    }

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text(
            text = "What should friends call you?",
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.ExtraBold,
            color = c.ink,
            textAlign = TextAlign.Center
        )
        Text(
            text = "Your name appears on shared trips and expenses. No account or password required.",
            style = MaterialTheme.typography.bodyMedium,
            color = c.muted,
            textAlign = TextAlign.Center
        )
    }

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        color = c.card,
        border = BorderStroke(1.dp, c.line)
    ) {
        Column(modifier = Modifier.padding(20.dp)) {
            OutlinedTextField(
                value = nameInput,
                onValueChange = onNameChange,
                label = { Text("Your name") },
                placeholder = { Text("e.g. Alex") },
                singleLine = true,
                isError = errorText != null,
                keyboardOptions = KeyboardOptions(
                    capitalization = KeyboardCapitalization.Words,
                    imeAction = ImeAction.Done
                ),
                keyboardActions = KeyboardActions(
                    onDone = { onSubmit() }
                ),
                modifier = Modifier.fillMaxWidth()
            )

            if (errorText != null) {
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = errorText,
                    color = c.debt,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }

            Spacer(modifier = Modifier.height(16.dp))

            ShareMigoButton(
                text = ctaText,
                enabled = nameInput.trim().isNotEmpty(),
                onClick = onSubmit,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }

    Text(
        text = "You can change this or add an optional email anytime in your profile.",
        style = MaterialTheme.typography.bodySmall,
        color = c.muted,
        textAlign = TextAlign.Center
    )
}

@Composable
private fun FirstActionStepContent(
    headline: String,
    isReplay: Boolean,
    onCreateTrip: () -> Unit,
    onJoinViaLink: () -> Unit,
    onSecondaryDismiss: () -> Unit
) {
    val c = ShareMigoTheme.colors

    Box(
        modifier = Modifier
            .size(56.dp)
            .clip(RoundedCornerShape(18.dp))
            .background(c.mint),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = ShareMigoIcons.Plane,
            contentDescription = null,
            tint = c.primary,
            modifier = Modifier.size(26.dp)
        )
    }

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text(
            text = headline,
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.ExtraBold,
            color = c.ink,
            textAlign = TextAlign.Center
        )
        Text(
            text = "Pick how you'd like to get started:",
            style = MaterialTheme.typography.bodyMedium,
            color = c.muted,
            textAlign = TextAlign.Center
        )
    }

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        FirstActionCard(
            icon = ShareMigoIcons.Plus,
            colorTheme = GroupThemeColor.MINT,
            title = if (isReplay) "Create a new trip" else "Create your first trip",
            subtitle = "Set a trip name and currency, then invite friends with a link.",
            highlighted = true,
            onClick = onCreateTrip
        )

        FirstActionCard(
            icon = ShareMigoIcons.Link,
            colorTheme = GroupThemeColor.SKY,
            title = "Join a friend's trip",
            subtitle = "Paste an Oxtopus invite link someone shared with you.",
            highlighted = false,
            onClick = onJoinViaLink
        )
    }

    TextButton(onClick = onSecondaryDismiss) {
        Text(
            text = if (isReplay) "Done" else "Explore the app first",
            color = c.muted,
            fontWeight = FontWeight.SemiBold,
            fontSize = 14.sp
        )
    }
}

@Composable
private fun WizardFeatureRow(
    icon: ImageVector,
    colorTheme: GroupThemeColor,
    title: String,
    description: String
) {
    val c = ShareMigoTheme.colors
    val (bg, fg) = themeTileColors(colorTheme)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(16.dp),
        verticalAlignment = Alignment.Top,
        horizontalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Box(
            modifier = Modifier
                .size(40.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(bg),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = fg,
                modifier = Modifier.size(20.dp)
            )
        }
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = title,
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold,
                color = c.ink
            )
            Text(
                text = description,
                style = MaterialTheme.typography.bodySmall,
                color = c.muted
            )
        }
    }
}

@Composable
private fun WizardNumberedStepRow(
    number: String,
    title: String,
    description: String
) {
    val c = ShareMigoTheme.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(16.dp),
        verticalAlignment = Alignment.Top,
        horizontalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Box(
            modifier = Modifier
                .size(32.dp)
                .clip(CircleShape)
                .background(c.mint),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = number,
                fontSize = 14.sp,
                fontWeight = FontWeight.ExtraBold,
                color = c.primary
            )
        }
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = title,
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold,
                color = c.ink
            )
            Text(
                text = description,
                style = MaterialTheme.typography.bodySmall,
                color = c.muted
            )
        }
    }
}

@Composable
private fun FirstActionCard(
    icon: ImageVector,
    colorTheme: GroupThemeColor,
    title: String,
    subtitle: String,
    highlighted: Boolean,
    onClick: () -> Unit
) {
    val c = ShareMigoTheme.colors
    val (bg, fg) = themeTileColors(colorTheme)
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(20.dp),
        color = c.card,
        border = BorderStroke(
            width = if (highlighted) 1.5.dp else 1.dp,
            color = if (highlighted) c.primary else c.line
        )
    ) {
        Row(
            modifier = Modifier.padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(bg),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = fg,
                    modifier = Modifier.size(22.dp)
                )
            }
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = title,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                    color = c.ink
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = c.muted
                )
            }
            Icon(
                imageVector = ShareMigoIcons.ArrowRight,
                contentDescription = null,
                tint = if (highlighted) c.primary else c.muted,
                modifier = Modifier.size(18.dp)
            )
        }
    }
}
