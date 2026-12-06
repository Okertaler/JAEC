package com.mailchat.ui.navigation

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

/**
 * Global toggle for the two-pane (split) layout that is used on large displays
 * (landscape or width >= 600dp). Held as Compose state so that any top bar can
 * flip it and the navigation host recomposes immediately.
 *
 * Defaults to enabled so large displays start in split mode; the user can turn
 * the split off (and back on) via the toggle icon in the top bar.
 */
object SplitModeStore {
    var splitEnabled by mutableStateOf(true)
        private set

    fun setSplit(enabled: Boolean) {
        splitEnabled = enabled
    }

    fun toggle() {
        splitEnabled = !splitEnabled
    }
}