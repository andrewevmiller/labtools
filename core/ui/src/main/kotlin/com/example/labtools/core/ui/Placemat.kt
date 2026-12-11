package com.example.labtools.core.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.invisibleToUser
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.math.exp
import kotlin.random.Random

/**
 * Contour placemat, as on the aliquot screens: thin contour lines on
 * frame-empty, every fifth line heavier, inside a hairline frame. The hills
 * come from [seed], so each screen passes its own seed and gets its own
 * contours. Decorative only.
 */
@Composable
fun Placemat(modifier: Modifier = Modifier, seed: Int = 7, lines: Int = 28) {
    val c = LocalSheet.current
    val hills = remember(seed) {
        val r = Random(seed)
        List(5) { floatArrayOf(r.nextFloat(), r.nextFloat(), 0.35f + r.nextFloat() * 0.35f, r.nextFloat() * 2 - 1) }
    }
    Box(modifier.background(c.frameEmpty).border(Hairline, c.hairline).clipToBounds().semantics { invisibleToUser() }) {
        Canvas(Modifier.matchParentSize()) {
            val w = size.width
            val h = size.height
            // Height field: y plus a few gaussian hills. Each contour is the
            // line where the field equals a constant, found per x by bisection.
            fun g(x: Float, y: Float): Float {
                var s = 0f
                for (hl in hills) {
                    val hx = hl[0] * w; val hy = hl[1] * h; val rad = hl[2] * h
                    val dx = (x - hx) / (rad * 2.2f); val dy = (y - hy) / rad
                    s += hl[3] * exp(-(dx * dx + dy * dy))
                }
                return s
            }
            val amp = h * 0.28f
            val pad = h * 0.4f
            val steps = 40
            val thin = Stroke(width = 0.8.dp.toPx())
            val thick = Stroke(width = 1.4.dp.toPx())
            for (k in 0 until lines) {
                val target = -pad + (h + 2 * pad) * k / (lines - 1)
                val path = Path()
                for (i in 0..steps) {
                    val x = w * i / steps
                    var lo = -h; var hi = 2 * h
                    repeat(24) {
                        val m = (lo + hi) / 2
                        if (m + amp * g(x, m) < target) lo = m else hi = m
                    }
                    if (i == 0) path.moveTo(x, lo) else path.lineTo(x, lo)
                }
                val index = k % 5 == 0
                drawPath(path, if (index) c.contourIndex else c.contour, style = if (index) thick else thin)
            }
        }
    }
}

/** The placemat that closes a tool screen: full width, its own contours from [seed]. */
@Composable
fun ScreenPlacemat(seed: Int, modifier: Modifier = Modifier, height: Dp = 80.dp) {
    Placemat(modifier.fillMaxWidth().height(height), seed = seed)
}
