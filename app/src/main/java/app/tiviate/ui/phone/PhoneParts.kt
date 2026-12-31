package app.tiviate.ui.phone

import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.horizontalScroll
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.focusRequester
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.rounded.Close
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.rounded.PlaylistPlay
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.List
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.LiveTv
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Tv
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import kotlinx.coroutines.flow.map
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.tv.material3.Icon
import androidx.tv.material3.Text
import app.tiviate.data.Category
import app.tiviate.data.db.PlaylistEntity
import app.tiviate.ui.LocalNavigator
import app.tiviate.ui.Screen
import app.tiviate.ui.components.FocusSurface
import app.tiviate.ui.guide.GroupEntry
import app.tiviate.ui.t
import app.tiviate.ui.tf
import app.tiviate.ui.glass.nuvioCardGlass
import app.tiviate.ui.glass.nuvioGlassSurface
import app.tiviate.ui.theme.Tokens

enum class PhoneTab { LIVE, GUIDE, LIBRARY, SERIES, SEARCH, SETTINGS }

/** What the Live screen shows below the video (GitHub issue #5: watching while browsing). */
enum class PhoneView { CHANNELS, PROGRAMMES, GUIDE }

object PhoneHomeView {
    var current by mutableStateOf(PhoneView.CHANNELS)
    /** Whose programmes "This channel" lists (GitHub issue #6); null: the channel playing. */
    var programmesOf by mutableStateOf<app.tiviate.data.db.ChannelEntity?>(null)

    fun showProgrammes(channel: app.tiviate.data.db.ChannelEntity?) {
        programmesOf = channel
        current = PhoneView.PROGRAMMES
    }
}

/** Nuvio-inspired Navigation Bar modes, configurable from Settings → Appearance. */
enum class NavBarMode(val label: String) {
    ADAPTIVE("Adaptive"),
    EXPANDED("Always Expanded"),
    COMPACT("Always Compact"),
    CLASSIC("Classic"),
}

object NavBarPrefs {
    var mode by mutableStateOf(NavBarMode.ADAPTIVE)
    var glassGlow by mutableStateOf(true)
    /** Updated by scroll position on Home when [mode] is [NavBarMode.ADAPTIVE]. */
    var compact by mutableStateOf(false)
}

private data class NavBarEntry(
    val icon: ImageVector,
    val label: String,
    val selected: Boolean,
    val tag: String,
    val onClick: () -> Unit,
)

/**
 * Live, TV guide, Movies, Series, Search and Settings in a floating frosted-glass capsule at the bottom
 * of phone screens, keeping TVphile's original icons with Nuvio Mobile's sliding pill indicator and glow.
 * Classic mode is sticky flat to the bottom edge with no glass pill hover on tabs.
 */
