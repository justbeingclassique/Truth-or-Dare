package com.dareapp.truthordare

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

// ---------------------------------------------------------------- geometry
private class Geo(val w: Float, val h: Float) {
    val cx = w / 2f
    val bx0 = w * 0.12f          // back wall, left
    val bx1 = w * 0.88f          // back wall, right
    val by0 = h * 0.05f          // back wall, top
    val horizon = h * 0.30f      // where the back wall meets the floor
    val rx = min(w * 0.33f, h * 0.40f)
    val sy = 0.46f               // how much the camera looks down on the table
    val ry = rx * sy
    val cy = h * 0.60f
    val th = ry * 0.30f          // table thickness
    val seatX = rx * 1.2f
    val seatY = ry * 1.2f
}

private class Person(val i: Int, val pos: Offset, val r: Float, val front: Boolean)

private val skins = listOf(0xFFF1C27D, 0xFFE0AC69, 0xFFC68642, 0xFF8D5524, 0xFFFFDBAC, 0xFF6B4423)
private val hairs = listOf(0xFF2B1B0E, 0xFF5A3825, 0xFFB5651D, 0xFF111111, 0xFFD4A76A, 0xFF7A1F1F)
private val shirts = listOf(0xFF3B82F6, 0xFFEF4444, 0xFF10B981, 0xFFF59E0B, 0xFF8B5CF6, 0xFFEC4899, 0xFF14B8A6, 0xFF64748B)

private fun mixf(a: Float, b: Float, t: Float) = a + (b - a) * t

private fun poly(vararg v: Float): Path = Path().apply {
    moveTo(v[0], v[1])
    var i = 2
    while (i < v.size) {
        lineTo(v[i], v[i + 1])
        i += 2
    }
    close()
}

// Phone tilt, smoothed. Read it inside graphicsLayer {} so tilting never causes recomposition.
@Composable
fun rememberTilt(): State<Offset> {
    val ctx = LocalContext.current
    val tilt = remember { mutableStateOf(Offset.Zero) }
    DisposableEffect(Unit) {
        val sm = ctx.getSystemService(Context.SENSOR_SERVICE) as? SensorManager
        val sensor = sm?.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
        var fx = 0f
        var fy = 0f
        val listener = object : SensorEventListener {
            override fun onSensorChanged(e: SensorEvent) {
                val tx = (e.values[0] / 9.81f).coerceIn(-1f, 1f)
                val ty = ((e.values[1] / 9.81f) - 0.65f).coerceIn(-1f, 1f)
                fx += (tx - fx) * 0.08f
                fy += (ty - fy) * 0.08f
                tilt.value = Offset(fx, fy)
            }

            override fun onAccuracyChanged(s: Sensor?, accuracy: Int) {}
        }
        if (sm != null && sensor != null) sm.registerListener(listener, sensor, SensorManager.SENSOR_DELAY_GAME)
        onDispose { sm?.unregisterListener(listener) }
    }
    return tilt
}

