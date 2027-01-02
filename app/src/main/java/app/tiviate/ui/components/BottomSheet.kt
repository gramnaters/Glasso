package app.tiviate.ui.components

import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionOnScreen
import android.content.res.Configuration
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import app.tiviate.ui.LocalFormFactor
import app.tiviate.ui.glass.nuvioSheetGlass
import app.tiviate.ui.usesPhoneLayout
import app.tiviate.ui.theme.Tokens
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import app.tiviate.ui.glass.LocalNuvioAmbientBackdrop
import app.tiviate.ui.glass.LocalNuvioBackdrop
import app.tiviate.ui.t
import app.tiviate.ui.theme.ThemeState
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

private tailrec fun android.content.Context.activity(): android.app.Activity? = when (this) {
    is android.app.Activity -> this
    is android.content.ContextWrapper -> baseContext.activity()
    else -> null
}

/** Phones (and tablets held upright) show popups as bottom sheets; TVs and sideways tablets keep their dialogs. */
@Composable
fun usesBottomSheets(): Boolean =
    usesPhoneLayout(LocalFormFactor.current, LocalConfiguration.current.orientation == Configuration.ORIENTATION_PORTRAIT)

/** Where a phone's upright video ends (PhoneHome): its sheets stay below it and leave it undimmed (GitHub #210, trmdi). */
val LocalSheetTop = androidx.compose.runtime.compositionLocalOf { 0.dp }

/**
 * GitHub #210: where [LocalSheetTop] (on the screen) falls in a layout that starts [ownTop] down the screen. A sheet in a
 * window of its own starts below the status bar, and its dimming came out that much lower than the video's edge.
 */
@Composable
fun sheetTopIn(ownTop: androidx.compose.ui.unit.Dp): androidx.compose.ui.unit.Dp =
    LocalSheetTop.current.let { if (it > 0.dp) (it - ownTop).coerceAtLeast(0.dp) else it }

/**
 * A modal bottom sheet: slides up over a dimmed screen, at most 85% of its height (below the video: all the room under it). With [onDismiss], Back,
 * a tap above it or dragging the handle down closes it; without, its owner decides (e.g. its own Back).
 */
