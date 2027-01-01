package app.tiviate.ui.welcome

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.tv.material3.Icon
import androidx.tv.material3.Text
import app.tiviate.data.SyncProgress
import app.tiviate.ui.LocalGraph
import app.tiviate.ui.LocalNavigator
import app.tiviate.ui.Screen
import app.tiviate.ui.components.ActionButton
import app.tiviate.ui.components.Spinner
import app.tiviate.ui.glass.nuvioCardGlass
import app.tiviate.ui.theme.Tokens
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import app.tiviate.ui.t
import app.tiviate.ui.tf

/**
 * Loads the channels, then opens the player straight away; the TV guide keeps loading in the
 * background so the user is watching within seconds.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SyncingScreen(playlistId: Long, isEdit: Boolean = false) {
    val graph = LocalGraph.current
    val nav = LocalNavigator.current
    var channels by remember { mutableIntStateOf(0) }
    var failure by remember { mutableStateOf<String?>(null) }
    var attempt by remember { mutableIntStateOf(0) }
    var syncJob by remember { mutableStateOf<Job?>(null) }
    var leaving by remember { mutableStateOf(false) }

    val leave: () -> Unit = {
        if (!leaving) {
            leaving = true
            syncJob?.cancel()
            syncJob = null
            // Only a playlist just being added is removed; an edited one keeps its channels and set-up.
            if (!isEdit) graph.appScope.launch { graph.playlists.delete(playlistId) }
            nav.back()
        }
    }

    BackHandler(onBack = leave)

    LaunchedEffect(attempt) {
        syncJob?.cancel()
        failure = null
        channels = 0
        val opened = kotlinx.coroutines.CompletableDeferred<Boolean>()
        val job = graph.appScope.launch {
            graph.playlists.sync(playlistId).collect { p ->
                when (p) {
                    is SyncProgress.Channels -> channels = p.count
                    is SyncProgress.Guide -> opened.complete(true)
                    is SyncProgress.Failed -> if (!opened.isCompleted) { failure = p.message; opened.complete(false) }
                    SyncProgress.Done -> opened.complete(true)
                }
            }
        }
        syncJob = job
        job.invokeOnCompletion { if (!opened.isCompleted) opened.complete(false) }
        if (opened.await() && !leaving) {
            graph.settings.update { it.copy(activePlaylistId = playlistId, lastChannelKey = null, lastGroup = null) }
            graph.player.stop()
            nav.replaceAll(Screen.Player)
            if (graph.settings.settings.first().let { !it.startFullscreen && it.guideScreen }) nav.push(Screen.Guide)
        }
    }

    val cardShape = RoundedCornerShape(24.dp)
    Box(
        Modifier.fillMaxSize().padding(Tokens.SafeMargin).testTag("syncing_screen"),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            Modifier
                .widthIn(max = 520.dp)
                .fillMaxWidth()
                .nuvioCardGlass(cardShape)
                .border(1.dp, Color.White.copy(alpha = 0.10f), cardShape)
                .padding(horizontal = 32.dp, vertical = 28.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            val f = failure
            if (f == null) {
                Spinner(44.dp)
                Text(
                    t("Loading your channels…"),
                    style = TextStyle(color = Tokens.Text, fontSize = Tokens.TitleSize, fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center),
                )
                Text(
                    if (channels > 0) tf("%d channels so far", channels) else t("Connecting to your provider"),
                    style = TextStyle(color = Tokens.TextSecondary, fontSize = Tokens.BodySize, textAlign = TextAlign.Center),
                )
                ActionButton(t("Cancel"), onClick = leave, modifier = Modifier.padding(top = 8.dp), tag = "sync_cancel")
            } else {
                Box(
                    Modifier.size(56.dp).background(Tokens.Danger.copy(alpha = 0.14f), CircleShape),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(Icons.Rounded.ErrorOutline, contentDescription = null, tint = Tokens.Danger, modifier = Modifier.size(30.dp))
                }
                Text(
                    t("Couldn't load the playlist"),
                    style = TextStyle(color = Tokens.Text, fontSize = Tokens.TitleSize, fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center),
                )
                Text(
                    f,
                    modifier = Modifier.widthIn(max = 440.dp).padding(bottom = 8.dp).testTag("sync_error"),
                    style = TextStyle(color = Tokens.Danger, fontSize = Tokens.BodySize, textAlign = TextAlign.Center),
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterHorizontally),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    ActionButton(
                        t("Try again"),
                        onClick = {
                            syncJob?.cancel()
                            syncJob = null
                            attempt++
                        },
                        primary = true,
                        tag = "sync_retry",
                    )
                    ActionButton(t("Change details"), onClick = {
                        // Only a playlist just being added is removed; an edited one keeps its channels and set-up.
                        if (isEdit) { nav.back(); return@ActionButton }
                        graph.appScope.launch(kotlinx.coroutines.Dispatchers.Main) {
                            // Discussion #233: the form comes back with what was typed, not empty.
                            val typed = graph.playlists.get(playlistId)
                            nav.back()
                            if (typed != null && nav.current is Screen.AddPlaylist) { nav.back(); nav.push(Screen.AddPlaylist(typed.type, draft = typed)) }
                            graph.playlists.delete(playlistId)
                        }
                    }, tag = "sync_change_details")
                }
            }
        }
    }
}