@Composable
fun PhoneBottomBar(selected: PhoneTab, onHome: Boolean = false) {
    val nav = LocalNavigator.current
    val mode = NavBarPrefs.mode
    val glow = NavBarPrefs.glassGlow
    val isClassic = mode == NavBarMode.CLASSIC
    val graph = app.tiviate.ui.LocalGraph.current
    val guideOn by graph.settings.screenSettings.map { it.guideScreen }.collectAsState(initial = true)
    val pid by graph.settings.screenSettings.map { it.activePlaylistId }.collectAsState(initial = null)
    val library by remember(pid) { graph.library.shownCount(pid) }.collectAsState(initial = 0)
    val series by remember(pid) { graph.library.shownSeriesCount(pid) }.collectAsState(initial = 0)
    val aiOn by graph.settings.screenSettings.map { it.aiService != app.tiviate.data.ai.AiService.OFF && it.assistantShown }.collectAsState(initial = false)
    val kids by graph.profiles.kidsOn.collectAsState(initial = false)
    val persistedNav by graph.settings.screenSettings
        .map { it.navBarMode to it.navGlassGlow }
        .collectAsState(initial = graph.settings.latest.navBarMode to graph.settings.latest.navGlassGlow)
    LaunchedEffect(persistedNav.first, persistedNav.second) {
        NavBarPrefs.mode = runCatching { NavBarMode.valueOf(persistedNav.first) }.getOrDefault(NavBarMode.ADAPTIVE)
        NavBarPrefs.glassGlow = persistedNav.second
    }

    val items = buildList {
        add(NavBarEntry(Icons.Rounded.LiveTv, t("Live"), selected == PhoneTab.LIVE, "tab_live") {
            PhoneHomeView.current = PhoneView.CHANNELS
            if (!onHome) nav.replaceAll(Screen.Player)
        })
        if (guideOn || selected == PhoneTab.GUIDE) {
            add(NavBarEntry(Icons.Rounded.CalendarMonth, t("TV guide"), selected == PhoneTab.GUIDE, "tab_guide") {
                PhoneHomeView.current = PhoneView.GUIDE
                if (!onHome) nav.replaceAll(Screen.Player)
            })
        }
        if (library > 0 || selected == PhoneTab.LIBRARY) {
            add(NavBarEntry(Icons.Rounded.Movie, t("Movies"), selected == PhoneTab.LIBRARY, "tab_library") {
                app.tiviate.ui.library.LibraryTab.series = false
                if (selected != PhoneTab.LIBRARY) { nav.replaceAll(Screen.Player); nav.push(Screen.Library) }
            })
        }
        if (series > 0 || selected == PhoneTab.SERIES) {
            add(NavBarEntry(Icons.Rounded.Tv, t("Series"), selected == PhoneTab.SERIES, "tab_series") {
                app.tiviate.ui.library.LibraryTab.series = true
                if (selected != PhoneTab.SERIES) { nav.replaceAll(Screen.Player); nav.push(Screen.Library) }
            })
        }
        if (aiOn && !kids) {
            add(NavBarEntry(Icons.Rounded.AutoAwesome, t("Ask Tiviate"), false, "tab_ask") { nav.push(Screen.Assistant) })
        }
        add(NavBarEntry(Icons.Rounded.Search, t("Search"), selected == PhoneTab.SEARCH, "tab_search") {
            if (selected != PhoneTab.SEARCH) { nav.replaceAll(Screen.Player); nav.push(Screen.Search) }
        })
        add(NavBarEntry(Icons.Rounded.Settings, t("Settings"), selected == PhoneTab.SETTINGS, "tab_settings") {
            if (selected != PhoneTab.SETTINGS) { nav.replaceAll(Screen.Player); nav.push(Screen.Settings) }
        })
    }

    val isCompact = mode == NavBarMode.COMPACT ||
        (mode == NavBarMode.ADAPTIVE && NavBarPrefs.compact)

    val barSpring = androidx.compose.animation.core.spring<androidx.compose.ui.unit.Dp>(
        dampingRatio = 0.78f,
        stiffness = androidx.compose.animation.core.Spring.StiffnessMediumLow,
    )
    val hPad by androidx.compose.animation.core.animateDpAsState(if (isCompact) 14.dp else 18.dp, barSpring, label = "navHPad")
    val barHeight by androidx.compose.animation.core.animateDpAsState(if (isCompact) 60.dp else 68.dp, barSpring, label = "navHeight")

    if (isClassic) {
        // Classic: sticky flat edge-to-edge bottom bar with ZERO glass hover/pill behind tabs.
        Column(Modifier.fillMaxWidth().background(Color(0xFF0A0A0C)).testTag("phone_bottom_bar")) {
            Box(Modifier.fillMaxWidth().height(1.dp).background(Color.White.copy(alpha = 0.10f)))
            Row(
                Modifier.fillMaxWidth().height(62.dp).padding(horizontal = 4.dp),
                horizontalArrangement = Arrangement.SpaceAround,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                items.forEach { entry ->
                    BarItem(entry.icon, entry.label, entry.selected, entry.tag, showLabel = true, isClassic = true, onClick = entry.onClick)
                }
            }
        }
    } else {
        val hazeState = LocalHazeState.current
        Box(
            Modifier.fillMaxWidth().padding(horizontal = hPad, vertical = 10.dp).testTag("phone_bottom_bar"),
            contentAlignment = Alignment.Center,
        ) {
            androidx.compose.foundation.layout.BoxWithConstraints(
                Modifier
                    .fillMaxWidth()
                    .height(barHeight)
                    .glassCapsule(glow)
                    .padding(horizontal = 6.dp, vertical = 4.dp),
            ) {
                val itemWidth = maxWidth / items.size.coerceAtLeast(1)
                val bubbleWidth = (itemWidth - 8.dp)
                    .coerceAtLeast(if (isCompact) 38.dp else 48.dp)
                    .coerceAtMost(if (isCompact) 52.dp else 66.dp)
                    .coerceAtMost(itemWidth)
                val bubbleHeight = if (isCompact) 44.dp else 48.dp
                val activeIndex = items.indexOfFirst { it.selected }.coerceAtLeast(0)
                val bubbleX by androidx.compose.animation.core.animateDpAsState(
                    targetValue = itemWidth * activeIndex + (itemWidth - bubbleWidth) / 2,
                    animationSpec = androidx.compose.animation.core.spring(
                        dampingRatio = 0.82f,
                        stiffness = androidx.compose.animation.core.Spring.StiffnessMediumLow,
                    ),
                    label = "navActiveBubbleX",
                )
                Box(
                    Modifier
                        .align(Alignment.CenterStart)
                        .offset(x = bubbleX)
                        .size(width = bubbleWidth, height = bubbleHeight)
                        .background(Color.White.copy(alpha = 0.17f), RoundedCornerShape(20.dp)),
                )
                Row(Modifier.fillMaxWidth().fillMaxHeight(), verticalAlignment = Alignment.CenterVertically) {
                    items.forEach { entry ->
                        BarItem(entry.icon, entry.label, entry.selected, entry.tag, showLabel = false, isClassic = false, onClick = entry.onClick)
                    }
                }
            }
        }
    }
}

