package app.tiviate.ui.glass

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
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
import app.tiviate.data.GlassStyle
import app.tiviate.ui.theme.ThemeState
import app.tiviate.ui.theme.Tokens

/**
 * NuvioMobile-Enhanced 1.1.0 liquid-glass core, adapted to Glasso.
 *
 * Nuvio uses Kyant Backdrop 2.0.1: a recorded [GraphicsLayer] is sampled by glass surfaces with
 * vibrancy, blur and edge lens refraction. The source modifier records the page behind the floating
 * chrome; glass modifiers sample that layer through [Backdrop].
 */
val LocalNuvioBackdrop = staticCompositionLocalOf<Backdrop?> { null }

/**
 * Background-only backdrop for glass that lives inside scrolling content (chips, cards, rows).
 * It is deliberately separate from [LocalNuvioBackdrop], which captures the screen content behind
 * floating navigation/sheet chrome. Reusing the screen backdrop inside a card that is itself part
 * of that captured content would make the glass sample itself.
 */
val LocalNuvioAmbientBackdrop = staticCompositionLocalOf<Backdrop?> { null }

class NuvioBackdrop internal constructor(
    internal val graphicsLayer: GraphicsLayer,
) : Backdrop {
    internal var sourceCoordinates: LayoutCoordinates? by mutableStateOf(null)

    override val isCoordinatesDependent: Boolean = true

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
                // Fall through to screen/window coordinates.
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
    val layer = rememberGraphicsLayer()
    return androidx.compose.runtime.remember(layer) { NuvioBackdrop(layer) }
}

/** Records this page/content into the backdrop layer consumed by Nuvio glass surfaces. */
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

    override fun equals(other: Any?): Boolean = this === other || (other is NuvioBackdropSourceElement && backdrop == other.backdrop)
    override fun hashCode(): Int = backdrop.hashCode()
}

private class NuvioBackdropSourceNode(
    var backdrop: NuvioBackdrop,
) : DrawModifierNode, GlobalPositionAwareModifierNode, Modifier.Node() {
    override fun ContentDrawScope.draw() {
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
        drawLayer(backdrop.graphicsLayer)
    }

    override fun onGloballyPositioned(coordinates: LayoutCoordinates) {
        val next = if (coordinates.isAttached) coordinates else null
        if (backdrop.sourceCoordinates != next) {
            backdrop.sourceCoordinates = next
            invalidateDraw()
        }
    }

    override fun onDetach() {
        backdrop.sourceCoordinates = null
    }
}

/**
 * The reusable Nuvio glass surface recipe. [tint] is drawn over the refracted/blurred backdrop;
 * [fallback] is used on older Android or when no backdrop source is attached.
 */
fun Modifier.nuvioGlassSurface(
    backdrop: Backdrop?,
    shape: Shape,
    tint: Color,
    fallback: Color,
    blurRadius: Dp = 18.dp,
    refractionHeight: Dp = 12.dp,
    refractionAmount: Dp = 20.dp,
    withVibrancy: Boolean = true,
    withHighlight: Boolean = true,
    withShadow: Boolean = false,
    enableLens: Boolean = true,
): Modifier {
    if (!ThemeState.glassUiEnabled) {
        return this.clip(shape).background(fallback.copy(alpha = 1f))
    }
    val style = ThemeState.glassStyle
    val liquid = ThemeState.liquidGlassEnabled
    val transparencyFactor = (1f - ThemeState.transparency / 100f).coerceIn(0.25f, 1f)
    val blurFactor = when (style) {
        GlassStyle.DARK -> 1.15f
        GlassStyle.BALANCED -> 1.0f
        GlassStyle.VIVID -> 0.85f
    }
    val refractionFactor = when (style) {
        GlassStyle.DARK -> 0.80f
        GlassStyle.BALANCED -> 1.0f
        GlassStyle.VIVID -> 1.15f
    }
    val tintFactor = when (style) {
        GlassStyle.DARK -> 1.35f
        GlassStyle.BALANCED -> 1.0f
        GlassStyle.VIVID -> 0.82f
    }
    val styledTint = tint.copy(alpha = (tint.alpha * tintFactor * transparencyFactor).coerceIn(0f, 1f))
    val staticAlpha = when (style) {
        GlassStyle.DARK -> 0.90f
        GlassStyle.BALANCED -> 0.76f
        GlassStyle.VIVID -> 0.68f
    } * transparencyFactor
    val effectiveBlur = blurRadius * blurFactor
    val lensEnabled = liquid && enableLens
    val effectiveRefractionHeight = if (lensEnabled) refractionHeight else 0.dp
    val effectiveRefractionAmount = if (lensEnabled) refractionAmount * refractionFactor else 0.dp
    // Static Glass UI: translucent material without Kyant's live refraction/render-effect chain.
    if (!liquid) {
        return this.clip(shape).background(fallback.copy(alpha = staticAlpha.coerceIn(0.35f, 0.96f)))
    }
    // Kyant's RenderEffect path starts at Android 12 (API 31). RuntimeShader lens refraction starts at 33;
    // the library no-ops the lens effect on older versions while retaining blur/vibrancy.
    if (backdrop == null || android.os.Build.VERSION.SDK_INT < android.os.Build.VERSION_CODES.S) {
        return this.clip(shape).background(fallback.copy(alpha = staticAlpha.coerceIn(0.55f, 0.96f)))
    }
    return drawBackdrop(
        backdrop = backdrop,
        shape = { shape },
        effects = {
            if (withVibrancy && style != GlassStyle.DARK) vibrancy()
            if (effectiveBlur > 0.dp) blur(effectiveBlur.toPx())
            if (effectiveRefractionHeight > 0.dp && effectiveRefractionAmount > 0.dp) {
                lens(
                    refractionHeight = effectiveRefractionHeight.toPx(),
                    refractionAmount = effectiveRefractionAmount.toPx(),
                )
            }
        },
        highlight = if (withHighlight) ({ Highlight.Default }) else null,
        shadow = if (withShadow) ({ Shadow.Default }) else null,
        onDrawSurface = {
            if (styledTint.alpha > 0f) drawRect(styledTint)
        },
    )
}

