package app.tiviate.ui.library

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.isImeVisible
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.Tv
import androidx.compose.material.icons.rounded.Search
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.sp
import app.tiviate.ui.components.ActionButton
import app.tiviate.ui.components.ListFocusRoom
import app.tiviate.ui.components.SkeletonBlock
import app.tiviate.ui.components.Spinner
import app.tiviate.ui.components.roomForFocus
import app.tiviate.ui.components.FocusRoom
import app.tiviate.ui.components.usesBottomSheets
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.paging.LoadState
import androidx.paging.Pager
import androidx.paging.PagingConfig
import androidx.paging.compose.collectAsLazyPagingItems
import androidx.paging.compose.itemKey
import androidx.tv.material3.Icon
import androidx.tv.material3.Text
import app.tiviate.core.xtream.XtreamDetails
import app.tiviate.data.AppSettings
import app.tiviate.data.db.MovieEntity
import app.tiviate.data.db.SeriesEntity
import app.tiviate.data.db.VodSort
import app.tiviate.ui.FormFactor
import app.tiviate.ui.LocalFormFactor
import app.tiviate.ui.LocalGraph
import app.tiviate.ui.LocalNavigator
import app.tiviate.ui.Screen
import app.tiviate.ui.components.FocusSurface
import app.tiviate.ui.components.RemoteImage
import app.tiviate.ui.components.TvTextField
import app.tiviate.ui.glass.nuvioBackdropSource
import app.tiviate.ui.glass.nuvioCardGlass
import app.tiviate.ui.phone.PhoneBottomBar
import app.tiviate.ui.phone.PhoneTab
import app.tiviate.ui.player.Choice
import app.tiviate.ui.player.ChoiceDialog
import app.tiviate.ui.player.focusSoon
import app.tiviate.ui.t
import app.tiviate.ui.tf
import app.tiviate.ui.theme.Tokens
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.flowOf