// Nuvio Mobile pill item with 22.dp TVphile icons; Classic mode keeps active tab completely flat (no pill/hover).
@Composable
private fun RowScope.BarItem(icon: ImageVector, label: String, selected: Boolean, tag: String, showLabel: Boolean = true, isClassic: Boolean = false, onClick: () -> Unit) {
    val tint = if (selected) Color.White else Color.White.copy(alpha = if (isClassic) 0.58f else 0.68f)
    FocusSurface(
        onClick = onClick,
        modifier = Modifier.weight(1f).fillMaxHeight().testTag(tag),
        container = Color.Transparent,
        shape = CircleShape,
        scale = 1f,
    ) {
        Column(
            Modifier.fillMaxWidth().fillMaxHeight().padding(horizontal = 2.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier.size(if (showLabel) 40.dp else 48.dp),
            ) {
                Icon(
                    icon,
                    contentDescription = if (showLabel) null else label,
                    tint = tint,
                    modifier = Modifier.size(if (isClassic) 23.dp else if (showLabel) 25.dp else 27.dp),
                )
            }
            if (showLabel) {
                Text(
                    label,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    style = TextStyle(
                        color = tint,
                        fontSize = Tokens.CaptionSize,
                        lineHeight = androidx.compose.ui.unit.TextUnit(16f, androidx.compose.ui.unit.TextUnitType.Sp),
                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                    ),
                )
            }
        }
    }
}

/**
 * The groups as a row of chips to swipe through; the selected one is filled. With several playlists the row starts with
 * the active one's name, a tap lists them all ([onPlaylists], GitHub #70), and the "Playlist: …" chips at the end go.
 */
