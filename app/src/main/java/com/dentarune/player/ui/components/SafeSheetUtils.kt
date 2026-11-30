package com.dentarune.player.ui.components

import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusManager
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.SoftwareKeyboardController

fun Modifier.clearFocusOnTapOutside(
    focusManager: FocusManager,
    keyboardController: SoftwareKeyboardController? = null
): Modifier = pointerInput(Unit) {
    detectTapGestures(
        onTap = {
            focusManager.clearFocus()
            keyboardController?.hide()
        }
    )
}

@Composable
fun HideKeyboardOnDispose(
    focusManager: FocusManager = LocalFocusManager.current,
    keyboardController: SoftwareKeyboardController? = LocalSoftwareKeyboardController.current
) {
    DisposableEffect(Unit) {
        onDispose {
            focusManager.clearFocus(force = true)
            keyboardController?.hide()
        }
    }
}
