package app.tiviate.ui.phone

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
import androidx.compose.ui.graphics.drawscope.Stroke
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
private val GlassFill = Brush.verticalGradient(
    listOf(Color(0xFF2C2D34).copy(alpha = 0.30f), Color(0xFF111216).copy(alpha = 0.42f)),
)
private val GlassSheen = Brush.verticalGradient(
    listOf(Color.White.copy(alpha = 0.09f), Color.Transparent),
)

/** Shared HazeState provided by screens that float the frosted glass navigation capsule over scrolling content. */
val LocalHazeState = staticCompositionLocalOf<HazeState?> { null }

/** Real GPU backdrop blur style mirroring Morphe's GlassBackdrop.java (vivid smoky frost). */
val MorpheHazeStyle = HazeStyle(
    backgroundColor = Color(0xFF111216),
    tints = listOf(HazeTint(Color(0xFF24252D).copy(alpha = 0.30f))),
    blurRadius = 26.dp,
    noiseFactor = 0.04f,
)

/** The Home sheet blurs the list/page copy behind its translucent Morphe-style tint. */
val MorphePanelHazeStyle = HazeStyle(
    backgroundColor = Color(0xFF0B1018),
    tints = listOf(HazeTint(Color(0xFF151922).copy(alpha = 0.20f))),
    blurRadius = 30.dp,
    noiseFactor = 0.05f,
)

/** Applies live Haze backdrop blur when [state] is non-null. */
fun Modifier.morpheHaze(state: HazeState?, style: HazeStyle = MorpheHazeStyle): Modifier =
    if (state != null) this.hazeEffect(state = state, style = style) else this

/** True inside a frosted sheet on phone, where guide rows and tiles turn translucent so the glass shows through. */
val LocalGlassPanel = staticCompositionLocalOf { false }

/**
 * The bottom panel on phone Home (channels, guide, programmes): Morphe's rounded glass sheet. Haze supplies
 * the real GPU blur of the scrolling content/page copy; the gradient is only the smoked tint, kept translucent
 * so the blur and rim read as glass instead of an opaque card.
 */
@Composable
fun Modifier.frostedPanel(corner: Dp = 28.dp): Modifier {
    val shape: Shape = remember(corner) { RoundedCornerShape(topStart = corner, topEnd = corner) }
    val haze = LocalHazeState.current
    val fill = remember {
        Brush.verticalGradient(
            listOf(Color(0xFF2A3040).copy(alpha = 0.24f), Color(0xFF0B0E16).copy(alpha = 0.42f)),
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
            listOf(Color.White.copy(alpha = 0.34f), Color.White.copy(alpha = 0.06f)),
        )
    }
    return this
        .clip(shape)
        .morpheHaze(haze, MorphePanelHazeStyle)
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
 * Draws a floating frosted capsule like Morphe's GlassCapsuleDrawable: soft shadow, smoky fill,
 * top sheen, outside-lit rim (bright at the ends), and the dark inner bevel that gives it thickness.
 */
@Composable
fun Modifier.glassCapsule(glow: Boolean = true): Modifier {
    val shell = remember { CircleShape }
    val rimScale = if (glow) 1f else 0.55f
    return this
        .shadow(8.dp, shell, clip = false, ambientColor = Color.Black.copy(alpha = 0.10f), spotColor = Color.Black.copy(alpha = 0.10f))
        .clip(shell)
        .drawBehind {
            val radius = size.height / 2f
            val corner = CornerRadius(radius, radius)
            // Smoky translucent fill, darker towards the bottom.
            drawRoundRect(
                brush = GlassFill,
                topLeft = Offset.Zero,
                size = size,
                cornerRadius = corner,
            )
            // Soft sheen from the top edge.
            drawRoundRect(
                brush = GlassSheen,
                topLeft = Offset.Zero,
                size = size,
                cornerRadius = corner,
            )
            // Dark line just inside the rim (the capsule's thickness).
            val rimWidth = 1.5.dp.toPx()
            val bevel = 1.dp.toPx()
            val bevelInset = rimWidth + bevel / 2f
            drawRoundRect(
                color = Color.Black.copy(alpha = 0.35f * rimScale),
                topLeft = Offset(bevelInset, bevelInset),
                size = Size(size.width - bevelInset * 2f, size.height - bevelInset * 2f),
                cornerRadius = CornerRadius((radius - bevelInset).coerceAtLeast(0f), (radius - bevelInset).coerceAtLeast(0f)),
                style = Stroke(width = bevel),
            )
            // Rim lit from outside: brighter at the two rounded ends.
            val end = (radius / size.width).coerceAtMost(0.5f)
            val rimBright = Color.White.copy(alpha = (if (glow) 0.50f else 0.28f) * rimScale)
            val rimMiddle = Color.White.copy(alpha = (if (glow) 0.12f else 0.07f) * rimScale)
            drawRoundRect(
                brush = Brush.horizontalGradient(
                    0f to rimBright,
                    end to rimMiddle,
                    (1f - end) to rimMiddle,
                    1f to rimBright,
                    startX = 0f,
                    endX = size.width,
                ),
                topLeft = Offset(rimWidth / 2f, rimWidth / 2f),
                size = Size(size.width - rimWidth, size.height - rimWidth),
                cornerRadius = CornerRadius((radius - rimWidth / 2f).coerceAtLeast(0f), (radius - rimWidth / 2f).coerceAtLeast(0f)),
                style = Stroke(width = rimWidth),
            )
            // Thin top-lit outline over the rim.
            val line = 1.dp.toPx()
            drawRoundRect(
                brush = Brush.verticalGradient(
                    listOf(
                        Color.White.copy(alpha = (if (glow) 0.30f else 0.17f) * rimScale),
                        Color.White.copy(alpha = (if (glow) 0.06f else 0.035f) * rimScale),
                    ),
                    startY = 0f,
                    endY = size.height,
                ),
                topLeft = Offset(line / 2f, line / 2f),
                size = Size(size.width - line, size.height - line),
                cornerRadius = CornerRadius((radius - line / 2f).coerceAtLeast(0f), (radius - line / 2f).coerceAtLeast(0f)),
                style = Stroke(width = line),
            )
        }
}
