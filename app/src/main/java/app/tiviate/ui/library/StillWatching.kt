package app.tiviate.ui.library

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import app.tiviate.ui.player.Choice
import app.tiviate.ui.player.ChoiceDialog
import app.tiviate.ui.t
import app.tiviate.ui.tf
import kotlinx.coroutines.delay

/**
 * Whether the episode that just ended asks "Still watching?" instead of playing on: [autoPlays] episodes in a row
 * came on by themselves, and nobody pressed a key or touched the screen during this one.
 */
fun stillWatchingDue(autoPlays: Int, hadInput: Boolean, limit: Int = 3) = !hadInput && autoPlays + 1 >= limit

/** Next episode (focused) or Close; nobody answering within a minute closes. */
@Composable
internal fun StillWatchingDialog(onNext: () -> Unit, onClose: () -> Unit) {
    val close by rememberUpdatedState(onClose)
    var secondsLeft by remember { mutableIntStateOf(60) }
    LaunchedEffect(Unit) {
        while (secondsLeft > 0) {
            delay(1_000)
            secondsLeft--
        }
        close()
    }
    ChoiceDialog(
        t("Still watching?"), listOf(Choice(t("Next episode"), false, onClick = onNext), Choice(t("Close"), false, onClick = onClose)),
        message = tf("Closing in %d s", secondsLeft),
        tag = "vod_still_watching", onDismiss = onClose,
    )
}
