package com.dentarune.player.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material.icons.filled.WifiTethering
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.dentarune.player.ui.i18n.LocalAppStrings
import com.dentarune.player.ui.theme.AppTheme

@Composable
fun OneUIHeader(
    title: String,
    subtitle: String,
    searchQuery: String,
    onSearchQueryChange: (String) -> Unit,
    onShuffleAll: () -> Unit,
    onOpenSettings: () -> Unit = {},
    onOpenListenTogether: () -> Unit = {},
    isLanSessionActive: Boolean = false,
    lanRoomCode: String = "",
    modifier: Modifier = Modifier
) {
    val strings = LocalAppStrings.current
    val palette = AppTheme.colors
    val focusManager = LocalFocusManager.current
    val surfaceColor = palette.cardElevated
    val borderColor = palette.border

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Bottom
        ) {
            Column(modifier = Modifier.weight(1f, fill = false)) {
                Text(
                    text = title.ifBlank { strings.appTitle },
                    style = MaterialTheme.typography.headlineLarge.copy(
                        fontSize = 32.sp,
                        fontWeight = FontWeight.Black,
                        letterSpacing = (-0.8).sp
                    ),
                    color = palette.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodyMedium.copy(
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium
                    ),
                    color = palette.textSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                val lanActiveTint = palette.readableAccent(Color(0xFF10B981), forText = true)
                val lanIdleTint = palette.accentViolet
                val lanBgStart by animateColorAsState(
                    targetValue = when {
                        isLanSessionActive && palette.isLight -> Color(0xFFD1FAE5)
                        isLanSessionActive -> Color(0xFF0E2F2A)
                        else -> palette.cardElevated
                    },
                    animationSpec = tween(240),
                    label = "HeaderLanBgStart"
                )
                val lanBgEnd by animateColorAsState(
                    targetValue = when {
                        isLanSessionActive && palette.isLight -> Color(0xFFE0F2FE)
                        isLanSessionActive -> Color(0xFF102A3A)
                        else -> palette.card
                    },
                    animationSpec = tween(240),
                    label = "HeaderLanBgEnd"
                )
                val lanBorderStart by animateColorAsState(
                    targetValue = if (isLanSessionActive) Color(0xFF10B981) else palette.border,
                    animationSpec = tween(240),
                    label = "HeaderLanBorderStart"
                )
                val lanBorderEnd by animateColorAsState(
                    targetValue = if (isLanSessionActive) palette.accentCyan else palette.divider,
                    animationSpec = tween(240),
                    label = "HeaderLanBorderEnd"
                )
                val lanIconTint by animateColorAsState(
                    targetValue = if (isLanSessionActive) lanActiveTint else lanIdleTint,
                    animationSpec = tween(240),
                    label = "HeaderLanIconTint"
                )

                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(CircleShape)
                        .background(Brush.horizontalGradient(listOf(lanBgStart, lanBgEnd)))
                        .border(
                            width = 1.dp,
                            brush = Brush.horizontalGradient(listOf(lanBorderStart, lanBorderEnd)),
                            shape = CircleShape
                        )
                        .bounceClick(onClick = onOpenListenTogether)
                        .testTag("header_listen_together_button"),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.WifiTethering,
                        contentDescription = strings.listenTogetherShort,
                        tint = lanIconTint,
                        modifier = Modifier.size(18.dp)
                    )
                }

                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(CircleShape)
                        .background(
                            Brush.horizontalGradient(
                                listOf(
                                    palette.cardElevated,
                                    palette.card
                                )
                            )
                        )
                        .border(
                            width = 1.dp,
                            brush = Brush.horizontalGradient(
                                listOf(
                                    palette.accentViolet,
                                    palette.accentCyan
                                )
                            ),
                            shape = CircleShape
                        )
                        .bounceClick(onClick = onShuffleAll)
                        .testTag("shuffle_all_header_button"),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.Shuffle,
                        contentDescription = strings.shuffleAll,
                        tint = palette.accentCyan,
                        modifier = Modifier.size(18.dp)
                    )
                }

                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(CircleShape)
                        .background(surfaceColor)
                        .border(1.dp, borderColor, CircleShape)
                        .bounceClick(onClick = onOpenSettings)
                        .testTag("header_settings_button"),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.Settings,
                        contentDescription = strings.settingsTitle,
                        tint = palette.textPrimary,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 560.dp)
                .align(Alignment.CenterHorizontally)
                .clip(RoundedCornerShape(24.dp))
                .background(surfaceColor)
                .border(1.dp, borderColor, RoundedCornerShape(24.dp))
                .padding(horizontal = 16.dp, vertical = 11.dp)
                .testTag("search_bar_container")
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(
                    imageVector = Icons.Default.Search,
                    contentDescription = null,
                    tint = palette.textSecondary,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(modifier = Modifier.width(12.dp))

                Box(modifier = Modifier.weight(1f)) {
                    if (searchQuery.isEmpty()) {
                        Text(
                            text = strings.searchPlaceholder,
                            color = palette.textTertiary,
                            fontSize = 14.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    BasicTextField(
                        value = searchQuery,
                        onValueChange = onSearchQueryChange,
                        singleLine = true,
                        cursorBrush = SolidColor(palette.textPrimary),
                        textStyle = MaterialTheme.typography.bodyLarge.copy(
                            color = palette.textPrimary,
                            fontSize = 14.sp
                        ),
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                        keyboardActions = KeyboardActions(onSearch = { focusManager.clearFocus() }),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("search_text_input")
                    )
                }

                androidx.compose.animation.AnimatedVisibility(
                    visible = searchQuery.isNotEmpty(),
                    enter = scaleIn(initialScale = 0.72f, animationSpec = tween(150)) + fadeIn(tween(150)),
                    exit = scaleOut(targetScale = 0.72f, animationSpec = tween(120)) + fadeOut(tween(120))
                ) {
                    IconButton(
                        onClick = { onSearchQueryChange("") },
                        modifier = Modifier.size(24.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = strings.closeAction,
                            tint = palette.textSecondary,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }
        }
    }
}
