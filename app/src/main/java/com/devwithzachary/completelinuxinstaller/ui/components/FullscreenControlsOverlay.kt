package com.devwithzachary.completelinuxinstaller.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.FullscreenExit
import androidx.compose.material.icons.rounded.Keyboard
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.KeyboardHide
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import com.devwithzachary.completelinuxinstaller.ui.util.handHover
import kotlinx.coroutines.delay

@Composable
fun FullscreenFloatingControls(
    isQuickKeysVisible: Boolean,
    onToggleQuickKeys: () -> Unit,
    onToggleKeyboard: () -> Unit,
    onExitFullscreen: () -> Unit,
    modifier: Modifier = Modifier,
    extraActionIcon: ImageVector? = null,
    extraActionContentDescription: String? = null,
    onExtraAction: (() -> Unit)? = null
) {
    var expanded by remember { mutableStateOf(true) }
    var interactionNonce by remember { mutableIntStateOf(0) }

    LaunchedEffect(expanded, interactionNonce) {
        if (expanded) {
            delay(3000L)
            expanded = false
        }
    }

    AnimatedContent(
        targetState = expanded,
        transitionSpec = { fadeIn() togetherWith fadeOut() },
        modifier = modifier,
        label = "FullscreenFloatingControls"
    ) { isExpanded ->
        if (!isExpanded) {
            Surface(
                onClick = {
                    expanded = true
                    interactionNonce++
                },
                shape = CircleShape,
                color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.52f),
                contentColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.85f),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)),
                tonalElevation = 0.dp,
                shadowElevation = 0.dp,
                modifier = Modifier
                    .size(36.dp)
                    .handHover()
            ) {
                Icon(
                    imageVector = Icons.Rounded.FullscreenExit,
                    contentDescription = "Show Full-Screen Controls",
                    modifier = Modifier
                        .padding(9.dp)
                        .size(18.dp)
                )
            }
        } else {
            Surface(
                shape = RoundedCornerShape(24.dp),
                color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.90f),
                contentColor = MaterialTheme.colorScheme.onSurface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                tonalElevation = 0.dp,
                shadowElevation = 0.dp
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp),
                    horizontalArrangement = Arrangement.spacedBy(2.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = {
                            interactionNonce++
                            onToggleKeyboard()
                        },
                        modifier = Modifier
                            .size(36.dp)
                            .handHover()
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Keyboard,
                            contentDescription = "Toggle Keyboard",
                            modifier = Modifier.size(18.dp)
                        )
                    }

                    IconButton(
                        onClick = {
                            interactionNonce++
                            onToggleQuickKeys()
                        },
                        modifier = Modifier
                            .size(36.dp)
                            .handHover()
                    ) {
                        Icon(
                            imageVector = if (isQuickKeysVisible) {
                                Icons.Rounded.KeyboardHide
                            } else {
                                Icons.Rounded.KeyboardArrowUp
                            },
                            contentDescription = if (isQuickKeysVisible) "Hide Quick Keys" else "Show Quick Keys",
                            tint = if (isQuickKeysVisible) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                            modifier = Modifier.size(18.dp)
                        )
                    }

                    if (extraActionIcon != null && onExtraAction != null) {
                        IconButton(
                            onClick = {
                                interactionNonce++
                                onExtraAction()
                            },
                            modifier = Modifier
                                .size(36.dp)
                                .handHover()
                        ) {
                            Icon(
                                imageVector = extraActionIcon,
                                contentDescription = extraActionContentDescription,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }

                    IconButton(
                        onClick = onExitFullscreen,
                        modifier = Modifier
                            .size(36.dp)
                            .handHover()
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.FullscreenExit,
                            contentDescription = "Exit Full Screen",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp)
                        )
                    }

                    IconButton(
                        onClick = { expanded = false },
                        modifier = Modifier
                            .size(36.dp)
                            .handHover()
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.ChevronRight,
                            contentDescription = "Collapse Controls",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
        }
    }
}
