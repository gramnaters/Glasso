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
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.isSpecified
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.GraphicsLayerScope
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawscope.ContentDrawScope
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.findRootCoordinates
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.layout.positionOnScreen
import androidx.compose.ui.node.DrawModifierNode
import androidx.compose.ui.node.GlobalPositionAwareModifierNode
import androidx.compose.ui.node.ModifierNodeElement
import androidx.compose.ui.node.invalidateDraw
import androidx.compose.ui.node.requireDensity
import androidx.compose.ui.platform.InspectorInfo
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.kyant.backdrop.Backdrop
import com.kyant.backdrop.drawBackdrop
import com.kyant.backdrop.effects.blur
import com.kyant.backdrop.effects.lens
import com.kyant.backdrop.effects.vibrancy
import com.kyant.backdrop.highlight.Highlight
import com.kyant.backdrop.shadow.Shadow
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.HazeStyle
import dev.chrisbanes.haze.HazeTint
import dev.chrisbanes.haze.hazeEffect

/**
 * Ported directly from NuvioMobile-Enhanced 1.1.0 (io.github.kyant0:backdrop:2.0.1):
 * real GPU vibrancy(), blur(), AGSL RuntimeShader lens() refraction, Highlight.Default, and Shadow.
 */
@Stable
class NuvioBackdrop internal constructor(
    internal val graphicsLayer: GraphicsLayer,
) : Backdrop {

    override val isCoordinatesDependent: Boolean = true
    internal var sourceCoordinates: LayoutCoordinates? by mutableStateOf(null)

    override fun DrawScope.drawBackdrop(
        density: Density,
        coordinates: LayoutCoordinates?,
        layerBlock: (GraphicsLayerScope.() -> Unit)?,
    ) {
        val target = coordinates ?: return
        val source = sourceCoordinates ?: return
        if (!target.isAttached || !source.isAttached) return
        val offset = offsetBetween(source, target)
        translate(-offset.x, -offset.y) {
            drawLayer(graphicsLayer)
        }
    }

    private fun offsetBetween(source: LayoutCoordinates, target: LayoutCoordinates): Offset {
        if (source.findRootCoordinates() === target.findRootCoordinates()) {
            try {
                return source.localPositionOf(target, Offset.Zero)
            } catch (_: Exception) {
            }
        }
        val targetOnScreen = target.positionOnScreen()
        val sourceOnScreen = source.positionOnScreen()
        return if (targetOnScreen.isSpecified && sourceOnScreen.isSpecified) {
            targetOnScreen - sourceOnScreen
        } else {
            target.positionInWindow() - source.positionInWindow()
        }
    }
}

@Composable
fun rememberNuvioBackdrop(): NuvioBackdrop {
    val graphicsLayer = rememberGraphicsLayer()
    return remember(graphicsLayer) { NuvioBackdrop(graphicsLayer) }
}

fun Modifier.nuvioBackdropSource(backdrop: NuvioBackdrop): Modifier =
    this then NuvioBackdropSourceElement(backdrop)

private class NuvioBackdropSourceElement(
    val backdrop: NuvioBackdrop,
) : ModifierNodeElement<NuvioBackdropSourceNode>() {
    override fun create(): NuvioBackdropSourceNode = NuvioBackdropSourceNode(backdrop)
    override fun update(node: NuvioBackdropSourceNode) {
        if (node.backdrop != backdrop) {
            node.backdrop.sourceCoordinates = null
            node.backdrop = backdrop
        }
        node.invalidateDraw()
    }
    override fun InspectorInfo.inspectableProperties() {
        name = "nuvioBackdropSource"
        properties["backdrop"] = backdrop
    }
    override fun equals(other: Any?): Boolean =
        this === other || (other is NuvioBackdropSourceElement && backdrop == other.backdrop)
    override fun hashCode(): Int = backdrop.hashCode()
}

private class NuvioBackdropSourceNode(
    var backdrop: NuvioBackdrop,
) : DrawModifierNode, GlobalPositionAwareModifierNode, Modifier.Node() {
    override fun ContentDrawScope.draw() {
        drawContent()
        val nodeDensity = requireDensity()
        val contentScope = this
        backdrop.graphicsLayer.record {
            val previousDensity = drawContext.density
            drawContext.density = nodeDensity
            try {
                contentScope.drawContent()
            } finally {
                drawContext.density = previousDensity
            }
        }
    }
    override fun onGloballyPositioned(coordinates: LayoutCoordinates) {
        if (coordinates.isAttached) backdrop.sourceCoordinates = coordinates
    }
    override fun onDetach() {
        backdrop.sourceCoordinates = null
    }
}

/** Shared liquid-glass Backdrop from NuvioMobile-Enhanced. */
val LocalLiquidBackdrop = staticCompositionLocalOf<Backdrop?> { null }

