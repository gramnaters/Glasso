package app.tiviate.ui.components

import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.tv.material3.Icon
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ContentPaste
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Check
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.offset
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import androidx.compose.ui.layout.layoutId
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.tv.material3.Text
import app.tiviate.ui.glass.nuvioCardGlass
import app.tiviate.ui.theme.Tokens
import app.tiviate.ui.t

/**
 * Remote-friendly text input using the TV "click to edit" pattern: the field is an ordinary focusable
 * row (so the D-pad moves freely between fields), OK starts editing and opens the keyboard, and the
 * keyboard's Next/Done key returns to D-pad navigation on the following field.
 */
@Composable
fun TvTextField(
    label: String,
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    tag: String? = null,
    hint: String = "",
    keyboardType: KeyboardType = KeyboardType.Uri,
    password: Boolean = false,
    /** The keyboard's action key; Search fires [onSearch] instead of moving the focus down. */
    imeAction: ImeAction = ImeAction.Next,
    onSearch: (() -> Unit)? = null,
    /** Touch devices only: a clear button while the field has text. */
    clearable: Boolean = false,
    /** Search's bar: a taller pill with bigger text and [leadingIcon] at its start. */
    pill: Boolean = false,
    leadingIcon: ImageVector? = null,
    /** Room kept free at the end, for a button laid over the field (Search's microphone). */
    endRoom: androidx.compose.ui.unit.Dp = 0.dp,
    /** Work running for what was typed (a search): a spinner in place of [leadingIcon]. */
    busy: Boolean = false,
    /** Touch devices only: show the clipboard Paste button. Hidden by default on pills/search fields. */
    pasteable: Boolean = !pill,
    /** Optional inline validation error displayed below the field in [Tokens.Danger]. */
    error: String? = null,
) {
    @Composable
    fun Lead(start: androidx.compose.ui.unit.Dp) {
        val m = Modifier.padding(start = start).size(22.dp)
        if (busy && app.tiviate.ui.theme.ThemeState.loadingSpinner) Spinner(22.dp, m.then(if (tag != null) Modifier.testTag("${tag}_busy") else Modifier))
        else leadingIcon?.let { Icon(it, contentDescription = null, tint = Tokens.TextSecondary, modifier = m) }
    }
    val focusManager = LocalFocusManager.current
    val shape = remember(pill) { if (pill) Tokens.PillShape else RoundedCornerShape(14.dp) }
    val textSize = if (pill) 17.sp else Tokens.BodySize
    val keyboard = androidx.compose.ui.platform.LocalSoftwareKeyboardController.current
    // Phones and tablets: a tap goes straight into the field (the TV "OK to edit" step swallowed taps).
    val touch = app.tiviate.ui.LocalFormFactor.current != app.tiviate.ui.FormFactor.TV
    var editing by remember { mutableStateOf(false) }
    var rowFocused by remember { mutableStateOf(false) }
    val input = remember { FocusRequester() }
    val closeKeyboard = { keyboard?.hide(); Unit }
    val finish = {
        editing = false
        closeKeyboard()
        focusManager.moveFocus(FocusDirection.Down)
        Unit
    }
    LaunchedEffect(editing) { if (editing) runCatching { input.requestFocus() } }

    val field = @Composable { fieldModifier: Modifier ->
            BasicTextField(
                value = value,
                onValueChange = onValueChange,
                singleLine = true,
                textStyle = TextStyle(color = Tokens.Text, fontSize = textSize),
                cursorBrush = SolidColor(Tokens.Cyan),
                visualTransformation = if (password) PasswordVisualTransformation() else VisualTransformation.None,
                keyboardOptions = KeyboardOptions(
                    keyboardType = if (password) KeyboardType.Password else keyboardType,
                    imeAction = if (onSearch != null) ImeAction.Search else imeAction,
                    autoCorrectEnabled = false,
                ),
                keyboardActions = KeyboardActions(
                    onNext = { finish() },
                    onDone = { finish() },
                    onSearch = { closeKeyboard(); editing = false; onSearch?.invoke() },
                ),
                modifier = fieldModifier
                    .focusRequester(input)
                    .focusProperties { canFocus = editing || touch }
                    .onFocusChanged { rowFocused = it.isFocused; if (!it.isFocused && editing) { editing = false; closeKeyboard() } }
                    .then(if (label.isNotEmpty()) Modifier.semantics { contentDescription = label } else Modifier)
                    .then(if (tag != null) Modifier.testTag("${tag}_input") else Modifier)
                    // While editing without the keyboard shown, Up/Down still leave the field.
                    .onPreviewKeyEvent { e ->
                        if (e.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                        when (e.key) {
                            Key.DirectionDown -> { editing = false; focusManager.moveFocus(FocusDirection.Down) }
                            Key.DirectionUp -> { editing = false; focusManager.moveFocus(FocusDirection.Up) }
                            else -> false
                        }
                    }
                    .padding(horizontal = 14.dp, vertical = if (pill) 16.dp else 12.dp),
                decorationBox = { inner ->
                    if (value.isEmpty() && hint.isNotEmpty()) {
                        Text(hint, maxLines = 1, overflow = TextOverflow.Ellipsis, style = TextStyle(color = Tokens.TextSecondary, fontSize = textSize))
                    }
                    inner()
                },
            )
    }

    // On TV the caller's modifier goes on this column: a Row weight passed in (Search) worked vertically on the field
    // inside and stretched it over the screen, hiding the results (GitHub #52, 0.8.0). Touch puts it on the field below.
    Column((if (touch) Modifier else modifier).fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        if (label.isNotEmpty()) Text(label, style = TextStyle(color = Tokens.TextSecondary, fontSize = Tokens.CaptionSize, fontWeight = FontWeight.Medium))
        if (touch) {
            val context = androidx.compose.ui.platform.LocalContext.current
            val haptics = androidx.compose.ui.platform.LocalHapticFeedback.current
            val edge = when {
                error != null -> Tokens.Danger
                rowFocused -> Tokens.Cyan
                else -> Tokens.TextSecondary.copy(alpha = 0.45f)
            }
            Row(
                Modifier.fillMaxWidth()
                    .nuvioCardGlass(
                        shape = shape,
                        tint = if (pill) Tokens.GlassTintStrong else Tokens.GlassTintSubtle,
                        fallback = if (pill) Tokens.Surface else Tokens.Raised,
                        blurRadius = 18.dp,
                        allowLiveLens = !pill,
                    )
                    .border(1.dp, edge, shape)
                    .then(if (tag != null) Modifier.testTag(tag) else Modifier),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                // A fixed height and the caller modifier on the field itself: a RowScope weight passed in
                // would be honored by this Column on the wrong axis and stretch the row over half the
                // screen (measured on a phone), pushing the text under whatever comes next.
                // At least 52 dp: a large system font still fits (review of PR #64).
                Lead(18.dp)
                Box(Modifier.weight(1f).heightIn(min = 52.dp), contentAlignment = Alignment.CenterStart) {
                    field(Modifier.fillMaxWidth().then(modifier))
                }
                if (endRoom > 0.dp) Spacer(Modifier.width(endRoom))
                // Clear: wipes the field at once (typing and deleting work, but a hidden caret made it look stuck).
                if (clearable && value.isNotEmpty()) Box(
                    Modifier.size(48.dp)
                        .focusProperties { canFocus = false }
                        .clickable(onClickLabel = t("Clear")) { onValueChange("") }
                        .then(if (tag != null) Modifier.testTag("${tag}_clear") else Modifier),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(Icons.Rounded.Close, contentDescription = t("Clear"), tint = Tokens.TextSecondary, modifier = Modifier.size(22.dp))
                }
                // Paste replaces the field with the copied text (links and logins are usually copied whole).
                if (pasteable) Box(
                    Modifier.size(48.dp)
                        .focusProperties { canFocus = false }
                        .clickable(onClickLabel = t("Paste")) {
                            val clip = context.getSystemService(android.content.ClipboardManager::class.java)
                                ?.primaryClip?.takeIf { it.itemCount > 0 }?.getItemAt(0)?.coerceToText(context)?.toString()
                            if (!clip.isNullOrEmpty()) {
                                haptics.performHapticFeedback(androidx.compose.ui.hapticfeedback.HapticFeedbackType.VirtualKey)
                                onValueChange(if (password) clip else clip.trim())
                            }
                        }
                        .then(if (tag != null) Modifier.testTag("${tag}_paste") else Modifier),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(Icons.Rounded.ContentPaste, contentDescription = t("Paste"), tint = Tokens.TextSecondary, modifier = Modifier.size(22.dp))
                }
            }
        } else {
            FocusSurface(
                onClick = { editing = true },
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 52.dp)
                    .nuvioCardGlass(
                        shape = shape,
                        tint = if (pill) Tokens.GlassTintStrong else Tokens.GlassTintSubtle,
                        fallback = if (pill) Tokens.Surface else Tokens.Raised,
                        blurRadius = 18.dp,
                        allowLiveLens = !pill,
                    )
                    .then(if (error != null) Modifier.border(1.dp, Tokens.Danger, shape) else Modifier)
                    .then(if (tag != null) Modifier.testTag(tag) else Modifier),
                shape = shape,
                scale = 1f,
                // The glass modifier supplies the resting fill; this keeps the TV focus tint translucent too.
                container = Color.Transparent,
                focusedContainer = Tokens.FocusTint,
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Lead(20.dp)
                    // An air mouse clicks the text itself, which takes no focus until editing: the click went nowhere (TOX3
                    // report #70). Seen first and left for the field, it starts editing as OK does.
                    Box(Modifier.weight(1f)) {
                        field(
                            Modifier.fillMaxWidth().pointerInput(Unit) {
                                awaitEachGesture {
                                    awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                                    if (waitForUpOrCancellation(PointerEventPass.Initial) != null) editing = true
                                }
                            },
                        )
                    }
                    if (endRoom > 0.dp) Spacer(Modifier.width(endRoom))
                }
            }
        }
        error?.let {
            Text(it, style = TextStyle(color = Tokens.Danger, fontSize = Tokens.CaptionSize))
        }
    }
}

