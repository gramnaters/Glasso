package app.tiviate.ui.welcome

import app.tiviate.ui.components.ListFocusRoom
import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.os.Environment
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.Storage
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import androidx.core.content.ContextCompat
import androidx.tv.material3.Icon
import androidx.tv.material3.Text
import app.tiviate.ui.components.ActionButton
import app.tiviate.ui.components.FocusSurface
import app.tiviate.ui.components.Spinner
import app.tiviate.ui.organise.DialogFrame
import app.tiviate.ui.theme.Tokens
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import app.tiviate.ui.t

private sealed interface BrowserRow {
    val key: String
    val icon: ImageVector
    val label: String

    data object Up : BrowserRow {
        override val key: String = ".."
        override val icon: ImageVector = Icons.Rounded.ArrowUpward
        override val label: String = "Up one folder"
    }

    data class Drive(val file: File) : BrowserRow {
        override val key: String = "drive:${file.absolutePath}"
        override val icon: ImageVector = Icons.Rounded.Storage
        override val label: String = file.name
    }

    data class Item(val file: File) : BrowserRow {
        override val key: String = file.absolutePath
        override val icon: ImageVector = if (file.isDirectory) Icons.Rounded.Folder else Icons.Rounded.Description
        override val label: String = file.name
    }
}

/**
 * Minimal file browser for devices without a system document picker (most Fire TV models).
 * Lists folders and .m3u/.m3u8 files on shared storage.
 */
@Composable
fun FileBrowser(
    onPicked: (String) -> Unit,
    onCancel: () -> Unit,
    title: String? = null,
    extensions: Set<String> = setOf("m3u", "m3u8"),
    systemPicker: (() -> Unit)? = null,
    start: File? = null,
) {
    FileBrowserContent(
        onPicked = onPicked,
        onCancel = onCancel,
        title = title,
        extensions = extensions,
        systemPicker = systemPicker,
        start = start,
        embedded = false,
    )
}

