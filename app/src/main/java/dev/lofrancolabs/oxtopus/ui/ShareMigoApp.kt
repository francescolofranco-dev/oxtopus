package dev.lofrancolabs.oxtopus.ui

import android.Manifest
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.view.HapticFeedbackConstants
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import dev.lofrancolabs.oxtopus.data.PhotoStorageHelper
import dev.lofrancolabs.oxtopus.data.ReviewPromptStore
import dev.lofrancolabs.oxtopus.domain.ExpenseComposerHelper
import dev.lofrancolabs.oxtopus.domain.InviteDecodeResult
import dev.lofrancolabs.oxtopus.domain.InviteLinkCodec
import dev.lofrancolabs.oxtopus.domain.OnboardingCompletionAction
import dev.lofrancolabs.oxtopus.domain.ProfileHelper
import dev.lofrancolabs.oxtopus.domain.ReviewPromptPolicy
import dev.lofrancolabs.oxtopus.domain.SharedTripPayload
import dev.lofrancolabs.oxtopus.model.ActivityItemUiModel
import dev.lofrancolabs.oxtopus.model.MainTab
import dev.lofrancolabs.oxtopus.model.Member
import dev.lofrancolabs.oxtopus.notifications.OxtopusNotificationHelper
import dev.lofrancolabs.oxtopus.ui.components.BottomNavBar
import dev.lofrancolabs.oxtopus.ui.components.ConfirmationToast
import dev.lofrancolabs.oxtopus.ui.components.TopBrandBar
import dev.lofrancolabs.oxtopus.ui.dialogs.CreateEditGroupDialog
import dev.lofrancolabs.oxtopus.ui.dialogs.ExpenseDetailDialog
import dev.lofrancolabs.oxtopus.ui.dialogs.JoinTripLinkDialog
import dev.lofrancolabs.oxtopus.ui.dialogs.PhotoCropAndPreviewDialog
import dev.lofrancolabs.oxtopus.ui.dialogs.PhotoCropShape
import dev.lofrancolabs.oxtopus.ui.dialogs.RateAppDialog
import dev.lofrancolabs.oxtopus.ui.dialogs.ShareGroupLinkDialog
import dev.lofrancolabs.oxtopus.ui.dialogs.TipJarDialog
import dev.lofrancolabs.oxtopus.ui.icons.ShareMigoIcons
import dev.lofrancolabs.oxtopus.ui.screens.AddEditExpenseScreen
import dev.lofrancolabs.oxtopus.ui.screens.HomeScreen
import dev.lofrancolabs.oxtopus.ui.screens.MemberProfileScreen
import dev.lofrancolabs.oxtopus.ui.screens.NotificationSettingsScreen
import dev.lofrancolabs.oxtopus.ui.screens.OnboardingWizardScreen
import dev.lofrancolabs.oxtopus.ui.screens.SettingsScreen
import dev.lofrancolabs.oxtopus.ui.screens.TripActivityLogScreen
import dev.lofrancolabs.oxtopus.ui.screens.TripDetailScreen
import dev.lofrancolabs.oxtopus.ui.screens.TripSettingsScreen
import dev.lofrancolabs.oxtopus.ui.theme.ShareMigoTheme
import dev.lofrancolabs.oxtopus.viewmodel.ShareMigoViewModel
import kotlinx.coroutines.delay

private data class FeedbackToastState(
    val id: Long,
    val title: String,
    val subtitle: String?
)

