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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.material.icons.rounded.Check
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected as semanticsSelected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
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
import app.tiviate.ui.theme.ThemeState
import app.tiviate.ui.theme.Tokens
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map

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

private data class NavBarSettings(
    val guideOn: Boolean,
    val pid: Long?,
    val aiOn: Boolean,
    val navBarMode: String,
    val navGlassGlow: Boolean,
)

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
    val graph = app.tiviate.ui.LocalGraph.current
    val barSettings by remember(graph) {
        graph.settings.screenSettings.map {
            NavBarSettings(
                guideOn = it.guideScreen,
                pid = it.activePlaylistId,
                aiOn = it.aiService != app.tiviate.data.ai.AiService.OFF && it.assistantShown,
                navBarMode = it.navBarMode,
                navGlassGlow = it.navGlassGlow,
            )
        }.distinctUntilChanged()
    }.collectAsStateWithLifecycle(
        initialValue = graph.settings.latest.let {
            NavBarSettings(
                guideOn = it.guideScreen,
                pid = it.activePlaylistId,
                aiOn = it.aiService != app.tiviate.data.ai.AiService.OFF && it.assistantShown,
                navBarMode = it.navBarMode,
                navGlassGlow = it.navGlassGlow,
            )
        },
    )
    val mode = remember(barSettings.navBarMode) {
        runCatching { NavBarMode.valueOf(barSettings.navBarMode) }.getOrDefault(NavBarMode.ADAPTIVE)
    }
    val glow = barSettings.navGlassGlow
    val isClassic = mode == NavBarMode.CLASSIC
    val library by remember(graph, barSettings.pid) { graph.library.shownCount(barSettings.pid) }.collectAsStateWithLifecycle(initialValue = 0)
    val series by remember(graph, barSettings.pid) { graph.library.shownSeriesCount(barSettings.pid) }.collectAsStateWithLifecycle(initialValue = 0)
    val kids by remember(graph) { graph.profiles.kidsOn }.collectAsStateWithLifecycle(initialValue = false)
    LaunchedEffect(mode, glow) {
        NavBarPrefs.mode = mode
        NavBarPrefs.glassGlow = glow
    }

    val liveLabel = t("Live")
    val guideLabel = t("TV guide")
    val moviesLabel = t("Movies")
    val seriesLabel = t("Series")
    val askLabel = t("Ask Tiviate")
    val searchLabel = t("Search")
    val settingsLabel = t("Settings")
    val items = remember(selected, onHome, nav, barSettings.guideOn, barSettings.aiOn, kids, liveLabel, guideLabel, searchLabel, settingsLabel) {
        buildList {
            add(NavBarEntry(Icons.Rounded.LiveTv, liveLabel, selected == PhoneTab.LIVE, "tab_live") {
                PhoneHomeView.current = PhoneView.CHANNELS
                if (!onHome) nav.replaceAll(Screen.Player)
            })
            if (barSettings.guideOn || selected == PhoneTab.GUIDE) {
                add(NavBarEntry(Icons.Rounded.CalendarMonth, guideLabel, selected == PhoneTab.GUIDE, "tab_guide") {
                    PhoneHomeView.current = PhoneView.GUIDE
                    if (!onHome) nav.replaceAll(Screen.Player)
                })
            }
            add(NavBarEntry(Icons.Rounded.Search, searchLabel, selected == PhoneTab.SEARCH, "tab_search") {
                if (selected != PhoneTab.SEARCH) { nav.replaceAll(Screen.Player); nav.push(Screen.Search) }
            })
            add(NavBarEntry(Icons.Rounded.Settings, settingsLabel, selected == PhoneTab.SETTINGS, "tab_settings") {
                if (selected != PhoneTab.SETTINGS) { nav.replaceAll(Screen.Player); nav.push(Screen.Settings) }
            })
        }
    }

    val isCompact = mode == NavBarMode.COMPACT ||
        (mode == NavBarMode.ADAPTIVE && NavBarPrefs.compact)

    val barSpring = remember {
        spring<Dp>(
            dampingRatio = 0.78f,
            stiffness = Spring.StiffnessMediumLow,
        )
    }
    val bubbleSpring = remember {
        spring<Dp>(
            dampingRatio = 0.82f,
            stiffness = Spring.StiffnessMediumLow,
        )
    }
    val animEnabled = ThemeState.animations
    // Nuvio mock (.nuvio-pill-bar): 54dp capsule, 16dp side margins, 14dp above the gesture bar.
    val hPad by animateDpAsState(if (isCompact) 40.dp else 16.dp, if (animEnabled) barSpring else snap(), label = "navHPad")
    val barHeight by animateDpAsState(if (isCompact) 44.dp else 54.dp, if (animEnabled) barSpring else snap(), label = "navHeight")
    val barOffsetY by animateDpAsState(if (isCompact) 4.dp else 0.dp, if (animEnabled) barSpring else snap(), label = "navOffsetY")

    if (isClassic) {
        // Classic: sticky flat edge-to-edge bottom bar with ZERO glass hover/pill behind tabs.
        Column(Modifier.fillMaxWidth().background(Tokens.Surface).testTag("phone_bottom_bar")) {
            Box(Modifier.fillMaxWidth().height(1.dp).background(Tokens.Outline))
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
        Box(
            Modifier.fillMaxWidth().offset(y = barOffsetY).padding(start = hPad, end = hPad, top = 8.dp, bottom = 14.dp).testTag("phone_bottom_bar"),
            contentAlignment = Alignment.Center,
        ) {
            androidx.compose.foundation.layout.BoxWithConstraints(
                Modifier
                    .fillMaxWidth()
                    .height(barHeight)
                    .glassCapsule(glow),
            ) {
                // Morphe GlassCapsuleDrawable geometry (same as official Nuvio FloatingNavigationBar:
                // insetPx = 4.dp, bubble height = trackHeight - 8.dp): the active bubble sits 4dp
                // inside the capsule on every side, capped at 96dp wide. The Button-spacing setting
                // is the gap between slots, compressed so every slot keeps a >=48dp touch target.
                val tabCount = items.size.coerceAtLeast(1)
                val rawGap = ThemeState.navButtonSpacingDp.coerceIn(8, 96).dp
                val minSlot = 48.dp
                val gap = if (tabCount > 1) {
                    minOf(rawGap, ((maxWidth - minSlot * tabCount) / (tabCount - 1)).coerceAtLeast(0.dp))
                } else 0.dp
                val itemWidth = (maxWidth - gap * (tabCount - 1)) / tabCount
                val bubbleInset = app.tiviate.ui.theme.NuvioDesign.NavBubbleInset
                val bubbleWidth = (itemWidth - bubbleInset * 2).coerceAtMost(app.tiviate.ui.theme.NuvioDesign.BubbleMaxWidth)
                val bubbleHeight = barHeight - bubbleInset * 2
                val activeIndex = items.indexOfFirst { it.selected }
                if (activeIndex >= 0) {
                    val bubbleX by animateDpAsState(
                        targetValue = itemWidth * activeIndex + (itemWidth - bubbleWidth) / 2,
                        animationSpec = if (animEnabled) bubbleSpring else snap(),
                        label = "navActiveBubbleX",
                    )
                    // Nuvio mock (.nuvio-pill-tab.active): white 0.18 full-pill bubble, no rim.
                    Box(
                        Modifier
                            .align(Alignment.CenterStart)
                            .offset(x = bubbleX)
                            .size(width = bubbleWidth, height = bubbleHeight)
                            .background(Color.White.copy(alpha = app.tiviate.ui.theme.NuvioDesign.NavActiveBubbleAlpha), CircleShape),
                    )
                }
                Row(
                    Modifier.fillMaxWidth().fillMaxHeight(),
                    horizontalArrangement = Arrangement.spacedBy(gap),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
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
    val tint = if (selected) Tokens.Text else Tokens.TextSecondary
    FocusSurface(
        onClick = onClick,
        modifier = Modifier
            .weight(1f)
            .fillMaxHeight()
            .semantics {
                role = Role.Tab
                semanticsSelected = selected
            }
            .testTag(tag),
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
                modifier = Modifier.size(if (showLabel) 34.dp else 48.dp),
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
                        lineHeight = 16.sp,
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
    val entries = remember(all, onPlaylists, playlistsElsewhere) {
        if (onPlaylists != null || playlistsElsewhere) all.filter { it !is GroupEntry.SwitchPlaylist } else all
    }
    val sheet = remember(all, sections, playlists, activeId) { if (sections) app.tiviate.ui.guide.groupTree(all, playlists, activeId) else all }
    val counts = app.tiviate.ui.player.groupCountsShown()
    val state = rememberLazyListState()
    val selectedIndex = remember(entries, selected) { entries.indexOfFirst { it is GroupEntry.Pick && it.category == selected } }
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
        Modifier.fillMaxWidth().background(Color.Transparent),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        // Pinned before the groups: scrolling them to the open group never hides it.
        if (onPlaylists != null) {
            val name = playlistName ?: t("Playlists")
            NuvioPillChip(
                label = name,
                selected = false,
                modifier = Modifier.padding(start = 10.dp).widthIn(max = 150.dp).testTag("phone_playlist_chip"),
                trailingIcon = Icons.Rounded.ExpandMore,
                onClick = onPlaylists,
            )
        }
        // Report #151, owner 11 Dec: with 200+ groups swiping is a chore; Groups lists them all, with a search.
        // Nuvio mock: a visible 32dp chip circle inside the 48dp touch target.
        FocusSurface(
            onClick = { listOpen = true },
            modifier = Modifier
                .padding(start = if (onPlaylists == null) 4.dp else 0.dp)
                .size(48.dp)
                .testTag("phone_groups_list"),
            container = Color.Transparent,
            focusedContainer = Color.White.copy(alpha = 0.14f),
            shape = CircleShape,
            scale = 1f,
        ) {
            Box(
                Modifier.size(32.dp).background(Color.White.copy(alpha = app.tiviate.ui.theme.NuvioDesign.OVERLAY_CHIP), CircleShape)
                    .border(1.dp, Color.White.copy(alpha = app.tiviate.ui.theme.NuvioDesign.BORDER_CHIP), CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Icon(Icons.AutoMirrored.Rounded.List, contentDescription = t("Groups"), tint = Tokens.Text.copy(alpha = 0.85f), modifier = Modifier.size(15.dp))
            }
        }
        LazyRow(
            state = state,
            modifier = Modifier.weight(1f).testTag("phone_group_chips"),
            contentPadding = PaddingValues(start = 2.dp, end = 14.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            itemsIndexed(
                entries,
                key = { _, e -> groupEntryKey(e) },
                contentType = { _, e -> groupEntryContentType(e) },
            ) { i, e ->
                val isSelected = i == selectedIndex
                val label = when (e) {
                    is GroupEntry.Pick -> e.label + (e.count?.takeIf { counts }?.let { " $it" } ?: "")
                    is GroupEntry.SwitchPlaylist -> tf("Playlist: %s", e.playlist.name)
                    is GroupEntry.Header -> e.playlist?.name ?: t("All playlists") // sections are only in the sheet
                }
                // Nuvio mock (.nuvio-chip / .nuvio-chip.active): smoked pill, selected one solid white.
                NuvioPillChip(label, isSelected) { when (e) { is GroupEntry.Pick -> onPick(e.category); is GroupEntry.SwitchPlaylist -> onSwitch(e.playlist); is GroupEntry.Header -> Unit } }
            }
        }
    }
}

/**
 * The Nuvio mock's `.nuvio-chip`: a 12sp pill (999dp corner) with a white-0.06 fill and 0.10 hairline;
 * the selected one flips to solid white with near-black semibold text (`.nuvio-chip.active`).
 * The hit target stays >=48dp tall via [sizeIn] even though the visual pill is 30dp.
 */
@Composable
private fun NuvioPillChip(
    label: String,
    selected: Boolean,
    modifier: Modifier = Modifier,
    trailingIcon: ImageVector? = null,
    onClick: () -> Unit,
) {
    val d = app.tiviate.ui.theme.NuvioDesign
    FocusSurface(
        onClick = onClick,
        modifier = modifier.sizeIn(minWidth = 48.dp, minHeight = 48.dp).semantics {
            role = Role.Tab
            semanticsSelected = selected
        },
        container = Color.Transparent,
        focusedContainer = Color.White.copy(alpha = 0.10f),
        shape = RoundedCornerShape(50),
        scale = 1f,
    ) {
        Row(
            Modifier
                .align(Alignment.Center)
                .height(30.dp)
                .background(
                    if (selected) Color.White else Color.White.copy(alpha = d.OVERLAY_CHIP),
                    RoundedCornerShape(50),
                )
                .border(
                    1.dp,
                    if (selected) Color.White else Color.White.copy(alpha = d.BORDER_CHIP),
                    RoundedCornerShape(50),
                )
                .padding(horizontal = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp),
        ) {
            Text(
                label,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                style = TextStyle(
                    color = if (selected) d.TextOnWhite else Color.White.copy(alpha = 0.75f),
                    fontSize = 12.sp,
                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                ),
            )
            if (trailingIcon != null) {
                Icon(trailingIcon, contentDescription = null, tint = if (selected) d.TextOnWhite else Color.White.copy(alpha = 0.6f), modifier = Modifier.size(13.dp))
            }
        }
    }
}

private fun groupEntryKey(e: GroupEntry): String = when (e) {
    is GroupEntry.Pick -> "pick:${e.category}"
    is GroupEntry.SwitchPlaylist -> "pl:${e.playlist.id}"
    is GroupEntry.Header -> "hdr:${e.playlist?.id ?: -1L}"
}

private fun groupEntryContentType(e: GroupEntry): String = when (e) {
    is GroupEntry.Pick -> "pick"
    is GroupEntry.SwitchPlaylist -> "playlist"
    is GroupEntry.Header -> "header"
}

/**
 * The Live screen's playlist, between the video and Channels · This channel · TV guide (owner, 15 Dec: it hid among
 * the groups, and only on Channels): its name; a tap lists the playlists.
 */
@Composable
fun PlaylistSwitcher(name: String, onClick: () -> Unit) {
    // Visual 34dp switcher with subtle border matching Concept A's hairline tabs inside a 48dp hit target.
    FocusSurface(
        onClick = onClick,
        modifier = Modifier
            .heightIn(min = 48.dp)
            .widthIn(min = 48.dp, max = 160.dp)
            .testTag("phone_playlist_chip"),
        container = Color.Transparent,
        focusedContainer = Color.White.copy(alpha = 0.16f),
        shape = Tokens.PillShape,
        scale = 1f,
    ) {
        Row(
            Modifier
                .align(Alignment.Center)
                .height(34.dp)
                .background(Color.White.copy(alpha = 0.05f), Tokens.PillShape)
                .border(0.75.dp, Tokens.Outline, Tokens.PillShape)
                .padding(start = 10.dp, end = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Icon(Icons.Rounded.PlaylistPlay, contentDescription = null, tint = Tokens.Text, modifier = Modifier.size(16.dp))
            Text(name, modifier = Modifier.weight(1f, fill = false), maxLines = 1, overflow = TextOverflow.Ellipsis, style = TextStyle(color = Tokens.Text, fontSize = Tokens.CaptionSize, fontWeight = FontWeight.Medium))
            Icon(Icons.Rounded.ExpandMore, contentDescription = t("Playlists"), tint = Tokens.TextSecondary, modifier = Modifier.size(16.dp))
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
private fun UnderlineTab(label: String, selected: Boolean, modifier: Modifier = Modifier, trailing: String? = null, onClick: () -> Unit) {
    FocusSurface(
        onClick = onClick,
        modifier = modifier
            .sizeIn(minWidth = 48.dp, minHeight = 48.dp)
            .semantics {
                role = Role.Tab
                semanticsSelected = selected
            },
        container = Color.Transparent,
        focusedContainer = Color.White.copy(alpha = 0.08f),
        shape = RoundedCornerShape(6.dp),
        scale = 1f,
    ) {
        Column(
            Modifier
                .align(Alignment.Center)
                .width(androidx.compose.foundation.layout.IntrinsicSize.Max)
                .padding(horizontal = 2.dp, vertical = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            val textStyle = TextStyle(
                color = if (selected) Tokens.Text else Tokens.TextSecondary,
                fontSize = Tokens.CaptionSize,
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
            )
            if (trailing != null) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(label, modifier = Modifier.weight(1f, fill = false), maxLines = 1, overflow = TextOverflow.Ellipsis, style = textStyle)
                    Text(trailing, maxLines = 1, softWrap = false, style = textStyle)
                }
            } else {
                Text(label, maxLines = 1, overflow = TextOverflow.Ellipsis, style = textStyle)
            }
            Box(
                Modifier
                    .fillMaxWidth()
                    .height(2.dp)
                    .background(if (selected) Tokens.Cyan else Color.Transparent, Tokens.PillShape),
            )
        }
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
    val inlineActions = remember(actions, leading) { if (leading == null) actions.take(2) else emptyList() }
    val overflowActions = remember(actions, leading) { if (leading == null) actions.drop(2) else actions }
    var showMore by remember { mutableStateOf(false) }
    if (showMore) {
        androidx.compose.ui.window.Dialog(
            onDismissRequest = { showMore = false },
            properties = androidx.compose.ui.window.DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false),
        ) {
            app.tiviate.ui.components.BottomSheet({ showMore = false }, "phone_more_actions_sheet") {
                Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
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
            Modifier.fillMaxWidth().padding(horizontal = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            leading?.invoke()
            Row(
                Modifier.weight(1f).horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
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
                            .sizeIn(minWidth = 48.dp, minHeight = 48.dp)
                            .testTag(a.tag),
                        container = Color.Transparent,
                        focusedContainer = Color.White.copy(alpha = 0.14f),
                        shape = Tokens.PillShape,
                        scale = 1f,
                    ) {
                        Box(
                            Modifier
                                .align(Alignment.Center)
                                .height(32.dp)
                                .background(Color.White.copy(alpha = 0.08f), Tokens.PillShape),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                a.label,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.padding(horizontal = 12.dp),
                                style = TextStyle(color = Tokens.Text, fontSize = Tokens.CaptionSize, fontWeight = FontWeight.Medium),
                            )
                        }
                    }
                }
            }
            if (overflowActions.isNotEmpty()) {
                RoundIcon(Icons.Rounded.Tune, t("More channel controls"), "phone_more_actions_button") { showMore = true }
            }
            // Owner, 15 Dec: finding a channel right here, the video still playing above.
            if (onSearch != null) RoundIcon(Icons.Rounded.Search, t("Search"), "phone_channel_search", onSearch)
        }
        Box(Modifier.fillMaxWidth().height(1.dp).background(Tokens.Outline))
    }
}

/** A compact 34 dp round icon button matching Concept A's hairline tabs inside a 48 dp hit target. */
@Composable
private fun RoundIcon(icon: ImageVector, label: String, tag: String, onClick: () -> Unit) {
    FocusSurface(
        onClick = onClick,
        modifier = Modifier
            .size(48.dp)
            .testTag(tag),
        container = Color.Transparent,
        focusedContainer = Color.White.copy(alpha = 0.16f),
        shape = CircleShape,
        scale = 1f,
    ) {
        Box(
            Modifier.align(Alignment.Center).size(34.dp).border(0.5.dp, Tokens.Outline, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Icon(icon, contentDescription = label, tint = Tokens.Text, modifier = Modifier.size(19.dp))
        }
    }
}

/** The Live screen's channel search, in place of Channels · This channel · TV guide: the field, and ✕ to close it. */
@Composable
fun ChannelSearchBar(query: String, onQuery: (String) -> Unit, onClose: () -> Unit) {
    val field = remember { androidx.compose.ui.focus.FocusRequester() }
    LaunchedEffect(Unit) { app.tiviate.ui.player.focusSoon(field) }
    Row(Modifier.fillMaxWidth().background(Color.Transparent).padding(horizontal = 12.dp, vertical = 4.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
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
    val tree = remember(entries) { entries.any { it is GroupEntry.Header } }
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
    val listState = rememberLazyListState()
    LaunchedEffect(Unit) {
        val idx = shown.indexOfFirst { it is GroupEntry.Pick && it.category == selected }
        if (idx > 0) runCatching { listState.scrollToItem((idx - 2).coerceAtLeast(0)) }
    }
    // Its own window over the whole screen: drawn in the list below the video, it covered only half the screen.
    androidx.compose.ui.window.Dialog(onDismiss, androidx.compose.ui.window.DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)) {
    app.tiviate.ui.components.BottomSheet(onDismiss, "phone_groups_dialog") {
        Column(Modifier.fillMaxHeight(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(t("Groups"), modifier = Modifier.weight(1f), style = TextStyle(color = Tokens.Text, fontSize = Tokens.HeadingSize, fontWeight = FontWeight.SemiBold))
                onManage?.let { manage ->
                    FocusSurface(
                        onClick = manage,
                        container = Color.Transparent,
                        shape = Tokens.SmallShape,
                        scale = 1f,
                        modifier = Modifier.heightIn(min = 48.dp).testTag("phone_groups_manage"),
                    ) {
                        Text(t("Manage groups"), modifier = Modifier.align(Alignment.Center).padding(horizontal = 10.dp, vertical = 8.dp), style = TextStyle(color = Tokens.Cyan, fontSize = Tokens.CaptionSize, fontWeight = FontWeight.SemiBold))
                    }
                }
            }
            // Nuvio mock: clean 40dp pill search (smoked fill, hairline, search glyph, no paste box).
            app.tiviate.ui.components.TvTextField(
                t("Search"), query, { query = it }, tag = "phone_groups_search",
                hint = t("Search groups…"),
                keyboardType = androidx.compose.ui.text.input.KeyboardType.Text, imeAction = androidx.compose.ui.text.input.ImeAction.Search, clearable = true,
                pill = true, leadingIcon = Icons.Rounded.Search,
            )
            if (shown.isEmpty()) Text(tf("Nothing found for “%s”", query.trim()), style = TextStyle(color = Tokens.TextSecondary, fontSize = Tokens.BodySize))
            androidx.compose.foundation.lazy.LazyColumn(state = listState, modifier = Modifier.weight(1f).fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                itemsIndexed(
                    shown,
                    key = { _, e -> groupEntryKey(e) },
                    contentType = { _, e -> groupEntryContentType(e) },
                ) { _, e ->
                    if (e is GroupEntry.Header && e.playlist == null) {
                        Text(label(e), modifier = Modifier.padding(start = 16.dp, top = 6.dp).testTag("phone_groups_header_all"),
                            style = TextStyle(color = Tokens.TextSecondary, fontSize = Tokens.CaptionSize, fontWeight = FontWeight.SemiBold))
                        return@itemsIndexed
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
            // Nuvio mock: rows are rounded-2xl; the selected one lifts to white 0.12 with a 0.16 hairline.
            modifier = Modifier
                .padding(start = if (tree && query.isBlank() && e is GroupEntry.Pick) 16.dp else 0.dp)
                .fillMaxWidth()
                .heightIn(min = 48.dp)
                .then(
                    if (isSelected) {
                        Modifier.border(1.dp, Color.White.copy(alpha = app.tiviate.ui.theme.NuvioDesign.BORDER_ROW_SELECTED), RoundedCornerShape(16.dp))
                    } else Modifier,
                )
                .semantics { if (isSelected) semanticsSelected = true }
                .testTag(if (e is GroupEntry.Header) "phone_groups_header_${e.playlist?.id}" else "choice_${label(e)}"),
            container = if (isSelected) Color.White.copy(alpha = app.tiviate.ui.theme.NuvioDesign.OVERLAY_ROW) else Color.Transparent,
            focusedContainer = Color.White.copy(alpha = 0.14f),
            shape = RoundedCornerShape(16.dp),
            scale = 1f,
        ) {
            Row(Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(label(e), modifier = Modifier.weight(1f), maxLines = 2, overflow = TextOverflow.Ellipsis,
                    style = TextStyle(color = if (isSelected) Tokens.Text else Tokens.Text.copy(alpha = 0.85f), fontSize = Tokens.BodySize, fontWeight = if (isSelected || section) FontWeight.SemiBold else FontWeight.Normal))
                count?.let { Text("$it", style = TextStyle(color = Tokens.TextSecondary, fontSize = Tokens.CaptionSize)) }
                if (isSelected) Icon(Icons.Rounded.Check, contentDescription = null, tint = Tokens.Text, modifier = Modifier.size(16.dp))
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