@Composable
fun GroupChips(
    all: List<GroupEntry>, selected: Category, onPick: (Category) -> Unit, onSwitch: (PlaylistEntity) -> Unit,
    playlistName: String? = null, onPlaylists: (() -> Unit)? = null,
    /** Settings → Appearance → "Playlists as sections": the Groups sheet lists them as sections ([app.tiviate.ui.guide.groupTree]). */
    sections: Boolean = false, playlists: List<PlaylistEntity> = emptyList(), activeId: Long? = null,
    /** The playlists are switched above (the Live screen's [PlaylistSwitcher]): no playlist chips in this row. */
    playlistsElsewhere: Boolean = false,
) {
    val entries = if (onPlaylists != null || playlistsElsewhere) all.filter { it !is GroupEntry.SwitchPlaylist } else all
    val sheet = remember(all, sections, playlists, activeId) { if (sections) app.tiviate.ui.guide.groupTree(all, playlists, activeId) else all }
    val counts = app.tiviate.ui.player.groupCountsShown()
    val state = rememberLazyListState()
    val selectedIndex = entries.indexOfFirst { it is GroupEntry.Pick && it.category == selected }
    // Report #156: Compose can throw "entered drag with non-zero pending scroll" here; the row just stays where it is.
    LaunchedEffect(selectedIndex) { if (selectedIndex > 0) runCatching { state.animateScrollToItem((selectedIndex - 1).coerceAtLeast(0)) } }
    var listOpen by remember { mutableStateOf(false) }
    // Beside the row, not in it: the phone's sheet is drawn in the layout, and inside the row it would be squeezed to nothing.
    val nav = LocalNavigator.current
    if (listOpen) GroupsSheet(
        sheet, selected, counts, { listOpen = false; onPick(it) }, { listOpen = false; onSwitch(it) },
        // Reddit (opolanin26): rearranging them is a tap away (Manage groups → Reorder groups).
        onManage = activeId?.let { id -> { listOpen = false; nav.push(Screen.ManageGroups(id)) } },
    ) { listOpen = false }
    Row(
        Modifier.fillMaxWidth().background(Color.Transparent).padding(top = 2.dp, bottom = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        // Pinned before the groups: scrolling them to the open group never hides it.
        if (onPlaylists != null) {
            val name = playlistName ?: t("Playlists")
            UnderlineTab((if (name.length > 14) name.take(13) + "…" else name) + " ▾", false, Modifier.padding(start = 10.dp).testTag("phone_playlist_chip"), onPlaylists)
        }
        // Report #151, owner 11 Dec: with 200+ groups swiping is a chore; Groups lists them all, with a search.
        FocusSurface(
            onClick = { listOpen = true },
            modifier = Modifier
                .padding(start = if (onPlaylists == null) 8.dp else 0.dp)
                .size(34.dp)
                .testTag("phone_groups_list"),
            container = Color.Transparent,
            focusedContainer = Color.White.copy(alpha = 0.14f),
            shape = CircleShape,
            scale = 1f,
        ) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Icon(Icons.AutoMirrored.Rounded.List, contentDescription = t("Groups"), tint = Color.White.copy(alpha = 0.85f), modifier = Modifier.size(20.dp))
            }
        }
        LazyRow(
            state = state,
            modifier = Modifier.weight(1f).testTag("phone_group_chips"),
            contentPadding = PaddingValues(start = 4.dp, end = 16.dp, top = 2.dp, bottom = 2.dp),
            horizontalArrangement = Arrangement.spacedBy(14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            itemsIndexed(entries) { i, e ->
                val isSelected = i == selectedIndex
                val label = when (e) {
                    is GroupEntry.Pick -> e.label + (e.count?.takeIf { counts }?.let { " $it" } ?: "")
                    is GroupEntry.SwitchPlaylist -> tf("Playlist: %s", e.playlist.name)
                    is GroupEntry.Header -> e.playlist?.name ?: t("All playlists") // sections are only in the sheet
                }
                UnderlineTab(label, isSelected) { when (e) { is GroupEntry.Pick -> onPick(e.category); is GroupEntry.SwitchPlaylist -> onSwitch(e.playlist); is GroupEntry.Header -> Unit } }
            }
        }
    }
}