@Composable
fun ActionButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    primary: Boolean = false,
    tag: String? = null,
    icon: ImageVector? = null,
    danger: Boolean = false,
    enabled: Boolean = true,
    loading: Boolean = false,
) {
    val active = enabled && !loading
    val fg = when {
        primary -> if (Tokens.Cyan.luminance() > 0.52f) Tokens.SwitchDarkKnob else Color.White
        danger -> Tokens.Danger
        else -> Tokens.Text
    }
    val glass = !primary
    val glassModifier = if (glass) {
        Modifier.nuvioCardGlass(
            shape = Tokens.PillShape,
            tint = if (danger) Tokens.Danger.copy(alpha = 0.14f) else Tokens.GlassTintStrong,
            fallback = if (danger) Tokens.Danger.copy(alpha = 0.18f).compositeOver(Tokens.Raised) else Tokens.Raised,
            blurRadius = 16.dp,
            allowLiveLens = false,
        )
    } else {
        Modifier
    }
    FocusSurface(
        onClick = { if (active) onClick() },
        modifier = modifier
            .heightIn(min = 48.dp)
            .alpha(if (enabled || loading) 1f else 0.45f)
            .then(if (tag != null) Modifier.testTag(tag) else Modifier)
            .then(glassModifier),
        shape = Tokens.PillShape,
        container = when {
            primary -> Tokens.Cyan
            else -> Color.Transparent
        },
        focusedContainer = when {
            primary -> Tokens.Text
            danger -> Tokens.Danger.copy(alpha = 0.3f).compositeOver(Tokens.Raised)
            else -> Color.White.copy(alpha = 0.20f)
        },
    ) {
        Row(
            // Centred: a button stretched to the full width (a phone's Play) keeps its words in the middle.
            Modifier.align(Alignment.Center).padding(horizontal = if (icon != null || loading) 16.dp else 20.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            if (loading && app.tiviate.ui.theme.ThemeState.loadingSpinner) {
                Spinner(16.dp)
            } else {
                icon?.let { Icon(it, contentDescription = null, tint = fg, modifier = Modifier.size(18.dp)) }
            }
            Text(text, maxLines = 1, overflow = TextOverflow.Ellipsis, style = TextStyle(color = fg, fontSize = Tokens.BodySize, fontWeight = FontWeight.SemiBold))
        }
    }
}

/** A small rounded info chip: an icon and a short text (channels, last update, account state). */
@Composable
fun InfoChip(icon: ImageVector, text: String, tint: Color = Tokens.TextSecondary) {
    Row(
        Modifier.background(Tokens.Raised, Tokens.PillShape).padding(horizontal = 12.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(16.dp))
        Text(text, maxLines = 1, style = TextStyle(color = if (tint == Tokens.TextSecondary) Tokens.Text else tint, fontSize = Tokens.CaptionSize, fontWeight = FontWeight.Medium))
    }
}

/**
 * Where Left goes from a settings row: the open section in the TV settings' list (GitHub #105, Denio-7: Left from the
 * TV guide's rows went to the "Add a guide link" field further down, which starts a little further left than the rows,
 * and Left inside a field only moves its cursor). Null elsewhere, and inside dialogs: Left searches as usual.
 */
val LocalRowLeft = androidx.compose.runtime.compositionLocalOf<FocusRequester?> { null }

/** [LocalRowLeft] as this row's Left, when there is one. */
fun Modifier.leftTo(row: FocusRequester?): Modifier = if (row == null) this else focusProperties { left = row }

@Composable
fun ToggleRow(
    label: String,
    checked: Boolean,
    onToggle: () -> Unit,
    modifier: Modifier = Modifier,
    tag: String? = null,
    caption: String? = null,
    icon: ImageVector? = null,
    enabled: Boolean = true,
) {
    val badge = icon ?: LocalRowIcon.current(tag)
    val touch = app.tiviate.ui.LocalFormFactor.current != app.tiviate.ui.FormFactor.TV
    val stateText = if (checked) t("On") else t("Off")
    FocusSurface(
        onClick = { if (enabled) onToggle() },
        modifier = modifier
            .focusIfTarget(tag)
            .leftTo(LocalRowLeft.current)
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .alpha(if (enabled) 1f else 0.45f)
            .semantics {
                role = Role.Switch
                stateDescription = stateText
            }
            .layoutId(GroupedRow)
            .then(if (tag != null) Modifier.testTag(tag) else Modifier),
        shape = Tokens.RowShape,
        scale = if (touch) 1f else 1.01f,
        container = Color.Transparent,
        focusedContainer = Color.White.copy(alpha = 0.10f),
    ) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            badge?.let { RowIcon(it) }
            RowText(label, caption, Modifier.weight(1f))
            Switch(checked, enabled = enabled)
        }
    }
}

