package app.tiviate.ui.glass

import androidx.compose.foundation.background
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.kyant.backdrop.Backdrop

/**
 * Morphe Patches (YouTube) Liquid Glass recipe, ported to Glasso's Kyant core.
 *
 * Values are taken directly from the Morphe source:
 *  - LiquidGlassCapsule: TINT_DARK #1A1C22, fallback alpha floor 0.52 dark / 0.68 light,
 *    contrast tint 0.55, BAR style shift 5.5+15*0.9 ≈ 19dp, shadow 0.22 / 10.5dp / +3dp.
 *  - LiquidGlassMenus: TINT_DARK #151922, no-copy tint #101520, menu tint clamp 0.16..0.72
 *    (+0.10 dark), no-copy alpha 0.68..0.86, blur 24dp + 2.5dp, MENU shift ≈ 15dp.
 *  - LiquidGlassEngine RIM_DARK diagonal: white .28 → #D8F0FF .08 → #FFF1E6 .18;
 *    top sheen white .11 * gloss over the top 42% (capsule) / 30% (menu).
 *
 * Glasso's Kyant backdrop records the RAW page (Morphe pre-blurs its own copy), so the blur
 * radii here are pushed up to the values that actually erase scrolling text behind chrome.
 */
object MorpheGlass {
    // Exact Morphe tint colours.
    val NavTint = Color(0xFF1A1C22)
    val SheetTint = Color(0xFF151922)
    val SheetDeep = Color(0xFF0D1017)
    val CardTint = Color(0xFF1B1F28)
    val LightTint = Color(0xFFF7FAFF)

    // Dense material: these floors are what stop list text reading through the bar/sheet.
    const val NAV_TINT_ALPHA = 0.58f
    const val NAV_STATIC_ALPHA = 0.76f
    val NAV_BLUR = 22.dp
    val NAV_LENS_HEIGHT = 19.dp
    val NAV_LENS_AMOUNT = 19.dp

    const val SHEET_TINT_ALPHA = 0.46f
    const val SHEET_STATIC_ALPHA = 0.85f
    val SHEET_BLUR = 26.dp
    val SHEET_LENS_HEIGHT = 15.dp
    val SHEET_LENS_AMOUNT = 24.dp

    /** Minimum body a card tint gets so the default near-clear white tint still reads as glass. */
    const val CARD_TINT_FLOOR = 0.16f
    /** Minimum density of a card's static/fallback material; explicit denser fallbacks are honoured. */
    const val CARD_STATIC_ALPHA = 0.78f
    val CARD_BLUR = 18.dp
    val CARD_LENS_HEIGHT = 10.dp
    val CARD_LENS_AMOUNT = 16.dp
}

/**
 * Morphe floating navigation capsule: dense smoked glass, hard blur, 19dp edge lens and the
 * signature diagonal Fresnel rim + top sheen.
 */
@Composable
fun Modifier.morpheNavGlass(
    backdrop: Backdrop? = LocalNuvioBackdrop.current,
    glow: Boolean = true,
): Modifier {
    val shape = CircleShape
    // Dense smoked base behind the live pass (Morphe SolidGlassBar fallback floor).
    val base = Brush.verticalGradient(
        listOf(
            Color(0xFF262A33).copy(alpha = 0.88f),
            Color(0xFF0E1016).copy(alpha = 0.94f),
        ),
    )
    return this
        .clip(shape)
        .background(base, shape)
        .nuvioGlassSurface(
            backdrop = backdrop,
            shape = shape,
            tint = MorpheGlass.NavTint,
            fallback = MorpheGlass.NavTint,
            blurRadius = MorpheGlass.NAV_BLUR,
            refractionHeight = MorpheGlass.NAV_LENS_HEIGHT,
            refractionAmount = MorpheGlass.NAV_LENS_AMOUNT,
            withVibrancy = true,
            withHighlight = true,
            withShadow = true,
            tintAlphaOverride = MorpheGlass.NAV_TINT_ALPHA,
            staticAlphaOverride = MorpheGlass.NAV_STATIC_ALPHA,
            vibrancyEvenDark = true,
        )
        .morpheRim(shape, RimKind.NAV, glow)
}

/**
 * Morphe bottom sheet / dialog / drawer material: denser than the bar, with a 26dp hard blur and
 * a 1dp lit rim. Used by every sheet/menu so they share one material.
 */
@Composable
fun Modifier.morpheSheetGlass(
    shape: Shape,
    containerColor: Color,
    backdrop: Backdrop? = LocalNuvioBackdrop.current,
): Modifier {
    val base = Brush.verticalGradient(
        listOf(
            MorpheGlass.SheetTint.copy(alpha = 0.86f),
            MorpheGlass.SheetDeep.copy(alpha = 0.93f),
        ),
    )
    return this
        .clip(shape)
        .background(base, shape)
        .nuvioGlassSurface(
            backdrop = backdrop,
            shape = shape,
            tint = MorpheGlass.SheetTint,
            fallback = containerColor,
            blurRadius = MorpheGlass.SHEET_BLUR,
            refractionHeight = MorpheGlass.SHEET_LENS_HEIGHT,
            refractionAmount = MorpheGlass.SHEET_LENS_AMOUNT,
            withVibrancy = true,
            withHighlight = true,
            withShadow = true,
            tintAlphaOverride = MorpheGlass.SHEET_TINT_ALPHA,
            staticAlphaOverride = MorpheGlass.SHEET_STATIC_ALPHA,
            vibrancyEvenDark = true,
        )
        .morpheRim(shape, RimKind.SHEET, glow = true)
}