@Composable
fun TableScene(
    names: List<String>,
    current: Int,
    highlight: Boolean,
    rotation: () -> Float,
    modifier: Modifier = Modifier,
    dim: Float = 1f
) {
    val cs = MaterialTheme.colorScheme
    val measurer = rememberTextMeasurer()
    val tilt = rememberTilt()
    val density = LocalDensity.current.density
    val wallTop = cs.background
    val wallBot = cs.surface
    val tint = cs.primary
    val tint2 = cs.secondary
    val onTint = cs.onPrimary

    Box(modifier.graphicsLayer(alpha = dim)) {
        // 1. The room: furthest away, slightly out of focus, moves the most when you tilt the phone.
        Canvas(
            Modifier
                .fillMaxSize()
                .graphicsLayer {
                    scaleX = 1.12f
                    scaleY = 1.12f
                    translationX = tilt.value.x * 26f * density
                    translationY = tilt.value.y * 16f * density
                }
                .blur(2.5.dp)
        ) {
            val g = Geo(size.width, size.height)
            drawRoom(g, wallTop, wallBot, tint, tint2)
            drawRug(g, tint)
        }

        // 2. Table, chairs and people: the middle distance.
        Canvas(
            Modifier
                .fillMaxSize()
                .graphicsLayer {
                    translationX = tilt.value.x * 10f * density
                    translationY = tilt.value.y * 6f * density
                }
        ) {
            val g = Geo(size.width, size.height)
            drawTableShadow(g)
            val n = names.size
            val ps = (0 until n).map { i ->
                val a = i * 2.0 * PI / n
                val depth = (-cos(a)).toFloat()
                val sizeFactor = when {
                    n <= 3 -> 1.1f
                    n <= 6 -> 1.0f
                    n <= 9 -> 0.88f
                    else -> 0.76f
                }
                val r = g.rx * 0.072f * sizeFactor * (0.9f + 0.18f * depth)
                Person(
                    i,
                    Offset(g.cx + g.seatX * sin(a).toFloat(), g.cy - g.seatY * cos(a).toFloat()),
                    r,
                    depth > 0.02f
                )
            }
            for (p in ps.filter { !it.front }.sortedBy { it.pos.y }) {
                drawPerson(p, names[p.i], highlight && p.i == current, tint, onTint, measurer)
            }
            drawTable(g, tint2)
            drawLamp(g)
            for (p in ps.filter { it.front }.sortedBy { it.pos.y }) {
                drawPerson(p, names[p.i], highlight && p.i == current, tint, onTint, measurer)
            }
        }

        // 3. The bottle: same layer motion as the table so it stays glued to it; redraws every frame.
        Canvas(
            Modifier
                .fillMaxSize()
                .graphicsLayer {
                    translationX = tilt.value.x * 10f * density
                    translationY = tilt.value.y * 6f * density
                }
        ) {
            val g = Geo(size.width, size.height)
            drawBottle(g, rotation(), tint)
        }

        // 4. Lens vignette
        Canvas(Modifier.fillMaxSize()) {
            val g = Geo(size.width, size.height)
            drawRect(
                Brush.radialGradient(
                    listOf(Color.Transparent, Color.Black.copy(alpha = 0.6f)),
                    center = Offset(g.cx, g.cy),
                    radius = max(g.w, g.h) * 0.72f
                )
            )
        }
    }
}