@Composable
private fun FileBrowserContent(
    onPicked: (String) -> Unit,
    onCancel: () -> Unit,
    title: String?,
    extensions: Set<String>,
    systemPicker: (() -> Unit)?,
    start: File?,
    embedded: Boolean,
) {
    val context = LocalContext.current
    var granted by remember {
        mutableStateOf(
            Build.VERSION.SDK_INT > Build.VERSION_CODES.S_V2 ||
                ContextCompat.checkSelfPermission(context, Manifest.permission.READ_EXTERNAL_STORAGE) == PackageManager.PERMISSION_GRANTED,
        )
    }
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted = it }
    LaunchedEffect(Unit) { if (!granted) permission.launch(Manifest.permission.READ_EXTERNAL_STORAGE) }
    // Up to /storage, where USB drives and SD cards are (report #154), when the device lets Tiviate list it. Looked
    // at again once storage access is allowed: before that /storage looks empty (report #162, Android 9).
    var root by remember { mutableStateOf<File?>(null) }
    var dir by remember(start) { mutableStateOf<File?>(null) }
    // USB drives and cards, wherever the box mounts them, one press away from any folder.
    var drives by remember { mutableStateOf<List<File>>(emptyList()) }
    var entries by remember { mutableStateOf<List<File>>(emptyList()) }
    var loading by remember { mutableStateOf(true) }

    LaunchedEffect(granted, start) {
        val (resolvedRoot, resolvedDrives, resolvedStart) = withContext(Dispatchers.IO) {
            val external = Environment.getExternalStorageDirectory()
            val top = File("/storage").takeIf { it.listFiles()?.isNotEmpty() == true } ?: external
            val usb = storageRoots(listOf(File("/storage"), File("/mnt/usb"), File("/mnt/media_rw")))
            val initial = start?.takeIf { it.isDirectory }
                ?: File(external, Environment.DIRECTORY_DOWNLOADS).takeIf { it.isDirectory }
                ?: external
            Triple(top, usb, initial)
        }
        root = resolvedRoot
        drives = resolvedDrives
        if (dir == null) dir = resolvedStart
    }

    LaunchedEffect(dir, granted, extensions) {
        val current = dir ?: return@LaunchedEffect
        loading = true
        entries = withContext(Dispatchers.IO) {
            current.listFiles().orEmpty()
                .filter { it.isDirectory || it.extension.lowercase() in extensions }
                .sortedWith(compareBy<File>({ !it.isDirectory }, { it.name.lowercase() }))
        }
        loading = false
    }

    BackHandler {
        val current = dir
        val parent = current?.parentFile
        if (current != null && current != root && parent != null) {
            dir = parent // two quick presses reached the top (crash report #261)
        } else {
            onCancel()
        }
    }

    val currentDir = dir
    val rows = remember(currentDir, root, drives, entries) {
        buildList<BrowserRow> {
            if (currentDir != null && currentDir != root && currentDir.parentFile != null) add(BrowserRow.Up)
            drives.filter { it != currentDir }.forEach { add(BrowserRow.Drive(it)) }
            entries.forEach { add(BrowserRow.Item(it)) }
        }
    }

    val containerModifier = if (embedded) {
        Modifier.fillMaxWidth()
    } else {
        Modifier.fillMaxSize().padding(Tokens.SafeMargin)
    }

    Column(containerModifier, verticalArrangement = Arrangement.spacedBy(12.dp)) {
        if (!embedded) {
            Text(title ?: t("Choose a playlist file"), style = TextStyle(color = Tokens.Text, fontSize = Tokens.TitleSize, fontWeight = FontWeight.SemiBold))
        }
        Text(currentDir?.absolutePath.orEmpty(), maxLines = 2, overflow = TextOverflow.Ellipsis, style = TextStyle(color = Tokens.TextSecondary, fontSize = Tokens.CaptionSize))
        if (!granted) {
            Row(
                Modifier
                    .fillMaxWidth()
                    .background(Tokens.Danger.copy(alpha = 0.14f), RoundedCornerShape(16.dp))
                    .border(1.dp, Tokens.Danger.copy(alpha = 0.4f), RoundedCornerShape(16.dp))
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Icon(Icons.Rounded.ErrorOutline, contentDescription = null, tint = Tokens.Danger, modifier = Modifier.size(20.dp))
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(t("Allow storage access to browse files."), style = TextStyle(color = Tokens.Danger, fontSize = Tokens.BodySize))
                    Text(t("Tap Try again, or use the system file picker if available."), style = TextStyle(color = Tokens.TextSecondary, fontSize = Tokens.CaptionSize))
                }
                if (Build.VERSION.SDK_INT <= Build.VERSION_CODES.S_V2) {
                    ActionButton(t("Try again"), onClick = { permission.launch(Manifest.permission.READ_EXTERNAL_STORAGE) }, tag = "browser_retry_permission")
                }
            }
        }
        val listModifier = if (embedded) Modifier.fillMaxWidth().heightIn(max = 300.dp) else Modifier.weight(1f)
        if (loading) {
            Box(listModifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Spinner(32.dp)
                    Text(t("Loading folder…"), style = TextStyle(color = Tokens.TextSecondary, fontSize = Tokens.BodySize))
                }
            }
        } else {
            LazyColumn(listModifier, contentPadding = ListFocusRoom) {
                itemsIndexed(rows, key = { _, r -> r.key }, contentType = { _, _ -> "entry" }) { i, row ->
                    val label = if (row is BrowserRow.Up) t(row.label) else row.label
                    Entry(
                        icon = row.icon,
                        label = label,
                        first = i == 0,
                        last = i == rows.lastIndex && entries.isNotEmpty(),
                    ) {
                        when (row) {
                            BrowserRow.Up -> dir?.parentFile?.let { dir = it }
                            is BrowserRow.Drive -> dir = row.file
                            is BrowserRow.Item -> if (row.file.isDirectory) dir = row.file else onPicked(row.file.absolutePath)
                        }
                    }
                }
                if (entries.isEmpty()) {
                    item(key = "empty", contentType = "empty") {
                        Text(
                            t("No matching files or folders here."),
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 18.dp),
                            style = TextStyle(color = Tokens.TextSecondary, fontSize = Tokens.BodySize),
                        )
                    }
                }
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            ActionButton(t("Cancel"), onClick = onCancel)
            systemPicker?.let { ActionButton(t("Choose a file…"), onClick = it, tag = "browser_system_picker") }
        }
    }
}