@Composable
fun ShareMigoApp(
    incomingInviteUri: String? = null,
    onConsumeInviteUri: () -> Unit = {},
    incomingTripShareToken: String? = null,
    onConsumeTripShareToken: () -> Unit = {},
    viewModel: ShareMigoViewModel = viewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    var currentTab by remember { mutableStateOf(MainTab.HOME) }
    var selectedTripId by remember { mutableStateOf<Long?>(null) }
    var showTripSettings by remember { mutableStateOf(false) }
    var showTripActivityLog by remember { mutableStateOf(false) }
    var showNotificationSettings by remember { mutableStateOf(false) }
    var viewingProfileTarget by remember { mutableStateOf<Pair<Member, Long?>?>(null) }

    var showExpenseScreen by remember { mutableStateOf(false) }
    var expenseInitialGroupId by remember { mutableStateOf<Long?>(null) }
    var editingExpense by remember { mutableStateOf<ActivityItemUiModel?>(null) }

    var pendingOnboardingAction by remember { mutableStateOf<OnboardingCompletionAction?>(null) }
    var showOnboardingWizard by remember { mutableStateOf(false) }

    val isDarkHeroScreen = uiState.isLoaded &&
        !showExpenseScreen &&
        viewingProfileTarget == null &&
        currentTab == MainTab.HOME &&
        selectedTripId != null &&
        !showTripSettings &&
        !showTripActivityLog &&
        uiState.groupDetails[selectedTripId] != null

    ShareMigoTheme(
        themeMode = uiState.preferences.themeMode,
        forceLightStatusBarIcons = isDarkHeroScreen
    ) {
        val c = ShareMigoTheme.colors

        if (!uiState.isLoaded || uiState.currentUser == null) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(c.bg),
                contentAlignment = Alignment.Center
            ) {
                CircularProgressIndicator(color = c.primary)
            }
            return@ShareMigoTheme
        }

        val needsDisplayName = ProfileHelper.needsDisplayName(uiState.preferences.userName)
        if (needsDisplayName) {
            OnboardingWizardScreen(
                initialName = uiState.preferences.userName,
                needsDisplayName = true,
                hasIncomingInvite = !incomingInviteUri.isNullOrBlank(),
                isReplay = false,
                onComplete = { chosenName, action ->
                    pendingOnboardingAction = action
                    if (!chosenName.isNullOrBlank()) {
                        viewModel.updateUserName(chosenName)
                    }
                }
            )
            return@ShareMigoTheme
        }

        val context = LocalContext.current
        val rootView = LocalView.current
        val currentUser = uiState.currentUser!!

        var activeFeedbackToast by remember { mutableStateOf<FeedbackToastState?>(null) }
        var displayedFeedbackToast by remember { mutableStateOf<FeedbackToastState?>(null) }
        var feedbackSequence by remember { mutableStateOf(0L) }
        var highlightedExpenseId by remember { mutableStateOf<Long?>(null) }

        var reviewPromptState by remember { mutableStateOf(ReviewPromptStore.load(context)) }
        var showRateAppDialog by remember { mutableStateOf(false) }
        var showTipJarDialog by remember { mutableStateOf(false) }
        var pendingReviewPromptTrigger by remember { mutableStateOf(0) }

        val recordReviewPositiveAction: (Boolean) -> Unit = { isSettlement ->
            val evaluation = ReviewPromptPolicy.recordPositiveAction(
                state = reviewPromptState,
                isSettlement = isSettlement,
                nowEpochMs = System.currentTimeMillis()
            )
            reviewPromptState = evaluation.updatedState
            ReviewPromptStore.save(context, evaluation.updatedState)
            if (evaluation.shouldPrompt) {
                pendingReviewPromptTrigger += 1
            }
        }

        LaunchedEffect(pendingReviewPromptTrigger) {
            if (pendingReviewPromptTrigger > 0) {
                delay(1_200L)
                if (!reviewPromptState.hasReviewed) {
                    showRateAppDialog = true
                }
            }
        }

        val showFeedbackToast: (String, String?) -> Unit = { title, subtitle ->
            feedbackSequence += 1L
            val nextToast = FeedbackToastState(id = feedbackSequence, title = title, subtitle = subtitle)
            displayedFeedbackToast = nextToast
            activeFeedbackToast = nextToast
        }

        LaunchedEffect(activeFeedbackToast?.id) {
            if (activeFeedbackToast != null) {
                delay(3_200L)
                activeFeedbackToast = null
            }
        }

        LaunchedEffect(highlightedExpenseId) {
            if (highlightedExpenseId != null) {
                delay(2_200L)
                highlightedExpenseId = null
            }
        }

        // Dialog state
        var showGroupDialog by remember { mutableStateOf(false) }

        var selectedActivityDetail by remember { mutableStateOf<ActivityItemUiModel?>(null) }

        var shareTripPayload by remember { mutableStateOf<SharedTripPayload?>(null) }
        var showJoinTripDialog by remember { mutableStateOf(false) }
        var joinInitialPayload by remember { mutableStateOf<SharedTripPayload?>(null) }
        var joinInitialError by remember { mutableStateOf<String?>(null) }

        LaunchedEffect(pendingOnboardingAction) {
            val action = pendingOnboardingAction ?: return@LaunchedEffect
            pendingOnboardingAction = null
            when (action) {
                OnboardingCompletionAction.CREATE_TRIP -> {
                    currentTab = MainTab.HOME
                    selectedTripId = null
                    showGroupDialog = true
                }
                OnboardingCompletionAction.JOIN_VIA_LINK -> {
                    currentTab = MainTab.HOME
                    selectedTripId = null
                    joinInitialPayload = null
                    joinInitialError = null
                    showJoinTripDialog = true
                }
                OnboardingCompletionAction.EXPLORE -> Unit
            }
        }

        var pendingSelfPhotoCropUri by remember { mutableStateOf<Uri?>(null) }

        val selfPhotoPickerLauncher = rememberLauncherForActivityResult(
            contract = ActivityResultContracts.PickVisualMedia()
        ) { uri ->
            if (uri != null) {
                pendingSelfPhotoCropUri = uri
            }
        }

        val notificationPermissionLauncher = rememberLauncherForActivityResult(
            contract = ActivityResultContracts.RequestPermission()
        ) { granted ->
            viewModel.updatePushNotificationsEnabled(granted)
        }

        LaunchedEffect(uiState.isLoaded) {
            if (uiState.isLoaded &&
                Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                OxtopusNotificationHelper.shouldRequestInitialPermission(context)
            ) {
                OxtopusNotificationHelper.markInitialPermissionRequested(context)
                notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }

        val lifecycleOwner = LocalLifecycleOwner.current
        DisposableEffect(lifecycleOwner, uiState.isLoaded, uiState.preferences.pushNotificationsEnabled) {
            val observer = LifecycleEventObserver { _, event ->
                if (event == Lifecycle.Event.ON_RESUME && uiState.isLoaded) {
                    viewModel.onAppForegrounded()
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                        val granted = ContextCompat.checkSelfPermission(
                            context,
                            Manifest.permission.POST_NOTIFICATIONS
                        ) == PackageManager.PERMISSION_GRANTED
                        if (!granted && uiState.preferences.pushNotificationsEnabled) {
                            viewModel.updatePushNotificationsEnabled(false)
                        }
                    }
                }
            }
            lifecycleOwner.lifecycle.addObserver(observer)
            onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
        }

        BackHandler(
            enabled = !showExpenseScreen && viewingProfileTarget == null && !showOnboardingWizard && (showTripSettings || showTripActivityLog || showNotificationSettings || selectedTripId != null || currentTab != MainTab.HOME)
        ) {
            when {
                currentTab == MainTab.HOME && showTripSettings -> showTripSettings = false
                currentTab == MainTab.HOME && showTripActivityLog -> showTripActivityLog = false
                currentTab == MainTab.HOME && selectedTripId != null -> selectedTripId = null
                currentTab == MainTab.SETTINGS && showNotificationSettings -> showNotificationSettings = false
                else -> {
                    showTripSettings = false
                    showTripActivityLog = false
                    showNotificationSettings = false
                    currentTab = MainTab.HOME
                }
            }
        }

        LaunchedEffect(incomingInviteUri, uiState.isLoaded) {
            val uri = incomingInviteUri
            if (!uri.isNullOrBlank() && uiState.isLoaded) {
                when (val result = InviteLinkCodec.decodeFromAnyText(uri)) {
                    is InviteDecodeResult.Success -> {
                        val existingGroupId = viewModel.findGroupIdByShareToken(result.payload.shareToken)
                        if (existingGroupId != null) {
                            showExpenseScreen = false
                            editingExpense = null
                            viewingProfileTarget = null
                            selectedActivityDetail = null
                            shareTripPayload = null
                            showJoinTripDialog = false
                            showTripSettings = false
                            showTripActivityLog = false
                            currentTab = MainTab.HOME
                            selectedTripId = existingGroupId
                        } else {
                            joinInitialPayload = result.payload
                            joinInitialError = null
                            showJoinTripDialog = true
                        }
                    }
                    is InviteDecodeResult.Error -> {
                        joinInitialPayload = null
                        joinInitialError = result.message
                        showJoinTripDialog = true
                    }
                }
                onConsumeInviteUri()
            }
        }

        LaunchedEffect(incomingTripShareToken, uiState.isLoaded) {
            val token = incomingTripShareToken
            if (!token.isNullOrBlank() && uiState.isLoaded) {
                val targetGroupId = viewModel.findGroupIdByShareToken(token)
                if (targetGroupId != null) {
                    showExpenseScreen = false
                    editingExpense = null
                    viewingProfileTarget = null
                    selectedActivityDetail = null
                    shareTripPayload = null
                    showJoinTripDialog = false
                    showTripSettings = false
                    showTripActivityLog = false
                    currentTab = MainTab.HOME
                    selectedTripId = targetGroupId
                }
                onConsumeTripShareToken()
            }
        }

        val homeScrollState = rememberScrollState()
        val tripScrollState = rememberScrollState()
        val tripSettingsScrollState = rememberScrollState()
        val tripActivityLogScrollState = rememberScrollState()
        val settingsScrollState = rememberScrollState()
        val notificationSettingsScrollState = rememberScrollState()

        LaunchedEffect(selectedTripId) {
            showTripSettings = false
            showTripActivityLog = false
            tripScrollState.scrollTo(0)
        }

        LaunchedEffect(showTripSettings) {
            if (showTripSettings) {
                tripSettingsScrollState.scrollTo(0)
            }
        }

        LaunchedEffect(showTripActivityLog) {
            if (showTripActivityLog) {
                tripActivityLogScrollState.scrollTo(0)
            }
        }

        LaunchedEffect(showNotificationSettings) {
            if (showNotificationSettings) {
                notificationSettingsScrollState.scrollTo(0)
            }
        }

        Box(modifier = Modifier.fillMaxSize()) {
        Scaffold(
            containerColor = c.bg,
            bottomBar = {
                BottomNavBar(
                    currentTab = currentTab,
                    onSelectTab = { tab ->
                        if (tab == MainTab.HOME) {
                            showTripSettings = false
                            showTripActivityLog = false
                            selectedTripId = null
                        }
                        if (tab != MainTab.SETTINGS) {
                            showNotificationSettings = false
                        }
                        currentTab = tab
                    }
                )
            }
        ) { innerPadding ->
            val selectedDetail = if (currentTab == MainTab.HOME) {
                selectedTripId?.let { uiState.groupDetails[it] }
            } else {
                null
            }

            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(c.bg)
                    .padding(bottom = innerPadding.calculateBottomPadding()),
                contentAlignment = Alignment.TopCenter
            ) {
                if (selectedDetail != null && showTripSettings) {
                    Column(
                        modifier = Modifier
                            .widthIn(max = 560.dp)
                            .fillMaxWidth()
                            .imePadding()
                            .verticalScroll(tripSettingsScrollState)
                    ) {
                        TripSettingsScreen(
                            detail = selectedDetail,
                            onBack = { showTripSettings = false },
                            onSaveTripDetails = { name, currency, customPhotoPath ->
                                viewModel.saveGroup(
                                    groupId = selectedDetail.summary.id,
                                    name = name,
                                    currency = currency,
                                    simplifyDebts = selectedDetail.summary.simplifyDebts,
                                    customPhotoPath = customPhotoPath
                                )
                            },
                            onFetchExchangeRates = viewModel::fetchExchangeRates,
                            onConvertTripToCurrency = { targetCurrency, rates ->
                                viewModel.convertTripToCurrency(selectedDetail.summary.id, targetCurrency, rates)
                            },
                            onInviteViaLink = {
                                shareTripPayload = viewModel.generateSharePayload(selectedDetail.summary.id)
                            },
                            onClickMember = { member ->
                                viewingProfileTarget = member to selectedDetail.summary.id
                            },
                            onToggleSimplifyDebts = { enabled ->
                                viewModel.toggleTripSimplifyDebts(selectedDetail.summary.id, enabled)
                            },
                            onSwitchIdentity = { memberId ->
                                viewModel.switchGroupIdentity(selectedDetail.summary.id, memberId)
                            },
                            onSettleWholeTrip = {
                                val hapticType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                                    HapticFeedbackConstants.CONFIRM
                                } else {
                                    HapticFeedbackConstants.KEYBOARD_TAP
                                }
                                rootView.performHapticFeedback(hapticType)
                                viewModel.settleWholeTrip(selectedDetail.summary.id)
                                showFeedbackToast("Trip settled", selectedDetail.summary.name)
                                recordReviewPositiveAction(true)
                            },
                            onReopenTrip = {
                                viewModel.reopenTrip(selectedDetail.summary.id)
                                showFeedbackToast("Trip reopened", selectedDetail.summary.name)
                            },
                            onLeaveTrip = {
                                viewModel.leaveGroup(selectedDetail.summary.id)
                                showTripSettings = false
                                selectedTripId = null
                            },
                            onDeleteTrip = {
                                viewModel.deleteGroup(selectedDetail.summary.id)
                                showTripSettings = false
                                selectedTripId = null
                            }
                        )
                    }
                } else if (selectedDetail != null && showTripActivityLog) {
                    Column(
                        modifier = Modifier
                            .widthIn(max = 560.dp)
                            .fillMaxWidth()
                            .verticalScroll(tripActivityLogScrollState)
                    ) {
                        TripActivityLogScreen(
                            detail = selectedDetail,
                            onBack = { showTripActivityLog = false },
                            onClickExpense = { selectedActivityDetail = it }
                        )
                    }
                } else if (currentTab == MainTab.SETTINGS && showNotificationSettings) {
                    Column(
                        modifier = Modifier
                            .widthIn(max = 560.dp)
                            .fillMaxWidth()
                            .verticalScroll(notificationSettingsScrollState)
                    ) {
                        NotificationSettingsScreen(
                            preferences = uiState.preferences,
                            onBack = { showNotificationSettings = false },
                            onTogglePushNotifications = viewModel::updatePushNotificationsEnabled,
                            onToggleEmailNotifications = viewModel::updateEmailNotificationsEnabled,
                            onTogglePushNotificationEvent = viewModel::updatePushNotificationPreference,
                            onToggleEmailNotificationEvent = viewModel::updateEmailNotificationPreference
                        )
                    }
                } else if (selectedDetail != null) {
                    Column(
                        modifier = Modifier
                            .widthIn(max = 560.dp)
                            .fillMaxWidth()
                            .verticalScroll(tripScrollState)
                    ) {
                        TripDetailScreen(
                            detail = selectedDetail,
                            onBack = { selectedTripId = null },
                            onAddExpense = {
                                editingExpense = null
                                expenseInitialGroupId = selectedDetail.summary.id
                                showExpenseScreen = true
                            },
                            onShareTrip = {
                                shareTripPayload = viewModel.generateSharePayload(selectedDetail.summary.id)
                            },
                            onOpenTripSettings = {
                                showTripSettings = true
                            },
                            onOpenActivityLog = {
                                showTripActivityLog = true
                            },
                            onSettleMyPart = {
                                val hapticType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                                    HapticFeedbackConstants.CONFIRM
                                } else {
                                    HapticFeedbackConstants.KEYBOARD_TAP
                                }
                                rootView.performHapticFeedback(hapticType)
                                viewModel.settleMyPart(selectedDetail.summary.id)
                                showFeedbackToast("Your part settled", selectedDetail.summary.name)
                                recordReviewPositiveAction(true)
                            },
                            onSettleWholeTrip = {
                                val hapticType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                                    HapticFeedbackConstants.CONFIRM
                                } else {
                                    HapticFeedbackConstants.KEYBOARD_TAP
                                }
                                rootView.performHapticFeedback(hapticType)
                                viewModel.settleWholeTrip(selectedDetail.summary.id)
                                showFeedbackToast("Trip settled", selectedDetail.summary.name)
                                recordReviewPositiveAction(true)
                            },
                            onReopenTrip = {
                                viewModel.reopenTrip(selectedDetail.summary.id)
                                showFeedbackToast("Trip reopened", selectedDetail.summary.name)
                            },
                            onClickActivity = { selectedActivityDetail = it },
                            onClickMember = { member ->
                                viewingProfileTarget = member to selectedDetail.summary.id
                            },
                            onFetchExchangeRates = viewModel::fetchExchangeRates,
                            onConvertTripToCurrency = { targetCurrency, rates ->
                                viewModel.convertTripToCurrency(selectedDetail.summary.id, targetCurrency, rates)
                            },
                            highlightedExpenseId = highlightedExpenseId
                        )
                    }

                    Surface(
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .padding(end = 20.dp, bottom = 18.dp)
                            .clip(RoundedCornerShape(28.dp))
                            .clickable {
                                editingExpense = null
                                expenseInitialGroupId = selectedDetail.summary.id
                                showExpenseScreen = true
                            },
                        shape = RoundedCornerShape(28.dp),
                        color = c.primary,
                        contentColor = c.onPrimary,
                        shadowElevation = 6.dp
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 18.dp, vertical = 14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = ShareMigoIcons.Receipt,
                                contentDescription = null,
                                tint = c.onPrimary,
                                modifier = Modifier.size(20.dp)
                            )
                            Text(
                                text = "Add expense",
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Bold,
                                color = c.onPrimary
                            )
                        }
                    }
                } else {
                    val activeScroll = when (currentTab) {
                        MainTab.HOME -> homeScrollState
                        MainTab.SETTINGS -> settingsScrollState
                    }
                    Column(
                        modifier = Modifier
                            .widthIn(max = 520.dp)
                            .fillMaxWidth()
                            .statusBarsPadding()
                            .verticalScroll(activeScroll)
                            .padding(horizontal = 22.dp, vertical = 22.dp)
                    ) {
                        TopBrandBar(
                            initials = currentUser.initials,
                            avatarPhotoPath = uiState.preferences.avatarPhotoPath,
                            onAvatarClick = { viewingProfileTarget = currentUser to selectedTripId }
                        )

                        when (currentTab) {
                            MainTab.HOME -> HomeScreen(
                                uiState = uiState,
                                onOpenTrip = { tripId -> selectedTripId = tripId },
                                onAddExpenseInTrip = { tripId ->
                                    selectedTripId = tripId
                                    editingExpense = null
                                    expenseInitialGroupId = tripId
                                    showExpenseScreen = true
                                },
                                onShareTrip = { tripId ->
                                    shareTripPayload = viewModel.generateSharePayload(tripId)
                                },
                                onNewTrip = {
                                    showGroupDialog = true
                                },
                                onJoinByLink = {
                                    joinInitialPayload = null
                                    joinInitialError = null
                                    showJoinTripDialog = true
                                },
                                onOpenOnboardingWizard = { showOnboardingWizard = true }
                            )

                            MainTab.SETTINGS -> SettingsScreen(
                                uiState = uiState,
                                hasReviewedApp = reviewPromptState.hasReviewed,
                                onRateApp = {
                                    val updated = ReviewPromptPolicy.markReviewed(
                                        state = reviewPromptState,
                                        nowEpochMs = System.currentTimeMillis()
                                    )
                                    reviewPromptState = updated
                                    ReviewPromptStore.save(context, updated)
                                    ReviewPromptStore.openPlayStoreReviews(context)
                                },
                                onOpenTipJar = { showTipJarDialog = true },
                                onUpdateTheme = viewModel::updateThemeMode,
                                onUpdateDefaultSplit = viewModel::updateDefaultSplitType,
                                onToggleSimplifyDebts = viewModel::updateSimplifyDebts,
                                onOpenNotificationSettings = { showNotificationSettings = true },
                                onOpenOnboardingWizard = { showOnboardingWizard = true }
                            )
                        }
                    }

                    if (currentTab == MainTab.HOME && uiState.groups.isNotEmpty()) {
                        Surface(
                            modifier = Modifier
                                .align(Alignment.BottomEnd)
                                .padding(end = 20.dp, bottom = 18.dp)
                                .clip(RoundedCornerShape(28.dp))
                                .clickable { showGroupDialog = true },
                            shape = RoundedCornerShape(28.dp),
                            color = c.primary,
                            contentColor = c.onPrimary,
                            shadowElevation = 6.dp
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 18.dp, vertical = 14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = ShareMigoIcons.Plus,
                                    contentDescription = null,
                                    tint = c.onPrimary,
                                    modifier = Modifier.size(20.dp)
                                )
                                Text(
                                    text = "New trip",
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = c.onPrimary
                                )
                            }
                        }
                    }
                }

                val hasBottomFab = (selectedDetail != null && !showTripSettings && !showTripActivityLog) ||
                    (selectedDetail == null && currentTab == MainTab.HOME && uiState.groups.isNotEmpty())
                AnimatedVisibility(
                    visible = activeFeedbackToast != null,
                    enter = fadeIn(tween(180)) + slideInVertically(tween(220)) { it / 2 },
                    exit = fadeOut(tween(180)) + slideOutVertically(tween(200)) { it / 2 },
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(horizontal = 18.dp)
                        .padding(bottom = if (hasBottomFab) 82.dp else 18.dp)
                        .widthIn(max = 460.dp)
                ) {
                    displayedFeedbackToast?.let { toast ->
                        ConfirmationToast(
                            title = toast.title,
                            subtitle = toast.subtitle,
                            onDismiss = { activeFeedbackToast = null }
                        )
                    }
                }
            }
        }

        val targetExpenseTrip = (editingExpense?.groupId ?: expenseInitialGroupId ?: selectedTripId)
            ?.let { uiState.groupDetails[it]?.summary }
        if (showExpenseScreen && targetExpenseTrip != null) {
            AddEditExpenseScreen(
                trip = targetExpenseTrip,
                editingExpense = editingExpense,
                defaultSplitType = uiState.preferences.defaultSplitType,
                onDismiss = {
                    showExpenseScreen = false
                    editingExpense = null
                },
                onSave = { id, groupId, desc, totalCents, payerId, splitType, categoryIconKey, splits, notes, receiptPhotoPath, createdAt, currency ->
                    val feedback = ExpenseComposerHelper.formatExpenseSavedFeedback(
                        isEditing = id != null,
                        description = desc,
                        amountCents = totalCents,
                        currency = currency
                    )
                    val hapticType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                        HapticFeedbackConstants.CONFIRM
                    } else {
                        HapticFeedbackConstants.KEYBOARD_TAP
                    }
                    rootView.performHapticFeedback(hapticType)
                    viewModel.saveExpense(
                        expenseId = id,
                        groupId = groupId,
                        description = desc,
                        totalAmountCents = totalCents,
                        paidByMemberId = payerId,
                        splitType = splitType,
                        categoryIconKey = categoryIconKey,
                        splitsByMember = splits,
                        notes = notes,
                        receiptPhotoPath = receiptPhotoPath,
                        createdAtEpochMs = createdAt,
                        currency = currency,
                        onSaved = { savedId ->
                            highlightedExpenseId = savedId
                        }
                    )
                    showExpenseScreen = false
                    editingExpense = null
                    showFeedbackToast(feedback.title, feedback.subtitle)
                    if (id == null) {
                        recordReviewPositiveAction(false)
                    }
                }
            )
        }

        viewingProfileTarget?.let { (targetMember, contextTripId) ->
            val liveMember = uiState.allMembers.firstOrNull { it.id == targetMember.id } ?: targetMember
            val contextDetail = contextTripId?.let { uiState.groupDetails[it] }
            val contextTrip = contextDetail?.summary
            val isSelf = liveMember.isCurrentUser || (
                contextTrip != null &&
                    liveMember.id == contextTrip.identityMemberId &&
                    liveMember.name.equals(uiState.preferences.userName, ignoreCase = true)
                )
            MemberProfileScreen(
                member = liveMember,
                isSelf = isSelf,
                userEmail = uiState.preferences.userEmail,
                contextTripDetail = contextDetail,
                allTrips = uiState.groups,
                onDismiss = { viewingProfileTarget = null },
                onOpenTrip = { tripId ->
                    viewingProfileTarget = null
                    selectedTripId = tripId
                    currentTab = MainTab.HOME
                },
                onPickNewSelfPhoto = if (isSelf) {
                    {
                        selfPhotoPickerLauncher.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                        )
                    }
                } else {
                    null
                },
                onRemoveSelfPhoto = if (isSelf) {
                    {
                        val previousPath = uiState.preferences.avatarPhotoPath
                        viewModel.updateAvatarPhoto(null)
                        PhotoStorageHelper.deletePhotoIfInternal(context, previousPath)
                    }
                } else {
                    null
                },
                onSaveSelfProfile = if (isSelf) {
                    { updatedName, updatedEmail ->
                        viewModel.updateUserProfile(updatedName, updatedEmail)
                    }
                } else {
                    null
                },
                onRemoveFromTrip = if (!isSelf && contextDetail != null) {
                    {
                        viewModel.removeMemberFromTrip(contextDetail.summary.id, liveMember.id)
                        viewingProfileTarget = null
                    }
                } else {
                    null
                }
            )
        }
        }

        if (showGroupDialog) {
            CreateEditGroupDialog(
                onDismiss = { showGroupDialog = false },
                onSave = { name, currency, customPhotoPath ->
                    viewModel.saveGroup(
                        groupId = null,
                        name = name,
                        currency = currency,
                        simplifyDebts = uiState.preferences.simplifyDebts,
                        customPhotoPath = customPhotoPath,
                        onSaved = { savedId ->
                            selectedTripId = savedId
                            currentTab = MainTab.HOME
                        }
                    )
                    showGroupDialog = false
                }
            )
        }

        shareTripPayload?.let { payload ->
            ShareGroupLinkDialog(
                payload = payload,
                onDismiss = { shareTripPayload = null }
            )
        }

        if (showJoinTripDialog) {
            JoinTripLinkDialog(
                initialPayload = joinInitialPayload,
                defaultUserName = uiState.preferences.userName,
                initialError = joinInitialError,
                findExistingGroupId = viewModel::findGroupIdByShareToken,
                onOpenExistingTrip = { existingGroupId ->
                    showJoinTripDialog = false
                    joinInitialPayload = null
                    joinInitialError = null
                    showTripSettings = false
                    showTripActivityLog = false
                    selectedTripId = existingGroupId
                    currentTab = MainTab.HOME
                },
                onDismiss = {
                    showJoinTripDialog = false
                    joinInitialPayload = null
                    joinInitialError = null
                },
                onJoinTrip = { payload, claimedSyncKey, newName, newColor ->
                    viewModel.joinSharedTrip(
                        payload = payload,
                        claimedMemberSyncKey = claimedSyncKey,
                        newMemberName = newName,
                        newMemberColor = newColor
                    ) { joinedGroupId ->
                        showJoinTripDialog = false
                        joinInitialPayload = null
                        joinInitialError = null
                        selectedTripId = joinedGroupId
                        currentTab = MainTab.HOME
                    }
                }
            )
        }

        selectedActivityDetail?.let { detail ->
            val liveDetail = uiState.groupDetails[detail.groupId]
                ?.activities
                ?.firstOrNull { it.id == detail.id }
                ?: detail
            ExpenseDetailDialog(
                item = liveDetail,
                currency = liveDetail.currency,
                onDismiss = { selectedActivityDetail = null },
                onEdit = {
                    selectedActivityDetail = null
                    editingExpense = liveDetail
                    expenseInitialGroupId = liveDetail.groupId
                    showExpenseScreen = true
                },
                onDelete = {
                    viewModel.deleteExpense(liveDetail.id)
                    selectedActivityDetail = null
                },
                onClickMember = { member ->
                    selectedActivityDetail = null
                    viewingProfileTarget = member to liveDetail.groupId
                }
            )
        }

        pendingSelfPhotoCropUri?.let { uri ->
            PhotoCropAndPreviewDialog(
                sourceUri = uri,
                shape = PhotoCropShape.CIRCLE,
                previewTitle = uiState.preferences.userName,
                filePrefix = "profile",
                onDismiss = { pendingSelfPhotoCropUri = null },
                onPhotoSaved = { savedPath ->
                    val previousPath = uiState.preferences.avatarPhotoPath
                    viewModel.updateAvatarPhoto(savedPath)
                    PhotoStorageHelper.deletePhotoIfInternal(context, previousPath)
                    pendingSelfPhotoCropUri = null
                }
            )
        }

        if (showRateAppDialog) {
            RateAppDialog(
                onRateNow = {
                    showRateAppDialog = false
                    val updated = ReviewPromptPolicy.markReviewed(
                        state = reviewPromptState,
                        nowEpochMs = System.currentTimeMillis()
                    )
                    reviewPromptState = updated
                    ReviewPromptStore.save(context, updated)
                    ReviewPromptStore.openPlayStoreReviews(context)
                },
                onDismissLater = {
                    showRateAppDialog = false
                    val updated = ReviewPromptPolicy.markDismissed(
                        state = reviewPromptState,
                        nowEpochMs = System.currentTimeMillis()
                    )
                    reviewPromptState = updated
                    ReviewPromptStore.save(context, updated)
                },
                onAlreadyRated = {
                    showRateAppDialog = false
                    val updated = ReviewPromptPolicy.markReviewed(
                        state = reviewPromptState,
                        nowEpochMs = System.currentTimeMillis()
                    )
                    reviewPromptState = updated
                    ReviewPromptStore.save(context, updated)
                }
            )
        }

        if (showTipJarDialog) {
            TipJarDialog(
                onDismiss = { showTipJarDialog = false },
                onTipCompleted = { tier ->
                    val hapticType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                        HapticFeedbackConstants.CONFIRM
                    } else {
                        HapticFeedbackConstants.KEYBOARD_TAP
                    }
                    rootView.performHapticFeedback(hapticType)
                    showFeedbackToast("Thank you for the coffee!", tier.title)
                }
            )
        }

        if (showOnboardingWizard) {
            OnboardingWizardScreen(
                initialName = uiState.preferences.userName,
                needsDisplayName = false,
                hasIncomingInvite = false,
                isReplay = true,
                onComplete = { _, action ->
                    showOnboardingWizard = false
                    when (action) {
                        OnboardingCompletionAction.CREATE_TRIP -> {
                            currentTab = MainTab.HOME
                            selectedTripId = null
                            showGroupDialog = true
                        }
                        OnboardingCompletionAction.JOIN_VIA_LINK -> {
                            currentTab = MainTab.HOME
                            selectedTripId = null
                            joinInitialPayload = null
                            joinInitialError = null
                            showJoinTripDialog = true
                        }
                        OnboardingCompletionAction.EXPLORE -> Unit
                    }
                },
                onDismissReplay = { showOnboardingWizard = false }
            )
        }
    }
}