// ---------------------------------------------------------------- the room
private fun DrawScope.drawRoom(g: Geo, wallTop: Color, wallBot: Color, tint: Color, tint2: Color) {
    val wall = lerp(wallTop, wallBot, 0.35f)
    val sideDark = lerp(wallTop, Color.Black, 0.55f)

    // ceiling
    drawPath(
        poly(0f, 0f, g.w, 0f, g.bx1, g.by0, g.bx0, g.by0),
        Brush.verticalGradient(listOf(Color(0xFF030207), lerp(wallTop, Color.Black, 0.6f)), startY = 0f, endY = g.by0)
    )
    // back wall
    drawRect(
        Brush.verticalGradient(
            listOf(lerp(wall, Color.Black, 0.15f), lerp(wallBot, tint, 0.12f)),
            startY = g.by0, endY = g.horizon
        ),
        topLeft = Offset(g.bx0, g.by0),
        size = Size(g.bx1 - g.bx0, g.horizon - g.by0)
    )
    // side walls, receding to the back wall
    drawPath(
        poly(0f, 0f, g.bx0, g.by0, g.bx0, g.horizon, 0f, g.h),
        Brush.horizontalGradient(listOf(sideDark, lerp(wall, Color.Black, 0.3f)), startX = 0f, endX = g.bx0)
    )
    drawPath(
        poly(g.w, 0f, g.bx1, g.by0, g.bx1, g.horizon, g.w, g.h),
        Brush.horizontalGradient(listOf(lerp(wall, Color.Black, 0.3f), sideDark), startX = g.bx1, endX = g.w)
    )
    // wall rails that converge on the vanishing point
    for (t in listOf(0.36f, 0.62f)) {
        val yb = mixf(g.by0, g.horizon, t)
        drawLine(Color.White.copy(alpha = 0.10f), Offset(0f, t * g.h), Offset(g.bx0, yb), strokeWidth = 2f)
        drawLine(Color.White.copy(alpha = 0.10f), Offset(g.w, t * g.h), Offset(g.bx1, yb), strokeWidth = 2f)
    }
    // back wall panels
    val pw = (g.bx1 - g.bx0) / 4f
    for (i in 0 until 4) {
        drawRoundRect(
            Color.White.copy(alpha = 0.05f),
            topLeft = Offset(g.bx0 + i * pw + pw * 0.12f, g.by0 + (g.horizon - g.by0) * 0.34f),
            size = Size(pw * 0.76f, (g.horizon - g.by0) * 0.56f),
            cornerRadius = CornerRadius(5f),
            style = Stroke(2f)
        )
    }
    // two framed pictures
    for (fx in listOf(0.27f, 0.73f)) {
        val fw = (g.bx1 - g.bx0) * 0.12f
        val fh = (g.horizon - g.by0) * 0.34f
        val x = g.bx0 + (g.bx1 - g.bx0) * fx - fw / 2f
        val y = g.by0 + (g.horizon - g.by0) * 0.12f
        drawRect(Color(0xFF120A06), Offset(x - 4f, y - 4f), Size(fw + 8f, fh + 8f))
        drawRect(
            Brush.verticalGradient(listOf(lerp(tint, Color.Black, 0.35f), lerp(tint2, Color.Black, 0.65f)), startY = y, endY = y + fh),
            Offset(x, y), Size(fw, fh)
        )
    }
    // wall lights on the side walls
    for (left in listOf(true, false)) {
        val t = 0.30f
        val ex = if (left) 0f else g.w
        val bx = if (left) g.bx0 else g.bx1
        val s = 0.72f
        val c = Offset(mixf(ex, bx, s), mixf(t * g.h, mixf(g.by0, g.horizon, t), s))
        drawCircle(
            Brush.radialGradient(listOf(tint2.copy(alpha = 0.6f), Color.Transparent), center = c, radius = g.rx * 0.55f),
            radius = g.rx * 0.55f, center = c
        )
        drawCircle(Color(0xFFFFF3C4), radius = g.rx * 0.03f, center = c)
    }
    // floor
    drawPath(
        poly(g.bx0, g.horizon, g.bx1, g.horizon, g.w, g.h, 0f, g.h),
        Brush.verticalGradient(
            listOf(lerp(Color(0xFF1B110B), tint, 0.08f), Color(0xFF0B0705)),
            startY = g.horizon, endY = g.h
        )
    )
    for (k in -10..10) {
        drawLine(
            Color.White.copy(alpha = 0.05f),
            Offset(g.cx + k * (g.bx1 - g.bx0) / 20f, g.horizon),
            Offset(g.cx + k * g.w * 0.14f, g.h),
            strokeWidth = 1.5f
        )
    }
    for (i in 1..9) {
        val f = i / 9f
        val y = g.horizon + (g.h - g.horizon) * f * f
        drawLine(Color.Black.copy(alpha = 0.25f), Offset(0f, y), Offset(g.w, y), strokeWidth = 2f)
    }
    // skirting where the walls meet the floor
    drawLine(Color.Black.copy(alpha = 0.5f), Offset(g.bx0, g.horizon), Offset(g.bx1, g.horizon), strokeWidth = 5f)
    drawLine(Color.Black.copy(alpha = 0.5f), Offset(g.bx0, g.horizon), Offset(0f, g.h), strokeWidth = 5f)
    drawLine(Color.Black.copy(alpha = 0.5f), Offset(g.bx1, g.horizon), Offset(g.w, g.h), strokeWidth = 5f)
}

private fun DrawScope.drawRug(g: Geo, tint: Color) {
    val rugC = lerp(tint, Color.Black, 0.65f)
    val c = Offset(g.cx, g.cy + g.ry * 0.15f)
    drawOval(rugC.copy(alpha = 0.92f), Offset(c.x - g.rx * 1.6f, c.y - g.ry * 1.6f), Size(g.rx * 3.2f, g.ry * 3.2f))
    for (k in 1..3) {
        val s = 1.6f - k * 0.17f
        drawOval(
            tint.copy(alpha = 0.22f),
            Offset(c.x - g.rx * s, c.y - g.ry * s),
            Size(g.rx * 2f * s, g.ry * 2f * s),
            style = Stroke(3f)
        )
    }
    // warm pool of lamp light on the rug
    withTransform({ scale(1f, g.sy, c) }) {
        drawCircle(
            Brush.radialGradient(listOf(Color(0x33FFE6A8), Color.Transparent), center = c, radius = g.rx * 1.5f),
            radius = g.rx * 1.5f, center = c
        )
    }
}

