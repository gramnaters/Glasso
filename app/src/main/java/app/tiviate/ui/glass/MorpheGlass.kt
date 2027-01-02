package app.tiviate.ui.glass

import androidx.compose.foundation.background
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.kyant.backdrop.Backdrop
import app.tiviate.ui.theme.ThemeState
import app.tiviate.ui.theme.Tokens

/**
 * Exact Morphe Patches (YouTube) **standard** glass engine, ported to Glasso's Kyant backdrop.
 *
 * Every colour / alpha / width below is taken verbatim from the Morphe source
 * (GlassCapsuleDrawable.java dark style + GlassMenusPatch.java GlassDrawable). The AGSL
 * "Liquid Glass" engine is intentionally NOT ported: it needs Android 13 (API 33), while the
 * target device runs the standard RenderEffect glass (API 31/32).
 *
 * Architecture parity: in Morphe the density comes from a real blurred copy of the content
 * behind the chrome; the painted fill is only a light tint. Glasso's [nuvioGlassSurface]
 * supplies that blurred layer. A near-opaque fallback is painted whenever the backdrop is not
 * ready / unsupported so chrome is never see-through.
 */
object MorpheGlass {
    // ---- Exact dark-style capsule palette (GlassCapsuleDrawable.java:430-442) ----
    val NavSheen = Color(0x1AFFFFFF)        // white 0.10
    val NavStrokeTop = Color(0x4DFFFFFF)    // white 0.30
    val NavStrokeBottom = Color(0x0FFFFFFF) // white 0.06
    val NavRimEnd = Color(0x80FFFFFF)       // white 0.50
    val NavRimMiddle = Color(0x1FFFFFFF)    // white 0.12
    val NavBevel = Color(0x59000000)        // black 0.35
    val NavBubble = Color(0x26FFFFFF)       // white 0.15
    val NavFillBase: Color
        @Composable get() = androidx.compose.ui.graphics.lerp(Tokens.Background, Color.White, 0.14f)

    // ---- Exact menu/sheet palette (GlassMenusPatch.java:1305-1316) ----
    val SheetFillBase = Color(0xFF141414) // mix(#000, #FFF, 0.08)
    val SheetRim = Color(0x30FFFFFF)      // white 0x30 / 255 = 0.188
    val SheetScrim = Color(0x33000000)    // black 0.20

    // ---- Geometry (GlassCapsuleDrawable.java:161-168) ----
    val BubbleInset = 4.dp
    val BubbleMaxWidth = 96.dp
    val StrokeWidth = 1.dp
    val RimWidth = 1.5.dp
    val BevelWidth = 1.dp

    // Glasso uses a strong hard blur on its own captured backdrop (Morphe YouTube relies on the
    // app's translucent nav blur; Glasso has no equivalent system layer).
    val NavBlur = 26.dp
    val SheetBlur = 24.dp
    val CardBlur = 18.dp

    /** Morphe opacity slider maps with denominator 50, not 100 (default 20 -> scale 0.4). */
    fun navOpacityScale(): Float = (ThemeState.navGlassOpacity.coerceIn(0, 100) / 50f).coerceAtMost(2f)

    /** Standard dark capsule fill alpha: 0.50 * opacityScale, clamped to 1. */
    fun navFillAlpha(): Float = (0.50f * navOpacityScale()).coerceIn(0.02f, 1f)

    /** Morphe menu fill alpha = opacity% / 100 (byte-exact 255*p/100 ~= p/100). */
    fun sheetFillAlpha(): Float = ThemeState.menuGlassOpacity.coerceIn(0, 100) / 100f

    /** Without a blur source Morphe floors menu opacity at 92%. */
    fun sheetFallbackAlpha(): Float =
        (maxOf(ThemeState.menuGlassOpacity, 92).coerceIn(0, 100)) / 100f
}

