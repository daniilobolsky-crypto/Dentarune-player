package com.dentarune.player.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Cast
import androidx.compose.material.icons.filled.CastConnected
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Computer
import androidx.compose.material.icons.filled.Group
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Tv
import androidx.compose.material.icons.filled.VolumeOff
import androidx.compose.material.icons.filled.WifiTethering
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.dentarune.player.data.model.UserProfile
import com.dentarune.player.lan.CastReceiverDevice
import com.dentarune.player.lan.CastSessionState
import com.dentarune.player.ui.i18n.LocalAppStrings
import com.dentarune.player.ui.theme.AppTheme
import com.dentarune.player.ui.theme.calculateWcagContrast

@Composable
fun LanOrCastModeChooserDialog(
    isCastActive: Boolean,
    isLanActive: Boolean,
    glowColor: Color,
    onSelectCast: () -> Unit,
    onSelectListenTogether: () -> Unit,
    onDismiss: () -> Unit
) {
    val strings = LocalAppStrings.current
    val palette = AppTheme.colors
    val readableGlow = palette.readableAccent(glowColor)
    val activeGreen = Color(0xFF10B981)

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .widthIn(max = 540.dp)
                .clip(RoundedCornerShape(28.dp))
                .background(palette.card)
                .border(1.dp, palette.border, RoundedCornerShape(28.dp))
                .padding(20.dp)
                .testTag("lan_or_cast_chooser_dialog")
        ) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = strings.networkModesDialogTitle,
                            color = palette.textPrimary,
                            fontSize = 19.sp,
                            fontWeight = FontWeight.ExtraBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = strings.networkModesDialogSubtitle,
                            color = palette.textSecondary,
                            fontSize = 12.sp,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier
                            .size(34.dp)
                            .clip(CircleShape)
                            .background(palette.cardElevated)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = strings.closeAction,
                            tint = palette.textSecondary,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.Top
                ) {

                    val castBorderColor by animateColorAsState(
                        targetValue = if (isCastActive) activeGreen else readableGlow.copy(alpha = 0.45f),
                        animationSpec = tween(220),
                        label = "ChooserCastBorder"
                    )
                    val castCardBg = if (isCastActive) {
                        activeGreen.copy(alpha = if (palette.isLight) 0.12f else 0.16f)
                    } else {
                        palette.cardElevated
                    }
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(22.dp))
                            .background(castCardBg)
                            .border(1.5.dp, castBorderColor, RoundedCornerShape(22.dp))
                            .bounceClick(onClick = onSelectCast)
                            .padding(16.dp)
                            .testTag("chooser_cast_mode_card"),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(44.dp)
                                    .clip(CircleShape)
                                    .background(readableGlow.copy(alpha = 0.16f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = if (isCastActive) Icons.Default.CastConnected else Icons.Default.Cast,
                                    contentDescription = strings.castModeTitle,
                                    tint = if (isCastActive) activeGreen else readableGlow,
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                            if (isCastActive) {
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(activeGreen.copy(alpha = 0.22f))
                                        .padding(horizontal = 8.dp, vertical = 4.dp)
                                        .testTag("chooser_cast_active_badge")
                                ) {
                                    Text(
                                        text = strings.modeActiveBadge,
                                        color = activeGreen,
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }

                        Text(
                            text = strings.castModeTitle,
                            color = palette.textPrimary,
                            fontSize = 16.sp,
                            fontWeight = FontWeight.ExtraBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = strings.castModeSubtitle,
                            color = palette.textSecondary,
                            fontSize = 12.sp,
                            lineHeight = 16.sp,
                            minLines = 3,
                            maxLines = 4,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    val lanBorderColor by animateColorAsState(
                        targetValue = if (isLanActive) activeGreen else palette.accentViolet.copy(alpha = 0.45f),
                        animationSpec = tween(220),
                        label = "ChooserLanBorder"
                    )
                    val lanCardBg = if (isLanActive) {
                        activeGreen.copy(alpha = if (palette.isLight) 0.12f else 0.16f)
                    } else {
                        palette.cardElevated
                    }
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(22.dp))
                            .background(lanCardBg)
                            .border(1.5.dp, lanBorderColor, RoundedCornerShape(22.dp))
                            .bounceClick(onClick = onSelectListenTogether)
                            .padding(16.dp)
                            .testTag("chooser_listen_together_mode_card"),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(44.dp)
                                    .clip(CircleShape)
                                    .background(palette.accentViolet.copy(alpha = 0.16f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = if (isLanActive) Icons.Default.WifiTethering else Icons.Default.Group,
                                    contentDescription = strings.listenTogetherModeTitle,
                                    tint = if (isLanActive) activeGreen else palette.accentViolet,
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                            if (isLanActive) {
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(activeGreen.copy(alpha = 0.22f))
                                        .padding(horizontal = 8.dp, vertical = 4.dp)
                                        .testTag("chooser_lan_active_badge")
                                ) {
                                    Text(
                                        text = strings.modeActiveBadge,
                                        color = activeGreen,
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }

                        Text(
                            text = strings.listenTogetherModeTitle,
                            color = palette.textPrimary,
                            fontSize = 16.sp,
                            fontWeight = FontWeight.ExtraBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = strings.listenTogetherModeSubtitle,
                            color = palette.textSecondary,
                            fontSize = 12.sp,
                            lineHeight = 16.sp,
                            minLines = 3,
                            maxLines = 4,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LanCastSheet(
    castSessionState: CastSessionState,
    discoveredReceivers: List<CastReceiverDevice>,
    userProfile: UserProfile,
    glowColor: Color,
    canOneClickCast: (CastReceiverDevice) -> Boolean,
    onRefreshReceivers: () -> Unit,
    onConnectOneClick: (CastReceiverDevice) -> Unit,
    onConnectByCode: (String) -> Unit,
    onQuickConnectPayload: (QuickConnectPayload) -> Unit = {},
    onEnsureQuickConnectServerActive: () -> Unit = {},
    onChangeCastVolume: (Float) -> Unit,
    onStopCasting: () -> Unit,
    onDismiss: () -> Unit
) {
    val strings = LocalAppStrings.current
    val palette = AppTheme.colors
    val focusManager = LocalFocusManager.current
    val readableGlow = palette.readableAccent(glowColor)
    val onGlowText = if (calculateWcagContrast(Color.Black, glowColor) >= 4.5f) Color.Black else Color.White
    val activeGreen = Color(0xFF10B981)
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    var codeInput by remember { mutableStateOf("") }
    var showQrNfcDialog by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        onRefreshReceivers()
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = palette.card,
        contentColor = palette.textPrimary,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .navigationBarsPadding()
                .padding(horizontal = 20.dp, vertical = 8.dp)
                .testTag("lan_cast_sheet"),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(CircleShape)
                            .background(readableGlow.copy(alpha = 0.16f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = if (castSessionState.isActive) Icons.Default.CastConnected else Icons.Default.Cast,
                            contentDescription = strings.castSheetTitle,
                            tint = if (castSessionState.isActive) activeGreen else readableGlow,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Column {
                        Text(
                            text = strings.castSheetTitle,
                            color = palette.textPrimary,
                            fontSize = 20.sp,
                            fontWeight = FontWeight.ExtraBold
                        )
                        Text(
                            text = strings.castSheetSubtitle,
                            color = palette.textSecondary,
                            fontSize = 12.sp
                        )
                    }
                }

                IconButton(
                    onClick = onRefreshReceivers,
                    modifier = Modifier
                        .size(38.dp)
                        .clip(CircleShape)
                        .background(palette.cardElevated)
                        .testTag("cast_refresh_receivers_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.Refresh,
                        contentDescription = strings.castRefreshDiscoveryButton,
                        tint = readableGlow,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }

            if (castSessionState.isActive && castSessionState.connectedReceiver != null) {
                val receiver = castSessionState.connectedReceiver
                val platformLabel = when (receiver.platform.uppercase(java.util.Locale.ROOT)) {
                    "ANDROID_TV" -> strings.castPlatformAndroidTv
                    "WINDOWS_PC" -> strings.castPlatformWindowsPc
                    else -> strings.castPlatformLinuxPc
                }
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(22.dp))
                        .background(
                            Brush.verticalGradient(
                                listOf(
                                    activeGreen.copy(alpha = if (palette.isLight) 0.14f else 0.20f),
                                    palette.cardElevated
                                )
                            )
                        )
                        .border(1.5.dp, activeGreen, RoundedCornerShape(22.dp))
                        .padding(16.dp)
                        .testTag("cast_active_session_card"),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.VolumeOff,
                            contentDescription = null,
                            tint = activeGreen,
                            modifier = Modifier.size(20.dp)
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = strings.castActiveBannerTitle,
                                color = activeGreen,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = strings.castConnectedToLabel(receiver.receiverName, platformLabel),
                                color = palette.textPrimary,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.ExtraBold
                            )
                        }
                    }

                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.VolumeUp,
                                    contentDescription = strings.castVolumeLabel,
                                    tint = palette.textSecondary,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = strings.castVolumeLabel,
                                    color = palette.textSecondary,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                            Text(
                                text = "${(castSessionState.castVolume * 100).toInt()}%",
                                color = palette.textPrimary,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        Slider(
                            value = castSessionState.castVolume,
                            onValueChange = onChangeCastVolume,
                            valueRange = 0f..1f,
                            colors = SliderDefaults.colors(
                                thumbColor = activeGreen,
                                activeTrackColor = activeGreen,
                                inactiveTrackColor = palette.border
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("cast_volume_slider")
                        )
                    }

                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .background(Color(0xFFEF4444).copy(alpha = 0.16f))
                            .border(1.dp, Color(0xFFEF4444).copy(alpha = 0.5f), RoundedCornerShape(16.dp))
                            .bounceClick(onClick = onStopCasting)
                            .padding(vertical = 12.dp)
                            .testTag("cast_stop_button"),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = strings.castDisconnectButton,
                            color = if (palette.isLight) Color(0xFFD81B60) else Color(0xFFFF6B8B),
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(22.dp))
                    .background(palette.card)
                    .border(1.dp, palette.border, RoundedCornerShape(22.dp))
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = strings.castDiscoveredReceiversTitle,
                    color = palette.textPrimary,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold
                )

                if (discoveredReceivers.isEmpty()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        CircularProgressIndicator(
                            color = readableGlow,
                            strokeWidth = 2.dp,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = strings.castSearchingReceiversHint,
                            color = palette.textSecondary,
                            fontSize = 12.sp
                        )
                    }
                } else {
                    discoveredReceivers.forEach { receiver ->
                        val isOneClickEligible = canOneClickCast(receiver)
                        val isConnected = castSessionState.isActive &&
                            castSessionState.connectedReceiver?.receiverId == receiver.receiverId
                        val platformLabel = when (receiver.platform.uppercase(java.util.Locale.ROOT)) {
                            "ANDROID_TV" -> strings.castPlatformAndroidTv
                            "WINDOWS_PC" -> strings.castPlatformWindowsPc
                            else -> strings.castPlatformLinuxPc
                        }
                        val platformIcon = if (receiver.platform.uppercase(java.util.Locale.ROOT) == "ANDROID_TV") {
                            Icons.Default.Tv
                        } else {
                            Icons.Default.Computer
                        }

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(16.dp))
                                .background(palette.cardElevated)
                                .border(
                                    width = 1.dp,
                                    color = if (isConnected) activeGreen else palette.border,
                                    shape = RoundedCornerShape(16.dp)
                                )
                                .padding(12.dp)
                                .testTag("cast_receiver_item_${receiver.receiverId}"),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(40.dp)
                                        .clip(CircleShape)
                                        .background(readableGlow.copy(alpha = 0.14f)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = platformIcon,
                                        contentDescription = platformLabel,
                                        tint = readableGlow,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                                Column {
                                    Text(
                                        text = receiver.receiverName,
                                        color = palette.textPrimary,
                                        fontSize = 14.sp,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "$platformLabel • ${receiver.ipAddress}:${receiver.httpPort}",
                                        color = palette.textSecondary,
                                        fontSize = 11.sp,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    if (isOneClickEligible) {
                                        Text(
                                            text = strings.castTrustedOrGoogleBadge,
                                            color = activeGreen,
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                    }
                                }
                            }

                            Spacer(modifier = Modifier.width(8.dp))

                            if (isConnected) {
                                Icon(
                                    imageVector = Icons.Default.CheckCircle,
                                    contentDescription = strings.modeActiveBadge,
                                    tint = activeGreen,
                                    modifier = Modifier.size(24.dp)
                                )
                            } else if (isOneClickEligible) {
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(14.dp))
                                        .background(glowColor)
                                        .bounceClick(onClick = { onConnectOneClick(receiver) })
                                        .padding(horizontal = 14.dp, vertical = 8.dp)
                                        .testTag("cast_one_click_button_${receiver.receiverId}"),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = strings.castOneClickButton,
                                        color = onGlowText,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            } else {
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(14.dp))
                                        .background(palette.card)
                                        .border(1.dp, readableGlow, RoundedCornerShape(14.dp))
                                        .clickable {
                                            codeInput = "${receiver.ipAddress}:"
                                        }
                                        .padding(horizontal = 12.dp, vertical = 8.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = strings.castConnectByCodeButton,
                                        color = readableGlow,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }
                    }
                }
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(22.dp))
                    .background(palette.card)
                    .border(1.dp, palette.border, RoundedCornerShape(22.dp))
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = strings.castCodeInputSectionTitle,
                    color = palette.textPrimary,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold
                )

                OutlinedTextField(
                    value = codeInput,
                    onValueChange = { codeInput = it },
                    placeholder = {
                        Text(
                            text = strings.castCodeInputPlaceholder,
                            color = palette.textTertiary,
                            fontSize = 13.sp
                        )
                    },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                    keyboardActions = KeyboardActions(
                        onDone = {
                            focusManager.clearFocus()
                            if (codeInput.trim().length >= 4 && !castSessionState.isConnecting) {
                                onConnectByCode(codeInput.trim())
                            }
                        }
                    ),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = readableGlow,
                        unfocusedBorderColor = palette.border,
                        focusedTextColor = palette.textPrimary,
                        unfocusedTextColor = palette.textPrimary,
                        cursorColor = readableGlow
                    ),
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("cast_code_input")
                )

                val canSubmitCode = codeInput.trim().length >= 4 && !castSessionState.isConnecting
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(if (canSubmitCode) glowColor else palette.cardElevated)
                        .border(
                            width = 1.dp,
                            color = if (canSubmitCode) glowColor else palette.border,
                            shape = RoundedCornerShape(16.dp)
                        )
                        .bounceClick(
                            enabled = canSubmitCode,
                            onClick = {
                                focusManager.clearFocus()
                                onConnectByCode(codeInput.trim())
                            }
                        )
                        .padding(vertical = 12.dp)
                        .testTag("cast_connect_by_code_button"),
                    contentAlignment = Alignment.Center
                ) {
                    if (castSessionState.isConnecting) {
                        CircularProgressIndicator(
                            color = readableGlow,
                            strokeWidth = 2.dp,
                            modifier = Modifier.size(18.dp)
                        )
                    } else {
                        Text(
                            text = strings.castConnectByCodeButton,
                            color = if (canSubmitCode) onGlowText else palette.textTertiary,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(palette.cardElevated)
                        .border(1.dp, readableGlow.copy(alpha = 0.55f), RoundedCornerShape(16.dp))
                        .bounceClick(onClick = { showQrNfcDialog = true })
                        .padding(vertical = 11.dp)
                        .testTag("cast_qr_nfc_button"),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "${strings.qrNfcQuickConnectButton} • ${strings.qrNfcScanOrPasteButton}",
                        color = readableGlow,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))
        }
    }

    if (showQrNfcDialog) {
        val activeReceiver = castSessionState.connectedReceiver ?: discoveredReceivers.firstOrNull()
        val castUri = QuickConnectUriCodec.buildCastUri(
            receiverId = activeReceiver?.receiverId ?: userProfile.deviceId,
            receiverName = activeReceiver?.receiverName ?: userProfile.displayName,
            receiverIp = activeReceiver?.ipAddress ?: QuickConnectUriCodec.resolveLocalLanIpv4(),
            port = activeReceiver?.httpPort ?: 43993,
            pairCode = codeInput.trim()
        )
        QuickConnectQrNfcDialog(
            title = strings.qrNfcDialogTitleCast,
            displayCode = codeInput.trim().ifBlank { activeReceiver?.ipAddress ?: userProfile.deviceId },
            connectionUri = castUri,
            fallbackMode = QuickConnectMode.CAST,
            glowColor = glowColor,
            onPayloadScanned = { payload ->
                if (payload.mode == QuickConnectMode.CAST) {
                    val target = when {
                        payload.ipAddress.isNotBlank() && payload.code.isNotBlank() ->
                            "${payload.ipAddress}:${payload.port.takeIf { it > 0 } ?: 43993}:${payload.code}"
                        payload.code.isNotBlank() -> payload.code
                        else -> payload.rawUri
                    }
                    if (target.isNotBlank()) {
                        codeInput = target
                        onConnectByCode(target)
                    }
                } else {
                    onQuickConnectPayload(payload)
                }
            },
            onDismiss = { showQrNfcDialog = false },
            onDialogOpened = onEnsureQuickConnectServerActive
        )
    }
}
