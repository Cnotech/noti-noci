package com.lurenjia534.notificationnotification

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.unit.dp
import com.lurenjia534.notificationnotification.ui.theme.LocalHeaderColor
import com.lurenjia534.notificationnotification.ui.theme.Midnight

// A narrow, full-bleed panorama below the toolbar. Keep the moon and cabin in proportion
// when the width changes, letting the mountain silhouettes extend to the edges.
@Composable
internal fun NightSky() {
    val sky = LocalHeaderColor.current
    val dark = sky == Midnight
    Canvas(Modifier.fillMaxWidth().height(128.dp)) {
        val width = size.width
        val unit = size.height / 128f
        val horizon = if (dark) Color(0xFF42638A) else Color(0xFF8BB7DF)
        val ridge = if (dark) Color(0xFF142B49) else Color(0xFF305581)
        val foreground = if (dark) Color(0xFF0E1F36) else Color(0xFF1C3C65)
        drawRect(Brush.verticalGradient(listOf(sky, horizon), endY = 102 * unit))
        withTransform({ scale(unit, unit, Offset.Zero) }) {
            val w = width / unit
            val moonX = w * 0.69f
            drawCircle(Brush.radialGradient(listOf(Color(0x33D7EFFF), Color.Transparent),
                center = Offset(moonX, 29f), radius = 60f), 60f, Offset(moonX, 29f))
            drawPath(Path().apply {
                moveTo(moonX + 6, 13f)
                cubicTo(moonX - 13, 14f, moonX - 9, 40f, moonX + 16, 34f)
                cubicTo(moonX + 8, 52f, moonX - 18, 44f, moonX - 16, 26f)
                cubicTo(moonX - 15, 15f, moonX - 3, 9f, moonX + 6, 13f)
            }, Color(0xFFFFF4D7))
            for (i in 1..29) {
                val x = (i * 0.618034f % 1f) * w
                val y = ((i * i * 7 + 13 * i) % 59).toFloat()
                if (kotlin.math.abs(x - moonX) < 22) continue
                val star = Color.White.copy(alpha = 0.36f + i % 4 * 0.14f)
                drawCircle(star, if (i % 4 == 0) 1.2f else 0.7f, Offset(x, y))
                if (i % 6 == 0) {
                    drawLine(star, Offset(x, y - 3), Offset(x, y + 3), 0.85f)
                    drawLine(star, Offset(x - 2, y), Offset(x + 2, y), 0.85f)
                }
            }
            fun hills(color: Color, outline: Path.() -> Unit) {
                drawPath(Path().apply {
                    moveTo(0f, 128f)
                    outline()
                    lineTo(w, 128f)
                    close()
                }, color)
            }
            hills(lerp(ridge, horizon, 0.50f)) {
                lineTo(0f, 59f)
                lineTo(w * .16f, 33f)
                lineTo(w * .21f, 39f)
                lineTo(w * .26f, 36f)
                lineTo(w * .48f, 68f)
                lineTo(w * .60f, 49f)
                lineTo(w * .64f, 52f)
                lineTo(w * .76f, 35f)
                lineTo(w * .85f, 47f)
                lineTo(w, 22f)
            }
            hills(ridge) {
                lineTo(0f, 40f)
                cubicTo(w * .21f, 84f, w * .26f, 41f, w * .50f, 86f)
                cubicTo(w * .64f, 106f, w * .80f, 46f, w, 52f)
            }
            val cabin = w * .76f
            drawRect(foreground, Offset(cabin - 13, 67f), Size(28f, 17f))
            drawPath(Path().apply {
                moveTo(cabin - 17, 68f)
                lineTo(cabin - 5, 57f)
                lineTo(cabin + 10, 57f)
                lineTo(cabin + 19, 68f)
                close()
            }, foreground)
            drawRect(foreground, Offset(cabin + 6, 53f), Size(3f, 7f))
            for (x in listOf(-9, -5, 6)) {
                drawRect(Color(0xFFFFD58E), Offset(cabin + x, 70f), Size(2.6f, 4.5f))
            }
            hills(foreground) {
                lineTo(0f, 71f)
                cubicTo(w * .23f, 69f, w * .24f, 105f, w * .5f, 92f)
                cubicTo(w * .65f, 89f, w * .75f, 78f, w, 73f)
            }
            for (i in 0..8) {
                val x = i * 10f
                pine(x, 78f + x / 7, 26f + i * 17 % 29 - i * 2, foreground)
                if (w - x > cabin + 23f) pine(w - x, 79f, 45f - i * 3 + i * 7 % 15, foreground)
            }
            pine(cabin - 27, 85f, 29f, foreground)
            pine(cabin - 36, 85f, 19f, foreground)
        }
    }
}

private fun DrawScope.pine(x: Float, y: Float, height: Float, color: Color) {
    drawPath(Path().apply {
        for (i in 0..3) {
            val base = y - height * (3 - i) * .2f
            val radius = height * (.105f + i * .031f)
            moveTo(x, base - .4f * height)
            lineTo(x - radius, base)
            lineTo(x + radius, base)
            close()
        }
    }, color)
}