/**
 * A backup to restore, picked with the remote: Fire TV's own file picker shows the file but can't select it (Reddit,
 * Sir-3842). [systemPicker] stays one press away for TVs that don't let apps list Download (Android 13+).
 */
@Composable
fun BackupBrowserDialog(onPicked: (android.net.Uri) -> Unit, onCancel: () -> Unit, systemPicker: () -> Unit) {
    // Opens where "Back up now" saves: Download/Tiviate, or Documents/Tiviate where Download isn't allowed.
    val savedState by produceState<Pair<Boolean, File?>>(false to null) {
        value = true to withContext(Dispatchers.IO) {
            listOf(Environment.DIRECTORY_DOWNLOADS, Environment.DIRECTORY_DOCUMENTS)
                .map { File(Environment.getExternalStoragePublicDirectory(it), app.tiviate.APP_NAME) }
                .firstOrNull { it.isDirectory }
        }
    }
    androidx.compose.ui.window.Dialog(onCancel, androidx.compose.ui.window.DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)) {
        DialogFrame(t("Restore a backup"), "backup_browser_dialog", width = 760, onDismiss = onCancel) {
            if (!savedState.first) {
                Box(Modifier.fillMaxWidth().heightIn(min = 160.dp), contentAlignment = Alignment.Center) {
                    Spinner(32.dp)
                }
            } else {
                FileBrowserContent(
                    onPicked = { onPicked(android.net.Uri.fromFile(File(it))) },
                    onCancel = onCancel,
                    title = t("Restore a backup"),
                    extensions = setOf("json"),
                    systemPicker = systemPicker,
                    start = savedState.second,
                    embedded = true,
                )
            }
        }
    }
}

/** The folders of USB drives and memory cards under [bases] that can be read (not the phone's own storage). */
internal fun storageRoots(bases: List<File>): List<File> =
    bases.flatMap { base -> base.listFiles().orEmpty().filter { it.isDirectory && it.name != "emulated" && it.name != "self" && it.canRead() } }
        .sortedBy { it.name.lowercase() }

@Composable
private fun Entry(icon: ImageVector, label: String, first: Boolean, last: Boolean, onClick: () -> Unit) {
    val r = 20.dp
    val panel = RoundedCornerShape(topStart = if (first) r else 0.dp, topEnd = if (first) r else 0.dp, bottomStart = if (last) r else 0.dp, bottomEnd = if (last) r else 0.dp)
    var focused by remember { mutableStateOf(false) }
    Column(
        Modifier
            .zIndex(if (focused) 1f else 0f)
            .fillMaxWidth()
            .background(Tokens.Surface, panel)
            .padding(start = 5.dp, end = 5.dp, top = if (first) 5.dp else 0.dp, bottom = if (last) 5.dp else 0.dp),
    ) {
        if (!first) Box(Modifier.padding(start = 50.dp, end = 14.dp).fillMaxWidth().height(1.dp).background(Color.White.copy(alpha = 0.08f)))
        FocusSurface(
            onClick = onClick,
            modifier = Modifier.onFocusChanged { focused = it.isFocused }.fillMaxWidth().heightIn(min = 52.dp),
            shape = RoundedCornerShape(16.dp),
            container = Color.Transparent,
            focusedContainer = Color.White.copy(alpha = 0.14f),
            scale = 1.01f,
        ) {
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Icon(icon, contentDescription = null, tint = Color.White.copy(alpha = 0.90f), modifier = Modifier.size(20.dp))
                Text(label, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis, style = TextStyle(color = Tokens.Text, fontSize = Tokens.BodySize))
            }
        }
    }
}