/** Composable convenience: uses the app-wide [LocalNuvioBackdrop]. */
@Composable
fun Modifier.nuvioGlass(
    shape: Shape,
    tint: Color,
    fallback: Color,
    blurRadius: Dp = 18.dp,
    refractionHeight: Dp = 12.dp,
    refractionAmount: Dp = 20.dp,
    withVibrancy: Boolean = true,
    withHighlight: Boolean = true,
    withShadow: Boolean = false,
): Modifier = nuvioGlassSurface(
    backdrop = LocalNuvioBackdrop.current,
    shape = shape,
    tint = tint,
    fallback = fallback,
    blurRadius = blurRadius,
    refractionHeight = refractionHeight,
    refractionAmount = refractionAmount,
    withVibrancy = withVibrancy,
    withHighlight = withHighlight,
    withShadow = withShadow,
)

/** Nuvio's floating navigation pill material: dark smoked glass with blur and edge refraction. */
@Composable
fun Modifier.nuvioNavGlass(backdrop: Backdrop? = LocalNuvioBackdrop.current, glow: Boolean = true): Modifier {
    val shape = androidx.compose.foundation.shape.CircleShape
    val glassOn = ThemeState.glassUiEnabled
    val rimColorOff = Tokens.Outline.copy(alpha = 0.6f)
    val rimTopAlpha = 0.27f * if (glow) 1f else 0.55f
    return this
        .nuvioGlassSurface(
            backdrop = backdrop,
            shape = shape,
            tint = Tokens.Raised.copy(alpha = 0.42f),
            fallback = Tokens.Surface.copy(alpha = 0.88f),
            blurRadius = 10.dp,
            refractionHeight = 20.dp,
            refractionAmount = 20.dp,
            withShadow = true,
        )
        .drawWithCache {
            val width = 0.75.dp.toPx()
            val radius = (size.height / 2f - width / 2f).coerceAtLeast(0f)
            val cornerRadius = androidx.compose.ui.geometry.CornerRadius(radius)
            val topLeft = Offset(width / 2f, width / 2f)
            val strokeSize = androidx.compose.ui.geometry.Size(
                (size.width - width).coerceAtLeast(0f),
                (size.height - width).coerceAtLeast(0f),
            )
            val stroke = Stroke(width)
            val brush = Brush.verticalGradient(
                listOf(Color.White.copy(alpha = rimTopAlpha), Color.White.copy(alpha = 0.02f)),
            )
            onDrawBehind {
                if (glassOn) {
                    drawRoundRect(brush = brush, topLeft = topLeft, size = strokeSize, cornerRadius = cornerRadius, style = stroke)
                } else {
                    drawRoundRect(color = rimColorOff, topLeft = topLeft, size = strokeSize, cornerRadius = cornerRadius, style = stroke)
                }
            }
        }
}

/** Nuvio sheet material: 24 dp blur, stronger edge lens. */
@Composable
fun Modifier.nuvioSheetGlass(
    shape: Shape,
    containerColor: Color = Tokens.Surface,
    backdrop: Backdrop? = LocalNuvioBackdrop.current,
): Modifier = nuvioGlassSurface(
    backdrop = backdrop,
    shape = shape,
    tint = containerColor.copy(alpha = containerColor.alpha * 0.65f),
    fallback = containerColor.copy(alpha = 0.92f),
    blurRadius = 24.dp,
    refractionHeight = 16.dp,
    refractionAmount = 32.dp,
    withShadow = true,
)

/** Small Nuvio card/chip glass recipe. Set [allowLiveLens] to false for dense small chips/rows. */
@Composable
fun Modifier.nuvioCardGlass(
    shape: Shape,
    tint: Color = Tokens.GlassTint,
    fallback: Color = Tokens.Surface.copy(alpha = 0.94f),
    blurRadius: Dp = 14.dp,
    allowLiveLens: Boolean = true,
): Modifier = nuvioGlassSurface(
    backdrop = if (allowLiveLens) LocalNuvioAmbientBackdrop.current else null,
    shape = shape,
    tint = tint,
    fallback = fallback,
    blurRadius = if (allowLiveLens) blurRadius else 0.dp,
    refractionHeight = if (allowLiveLens) 8.dp else 0.dp,
    refractionAmount = if (allowLiveLens) 14.dp else 0.dp,
    withShadow = false,
    enableLens = allowLiveLens,
)

/** A simple glass container for call sites that need a Box wrapper rather than a modifier. */
@Composable
fun NuvioGlassBox(
    modifier: Modifier = Modifier,
    shape: Shape = Tokens.Shape,
    tint: Color = Tokens.GlassTint,
    fallback: Color = Tokens.Surface.copy(alpha = 0.92f),
    content: @Composable () -> Unit,
) {
    Box(modifier.nuvioCardGlass(shape = shape, tint = tint, fallback = fallback)) { content() }
}
