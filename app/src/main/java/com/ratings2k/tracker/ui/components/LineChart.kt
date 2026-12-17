package com.ratings2k.tracker.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ratings2k.tracker.ui.theme.Palette
import com.ratings2k.tracker.ui.theme.tierColor

/** Overall rating across the season's updates. Time runs left to right like any chart. */
@Composable
fun RatingLineChart(points: List<Pair<String, Int>>, modifier: Modifier = Modifier) {
    if (points.isEmpty()) return
    val measurer = rememberTextMeasurer()
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
        Canvas(modifier.fillMaxWidth().height(190.dp)) {
            val lo = (points.minOf { it.second } - 2).coerceAtLeast(0)
            val hi = (points.maxOf { it.second } + 2).coerceAtMost(99)
            val range = (hi - lo).coerceAtLeast(1)
            val padX = 26.dp.toPx()
            val top = 22.dp.toPx()
            val bottom = size.height - 26.dp.toPx()
            val w = size.width - padX * 2
            fun x(i: Int) = if (points.size == 1) size.width / 2 else padX + w * i / (points.size - 1)
            fun y(v: Int) = bottom - (bottom - top) * (v - lo) / range

            for (g in 0..2) {
                val gy = top + (bottom - top) * g / 2
                drawLine(Palette.Outline, Offset(padX, gy), Offset(size.width - padX, gy), 1f,
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 8f)))
            }
            val path = Path()
            points.forEachIndexed { i, p -> if (i == 0) path.moveTo(x(i), y(p.second)) else path.lineTo(x(i), y(p.second)) }
            drawPath(path, Brush.horizontalGradient(listOf(Palette.Purple, Palette.Accent)),
                style = Stroke(width = 4.dp.toPx()))
            points.forEachIndexed { i, (label, v) ->
                val c = Offset(x(i), y(v))
                drawCircle(tierColor(v), 6.dp.toPx(), c)
                drawCircle(Palette.Background, 3.dp.toPx(), c)
                val vt = measurer.measure("$v", TextStyle(color = Palette.Text, fontSize = 12.sp, fontWeight = FontWeight.Black))
                drawText(vt, topLeft = Offset(c.x - vt.size.width / 2, c.y - vt.size.height - 6.dp.toPx()))
                val lt = measurer.measure(label, TextStyle(color = Palette.TextDim, fontSize = 10.sp))
                drawText(lt, topLeft = Offset(c.x - lt.size.width / 2, size.height - lt.size.height))
            }
        }
    }
}
