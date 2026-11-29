package dev.lofrancolabs.oxtopus.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import dev.lofrancolabs.oxtopus.domain.InviteDecodeResult
import dev.lofrancolabs.oxtopus.domain.InviteLinkCodec
import dev.lofrancolabs.oxtopus.domain.SharedTripPayload
import dev.lofrancolabs.oxtopus.model.ActivityItemUiModel
import dev.lofrancolabs.oxtopus.model.GroupSummary
import dev.lofrancolabs.oxtopus.model.MainTab
import dev.lofrancolabs.oxtopus.model.SuggestedTransfer
import dev.lofrancolabs.oxtopus.ui.components.BottomNavBar
import dev.lofrancolabs.oxtopus.ui.components.TopBrandBar
import dev.lofrancolabs.oxtopus.ui.dialogs.AddEditExpenseDialog
import dev.lofrancolabs.oxtopus.ui.dialogs.CreateEditGroupDialog
import dev.lofrancolabs.oxtopus.ui.dialogs.ExpenseDetailDialog
import dev.lofrancolabs.oxtopus.ui.dialogs.JoinTripLinkDialog
import dev.lofrancolabs.oxtopus.ui.dialogs.SettleUpDialog
import dev.lofrancolabs.oxtopus.ui.dialogs.ShareGroupLinkDialog
import dev.lofrancolabs.oxtopus.ui.screens.ActivityScreen
import dev.lofrancolabs.oxtopus.ui.screens.GroupsScreen
import dev.lofrancolabs.oxtopus.ui.screens.HomeScreen
import dev.lofrancolabs.oxtopus.ui.screens.ProfileScreen
import dev.lofrancolabs.oxtopus.ui.theme.ShareMigoTheme
import dev.lofrancolabs.oxtopus.viewmodel.ShareMigoViewModel