@Composable
fun BottomSheet(
    onDismiss: (() -> Unit)?,
    tag: String,
    horizontalPadding: Dp = 16.dp,
    content: @Composable ColumnScope.() -> Unit,
) {
    val scope = rememberCoroutineScope()
    var shown by remember { mutableStateOf(false) }
    var closing by remember { mutableStateOf(false) }
    val animate = ThemeState.animations
    val dismiss: (() -> Unit)? = onDismiss?.let { cb ->
        {
            if (!closing) {
                if (!animate) {
                    cb()
                } else {
                    closing = true
                    shown = false
                    scope.launch {
                        delay(180)
                        cb()
                    }
                }
            }
        }
    }
    if (dismiss != null) BackHandler(onBack = dismiss)
    LaunchedEffect(Unit) { shown = true }
    var drag by remember { mutableFloatStateOf(0f) }
    var ownTop by remember { mutableStateOf(0.dp) }
    val density = androidx.compose.ui.platform.LocalDensity.current
    val dismissThresholdPx = with(density) { 48.dp.toPx() }
    val dismissVelocityPx = with(density) { 400.dp.toPx() }
    val top = sheetTopIn(ownTop)
    val backdrop = LocalNuvioBackdrop.current ?: LocalNuvioAmbientBackdrop.current
    // GitHub #210 (trmdi): a sheet in its own window (Groups, Audio, Subtitles…) took the theme's fullscreen flag, meant for
    // TVs, and hid the phone's status bar, leaving a black strip: it shows the bars as the screen behind it does.
    val sheetView = androidx.compose.ui.platform.LocalView.current
    val behind = androidx.compose.ui.platform.LocalContext.current.activity()?.window?.decorView
    androidx.compose.runtime.SideEffect {
        val window = (sheetView.parent as? androidx.compose.ui.window.DialogWindowProvider)?.window ?: return@SideEffect
        val barShown = behind?.let { androidx.core.view.ViewCompat.getRootWindowInsets(it)?.isVisible(androidx.core.view.WindowInsetsCompat.Type.statusBars()) } == true
        if (barShown) window.clearFlags(android.view.WindowManager.LayoutParams.FLAG_FULLSCREEN)
    }
    if (top > 0.dp) {
        // Its dialog window would dim the video too.
        val view = androidx.compose.ui.platform.LocalView.current
        androidx.compose.runtime.SideEffect { (view.parent as? androidx.compose.ui.window.DialogWindowProvider)?.window?.setDimAmount(0f) }
    }
    val sheetShape = remember { RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp) }
    val closeLabel = t("Close")
    BoxWithConstraints(
        Modifier.fillMaxSize().testTag(tag)
            .onGloballyPositioned { c -> ownTop = with(density) { c.positionOnScreen().y.toDp() } }
            .pointerInput(dismiss) { detectTapGestures { dismiss?.invoke() } },
        contentAlignment = Alignment.BottomCenter,
    ) {
        Box(
            Modifier.fillMaxSize().padding(top = top)
                // Morphe Glass menus Dim: black alpha = menuGlassDim% (default 20 -> #33000000).
                .background(Color.Black.copy(alpha = (app.tiviate.ui.theme.ThemeState.menuGlassDim / 100f).coerceIn(0f, 0.8f)))
                .testTag("${tag}_dim"),
        )
        val maxSheet = if (top > 0.dp && top < maxHeight) maxHeight - top else maxHeight * 0.85f
        AnimatedVisibility(
            shown,
            enter = if (animate) slideInVertically { it } + fadeIn() else androidx.compose.animation.EnterTransition.None,
            exit = if (animate) slideOutVertically { it } + fadeOut() else androidx.compose.animation.ExitTransition.None,
        ) {
            Column(
                Modifier.fillMaxWidth().heightIn(max = maxSheet)
                    .imePadding()
                    .offset { IntOffset(0, drag.roundToInt()) }
                    .nuvioSheetGlass(sheetShape, backdrop = backdrop)
                    .drawWithCache {
                        val strokePx = 1.dp.toPx()
                        val brush = Brush.horizontalGradient(
                            listOf(Color.Transparent, Tokens.GlassRim, Color.Transparent),
                        )
                        onDrawWithContent {
                            drawContent()
                            drawLine(brush, Offset(24.dp.toPx(), strokePx / 2f), Offset((size.width - 24.dp.toPx()).coerceAtLeast(24.dp.toPx()), strokePx / 2f), strokePx)
                        }
                    }
                    .pointerInput(Unit) { detectTapGestures { } } // a tap on the sheet itself doesn't close it
                    .padding(horizontal = horizontalPadding)
                    // Sheets drawn over every screen (the update prompt, the PIN pad) sit outside the screens' own room for
                    // the system bars: their buttons stayed under a phone's three Android buttons (Reddit, gilvicentefc).
                    .navigationBarsPadding()
                    .padding(bottom = 16.dp),
            ) {
                // The handle: 48 dp hit target; drag down to close.
                Box(
                    Modifier.fillMaxWidth().height(48.dp).testTag("${tag}_handle")
                        .then(
                            if (dismiss != null) {
                                Modifier.semantics { onClick(label = closeLabel) { dismiss(); true } }
                            } else {
                                Modifier
                            },
                        )
                        .pointerInput(dismiss, dismissThresholdPx, dismissVelocityPx) {
                            val tracker = VelocityTracker()
                            detectVerticalDragGestures(
                                onDragStart = { tracker.resetTracking() },
                                onDragEnd = {
                                    val vy = tracker.calculateVelocity().y
                                    if (dismiss != null && (drag > dismissThresholdPx || vy > dismissVelocityPx)) dismiss() else drag = 0f
                                },
                                onDragCancel = { drag = 0f },
                            ) { change, dy ->
                                change.consume()
                                tracker.addPosition(change.uptimeMillis, change.position)
                                drag = (drag + dy).coerceAtLeast(0f)
                            }
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    Box(Modifier.size(width = 40.dp, height = 4.dp).background(Tokens.GlassRim, CircleShape))
                }
                content()
            }
        }
    }
}
