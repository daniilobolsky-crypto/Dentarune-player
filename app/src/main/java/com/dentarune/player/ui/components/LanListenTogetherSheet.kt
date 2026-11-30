package com.dentarune.player.ui.components

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.Podcasts
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Storage
import androidx.compose.material.icons.filled.WifiTethering
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.dentarune.player.data.model.AudioTrack
import com.dentarune.player.data.model.FriendEntry
import com.dentarune.player.data.model.LanDiscoveredPeerOrRoom
import com.dentarune.player.data.model.LanRoomVisibility
import com.dentarune.player.data.model.UserProfile
import com.dentarune.player.lan.LanPermissionMode
import com.dentarune.player.lan.LanSessionMode
import com.dentarune.player.lan.LanSessionState
import com.dentarune.player.ui.i18n.LocalAppStrings
import com.dentarune.player.ui.layout.LocalLayoutProfile
import com.dentarune.player.ui.theme.AppTheme
import com.dentarune.player.ui.theme.calculateWcagContrast

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LanListenTogetherSheet(
    sessionState: LanSessionState,
    allTracks: List<AudioTrack>,
    localQueueCount: Int = 0,
    glowColor: Color,
    userProfile: UserProfile = UserProfile(),
    friends: List<FriendEntry> = emptyList(),
    discoveredPeers: List<LanDiscoveredPeerOrRoom> = emptyList(),
    onUpdateDisplayName: (String) -> Unit = {},
    onAvatarUriSelected: (Uri) -> Unit = {},
    onAvatarBitmapCropped: (android.graphics.Bitmap) -> Unit = {},
    onAddFriendByIdentifier: (identifier: String, optionalName: String) -> Unit = { _, _ -> },
    onAddFriendFromMember: (com.dentarune.player.lan.LanPeerMember) -> Unit = {},
    onAddFriendFromPeer: (LanDiscoveredPeerOrRoom) -> Unit = {},
    onListenTogetherWithFriend: (LanDiscoveredPeerOrRoom) -> Unit = {},
    onJoinDiscoveredRoom: (LanDiscoveredPeerOrRoom) -> Unit = {},
    onStartHosting: (permissionMode: LanPermissionMode, includeLocalQueue: Boolean, visibility: LanRoomVisibility) -> Unit,
    onJoinByCode: (String) -> Unit,
    onQuickConnectPayload: (QuickConnectPayload) -> Unit = {},
    onEnsureQuickConnectServerActive: () -> Unit = {},
    onStopSession: () -> Unit,
    onAddTrackToLanQueue: (AudioTrack) -> Unit,
    onClearLanCache: () -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val context = LocalContext.current
    val strings = LocalAppStrings.current
    val palette = AppTheme.colors
    val layoutProfile = LocalLayoutProfile.current
    val isLandscape = layoutProfile.isLandscape
    val sectionSpacing = if (isLandscape) 10.dp else 14.dp
    val cardPadding = if (isLandscape) 12.dp else 16.dp
    val maxDialogWidth = if (isLandscape) 440.dp else 640.dp
    val maxSheetWidth = if (isLandscape) 500.dp else 640.dp
    val maxSheetHeight = (layoutProfile.screenHeightDp * 0.78f).coerceIn(280.dp, 520.dp)

    val readableGlow = palette.readableAccent(glowColor)
    val onGlowText = if (calculateWcagContrast(Color.Black, glowColor) >= 4.5f) Color.Black else Color.White
    val dangerBg = if (palette.isLight) Color(0xFFFFEEF3) else Color(0xFF241820)
    val dangerBorder = if (palette.isLight) Color(0xFFF8BBD0) else Color(0xFF4A2532)
    val dangerTint = if (palette.isLight) Color(0xFFD81B60) else Color(0xFFFF6B8B)
    var joinCodeInput by rememberSaveable { mutableStateOf("") }
    var selectedPermissionMode by remember { mutableStateOf(LanPermissionMode.HOST_ONLY) }
    var selectedRoomVisibility by remember { mutableStateOf(LanRoomVisibility.OPEN) }
    var showCreateRoomDialog by remember { mutableStateOf(false) }
    var showCreateQueuePrompt by remember { mutableStateOf(false) }
    var pendingJoinCodeForWarning by remember { mutableStateOf<String?>(null) }
    var pendingJoinRoomForWarning by remember { mutableStateOf<LanDiscoveredPeerOrRoom?>(null) }
    var isEditingInlineName by remember { mutableStateOf(false) }
    var inlineNameDraft by remember(userProfile.displayName) { mutableStateOf(userProfile.displayName) }
    var showQrNfcDialog by remember { mutableStateOf(false) }
    var pendingAvatarCropUri by remember { mutableStateOf<Uri?>(null) }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            pendingAvatarCropUri = uri
        }
    }

    if (showCreateRoomDialog) {
        AlertDialog(
            onDismissRequest = { showCreateRoomDialog = false },
            modifier = Modifier.widthIn(max = maxDialogWidth),
            containerColor = palette.cardElevated,
            titleContentColor = palette.textPrimary,
            textContentColor = palette.textSecondary,
            title = {
                Text(
                    text = strings.lanCreateRoomDialogTitle,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {

                    Text(
                        text = strings.lanPermissionModeLabel,
                        color = palette.textPrimary,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold
                    )
                    PermissionModeOptionRow(
                        title = strings.lanModeHostOnlyTitle,
                        description = strings.lanModeHostOnlyDesc,
                        selected = selectedPermissionMode == LanPermissionMode.HOST_ONLY,
                        glowColor = glowColor,
                        onClick = { selectedPermissionMode = LanPermissionMode.HOST_ONLY },
                        testTag = "lan_mode_host_only_option"
                    )
                    PermissionModeOptionRow(
                        title = strings.lanModeEveryoneTitle,
                        description = strings.lanModeEveryoneDesc,
                        selected = selectedPermissionMode == LanPermissionMode.EVERYONE,
                        glowColor = glowColor,
                        onClick = { selectedPermissionMode = LanPermissionMode.EVERYONE },
                        testTag = "lan_mode_everyone_option"
                    )

                    Text(
                        text = strings.lanRoomVisibilityLabel,
                        color = palette.textPrimary,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold
                    )
                    PermissionModeOptionRow(
                        title = strings.lanRoomVisibilityOpenTitle,
                        description = strings.lanRoomVisibilityOpenDesc,
                        selected = selectedRoomVisibility == LanRoomVisibility.OPEN,
                        glowColor = glowColor,
                        onClick = { selectedRoomVisibility = LanRoomVisibility.OPEN },
                        testTag = "lan_visibility_open_option"
                    )
                    PermissionModeOptionRow(
                        title = strings.lanRoomVisibilityPrivateTitle,
                        description = strings.lanRoomVisibilityPrivateDesc,
                        selected = selectedRoomVisibility == LanRoomVisibility.PRIVATE,
                        glowColor = glowColor,
                        onClick = { selectedRoomVisibility = LanRoomVisibility.PRIVATE },
                        testTag = "lan_visibility_private_option"
                    )
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showCreateRoomDialog = false
                        if (localQueueCount > 0) {
                            showCreateQueuePrompt = true
                        } else {
                            onStartHosting(selectedPermissionMode, false, selectedRoomVisibility)
                        }
                    },
                    modifier = Modifier.testTag("lan_start_hosting_button")
                ) {
                    Text(
                        text = strings.lanCreateRoomButton,
                        color = readableGlow,
                        fontWeight = FontWeight.ExtraBold
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = { showCreateRoomDialog = false }) {
                    Text(
                        text = strings.cancelAction,
                        color = palette.textSecondary,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        )
    }

    if (showCreateQueuePrompt) {
        AlertDialog(
            onDismissRequest = { showCreateQueuePrompt = false },
            modifier = Modifier.widthIn(max = maxDialogWidth),
            containerColor = palette.cardElevated,
            titleContentColor = palette.textPrimary,
            textContentColor = palette.textSecondary,
            title = {
                Text(
                    text = strings.lanAddLocalQueueDialogTitle,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Text(
                    text = strings.lanAddLocalQueueDialogMessage(localQueueCount),
                    fontSize = 14.sp
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showCreateQueuePrompt = false
                        onStartHosting(selectedPermissionMode, true, selectedRoomVisibility)
                    },
                    modifier = Modifier.testTag("lan_include_local_queue_yes")
                ) {
                    Text(
                        text = strings.lanAddLocalQueueYes,
                        color = readableGlow,
                        fontWeight = FontWeight.Bold
                    )
                }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        showCreateQueuePrompt = false
                        onStartHosting(selectedPermissionMode, false, selectedRoomVisibility)
                    },
                    modifier = Modifier.testTag("lan_include_local_queue_no")
                ) {
                    Text(
                        text = strings.lanAddLocalQueueNo,
                        color = palette.textSecondary,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        )
    }

    if (pendingJoinCodeForWarning != null || pendingJoinRoomForWarning != null) {
        val codeToJoin = pendingJoinCodeForWarning
        val peerToJoin = pendingJoinRoomForWarning
        AlertDialog(
            onDismissRequest = {
                pendingJoinCodeForWarning = null
                pendingJoinRoomForWarning = null
            },
            modifier = Modifier.widthIn(max = maxDialogWidth),
            containerColor = palette.cardElevated,
            titleContentColor = palette.textPrimary,
            textContentColor = palette.textSecondary,
            title = {
                Text(
                    text = strings.lanReplaceQueueWarningTitle,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Text(
                    text = strings.lanReplaceQueueWarningMessage,
                    fontSize = 14.sp
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        pendingJoinCodeForWarning = null
                        pendingJoinRoomForWarning = null
                        when {
                            peerToJoin != null -> onJoinDiscoveredRoom(peerToJoin)
                            codeToJoin != null -> onJoinByCode(codeToJoin)
                        }
                    },
                    modifier = Modifier.testTag("lan_confirm_replace_queue_join")
                ) {
                    Text(
                        text = strings.lanReplaceQueueConfirm,
                        color = readableGlow,
                        fontWeight = FontWeight.Bold
                    )
                }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        pendingJoinCodeForWarning = null
                        pendingJoinRoomForWarning = null
                    }
                ) {
                    Text(
                        text = strings.cancelAction,
                        color = palette.textSecondary
                    )
                }
            }
        )
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        sheetMaxWidth = if (isLandscape) 500.dp else BottomSheetDefaults.SheetMaxWidth,
        containerColor = palette.card,
        scrimColor = palette.scrim,
        shape = RoundedCornerShape(topStart = if (isLandscape) 26.dp else 32.dp, topEnd = if (isLandscape) 26.dp else 32.dp)
    ) {
        val sheetScrollState = rememberScrollState()
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .wrapContentWidth(Alignment.CenterHorizontally)
                .widthIn(max = maxSheetWidth)
                .let { if (isLandscape) it.heightIn(max = maxSheetHeight) else it }
                .navigationBarsPadding()
                .imePadding()
                .verticalFadingEdge(sheetScrollState, topEdgeHeight = 16.dp, bottomEdgeHeight = 16.dp)
                .verticalScroll(sheetScrollState)
                .padding(horizontal = if (isLandscape) 16.dp else 20.dp)
                .padding(bottom = if (isLandscape) 14.dp else 20.dp)
        ) {

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(if (isLandscape) 36.dp else 42.dp)
                            .clip(CircleShape)
                            .background(glowColor.copy(alpha = 0.2f))
                            .border(1.dp, glowColor.copy(alpha = 0.5f), CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.WifiTethering,
                            contentDescription = null,
                            tint = readableGlow,
                            modifier = Modifier.size(if (isLandscape) 19.dp else 22.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Column {
                        Text(
                            text = strings.lanSheetTitle,
                            color = palette.textPrimary,
                            fontSize = if (isLandscape) 17.sp else 19.sp,
                            fontWeight = FontWeight.Black
                        )
                        Text(
                            text = strings.lanLocalNetworkSubtitle(sessionState.localIp, sessionState.port),
                            color = palette.textSecondary,
                            fontSize = 11.sp
                        )
                    }
                }

                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier.testTag("lan_sheet_close_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.Close,
                        contentDescription = strings.cancelAction,
                        tint = palette.textSecondary
                    )
                }
            }

            Spacer(modifier = Modifier.height(sectionSpacing))

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(18.dp))
                    .background(palette.cardElevated)
                    .border(1.dp, palette.border, RoundedCornerShape(18.dp))
                    .padding(if (isLandscape) 11.dp else 14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = Icons.Default.Storage,
                        contentDescription = null,
                        tint = readableGlow,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Column {
                        Text(
                            text = strings.lanCacheStatusLine(sessionState.formattedCacheSize, sessionState.formattedFreeSpace),
                            color = palette.textPrimary,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = sessionState.lastCacheCleanupMessage
                                ?: strings.lanAutoCleanupHint,
                            color = palette.textTertiary,
                            fontSize = 11.sp,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                androidx.compose.animation.AnimatedVisibility(
                    visible = sessionState.cacheSizeBytes > 0L,
                    enter = scaleIn(tween(180)) + fadeIn(tween(180)),
                    exit = scaleOut(tween(140)) + fadeOut(tween(140))
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Spacer(modifier = Modifier.width(8.dp))
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(14.dp))
                                .background(dangerBg)
                                .border(1.dp, dangerBorder, RoundedCornerShape(14.dp))
                                .bounceClick(onClick = onClearLanCache)
                                .padding(horizontal = 10.dp, vertical = 6.dp)
                                .testTag("lan_clear_cache_button"),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.DeleteSweep,
                                contentDescription = strings.clearLyricsCache,
                                tint = dangerTint,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(sectionSpacing))

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(18.dp))
                    .background(palette.cardElevated)
                    .border(1.dp, palette.border, RoundedCornerShape(18.dp))
                    .padding(if (isLandscape) 10.dp else 12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .clickable {
                                photoPickerLauncher.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                )
                            }
                            .testTag("lan_profile_avatar_button")
                    ) {
                        UserAvatarBadge(
                            avatarUrl = userProfile.avatarUri,
                            displayName = userProfile.displayName.ifBlank { sessionState.deviceName },
                            size = 42.dp,
                            glowColor = glowColor
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = userProfile.displayName.ifBlank { sessionState.deviceName },
                            color = palette.textPrimary,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (userProfile.deviceId.isNotBlank()) {
                            Row(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .clickable {
                                        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                                        cm?.setPrimaryClip(ClipData.newPlainText("device_id", userProfile.deviceId))
                                        Toast.makeText(context, strings.profileDeviceIdCopiedToast, Toast.LENGTH_SHORT).show()
                                    }
                                    .padding(vertical = 2.dp)
                                    .testTag("lan_profile_copy_device_id"),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text(
                                    text = "${strings.profileDeviceIdLabel}: ${userProfile.deviceId}",
                                    color = readableGlow,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Icon(
                                    imageVector = Icons.Default.ContentCopy,
                                    contentDescription = strings.copyAction,
                                    tint = readableGlow,
                                    modifier = Modifier.size(12.dp)
                                )
                            }
                        }
                    }
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(12.dp))
                            .background(glowColor.copy(alpha = 0.16f))
                            .border(1.dp, glowColor.copy(alpha = 0.45f), RoundedCornerShape(12.dp))
                            .bounceClick { showQrNfcDialog = true }
                            .padding(horizontal = 10.dp, vertical = 7.dp)
                            .testTag("lan_qr_nfc_button"),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = strings.qrNfcQuickConnectButton,
                            color = readableGlow,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    IconButton(
                        onClick = { isEditingInlineName = !isEditingInlineName },
                        modifier = Modifier.testTag("lan_profile_edit_name_toggle")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Edit,
                            contentDescription = strings.profileDisplayNameLabel,
                            tint = palette.textSecondary,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
                AnimatedVisibility(visible = isEditingInlineName) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedTextField(
                            value = inlineNameDraft,
                            onValueChange = { inlineNameDraft = it.take(36) },
                            placeholder = {
                                Text(strings.profileDisplayNamePlaceholder, color = palette.textTertiary, fontSize = 12.sp)
                            },
                            singleLine = true,
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = glowColor,
                                unfocusedBorderColor = palette.border,
                                focusedTextColor = palette.textPrimary,
                                unfocusedTextColor = palette.textPrimary
                            ),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("lan_profile_name_input")
                        )
                        val trimmedName = inlineNameDraft.trim()
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(14.dp))
                                .background(if (trimmedName.isNotEmpty()) glowColor else palette.cardHighlight)
                                .bounceClick(enabled = trimmedName.isNotEmpty()) {
                                    if (trimmedName.isNotEmpty()) {
                                        onUpdateDisplayName(trimmedName)
                                        isEditingInlineName = false
                                    }
                                }
                                .padding(horizontal = 12.dp, vertical = 12.dp)
                                .testTag("lan_profile_name_save"),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.Check,
                                contentDescription = strings.saveAction,
                                tint = if (trimmedName.isNotEmpty()) onGlowText else palette.textTertiary,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(sectionSpacing))

            AnimatedContent(
                targetState = sessionState.isActive,
                transitionSpec = {
                    (fadeIn(tween(240, easing = FastOutSlowInEasing)) +
                        expandVertically(
                            animationSpec = spring(dampingRatio = 0.82f, stiffness = 360f)
                        ))
                        .togetherWith(
                            fadeOut(tween(160)) + shrinkVertically(tween(180))
                        )
                        .using(SizeTransform(clip = false))
                },
                label = "LanSessionActiveContent"
            ) { isActive ->
                Column(modifier = Modifier.fillMaxWidth()) {
                    if (!isActive) {
                val friendPeers = remember(discoveredPeers, friends) {
                    discoveredPeers.filter { peer ->
                        friends.any { f ->
                            f.deviceId.isNotBlank() && f.deviceId.equals(peer.deviceId, ignoreCase = true)
                        }
                    }
                }
                val nearbyRooms = remember(discoveredPeers) {
                    discoveredPeers.filter { it.isHostingRoom }
                }

                if (friendPeers.isNotEmpty()) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(22.dp))
                            .background(palette.cardElevated)
                            .border(1.dp, palette.border, RoundedCornerShape(22.dp))
                            .padding(cardPadding)
                            .testTag("lan_friends_nearby_card")
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Default.Person,
                                contentDescription = null,
                                tint = readableGlow,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = strings.lanFriendsOnlineTitle,
                                color = palette.textPrimary,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            friendPeers.forEach { peer ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(16.dp))
                                        .background(palette.card)
                                        .border(1.dp, glowColor.copy(alpha = 0.35f), RoundedCornerShape(16.dp))
                                        .padding(10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    UserAvatarBadge(
                                        avatarUrl = peer.avatarEndpointUrl,
                                        displayName = peer.displayName,
                                        size = 38.dp,
                                        glowColor = glowColor
                                    )
                                    Column(modifier = Modifier.weight(1f)) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            Text(
                                                text = peer.displayName,
                                                color = palette.textPrimary,
                                                fontSize = 13.sp,
                                                fontWeight = FontWeight.Bold,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                modifier = Modifier.weight(1f, fill = false)
                                            )
                                        }
                                        val detailLine = when {
                                            peer.isHostingRoom && peer.currentTrackTitle.isNotBlank() ->
                                                peer.currentTrackTitle
                                            peer.isHostingRoom ->
                                                "${strings.lanRoomVisibilityOpenTitle} • ${peer.memberCount}"
                                            else -> peer.deviceId
                                        }
                                        Text(
                                            text = detailLine,
                                            color = palette.textSecondary,
                                            fontSize = 11.sp,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    Box(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(12.dp))
                                            .background(glowColor)
                                            .bounceClick {
                                                if (peer.isHostingRoom && localQueueCount > 0 && peer.roomVisibility == LanRoomVisibility.OPEN && peer.roomCode.isNotBlank()) {
                                                    pendingJoinRoomForWarning = peer
                                                } else {
                                                    onListenTogetherWithFriend(peer)
                                                }
                                            }
                                            .padding(horizontal = 12.dp, vertical = 8.dp)
                                            .testTag("lan_friend_listen_${peer.deviceId}")
                                    ) {
                                        Text(
                                            text = strings.lanListenTogetherWithFriendButton,
                                            color = onGlowText,
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                }
                            }
                        }
                    }
                    Spacer(modifier = Modifier.height(sectionSpacing))
                }

                if (nearbyRooms.isNotEmpty()) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(22.dp))
                            .background(palette.cardElevated)
                            .border(1.dp, palette.border, RoundedCornerShape(22.dp))
                            .padding(cardPadding)
                            .testTag("lan_rooms_nearby_card")
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Default.Public,
                                contentDescription = null,
                                tint = readableGlow,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = strings.lanOpenRoomsTitle,
                                color = palette.textPrimary,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            nearbyRooms.forEach { room ->
                                val isPrivate = room.roomVisibility == LanRoomVisibility.PRIVATE
                                val isFriendOrSame = friends.any { f ->
                                    f.deviceId.isNotBlank() && f.deviceId.equals(room.deviceId, ignoreCase = true)
                                }
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(16.dp))
                                        .background(palette.card)
                                        .border(1.dp, palette.border, RoundedCornerShape(16.dp))
                                        .padding(10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    UserAvatarBadge(
                                        avatarUrl = room.avatarEndpointUrl,
                                        displayName = room.displayName,
                                        size = 38.dp,
                                        glowColor = glowColor
                                    )
                                    Column(modifier = Modifier.weight(1f)) {
                                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                            Text(
                                                text = room.displayName,
                                                color = palette.textPrimary,
                                                fontSize = 13.sp,
                                                fontWeight = FontWeight.Bold,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                modifier = Modifier.weight(1f, fill = false)
                                            )
                                            Icon(
                                                imageVector = if (isPrivate) Icons.Default.Lock else Icons.Default.Public,
                                                contentDescription = null,
                                                tint = if (isPrivate) palette.textTertiary else readableGlow,
                                                modifier = Modifier.size(13.dp)
                                            )
                                        }
                                        val trackSub = if (room.currentTrackTitle.isNotBlank()) {
                                            "${room.currentTrackTitle} • ${strings.formatPeersCount(room.memberCount.coerceAtLeast(1))}"
                                        } else {
                                            strings.formatPeersCount(room.memberCount.coerceAtLeast(1))
                                        }
                                        Text(
                                            text = trackSub,
                                            color = palette.textSecondary,
                                            fontSize = 11.sp,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    if (!isPrivate && room.roomCode.isNotBlank()) {
                                        Box(
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(12.dp))
                                                .background(glowColor)
                                                .bounceClick {
                                                    if (localQueueCount > 0) {
                                                        pendingJoinRoomForWarning = room
                                                    } else {
                                                        onJoinDiscoveredRoom(room)
                                                    }
                                                }
                                                .padding(horizontal = 12.dp, vertical = 8.dp)
                                                .testTag("lan_join_open_room_${room.deviceId}")
                                        ) {
                                            Text(
                                                text = strings.lanJoinButton,
                                                color = onGlowText,
                                                fontSize = 11.sp,
                                                fontWeight = FontWeight.Bold
                                            )
                                        }
                                    } else if (isFriendOrSame) {
                                        Box(
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(12.dp))
                                                .background(glowColor)
                                                .bounceClick { onListenTogetherWithFriend(room) }
                                                .padding(horizontal = 12.dp, vertical = 8.dp)
                                                .testTag("lan_join_private_friend_room_${room.deviceId}")
                                        ) {
                                            Text(
                                                text = strings.lanJoinButton,
                                                color = onGlowText,
                                                fontSize = 11.sp,
                                                fontWeight = FontWeight.Bold
                                            )
                                        }
                                    } else {
                                        Row(
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(12.dp))
                                                .background(palette.cardElevated)
                                                .border(1.dp, palette.border, RoundedCornerShape(12.dp))
                                                .padding(horizontal = 10.dp, vertical = 7.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.Lock,
                                                contentDescription = null,
                                                tint = palette.textTertiary,
                                                modifier = Modifier.size(12.dp)
                                            )
                                            Text(
                                                text = strings.lanPrivateRoomEnterCodeHint,
                                                color = palette.textTertiary,
                                                fontSize = 11.sp,
                                                fontWeight = FontWeight.SemiBold
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                    Spacer(modifier = Modifier.height(sectionSpacing))
                }

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(20.dp))
                        .background(glowColor)
                        .bounceClick { showCreateRoomDialog = true }
                        .padding(vertical = if (isLandscape) 12.dp else 15.dp)
                        .testTag("lan_create_room_open_dialog_button"),
                    contentAlignment = Alignment.Center
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Default.Podcasts,
                            contentDescription = null,
                            tint = onGlowText,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = strings.lanCreateRoomButton,
                            color = onGlowText,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.ExtraBold
                        )
                    }
                }

                Spacer(modifier = Modifier.height(sectionSpacing))

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(22.dp))
                        .background(palette.cardElevated)
                        .border(1.dp, palette.border, RoundedCornerShape(22.dp))
                        .padding(cardPadding)
                ) {
                    Text(
                        text = strings.lanJoinByCodeTitle,
                        color = palette.textPrimary,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedTextField(
                            value = joinCodeInput,
                            onValueChange = { raw -> joinCodeInput = if (raw.contains("://")) raw.trim().take(260) else raw.uppercase(java.util.Locale.ROOT).take(24) },
                            placeholder = {
                                Text(
                                    text = strings.lanJoinCodePlaceholder,
                                    color = palette.textTertiary,
                                    fontSize = 13.sp
                                )
                            },
                            singleLine = true,
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = glowColor,
                                unfocusedBorderColor = palette.border,
                                focusedTextColor = palette.textPrimary,
                                unfocusedTextColor = palette.textPrimary
                            ),
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("lan_join_code_input")
                        )

                        val cleanJoinCandidate = joinCodeInput.trim()
                        val canSubmitJoin = cleanJoinCandidate.contains("://") ||
                            cleanJoinCandidate.replace(" ", "").replace("-", "").length >= 4
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(16.dp))
                                .background(if (canSubmitJoin) palette.textPrimary else palette.cardHighlight)
                                .bounceClick(enabled = canSubmitJoin) {
                                    if (canSubmitJoin) {
                                        if (localQueueCount > 0) {
                                            pendingJoinCodeForWarning = cleanJoinCandidate
                                        } else {
                                            onJoinByCode(cleanJoinCandidate)
                                        }
                                    }
                                }
                                .padding(horizontal = 18.dp, vertical = 15.dp)
                                .testTag("lan_join_code_button"),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = strings.lanJoinButton,
                                color = if (canSubmitJoin) palette.background else palette.textTertiary,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.ExtraBold
                            )
                        }
                    }
                }
            } else {

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(22.dp))
                        .background(palette.cardElevated)
                        .border(1.dp, glowColor.copy(alpha = 0.6f), RoundedCornerShape(22.dp))
                        .animateContentSize(
                            animationSpec = spring(dampingRatio = 0.82f, stiffness = 360f)
                        )
                        .padding(cardPadding)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(
                                text = if (sessionState.mode == LanSessionMode.HOSTING) strings.lanHostStatus else strings.lanJoinedStatus,
                                color = palette.textSecondary,
                                fontSize = 12.sp
                            )
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = strings.lanRoomCodeLabel(sessionState.roomCode),
                                    color = readableGlow,
                                    fontSize = if (isLandscape) 20.sp else 22.sp,
                                    fontWeight = FontWeight.Black
                                )
                            }
                            val modeLabel = if (sessionState.permissionMode == LanPermissionMode.EVERYONE) {
                                strings.lanModeEveryoneTitle
                            } else {
                                strings.lanModeHostOnlyTitle
                            }
                            val visibilityLabel = if (sessionState.roomVisibility == LanRoomVisibility.PRIVATE) {
                                strings.lanRoomVisibilityPrivateTitle
                            } else {
                                strings.lanRoomVisibilityOpenTitle
                            }
                            Text(
                                text = "${strings.lanPermissionModeLabel}: $modeLabel • $visibilityLabel",
                                color = palette.textTertiary,
                                fontSize = 11.sp
                            )
                        }

                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(14.dp))
                                .background(dangerBg)
                                .border(1.dp, dangerBorder, RoundedCornerShape(14.dp))
                                .bounceClick(onClick = onStopSession)
                                .padding(horizontal = 14.dp, vertical = 8.dp)
                                .testTag("lan_stop_session_button"),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = strings.lanStopButton,
                                color = dangerTint,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(if (isLandscape) 8.dp else 10.dp))

                    androidx.compose.animation.AnimatedVisibility(
                        visible = sessionState.isWaitingForPeersToLoad || sessionState.isTransferringTrack,
                        enter = expandVertically(
                            animationSpec = spring(dampingRatio = 0.82f, stiffness = 360f)
                        ) + fadeIn(tween(200)),
                        exit = shrinkVertically(tween(180)) + fadeOut(tween(160))
                    ) {
                        Column(modifier = Modifier.fillMaxWidth()) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(glowColor.copy(alpha = 0.14f))
                                    .border(1.dp, glowColor.copy(alpha = 0.4f), RoundedCornerShape(12.dp))
                                    .padding(horizontal = 10.dp, vertical = 6.dp)
                                    .testTag("lan_waiting_peers_track_load_banner"),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = strings.lanWaitingForPeersTrackLoad,
                                    color = readableGlow,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                            Spacer(modifier = Modifier.height(8.dp))
                        }
                    }

                    val activeTrackId = sessionState.sharedQueueEntries
                        .getOrNull(sessionState.currentIndex)?.track?.id
                        ?: sessionState.sharedQueueTrackIds.getOrNull(sessionState.currentIndex)

                    sessionState.members.forEach { member ->
                        val isMemberAdmin = member.isHost || sessionState.permissionMode == LanPermissionMode.EVERYONE
                        val hasActiveTrackInQueue = activeTrackId != null && activeTrackId != 0L
                        val isPeerReady = if (hasActiveTrackInQueue) {
                            sessionState.trackReadyStates[activeTrackId]?.get(member.ipAddress)
                                ?.let { it.isValid && it.isReady }
                                ?: member.isBufferReady
                        } else {
                            true
                        }
                        val isSelfMember = member.ipAddress == sessionState.localIp ||
                            (userProfile.deviceId.isNotBlank() && member.deviceId.equals(userProfile.deviceId, ignoreCase = true))
                        val isAlreadyFriend = friends.any { f ->
                            member.deviceId.isNotBlank() && f.deviceId.equals(member.deviceId, ignoreCase = true)
                        }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.weight(1f)
                            ) {
                                UserAvatarBadge(
                                    avatarUrl = if (isSelfMember) userProfile.avatarUri else member.avatarUrl,
                                    displayName = member.name,
                                    size = 28.dp,
                                    glowColor = glowColor
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = member.name,
                                    color = palette.textPrimary,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f, fill = false)
                                )
                                if (isMemberAdmin) {
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Row(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(8.dp))
                                            .background(glowColor.copy(alpha = 0.18f))
                                            .border(1.dp, glowColor.copy(alpha = 0.45f), RoundedCornerShape(8.dp))
                                            .padding(horizontal = 6.dp, vertical = 2.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.AdminPanelSettings,
                                            contentDescription = strings.lanAdminBadge,
                                            tint = readableGlow,
                                            modifier = Modifier.size(12.dp)
                                        )
                                        Spacer(modifier = Modifier.width(3.dp))
                                        Text(
                                            text = strings.lanAdminBadge,
                                            color = readableGlow,
                                            fontSize = 10.sp,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                }
                            }
                            Spacer(modifier = Modifier.width(8.dp))
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                if (!isSelfMember) {
                                    if (isAlreadyFriend) {
                                        Text(
                                            text = strings.friendsAlreadyAddedBadge,
                                            color = readableGlow,
                                            fontSize = 10.sp,
                                            fontWeight = FontWeight.Bold
                                        )
                                    } else {
                                        Box(
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(10.dp))
                                                .background(glowColor.copy(alpha = 0.16f))
                                                .border(1.dp, glowColor.copy(alpha = 0.45f), RoundedCornerShape(10.dp))
                                                .bounceClick { onAddFriendFromMember(member) }
                                                .padding(horizontal = 8.dp, vertical = 4.dp)
                                                .testTag("lan_add_friend_member_${member.ipAddress}")
                                        ) {
                                            Row(verticalAlignment = Alignment.CenterVertically) {
                                                Icon(
                                                    imageVector = Icons.Default.PersonAdd,
                                                    contentDescription = strings.friendsAddActionShort,
                                                    tint = readableGlow,
                                                    modifier = Modifier.size(12.dp)
                                                )
                                                Spacer(modifier = Modifier.width(3.dp))
                                                Text(
                                                    text = strings.friendsAddActionShort,
                                                    color = readableGlow,
                                                    fontSize = 10.sp,
                                                    fontWeight = FontWeight.Bold
                                                )
                                            }
                                        }
                                    }
                                }
                                Text(
                                    text = member.ipAddress,
                                    color = palette.textTertiary,
                                    fontSize = 11.sp
                                )
                                if (hasActiveTrackInQueue) {
                                    AnimatedContent(
                                        targetState = isPeerReady,
                                        transitionSpec = {
                                            (scaleIn(tween(180)) + fadeIn(tween(180)))
                                                .togetherWith(scaleOut(tween(140)) + fadeOut(tween(140)))
                                        },
                                        label = "LanMemberReadyIndicator"
                                    ) { ready ->
                                        if (ready) {
                                            Icon(
                                                imageVector = Icons.Default.CheckCircle,
                                                contentDescription = null,
                                                tint = readableGlow,
                                                modifier = Modifier.size(14.dp)
                                            )
                                        } else {
                                            CircularProgressIndicator(
                                                modifier = Modifier.size(12.dp),
                                                strokeWidth = 1.8.dp,
                                                color = readableGlow
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))
                    val copyToClip: (String, String) -> Unit = { label, value ->
                        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                        cm?.setPrimaryClip(ClipData.newPlainText(label, value))
                        Toast.makeText(context, strings.lanCopiedToast, Toast.LENGTH_SHORT).show()
                    }
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(palette.card)
                                .border(1.dp, palette.border, RoundedCornerShape(12.dp))
                                .clickable { copyToClip("LAN Code", sessionState.roomCode) }
                                .padding(horizontal = 12.dp, vertical = 8.dp)
                                .testTag("lan_copy_lan_code_row"),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = strings.lanCodeRowLabel,
                                color = palette.textSecondary,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text(
                                    text = sessionState.roomCode,
                                    color = readableGlow,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.ExtraBold
                                )
                                Icon(
                                    imageVector = Icons.Default.ContentCopy,
                                    contentDescription = null,
                                    tint = palette.textTertiary,
                                    modifier = Modifier.size(14.dp)
                                )
                            }
                        }

                    }
                }

                Spacer(modifier = Modifier.height(sectionSpacing))

                Text(
                    text = strings.lanAddTrackHint,
                    color = palette.textSecondary,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold
                )

                Spacer(modifier = Modifier.height(6.dp))

                val tracksListState = rememberLazyListState()
                val itemFadeInSpec = remember { tween<Float>(durationMillis = 220) }
                val itemPlacementSpec = remember {
                    spring<IntOffset>(
                        dampingRatio = 0.85f,
                        stiffness = Spring.StiffnessMediumLow
                    )
                }
                val itemFadeOutSpec = remember { tween<Float>(durationMillis = 160) }
                LazyColumn(
                    state = tracksListState,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = if (isLandscape) 168.dp else 240.dp)
                        .verticalFadingEdge(tracksListState, topEdgeHeight = 14.dp, bottomEdgeHeight = 14.dp),
                    contentPadding = PaddingValues(vertical = 4.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(allTracks, key = { it.id }) { track ->
                        val isShared = sessionState.sharedQueueTrackIds.contains(track.id)
                        val rowBorderColor by animateColorAsState(
                            targetValue = if (isShared) glowColor.copy(alpha = 0.5f) else palette.border,
                            animationSpec = tween(200),
                            label = "LanTrackRowBorder"
                        )
                        val iconTint by animateColorAsState(
                            targetValue = if (isShared) readableGlow else palette.textSecondary,
                            animationSpec = tween(200),
                            label = "LanTrackRowIconTint"
                        )
                        val badgeBg by animateColorAsState(
                            targetValue = if (isShared) glowColor.copy(alpha = 0.2f) else palette.cardHighlight,
                            animationSpec = tween(200),
                            label = "LanTrackBadgeBg"
                        )
                        val badgeContentColor by animateColorAsState(
                            targetValue = if (isShared) readableGlow else palette.textPrimary,
                            animationSpec = tween(200),
                            label = "LanTrackBadgeContentColor"
                        )
                        Row(
                            modifier = Modifier
                                .animateItem(
                                    fadeInSpec = itemFadeInSpec,
                                    placementSpec = itemPlacementSpec,
                                    fadeOutSpec = itemFadeOutSpec
                                )
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(16.dp))
                                .background(palette.card)
                                .border(
                                    width = 1.dp,
                                    color = rowBorderColor,
                                    shape = RoundedCornerShape(16.dp)
                                )
                                .bounceClick { onAddTrackToLanQueue(track) }
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.MusicNote,
                                    contentDescription = null,
                                    tint = iconTint,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(10.dp))
                                Column {
                                    Text(
                                        text = track.displayTitle,
                                        color = palette.textPrimary,
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = track.displayArtist,
                                        color = palette.textSecondary,
                                        fontSize = 11.sp,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }

                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(badgeBg)
                                    .padding(horizontal = 10.dp, vertical = 5.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(
                                        imageVector = Icons.Default.Add,
                                        contentDescription = null,
                                        tint = badgeContentColor,
                                        modifier = Modifier.size(14.dp)
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(
                                        text = if (isShared) strings.lanInCacheBadge else strings.lanShareBadge,
                                        color = badgeContentColor,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }
                    }
                }
            }
                }
            }
        }
    }

    pendingAvatarCropUri?.let { cropUri ->
        AvatarCropDialog(
            sourceUri = cropUri,
            glowColor = glowColor,
            onConfirmCrop = { croppedBitmap ->
                onAvatarBitmapCropped(croppedBitmap)
                pendingAvatarCropUri = null
            },
            onDismiss = { pendingAvatarCropUri = null }
        )
    }

    if (showQrNfcDialog) {
        val isHostingOrJoined = sessionState.isActive && sessionState.roomCode.isNotBlank()
        val uri = if (isHostingOrJoined) {
            QuickConnectUriCodec.buildLanRoomUri(
                roomCode = sessionState.roomCode,
                hostName = userProfile.displayName.ifBlank { sessionState.deviceName },
                hostIp = sessionState.localIp.ifBlank { QuickConnectUriCodec.resolveLocalLanIpv4() },
                port = sessionState.port
            )
        } else {
            QuickConnectUriCodec.buildFriendUri(
                deviceId = userProfile.deviceId,
                displayName = userProfile.displayName.ifBlank { sessionState.deviceName },
                localIp = sessionState.localIp.ifBlank { QuickConnectUriCodec.resolveLocalLanIpv4() },
                port = sessionState.port
            )
        }
        QuickConnectQrNfcDialog(
            title = if (isHostingOrJoined) strings.qrNfcDialogTitleRoom else strings.qrNfcDialogTitleFriend,
            displayCode = if (isHostingOrJoined) sessionState.roomCode else userProfile.deviceId,
            connectionUri = uri,
            fallbackMode = if (isHostingOrJoined) QuickConnectMode.LAN_ROOM else QuickConnectMode.FRIEND,
            glowColor = glowColor,
            onPayloadScanned = { payload ->
                when (payload.mode) {
                    QuickConnectMode.FRIEND -> {
                        if (payload.deviceOrReceiverId.isNotBlank()) {
                            onAddFriendByIdentifier(payload.deviceOrReceiverId, payload.displayName)
                        }
                        if (payload.code.isNotBlank()) {
                            onJoinByCode(payload.code)
                        }
                    }
                    QuickConnectMode.LAN_ROOM -> {
                        val codeToJoin = payload.code.ifBlank { payload.rawUri }
                        if (codeToJoin.isNotBlank()) {
                            onJoinByCode(codeToJoin)
                        }
                    }
                    QuickConnectMode.CAST -> {
                        onQuickConnectPayload(payload)
                    }
                }
            },
            onDismiss = { showQrNfcDialog = false },
            onDialogOpened = onEnsureQuickConnectServerActive
        )
    }
}