/**
 * "Show all" of a row: every film or series of a group (or all of them, or the most recently added films), as a
 * poster grid with group chips; on the TV, what the highlighted title is about beside it.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun LibraryAllScreen(series: Boolean, category: String?, all: Boolean, newestFirst: Boolean = false) {
    val graph = LocalGraph.current
    val nav = LocalNavigator.current
    val phone = usesBottomSheets()
    val settings by graph.settings.screenSettings.collectAsStateWithLifecycle(AppSettings())
    val shownPid by remember(settings.activePlaylistId) { graph.library.libraryPlaylist(settings.activePlaylistId) }.collectAsStateWithLifecycle(-1L)
    if (shownPid == -1L) {
        Box(Modifier.fillMaxSize().testTag("library_all_screen"), contentAlignment = Alignment.Center) { Spinner(36.dp) }
        return
    }
    // null: no playlist has films, so the one in use (its tabs say they're empty, and why).
    val pid = shownPid ?: settings.activePlaylistId ?: run {
        Box(Modifier.fillMaxSize().padding(if (phone) 16.dp else Tokens.SafeMargin).testTag("library_all_screen"), contentAlignment = Alignment.Center) {
            Text(t("No playlist selected."), style = TextStyle(color = Tokens.TextSecondary, fontSize = Tokens.BodySize))
        }
        return
    }
    val libraryGlass = app.tiviate.ui.glass.rememberNuvioBackdrop()
    var chosen by rememberSaveable { mutableStateOf(category) }
    var everything by rememberSaveable { mutableStateOf(all) }
    var sort by rememberSaveable { mutableStateOf(if (newestFirst) VodSort.NEWEST else VodSort.PROVIDER) }
    var pickingSort by remember { mutableStateOf(false) }
    var genre by rememberSaveable { mutableStateOf<String?>(null) }
    val categories by remember(pid, series) { if (series) graph.db.vod().seriesCategories(pid) else graph.db.vod().movieCategories(pid) }
        .collectAsStateWithLifecycle(emptyList())
    // Series genres, most common first ("Drama, Crime" counts for both).
    val genreValues by remember(pid, series) { if (series) graph.db.vod().seriesGenreValues(pid) else flowOf(emptyList()) }
        .collectAsStateWithLifecycle(emptyList())
    val genres = remember(genreValues) {
        genreValues.flatMap { it.split(',', '/', '|') }.map { it.trim() }.filter { it.isNotEmpty() }
            .groupingBy { it }.eachCount().entries.sortedByDescending { it.value }.take(20).map { it.key }
    }
    val sortNames = listOf(t("As listed"), t("Newest"), t("A–Z"), t("Rating"))
    val first = remember { FocusRequester() }
    LaunchedEffect(Unit) { focusSoon(first) }
    val hMargin = if (phone) 16.dp else Tokens.SafeMargin
    val backLabel = t("Back")
    androidx.compose.runtime.CompositionLocalProvider(app.tiviate.ui.glass.LocalNuvioBackdrop provides libraryGlass) {
    Box(Modifier.fillMaxSize().testTag("library_all_screen")) {
        Column(
            Modifier
                .fillMaxSize()
                .then(if (phone) Modifier.nuvioBackdropSource(libraryGlass) else Modifier)
                .padding(horizontal = hMargin)
                .padding(top = if (phone) 16.dp else Tokens.SafeMargin),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                if (phone) {
                    FocusSurface(
                        onClick = { nav.back() },
                        modifier = Modifier.size(48.dp).testTag("library_all_back").semantics { contentDescription = backLabel },
                        container = Tokens.Surface, shape = CircleShape, scale = 1f,
                    ) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = null, tint = Tokens.Text, modifier = Modifier.align(Alignment.Center).size(22.dp))
                    }
                } else {
                    Box(Modifier.size(46.dp).background(Color.White.copy(alpha = 0.08f), RoundedCornerShape(14.dp)), contentAlignment = Alignment.Center) {
                        Icon(
                            if (series) Icons.Rounded.Tv else Icons.Rounded.Movie,
                            contentDescription = null, tint = Tokens.Text, modifier = Modifier.size(24.dp),
                        )
                    }
                }
                Text(
                    if (everything) (if (series) t("Series") else t("Movies")) else chosen ?: t("Other"),
                    maxLines = 1, overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                    style = TextStyle(color = Tokens.Text, fontSize = if (phone) Tokens.TitleSize else 28.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = (-0.3).sp),
                )
            }
            LazyRow(Modifier.roomForFocus(), contentPadding = FocusRoom, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                item(key = "sort", contentType = "chip") {
                    Chip(tf("Sort: %s", sortNames[sort]), sort != VodSort.PROVIDER, "library_sort") { pickingSort = true }
                }
                item(key = "all", contentType = "chip") {
                    Chip(t("All"), everything && sort != VodSort.NEWEST, "library_cat_all", Modifier.focusRequester(first)) {
                        everything = true; chosen = null; if (sort == VodSort.NEWEST) sort = VodSort.PROVIDER
                    }
                }
                item(key = "manage", contentType = "chip") { Chip(t("Manage groups"), false, "library_manage_groups") { nav.push(Screen.ManageLibraryGroups(pid, series)) } }
                if (!series) item(key = "recent", contentType = "chip") { Chip(t("Recently added"), everything && sort == VodSort.NEWEST, "library_cat_recent") { everything = true; chosen = null; sort = VodSort.NEWEST } }
                items(categories, key = { "c:" + it.name }, contentType = { "chip" }) { c ->
                    Chip("${c.name ?: t("Other")}  ${c.count}", !everything && chosen == c.name, "library_cat_${c.name}") { everything = false; chosen = c.name }
                }
            }
            if (series && genres.isNotEmpty()) {
                LazyRow(Modifier.roomForFocus(), contentPadding = FocusRoom, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    item(key = "any", contentType = "chip") { Chip(t("Every genre"), genre == null, "library_genre_any") { genre = null } }
                    items(genres, key = { "g:$it" }, contentType = { "chip" }) { g -> Chip(g, genre == g, "library_genre_$g") { genre = if (genre == g) null else g } }
                }
            }
            LibraryGrid(pid, series, everything, chosen, search = "", sort = sort, genre = genre, modifier = Modifier.weight(1f))
        }
        if (phone && !WindowInsets.isImeVisible) {
            Box(Modifier.align(Alignment.BottomCenter).fillMaxWidth()) {
                PhoneBottomBar(if (series) PhoneTab.SERIES else PhoneTab.LIBRARY)
            }
        }
        if (pickingSort) {
            ChoiceDialog(
                t("Sort"),
                sortNames.mapIndexed { idx, name ->
                    Choice(name, idx == sort) { sort = idx; pickingSort = false }
                },
                tag = "library_sort_dialog",
                onDismiss = { pickingSort = false },
            )
            BackHandler { pickingSort = false }
        }
    }
    }
}

/** Posters of films or series (a group, all, a search), paged; on the TV with the highlighted title's details beside them. */
@Composable
internal fun LibraryGrid(
    pid: Long, series: Boolean, all: Boolean, category: String?, search: String, sort: Int, genre: String? = null, modifier: Modifier = Modifier,
    onSearching: (Boolean) -> Unit = {},
) {
    val graph = LocalGraph.current
    val nav = LocalNavigator.current
    val tv = LocalFormFactor.current == FormFactor.TV
    val phone = usesBottomSheets()
    // Collect ONLY the active Paging flow so the hidden tab's query is never launched.
    val movies = if (!series) {
        remember(pid, all, category, search, sort) {
            Pager(PagingConfig(pageSize = 60)) { graph.db.vod().movies(pid, all, category, search, sort) }.flow
        }.collectAsLazyPagingItems()
    } else null
    val shows = if (series) {
        remember(pid, all, category, search, sort, genre) {
            Pager(PagingConfig(pageSize = 60)) { graph.db.vod().series(pid, all, category, search, sort, genre) }.flow
        }.collectAsLazyPagingItems()
    } else null
    val newEpisodesList by remember(pid, series) {
        if (series) newEpisodesOf(graph, pid) else flowOf(emptyList())
    }.collectAsStateWithLifecycle(emptyList())
    val newEpisodes = remember(newEpisodesList) { newEpisodesList.toSet() }
    // The highlighted poster (a film or a series) and the films' details, fetched once each.
    var highlighted by remember { mutableStateOf<Any?>(null) }
    val filmDetails = remember(pid) { mutableStateMapOf<Long, XtreamDetails>() }
    val highlightedFilm = (highlighted as? MovieEntity)?.streamId
    LaunchedEffect(highlightedFilm) {
        val id = highlightedFilm ?: return@LaunchedEffect
        if (!tv || id in filmDetails) return@LaunchedEffect
        delay(300) // only the title the viewer stops on, not each one passed
        val playlist = graph.playlists.get(pid) ?: return@LaunchedEffect
        filmDetails[id] = graph.library.movieDetails(playlist, id)
    }
    fun focusOn(item: Any?) = { focused: Boolean -> if (focused) highlighted = item else if (highlighted == item) highlighted = null }
    val count = shows?.itemCount ?: movies?.itemCount ?: 0
    val refreshState = shows?.loadState?.refresh ?: movies?.loadState?.refresh
    val loading = refreshState is LoadState.Loading
    val failed = refreshState is LoadState.Error
    // A new search, nothing found yet: still looking, not yet "no titles" (the field shows its spinner). Only with
    // nothing shown: the database's writes (a sync) reload the list too, and the results stay meanwhile.
    val searching = search.isNotEmpty() && count == 0 && loading
    LaunchedEffect(searching) { onSearching(searching) }
    Column(modifier, verticalArrangement = Arrangement.spacedBy(12.dp)) {
        when {
            count == 0 && failed -> Column(Modifier.padding(vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(t("Couldn't load titles."), modifier = Modifier.testTag("library_grid_error"), style = TextStyle(color = Tokens.Danger, fontSize = Tokens.BodySize))
                ActionButton(t("Try again"), { shows?.retry() ?: movies?.retry() }, tag = "library_grid_retry")
            }
            count == 0 && !loading -> {
                val empty = if (search.isNotEmpty()) t("No titles match this search.") else t("Nothing here yet. Movies and series load after the channels; check again in a minute.")
                Text(empty, style = TextStyle(color = Tokens.TextSecondary, fontSize = Tokens.BodySize))
            }
        }
        val gridPadding = if (phone) PaddingValues(top = 8.dp, bottom = 104.dp) else ListFocusRoom
        Row(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(24.dp)) {
            LazyVerticalGrid(
                // Posters stay shorter than the grid, so a highlighted one never needs to scroll itself into view.
                columns = GridCells.Adaptive(if (phone) 104.dp else 130.dp),
                modifier = Modifier.weight(1f).testTag("library_grid"),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
                contentPadding = gridPadding,
            ) {
                if (count == 0 && loading) {
                    items(12, key = { "skel_$it" }, contentType = { "skeleton" }) {
                        SkeletonBlock(Modifier.fillMaxWidth().aspectRatio(2f / 3f), RoundedCornerShape(14.dp))
                    }
                } else if (series && shows != null) {
                    items(shows.itemCount, key = shows.itemKey { "s${it.seriesId}" }, contentType = { "series_poster" }) { i ->
                        val s = shows[i]
                        PosterCard(s?.name.orEmpty(), s?.cover, "library_item_$i", focusOn(s), newTag = s?.seriesId?.takeIf { it in newEpisodes }?.let { "library_new_$it" }) {
                            s?.let { nav.push(Screen.SeriesDetails(pid, it.seriesId)) }
                        }
                    }
                } else if (movies != null) {
                    items(movies.itemCount, key = movies.itemKey { "m${it.streamId}" }, contentType = { "movie_poster" }) { i ->
                        val m = movies[i]
                        PosterCard(m?.name.orEmpty(), m?.poster, "library_item_$i", focusOn(m)) { m?.let { nav.push(Screen.MovieDetails(pid, it.streamId)) } }
                    }
                }
            }
            if (tv) InfoPanel(highlighted, (highlighted as? MovieEntity)?.let { filmDetails[it.streamId] })
        }
    }
}

@Composable
internal fun SearchField(query: String, busy: Boolean = false, onChange: (String) -> Unit) =
    TvTextField(
        "", query, onChange, tag = "library_search", hint = t("Film or series name…"), keyboardType = KeyboardType.Text,
        clearable = true, pill = true, pasteable = false, leadingIcon = Icons.Rounded.Search, busy = busy,
    )

/** What the highlighted film or series is about (TV): name, year, genre, rating and the description. */
@Composable
private fun InfoPanel(item: Any?, film: XtreamDetails?) {
    Column(Modifier.width(300.dp).fillMaxHeight().testTag("library_info"), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        when (item) {
            is MovieEntity -> TitleInfo(item.name, filmParts(film ?: XtreamDetails()), film?.rating ?: item.rating, film?.plot, 12)
            is SeriesEntity -> TitleInfo(item.name, seriesParts(item), item.rating, item.plot, 12)
        }
    }
}

/** A title's name, its facts (year, genre, length), its rating and the start of its description. */
@Composable
internal fun TitleInfo(name: String, parts: List<String>, rating: String?, plot: String?, plotLines: Int, big: Boolean = false) {
    Text(
        name, maxLines = 2, overflow = TextOverflow.Ellipsis,
        style = if (big) TextStyle(color = Tokens.Text, fontSize = 36.sp, fontWeight = FontWeight.ExtraBold, lineHeight = 42.sp, letterSpacing = (-0.3).sp)
        else TextStyle(color = Tokens.Text, fontSize = Tokens.HeadingSize, fontWeight = FontWeight.SemiBold),
    )
    MetaLine(parts, rating)
    plot?.let { Text(it, maxLines = plotLines, overflow = TextOverflow.Ellipsis, style = TextStyle(color = Tokens.Text, fontSize = Tokens.BodySize)) }
}

/** Facts side by side with room between them, and the rating in a small pill (no dots or separators). */
@Composable
internal fun MetaLine(parts: List<String>, rating: String?, badges: List<Pair<String, String>> = emptyList()) {
    val shownRating = rating?.trim()?.takeIf { r -> r.isNotEmpty() && r.toDoubleOrNull()?.let { it > 0 } != false }
    if (parts.isEmpty() && shownRating == null && badges.isEmpty()) return
    // Wrapping onto a second line where the room ends (a phone's card): a squeezed pill broke its "★ 6.1" in two.
    androidx.compose.foundation.layout.FlowRow(horizontalArrangement = Arrangement.spacedBy(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp), itemVerticalAlignment = Alignment.CenterVertically) {
        parts.forEach { Text(it, maxLines = 1, softWrap = false, style = TextStyle(color = Tokens.TextSecondary, fontSize = Tokens.CaptionSize, fontWeight = FontWeight.Medium)) }
        shownRating?.let {
            Text(
                "★ $it", Modifier.background(Tokens.Raised, Tokens.PillShape).padding(horizontal = 10.dp, vertical = 3.dp), maxLines = 1, softWrap = false,
                style = TextStyle(color = Tokens.Cyan, fontSize = Tokens.CaptionSize, fontWeight = FontWeight.SemiBold),
            )
        }
        // IMDb / Rotten Tomatoes (with the viewer's keys).
        badges.forEach { (tag, text) ->
            Text(
                text, Modifier.testTag(tag).background(Tokens.Raised, Tokens.PillShape).padding(horizontal = 10.dp, vertical = 3.dp), maxLines = 1, softWrap = false,
                style = TextStyle(color = Tokens.Text, fontSize = Tokens.CaptionSize, fontWeight = FontWeight.SemiBold),
            )
        }
    }
}

internal fun filmParts(d: XtreamDetails) = listOfNotNull(d.year, d.genre, d.durationSec?.let { runtime(it) })

/** A film's or an episode's length: "1 h 32 min". */
internal fun runtime(seconds: Int): String = app.tiviate.ui.components.hoursMinutes((seconds + 30) / 60)

internal fun seriesParts(s: SeriesEntity) = listOfNotNull(s.year, s.genre)

@Composable
internal fun Chip(label: String, selected: Boolean, tag: String, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val glassTint = if (selected) Color.White.copy(alpha = 0.17f) else Color.White.copy(alpha = 0.075f)
    val glassFallback = if (selected) Tokens.Selected else Tokens.Surface
    FocusSurface(
        onClick = onClick,
        modifier = modifier
            .testTag(tag)
            .nuvioCardGlass(Tokens.PillShape, tint = glassTint, fallback = glassFallback, blurRadius = 16.dp, allowLiveLens = false),
        shape = Tokens.PillShape,
        scale = 1.04f,
        container = Color.Transparent,
        focusedContainer = Color.White.copy(alpha = 0.20f),
    ) {
        Text(label, modifier = Modifier.padding(horizontal = 16.dp, vertical = 9.dp), maxLines = 1, style = TextStyle(color = if (selected) Tokens.Cyan else Tokens.Text, fontSize = Tokens.CaptionSize, fontWeight = FontWeight.Medium))
    }
}

/**
 * Series with episodes added since the viewer last watched or opened them (the provider's dates), and followed series
 * ("Notify me") whose daily check found new ones.
 */
internal fun newEpisodesOf(graph: app.tiviate.AppGraph, pid: Long): kotlinx.coroutines.flow.Flow<List<Long>> =
    kotlinx.coroutines.flow.combine(graph.db.vod().seriesWithNewEpisodes(pid), app.tiviate.data.Follows.newSeries(graph.settings, pid)) { a, b -> (a + b).distinct() }

/** The "New episodes" mark on a series' picture. */
@Composable
internal fun NewEpisodesTag(tag: String, modifier: Modifier) {
    Text(
        t("New episodes"),
        modifier.padding(6.dp).background(Tokens.Cyan, Tokens.PillShape).padding(horizontal = 8.dp, vertical = 3.dp).testTag(tag),
        style = TextStyle(color = Tokens.Background, fontSize = Tokens.CaptionSize, fontWeight = FontWeight.SemiBold),
    )
}

/** A poster with its title under it; [newTag] marks a series with new episodes. [width] fixes its size in a row. */
@Composable
internal fun PosterCard(
    title: String, poster: String?, tag: String, onFocus: (Boolean) -> Unit = {}, newTag: String? = null, width: Dp? = null, rank: Int? = null,
    onClick: () -> Unit,
) {
    FocusSurface(
        onClick = onClick, modifier = (if (width != null) Modifier.width(width) else Modifier).testTag(tag).onFocusChanged { onFocus(it.hasFocus) },
        shape = androidx.compose.foundation.shape.RoundedCornerShape(14.dp), scale = 1.05f,
    ) {
        Column {
            Box(Modifier.fillMaxWidth().aspectRatio(2f / 3f).background(Tokens.Raised), contentAlignment = Alignment.Center) {
                Text(title.take(1), style = TextStyle(color = Tokens.TextSecondary, fontSize = Tokens.TitleSize))
                RemoteImage(poster, Modifier.fillMaxSize())
                // Top 10: its place, large, in the corner.
                if (rank != null) {
                    Text(
                        "$rank", Modifier.align(Alignment.BottomStart).padding(6.dp).background(Tokens.Background.copy(alpha = 0.85f), Tokens.SmallShape).padding(horizontal = 10.dp),
                        style = TextStyle(color = Tokens.Cyan, fontSize = Tokens.TitleSize, fontWeight = FontWeight.Bold),
                    )
                }
                if (newTag != null) NewEpisodesTag(newTag, Modifier.align(Alignment.TopStart))
            }
            Text(
                title, maxLines = if (width != null) 1 else 2, minLines = if (width != null) 1 else 2, overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(horizontal = 9.dp, vertical = 8.dp), style = TextStyle(color = Tokens.Text, fontSize = 13.sp, fontWeight = FontWeight.Medium),
            )
        }
    }
}
