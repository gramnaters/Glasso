package app.tiviate.ui.library

import app.tiviate.ui.components.ActionButton
import app.tiviate.ui.components.FocusRoom
import app.tiviate.ui.components.FocusSurface
import app.tiviate.ui.components.RemoteImage
import app.tiviate.ui.components.Spinner
import app.tiviate.ui.components.roomForFocus
import app.tiviate.ui.components.usesBottomSheets
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.tv.material3.Icon
import androidx.tv.material3.Text
import app.tiviate.core.meta.TmdbPerson
import app.tiviate.data.db.MovieEntity
import app.tiviate.data.db.SeriesEntity
import app.tiviate.ui.LocalGraph
import app.tiviate.ui.LocalNavigator
import app.tiviate.ui.Screen
import app.tiviate.ui.player.focusSoon
import app.tiviate.ui.t
import app.tiviate.ui.theme.Tokens
import kotlinx.coroutines.CancellationException

private data class PersonLoad(val done: Boolean, val person: TmdbPerson? = null, val failed: Boolean = false)
private data class CreditsLoad(val done: Boolean, val items: List<Any> = emptyList())

/** Someone from a title's cast (TMDB): photo, name, a short biography and their films and series in the playlist. */
@Composable
fun PersonScreen(playlistId: Long, personId: Long) {
    val graph = LocalGraph.current
    val nav = LocalNavigator.current
    val phone = usesBottomSheets()
    var attempt by remember { mutableIntStateOf(0) }
    val personState by produceState(PersonLoad(done = false), personId, attempt) {
        value = PersonLoad(done = false)
        value = try {
            val loaded = graph.meta.person(personId)
            PersonLoad(done = true, person = loaded, failed = loaded == null)
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            PersonLoad(done = true, failed = true)
        }
    }
    val p = personState.person
    val creditsState by produceState(CreditsLoad(done = false), p, playlistId) {
        if (p == null) {
            value = CreditsLoad(done = false)
        } else {
            value = CreditsLoad(done = false)
            val found = runCatching { graph.library.findInLibrary(playlistId, p.credits) }.getOrDefault(emptyList())
            value = CreditsLoad(done = true, items = found)
        }
    }
    val inPlaylist = creditsState.items
    val first = remember { FocusRequester() }
    LaunchedEffect(inPlaylist.isNotEmpty()) { if (inPlaylist.isNotEmpty()) focusSoon(first) }
    val backLabel = t("Back")
    val hMargin = if (phone) 16.dp else Tokens.SafeMargin

    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = hMargin, vertical = if (phone) 16.dp else Tokens.SafeMargin)
            .padding(bottom = if (phone) 24.dp else 0.dp)
            .testTag("person_screen"),
        verticalArrangement = Arrangement.spacedBy(18.dp),
    ) {
        if (phone) {
            FocusSurface(
                onClick = { nav.back() },
                modifier = Modifier.size(48.dp).testTag("person_back").semantics { contentDescription = backLabel },
                container = Tokens.Surface, shape = CircleShape, scale = 1f,
            ) {
                Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = null, tint = Tokens.Text, modifier = Modifier.align(Alignment.Center).size(22.dp))
            }
        }
        when {
            !personState.done -> Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Spinner(24.dp)
                Text(t("Loading…"), style = TextStyle(color = Tokens.TextSecondary, fontSize = Tokens.BodySize))
            }
            p == null || personState.failed -> Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(t("Couldn't load details for this person."), modifier = Modifier.testTag("person_error"), style = TextStyle(color = Tokens.Danger, fontSize = Tokens.BodySize))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    ActionButton(t("Try again"), { attempt++ }, tag = "person_retry")
                    ActionButton(t("Back"), { nav.back() }, tag = "person_error_back")
                }
            }
            else -> {
                Row(horizontalArrangement = Arrangement.spacedBy(if (phone) 16.dp else 24.dp)) {
                    Box(Modifier.width(if (phone) 96.dp else 140.dp).aspectRatio(2f / 3f).clip(Tokens.SmallShape).background(Tokens.Raised)) {
                        RemoteImage(graph.meta.image(p.photo, "w185"), Modifier.fillMaxSize())
                    }
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(p.name, style = TextStyle(color = Tokens.Text, fontSize = Tokens.TitleSize, fontWeight = FontWeight.SemiBold))
                        p.biography?.takeIf { it.isNotBlank() }?.let {
                            Text(it, maxLines = if (phone) 12 else 8, overflow = TextOverflow.Ellipsis, style = TextStyle(color = Tokens.Text, fontSize = Tokens.BodySize))
                        }
                    }
                }
                Text(t("In your playlist"), style = TextStyle(color = Tokens.Text, fontSize = Tokens.BodySize, fontWeight = FontWeight.SemiBold))
                when {
                    !creditsState.done -> Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Spinner(20.dp)
                        Text(t("Loading…"), style = TextStyle(color = Tokens.TextSecondary, fontSize = Tokens.BodySize))
                    }
                    inPlaylist.isEmpty() -> Text(t("None of their films or series are in this playlist."), style = TextStyle(color = Tokens.TextSecondary, fontSize = Tokens.BodySize))
                    else -> LazyRow(Modifier.roomForFocus(), contentPadding = FocusRoom, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        itemsIndexed(
                            inPlaylist,
                            key = { _, item -> if (item is MovieEntity) "m${item.streamId}" else "s${(item as SeriesEntity).seriesId}" },
                            contentType = { _, item -> if (item is MovieEntity) "movie" else "series" },
                        ) { i, item ->
                            val modifier = if (i == 0) Modifier.focusRequester(first) else Modifier
                            Box(modifier) {
                                when (item) {
                                    is MovieEntity -> PosterCard(item.name, item.poster, "person_item_$i", width = 110.dp) { nav.push(Screen.MovieDetails(playlistId, item.streamId)) }
                                    is SeriesEntity -> PosterCard(item.name, item.cover, "person_item_$i", width = 110.dp) { nav.push(Screen.SeriesDetails(playlistId, item.seriesId)) }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
