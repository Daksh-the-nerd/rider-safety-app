package app.riderhealth.profile

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.snapping.rememberSnapFlingBehavior
import androidx.compose.foundation.interaction.collectIsDraggedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.riderhealth.core.ui.Nunito
import kotlin.math.abs

private val RowH = 76.dp

/** Index of the item whose centre is nearest the middle of the list. */
private fun LazyListState.centredIndex(): Int {
    val info = layoutInfo
    val mid = (info.viewportStartOffset + info.viewportEndOffset) / 2
    return info.visibleItemsInfo.minByOrNull { abs(it.offset + it.size / 2 - mid) }?.index ?: firstVisibleItemIndex
}

/**
 * Keeps a scrolling list and a number in step: the list follows the number,
 * and the number follows the list only while the person is dragging it.
 */
@Composable
private fun SyncList(state: LazyListState, index: Int, onIndex: (Int) -> Unit) {
    val dragged by state.interactionSource.collectIsDraggedAsState()
    val centred by remember { derivedStateOf { state.centredIndex() } }
    LaunchedEffect(state) {
        var touched = false
        snapshotFlow { Triple(dragged, state.isScrollInProgress, centred) }.collect { (d, moving, c) ->
            if (d) touched = true
            if (touched) onIndex(c)
            if (!d && !moving) touched = false
        }
    }
    LaunchedEffect(index) {
        if (!state.isScrollInProgress && state.centredIndex() != index) state.scrollToItem(index)
    }
}

/** The big white box showing the chosen number. Tap it to type the number instead. */
@Composable
private fun ValueBox(value: String, unit: String, height: Dp, fontSize: Int, onTap: () -> Unit, label: String) {
    val c = MaterialTheme.colorScheme
    Box(
        Modifier.fillMaxWidth().height(height).clip(RoundedCornerShape(24.dp)).background(c.surface)
            .border(2.dp, c.primary, RoundedCornerShape(24.dp)).clickable(onClick = onTap)
            .semantics { contentDescription = label },
    ) {
        Row(Modifier.align(Alignment.Center), verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(value, fontFamily = Nunito, fontWeight = FontWeight.ExtraBold, fontSize = fontSize.sp, lineHeight = fontSize.sp, color = c.onSurface)
            Text(unit, style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold), color = c.primary, modifier = Modifier.padding(bottom = (fontSize / 9).dp))
        }
        Icon(Icons.Rounded.Edit, null, tint = c.primary, modifier = Modifier.align(Alignment.CenterEnd).padding(end = 18.dp).size(22.dp))
    }
}

/** An up-and-down number wheel (age, height), with the chosen number in a big box in the middle. */
@Composable
fun NumberWheel(range: IntRange, value: Int, unit: String, label: String, onChange: (Int) -> Unit, onTapValue: () -> Unit) {
    val index = (value.coerceIn(range) - range.first)
    val state = rememberLazyListState(initialFirstVisibleItemIndex = index)
    SyncList(state, index) { onChange(range.first + it) }
    Box(Modifier.fillMaxWidth().height(RowH * 5), contentAlignment = Alignment.Center) {
        LazyColumn(
            state = state,
            flingBehavior = rememberSnapFlingBehavior(state),
            contentPadding = PaddingValues(vertical = RowH * 2),
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.fillMaxWidth(),
        ) {
            items(range.count()) { i ->
                val far = abs(i - index) >= 2
                Box(Modifier.height(RowH).fillMaxWidth(), contentAlignment = Alignment.Center) {
                    Text(
                        (range.first + i).toString(),
                        style = MaterialTheme.typography.headlineLarge.copy(fontWeight = FontWeight.Bold),
                        color = if (far) MaterialTheme.colorScheme.outline else MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
        ValueBox(value.toString(), unit, 92.dp, 64, onTapValue, label)
    }
}

/** A side-to-side ruler for weight in kg. */
@Composable
fun WeightRuler(range: IntRange, value: Int, onChange: (Int) -> Unit) {
    val tick = 14.dp
    val index = value.coerceIn(range) - range.first
    val state = rememberLazyListState(initialFirstVisibleItemIndex = index)
    SyncList(state, index) { onChange(range.first + it) }
    val c = MaterialTheme.colorScheme
    BoxWithConstraints(Modifier.fillMaxWidth().height(84.dp)) {
        val side = (maxWidth - tick) / 2
        LazyRow(
            state = state,
            flingBehavior = rememberSnapFlingBehavior(state),
            contentPadding = PaddingValues(horizontal = side),
            modifier = Modifier.fillMaxWidth().semantics { contentDescription = "Weight ruler" },
        ) {
            items(range.count()) { i ->
                val kg = range.first + i
                val major = kg % 5 == 0
                Column(Modifier.width(tick), horizontalAlignment = Alignment.CenterHorizontally) {
                    Box(Modifier.height(44.dp), contentAlignment = Alignment.BottomCenter) {
                        Box(Modifier.width(if (major) 3.dp else 2.dp).height(if (major) 44.dp else 24.dp).clip(RoundedCornerShape(2.dp)).background(if (major) c.outline else c.outlineVariant))
                    }
                    if (major) {
                        Spacer(Modifier.height(8.dp))
                        Text(kg.toString(), style = MaterialTheme.typography.labelMedium, color = c.outline, maxLines = 1, softWrap = false, modifier = Modifier.wrapContentWidth(unbounded = true))
                    }
                }
            }
        }
        Box(Modifier.align(Alignment.TopCenter).padding(top = 0.dp).width(4.dp).height(56.dp).clip(RoundedCornerShape(2.dp)).background(c.primary))
    }
}

@Composable
fun WeightDisplay(value: String, onTap: () -> Unit) = ValueBox(value, "kg", 120.dp, 88, onTap, "Weight")

/** The same big box, now a field to type the number into. The keyboard opens straight away. */
@Composable
fun TypeValueBox(text: String, onText: (String) -> Unit, unit: String, decimals: Boolean, error: Boolean, onDone: () -> Unit) {
    val c = MaterialTheme.colorScheme
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { focus.requestFocus() }
    Box(
        Modifier.fillMaxWidth().height(120.dp).clip(RoundedCornerShape(24.dp)).background(c.surface)
            .border(3.dp, if (error) c.error else c.primary, RoundedCornerShape(24.dp)),
        contentAlignment = Alignment.Center,
    ) {
        Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            BasicTextField(
                value = text,
                onValueChange = { new -> if (new.length <= 5 && new.all { it.isDigit() || (decimals && it == '.') }) onText(new) },
                singleLine = true,
                textStyle = MaterialTheme.typography.displayLarge.copy(fontSize = 88.sp, lineHeight = 88.sp, color = c.onSurface, textAlign = TextAlign.Center),
                cursorBrush = SolidColor(c.primary),
                keyboardOptions = KeyboardOptions(keyboardType = if (decimals) KeyboardType.Decimal else KeyboardType.Number, imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = { onDone() }),
                modifier = Modifier.width(IntrinsicSize.Min).defaultMinSize(minWidth = 60.dp).focusRequester(focus),
            )
            Text(unit, style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold), color = c.primary, modifier = Modifier.padding(bottom = 10.dp))
        }
    }
}