/**
 * The Live screen's playlist, between the video and Channels · This channel · TV guide (owner, 15 Dec: it hid among
 * the groups, and only on Channels): its name; a tap lists the playlists.
 */
@Composable
fun PlaylistSwitcher(name: String, onClick: () -> Unit) {
    // Compact 34dp switcher with subtle border matching Concept A's hairline tabs.
    FocusSurface(
        onClick = onClick,
        modifier = Modifier
            .height(34.dp)
            .widthIn(max = 150.dp)
            .border(0.75.dp, Color.White.copy(alpha = 0.10f), Tokens.PillShape)
            .testTag("phone_playlist_chip"),
        container = Color.White.copy(alpha = 0.05f),
        focusedContainer = Color.White.copy(alpha = 0.16f),
        shape = Tokens.PillShape,
        scale = 1f,
    ) {
        Row(Modifier.align(Alignment.Center).padding(start = 10.dp, end = 6.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            Icon(Icons.Rounded.PlaylistPlay, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
            Text(name, modifier = Modifier.weight(1f, fill = false), maxLines = 1, overflow = TextOverflow.Ellipsis, style = TextStyle(color = Color.White, fontSize = Tokens.CaptionSize, fontWeight = FontWeight.Medium))
            Icon(Icons.Rounded.ExpandMore, contentDescription = t("Playlists"), tint = Color.White.copy(alpha = 0.72f), modifier = Modifier.size(16.dp))
        }
    }
}

/** The phone's playlist chooser (GitHub #70): every enabled playlist, the active one ticked. */
@Composable
fun PlaylistPicker(playlists: List<PlaylistEntity>, activeId: Long?, onPick: (PlaylistEntity) -> Unit, onDismiss: () -> Unit) {
    app.tiviate.ui.player.ChoiceDialog(
        t("Playlists"),
        playlists.filter { it.enabled }.map { p -> app.tiviate.ui.player.Choice(p.name, p.id == activeId) { onDismiss(); if (p.id != activeId) onPick(p) } },
        tag = "playlist_picker", onDismiss = onDismiss,
    )
}

/** Minimalist hairline underline tab (Concept A): borderless text with a 2dp active bottom indicator. */
@Composable
private fun UnderlineTab(label: String, selected: Boolean, modifier: Modifier = Modifier, onClick: () -> Unit) {
    FocusSurface(
        onClick = onClick,
        modifier = modifier,
        container = Color.Transparent,
        focusedContainer = Color.White.copy(alpha = 0.08f),
        shape = RoundedCornerShape(6.dp),
        scale = 1f,
    ) {
        Column(
            Modifier.width(androidx.compose.foundation.layout.IntrinsicSize.Max).padding(horizontal = 2.dp, vertical = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text(
                label,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                style = TextStyle(
                    color = if (selected) Color.White else Color.White.copy(alpha = 0.62f),
                    fontSize = Tokens.CaptionSize,
                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                ),
            )
            Box(
                Modifier
                    .fillMaxWidth()
                    .height(2.dp)
                    .background(if (selected) Tokens.Cyan else Color.Transparent, Tokens.PillShape),
            )
        }
    }
}

/** A frosted glass chip; kept compact (32dp) with single border for any remaining callers. */
@Composable
private fun Pill(label: String, selected: Boolean, modifier: Modifier = Modifier, onClick: () -> Unit) {
    FocusSurface(
        onClick = onClick,
        modifier = modifier
            .height(32.dp)
            .nuvioCardGlass(
                shape = Tokens.PillShape,
                tint = if (selected) Color.White.copy(alpha = 0.88f) else Color.White.copy(alpha = 0.06f),
                fallback = if (selected) Color(0xFFF2F2F7) else Color(0xFF1C1C1E).copy(alpha = 0.72f),
                blurRadius = 12.dp,
            ),
        container = Color.Transparent,
        focusedContainer = if (selected) Color.White.copy(alpha = 0.84f) else Color.White.copy(alpha = 0.20f),
        shape = Tokens.PillShape,
        scale = 1f,
    ) {
        Text(
            label, maxLines = 1, overflow = TextOverflow.Ellipsis,
            modifier = Modifier.align(Alignment.Center).padding(horizontal = 12.dp),
            style = TextStyle(color = if (selected) Color.Black else Color.White, fontSize = Tokens.CaptionSize, fontWeight = FontWeight.SemiBold),
        )
    }
}

/** One of the playing channel's own choices in [ViewChips] (Audio, Subtitles, Quality). */
data class ChannelAction(val label: String, val tag: String, val onClick: () -> Unit)

/**
 * The row below the video: the playlist, This channel and the playing channel's own choices, then search.
 * GitHub #190 (trmdi): Channels and TV guide here did what the bottom bar's Live and TV guide do; the row now holds what
 * is about the channel playing. Ask Tiviate (discussion #189) is in the bottom bar.
 */
@Composable
fun ViewChips(
    selected: PhoneView, leading: (@Composable () -> Unit)? = null, actions: List<ChannelAction> = emptyList(),
    onSearch: (() -> Unit)? = null,
) {
    // Primary controls stay in a proportional row so they never clip. Overflow channel actions move to a sheet.
    val inlineActions = if (leading == null) actions.take(2) else emptyList()
    val overflowActions = if (leading == null) actions.drop(2) else actions
    var showMore by remember { mutableStateOf(false) }
    if (showMore) {
        androidx.compose.ui.window.Dialog(
            onDismissRequest = { showMore = false },
            properties = androidx.compose.ui.window.DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false),
        ) {
            app.tiviate.ui.components.BottomSheet({ showMore = false }, "phone_more_actions_sheet") {
                Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(t("Channel controls"), style = TextStyle(color = Tokens.Text, fontSize = Tokens.HeadingSize, fontWeight = FontWeight.SemiBold))
                    actions.forEach { a ->
                        app.tiviate.ui.components.ActionButton(
                            a.label,
                            { showMore = false; a.onClick() },
                            modifier = Modifier.fillMaxWidth(),
                            tag = if (a in inlineActions) "${a.tag}_more" else a.tag,
                        )
                    }
                }
            }
        }
    }
    Column(Modifier.fillMaxWidth().background(Color.Transparent)) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 2.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            leading?.invoke()
            Row(
                Modifier.weight(1f).horizontalScroll(androidx.compose.foundation.rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                // A second tap goes back to the channels.
                UnderlineTab(t("This channel"), selected == PhoneView.PROGRAMMES, Modifier.testTag("phone_view_programmes")) {
                    if (selected == PhoneView.PROGRAMMES) PhoneHomeView.current = PhoneView.CHANNELS else PhoneHomeView.showProgrammes(null)
                }
                inlineActions.forEach { a ->
                    FocusSurface(
                        onClick = a.onClick,
                        modifier = Modifier
                            .height(32.dp)
                            .border(1.dp, Tokens.Cyan.copy(alpha = 0.48f), Tokens.PillShape)
                            .testTag(a.tag),
                        container = Tokens.Cyan.copy(alpha = 0.08f),
                        focusedContainer = Tokens.Cyan.copy(alpha = 0.22f),
                        shape = Tokens.PillShape,
                        scale = 1f,
                    ) {
                        Text(
                            a.label,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.align(Alignment.Center).padding(horizontal = 12.dp),
                            style = TextStyle(color = Tokens.Text, fontSize = Tokens.CaptionSize, fontWeight = FontWeight.Medium),
                        )
                    }
                }
            }
            if (overflowActions.isNotEmpty()) {
                RoundIcon(Icons.Rounded.Tune, t("More channel controls"), "phone_more_actions_button") { showMore = true }
            }
            // Owner, 15 Dec: finding a channel right here, the video still playing above.
            if (onSearch != null) RoundIcon(Icons.Rounded.Search, t("Search"), "phone_channel_search", onSearch)
        }
        Box(Modifier.fillMaxWidth().height(1.dp).background(Color.White.copy(alpha = 0.08f)))
    }
}