/**
 * Morphe floating navigation capsule: hard blur-first smoked glass with the exact painted
 * sheen / bevel / Fresnel rim / top-bottom stroke from GlassCapsuleDrawable.
 */
@Composable
fun Modifier.morpheNavGlass(
    backdrop: Backdrop? = LocalNuvioBackdrop.current,
    glow: Boolean = true,
): Modifier {
    val shape = CircleShape
    val fillBase = MorpheGlass.NavFillBase
    val fillAlpha = MorpheGlass.navFillAlpha()
    val rimStrength = if (glow) 1f else 0.6f
    return this
        .shadow(
            elevation = if (glow) 12.dp else 7.dp,
            shape = shape,
            ambientColor = Color.Black,
            spotColor = Color.Black,
        )
        .clip(shape)
        .nuvioGlassSurface(
            backdrop = backdrop,
            shape = shape,
            tint = fillBase,
            fallback = fillBase,
            blurRadius = MorpheGlass.NavBlur,
            withVibrancy = false,
            withHighlight = false,
            withShadow = false,
            enableLens = false,
            tintAlphaOverride = fillAlpha,
            staticAlphaOverride = 0.92f,
        )
        .morpheCapsulePaint(rimStrength)
}

/**
 * The capsule's own painted finish in Morphe draw order:
 * sheen (behind content) -> content/bubble -> inner bevel -> horizontal Fresnel rim -> vertical stroke.
 */
private fun Modifier.morpheCapsulePaint(rimStrength: Float): Modifier = this.drawWithCache {
    val h = size.height
    val w = size.width
    val radius = h / 2f // CircleShape / full pill
    val sheen = Brush.verticalGradient(
        colors = listOf(MorpheGlass.NavSheen, Color.Transparent),
        startY = 0f,
        endY = h,
    )
    val stroke = Brush.verticalGradient(
        colors = listOf(
            MorpheGlass.NavStrokeTop.copy(alpha = MorpheGlass.NavStrokeTop.alpha * rimStrength),
            MorpheGlass.NavStrokeBottom.copy(alpha = MorpheGlass.NavStrokeBottom.alpha * rimStrength),
        ),
        startY = 0f,
        endY = h,
    )
    val endStop = minOf(0.5f, if (w > 0f) radius / w else 0.5f)
    val rim = Brush.horizontalGradient(
        colorStops = arrayOf(
            0f to MorpheGlass.NavRimEnd.copy(alpha = MorpheGlass.NavRimEnd.alpha * rimStrength),
            endStop to MorpheGlass.NavRimMiddle.copy(alpha = MorpheGlass.NavRimMiddle.alpha * rimStrength),
            (1f - endStop) to MorpheGlass.NavRimMiddle.copy(alpha = MorpheGlass.NavRimMiddle.alpha * rimStrength),
            1f to MorpheGlass.NavRimEnd.copy(alpha = MorpheGlass.NavRimEnd.alpha * rimStrength),
        ),
        startX = 0f,
        endX = w,
    )
    val bevelW = MorpheGlass.BevelWidth.toPx()
    val rimW = MorpheGlass.RimWidth.toPx()
    val strokeW = MorpheGlass.StrokeWidth.toPx()
    val rimInset = rimW / 2f
    onDrawWithContent {
        // 1. Sheen is a background layer (Morphe draws it before the indicator/icons).
        drawRect(sheen)
        // 2. Capsule content + active bubble.
        drawContent()
        // 3. Inner dark bevel, inset 2dp (RIM 1.5 + BEVEL/2 0.5).
        val bevelInset = MorpheGlass.RimWidth.toPx() + bevelW / 2f
        drawRoundRect(
            color = MorpheGlass.NavBevel.copy(alpha = MorpheGlass.NavBevel.alpha * rimStrength),
            topLeft = Offset(bevelInset, bevelInset),
            size = Size(w - bevelInset * 2f, h - bevelInset * 2f),
            cornerRadius = CornerRadius((radius - bevelInset).coerceAtLeast(0f)),
            style = Stroke(width = bevelW),
        )
        // 4. Horizontal Fresnel rim (1.5dp), centered on a 0.75dp-inset path.
        drawRoundRect(
            brush = rim,
            topLeft = Offset(rimInset, rimInset),
            size = Size(w - rimW, h - rimW),
            cornerRadius = CornerRadius((radius - rimInset).coerceAtLeast(0f)),
            style = Stroke(width = rimW),
        )
        // 5. Top->bottom stroke gradient (1dp) on the same inset path.
        drawRoundRect(
            brush = stroke,
            topLeft = Offset(rimInset, rimInset),
            size = Size(w - rimW, h - rimW),
            cornerRadius = CornerRadius((radius - rimInset).coerceAtLeast(0f)),
            style = Stroke(width = strokeW),
        )
    }
}

