package com.example.twisterroulette.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.twisterroulette.game.WheelMath
import kotlin.math.cos
import kotlin.math.sin

/** Векторные иконки ладони и ступни (Material Symbols, 48×48) для квадрантов колеса. */
private class WheelGlyphs {
    val hand: Path = PathParser().parsePathString(HAND_PATH).toPath()
    val foot: Path = PathParser().parsePathString(FOOT_PATH).toPath()
}

/**
 * Колесо в стиле классического спиннера Twister: неподвижное поле из четырёх
 * квадрантов с полными названиями конечностей, кольцо из 16 цветных секторов
 * (по 4 на квадрант) и вращающаяся стрелка. Угол стрелки читается из [rotation]
 * прямо внутри draw-лямбды, поэтому кадры анимации не вызывают рекомпозицию.
 */
@Composable
fun RouletteWheel(
    rotation: () -> Float,
    spinning: Boolean,
    onSpin: () -> Unit,
    size: Dp,
    modifier: Modifier = Modifier,
) {
    val textMeasurer = rememberTextMeasurer(cacheSize = 32)
    val glyphs = remember { WheelGlyphs() }
    val interaction = remember { MutableInteractionSource() }
    val labelSize = (size.value * 0.046f).coerceIn(10.5f, 19f).sp

    Box(modifier = modifier.size(size), contentAlignment = Alignment.Center) {
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .clickable(
                    interactionSource = interaction,
                    indication = null,
                    enabled = !spinning,
                    role = Role.Button,
                    onClickLabel = "Крутить колесо",
                    onClick = onSpin,
                )
                .semantics {
                    contentDescription = if (spinning) {
                        "Колесо рулетки крутится"
                    } else {
                        "Колесо рулетки. Нажми, чтобы крутить"
                    }
                }
        ) {
            drawWheel(
                needleDeg = rotation(),
                textMeasurer = textMeasurer,
                labelSize = labelSize,
                glyphs = glyphs,
            )
        }
    }
}