@Composable
fun ShareMigoApp(
    incomingInviteUri: String? = null,
    onConsumeInviteUri: () -> Unit = {},
    viewModel: ShareMigoViewModel = viewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    ShareMigoTheme(themeMode = uiState.preferences.themeMode) {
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

        val currentUser = uiState.currentUser!!
        var currentTab by remember { mutableStateOf(MainTab.HOME) }
        var selectedGroupId by remember { mutableStateOf<Long?>(null) }

        // Dialog state
        var showExpenseDialog by remember { mutableStateOf(false) }
        var expenseInitialGroupId by remember { mutableStateOf<Long?>(null) }
        var editingExpense by remember { mutableStateOf<ActivityItemUiModel?>(null) }

        var showGroupDialog by remember { mutableStateOf(false) }
        var editingGroup by remember { mutableStateOf<GroupSummary?>(null) }

        var showSettleDialog by remember { mutableStateOf(false) }
        var settleInitialGroupId by remember { mutableStateOf<Long?>(null) }
        var settleInitialTransfer by remember { mutableStateOf<SuggestedTransfer?>(null) }

        var selectedActivityDetail by remember { mutableStateOf<ActivityItemUiModel?>(null) }

        var shareTripPayload by remember { mutableStateOf<SharedTripPayload?>(null) }
        var showJoinTripDialog by remember { mutableStateOf(false) }
        var joinInitialPayload by remember { mutableStateOf<SharedTripPayload?>(null) }
        var joinInitialError by remember { mutableStateOf<String?>(null) }

        LaunchedEffect(incomingInviteUri, uiState.isLoaded) {
            val uri = incomingInviteUri
            if (!uri.isNullOrBlank() && uiState.isLoaded) {
                when (val result = InviteLinkCodec.decodeFromAnyText(uri)) {
                    is InviteDecodeResult.Success -> {
                        joinInitialPayload = result.payload
                        joinInitialError = null
                    }
                    is InviteDecodeResult.Error -> {
                        joinInitialPayload = null
                        joinInitialError = result.message
                    }
                }
                showJoinTripDialog = true
                onConsumeInviteUri()
            }
        }

        val homeScrollState = rememberScrollState()
        val groupsScrollState = rememberScrollState()
        val activityScrollState = rememberScrollState()
        val profileScrollState = rememberScrollState()

        Scaffold(
            containerColor = c.bg,
            bottomBar = {
                BottomNavBar(
                    currentTab = currentTab,
                    onSelectTab = { tab ->
                        currentTab = tab
                        if (tab == MainTab.GROUPS) {
                            selectedGroupId = null
                        }
                    }
                )
            }
        ) { innerPadding ->
            val activeScroll = when (currentTab) {
                MainTab.HOME -> homeScrollState
                MainTab.GROUPS -> groupsScrollState
                MainTab.ACTIVITY -> activityScrollState
                MainTab.PROFILE -> profileScrollState
            }

            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(c.bg)
                    .padding(bottom = innerPadding.calculateBottomPadding()),
                contentAlignment = Alignment.TopCenter
            ) {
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
                        onAvatarClick = { currentTab = MainTab.PROFILE }
                    )

                    when (currentTab) {
                        MainTab.HOME -> HomeScreen(
                            uiState = uiState,
                            onAddExpense = {
                                editingExpense = null
                                expenseInitialGroupId = uiState.activeGroups.firstOrNull()?.id
                                    ?: uiState.groups.firstOrNull()?.id
                                showExpenseDialog = true
                            },
                            onSettleUp = {
                                settleInitialGroupId = null
                                settleInitialTransfer = null
                                showSettleDialog = true
                            },
                            onOpenGroup = { groupId ->
                                selectedGroupId = groupId
                                currentTab = MainTab.GROUPS
                            },
                            onNewGroup = {
                                editingGroup = null
                                showGroupDialog = true
                            },
                            onJoinByLink = {
                                joinInitialPayload = null
                                joinInitialError = null
                                showJoinTripDialog = true
                            },
                            onSeeAllActivity = { currentTab = MainTab.ACTIVITY },
                            onClickActivity = { selectedActivityDetail = it },
                            onSettleFriend = { friendBalance ->
                                val matchEntry = uiState.groupDetails.entries.firstOrNull { (_, detail) ->
                                    detail.suggestedTransfers.any {
                                        it.fromMemberId == friendBalance.member.id ||
                                            it.toMemberId == friendBalance.member.id
                                    }
                                }
                                settleInitialGroupId = matchEntry?.key
                                settleInitialTransfer = matchEntry?.value?.suggestedTransfers?.firstOrNull {
                                    it.fromMemberId == friendBalance.member.id ||
                                        it.toMemberId == friendBalance.member.id
                                }
                                showSettleDialog = true
                            }
                        )

                        MainTab.GROUPS -> GroupsScreen(
                            uiState = uiState,
                            selectedGroupId = selectedGroupId,
                            onSelectGroup = { selectedGroupId = it },
                            onNewGroup = {
                                editingGroup = null
                                showGroupDialog = true
                            },
                            onJoinByLink = {
                                joinInitialPayload = null
                                joinInitialError = null
                                showJoinTripDialog = true
                            },
                            onShareGroup = { groupId ->
                                shareTripPayload = viewModel.generateSharePayload(groupId)
                            },
                            onSwitchIdentity = { groupId, memberId ->
                                viewModel.switchGroupIdentity(groupId, memberId)
                            },
                            onEditGroup = { group ->
                                editingGroup = group
                                showGroupDialog = true
                            },
                            onDeleteGroup = { groupId ->
                                viewModel.deleteGroup(groupId)
                                selectedGroupId = null
                            },
                            onAddExpenseInGroup = { groupId ->
                                editingExpense = null
                                expenseInitialGroupId = groupId
                                showExpenseDialog = true
                            },
                            onSettleTransfer = { groupId, transfer ->
                                settleInitialGroupId = groupId
                                settleInitialTransfer = transfer
                                showSettleDialog = true
                            },
                            onClickActivity = { selectedActivityDetail = it }
                        )

                        MainTab.ACTIVITY -> ActivityScreen(
                            uiState = uiState,
                            onClickActivity = { selectedActivityDetail = it }
                        )

                        MainTab.PROFILE -> ProfileScreen(
                            uiState = uiState,
                            onUpdateName = viewModel::updateUserName,
                            onUpdateCurrency = viewModel::updateCurrency,
                            onUpdateTheme = viewModel::updateThemeMode,
                            onToggleSimplifyDebts = viewModel::updateSimplifyDebts,
                            onAddFriend = { name, color -> viewModel.addNewFriend(name, color) },
                            onClearAllData = viewModel::clearAllData
                        )
                    }
                }
            }
        }

        if (showExpenseDialog && uiState.groups.isNotEmpty()) {
            AddEditExpenseDialog(
                groups = uiState.groups,
                currentUserId = currentUser.id,
                currency = uiState.preferences.currency,
                initialGroupId = expenseInitialGroupId,
                editingExpense = editingExpense,
                onDismiss = {
                    showExpenseDialog = false
                    editingExpense = null
                },
                onSave = { id, groupId, desc, totalCents, payerId, splitType, icon, splits, notes, createdAt ->
                    viewModel.saveExpense(
                        expenseId = id,
                        groupId = groupId,
                        description = desc,
                        totalAmountCents = totalCents,
                        paidByMemberId = payerId,
                        splitType = splitType,
                        categoryIcon = icon,
                        splitsByMember = splits,
                        notes = notes,
                        createdAtEpochMs = createdAt
                    )
                    showExpenseDialog = false
                    editingExpense = null
                }
            )
        }

        if (showGroupDialog) {
            CreateEditGroupDialog(
                allMembers = uiState.allMembers,
                editingGroup = editingGroup,
                onDismiss = {
                    showGroupDialog = false
                    editingGroup = null
                },
                onAddFriend = { name, color -> viewModel.addNewFriend(name, color) },
                onSave = { groupId, name, icon, color, memberIds ->
                    viewModel.saveGroup(
                        groupId = groupId,
                        name = name,
                        icon = icon,
                        colorTheme = color,
                        memberIds = memberIds
                    )
                    showGroupDialog = false
                    editingGroup = null
                }
            )
        }

        if (showSettleDialog && uiState.groups.isNotEmpty()) {
            SettleUpDialog(
                groupDetails = uiState.groupDetails.values.toList(),
                currentUserId = currentUser.id,
                currency = uiState.preferences.currency,
                initialGroupId = settleInitialGroupId,
                initialTransfer = settleInitialTransfer,
                onDismiss = {
                    showSettleDialog = false
                    settleInitialTransfer = null
                },
                onConfirmSettlement = { groupId, payerId, receiverId, amountCents, notes ->
                    viewModel.recordSettlement(
                        groupId = groupId,
                        payerMemberId = payerId,
                        receiverMemberId = receiverId,
                        amountCents = amountCents,
                        notes = notes
                    )
                    showSettleDialog = false
                    settleInitialTransfer = null
                }
            )
        }

        shareTripPayload?.let { payload ->
            ShareGroupLinkDialog(
                payload = payload,
                onDismiss = { shareTripPayload = null },
                onPreviewJoinFlow = { previewPayload ->
                    shareTripPayload = null
                    joinInitialPayload = previewPayload
                    joinInitialError = null
                    showJoinTripDialog = true
                }
            )
        }

        if (showJoinTripDialog) {
            JoinTripLinkDialog(
                initialPayload = joinInitialPayload,
                defaultUserName = uiState.preferences.userName,
                initialError = joinInitialError,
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
                        selectedGroupId = joinedGroupId
                        currentTab = MainTab.GROUPS
                    }
                }
            )
        }

        selectedActivityDetail?.let { detail ->
            ExpenseDetailDialog(
                item = detail,
                currency = uiState.preferences.currency,
                onDismiss = { selectedActivityDetail = null },
                onEdit = {
                    selectedActivityDetail = null
                    editingExpense = detail
                    expenseInitialGroupId = detail.groupId
                    showExpenseDialog = true
                },
                onDelete = {
                    viewModel.deleteExpense(detail.id)
                    selectedActivityDetail = null
                }
            )
        }
    }
}
