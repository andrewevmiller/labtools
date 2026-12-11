package com.example.labtools.feature.protein

import com.example.labtools.core.ui.ScreenPlacemat
import android.content.ClipboardManager
import android.content.Context
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.labtools.calc.common.fixed
import com.example.labtools.core.ui.FieldErrorText
import com.example.labtools.core.ui.FieldLabel
import com.example.labtools.core.ui.Hairline
import com.example.labtools.core.ui.LocalSheet
import com.example.labtools.core.ui.ScreenPadding
import com.example.labtools.core.ui.SectionGap
import com.example.labtools.core.ui.SheetField
import com.example.labtools.core.ui.SheetType
import kotlin.math.max

/** Display text for a number: "–" when missing. Display only, never parsed back. */
internal fun fmt(value: Double?, decimals: Int): String =
    if (value != null && value.isFinite()) fixed(value, decimals) else "–"

/** A screen column with the sheet's padding and section gap, scrolling vertically, closed by a placemat. */
@Composable
internal fun ScreenColumn(modifier: Modifier = Modifier, seed: Int, content: @Composable ColumnScope.() -> Unit) {
    Column(
        modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = ScreenPadding, vertical = ScreenPadding),
        verticalArrangement = Arrangement.spacedBy(SectionGap),
    ) {
        content()
        // Each protein screen passes its own seed, so each has its own contours.
        ScreenPlacemat(seed = seed)
    }
}

/** The status banner: the exact [AssayStatus] text. CHECK states are filled. */
@Composable
fun StatusBanner(text: String, modifier: Modifier = Modifier) {
    val c = LocalSheet.current
    val check = text.startsWith("CHECK")
    Row(
        modifier
            .fillMaxWidth()
            .background(if (check) c.frameEmpty else c.ground)
            .border(Hairline, c.hairline)
            .padding(12.dp)
            .testTag("statusBanner"),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (check) {
            Box(Modifier.size(10.dp).background(c.red))
            Spacer(Modifier.width(10.dp))
        }
        Text(text, style = SheetType.caption.copy(fontSize = 15.sp, lineHeight = 20.sp), color = c.ink)
    }
}

/** A labelled numeric field with the inline "Enter a number." error. */
@Composable
internal fun NumberField(
    label: String,
    text: String,
    tag: String,
    onChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    keyboardType: KeyboardType = KeyboardType.Decimal,
) {
    val invalid = isNumberError(text)
    Column(modifier.fillMaxWidth().testTag(tag)) {
        FieldLabel(label)
        Spacer(Modifier.height(6.dp))
        SheetField(
            value = text,
            onValueChange = onChange,
            description = label,
            modifier = Modifier.fillMaxWidth().testTag("$tag.input"),
            keyboardType = keyboardType,
            isError = invalid,
            errorText = if (invalid) "Enter a number." else null,
        )
        FieldErrorText(if (invalid) "Enter a number." else null, tag = "$tag.error")
    }
}

/** Reads the plain text on the system clipboard ("" when there is none). */
internal fun clipboardText(context: Context): String {
    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager ?: return ""
    val clip = clipboard.primaryClip ?: return ""
    if (clip.itemCount == 0) return ""
    return clip.getItemAt(0).coerceToText(context)?.toString().orEmpty()
}

/** Scatter of the used standards with the fitted line from 0 to [xMax] (spec §3.0 screen 3). */
@Composable
fun CurveChart(
    points: List<Pair<Double, Double>>,
    slope: Double?,
    intercept: Double?,
    xMax: Double,
    modifier: Modifier = Modifier,
) {
    val c = LocalSheet.current
    val measurer = rememberTextMeasurer()
    val labelStyle = TextStyle(color = c.inkMuted, fontSize = 11.sp)
    Canvas(modifier.fillMaxWidth().height(260.dp).testTag("curveChart")) {
        val pad = 36.dp.toPx()
        val plotW = size.width - 2 * pad
        val plotH = size.height - 2 * pad
        val lineEnd = if (slope != null && intercept != null) slope * xMax + intercept else 0.0
        val yMax = max(max(points.maxOfOrNull { it.second } ?: 1.0, lineEnd), 1e-9) * 1.1
        val xSpan = if (xMax > 0) xMax else 1.0
        fun px(x: Double): Float = pad + ((x / xSpan) * plotW).toFloat()
        fun py(y: Double): Float = size.height - pad - ((y / yMax) * plotH).toFloat()

        drawLine(c.ink, Offset(pad, pad), Offset(pad, size.height - pad), Hairline.toPx())
        drawLine(c.ink, Offset(pad, size.height - pad), Offset(size.width - pad, size.height - pad), Hairline.toPx())
        if (slope != null && intercept != null) {
            drawLine(c.red, Offset(px(0.0), py(intercept)), Offset(px(xSpan), py(lineEnd)), 2.dp.toPx())
        }
        points.forEach { (x, y) -> drawCircle(c.ink, 4.dp.toPx(), Offset(px(x), py(y))) }
        drawAxisLabels(measurer, labelStyle, xSpan, yMax, pad, size.height)
    }
}

private fun DrawScope.drawAxisLabels(
    measurer: androidx.compose.ui.text.TextMeasurer,
    style: TextStyle,
    xSpan: Double,
    yMax: Double,
    pad: Float,
    height: Float,
) {
    drawText(measurer, fixed(xSpan, 1) + " µg", topLeft = Offset(size.width - pad - 60.dp.toPx(), height - pad + 4.dp.toPx()), style = style)
    drawText(measurer, fixed(yMax / 1.1, 2), topLeft = Offset(2.dp.toPx(), pad - 4.dp.toPx()), style = style)
}