private fun DrawScope.drawTableShadow(g: Geo) {
    for (k in 0..4) {
        val s = 1.04f + k * 0.045f
        drawOval(
            Color.Black.copy(alpha = 0.15f),
            Offset(g.cx - g.rx * s, g.cy + g.th * 1.4f - g.ry * s),
            Size(g.rx * 2f * s, g.ry * 2f * s)
        )
    }
}

// ---------------------------------------------------------------- the table
private fun DrawScope.drawTable(g: Geo, tint2: Color) {
    val c = Offset(g.cx, g.cy)
    // underside + side wall (shaded top to bottom and round the curve)
    drawOval(Color(0xFF1E0F06), Offset(c.x - g.rx, c.y + g.th - g.ry), Size(g.rx * 2f, g.ry * 2f))
    drawRect(
        Brush.horizontalGradient(
            0f to Color(0xFF2C170A), 0.30f to Color(0xFF7A4824), 0.55f to Color(0xFF5C3414), 1f to Color(0xFF1E0F06),
            startX = c.x - g.rx, endX = c.x + g.rx
        ),
        topLeft = Offset(c.x - g.rx, c.y),
        size = Size(g.rx * 2f, g.th)
    )
    drawRect(
        Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = 0.45f)), startY = c.y, endY = c.y + g.th),
        topLeft = Offset(c.x - g.rx, c.y),
        size = Size(g.rx * 2f, g.th)
    )
    // top surface
    drawOval(
        Brush.radialGradient(
            listOf(Color(0xFFB07840), Color(0xFF80512A), Color(0xFF4A2A12)),
            center = Offset(c.x - g.rx * 0.2f, c.y - g.ry * 0.3f),
            radius = g.rx * 1.2f
        ),
        Offset(c.x - g.rx, c.y - g.ry),
        Size(g.rx * 2f, g.ry * 2f)
    )
    for (k in 1..9) {
        val s = k / 10f
        drawOval(
            Color.Black.copy(alpha = if (k % 2 == 0) 0.10f else 0.05f),
            Offset(c.x - g.rx * s, c.y - g.ry * s),
            Size(g.rx * 2f * s, g.ry * 2f * s),
            style = Stroke(1.5f)
        )
    }
    // bevelled edge: bright lip at the front, dark line around the back
    drawOval(Color.Black.copy(alpha = 0.35f), Offset(c.x - g.rx, c.y - g.ry), Size(g.rx * 2f, g.ry * 2f), style = Stroke(2.5f))
    drawArc(
        Color.White.copy(alpha = 0.45f), 12f, 156f, false,
        Offset(c.x - g.rx, c.y - g.ry), Size(g.rx * 2f, g.ry * 2f), style = Stroke(4f)
    )
    // polished sheen: the lamp reflected in the varnish
    withTransform({ scale(1f, g.sy, Offset(c.x - g.rx * 0.2f, c.y - g.ry * 0.5f)) }) {
        val sc = Offset(c.x - g.rx * 0.2f, c.y - g.ry * 0.5f)
        drawCircle(
            Brush.radialGradient(listOf(Color.White.copy(alpha = 0.30f), Color.Transparent), center = sc, radius = g.rx * 0.5f),
            radius = g.rx * 0.5f, center = sc
        )
    }
    // mood light pooled on the wood
    withTransform({ scale(1f, g.sy, c) }) {
        drawCircle(
            Brush.radialGradient(listOf(tint2.copy(alpha = 0.38f), Color.Transparent), center = c, radius = g.rx * 0.95f),
            radius = g.rx * 0.95f, center = c
        )
    }
}

