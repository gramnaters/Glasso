package app.tiviate.ui.theme

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * Exact design tokens from the approved "Glasso — 5 NuvioMobile-Enhanced Preview Screens" HTML
 * comp (AMOLED black + White accent, smoked frosted sheets, minimalist pills, full-bleed active
 * nav bubble). Phone-frame chrome (310×620 / 6px frame) is mock-only and intentionally omitted;
 * everything else maps 1:1 to dp / ARGB.
 *
 * The glass *material* (blur, tint, rim, sheen) comes from the ported Morphe standard glass
 * engine; these tokens govern layout, shapes, typography scale and the static overlay alphas.
 */
object NuvioDesign {
    // ---- Surfaces ----
    val Amoled = Color(0xFF000000)
    val TextPrimary = Color(0xFFF4F4F6)
    val TextOnWhite = Color(0xFF09090B)

    // White-alpha overlays (the whole dark UI is built from these over AMOLED black).
    const val OVERLAY_CARD = 0.05f
    const val BORDER_CARD = 0.07f
    const val OVERLAY_CHIP = 0.06f
    const val BORDER_CHIP = 0.10f
    const val OVERLAY_FIELD = 0.07f
    const val BORDER_FIELD = 0.10f
    const val OVERLAY_ROW = 0.12f
    const val BORDER_ROW_SELECTED = 0.16f
    const val OVERLAY_BUBBLE = 0.18f
    const val BORDER_BUBBLE = 0.22f

    // ---- Shapes ----
    val SheetCorner = 28.dp
    val CardCorner = 18.dp
    val RowCorner = 16.dp
    val LogoCorner = 8.dp
    val TileCorner = 12.dp
    val PillCorner = 999.dp

    // ---- Spacing rhythm (Tailwind px ÷ 1 → dp at mdpi; the comp is a 310dp-wide phone) ----
    val ScreenHPadding = 14.dp
    val SheetHPadding = 16.dp
    val CardPadding = 10.dp
    val RowPaddingH = 14.dp
    val RowPaddingV = 10.dp
    val SectionGap = 12.dp
    val ElementGap = 8.dp

    // ---- Floating navigation pill (comp .nuvio-pill-bar) ----
    val NavHeight = 54.dp
    val NavSideMargin = 16.dp
    val NavBottomMargin = 14.dp
    val NavBlur = 26.dp
    val NavBubbleInset = 4.dp // Morphe BUBBLE_INSET_DP / Nuvio insetPx(4.dp): bubble sits 4dp inside the capsule.
    val BubbleMaxWidth = 96.dp // Morphe GlassCapsuleDrawable INDICATOR_MAX_WIDTH_DP.
    const val NavTopGradientAlpha = 0.78f // #282830
    const val NavBottomGradientAlpha = 0.90f // #121216
    const val NavBorderAlpha = 0.16f
    const val NavActiveBubbleAlpha = 0.18f

    // ---- Sheets (comp .nuvio-sheet) ----
    val SheetBlur = 28.dp
    const val SheetTopGradientAlpha = 0.94f // #18181E
    const val SheetBottomGradientAlpha = 0.98f // #0C0C10
    const val SheetTopHairlineAlpha = 0.20f
    const val SheetSideHairlineAlpha = 0.08f
    val GrabberWidth = 36.dp
    val GrabberHeight = 4.dp
    const val GrabberAlpha = 0.25f

    // ---- Type scale pulled from the comp's Tailwind classes ----
    val TitleSize = 16.sp
    val BodySize = 12.sp
    val CaptionSize = 11.sp
    val MicroSize = 10.sp

    // ---- Controls ----
    val SearchFieldHeight = 40.dp
    val IconButtonSize = 32.dp
    val AccentSwatchSize = 28.dp
    val SwitchWidth = 36.dp
    val SwitchHeight = 20.dp
    val SwitchKnob = 16.dp
}