private fun DrawScope.drawWheel(
    needleDeg: Float,
    textMeasurer: TextMeasurer,
    labelSize: TextUnit,
    glyphs: WheelGlyphs,
) {
    val d = size.minDimension
    val center = Offset(size.width / 2f, size.height / 2f)
    val baseR = d / 2f - 5.dp.toPx()
    val bandW = d * 0.036f
    val activeBandW = bandW * 1.6f
    val ringMid = baseR - activeBandW / 2f - 1.dp.toPx()
    val fieldR = ringMid - bandW / 2f

    // Мягкое свечение вокруг колеса.
    drawCircle(
        brush = Brush.radialGradient(
            colorStops = arrayOf(
                0.72f to Color.Transparent,
                0.86f to Violet.copy(alpha = 0.22f),
                0.94f to Gold.copy(alpha = 0.10f),
                1f to Color.Transparent,
            ),
            center = center,
            radius = d / 2f,
        ),
        radius = d / 2f,
        center = center,
    )

    // Тень под колесом.
    drawCircle(
        color = Color(0xAA000000),
        radius = baseR,
        center = center + Offset(0f, 3.5.dp.toPx()),
    )

    // Тёмная дорожка под цветными секторами.
    drawCircle(
        color = Color(0xFF1A1236),
        radius = ringMid,
        center = center,
        style = Stroke(width = activeBandW + 2.dp.toPx()),
    )
    drawCircle(
        color = Color(0xFF34285C),
        radius = baseR - 1.dp.toPx(),
        center = center,
        style = Stroke(width = 1.5.dp.toPx()),
    )
    drawCircle(
        color = Color.White.copy(alpha = 0.15f),
        radius = baseR - 0.8.dp.toPx(),
        center = center,
        style = Stroke(width = 1.dp.toPx()),
    )

    // Внутреннее поле квадрантов.
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(Color(0xFF241B4A), Color(0xFF130E2C)),
            center = Offset(center.x, center.y - fieldR * 0.15f),
            radius = fieldR * 1.15f,
        ),
        radius = fieldR,
        center = center,
    )

    // Тонкий световой контур внутреннего поля.
    drawCircle(
        color = Color.White.copy(alpha = 0.10f),
        radius = fieldR,
        center = center,
        style = Stroke(width = 1.dp.toPx()),
    )

    // Пунктирные оси квадрантов, как у классического спиннера.
    val dash = PathEffect.dashPathEffect(floatArrayOf(4.dp.toPx(), 4.dp.toPx()), 0f)
    val axisColor = Color.White.copy(alpha = 0.16f)
    drawLine(
        color = axisColor,
        start = Offset(center.x - fieldR, center.y),
        end = Offset(center.x + fieldR, center.y),
        strokeWidth = 1.2.dp.toPx(),
        pathEffect = dash,
    )
    drawLine(
        color = axisColor,
        start = Offset(center.x, center.y - fieldR),
        end = Offset(center.x, center.y + fieldR),
        strokeWidth = 1.2.dp.toPx(),
        pathEffect = dash,
    )

    // Подписи «Правая рука / Правая нога / Левая нога / Левая рука» с иконками.
    drawQuadrantLabels(
        center = center,
        fieldR = fieldR,
        textMeasurer = textMeasurer,
        labelSize = labelSize,
        glyphs = glyphs,
    )

    // Цветное кольцо из 16 секторов; сектор под стрелкой подсвечен.
    val activeIndex = WheelMath.sectorAtNeedle(needleDeg)
    val sectorRect = Rect(center = center, radius = ringMid)
    val gapDeg = 1.7f
    val activeMove = WheelMath.moves[activeIndex]
    drawArc(
        color = Color(activeMove.color.argb).copy(alpha = 0.28f),
        startAngle = WheelMath.TOP_DEG + activeMove.index * WheelMath.SWEEP_DEG + gapDeg,
        sweepAngle = WheelMath.SWEEP_DEG - 2f * gapDeg,
        useCenter = false,
        topLeft = sectorRect.topLeft,
        size = sectorRect.size,
        style = Stroke(width = activeBandW + 5.dp.toPx(), cap = StrokeCap.Butt),
    )
    WheelMath.moves.forEach { move ->
        val active = move.index == activeIndex
        drawArc(
            color = Color(move.color.argb),
            startAngle = WheelMath.TOP_DEG + move.index * WheelMath.SWEEP_DEG + gapDeg,
            sweepAngle = WheelMath.SWEEP_DEG - 2f * gapDeg,
            useCenter = false,
            topLeft = sectorRect.topLeft,
            size = sectorRect.size,
            alpha = if (active) 1f else 0.55f,
            style = Stroke(width = if (active) activeBandW else bandW, cap = StrokeCap.Butt),
        )
    }

    // Стрелка, вращающаяся по часовой стрелке (0° — 12 часов).
    val u = d / 220f
    rotate(degrees = needleDeg, pivot = center) {
        val needle = Path().apply {
            moveTo(center.x - 10f * u, center.y)
            cubicTo(
                center.x - 10f * u, center.y - 10f * u,
                center.x - 2f * u, center.y - 90f * u,
                center.x, center.y - 90f * u,
            )
            cubicTo(
                center.x, center.y - 90f * u,
                center.x + 10f * u, center.y - 14f * u,
                center.x + 10f * u, center.y,
            )
            cubicTo(
                center.x + 10f * u, center.y + 14f * u,
                center.x - 10f * u, center.y + 14f * u,
                center.x - 10f * u, center.y,
            )
            close()
        }
        // Мягкая тень и тёмная обводка, затем золотая заливка.
        drawPath(
            path = needle,
            color = Color(0x66000000),
            style = Stroke(width = 6.dp.toPx(), join = StrokeJoin.Round, cap = StrokeCap.Round),
        )
        drawPath(
            path = needle,
            color = Color(0xFF2A1B00),
            style = Stroke(width = 3.dp.toPx(), join = StrokeJoin.Round, cap = StrokeCap.Round),
        )
        drawPath(
            path = needle,
            brush = Brush.linearGradient(
                colors = listOf(Color(0xFFFFF0B8), Gold, Color(0xFFE89A12)),
                start = Offset(center.x - 12f * u, center.y - 90f * u),
                end = Offset(center.x + 12f * u, center.y),
            ),
        )
    }

    // Втулка поверх основания стрелки.
    val hubR = 11f * u
    drawCircle(
        color = Color(0x88000000),
        radius = hubR + 1.5.dp.toPx(),
        center = center + Offset(0f, 1.5.dp.toPx()),
    )
    drawCircle(color = Color(0xFF140F2B), radius = hubR, center = center)
    drawCircle(
        color = Gold.copy(alpha = 0.75f),
        radius = hubR,
        center = center,
        style = Stroke(width = 1.5.dp.toPx()),
    )
    drawCircle(
        color = Color.White.copy(alpha = 0.12f),
        radius = hubR * 1.8f,
        center = center,
        style = Stroke(width = 1.dp.toPx()),
    )
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(Color(0xFFFFEDB0), GoldDeep),
            center = Offset(center.x - hubR * 0.3f, center.y - hubR * 0.3f),
            radius = hubR * 1.4f,
        ),
        radius = hubR * 0.55f,
        center = center,
    )
}