private fun DrawScope.drawLamp(g: Geo) {
    val lampY = g.h * 0.11f
    val cone = Path().apply {
        moveTo(g.cx - g.rx * 0.07f, lampY + g.rx * 0.06f)
        lineTo(g.cx + g.rx * 0.07f, lampY + g.rx * 0.06f)
        lineTo(g.cx + g.rx * 0.95f, g.cy)
        lineTo(g.cx - g.rx * 0.95f, g.cy)
        close()
    }
    drawPath(cone, Brush.verticalGradient(listOf(Color(0x55FFE6A8), Color(0x00FFE6A8)), startY = lampY, endY = g.cy))
    drawLine(Color(0xFF111111), Offset(g.cx, 0f), Offset(g.cx, lampY), strokeWidth = 3f)
    val shade = Path().apply {
        moveTo(g.cx - g.rx * 0.07f, lampY)
        lineTo(g.cx + g.rx * 0.07f, lampY)
        lineTo(g.cx + g.rx * 0.17f, lampY + g.rx * 0.08f)
        lineTo(g.cx - g.rx * 0.17f, lampY + g.rx * 0.08f)
        close()
    }
    drawPath(
        shade,
        Brush.horizontalGradient(
            0f to Color(0xFF1A1A1A), 0.5f to Color(0xFF5A5A5A), 1f to Color(0xFF1A1A1A),
            startX = g.cx - g.rx * 0.17f, endX = g.cx + g.rx * 0.17f
        )
    )
    val bulb = Offset(g.cx, lampY + g.rx * 0.085f)
    drawCircle(
        Brush.radialGradient(listOf(Color(0xCCFFF1C4), Color.Transparent), center = bulb, radius = g.rx * 0.3f),
        radius = g.rx * 0.3f, center = bulb
    )
    drawCircle(Color(0xFFFFF6D6), radius = g.rx * 0.04f, center = bulb)
}