/** Legacy HazeState kept for compatibility with existing screens. */
val LocalHazeState = staticCompositionLocalOf<HazeState?> { null }

val MorpheHazeStyle = HazeStyle(
    backgroundColor = Color(0xFF121216),
    tints = listOf(HazeTint(Color.White.copy(alpha = 0.08f)), HazeTint(Color(0xFF1C1E24).copy(alpha = 0.24f))),
    blurRadius = 20.dp,
    noiseFactor = 0.05f,
)

fun Modifier.morpheHaze(state: HazeState?, style: HazeStyle = MorpheHazeStyle): Modifier =
    if (state != null) this.hazeEffect(state = state, style = style) else this

/** True inside a frosted sheet on phone, where guide rows and tiles turn translucent so the glass shows through. */
val LocalGlassPanel = staticCompositionLocalOf { false }

private val LiquidGlassBarEdgeBrush = Brush.verticalGradient(
    listOf(Color.White.copy(alpha = 0.30f), Color.White.copy(alpha = 0.04f)),
)

/**
 * The bottom panel on phone Home (channels, guide, programmes): uses NuvioMobile-Enhanced's
 * kyant0/backdrop liquid glass (vibrancy + blur + lens refraction) when [LocalLiquidBackdrop] is provided.
 */
@Composable
fun Modifier.frostedPanel(corner: Dp = 28.dp): Modifier {
    val shape: Shape = remember(corner) { RoundedCornerShape(topStart = corner, topEnd = corner) }
    val backdrop = LocalLiquidBackdrop.current
    val tint = Color(0xFF14151A).copy(alpha = 0.42f)
    val rim = remember {
        Brush.verticalGradient(
            listOf(Color.White.copy(alpha = 0.34f), Color.White.copy(alpha = 0.06f)),
        )
    }
    return if (backdrop != null) {
        this
            .drawBackdrop(
                backdrop = backdrop,
                shape = { shape },
                effects = {
                    vibrancy()
                    blur(16.dp.toPx())
                    lens(
                        refractionHeight = 14.dp.toPx(),
                        refractionAmount = 16.dp.toPx(),
                        depthEffect = false,
                        chromaticAberration = false,
                    )
                },
                highlight = { Highlight.Default },
                shadow = { Shadow() },
                onDrawSurface = { drawRect(tint) },
                onDrawFront = {
                    val width = 0.85.dp.toPx()
                    val r = corner.toPx()
                    drawRoundRect(
                        brush = rim,
                        topLeft = Offset(width / 2f, width / 2f),
                        size = Size(size.width - width, size.height - width),
                        cornerRadius = CornerRadius((r - width / 2f).coerceAtLeast(0f)),
                        style = Stroke(width),
                    )
                },
            )
    } else {
        this
            .clip(shape)
            .background(tint, shape)
            .border(1.dp, rim, shape)
    }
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
 * Floating liquid-glass capsule ported straight from NuvioMobile-Enhanced's LiquidGlassFrostedBar:
 * vibrancy(), blur(10.dp), lens(20.dp, 20.dp), Highlight.Default, Shadow, and 0.40f surface tint.
 */
@Composable
fun Modifier.glassCapsule(glow: Boolean = true): Modifier {
    val shell = remember { CircleShape }
    val backdrop = LocalLiquidBackdrop.current
    val tint = Color(0xFF16171C).copy(alpha = 0.38f)
    return if (backdrop != null) {
        this.drawBackdrop(
            backdrop = backdrop,
            shape = { shell },
            effects = {
                vibrancy()
                blur(10.dp.toPx())
                lens(
                    refractionHeight = 20.dp.toPx(),
                    refractionAmount = 20.dp.toPx(),
                    depthEffect = false,
                    chromaticAberration = false,
                )
            },
            highlight = if (glow) ({ Highlight.Default }) else null,
            shadow = { Shadow() },
            onDrawSurface = {
                drawRoundRect(
                    color = tint,
                    cornerRadius = CornerRadius(size.height / 2f),
                )
            },
            onDrawFront = {
                val width = 0.75.dp.toPx()
                val r = size.height / 2f
                drawRoundRect(
                    brush = LiquidGlassBarEdgeBrush,
                    topLeft = Offset(width / 2f, width / 2f),
                    size = Size(size.width - width, size.height - width),
                    cornerRadius = CornerRadius((r - width / 2f).coerceAtLeast(0f)),
                    style = Stroke(width),
                    alpha = if (glow) 1f else 0.45f,
                )
            },
        )
    } else {
        this
            .clip(shell)
            .background(tint, shell)
            .border(1.dp, LiquidGlassBarEdgeBrush, shell)
    }
}
