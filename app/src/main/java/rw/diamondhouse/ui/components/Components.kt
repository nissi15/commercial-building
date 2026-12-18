package rw.diamondhouse.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.graphics.asAndroidPath
import androidx.compose.ui.graphics.addOutline
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.graphicsLayer
import rw.diamondhouse.ui.icons.Lucide
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import rw.diamondhouse.ui.theme.Dh
import java.text.NumberFormat
import java.util.Locale

private val grouping = NumberFormat.getIntegerInstance(Locale.US)

/** RWF has no minor unit, so amounts are whole francs held in a Long. */
fun rwf(amount: Long): String = grouping.format(kotlin.math.abs(amount))

/** 2,100,000 → "2.1M", 620,000 → "620K", matching the prototype's short form. */
fun rwfShort(amount: Long): String = when {
    amount >= 1_000_000 -> trim(amount / 1_000_000.0) + "M"
    amount >= 1_000 -> trim(amount / 1_000.0) + "K"
    else -> rwf(amount)
}

private fun trim(v: Double): String =
    "%.2f".format(Locale.US, v).trimEnd('0').trimEnd('.')

/** Press feedback for rows and links: what follows in the chain sinks a little while pressed. */
@Composable
fun Modifier.pressable(onClick: () -> Unit): Modifier {
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val s by animateFloatAsState(if (pressed) 0.97f else 1f, spring(0.55f, 900f), label = "press")
    return this
        .graphicsLayer { scaleX = s; scaleY = s }
        .clickable(interactionSource = source, indication = null, onClick = onClick)
}

/**
 * A tactile button: put it first in the chain and the whole button, background and all,
 * shrinks under the finger and springs back when let go.
 */
@Composable
fun Modifier.tactile(onClick: () -> Unit, scale: Float = 0.94f): Modifier {
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val s by animateFloatAsState(if (pressed) scale else 1f, spring(0.45f, 700f), label = "tactile")
    return this
        .graphicsLayer { scaleX = s; scaleY = s }
        .clickable(interactionSource = source, indication = null, onClick = onClick)
}

/**
 * Soft shadow in four layers, from a tight 1 dp edge to a wide, faint glow,
 * so cards look lifted rather than outlined. [strength] scales every layer.
 */
fun Modifier.layeredShadow(shape: androidx.compose.ui.graphics.Shape, strength: Float = 1f): Modifier = drawWithCache {
    val outline = shape.createOutline(size, layoutDirection, this)
    val path = androidx.compose.ui.graphics.Path().apply { addOutline(outline) }.asAndroidPath()
    val paints = listOf(
        Triple(1.dp, 1.dp, 0.06f), Triple(5.dp, 3.dp, 0.05f),
        Triple(16.dp, 9.dp, 0.05f), Triple(34.dp, 20.dp, 0.04f),
    ).map { (blur, drop, alpha) ->
        android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
            color = android.graphics.Color.WHITE
            setShadowLayer(blur.toPx(), 0f, drop.toPx(), Color(0xFF172441).copy(alpha = (alpha * strength).coerceAtMost(1f)).toArgb())
        }
    }
    onDrawBehind { drawIntoCanvas { c -> paints.forEach { c.nativeCanvas.drawPath(path, it) } } }
}

@Composable
fun DhCard(
    modifier: Modifier = Modifier,
    padding: PaddingValues = PaddingValues(17.dp),
    onClick: (() -> Unit)? = null,
    spacing: Dp = 12.dp,
    shape: androidx.compose.ui.graphics.Shape = RoundedCornerShape(21.dp),
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(
        modifier
            .then(if (onClick != null) Modifier.tactile(onClick, 0.98f) else Modifier)
            .layeredShadow(shape)
            .clip(shape)
            .background(Dh.Card)
            .padding(padding),
        verticalArrangement = Arrangement.spacedBy(spacing),
        content = content,
    )
}

