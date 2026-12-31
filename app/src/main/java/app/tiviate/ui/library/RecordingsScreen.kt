package app.tiviate.ui.library

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.tv.material3.Icon
import androidx.tv.material3.Text
import androidx.work.WorkInfo
import app.tiviate.data.VodPlay
import app.tiviate.data.db.RecordingEntity
import app.tiviate.data.db.RecordingStatus
import app.tiviate.data.record.NetworkFolder
import app.tiviate.data.record.Recordings
import app.tiviate.ui.LocalGraph
import app.tiviate.ui.LocalNavigator
import app.tiviate.ui.Screen
import app.tiviate.ui.components.ActionButton
import app.tiviate.ui.components.FocusSurface
import app.tiviate.ui.components.ListFocusRoom
import app.tiviate.ui.components.Spinner
import app.tiviate.ui.components.usesBottomSheets
import app.tiviate.ui.player.Choice
import app.tiviate.ui.player.ChoiceDialog
import app.tiviate.ui.player.clock
import app.tiviate.ui.player.focusSoon
import app.tiviate.ui.t
import app.tiviate.ui.tf
import app.tiviate.ui.theme.Tokens
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

/** Recordings: the ones to come, the one running, and the finished ones to watch or delete. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun RecordingsScreen() {
    val graph = LocalGraph.current
    val nav = LocalNavigator.current
    val context = LocalContext.current
    val phone = usesBottomSheets()
    val recordingsOrNull by remember { graph.db.recordings().observeAll() }.collectAsStateWithLifecycle<List<RecordingEntity>?>(null)
    val recordings = recordingsOrNull.orEmpty()
    val first = remember { FocusRequester() }
    LaunchedEffect(recordings.isNotEmpty()) { if (recordings.isNotEmpty()) focusSoon(first) }
    val dateFormat = remember(context) { android.text.format.DateFormat.getMediumDateFormat(context) }
    val timeFormat = remember(context) { android.text.format.DateFormat.getTimeFormat(context) }
    // GitHub #191: a delete can take a while on a USB drive; the row says so instead of looking stuck.
    var deleting by remember { mutableStateOf(emptySet<Long>()) }
    var confirmDelete by remember { mutableStateOf<RecordingEntity?>(null) }
    // GitHub #105: a copy to Download (a big file takes a while), and where it went or why not.
    var saving by remember { mutableStateOf(emptySet<Long>()) }
    var notice by remember { mutableStateOf<String?>(null) }
    // Android 9 and older: Download needs the storage permission, asked as Back up now asks it; OK again saves.
    val writePermission = androidx.activity.compose.rememberLauncherForActivityResult(androidx.activity.result.contract.ActivityResultContracts.RequestPermission()) { }
    // Settings → Recording → network folder: where each recording is, and its copy on the way there.
    val nasOn by remember { graph.settings.screenSettings.map { it.nas.nasEnabled } }.collectAsStateWithLifecycle(false)
    val copies by remember { androidx.work.WorkManager.getInstance(context).getWorkInfosByTagFlow(NetworkFolder.TAG) }.collectAsStateWithLifecycle(emptyList())
    val copyState = remember(copies) {
        copies.mapNotNull { w -> w.tags.firstNotNullOfOrNull { tag -> tag.takeIf { it.startsWith("nas-copy:") }?.removePrefix("nas-copy:")?.toLongOrNull() }?.let { it to w.state } }.toMap()
    }
    val backLabel = t("Back")

    fun play(r: RecordingEntity) {
        val path = r.path ?: return
        nav.push(Screen.VodPlayer(VodPlay(r.playlistId, "recording:${r.id}", "${r.title} · ${r.channelName}", null, Recordings.playUrl(path))))
    }

    Box(Modifier.fillMaxSize().testTag("recordings_screen")) {
        Column(
            Modifier.fillMaxSize().padding(horizontal = if (phone) 16.dp else Tokens.SafeMargin, vertical = if (phone) 16.dp else Tokens.SafeMargin),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                if (phone) {
                    FocusSurface(
                        onClick = { nav.back() },
                        modifier = Modifier.size(48.dp).testTag("recordings_back").semantics { contentDescription = backLabel },
                        container = Tokens.Surface, shape = CircleShape, scale = 1f,
                    ) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = null, tint = Tokens.Text, modifier = Modifier.align(Alignment.Center).size(22.dp))
                    }
                }
                Text(t("Recordings"), style = TextStyle(color = Tokens.Text, fontSize = Tokens.TitleSize, fontWeight = FontWeight.SemiBold))
            }
            notice?.let { Text(it, modifier = Modifier.testTag("recordings_notice"), style = TextStyle(color = Tokens.Cyan, fontSize = Tokens.BodySize)) }
            when {
                recordingsOrNull == null -> Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Spinner(24.dp)
                    Text(t("Loading…"), style = TextStyle(color = Tokens.TextSecondary, fontSize = Tokens.BodySize))
                }
                recordings.isEmpty() -> {
                    Text(
                        t("Nothing recorded yet. In the TV guide, long-press OK on a programme and pick Record; while watching, open the options and pick Record."),
                        style = TextStyle(color = Tokens.TextSecondary, fontSize = Tokens.BodySize),
                    )
                    ActionButton(t("Back"), { nav.back() }, Modifier.focusRequester(first))
                }
                else -> LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(0.dp),
                    contentPadding = if (phone) PaddingValues(top = 8.dp, bottom = 24.dp) else ListFocusRoom,
                ) {
                    itemsIndexed(recordings, key = { _, r -> r.id }, contentType = { _, _ -> "recording" }) { i, r ->
                        val shape = when {
                            recordings.size == 1 -> RoundedCornerShape(18.dp)
                            i == 0 -> RoundedCornerShape(topStart = 18.dp, topEnd = 18.dp)
                            i == recordings.lastIndex -> RoundedCornerShape(bottomStart = 18.dp, bottomEnd = 18.dp)
                            else -> RectangleShape
                        }
                        Column(Modifier.fillMaxWidth().background(Tokens.Surface, shape).testTag("recording_$i")) {
                            Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text(r.title, maxLines = 1, overflow = TextOverflow.Ellipsis, style = TextStyle(color = Tokens.Text, fontSize = Tokens.BodySize, fontWeight = FontWeight.Medium))
                                val date = java.util.Date(r.startMs)
                                val time = dateFormat.format(date) + " " + timeFormat.format(date)
                                val size = if (r.bytes > 0) "  ·  " + android.text.format.Formatter.formatShortFileSize(context, r.bytes) else ""
                                Text("${r.channelName}  ·  $time${if (r.url == null) "  ·  " + clock(r.stopMs - r.startMs) else ""}$size", style = TextStyle(color = Tokens.TextSecondary, fontSize = Tokens.CaptionSize))
                                val where = whereLabel(r, copyState[r.id], nasOn)
                                Text(statusLabel(r) + where?.let { "  ·  $it" }.orEmpty(), style = TextStyle(color = if (r.status == RecordingStatus.FAILED) Tokens.Danger else Tokens.Cyan, fontSize = Tokens.CaptionSize))
                                FlowRow(
                                    modifier = Modifier.padding(top = 4.dp),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    val firstModifier = if (i == 0) Modifier.focusRequester(first) else Modifier
                                    when (r.status) {
                                        RecordingStatus.DONE -> ActionButton(t("Play"), { play(r) }, firstModifier, primary = true, tag = "recording_play_$i")
                                        RecordingStatus.RECORDING -> ActionButton(if (r.url != null) t("Stop download") else t("Stop recording"), { graph.appScope.launch { Recordings.stop(context, r.id) } }, firstModifier, tag = "recording_stop_$i")
                                        RecordingStatus.SCHEDULED -> ActionButton(t("Cancel"), { graph.appScope.launch { Recordings.stop(context, r.id) } }, firstModifier, tag = "recording_cancel_$i")
                                    }
                                    if (Recordings.savable(r)) {
                                        val busy = r.id in saving
                                        ActionButton(if (busy) t("Saving…") else t("Save to Downloads"), {
                                            if (android.os.Build.VERSION.SDK_INT < android.os.Build.VERSION_CODES.Q &&
                                                androidx.core.content.ContextCompat.checkSelfPermission(context, android.Manifest.permission.WRITE_EXTERNAL_STORAGE) != android.content.pm.PackageManager.PERMISSION_GRANTED
                                            ) {
                                                writePermission.launch(android.Manifest.permission.WRITE_EXTERNAL_STORAGE)
                                            } else if (!busy) {
                                                saving = saving + r.id
                                                graph.appScope.launch {
                                                    notice = try { tf("Saved in %s", Recordings.saveToDownloads(context, r)) } catch (e: Exception) { tf("Couldn't save: %s", e.message ?: e.javaClass.simpleName) }
                                                    saving = saving - r.id
                                                }
                                            }
                                        }, tag = "recording_save_$i", enabled = !busy, loading = busy)
                                    }
                                    if (copyState[r.id] == WorkInfo.State.FAILED && !NetworkFolder.isRemote(r.path)) {
                                        ActionButton(t("Copy again"), { graph.appScope.launch { NetworkFolder.queueIfOn(context, r.id) } }, tag = "recording_copy_$i")
                                    }
                                    if (r.status != RecordingStatus.RECORDING) {
                                        val busy = r.id in deleting
                                        ActionButton(
                                            if (busy) t("Deleting…") else t("Delete"),
                                            { if (!busy) confirmDelete = r },
                                            if (r.status == RecordingStatus.DONE || r.status == RecordingStatus.SCHEDULED) Modifier else firstModifier,
                                            tag = "recording_delete_$i",
                                            danger = true,
                                            enabled = !busy,
                                            loading = busy,
                                        )
                                    }
                                }
                            }
                            if (i < recordings.lastIndex) {
                                Box(Modifier.fillMaxWidth().padding(horizontal = 16.dp).height(0.75.dp).background(Color.White.copy(alpha = 0.08f)))
                            }
                        }
                    }
                }
            }
        }
        confirmDelete?.let { target ->
            ChoiceDialog(
                t("Delete recording?"),
                listOf(
                    Choice(t("Delete"), false) {
                        confirmDelete = null
                        deleting = deleting + target.id
                        graph.appScope.launch { try { Recordings.delete(context, target.id) } finally { deleting = deleting - target.id } }
                    },
                    Choice(t("Cancel"), false) { confirmDelete = null },
                ),
                message = target.title,
                tag = "recording_delete_confirm",
                onDismiss = { confirmDelete = null },
            )
            BackHandler { confirmDelete = null }
        }
    }
}

/** Where a finished recording is: on the network folder, on its way there, or on this device (said only once the network folder was used). */
@Composable
private fun whereLabel(r: RecordingEntity, copy: WorkInfo.State?, nasOn: Boolean): String? = when {
    NetworkFolder.isRemote(r.path) -> t("On the network folder")
    r.status != RecordingStatus.DONE -> null
    copy == WorkInfo.State.RUNNING -> t("Copying to the network folder…")
    copy == WorkInfo.State.ENQUEUED || copy == WorkInfo.State.BLOCKED -> t("On this device until it's copied to the network folder (on Wi-Fi or Ethernet)")
    copy == WorkInfo.State.FAILED -> t("On this device: it couldn't be copied to the network folder")
    nasOn -> t("On this device")
    else -> null
}

@Composable
private fun statusLabel(r: RecordingEntity): String = when (r.status) {
    RecordingStatus.SCHEDULED -> t("Scheduled")
    RecordingStatus.RECORDING -> if (r.url != null) t("● Downloading") else t("● Recording")
    RecordingStatus.DONE -> if (r.url != null) t("Downloaded") else t("Recorded")
    RecordingStatus.CANCELLED -> t("Cancelled")
    else -> r.error?.let { tf("Failed: %s", it) } ?: t("Failed")
}
