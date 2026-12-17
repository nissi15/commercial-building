package rw.diamondhouse.ui.components

import kotlinx.coroutines.launch
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.OffsetMapping
import androidx.compose.ui.text.input.TransformedText
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import rw.diamondhouse.domain.Phone
import rw.diamondhouse.ui.icons.Lucide
import rw.diamondhouse.ui.theme.Dh
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.util.Locale

private val dayMonthYear = DateTimeFormatter.ofPattern("d MMM yyyy", Locale.UK)

/** 2027-01-18 → "18 Jan 2027". */
fun dateText(d: LocalDate): String = d.format(dayMonthYear)

/** A page opened from a tab: back button, scrolling content, and buttons fixed at the bottom. */
@Composable
fun SubPage(
    back: () -> Unit,
    middle: String = "",
    showBack: Boolean = true,
    action: @Composable () -> Unit = {},
    bottom: (@Composable ColumnScope.() -> Unit)? = null,
    endSpace: androidx.compose.ui.unit.Dp = 18.dp,
    /** True while the bottom asks to confirm something: the page behind it dims, so the question stands out. */
    focus: Boolean = false,
    content: @Composable ColumnScope.() -> Unit,
) {
    val behind by androidx.compose.animation.core.animateFloatAsState(if (focus) 0.3f else 1f, label = "focus")
    Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().imePadding()) {
        Column(
            Modifier.weight(1f).graphicsLayer { alpha = behind }.verticalScroll(rememberScrollState()).padding(horizontal = 14.dp),
            verticalArrangement = Arrangement.spacedBy(11.dp),
        ) {
            if (showBack) Row(Modifier.fillMaxWidth().padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                CircleButton(Lucide.ArrowLeft, "Back", back)
                Text(middle, Modifier.weight(1f), textAlign = TextAlign.Center, style = MaterialTheme.typography.bodyMedium)
                Box(Modifier.size(40.dp)) { action() }
            }
            content()
            Spacer(Modifier.height(endSpace))
        }
        if (bottom != null) {
            Column(
                Modifier.fillMaxWidth().padding(start = 14.dp, end = 14.dp, top = 8.dp, bottom = 12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp), content = bottom,
            )
        }
    }
}

/** "Balance due ........ 150,000 RWF" */
@Composable
fun SumRow(label: String, value: String, big: Boolean = false) {
    Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(
            label, Modifier.weight(1f),
            style = MaterialTheme.typography.bodyMedium.copy(
                color = if (big) Dh.Ink else Dh.Muted, fontWeight = if (big) FontWeight(540) else FontWeight(430),
            ),
        )
        Text(
            value, Modifier.padding(start = 12.dp), textAlign = TextAlign.End,
            style = if (big) MaterialTheme.typography.headlineSmall else MaterialTheme.typography.titleSmall,
        )
    }
}

@Composable
fun Note(text: String, error: Boolean = false) {
    Text(
        text, Modifier.padding(horizontal = 4.dp),
        style = MaterialTheme.typography.bodyMedium.copy(fontSize = 13.sp, lineHeight = 19.sp),
        color = if (error) Dh.Danger else Dh.Muted,
    )
}

/** Section heading with an optional action on the right. */
@Composable
fun SectionLabel(text: String, action: String? = null, onAction: () -> Unit = {}) {
    Row(Modifier.fillMaxWidth().padding(start = 2.dp, end = 2.dp, top = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(text, Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
        if (action != null) Text(action, Modifier.pressable(onAction).padding(6.dp), style = MaterialTheme.typography.labelMedium, color = Dh.Muted)
    }
}

/** One line of a form: icon and label on the left, the control on the right. */
@Composable
fun FieldRow(icon: ImageVector, label: String, onClick: (() -> Unit)? = null, control: @Composable () -> Unit) {
    Row(
        Modifier.fillMaxWidth().then(if (onClick != null) Modifier.pressable(onClick) else Modifier).heightIn(min = 52.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, null, tint = Dh.Primary, modifier = Modifier.size(18.dp))
        Text(label, Modifier.padding(start = 9.dp, end = 12.dp), style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight(540)))
        Box(Modifier.weight(1f), contentAlignment = Alignment.CenterEnd) { control() }
    }
}

@Composable
fun FieldValue(text: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(text, style = MaterialTheme.typography.bodyLarge)
        Icon(Lucide.ChevronDown, null, tint = Dh.Text, modifier = Modifier.padding(start = 4.dp).size(16.dp))
    }
}

