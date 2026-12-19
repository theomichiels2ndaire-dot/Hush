package com.theo.remote.ui

import android.os.SystemClock
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import com.theo.remote.Features
import com.theo.remote.Player
import kotlinx.coroutines.Job
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

/** Rester appuyé sur Suivant / Précédent : on avance (ou recule) dans le son tant qu'on tient. */
class SeekHoldState {
    internal var held = false
    /** Après un appui long, le relâchement ne doit pas changer de son. */
    fun consumeClick(): Boolean = held.also { held = false }
}

@Composable
fun rememberSeekHold(): SeekHoldState = remember { SeekHoldState() }

fun Modifier.seekHold(st: SeekHoldState, dir: Int, haptic: () -> Unit): Modifier = this.pointerInput(dir) {
    coroutineScope {
        val scope = this
        awaitEachGesture {
            awaitFirstDown(requireUnconsumed = false)
            if (!Features.flags.value.holdSeek) return@awaitEachGesture
            val up = withTimeoutOrNull(450) { waitForUpOrCancellation() }
            if (up != null) return@awaitEachGesture
            st.held = true
            haptic()
            val job: Job = scope.launch {
                // 5 s par demi-seconde : environ 10 fois plus vite que la lecture
                while (isActive) {
                    val s = Player.state.value
                    val d = s.track?.durationMs ?: 0L
                    val p = s.livePosition(SystemClock.elapsedRealtime())
                    Player.seekTo((p + dir * 5_000L).coerceIn(0L, (d - 1_500L).coerceAtLeast(0L)))
                    delay(500)
                }
            }
            waitForUpOrCancellation()
            job.cancel()
        }
    }
}
