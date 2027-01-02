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
import app.tiviate.data.GlassEngine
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

    /** Nuvio parity: false until the source node has reported coordinates. */
    val isReady: Boolean get() = sourceCoordinates != null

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
        // Exact Nuvio Enhanced 1.1.0 node: paint the content to the screen first, then record a
        // copy into the backdrop layer for glass surfaces to sample. Drawing the recorded layer
        // back here (the old adaptation) could desync the layer and made every surface read as a
        // flat fake tint.
        drawContent()
        val nodeDensity = requireDensity()
        val contentScope = this
        backdrop.graphicsLayer.record {
            val previousDensity = drawContext.density
            drawContext.density = nodeDensity
            try {
                // Morphe GlassBackdrop.beginRecording seeds the node with the opaque app background
                // BEFORE the captured content: without it, blurred glyphs over transparent pixels stay
                // mostly legible (and the blur has no opaque base to smear).
                drawRect(app.tiviate.ui.theme.Tokens.Background)
                contentScope.drawContent()
            } finally {
                drawContext.density = previousDensity
            }
        }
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
 * Nuvio Enhanced "Glass UI" static preset, ported exactly from
 * AppBackground.kt `GlassUiPreset.style()` (1.1.0):
 * Dark .72/.88/.50/.08 · Balanced .54/.80/.35/.12 · Vivid .36/.70/.22/.18.
 *
 * In Nuvio these alphas only theme the STATIC frosted material on cards, sheets, dialogs and
 * menus. They do NOT change the live Kyant blur/lens recipe (which has fixed per-surface values).
 */
data class NuvioGlassPreset(
    val cardAlpha: Float,
    val overlayAlpha: Float,
    val dim: Float,
    val hairlineAlpha: Float,
)