// ---------------------------------------------------------------- the people
private fun DrawScope.drawPerson(
    p: Person,
    name: String,
    active: Boolean,
    tint: Color,
    onTint: Color,
    measurer: TextMeasurer
) {
    val r = p.r
    val c = p.pos
    val skin = Color(skins[(p.i * 5 + 2) % skins.size])
    val hair = Color(hairs[(p.i * 7 + 1) % hairs.size])
    val shirt = Color(shirts[(p.i * 3) % shirts.size])
    val head = Offset(c.x, c.y - r * 1.25f)
    val faceVisible = !p.front
    val chair = Color(0xFF2A1810)

    // soft shadow on the floor
    drawOval(Color.Black.copy(alpha = 0.40f), Offset(c.x - r * 1.9f, c.y + r * 0.8f), Size(r * 3.8f, r * 1.1f))

    if (active) {
        drawCircle(
            Brush.radialGradient(listOf(tint.copy(alpha = 0.55f), Color.Transparent), center = head, radius = r * 3.2f),
            radius = r * 3.2f, center = head
        )
    }
    // chair back behind someone who is facing us
    if (faceVisible) {
        drawRoundRect(
            Brush.verticalGradient(listOf(lerp(chair, Color.White, 0.16f), chair), startY = c.y - r * 0.9f, endY = c.y + r * 2.1f),
            Offset(c.x - r * 1.75f, c.y - r * 0.9f), Size(r * 3.5f, r * 3.0f), CornerRadius(r * 0.8f)
        )
    }
    // torso, shaded so it reads as round
    val bodyTop = c.y - r * 0.35f
    val bodyLeft = c.x - r * 1.45f
    drawRoundRect(
        Brush.verticalGradient(
            listOf(lerp(shirt, Color.White, 0.18f), lerp(shirt, Color.Black, 0.40f)),
            startY = bodyTop, endY = bodyTop + r * 1.9f
        ),
        Offset(bodyLeft, bodyTop), Size(r * 2.9f, r * 1.9f), CornerRadius(r * 0.9f)
    )
    drawRoundRect(
        Brush.horizontalGradient(
            0f to Color.Black.copy(alpha = 0.40f), 0.28f to Color.Transparent,
            0.72f to Color.Transparent, 1f to Color.Black.copy(alpha = 0.40f),
            startX = bodyLeft, endX = bodyLeft + r * 2.9f
        ),
        Offset(bodyLeft, bodyTop), Size(r * 2.9f, r * 1.9f), CornerRadius(r * 0.9f)
    )
    drawRect(lerp(skin, Color.Black, 0.25f), Offset(c.x - r * 0.3f, head.y + r * 0.6f), Size(r * 0.6f, r * 0.8f))
    // head: a lit sphere
    drawCircle(
        Brush.radialGradient(
            listOf(lerp(skin, Color.White, 0.22f), skin, lerp(skin, Color.Black, 0.40f)),
            center = Offset(head.x - r * 0.35f, head.y - r * 0.4f),
            radius = r * 1.7f
        ),
        radius = r, center = head
    )
    if (faceVisible) {
        drawArc(hair, 190f, 160f, true, Offset(head.x - r * 1.04f, head.y - r * 1.04f), Size(r * 2.08f, r * 2.08f))
        drawCircle(Color(0xFF1A1A1A), r * 0.09f, Offset(head.x - r * 0.38f, head.y - r * 0.02f))
        drawCircle(Color(0xFF1A1A1A), r * 0.09f, Offset(head.x + r * 0.38f, head.y - r * 0.02f))
        drawOval(Color.Black.copy(alpha = 0.12f), Offset(head.x - r * 0.08f, head.y + r * 0.08f), Size(r * 0.16f, r * 0.26f))
        drawArc(
            Color(0xFF5A2A20), 20f, 140f, false,
            Offset(head.x - r * 0.4f, head.y + r * 0.10f), Size(r * 0.8f, r * 0.5f),
            style = Stroke(r * 0.07f)
        )
    } else {
        drawCircle(skin, r * 0.18f, Offset(head.x - r * 1.0f, head.y + r * 0.1f))
        drawCircle(skin, r * 0.18f, Offset(head.x + r * 1.0f, head.y + r * 0.1f))
        drawCircle(
            Brush.radialGradient(
                listOf(lerp(hair, Color.White, 0.18f), hair, lerp(hair, Color.Black, 0.5f)),
                center = Offset(head.x - r * 0.35f, head.y - r * 0.4f), radius = r * 1.7f
            ),
            radius = r * 1.02f, center = head
        )
    }
    // light from the lamp catching the top of the head
    drawArc(
        Color.White.copy(alpha = 0.28f), 215f, 80f, false,
        Offset(head.x - r * 0.9f, head.y - r * 0.9f), Size(r * 1.8f, r * 1.8f), style = Stroke(r * 0.12f)
    )
    // chair back in front of someone we see from behind
    if (!faceVisible) {
        drawRoundRect(
            Brush.verticalGradient(listOf(lerp(chair, Color.White, 0.20f), chair), startY = c.y + r * 0.15f, endY = c.y + r * 2.0f),
            Offset(c.x - r * 1.65f, c.y + r * 0.15f), Size(r * 3.3f, r * 1.9f), CornerRadius(r * 0.7f)
        )
        drawLine(Color.White.copy(alpha = 0.22f), Offset(c.x - r * 1.3f, c.y + r * 0.2f), Offset(c.x + r * 1.3f, c.y + r * 0.2f), strokeWidth = r * 0.08f)
    }
    // name tag
    val label: TextLayoutResult = measurer.measure(
        text = name,
        style = TextStyle(fontFamily = AppFont, fontWeight = FontWeight.SemiBold, fontSize = (r * 0.62f).toSp()),
        overflow = TextOverflow.Ellipsis,
        maxLines = 1,
        constraints = Constraints(maxWidth = max(10, (r * 7f).toInt()))
    )
    val lw = label.size.width.toFloat()
    val lh = label.size.height.toFloat()
    val padX = r * 0.35f
    val padY = r * 0.15f
    val lx = head.x - lw / 2f
    val ly = head.y - r * 1.05f - lh - padY * 2f
    drawRoundRect(
        if (active) tint else Color.Black.copy(alpha = 0.55f),
        Offset(lx - padX, ly - padY),
        Size(lw + padX * 2f, lh + padY * 2f),
        CornerRadius((lh + padY * 2f) / 2f)
    )
    drawText(label, color = if (active) onTint else Color.White, topLeft = Offset(lx, ly))
}