/**
 * Marks a list row (a setting): Settings draws consecutive rows in one rounded panel with thin lines between them
 * (design A). Elsewhere it changes nothing.
 */
object GroupedRow

/** Settings' search and Ask Tiviate's "Open it": the tag of the row that takes the focus as soon as it shows (then null). */
val LocalRowTarget = androidx.compose.runtime.staticCompositionLocalOf<androidx.compose.runtime.MutableState<String?>?> { null }

/** Focuses this row once when it is the one [LocalRowTarget] names; the scroll brings it into view. */
@Composable
fun Modifier.focusIfTarget(tag: String?): Modifier {
    val target = LocalRowTarget.current
    if (tag == null || target == null || target.value != tag) return this
    val requester = remember { FocusRequester() }
    LaunchedEffect(Unit) { app.tiviate.ui.player.focusSoon(requester); target.value = null }
    return focusRequester(requester)
}

/** The icon a row shows for its test tag (Settings gives each setting one); none elsewhere. */
val LocalRowIcon = androidx.compose.runtime.staticCompositionLocalOf<(String?) -> ImageVector?> { { null } }

/** A row's icon in BitChord's minimal monochrome style (red for destructive rows). */
@Composable
fun RowIcon(icon: ImageVector, danger: Boolean = false) {
    val tint = if (danger) Tokens.Danger else Tokens.Text.copy(alpha = 0.90f)
    Box(Modifier.size(28.dp), contentAlignment = Alignment.Center) {
        Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(21.dp))
    }
}