/** A compact 34 dp round icon button matching Concept A's hairline tabs. */
@Composable
private fun RoundIcon(icon: androidx.compose.ui.graphics.vector.ImageVector, label: String, tag: String, onClick: () -> Unit) {
    FocusSurface(
        onClick = onClick,
        modifier = Modifier
            .size(34.dp)
            .border(0.5.dp, Color.White.copy(alpha = 0.12f), CircleShape)
            .testTag(tag),
        container = Color.Transparent,
        focusedContainer = Color.White.copy(alpha = 0.16f),
        shape = CircleShape,
        scale = 1f,
    ) { Icon(icon, contentDescription = label, tint = Tokens.Text, modifier = Modifier.align(Alignment.Center).size(19.dp)) }
}

/** The Live screen's channel search, in place of Channels · This channel · TV guide: the field, and ✕ to close it. */
@Composable
fun ChannelSearchBar(query: String, onQuery: (String) -> Unit, onClose: () -> Unit) {
    val field = remember { androidx.compose.ui.focus.FocusRequester() }
    androidx.compose.runtime.LaunchedEffect(Unit) { app.tiviate.ui.player.focusSoon(field) }
    Row(Modifier.fillMaxWidth().background(Tokens.Background).padding(horizontal = 12.dp, vertical = 4.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.weight(1f)) {
            app.tiviate.ui.components.TvTextField(
                "", query, onQuery, Modifier.fillMaxWidth().focusRequester(field), tag = "phone_channel_search_field", hint = t("Channel name"),
                keyboardType = androidx.compose.ui.text.input.KeyboardType.Text, clearable = true, pill = true, leadingIcon = Icons.Rounded.Search,
            )
        }
        RoundIcon(Icons.Rounded.Close, t("Close"), "phone_channel_search_close", onClose)
    }
}