// ---------------------------------------------------------------- the bottle
private fun DrawScope.drawBottle(g: Geo, aDeg: Float, tint: Color) {
    val len = g.rx * 0.78f
    val w = len * 0.27f
    val hw = w / 2f
    val nw = w * 0.17f
    val path = Path().apply {
        moveTo(-hw * 0.92f, len / 2f)
        lineTo(hw * 0.92f, len / 2f)
        quadraticBezierTo(hw, len / 2f, hw, len / 2f - w * 0.15f)
        lineTo(hw, -len * 0.06f)
        cubicTo(hw, -len * 0.17f, nw, -len * 0.18f, nw, -len * 0.28f)
        lineTo(nw, -len / 2f + len * 0.045f)
        lineTo(nw * 1.2f, -len / 2f + len * 0.045f)
        lineTo(nw * 1.2f, -len / 2f)
        lineTo(-nw * 1.2f, -len / 2f)
        lineTo(-nw * 1.2f, -len / 2f + len * 0.045f)
        lineTo(-nw, -len / 2f + len * 0.045f)
        lineTo(-nw, -len * 0.28f)
        cubicTo(-nw, -len * 0.18f, -hw, -len * 0.17f, -hw, -len * 0.06f)
        lineTo(-hw, len / 2f - w * 0.15f)
        quadraticBezierTo(-hw, len / 2f, -hw * 0.92f, len / 2f)
        close()
    }
    val rad = Math.toRadians(aDeg.toDouble())
    // the glint slides across the glass as the bottle turns under a fixed light
    val dot = (-0.6 * cos(rad) - 0.8 * sin(rad)).toFloat()
    val hp = (0.5f + 0.28f * dot).coerceIn(0.22f, 0.78f)
    val centre = Offset(g.cx, g.cy - w * 0.02f)

    // contact shadow on the wood, cast away from the lamp
    for ((dx, dy, al) in listOf(Triple(w * 0.20f, w * 0.30f, 0.30f), Triple(w * 0.11f, w * 0.17f, 0.22f))) {
        withTransform({
            translate(centre.x + dx, centre.y + dy)
            scale(1f, g.sy, Offset.Zero)
            rotate(aDeg, Offset.Zero)
        }) {
            drawPath(path, Color.Black.copy(alpha = al))
        }
    }
    // the underside of the glass, a little lower than the top, so the bottle has thickness
    withTransform({
        translate(centre.x, centre.y + w * 0.17f)
        scale(1f, g.sy, Offset.Zero)
        rotate(aDeg, Offset.Zero)
    }) {
        drawPath(path, Color(0xFF031208))
    }

    withTransform({
        translate(centre.x, centre.y)
        scale(1f, g.sy, Offset.Zero)
        rotate(aDeg, Offset.Zero)
    }) {
        val glass = Brush.horizontalGradient(
            0f to Color(0xFF061E0D),
            (hp - 0.28f).coerceAtLeast(0.08f) to Color(0xFF145A24),
            hp to Color(0xFF3DA351),
            (hp + 0.30f).coerceAtMost(0.92f) to Color(0xFF145A24),
            1f to Color(0xFF061E0D),
            startX = -hw, endX = hw
        )
        drawPath(path, glass)
        clipPath(path) {
            val lt = len * 0.04f
            val lb = len * 0.30f
            drawRect(
                Brush.horizontalGradient(
                    0f to Color(0xFFB9AC88),
                    hp to Color(0xFFF4ECD6),
                    1f to Color(0xFF9C8F6C),
                    startX = -hw, endX = hw
                ),
                Offset(-hw, lt), Size(w, lb - lt)
            )
            drawRect(tint.copy(alpha = 0.92f), Offset(-hw, lt), Size(w, len * 0.07f))
            drawCircle(tint.copy(alpha = 0.85f), w * 0.11f, Offset(0f, len * 0.18f))
            drawCircle(Color(0xFFF4ECD6), w * 0.05f, Offset(0f, len * 0.18f))
            drawRect(
                Brush.horizontalGradient(
                    0f to Color(0xFF8C6A12), hp to Color(0xFFF7E08A), 1f to Color(0xFF8C6A12),
                    startX = -nw * 1.2f, endX = nw * 1.2f
                ),
                Offset(-nw * 1.3f, -len / 2f), Size(nw * 2.6f, len * 0.06f)
            )
            val sx = -hw + hp * w
            drawRoundRect(
                Brush.verticalGradient(
                    listOf(Color.White.copy(alpha = 0.55f), Color.White.copy(alpha = 0.05f)),
                    startY = -len * 0.02f, endY = len * 0.42f
                ),
                Offset(sx - w * 0.035f, -len * 0.02f), Size(w * 0.07f, len * 0.42f), CornerRadius(w * 0.035f)
            )
            drawRoundRect(
                Color.White.copy(alpha = 0.45f),
                Offset(nw * (hp * 2f - 1f) - nw * 0.12f, -len * 0.46f), Size(nw * 0.24f, len * 0.17f), CornerRadius(nw * 0.12f)
            )
        }
        drawPath(path, Color.Black.copy(alpha = 0.45f), style = Stroke(2f))
    }
}
