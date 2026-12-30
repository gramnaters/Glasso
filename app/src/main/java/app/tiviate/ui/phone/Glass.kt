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
    listOf(Color.White.copy(alpha = 0.10f), Color(0xFF111216).copy(alpha = 0.16f)),
)
private val GlassSheen = Brush.verticalGradient(
    listOf(Color.White.copy(alpha = 0.16f), Color.Transparent),
)

/** Shared HazeState provided by screens that float the frosted glass navigation capsule over scrolling content. */
val LocalHazeState = staticCompositionLocalOf<HazeState?> { null }

/** Real GPU backdrop blur style mirroring Morphe's GlassBackdrop.java (vivid frosted glass lift + subtle grain). */
val MorpheHazeStyle = HazeStyle(
    backgroundColor = Color(0xFF121216),
    tints = listOf(HazeTint(Color.White.copy(alpha = 0.10f)), HazeTint(Color(0xFF1C1E24).copy(alpha = 0.22f))),
    blurRadius = 22.dp,
    noiseFactor = 0.06f,
)

/** Applies live Haze backdrop blur when [state] is non-null. */
fun Modifier.morpheHaze(state: HazeState?, style: HazeStyle = MorpheHazeStyle): Modifier =
    if (state != null) this.hazeEffect(state = state, style = style) else this

/** True inside a frosted sheet on phone, where guide rows and tiles turn translucent so the glass shows through. */
val LocalGlassPanel = staticCompositionLocalOf { false }

/** The bottom panel on phone Home (channels, guide, programmes): translucent frosted glass sheet like Morphe YouTube. */
@Composable
fun Modifier.frostedPanel(corner: Dp = 28.dp): Modifier {
    val shape: Shape = remember(corner) { RoundedCornerShape(topStart = corner, topEnd = corner) }
    val fill = remember {
        Brush.verticalGradient(
            listOf(Color(0xFF282932).copy(alpha = 0.28f), Color(0xFF0E0F14).copy(alpha = 0.44f)),
        )
    }
    val sheen = remember {
        Brush.verticalGradient(
            listOf(Color.White.copy(alpha = 0.14f), Color.Transparent),
            startY = 0f,
            endY = 220f,
        )
    }
    val rim = remember {
        Brush.verticalGradient(
            listOf(Color.White.copy(alpha = 0.34f), Color.White.copy(alpha = 0.06f)),
        )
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
        Box(Modifier.size(width = 36.dp, height = 4.dp).background(Color.White.copy(alpha = 0.34f), CircleShape))
    }
}

/**
 * Draws a floating frosted capsule like Morphe's GlassCapsuleDrawable: soft shadow, light translucent tint
 * so live Haze blur shows clearly through, top sheen, outside-lit rim (bright at the ends), and dark inner bevel.
 */
@Composable
fun Modifier.glassCapsule(glow: Boolean = true): Modifier {
    val shell = remember { CircleShape }
    val rimScale = if (glow) 1f else 0.55f
    return this
        .shadow(10.dp, shell, clip = false, ambientColor = Color.Black.copy(alpha = 0.55f), spotColor = Color.Black.copy(alpha = 0.55f))
        .clip(shell)
        .drawBehind {
            val radius = size.height / 2f
            val corner = CornerRadius(radius, radius)
            // Subtle glass tint so live Haze backdrop blur remains clearly visible.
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
                color = Color.Black.copy(alpha = 0.32f * rimScale),
                topLeft = Offset(bevelInset, bevelInset),
                size = Size(size.width - bevelInset * 2f, size.height - bevelInset * 2f),
                cornerRadius = CornerRadius((radius - bevelInset).coerceAtLeast(0f), (radius - bevelInset).coerceAtLeast(0f)),
                style = Stroke(width = bevel),
            )
            // Rim lit from outside: brighter at the two rounded ends.
            val end = (radius / size.width).coerceAtMost(0.5f)
            val rimBright = Color.White.copy(alpha = (if (glow) 0.46f else 0.24f) * rimScale)
            val rimMiddle = Color.White.copy(alpha = (if (glow) 0.12f else 0.06f) * rimScale)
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
                        Color.White.copy(alpha = (if (glow) 0.30f else 0.16f) * rimScale),
                        Color.White.copy(alpha = (if (glow) 0.06f else 0.03f) * rimScale),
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
