package org.fppuck.community.notifications

import android.content.Intent
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

/** Accepts notification taps both when the app is cold-started and already open. */
object NotificationNavigation {
    var pendingGameKey by mutableStateOf<String?>(null)
        private set

    fun accept(intent: Intent?) {
        val key = intent?.getStringExtra("gameKey") ?: return
        if (Regex("""\d{4}-\d{2}-\d{2}_[A-Z]{2,3}_[A-Z]{2,3}""").matches(key)) {
            pendingGameKey = key
        }
    }

    fun consumed(key: String) {
        if (pendingGameKey == key) pendingGameKey = null
    }
}