/** A setting's name, with its help line under it in the same row. */
@Composable
fun RowText(label: String, caption: String?, modifier: Modifier = Modifier, color: Color = Tokens.Text) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(3.dp)) {
        Text(label, style = TextStyle(color = color, fontSize = Tokens.BodySize, fontWeight = FontWeight.Medium))
        caption?.let { Text(it, style = TextStyle(color = Tokens.TextSecondary, fontSize = Tokens.CaptionSize, lineHeight = 17.sp)) }
    }
}

/** Pill toggle switch: accent-gradient track when on, neutral dark track when off, white circular knob. */
@Composable
fun Switch(checked: Boolean, modifier: Modifier = Modifier, enabled: Boolean = true) {
    val knobX by androidx.compose.animation.core.animateDpAsState(if (checked) 23.dp else 3.dp, Tokens.motion(), label = "switch")
    val darkKnob = checked && Tokens.Cyan.luminance() > 0.72f
    Box(
        modifier
            .size(width = 50.dp, height = 30.dp)
            .alpha(if (enabled) 1f else 0.5f)
            .then(
                if (checked) Modifier.background(Tokens.BrandGradient, Tokens.PillShape)
                else Modifier.background(Tokens.SwitchOffTrack, Tokens.PillShape),
            ),
        contentAlignment = Alignment.CenterStart,
    ) {
        Box(
            Modifier
                .offset(x = knobX)
                .size(24.dp)
                .background(if (darkKnob) Tokens.SwitchDarkKnob else Color.White, androidx.compose.foundation.shape.CircleShape),
        )
    }
}
