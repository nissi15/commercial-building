package rw.diamondhouse.ui.components

import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.foundation.layout.Column
import androidx.compose.animation.core.EaseInOutCubic
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupPositionProvider
import androidx.compose.ui.window.PopupProperties
import kotlin.math.abs
import androidx.compose.ui.draw.blur
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.animation.core.animateDp
import androidx.compose.animation.EnterExitState
import androidx.compose.animation.scaleOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.runtime.mutableStateOf
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.unit.IntSize
import androidx.compose.animation.expandIn
import androidx.compose.animation.shrinkOut
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.text
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import rw.diamondhouse.ui.icons.Lucide
import rw.diamondhouse.ui.theme.Dh
import kotlin.math.roundToInt
import androidx.compose.animation.core.LinearEasing
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.ui.input.pointer.pointerInput

/**
 * An amount whose digits roll to the new value, like a counter. Digits are matched from the right,
 * so units stay units. Screen readers and tests see the whole number as one text.
 */
@Composable
fun RollingText(text: String, style: TextStyle, modifier: Modifier = Modifier) {
    val digits = style.copy(fontFeatureSettings = "tnum")
    Row(modifier.clearAndSetSemantics { this.text = AnnotatedString(text) }) {
        text.forEachIndexed { i, c ->
            val place = text.length - i
            key(place) {
                if (!c.isDigit()) Text(c.toString(), style = digits, maxLines = 1)
                else AnimatedContent(
                    c,
                    transitionSpec = {
                        val up = targetState > initialState
                        // Further left rolls a little longer, so the number settles from right to left.
                        val time = 260 + place * 35
                        (slideInVertically(tween(time)) { if (up) it else -it } + fadeIn(tween(time))) togetherWith
                            (slideOutVertically(tween(time)) { if (up) -it else it } + fadeOut(tween(time / 2))) using
                            SizeTransform(clip = true)
                    },
                    label = "digit",
                ) { Text(it.toString(), style = digits, maxLines = 1) }
            }
        }
    }
}

/**
 * For steps that are hard to undo: the orange knob has to be pulled to the end, so a stray tap does
 * nothing. Screen readers (and tests) can still activate it as one button.
 */
@Composable
fun SlideToConfirm(label: String, onConfirm: () -> Unit, modifier: Modifier = Modifier, icon: ImageVector = Lucide.ArrowRight, danger: Boolean = false) {
    val scope = rememberCoroutineScope()
    val haptics = LocalHapticFeedback.current
    val knob = remember { Animatable(0f) }
    val stretch = remember { Animatable(1f) }
    var width by remember { mutableIntStateOf(0) }
    val inset = with(LocalDensity.current) { 4.dp.toPx() }
    val size = with(LocalDensity.current) { 43.dp.toPx() }
    val end = (width - size - 2 * inset).coerceAtLeast(1f)
    val confirm = {
        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
        onConfirm()
    }
    Box(
        modifier.fillMaxWidth().height(51.dp).clip(CircleShape).background(if (danger) Dh.Danger else Dh.Primary)
            .onSizeChanged { width = it.width }
            .semantics(mergeDescendants = true) { role = Role.Button; onClick(label) { confirm(); true } },
        contentAlignment = Alignment.CenterStart,
    ) {
        Text(
            label, Modifier.align(Alignment.Center).padding(start = 40.dp).alpha((1f - knob.value.coerceAtLeast(0f) / end * 1.6f).coerceIn(0f, 1f)),
            style = MaterialTheme.typography.labelLarge, color = Color.White, maxLines = 1,
        )
        Box(
            Modifier.offset { IntOffset((inset + knob.value).roundToInt(), 0) }.size(43.dp)
                .graphicsLayer {
                    // Squash and stretch: wider and flatter while moving, round again at rest.
                    val s = (stretch.value + abs(knob.velocity) / 9000f).coerceAtMost(1.35f)
                    scaleX = s; scaleY = 1f / s
                }
                .clip(CircleShape).background(if (danger) Color.White else Dh.Accent)
                .draggable(
                    rememberDraggableState { d ->
                        scope.launch {
                            val past = knob.value > end || knob.value < 0f
                            knob.snapTo((knob.value + d * if (past) 0.3f else 1f).coerceIn(-size * 0.4f, end + size * 0.5f))
                        }
                        // Stretch along the way it moves, more the faster it goes.
                        scope.launch { stretch.snapTo((1f + abs(d) / 45f).coerceAtMost(1.32f)) }
                    },
                    Orientation.Horizontal,
                    onDragStopped = {
                        scope.launch { stretch.animateTo(1f, spring(0.35f, 600f)) }
                        if (knob.value > end * 0.85f) {
                            // A small pull back first, then it snaps to the end.
                            knob.animateTo(knob.value - size * 0.12f, tween(90, easing = EaseInOutCubic))
                            knob.animateTo(end, spring(Spring.DampingRatioMediumBouncy))
                            confirm()
                            // Back to the start in case the page stays, for example after an error.
                            delay(700)
                            knob.snapTo(0f)
                        } else knob.animateTo(0f, spring(Spring.DampingRatioMediumBouncy))
                    },
                ),
            contentAlignment = Alignment.Center,
        ) { Icon(icon, null, tint = if (danger) Dh.Danger else Color.White, modifier = Modifier.size(20.dp)) }
    }
}

