package com.dentarune.player.ui.components

import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.dentarune.player.ui.theme.AppTheme
import com.dentarune.player.ui.theme.calculateWcagContrast

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SleepTimerSheet(
    activeRemainingSec: Int?,
    glowColor: Color,
    onSetTimerMinutes: (Int?) -> Unit,
    onDismiss: () -> Unit
) {
    val strings = com.dentarune.player.ui.i18n.LocalAppStrings.current
    val palette = AppTheme.colors
    val readableGlow = palette.readableAccent(glowColor, forText = true)
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var showCustomInput by remember { mutableStateOf(false) }
    var customMinutesText by remember {
        mutableStateOf(
            if (activeRemainingSec != null && activeRemainingSec > 0) {
                ((activeRemainingSec + 59) / 60).coerceIn(1, 720).toString()
            } else {
                "25"
            }
        )
    }

    val cardShape = RoundedCornerShape(topStart = 32.dp, topEnd = 32.dp)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = palette.card.copy(alpha = 1f),
        tonalElevation = 0.dp,
        scrimColor = Color.Black.copy(alpha = 0.55f),
        shape = cardShape,
        dragHandle = {
            Box(
                modifier = Modifier
                    .padding(top = 12.dp, bottom = 6.dp)
                    .size(width = 36.dp, height = 4.dp)
                    .clip(CircleShape)
                    .background(palette.textTertiary.copy(alpha = 0.45f))
            )
        },
        modifier = Modifier.widthIn(max = 640.dp)
    ) {
        val sheetScrollState = rememberScrollState()
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .wrapContentWidth(Alignment.CenterHorizontally)
                .widthIn(max = 640.dp)
                .imePadding()
                .navigationBarsPadding()
                .verticalFadingEdge(sheetScrollState, topEdgeHeight = 0.dp, bottomEdgeHeight = 16.dp)
                .verticalScroll(sheetScrollState)
                .padding(horizontal = 24.dp, vertical = 8.dp)
                .testTag("sleep_timer_sheet")
        ) {

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Default.Timer,
                        contentDescription = null,
                        tint = readableGlow,
                        modifier = Modifier.size(24.dp)
                    )
                    Spacer(modifier = Modifier.size(10.dp))
                    Text(
                        text = strings.sleepTimerLabel,
                        color = palette.textPrimary,
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
                IconButton(onClick = onDismiss) {
                    Icon(
                        imageVector = Icons.Default.Close,
                        contentDescription = strings.closeAction,
                        tint = palette.textSecondary
                    )
                }
            }

            Spacer(modifier = Modifier.height(6.dp))

            if (activeRemainingSec != null && activeRemainingSec > 0) {
                val mins = activeRemainingSec / 60
                val secs = activeRemainingSec % 60
                Text(
                    text = strings.sleepTimerRemaining("%02d:%02d".format(java.util.Locale.ROOT, mins, secs)),
                    color = readableGlow,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold
                )
            } else {
                Text(
                    text = strings.sleepTimerSubtitle,
                    color = palette.textTertiary,
                    fontSize = 13.sp
                )
            }

            Spacer(modifier = Modifier.height(16.dp))

            val options = listOf(
                15 to strings.formatMinutes(15),
                30 to strings.formatMinutes(30),
                45 to strings.formatMinutes(45),
                60 to strings.formatMinutes(60),
                90 to strings.formatMinutes(90)
            )

            options.forEach { (minutes, label) ->
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 4.dp)
                        .clip(RoundedCornerShape(20.dp))
                        .background(palette.cardElevated)
                        .border(1.dp, palette.border.copy(alpha = 0.7f), RoundedCornerShape(20.dp))
                        .clickable {
                            onSetTimerMinutes(minutes)
                            onDismiss()
                        }
                        .padding(horizontal = 18.dp, vertical = 14.dp)
                        .testTag("sleep_timer_$minutes"),
                    contentAlignment = Alignment.CenterStart
                ) {
                    Text(
                        text = label,
                        color = palette.textPrimary,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Medium
                    )
                }
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 4.dp)
                    .clip(RoundedCornerShape(20.dp))
                    .background(if (showCustomInput) readableGlow.copy(alpha = 0.16f) else palette.cardElevated)
                    .border(
                        1.dp,
                        if (showCustomInput) readableGlow else palette.border.copy(alpha = 0.7f),
                        RoundedCornerShape(20.dp)
                    )
                    .clickable { showCustomInput = !showCustomInput }
                    .padding(horizontal = 18.dp, vertical = 14.dp)
                    .testTag("sleep_timer_custom_button"),
                contentAlignment = Alignment.CenterStart
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Edit,
                        contentDescription = null,
                        tint = if (showCustomInput) readableGlow else palette.textSecondary,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = strings.sleepTimerCustomLabel,
                        color = if (showCustomInput) readableGlow else palette.textPrimary,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }

            AnimatedVisibility(visible = showCustomInput) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 8.dp)
                        .clip(RoundedCornerShape(20.dp))
                        .background(palette.subtleFill)
                        .border(1.dp, palette.subtleBorder, RoundedCornerShape(20.dp))
                        .padding(14.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedTextField(
                            value = customMinutesText,
                            onValueChange = { input ->
                                val digits = input.filter { it.isDigit() }.take(3)
                                customMinutesText = digits
                            },
                            label = { Text(strings.sleepTimerMinutesInputLabel, fontSize = 12.sp) },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = readableGlow,
                                unfocusedBorderColor = palette.subtleBorder,
                                focusedLabelColor = readableGlow,
                                unfocusedLabelColor = palette.textSecondary,
                                cursorColor = readableGlow,
                                focusedTextColor = palette.textPrimary,
                                unfocusedTextColor = palette.textPrimary
                            ),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("sleep_timer_custom_input")
                        )

                        val parsedCustomMinutes = customMinutesText.toIntOrNull()?.takeIf { it > 0 }?.coerceIn(1, 720)
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(14.dp))
                                .background(if (parsedCustomMinutes != null) readableGlow else palette.cardHighlight)
                                .clickable(enabled = parsedCustomMinutes != null) {
                                    parsedCustomMinutes?.let { mins ->
                                        onSetTimerMinutes(mins)
                                        onDismiss()
                                    }
                                }
                                .padding(horizontal = 18.dp, vertical = 16.dp)
                                .testTag("sleep_timer_custom_set"),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = strings.sleepTimerSetButton,
                                color = if (parsedCustomMinutes != null) {
                                    if (calculateWcagContrast(Color.Black, readableGlow) >= 4.5) Color.Black else Color.White
                                } else {
                                    palette.textTertiary
                                },
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    val quickSteps = listOf(-5, +5, +10, +30)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        quickSteps.forEach { delta ->
                            val stepLabel = if (delta > 0) "+$delta" else "$delta"
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(palette.cardElevated)
                                    .border(1.dp, palette.subtleBorder, RoundedCornerShape(12.dp))
                                    .clickable {
                                        val cur = customMinutesText.toIntOrNull() ?: 25
                                        val next = (cur + delta).coerceIn(1, 720)
                                        customMinutesText = next.toString()
                                    }
                                    .padding(vertical = 8.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = stepLabel,
                                    color = palette.textPrimary,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }
                    }
                }
            }

            if (activeRemainingSec != null) {
                Spacer(modifier = Modifier.height(10.dp))
                val dangerColor = if (palette.isLight) Color(0xFFDC2626) else Color(0xFFEF4444)
                val dangerBg = if (palette.isLight) Color(0xFFFEE2E2) else Color(0xFF261215)
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(20.dp))
                        .background(dangerBg)
                        .border(1.dp, dangerColor.copy(alpha = 0.4f), RoundedCornerShape(20.dp))
                        .clickable {
                            onSetTimerMinutes(null)
                            onDismiss()
                        }
                        .padding(vertical = 14.dp)
                        .testTag("sleep_timer_cancel"),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = strings.sleepTimerTurnOff,
                        color = dangerColor,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}
