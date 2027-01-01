package app.tiviate.ui.phone

import app.tiviate.ui.glass.nuvioNavGlass
import app.tiviate.ui.theme.ThemeState
import app.tiviate.ui.theme.Tokens
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.HazeStyle
import dev.chrisbanes.haze.HazeTint
import dev.chrisbanes.haze.hazeEffect

/**
 * Morphe-style frosted glass, copied from the shared glass UI in MorpheApp/morphe-patches:
 * real GPU backdrop blur via Haze (RenderEffect on Android 12+), smoky translucent fill, soft sheen
 * falling from the top, rim lit from outside (brighter at the rounded ends), dark bevel just inside
 * it and a soft shadow below.
 */

/** Shared HazeState provided by screens that float the frosted glass navigation capsule over scrolling content. */
val LocalHazeState = staticCompositionLocalOf<HazeState?> { null }

/** Real GPU backdrop blur style mirroring Morphe's GlassBackdrop.java (vivid smoky frost). */
val MorpheHazeStyle = HazeStyle(
    backgroundColor = Tokens.Surface,
    tints = listOf(HazeTint(Tokens.Raised.copy(alpha = 0.30f))),
    blurRadius = 26.dp,
    noiseFactor = 0.04f,
)

/** The Home sheet blurs the list/page copy behind its translucent Morphe-style tint. */
val MorphePanelHazeStyle = HazeStyle(
    backgroundColor = Tokens.Background,
    tints = listOf(HazeTint(Tokens.Surface.copy(alpha = 0.20f))),
    blurRadius = 30.dp,
    noiseFactor = 0.05f,
)

/** Applies live Haze backdrop blur when [state] is non-null. */
fun Modifier.morpheHaze(state: HazeState?, style: HazeStyle = MorpheHazeStyle): Modifier =
    if (state != null) this.hazeEffect(state = state, style = style) else this

/** True inside a frosted sheet on phone, where guide rows and tiles turn translucent so the glass shows through. */
val LocalGlassPanel = staticCompositionLocalOf { false }

/**
 * The bottom panel on phone Home (channels, guide, programmes): Morphe's rounded glass sheet.
 * Avoids attaching Haze over descendant hazeSource lists (which creates a self-sampling feedback
 * loop) and uses a translucent Tokens-derived glass gradient, sheen, and specular rim instead.
 */
@Composable
fun Modifier.frostedPanel(corner: Dp = 28.dp): Modifier {
    val shape: Shape = remember(corner) { RoundedCornerShape(topStart = corner, topEnd = corner) }
    val glassEnabled = ThemeState.glassUiEnabled
    val liquidEnabled = ThemeState.liquidGlassEnabled
    val glassStyle = ThemeState.glassStyle
    val transparencyFactor = 1f - ThemeState.transparency / 100f
    val alphaScale = when (glassStyle) {
        app.tiviate.data.GlassStyle.DARK -> 1.35f
        app.tiviate.data.GlassStyle.BALANCED -> 1.0f
        app.tiviate.data.GlassStyle.VIVID -> 0.82f
    }
    val surface = Tokens.Surface
    val raised = Tokens.Raised
    val background = Tokens.Background
    val outline = Tokens.Outline
    // Density matches nuvioSheetGlass/nuvioCardGlass so the home panel reads as the same material
    // as settings cards and sheets (the old 0.42/0.64 fill looked like fake see-through glass).
    val fill = remember(glassStyle, surface, raised, background, transparencyFactor) {
        Brush.verticalGradient(
            listOf(
                androidx.compose.ui.graphics.lerp(raised, Color.White, 0.04f)
                    .copy(alpha = (0.80f * alphaScale * transparencyFactor).coerceIn(0.22f, 0.97f)),
                background.copy(alpha = (0.92f * alphaScale * transparencyFactor).coerceIn(0.30f, 0.99f)),
            ),
        )
    }
    val staticFill = remember(glassStyle, surface, raised, background, transparencyFactor) {
        Brush.verticalGradient(
            listOf(
                raised.copy(alpha = (0.86f * alphaScale * transparencyFactor).coerceIn(0.38f, 0.96f)),
                background.copy(alpha = (0.94f * alphaScale * transparencyFactor).coerceIn(0.45f, 0.98f)),
            ),
        )
    }
    val sheen = remember {
        Brush.verticalGradient(
            listOf(Color.White.copy(alpha = 0.10f), Color.Transparent),
            startY = 0f,
            endY = 180f,
        )
    }
    val rim = remember {
        Brush.verticalGradient(
            listOf(Tokens.GlassRim, Color.White.copy(alpha = 0.05f)),
        )
    }
    if (!glassEnabled) {
        return this.clip(shape).background(surface, shape).border(1.dp, outline.copy(alpha = 0.7f), shape)
    }
    val apiSupportsLive = android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.S
    if (!liquidEnabled || !apiSupportsLive) {
        return this
            .clip(shape)
            .background(staticFill, shape)
            .background(sheen, shape)
            .border(1.dp, rim, shape)
    }
    return this
        .clip(shape)
        .background(fill, shape)
        .background(sheen, shape)
        .border(1.dp, rim, shape)
}

/** The small grab handle at the top of the frosted Home sheet. */
@Composable
fun PanelGrabber(modifier: Modifier = Modifier) {
    Box(
        modifier.fillMaxWidth().padding(top = 8.dp, bottom = 4.dp).testTag("phone_panel_grabber"),
        contentAlignment = Alignment.Center,
    ) {
        Box(Modifier.size(width = 36.dp, height = 4.dp).background(Color.White.copy(alpha = 0.30f), CircleShape))
    }
}

/**
 * Nuvio 1.1.0 liquid-glass navigation capsule. The Kyant backdrop supplies vibrancy, blur and
 * edge refraction; [nuvioNavGlass] also draws Nuvio's 0.75 dp top-lit rim.
 */
@Composable
fun Modifier.glassCapsule(glow: Boolean = true): Modifier = this.nuvioNavGlass(glow = glow)
