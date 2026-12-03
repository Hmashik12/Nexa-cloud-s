package com.hmashik.nexacloud.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue

@Stable
class BackdropBlurController {
    var activeModalCount by mutableIntStateOf(0)
        private set

    val isBlurred: Boolean
        get() = activeModalCount > 0

    fun acquire() {
        activeModalCount += 1
    }

    fun release() {
        activeModalCount = (activeModalCount - 1).coerceAtLeast(0)
    }
}

val LocalBackdropBlurController = compositionLocalOf<BackdropBlurController?> { null }

@Composable
fun RegisterModalBlur() {
    val controller = LocalBackdropBlurController.current ?: return
    DisposableEffect(controller) {
        controller.acquire()
        onDispose { controller.release() }
    }
}