/** A form line that opens a list of choices. */
@Composable
fun <T> ChoiceRow(icon: ImageVector, label: String, options: List<T>, selected: T, text: (T) -> String, onSelect: (T) -> Unit) {
    var open by remember { mutableStateOf(false) }
    FieldRow(icon, label, onClick = { open = true }) {
        FieldValue(text(selected))
        DropdownMenu(open, { open = false }, shape = RoundedCornerShape(18.dp), containerColor = Color.White) {
            options.forEach { o ->
                DropdownMenuItem(
                    text = { Text(text(o), style = MaterialTheme.typography.bodyLarge) },
                    trailingIcon = if (o == selected) {{ Icon(Lucide.Check, null, tint = Dh.Accent, modifier = Modifier.size(18.dp)) }} else null,
                    onClick = { open = false; onSelect(o) },
                )
            }
        }
    }
}

/** A form line the manager types in. */
@Composable
fun TextRow(
    icon: ImageVector, label: String, value: String, onChange: (String) -> Unit,
    hint: String = "", keyboard: KeyboardType = KeyboardType.Text, show: VisualTransformation = VisualTransformation.None,
) {
    FieldRow(icon, label) {
        if (value.isEmpty()) Text(hint, style = MaterialTheme.typography.bodyLarge, color = Dh.Muted)
        BasicTextField(
            value, onChange, Modifier.fillMaxWidth().semantics { contentDescription = label },
            textStyle = MaterialTheme.typography.bodyLarge.copy(textAlign = TextAlign.End), singleLine = true,
            keyboardOptions = KeyboardOptions(
                keyboardType = keyboard, imeAction = ImeAction.Next,
                capitalization = if (keyboard == KeyboardType.Text) KeyboardCapitalization.Words else KeyboardCapitalization.None,
            ),
            visualTransformation = show,
        )
    }
}

/** A form field with room for a few sentences. */
@Composable
fun LongTextRow(label: String, value: String, onChange: (String) -> Unit, hint: String) {
    Column(Modifier.fillMaxWidth().padding(vertical = 14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(label, style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight(540)))
        Box(Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(Dh.Canvas).heightIn(min = 110.dp).padding(13.dp)) {
            if (value.isEmpty()) Text(hint, style = MaterialTheme.typography.bodyLarge, color = Dh.Muted)
            BasicTextField(
                value, onChange, Modifier.fillMaxWidth().heightIn(min = 84.dp).semantics { contentDescription = label },
                textStyle = MaterialTheme.typography.bodyLarge, keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
            )
        }
    }
}

/** A form line for a phone number, checked while it is typed. */
@Composable
fun PhoneRow(label: String, value: String, hint: String, onChange: (String) -> Unit) {
    val problem = Phone.check(value)
    Column {
        TextRow(Lucide.Phone, label, value, { onChange(Phone.typed(it)) }, hint, KeyboardType.Phone)
        if (problem != null) Text(
            problem.text, Modifier.fillMaxWidth().padding(bottom = 12.dp), textAlign = TextAlign.End,
            style = MaterialTheme.typography.bodySmall.copy(fontSize = 13.sp), color = if (problem.unfinished) Dh.Muted else Dh.Danger,
        )
    }
}

/** A form line for an amount in RWF. Null or 0 shows as empty. */
@Composable
fun AmountRow(icon: ImageVector, label: String, value: Long?, onChange: (Long?) -> Unit) = TextRow(
    icon, label, value?.takeIf { it > 0 }?.toString().orEmpty(),
    { typed -> onChange(typed.filter(Char::isDigit).take(9).toLongOrNull()) }, "0 RWF", KeyboardType.Number, GroupedDigits,
)