/**
 * Morphe card/chip material: denser frosted glass for in-content cards. The caller's tint colour
 * (danger, primary, player black…) and explicit fallback alpha are preserved — only a minimum body
 * and the hard Morphe blur are applied, so semantic surfaces keep their meaning.
 * Reuses the ambient backdrop (cards live inside scrolling content).
 */
@Composable
fun Modifier.morpheCardGlass(
    shape: Shape,
    tint: Color,
    fallback: Color,
    blurRadius: Dp = MorpheGlass.CARD_BLUR,
    allowLiveLens: Boolean = true,
): Modifier {
    // Give near-clear default tints a little body while leaving strong/semantic tints untouched.
    val morpheTint = tint.copy(alpha = maxOf(tint.alpha, MorpheGlass.CARD_TINT_FLOOR))
    // Honour explicitly dense fallbacks (0.92–0.96) but never let a card sink below the Morphe floor.
    val staticAlpha = maxOf(fallback.alpha, MorpheGlass.CARD_STATIC_ALPHA).coerceAtMost(0.97f)
    val effectiveBlur = if (allowLiveLens) maxOf(blurRadius, MorpheGlass.CARD_BLUR) else 0.dp
    return nuvioGlassSurface(
        backdrop = if (allowLiveLens) LocalNuvioAmbientBackdrop.current else null,
        shape = shape,
        tint = morpheTint,
        fallback = fallback,
        blurRadius = effectiveBlur,
        refractionHeight = if (allowLiveLens) MorpheGlass.CARD_LENS_HEIGHT else 0.dp,
        refractionAmount = if (allowLiveLens) MorpheGlass.CARD_LENS_AMOUNT else 0.dp,
        withVibrancy = true,
        withHighlight = true,
        withShadow = false,
        enableLens = allowLiveLens,
        staticAlphaOverride = staticAlpha,
        vibrancyEvenDark = true,
    )
}

private enum class RimKind { NAV, SHEET }

/**
 * The Morphe lit edge: a diagonal Fresnel rim plus a soft top sheen, drawn over the glass content.
 * Colours/alphas mirror LiquidGlassEngine RIM_DARK and drawFinish().
 */
private fun Modifier.morpheRim(shape: Shape, kind: RimKind, glow: Boolean): Modifier =
    this.drawWithCache {
        val isNav = kind == RimKind.NAV
        val strength = if (glow) 1f else 0.62f
        val rimWidth = (if (isNav) 1.15.dp else 1.0.dp).toPx()
        val rimBrush = Brush.linearGradient(
            colors = listOf(
                Color.White.copy(alpha = (if (isNav) 0.30f else 0.20f) * strength),
                Color(0xFFD8F0FF).copy(alpha = (if (isNav) 0.10f else 0.06f) * strength),
                Color(0xFFFFF1E6).copy(alpha = (if (isNav) 0.20f else 0.12f) * strength),
            ),
            start = Offset.Zero,
            end = Offset(size.width, size.height),
        )
        val sheenAlpha = (if (isNav) 0.10f else 0.085f) * strength
        val sheenTop = (if (isNav) 2.2.dp else 1.5.dp).toPx()
        val sheenHeight = if (isNav) {
            minOf(size.height * 0.42f, 26.dp.toPx())
        } else {
            minOf(size.height * 0.30f, 18.dp.toPx())
        }
        val sheenBrush = Brush.verticalGradient(
            colorStops = arrayOf(
                0f to Color.White.copy(alpha = sheenAlpha),
                1f to Color.Transparent,
            ),
            startY = sheenTop,
            endY = sheenTop + sheenHeight,
        )
        val outline: Outline = shape.createOutline(size, layoutDirection, this)
        val clip = Path().apply {
            when (outline) {
                is Outline.Rounded -> addRoundRect(outline.roundRect)
                is Outline.Generic -> addPath(outline.path)
                is Outline.Rectangle -> addRect(Rect(0f, 0f, size.width, size.height))
            }
        }
        onDrawWithContent {
            drawContent()
            clipPath(clip) {
                drawRect(
                    brush = sheenBrush,
                    topLeft = Offset(0f, sheenTop),
                    size = Size(size.width, sheenHeight),
                )
            }
            // Stroke the same shape path used for the sheen clip (drawOutline's brush overload is
            // unavailable in this Compose version; drawPath + Stroke is the stable equivalent).
            drawPath(clip, rimBrush, style = Stroke(width = rimWidth))
        }
    }