private fun DrawScope.drawQuadrantLabels(
    center: Offset,
    fieldR: Float,
    textMeasurer: TextMeasurer,
    labelSize: TextUnit,
    glyphs: WheelGlyphs,
) {
    val labelPx = labelSize.toPx()
    val labelRadius = fieldR * 0.57f
    val iconSize = labelPx * 2.05f
    val gap = labelPx * 0.16f
    val lineHeight = (labelSize.value * 1.08f).sp
    val sideStyle = TextStyle(
        color = TextPrimary,
        fontSize = labelSize,
        lineHeight = lineHeight,
        fontWeight = FontWeight.Black,
        shadow = Shadow(
            color = Color.Black.copy(alpha = 0.45f),
            offset = Offset(0f, 1.5f),
            blurRadius = 3f,
        ),
    )
    val kindStyle = sideStyle.copy(
        color = TextPrimary.copy(alpha = 0.80f),
        fontWeight = FontWeight.SemiBold,
    )

    // Квадранты по часовой стрелке от верхнего правого: 45°, 135°, 225°, 315°.
    WheelMath.QUADRANT_LIMBS.forEachIndexed { index, limb ->
        val angleRad = Math.toRadians((index * 90f + 45f).toDouble())
        val pos = Offset(
            center.x + sin(angleRad).toFloat() * labelRadius,
            center.y - cos(angleRad).toFloat() * labelRadius,
        )
        val sideLayout = textMeasurer.measure(text = limb.sideWord, style = sideStyle)
        val kindLayout = textMeasurer.measure(text = limb.kindWord, style = kindStyle)
        val blockH = iconSize + gap + sideLayout.size.height + kindLayout.size.height
        val top = pos.y - blockH / 2f

        drawLimbIcon(
            path = if (limb.isHand) glyphs.hand else glyphs.foot,
            center = Offset(pos.x, top + iconSize / 2f),
            sizePx = iconSize,
            color = Gold,
            mirror = limb.isRight,
        )
        drawText(
            textLayoutResult = sideLayout,
            topLeft = Offset(
                pos.x - sideLayout.size.width / 2f,
                top + iconSize + gap,
            ),
        )
        drawText(
            textLayoutResult = kindLayout,
            topLeft = Offset(
                pos.x - kindLayout.size.width / 2f,
                top + iconSize + gap + sideLayout.size.height,
            ),
        )
    }
}

private fun DrawScope.drawLimbIcon(
    path: Path,
    center: Offset,
    sizePx: Float,
    color: Color,
    mirror: Boolean,
) {
    val canvas = drawContext.canvas
    canvas.save()
    canvas.translate(center.x, center.y)
    if (mirror) canvas.scale(-1f, 1f)
    val scale = sizePx / 48f
    canvas.scale(scale, scale)
    canvas.translate(-24f, -24f)
    drawPath(path = path, color = color)
    canvas.restore()
}