/** A form line that opens a calendar. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DateRow(icon: ImageVector, label: String, date: LocalDate, onChange: (LocalDate) -> Unit) {
    var open by remember { mutableStateOf(false) }
    FieldRow(icon, label, onClick = { open = true }) { FieldValue(dateText(date)) }
    if (open) {
        val state = rememberDatePickerState(
            initialSelectedDateMillis = date.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli(), yearRange = 2000..2060,
        )
        DatePickerDialog(
            onDismissRequest = { open = false },
            confirmButton = {
                TextButton({
                    open = false
                    state.selectedDateMillis?.let { onChange(Instant.ofEpochMilli(it).atZone(ZoneOffset.UTC).toLocalDate()) }
                }) { Text("OK") }
            },
            dismissButton = { TextButton({ open = false }) { Text("Cancel") } },
        ) { DatePicker(state, showModeToggle = true) }
    }
}

/** A rounded choice button. Orange when chosen. */
@Composable
fun PillButton(label: String, onClick: () -> Unit, modifier: Modifier = Modifier, icon: ImageVector? = null, on: Boolean = false) {
    Row(
        modifier.clip(CircleShape).background(if (on) Dh.Accent else Dh.Chip).pressable(onClick)
            .semantics { selected = on; role = Role.RadioButton }
            .heightIn(min = 40.dp).padding(horizontal = 12.dp),
        horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically,
    ) {
        val color = if (on) Color.White else Dh.Text
        if (icon != null) Icon(icon, null, tint = color, modifier = Modifier.padding(end = 7.dp).size(17.dp))
        Text(label, style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight(600)), color = color)
    }
}

/** Shows typed digits with thousands separators: 100000 → 100,000. The field itself holds only digits. */
object GroupedDigits : VisualTransformation {
    override fun filter(text: AnnotatedString): TransformedText {
        val raw = text.text
        val out = raw.reversed().chunked(3).joinToString(",").reversed()
        return TransformedText(
            AnnotatedString(out),
            object : OffsetMapping {
                override fun originalToTransformed(offset: Int): Int {
                    val digitsAfter = raw.length - offset
                    val commasAfter = if (digitsAfter == 0) 0 else (digitsAfter - 1) / 3
                    return out.length - digitsAfter - commasAfter
                }
                override fun transformedToOriginal(offset: Int): Int = out.take(offset).count { it != ',' }
            },
        )
    }
}

/** Receipt paper: rounded top, scalloped bottom edge. */
object TicketShape : Shape {
    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline = with(density) {
        val r = 21.dp.toPx()
        val count = (size.width / 14.dp.toPx()).toInt().coerceAtLeast(1)
        val w = size.width / count
        val d = 4.dp.toPx()
        val base = size.height - d
        Outline.Generic(Path().apply {
            moveTo(0f, r)
            quadraticTo(0f, 0f, r, 0f)
            lineTo(size.width - r, 0f)
            quadraticTo(size.width, 0f, size.width, r)
            lineTo(size.width, base)
            for (i in count downTo 1) quadraticTo((i - 0.5f) * w, base + 2 * d, (i - 1) * w, base)
            close()
        })
    }
}

/**
 * A short form that slides up over the page instead of opening a new one. [content] gets `done`,
 * which slides the panel away and then calls [close].
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FormSheet(title: String, close: () -> Unit, content: @Composable ColumnScope.(done: () -> Unit) -> Unit) {
    val state = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val scope = rememberCoroutineScope()
    val done: () -> Unit = { scope.launch { state.hide() }.invokeOnCompletion { close() } }
    ModalBottomSheet(
        onDismissRequest = close, sheetState = state, containerColor = Dh.Canvas,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
    ) {
        Column(
            Modifier.fillMaxWidth().imePadding().verticalScroll(rememberScrollState())
                .padding(start = 14.dp, end = 14.dp, bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(11.dp),
        ) {
            Text(title, style = MaterialTheme.typography.headlineSmall, modifier = Modifier.padding(start = 4.dp, bottom = 2.dp))
            content(done)
        }
    }
}
