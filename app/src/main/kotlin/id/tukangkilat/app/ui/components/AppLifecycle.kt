package id.tukangkilat.app.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect

/**
 * True while the app is at least started. Long-running UI loops read this so they
 * stop doing network or location work when the app moves to the background.
 */
@Composable
fun rememberAppActive(): State<Boolean> {
    val active = remember { mutableStateOf(true) }
    LifecycleEventEffect(Lifecycle.Event.ON_START) { active.value = true }
    LifecycleEventEffect(Lifecycle.Event.ON_STOP) { active.value = false }
    return active
}