private const val HAND_PATH =
    "M25 48q-6.85 0-11.675-4.825Q8.5 38.35 8.5 31.5v-18q0-1.9 1.325-3.2Q11.15 9 13 9q.35 0 .75.075t.7" +
    "5.175V7.5q0-1.9 1.325-3.2Q17.15 3 19 3q.4 0 .825.075.425.075.825.225.55-1.45 1.725-2.375T25 0q1." +
    "75 0 3.125 1.275T29.5 4.3q.25-.1.65-.2T31 4q1.9 0 3.2 1.3 1.3 1.3 1.3 3.2v8.2q.4-.1.825-.15.425-" +
    ".05.675-.05 1.9 0 3.2 1.3 1.3 1.3 1.3 3.2v10.5q0 6.85-4.825 11.675Q31.85 48 25 48Zm0-3q2.8 0 5.2" +
    "75-1.05 2.475-1.05 4.3-2.875 1.825-1.825 2.875-4.3Q38.5 34.3 38.5 31.5V21q0-.65-.425-1.075Q37.65" +
    " 19.5 37 19.5q-.6 0-1.05.425-.45.425-.45 1.075v8.5l-.65.1q-2.25.35-3.725 2T29.5 35.5h-3q.15-2.8 " +
    "1.775-5t4.225-3.3V8.5q0-.65-.425-1.075Q31.65 7 31 7q-.6 0-1.05.425-.45.425-.45 1.075v13h-3v-17q0" +
    "-.65-.425-1.075Q25.65 3 25 3q-.6 0-1.05.425-.45.425-.45 1.075v17h-3v-14q0-.65-.425-1.075Q19.65 6" +
    " 19 6q-.6 0-1.05.425-.45.425-.45 1.075v16h-3v-10q0-.65-.425-1.075Q13.65 12 13 12q-.6 0-1.05.425-" +
    ".45.425-.45 1.075v18q0 2.8 1.05 5.275 1.05 2.475 2.875 4.3 1.825 1.825 4.3 2.875Q22.2 45 25 45Z"
private const val FOOT_PATH =
    "M11 15.5q-.65 0-1.075-.425Q9.5 14.65 9.5 14q0-.65.425-1.075Q10.35 12.5 11 12.5q.65 0 1.075.425.4" +
    "25.425.425 1.075 0 .65-.425 1.075-.425.425-1.075.425ZM20 44q-3.3 0-5.65-2.35Q12 39.3 12 36V24q0-" +
    "5 3.5-8.5T24 12h3.65q3.45 0 5.9 2.325T36 20.05q0 2.3-1.225 4.225Q33.55 26.2 31.45 27.2q-1.6.75-2" +
    ".525 2.225Q28 30.9 28 32.65V36q0 3.35-2.325 5.675Q23.35 44 20 44Zm-4-32q-.65 0-1.075-.425-.425-." +
    "425-.425-1.075v-2q0-.65.425-1.075Q15.35 7 16 7q.65 0 1.075.425.425.425.425 1.075v2q0 .65-.425 1." +
    "075Q16.65 12 16 12Zm4 29q2.1 0 3.55-1.45Q25 38.1 25 36v-3.35q0-2.6 1.375-4.8 1.375-2.2 3.775-3.3" +
    "5 1.3-.65 2.075-1.85Q33 21.45 33 20q0-2.1-1.575-3.55Q29.85 15 27.65 15H24q-3.75 0-6.375 2.625T15" +
    " 24v12q0 2.1 1.45 3.55Q17.9 41 20 41Zm2-31q-.65 0-1.075-.425Q20.5 9.15 20.5 8.5v-2q0-.65.425-1.0" +
    "75Q21.35 5 22 5q.65 0 1.075.425.425.425.425 1.075v2q0 .65-.425 1.075Q22.65 10 22 10Zm6 0q-.65 0-" +
    "1.075-.425Q26.5 9.15 26.5 8.5v-3q0-.65.425-1.075Q27.35 4 28 4q.65 0 1.075.425.425.425.425 1.075v" +
    "3q0 .65-.425 1.075Q28.65 10 28 10Zm7 2q-1.05 0-1.775-.725Q32.5 10.55 32.5 9.5v-3q0-1.05.725-1.77" +
    "5Q33.95 4 35 4q1.05 0 1.775.725.725.725.725 1.775v3q0 1.05-.725 1.775Q36.05 12 35 12Z"