/**
 * Hold to confirm, like "hold to pay": keep a finger on it and orange fills it from the left, with a
 * small tick every quarter. Let go early and it drains back. Once full, it springs back to size,
 * shows a tick and runs [onConfirm]. Screen readers (and tests) can still activate it as one button.
 */
@Composable
fun HoldToConfirm(label: String, onConfirm: () -> Unit, modifier: Modifier = Modifier, icon: ImageVector = Lucide.Save, holdMillis: Int = 1100) {
    val scope = rememberCoroutineScope()
    val haptics = LocalHapticFeedback.current
    val fill = remember { Animatable(0f) }
    val press = remember { Animatable(1f) }
    var done by remember { mutableStateOf(false) }
    val confirm = {
        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
        onConfirm()
    }
    Box(
        modifier.fillMaxWidth().height(51.dp)
            .graphicsLayer { scaleX = press.value; scaleY = press.value }
            .clip(CircleShape).background(Dh.Primary)
            .semantics(mergeDescendants = true) { role = Role.Button; onClick(label) { confirm(); true } }
            .pointerInput(Unit) {
                detectTapGestures(onPress = {
                    if (done) return@detectTapGestures
                    val run = scope.launch {
                        launch { press.animateTo(0.96f, spring(0.6f, 500f)) }
                        launch {
                            repeat(3) {
                                delay(holdMillis / 4L)
                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            }
                        }
                        fill.animateTo(1f, tween(((1f - fill.value) * holdMillis).toInt().coerceAtLeast(1), easing = LinearEasing))
                        done = true
                        launch { press.animateTo(1f, spring(0.35f, 600f)) }
                        confirm()
                        // Back to the start in case the page stays, for example after an error.
                        delay(900)
                        fill.snapTo(0f); done = false
                    }
                    tryAwaitRelease()
                    if (!done) {
                        run.cancel()
                        scope.launch { press.animateTo(1f, spring(0.5f, 500f)) }
                        scope.launch { fill.animateTo(0f, tween(260, easing = EaseInOutCubic)) }
                    }
                })
            },
        contentAlignment = Alignment.Center,
    ) {
        Box(Modifier.align(Alignment.CenterStart).fillMaxHeight().fillMaxWidth(fill.value).background(Dh.Accent))
        Row(verticalAlignment = Alignment.CenterVertically) {
            AnimatedContent(done, label = "hold icon", transitionSpec = {
                (scaleIn(spring(0.45f, 600f)) + fadeIn(tween(120))) togetherWith (scaleOut(tween(100)) + fadeOut(tween(100)))
            }) { finished ->
                Icon(if (finished) Lucide.Check else icon, null, tint = Color.White, modifier = Modifier.size(19.dp))
            }
            Text(
                if (fill.value > 0f && !done) "Keep holding" else label,
                style = MaterialTheme.typography.labelLarge, color = Color.White, maxLines = 1, modifier = Modifier.padding(start = 8.dp),
            )
        }
    }
}

/** Shows a short message at the top of the screen: `LocalToast.current("Expense saved")`. */
val LocalToast = staticCompositionLocalOf<(String) -> Unit> { {} }

/** A black pill that drops from the top for two seconds, then goes back up. */
@Composable
fun BoxScope.ToastHost(message: MutableState<Pair<String, Long>?>) {
    val shown = message.value
    var last by remember { mutableStateOf("") }
    if (shown != null) last = shown.first
    LaunchedEffect(shown) {
        if (shown != null) { delay(2_200); message.value = null }
    }
    AnimatedVisibility(
        shown != null,
        // Like a phone's top island: a small black pill at the top grows out into the message.
        Modifier.align(Alignment.TopCenter).statusBarsPadding().padding(top = 8.dp).clip(CircleShape),
        enter = expandIn(spring(0.7f, 380f), Alignment.Center) { IntSize(it.width / 3, it.height * 3 / 4) } + fadeIn(tween(90)),
        exit = shrinkOut(tween(220, easing = EaseInOutCubic), Alignment.Center) { IntSize(it.width / 3, it.height * 3 / 4) } + fadeOut(tween(200, 60)),
    ) {
        Row(
            Modifier.clip(CircleShape).background(Dh.Ink).padding(start = 7.dp, end = 18.dp, top = 7.dp, bottom = 7.dp)
                .semantics { liveRegion = LiveRegionMode.Polite; contentDescription = last },
            horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(Modifier.pulse(shown).size(30.dp).clip(CircleShape).background(Dh.Accent), contentAlignment = Alignment.Center) {
                Icon(Lucide.Check, null, tint = Color.White, modifier = Modifier.size(17.dp))
            }
            Text(last, style = MaterialTheme.typography.labelLarge, color = Color.White, maxLines = 1)
        }
    }
}