/**
 * Morphe glass bottom sheet / menu / dialog: 24dp hard blur -> exact #141414 fill (30% default)
 * -> 1dp #30FFFFFF inner rim. Glasso keeps the Nuvo 28dp top corners (layout comp) rather than
 * Morphe's 12dp; the material recipe is identical.
 */
@Composable
fun Modifier.morpheSheetGlass(
    shape: Shape,
    corner: Dp = 28.dp,
    containerColor: Color = Tokens.Surface,
    backdrop: Backdrop? = LocalNuvioBackdrop.current,
): Modifier {
    val fill = MorpheGlass.SheetFillBase
    return this
        .clip(shape)
        .nuvioGlassSurface(
            backdrop = backdrop,
            shape = shape,
            tint = fill,
            fallback = fill,
            blurRadius = ThemeState.menuGlassBlur.coerceIn(4, 60).dp,
            withVibrancy = false,
            withHighlight = false,
            withShadow = false,
            enableLens = false,
            tintAlphaOverride = MorpheGlass.sheetFillAlpha(),
            staticAlphaOverride = MorpheGlass.sheetFallbackAlpha(),
        )
        .morpheSheetRim(corner)
}

/** Exact 1dp #30FFFFFF rim drawn inside the sheet (GlassMenusPatch GlassDrawable rim). */
private fun Modifier.morpheSheetRim(corner: Dp): Modifier = this.drawWithCache {
    val strokeW = MorpheGlass.StrokeWidth.toPx()
    val inset = strokeW / 2f
    val r = corner.toPx() - inset
    onDrawWithContent {
        drawContent()
        drawRoundRect(
            color = MorpheGlass.SheetRim,
            topLeft = Offset(inset, inset),
            size = Size(size.width - strokeW, size.height - strokeW),
            cornerRadius = CornerRadius(r.coerceAtLeast(0f)),
            style = Stroke(width = strokeW),
        )
    }
}

/**
 * Morphe card/chip glass. Caller semantic tints (danger/primary/player black) and explicit
 * fallback alphas are preserved; only a minimum body and the hard Morphe blur are applied.
 */
@Composable
fun Modifier.morpheCardGlass(
    shape: Shape,
    tint: Color,
    fallback: Color,
    blurRadius: Dp = MorpheGlass.CardBlur,
    allowLiveLens: Boolean = true,
): Modifier {
    val morpheTint = tint.copy(alpha = maxOf(tint.alpha, 0.16f))
    val staticAlpha = maxOf(fallback.alpha, 0.78f).coerceAtMost(0.97f)
    val effectiveBlur = if (allowLiveLens) maxOf(blurRadius, MorpheGlass.CardBlur) else 0.dp
    return nuvioGlassSurface(
        backdrop = if (allowLiveLens) LocalNuvioAmbientBackdrop.current else null,
        shape = shape,
        tint = morpheTint,
        fallback = fallback,
        blurRadius = effectiveBlur,
        withVibrancy = false,
        withHighlight = false,
        withShadow = false,
        enableLens = false,
        staticAlphaOverride = staticAlpha,
    )
}