@Composable
fun Money(amount: Long, size: TextUnit = 37.sp, modifier: Modifier = Modifier, short: Boolean = false, color: Color = Dh.Ink, unit: Color = Dh.Faint) {
    Row(modifier, verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        RollingText(
            if (short) rwfShort(amount) else rwf(amount),
            MaterialTheme.typography.displayLarge.copy(fontSize = size, lineHeight = size * 1.1f, color = color),
            Modifier.pulse(amount),
        )
        Text(
            "RWF",
            style = MaterialTheme.typography.labelLarge.copy(
                fontSize = if (size.value > 30) 16.sp else 13.sp,
                color = unit, fontWeight = FontWeight(650),
            ),
            modifier = Modifier.padding(bottom = if (size.value > 30) 5.dp else 3.dp),
        )
    }
}

@Composable
fun PrimaryButton(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    style: ButtonStyle = ButtonStyle.Primary,
    height: Dp = 47.dp,
) {
    val (bg, fg) = when (style) {
        ButtonStyle.Primary -> Dh.Primary to Color.White
        ButtonStyle.Alt -> Dh.Alt to Dh.Primary
        ButtonStyle.Danger -> Dh.Danger to Color.White
        ButtonStyle.Light -> Color.White to Dh.Primary
        ButtonStyle.Ghost -> Color.White.copy(alpha = 0.14f) to Color.White
    }
    Row(
        modifier
            .tactile(onClick, 0.96f)
            .fillMaxWidth()
            .heightIn(min = height)
            .clip(CircleShape)
            .background(bg)
            .padding(horizontal = 14.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (icon != null) {
            Icon(icon, null, tint = fg, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(7.dp))
        }
        Text(label, style = MaterialTheme.typography.labelLarge, color = fg)
    }
}

/** Light and Ghost sit on a dark or orange card. */
enum class ButtonStyle { Primary, Alt, Danger, Light, Ghost }

@Composable
fun CircleButton(icon: ImageVector, description: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Box(
        modifier.tactile(onClick, 0.9f).size(44.dp).clip(CircleShape).background(Dh.Circle),
        contentAlignment = Alignment.Center,
    ) { Icon(icon, description, tint = Dh.Primary, modifier = Modifier.size(19.dp)) }
}

/** A grey "× Dismiss" pill for closing a panel or pop-up. Screen readers hear "Close". */
@Composable
fun DismissButton(onClick: () -> Unit, modifier: Modifier = Modifier) {
    Row(
        modifier.tactile(onClick, 0.92f).clip(CircleShape).background(Dh.Circle)
            .padding(start = 12.dp, end = 15.dp, top = 9.dp, bottom = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(rw.diamondhouse.ui.icons.Lucide.X, "Close", tint = Dh.Primary, modifier = Modifier.size(16.dp))
        Text("Dismiss", style = MaterialTheme.typography.labelLarge, color = Dh.Primary, modifier = Modifier.padding(start = 6.dp))
    }
}

enum class TagTone { Neutral, Good, Warn }

@Composable
fun Tag(text: String, tone: TagTone = TagTone.Neutral, icon: ImageVector? = null, onDark: Boolean = false) {
    val (bg, fg) = if (onDark) when (tone) {
        TagTone.Neutral -> Color.White.copy(alpha = 0.16f) to Color.White
        TagTone.Good -> Dh.Synced to Color.White
        TagTone.Warn -> Dh.WarnBg to Dh.Warn
    } else when (tone) {
        TagTone.Neutral -> Dh.Chip to Dh.Text
        TagTone.Good -> Dh.GoodBg to Dh.Good
        TagTone.Warn -> Dh.WarnBg to Dh.Warn
    }
    Row(
        Modifier.clip(CircleShape).background(bg).padding(horizontal = 9.dp, vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        if (icon != null) CrossfadeIcon(icon, fg, Modifier.size(14.dp))
        Text(text, style = MaterialTheme.typography.labelSmall, color = fg)
    }
}

/** Segmented filter, e.g. All · Due · Paid · Credit. */
@Composable
fun Segmented(options: List<String>, selected: Int, onSelect: (Int) -> Unit, modifier: Modifier = Modifier) {
    Row(
        modifier.fillMaxWidth().clip(CircleShape).background(Dh.Alt).padding(4.dp),
    ) {
        options.forEachIndexed { i, label ->
            val on = i == selected
            Box(
                Modifier
                    .weight(1f)
                    .tactile({ onSelect(i) }, 0.95f)
                    .clip(CircleShape)
                    .background(if (on) Color.White else Color.Transparent)
                    .padding(vertical = 9.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    label,
                    style = MaterialTheme.typography.labelMedium,
                    color = if (on) Dh.Ink else Dh.Text,
                    fontWeight = if (on) FontWeight(600) else FontWeight(540),
                )
            }
        }
    }
}

@Composable
fun Glyph(icon: ImageVector, size: Dp = 38.dp) {
    Box(Modifier.size(size).clip(CircleShape).background(Dh.Circle), contentAlignment = Alignment.Center) {
        Icon(icon, null, tint = Dh.Primary, modifier = Modifier.size(size * 0.45f))
    }
}

/** A tappable list row: glyph, title and subtitle, trailing content. */
@Composable
fun ListRow(
    title: String,
    subtitle: String? = null,
    icon: ImageVector? = null,
    onClick: (() -> Unit)? = null,
    chevron: Boolean = false,
    trailing: @Composable RowScope.() -> Unit = {},
) {
    Row(
        Modifier
            .fillMaxWidth()
            .then(if (onClick != null) Modifier.pressable(onClick) else Modifier)
            .padding(vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(11.dp),
    ) {
        if (icon != null) Glyph(icon)
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (subtitle != null) Text(subtitle, style = MaterialTheme.typography.bodySmall.copy(fontSize = 13.sp), maxLines = 1)
        }
        trailing()
        if (chevron) Icon(Lucide.ChevronRight, null, tint = Dh.Muted, modifier = Modifier.size(20.dp))
    }
}

/** A row with a switch, green when on. The whole row can be tapped. */
@Composable
fun SwitchRow(title: String, subtitle: String, icon: ImageVector, on: Boolean, change: (Boolean) -> Unit) {
    Box(Modifier.toggleable(on, role = Role.Switch, onValueChange = change)) {
        ListRow(title, subtitle, icon) {
            Switch(
                on, null,
                colors = SwitchDefaults.colors(
                    checkedTrackColor = Dh.Good, checkedThumbColor = Color.White,
                    uncheckedTrackColor = Dh.Alt, uncheckedThumbColor = Color.White, uncheckedBorderColor = Dh.Alt,
                ),
            )
        }
    }
}

@Composable
fun RowDivider() = HorizontalDivider(color = Dh.Divider, thickness = 1.dp)

/** Card that holds rows separated by thin dividers. */
@Composable
fun <T> ListCard(items: List<T>, empty: String = "No matching records", row: @Composable (T) -> Unit) {
    DhCard(padding = PaddingValues(horizontal = 14.dp, vertical = 3.dp)) {
        if (items.isEmpty()) {
            Text(empty, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.fillMaxWidth().padding(vertical = 30.dp), textAlign = androidx.compose.ui.text.style.TextAlign.Center)
        }
        Column {
            items.forEachIndexed { i, item ->
                Column(Modifier.stagger(i)) {
                    if (i > 0) RowDivider()
                    row(item)
                }
            }
        }
    }
}

@Composable
fun ScreenTitle(title: String, subtitle: String? = null, modifier: Modifier = Modifier) {
    // On a page with a back button the title sits beside it instead.
    val slot = LocalHeading.current
    if (slot != null) {
        androidx.compose.runtime.DisposableEffect(title, subtitle) {
            slot.value = title to subtitle
            onDispose { if (slot.value == title to subtitle) slot.value = null }
        }
        return
    }
    Column(modifier.padding(top = 4.dp, bottom = 2.dp)) {
        Text(title, style = MaterialTheme.typography.headlineLarge)
        if (subtitle != null) Text(subtitle, style = MaterialTheme.typography.bodyMedium)
    }
}

/** Sort control from the design: "⇅ Newest first ⌄". Tapping opens the list of orders. */
@Composable
fun <T> SortMenu(options: List<T>, selected: T, label: (T) -> String, onSelect: (T) -> Unit, modifier: Modifier = Modifier) {
    var open by remember { androidx.compose.runtime.mutableStateOf(false) }
    Box(modifier) {
        Row(
            Modifier.clip(CircleShape).pressable { open = true }.padding(horizontal = 8.dp, vertical = 13.dp)
                .semantics { contentDescription = "Sort by " + label(selected) },
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Icon(Lucide.ArrowDownUp, null, tint = Dh.Text, modifier = Modifier.size(16.dp))
            Text(label(selected), style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight(600)))
            Icon(Lucide.ChevronDown, null, tint = Dh.Text, modifier = Modifier.size(16.dp))
        }
        DhMenu(open, { open = false }) {
            options.forEach { option ->
                DropdownMenuItem(
                    text = { Text(label(option), style = MaterialTheme.typography.bodyLarge) },
                    trailingIcon = if (option == selected) {{ Icon(Lucide.Check, null, tint = Dh.Accent, modifier = Modifier.size(18.dp)) }} else null,
                    onClick = { open = false; onSelect(option) },
                )
            }
        }
    }
}

/** Row of month buttons. The chosen one is black and starts in view. */
@Composable
fun MonthPicker(months: List<String>, selected: Int, onSelect: (Int) -> Unit, modifier: Modifier = Modifier) {
    val state = androidx.compose.foundation.lazy.rememberLazyListState(initialFirstVisibleItemIndex = selected.coerceIn(0, (months.size - 1).coerceAtLeast(0)))
    androidx.compose.foundation.lazy.LazyRow(
        modifier.fillMaxWidth(), state = state,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        items(months.size) { i ->
            val on = i == selected
            Box(
                Modifier.tactile({ onSelect(i) })
                    .clip(CircleShape)
                    .background(if (on) Dh.Accent else Dh.Card)
                    .semantics { this.selected = on }
                    .padding(horizontal = 16.dp, vertical = 10.dp),
            ) {
                Text(
                    months[i], style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight(600)),
                    color = if (on) Color.White else Dh.Text,
                )
            }
        }
    }
}

/** A soft diagonal gradient: a lighter shade at the top left, a deeper one at the bottom right. */
fun cardGradient(color: Color): Brush = Brush.linearGradient(
    listOf(lerp(color, Color.White, 0.16f), color, lerp(color, Color.Black, 0.12f)),
    start = Offset(0f, 0f), end = Offset(Float.POSITIVE_INFINITY, Float.POSITIVE_INFINITY),
)

/**
 * A bold card with two fading copies peeking out above it, like a small stack, and a faint dot grain.
 * [frame] puts a 4dp white border round it.
 */
@Composable
fun StackedCard(
    color: Color,
    modifier: Modifier = Modifier,
    frame: Boolean = false,
    padding: PaddingValues = PaddingValues(20.dp),
    content: @Composable ColumnScope.() -> Unit,
) {
    val outer = RoundedCornerShape(if (frame) 25.dp else 21.dp)
    val inner = RoundedCornerShape(21.dp)
    Box(modifier.fillMaxWidth()) {
        Box(Modifier.matchParentSize().padding(start = 24.dp, end = 24.dp, bottom = 24.dp).clip(outer).background(color.copy(alpha = 0.2f)))
        Box(Modifier.matchParentSize().padding(start = 12.dp, end = 12.dp, top = 6.dp, bottom = 18.dp).clip(outer).background(color.copy(alpha = 0.42f)))
        Column(
            Modifier.padding(top = 12.dp).fillMaxWidth()
                .layeredShadow(outer, 1.4f)
                .clip(outer)
                .then(if (frame) Modifier.background(Color.White).padding(4.dp).clip(inner) else Modifier)
                .background(cardGradient(color))
                .drawBehind {
                    drawRect(Brush.radialGradient(
                        listOf(Color.White.copy(alpha = 0.16f), Color.Transparent),
                        center = Offset(size.width * 0.15f, 0f), radius = size.width * 0.75f,
                    ))
                    val step = 13.dp.toPx(); val r = 0.9.dp.toPx()
                    var y = step / 2
                    while (y < size.height) {
                        var x = step / 2
                        while (x < size.width) { drawCircle(Color.White.copy(alpha = 0.07f), r, Offset(x, y)); x += step }
                        y += step
                    }
                }
                .padding(padding),
            content = content,
        )
    }
}