/** Pulse to confirm: a quick swell and settle each time [key] changes, but not when first shown. */
@Composable
fun Modifier.pulse(key: Any?): Modifier {
    val scale = remember { Animatable(1f) }
    var first by remember { mutableStateOf(true) }
    LaunchedEffect(key) {
        if (first) { first = false; return@LaunchedEffect }
        scale.animateTo(1.12f, tween(110))
        scale.animateTo(1f, spring(Spring.DampingRatioMediumBouncy, Spring.StiffnessMedium))
    }
    return graphicsLayer { scaleX = scale.value; scaleY = scale.value }
}

/** Reveal with a mask: the content is wiped in from the left the first time it shows. */
@Composable
fun Modifier.reveal(delayMillis: Int = 0): Modifier {
    val shown = remember { Animatable(0f) }
    LaunchedEffect(Unit) { shown.animateTo(1f, tween(650, delayMillis, FastOutSlowInEasing)) }
    return drawWithContent { clipRect(right = size.width * shown.value) { this@drawWithContent.drawContent() } }
}

/** Crossfade icons with blur: the old icon blurs and shrinks away while the new one sharpens in. */
@Composable
fun CrossfadeIcon(icon: ImageVector?, tint: Color, modifier: Modifier = Modifier) {
    AnimatedContent(
        icon,
        transitionSpec = {
            (fadeIn(tween(220)) + scaleIn(tween(220), initialScale = 0.6f)) togetherWith
                (fadeOut(tween(160)) + scaleOut(tween(160), targetScale = 0.6f))
        },
        label = "icon",
    ) { shown ->
        if (shown != null) {
            // The blur follows the fade, so the change reads as soft rather than a jump.
            val blur by transition.animateDp(label = "blur") { if (it == EnterExitState.Visible) 0.dp else 4.dp }
            Icon(shown, null, tint = tint, modifier = modifier.blur(blur))
        }
    }
}

/** List rows come in one after another, 50 ms apart, rising a little. Rows past the 12th just appear. */
@Composable
fun Modifier.stagger(index: Int): Modifier {
    val shown = remember { Animatable(if (index >= 12) 1f else 0f) }
    LaunchedEffect(Unit) {
        if (index < 12) { delay(index * 50L); shown.animateTo(1f, tween(280, easing = EaseInOutCubic)) }
    }
    return graphicsLayer { alpha = shown.value; translationY = (1f - shown.value) * 10.dp.toPx() }
}

/** A dropdown that opens in 200 ms from 95 % size and closes in 150 ms. Opens below its anchor. */
@Composable
fun DhMenu(expanded: Boolean, onDismiss: () -> Unit, alignEnd: Boolean = true, content: @Composable ColumnScope.() -> Unit) {
    val state = remember { MutableTransitionState(false) }
    state.targetState = expanded
    if (!state.currentState && !state.targetState && state.isIdle) return
    val gap = with(LocalDensity.current) { 6.dp.roundToPx() }
    val origin = TransformOrigin(if (alignEnd) 1f else 0f, 0f)
    Popup(popupPositionProvider = remember(alignEnd, gap) { BelowAnchor(alignEnd, gap) }, onDismissRequest = onDismiss, properties = PopupProperties(focusable = true)) {
        AnimatedVisibility(
            state,
            enter = fadeIn(tween(200, easing = EaseInOutCubic)) + scaleIn(tween(200, easing = EaseInOutCubic), initialScale = 0.95f, transformOrigin = origin),
            exit = fadeOut(tween(150, easing = EaseInOutCubic)) + scaleOut(tween(150, easing = EaseInOutCubic), targetScale = 0.95f, transformOrigin = origin),
        ) {
            Column(
                Modifier.padding(6.dp).layeredShadow(RoundedCornerShape(18.dp), 1.5f)
                    .clip(RoundedCornerShape(18.dp)).background(Color.White).width(IntrinsicSize.Max).widthIn(min = 180.dp)
                    .heightIn(max = 380.dp).verticalScroll(rememberScrollState()).padding(vertical = 6.dp),
                content = content,
            )
        }
    }
}

private class BelowAnchor(val end: Boolean, val gap: Int) : PopupPositionProvider {
    override fun calculatePosition(anchorBounds: IntRect, windowSize: IntSize, layoutDirection: LayoutDirection, popupContentSize: IntSize): IntOffset {
        val x = if (end) anchorBounds.right - popupContentSize.width else anchorBounds.left
        var y = anchorBounds.bottom + gap
        if (y + popupContentSize.height > windowSize.height) y = anchorBounds.top - popupContentSize.height - gap
        return IntOffset(x.coerceIn(0, maxOf(0, windowSize.width - popupContentSize.width)), y.coerceAtLeast(0))
    }
}