@Composable
private fun PermissionModeOptionRow(
    title: String,
    description: String,
    selected: Boolean,
    glowColor: Color,
    onClick: () -> Unit,
    testTag: String
) {
    val palette = AppTheme.colors
    val rowBg by animateColorAsState(
        targetValue = if (selected) glowColor.copy(alpha = 0.16f) else palette.cardElevated,
        animationSpec = tween(200),
        label = "LanPermissionRowBg"
    )
    val rowBorder by animateColorAsState(
        targetValue = if (selected) glowColor.copy(alpha = 0.7f) else palette.border,
        animationSpec = tween(200),
        label = "LanPermissionRowBorder"
    )
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(rowBg)
            .border(
                width = 1.dp,
                color = rowBorder,
                shape = RoundedCornerShape(14.dp)
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 8.dp)
            .testTag(testTag),
        verticalAlignment = Alignment.CenterVertically
    ) {
        RadioButton(
            selected = selected,
            onClick = onClick,
            colors = RadioButtonDefaults.colors(
                selectedColor = glowColor,
                unselectedColor = palette.textTertiary
            ),
            modifier = Modifier.size(20.dp)
        )
        Spacer(modifier = Modifier.width(10.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                color = palette.textPrimary,
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = description,
                color = palette.textSecondary,
                fontSize = 11.sp
            )
        }
    }
}

@Composable
fun UserAvatarBadge(
    avatarUrl: String?,
    displayName: String,
    size: Dp,
    glowColor: Color,
    modifier: Modifier = Modifier
) {
    val palette = AppTheme.colors
    val context = LocalContext.current
    val initialChar = remember(displayName) {
        displayName.trim().firstOrNull()?.uppercaseChar()?.toString() ?: "D"
    }
    Box(
        modifier = modifier
            .size(size)
            .clip(CircleShape)
            .background(glowColor.copy(alpha = 0.22f))
            .border(1.dp, glowColor.copy(alpha = 0.55f), CircleShape),
        contentAlignment = Alignment.Center
    ) {
        if (!avatarUrl.isNullOrBlank()) {
            val imageRequest = remember(context, avatarUrl) {
                ImageRequest.Builder(context)
                    .data(avatarUrl)
                    .crossfade(true)
                    .build()
            }
            AsyncImage(
                model = imageRequest,
                contentDescription = displayName,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .size(size)
                    .clip(CircleShape)
            )
        } else {
            Text(
                text = initialChar,
                color = palette.textPrimary,
                fontSize = (size.value * 0.42f).sp,
                fontWeight = FontWeight.Black
            )
        }
    }
}