val GlassStyle.nuvioPreset: NuvioGlassPreset
    get() = when (this) {
        GlassStyle.DARK -> NuvioGlassPreset(0.72f, 0.88f, 0.50f, 0.08f)
        GlassStyle.BALANCED -> NuvioGlassPreset(0.54f, 0.80f, 0.35f, 0.12f)
        GlassStyle.VIVID -> NuvioGlassPreset(0.36f, 0.70f, 0.22f, 0.18f)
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
    // Morphe engine overrides (null = use the Nuvio preset-derived value).
    tintAlphaOverride: Float? = null,
    staticAlphaOverride: Float? = null,
    blurOverride: Dp? = null,
    vibrancyEvenDark: Boolean = false,
): Modifier {
    if (!ThemeState.glassUiEnabled) {
        return this.clip(shape).background(fallback.copy(alpha = 1f))
    }
    val style = ThemeState.glassStyle
    val preset = style.nuvioPreset
    val liquid = ThemeState.liquidGlassEnabled
    val transparencyFactor = (1f - ThemeState.transparency / 100f).coerceIn(0.25f, 1f)
    // The Dark/Balanced/Vivid preset only tunes the static frosted material alphas.
    // Live Kyant blur/lens/tint keep the exact per-surface Nuvio recipe values.
    val baseTintAlpha = tintAlphaOverride ?: tint.alpha
    val styledTint = tint.copy(alpha = (baseTintAlpha * transparencyFactor).coerceIn(0f, 0.97f))
    val staticAlpha = ((staticAlphaOverride ?: preset.overlayAlpha) * transparencyFactor).coerceIn(0.35f, 0.97f)
    val effectiveBlur = blurOverride ?: blurRadius
    val lensEnabled = liquid && enableLens
    val effectiveRefractionHeight = if (lensEnabled) refractionHeight else 0.dp
    val effectiveRefractionAmount = if (lensEnabled) refractionAmount else 0.dp
    // Static Glass UI: translucent material without Kyant's live refraction/render-effect chain.
    if (!liquid) {
        return this.clip(shape).background(fallback.copy(alpha = staticAlpha.coerceIn(0.45f, 0.97f)))
    }
    // Kyant's RenderEffect path starts at Android 12 (API 31). RuntimeShader lens refraction starts at 33;
    // the library no-ops the lens effect on older versions while retaining blur/vibrancy.
    // Nuvio parity: fall back to static frost if the backdrop source hasn't reported coordinates yet.
    val nuvioBackdrop = backdrop as? NuvioBackdrop
    val isReady = nuvioBackdrop?.isReady == true
    if (backdrop == null || android.os.Build.VERSION.SDK_INT < android.os.Build.VERSION_CODES.S || !isReady) {
        return this.clip(shape).background(fallback.copy(alpha = staticAlpha.coerceIn(0.60f, 0.97f)))
    }
    return drawBackdrop(
        backdrop = backdrop,
        shape = { shape },
        effects = {
            if (withVibrancy && (vibrancyEvenDark || style != GlassStyle.DARK)) vibrancy()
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
    if (ThemeState.glassUiEnabled && ThemeState.glassEngine == GlassEngine.MORPHE) {
        return morpheNavGlass(backdrop = backdrop, glow = glow)
    }
    val shape = androidx.compose.foundation.shape.CircleShape
    val glassOn = ThemeState.glassUiEnabled
    val rimColorOff = Tokens.Outline.copy(alpha = 0.6f)
    val outerRimAlpha = if (glow) 0.56f else 0.30f
    val innerRimAlpha = if (glow) 0.18f else 0.10f
    // Nuvio Enhanced 1.1.0 floating bar material: #1C1C1E @ 40% tint over a 10dp blur with a
    // 20dp capsule lens. The light smoked base sits BEHIND the live backdrop pass (like Nuvio's
    // static glass layer), so the real blur/refraction stays visible instead of being covered by
    // an opaque gradient. It only guarantees contrast if the backdrop layer is not ready.
    val barTint = Color(0xFF1C1C1E).copy(alpha = 0.42f)
    // Dense smoked base behind the live pass: Nuvio's SolidGlassBar is #1C1C1E @ 82%.
    // It only shows through before the backdrop layer is ready; the live blurred layer
    // paints opaquely over it once capturing.
    val barBase = Brush.verticalGradient(
        listOf(
            Color(0xFF232329).copy(alpha = 0.72f),
            Color(0xFF101014).copy(alpha = 0.82f),
        ),
    )
    return this
        .clip(shape)
        .background(if (glassOn) barBase else Brush.verticalGradient(listOf(Tokens.Surface, Tokens.Surface)), shape)
        .nuvioGlassSurface(
            backdrop = backdrop,
            shape = shape,
            tint = barTint,
            fallback = Tokens.Surface.copy(alpha = 0.82f),
            blurRadius = 10.dp,
            refractionHeight = 20.dp,
            refractionAmount = 20.dp,
            withVibrancy = true,
            withShadow = true,
        )
        .drawWithCache {
            val outerWidth = 1.15.dp.toPx()
            val innerWidth = 0.75.dp.toPx()
            val inset = outerWidth + innerWidth * 0.8f
            val outerRadius = (size.height / 2f - outerWidth / 2f).coerceAtLeast(0f)
            val innerRadius = (size.height / 2f - inset).coerceAtLeast(0f)
            val outerCorner = androidx.compose.ui.geometry.CornerRadius(outerRadius)
            val innerCorner = androidx.compose.ui.geometry.CornerRadius(innerRadius)
            val outerTopLeft = Offset(outerWidth / 2f, outerWidth / 2f)
            val outerSize = androidx.compose.ui.geometry.Size(
                (size.width - outerWidth).coerceAtLeast(0f),
                (size.height - outerWidth).coerceAtLeast(0f),
            )
            val innerTopLeft = Offset(inset, inset)
            val innerSize = androidx.compose.ui.geometry.Size(
                (size.width - inset * 2f).coerceAtLeast(0f),
                (size.height - inset * 2f).coerceAtLeast(0f),
            )
            val outerStroke = Stroke(outerWidth)
            val innerStroke = Stroke(innerWidth)
            val outerBrush = Brush.verticalGradient(
                listOf(
                    Color.White.copy(alpha = outerRimAlpha),
                    Color.White.copy(alpha = outerRimAlpha * 0.28f),
                    Color.White.copy(alpha = outerRimAlpha * 0.48f),
                ),
            )
            val innerBrush = Brush.verticalGradient(
                listOf(
                    Color.Black.copy(alpha = innerRimAlpha * 1.4f),
                    Color.White.copy(alpha = innerRimAlpha * 0.35f),
                ),
            )
            onDrawWithContent {
                drawContent()
                if (glassOn) {
                    drawRoundRect(brush = outerBrush, topLeft = outerTopLeft, size = outerSize, cornerRadius = outerCorner, style = outerStroke)
                    drawRoundRect(brush = innerBrush, topLeft = innerTopLeft, size = innerSize, cornerRadius = innerCorner, style = innerStroke)
                } else {
                    drawRoundRect(color = rimColorOff, topLeft = outerTopLeft, size = outerSize, cornerRadius = outerCorner, style = outerStroke)
                }
            }
        }
}

/**
 * Nuvio Enhanced 1.1.0 sheet material, ported from `nuvioSheetSurface`:
 * container colour at 65% tint over a 24dp blur with a 16/32dp lens. A dense static frost base is
 * painted BEHIND the live backdrop pass (the equivalent of Nuvio's `appGlassBackdrop` layer), so
 * sheets stay readable in their own Dialog window even if the cross-window backdrop layer is not
 * ready, while the real blur/refraction still renders on top when it is.
 */
@Composable
fun Modifier.nuvioSheetGlass(
    shape: Shape,
    containerColor: Color = Tokens.Surface,
    backdrop: Backdrop? = LocalNuvioBackdrop.current,
): Modifier {
    if (ThemeState.glassUiEnabled && ThemeState.glassEngine == GlassEngine.MORPHE) {
        return morpheSheetGlass(shape = shape, containerColor = containerColor, backdrop = backdrop)
    }
    val glassOn = ThemeState.glassUiEnabled
    val preset = ThemeState.glassStyle.nuvioPreset
    // Static frost base uses the preset's overlay alpha (Dark .88 / Balanced .80 / Vivid .70).
    val sheetBase = Brush.verticalGradient(
        listOf(
            Color(0xFF1B1B21).copy(alpha = preset.overlayAlpha),
            Color(0xFF0D0D12).copy(alpha = (preset.overlayAlpha + 0.06f).coerceAtMost(0.97f)),
        ),
    )
    val hairline = (preset.hairlineAlpha + 0.06f).coerceIn(0.08f, 0.24f)
    return this
        .clip(shape)
        .background(if (glassOn) sheetBase else Brush.verticalGradient(listOf(containerColor, containerColor)), shape)
        .nuvioGlassSurface(
            backdrop = backdrop,
            shape = shape,
            tint = containerColor.copy(alpha = 0.65f),
            fallback = containerColor,
            blurRadius = 24.dp,
            refractionHeight = 16.dp,
            refractionAmount = 32.dp,
            withShadow = true,
        )
        .border(0.75.dp, Color.White.copy(alpha = if (glassOn) hairline else 0.08f), shape)
}

/** Small Nuvio card/chip glass recipe. Set [allowLiveLens] to false for dense small chips/rows. */
@Composable
fun Modifier.nuvioCardGlass(
    shape: Shape,
    tint: Color = Tokens.GlassTint,
    fallback: Color = Tokens.Surface.copy(alpha = 0.94f),
    blurRadius: Dp = 14.dp,
    allowLiveLens: Boolean = true,
): Modifier {
    if (ThemeState.glassUiEnabled && ThemeState.glassEngine == GlassEngine.MORPHE) {
        return morpheCardGlass(
            shape = shape,
            tint = tint,
            fallback = fallback,
            blurRadius = blurRadius,
            allowLiveLens = allowLiveLens,
        )
    }
    return nuvioGlassSurface(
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
}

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