/** Every group one under the other, with a search at the top, in a sheet over most of the screen (report #151). */
@Composable
private fun GroupsSheet(
    entries: List<GroupEntry>, selected: Category, counts: Boolean,
    onPick: (Category) -> Unit, onSwitch: (PlaylistEntity) -> Unit, onManage: (() -> Unit)? = null, onDismiss: () -> Unit,
) {
    var query by remember { mutableStateOf("") }
    // Playlists as sections: a tap on the open one closes it, and opens it again.
    val tree = entries.any { it is GroupEntry.Header }
    var open by remember { mutableStateOf(true) }
    fun label(e: GroupEntry) = when (e) {
        is GroupEntry.Pick -> e.label
        is GroupEntry.SwitchPlaylist -> if (tree) e.playlist.name else tf("Playlist: %s", e.playlist.name)
        is GroupEntry.Header -> e.playlist?.name ?: t("All playlists")
    }
    // A search looks through every group, without the section titles.
    val shown = remember(entries, query, open) {
        if (query.isBlank()) (if (open) entries else app.tiviate.ui.guide.closeSection(entries))
        else entries.filter { it !is GroupEntry.Header && label(it).contains(query.trim(), ignoreCase = true) }
    }
    // Its own window over the whole screen: drawn in the list below the video, it covered only half the screen.
    androidx.compose.ui.window.Dialog(onDismiss, androidx.compose.ui.window.DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)) {
    app.tiviate.ui.components.BottomSheet(onDismiss, "phone_groups_dialog") {
        Column(Modifier.fillMaxHeight(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(t("Groups"), modifier = Modifier.weight(1f), style = TextStyle(color = Tokens.Text, fontSize = Tokens.HeadingSize, fontWeight = FontWeight.SemiBold))
                onManage?.let { manage ->
                    FocusSurface(onClick = manage, container = Color.Transparent, shape = Tokens.SmallShape, scale = 1f, modifier = Modifier.testTag("phone_groups_manage")) {
                        Text(t("Manage groups"), modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp), style = TextStyle(color = Tokens.Cyan, fontSize = Tokens.CaptionSize, fontWeight = FontWeight.SemiBold))
                    }
                }
            }
            app.tiviate.ui.components.TvTextField(
                t("Search"), query, { query = it }, tag = "phone_groups_search",
                keyboardType = androidx.compose.ui.text.input.KeyboardType.Text, imeAction = androidx.compose.ui.text.input.ImeAction.Search, clearable = true,
            )
            if (shown.isEmpty()) Text(tf("Nothing found for “%s”", query.trim()), style = TextStyle(color = Tokens.TextSecondary, fontSize = Tokens.BodySize))
            androidx.compose.foundation.lazy.LazyColumn(Modifier.weight(1f).fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                items(shown.size) { i ->
                    val e = shown[i]
                    if (e is GroupEntry.Header && e.playlist == null) {
                        Text(label(e), modifier = Modifier.padding(start = 16.dp, top = 6.dp).testTag("phone_groups_header_all"),
                            style = TextStyle(color = Tokens.TextSecondary, fontSize = Tokens.CaptionSize, fontWeight = FontWeight.SemiBold))
                        return@items
                    }
                    val isSelected = e is GroupEntry.Pick && e.category == selected
                    val count = (e as? GroupEntry.Pick)?.count?.takeIf { counts }
                    val section = tree && query.isBlank() && e !is GroupEntry.Pick
                    FocusSurface(
                        onClick = {
                            when (e) {
                                is GroupEntry.Pick -> onPick(e.category)
                                is GroupEntry.SwitchPlaylist -> onSwitch(e.playlist)
                                is GroupEntry.Header -> open = !open
                            }
                        },
                        // A section's groups sit a little in from its title.
                        modifier = Modifier.padding(start = if (tree && query.isBlank() && e is GroupEntry.Pick) 16.dp else 0.dp).fillMaxWidth()
                            .testTag(if (e is GroupEntry.Header) "phone_groups_header_${e.playlist?.id}" else "choice_${label(e)}"),
                        scale = 1f,
                    ) {
                        Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                            Text(label(e), modifier = Modifier.weight(1f), maxLines = 2, overflow = TextOverflow.Ellipsis,
                                style = TextStyle(color = if (isSelected) Tokens.Cyan else Tokens.Text, fontSize = Tokens.BodySize, fontWeight = if (isSelected || section) FontWeight.SemiBold else FontWeight.Normal))
                            count?.let { Text("$it", style = TextStyle(color = Tokens.TextSecondary, fontSize = Tokens.CaptionSize)) }
                            if (isSelected) Text("  ✓", style = TextStyle(color = Tokens.Cyan, fontSize = Tokens.BodySize, fontWeight = FontWeight.Bold))
                            // ^ open, v closed (the others open by switching to them).
                            if (section) Icon(
                                if (e is GroupEntry.Header && open) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                                contentDescription = null, tint = Tokens.TextSecondary, modifier = Modifier.size(22.dp),
                            )
                        }
                    }
                }
            }
        }
    }
    }
}

/** Report 429: "Always open channels in another player" on phones too (the TV guide and player already did); else [tune]. */
internal fun watchOrHandOver(context: android.content.Context, settings: app.tiviate.data.AppSettings, ch: app.tiviate.data.db.ChannelEntity, tune: () -> Unit) {
    if (!settings.alwaysExternalPlayer) return tune()
    if (!app.tiviate.player.ExternalPlayer.open(context, ch.streamUrl, ch.name, useRemembered = true)) {
        android.widget.Toast.makeText(context, app.tiviate.ui.t("No other video player is installed"), android.widget.Toast.LENGTH_LONG).show()
    }
}
