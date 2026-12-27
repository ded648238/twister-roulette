package com.example.twisterroulette.ui

import android.os.SystemClock
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.twisterroulette.audio.VoiceState
import com.example.twisterroulette.game.GameUiState
import com.example.twisterroulette.game.TwisterMove
import kotlinx.coroutines.delay
import kotlin.math.ceil
import kotlin.math.sin
import kotlin.random.Random

/**
 * Полноэкранный результат на 15 секунд: цвет фона = выпавший цвет, огромные
 * «ЛЕВАЯ НОГА» и «ЖЁЛТЫЙ», таймер, конфетти, кнопки повтора и озвучки.
 */
@Composable
fun ResultOverlay(
    move: TwisterMove,
    deadlineElapsedMs: Long,
    voiceEnabled: Boolean,
    voiceState: VoiceState,
    onDismiss: () -> Unit,
    onSpinAgain: () -> Unit,
    onRepeatVoice: () -> Unit,
    autoSpinEnabled: Boolean = false,
    nextAutoSpinAtElapsedMs: Long? = null,
    onDisableAutoSpin: () -> Unit = {},
) {
    val base = Color(move.color.argb)
    val darkText = base.luminance() > 0.55f
    val content = if (darkText) Color(0xFF231800) else Color.White
    val soft = content.copy(alpha = 0.80f)

    val autoSecondsLeft = rememberCountdownSeconds(nextAutoSpinAtElapsedMs)
    val autoSpinLabel = when {
        nextAutoSpinAtElapsedMs == null -> "АВТО"
        autoSecondsLeft > 0 -> "АВТО · через $autoSecondsLeft с"
        else -> "АВТО · после закрытия"
    }

    var progress by remember(deadlineElapsedMs) { mutableFloatStateOf(1f) }
    var secondsLeft by remember(deadlineElapsedMs) {
        mutableIntStateOf((GameUiState.RESULT_SHOW_MS / 1000L).toInt())
    }

    LaunchedEffect(deadlineElapsedMs) {
        while (true) {
            val left = deadlineElapsedMs - SystemClock.elapsedRealtime()
            if (left <= 0L) {
                progress = 0f
                secondsLeft = 0
                break
            }
            progress = (left / GameUiState.RESULT_SHOW_MS.toFloat()).coerceIn(0f, 1f)
            secondsLeft = ceil(left / 1000f).toInt()
            delay(33L)
        }
    }

    val enter = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        enter.animateTo(1f, tween(durationMillis = 420, easing = FastOutSlowInEasing))
    }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    listOf(
                        lerp(base, Color.White, 0.16f),
                        base,
                        lerp(base, Color.Black, 0.24f),
                    )
                )
            )
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                role = Role.Button,
                onClickLabel = "Закрыть результат",
                onClick = onDismiss,
            )
    ) {
        val compact = maxHeight < 640.dp
        val topButtonSize = if (compact) 40.dp else 46.dp
        val pillVPad = if (compact) 4.dp else 6.dp
        val pillFont = if (compact) 11.sp else 12.sp
        val emblemSize = if (compact) 88.dp else 140.dp
        val emblemInner = if (compact) 70.dp else 112.dp
        val emblemEmoji = if (compact) 38.sp else 60.sp
        val emblemGap = if (compact) 10.dp else 18.dp
        val barWidth = if (compact) 44.dp else 52.dp
        val barHeight = if (compact) 3.dp else 4.dp
        val timerFont = if (compact) 12.sp else 13.sp
        val timerVPad = if (compact) 4.dp else 6.dp
        val progressHeight = if (compact) 7.dp else 10.dp
        val actionsGap = if (compact) 12.dp else 18.dp
        val voiceSize = if (compact) 52.dp else 64.dp
        val voiceIcon = if (compact) 23.dp else 28.dp
        val primaryHeight = if (compact) 52.dp else 64.dp
        val primaryFont = if (compact) 16.sp else 18.sp
        val footerFont = if (compact) 10.sp else 11.sp

        // Мягкие декоративные круги и кольца на фоне.
        Canvas(Modifier.fillMaxSize()) {
            drawCircle(
                color = content.copy(alpha = 0.06f),
                radius = size.minDimension * 0.55f,
                center = Offset(size.width * 0.08f, size.height * 0.14f),
            )
            drawCircle(
                color = content.copy(alpha = 0.05f),
                radius = size.minDimension * 0.48f,
                center = Offset(size.width * 0.96f, size.height * 0.82f),
            )
            val ringCenter = Offset(size.width / 2f, size.height * 0.37f)
            drawCircle(
                color = content.copy(alpha = 0.08f),
                radius = size.minDimension * 0.44f,
                center = ringCenter,
                style = Stroke(width = 1.5.dp.toPx()),
            )
            drawCircle(
                color = content.copy(alpha = 0.045f),
                radius = size.minDimension * 0.56f,
                center = ringCenter,
                style = Stroke(width = 1.dp.toPx()),
            )
        }

        Confetti(Modifier.fillMaxSize())

        Column(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(
                    horizontal = if (compact) 20.dp else 24.dp,
                    vertical = if (compact) 6.dp else 10.dp,
                )
                .graphicsLayer {
                    alpha = enter.value
                    scaleX = 0.94f + 0.06f * enter.value
                    scaleY = 0.94f + 0.06f * enter.value
                },
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (autoSpinEnabled) {
                    AutoSpinChip(
                        label = autoSpinLabel,
                        contentColor = content,
                        onDisable = onDisableAutoSpin,
                    )
                }
                Spacer(Modifier.weight(1f))
                Surface(
                    shape = CircleShape,
                    color = content.copy(alpha = 0.16f),
                    border = BorderStroke(1.dp, content.copy(alpha = 0.28f)),
                    modifier = Modifier
                        .size(topButtonSize)
                        .shadow(6.dp, CircleShape)
                        .clip(CircleShape)
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            role = Role.Button,
                            onClickLabel = "Закрыть результат",
                            onClick = onDismiss,
                        ),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "Закрыть",
                            tint = content,
                            modifier = Modifier.size(if (compact) 20.dp else 22.dp),
                        )
                    }
                }
            }

            Spacer(Modifier.weight(1f))

            Surface(
                shape = RoundedCornerShape(50),
                color = content.copy(alpha = 0.16f),
                border = BorderStroke(1.dp, content.copy(alpha = 0.26f)),
            ) {
                Text(
                    text = "ВЫПАЛО",
                    color = content,
                    fontSize = pillFont,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 4.5.sp,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = pillVPad),
                )
            }
            Spacer(Modifier.height(emblemGap))

            Box(
                modifier = Modifier.size(emblemSize),
                contentAlignment = Alignment.Center,
            ) {
                Box(
                    modifier = Modifier
                        .size(emblemSize)
                        .clip(CircleShape)
                        .background(content.copy(alpha = 0.08f))
                        .border(1.5.dp, content.copy(alpha = 0.20f), CircleShape),
                )
                Box(
                    modifier = Modifier
                        .size(emblemInner)
                        .clip(CircleShape)
                        .background(content.copy(alpha = 0.14f))
                        .border(1.dp, content.copy(alpha = 0.18f), CircleShape),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(text = move.limb.emoji, fontSize = emblemEmoji)
                }
            }
            Spacer(Modifier.height(emblemGap))

            BoxWithConstraints(
                modifier = Modifier.fillMaxWidth(),
                contentAlignment = Alignment.Center,
            ) {
                val limbSize = (maxWidth.value * 0.135f).coerceIn(32f, 64f).sp
                Text(
                    text = move.limb.displayName.uppercase(),
                    color = content,
                    fontSize = limbSize,
                    fontWeight = FontWeight.Black,
                    maxLines = 1,
                    softWrap = false,
                    textAlign = TextAlign.Center,
                )
            }
            Spacer(Modifier.height(2.dp))

            BoxWithConstraints(
                modifier = Modifier.fillMaxWidth(),
                contentAlignment = Alignment.Center,
            ) {
                // «ЗЕЛЁНЫЙ» — самое длинное слово, 0.185 от ширины гарантирует, что влезет.
                val colorSize = (maxWidth.value * 0.185f).coerceIn(42f, 92f).sp
                Text(
                    text = move.color.displayName.uppercase(),
                    color = content,
                    fontSize = colorSize,
                    fontWeight = FontWeight.Black,
                    maxLines = 1,
                    softWrap = false,
                    letterSpacing = 1.sp,
                    textAlign = TextAlign.Center,
                )
            }
            Spacer(Modifier.height(if (compact) 6.dp else 12.dp))
            Box(
                modifier = Modifier
                    .width(barWidth)
                    .height(barHeight)
                    .clip(RoundedCornerShape(50))
                    .background(content.copy(alpha = 0.55f)),
            )

            Spacer(Modifier.weight(1f))

            Surface(
                shape = RoundedCornerShape(50),
                color = content.copy(alpha = 0.13f),
                border = BorderStroke(1.dp, content.copy(alpha = 0.18f)),
            ) {
                Text(
                    text = "Закроется через $secondsLeft с",
                    color = content.copy(alpha = 0.92f),
                    fontSize = timerFont,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = timerVPad),
                )
            }
            Spacer(Modifier.height(if (compact) 5.dp else 8.dp))
            LinearProgressIndicator(
                progress = { progress },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(progressHeight)
                    .clip(RoundedCornerShape(50)),
                color = content,
                trackColor = content.copy(alpha = 0.20f),
                gapSize = 0.dp,
                drawStopIndicator = {},
            )
            Spacer(Modifier.height(actionsGap))

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (voiceEnabled && voiceState != VoiceState.UNAVAILABLE) {
                    Surface(
                        shape = CircleShape,
                        color = content.copy(alpha = 0.18f),
                        border = BorderStroke(1.dp, content.copy(alpha = 0.30f)),
                        modifier = Modifier
                            .size(voiceSize)
                            .shadow(8.dp, CircleShape)
                            .clip(CircleShape)
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null,
                                role = Role.Button,
                                onClickLabel = "Озвучить ещё раз",
                                onClick = onRepeatVoice,
                            ),
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.VolumeUp,
                                contentDescription = "Озвучить ещё раз",
                                tint = content,
                                modifier = Modifier.size(voiceIcon),
                            )
                        }
                    }
                    Spacer(Modifier.width(12.dp))
                }

                val buttonBg = if (darkText) Color(0xFF231800) else Color.White
                val buttonFg = if (darkText) Gold else Color(0xFF17112B)
                val buttonShape = RoundedCornerShape(22.dp)
                Surface(
                    shape = buttonShape,
                    color = buttonBg,
                    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.28f)),
                    modifier = Modifier
                        .weight(1f)
                        .height(primaryHeight)
                        .shadow(12.dp, buttonShape)
                        .clip(buttonShape)
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            role = Role.Button,
                            onClick = onSpinAgain,
                        ),
                ) {
                    Row(
                        modifier = Modifier.fillMaxSize(),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Refresh,
                            contentDescription = null,
                            tint = buttonFg,
                            modifier = Modifier.size(if (compact) 21.dp else 24.dp),
                        )
                        Spacer(Modifier.width(10.dp))
                        Text(
                            text = "КРУТИТЬ ЕЩЁ",
                            color = buttonFg,
                            fontSize = primaryFont,
                            fontWeight = FontWeight.Black,
                            letterSpacing = 0.6.sp,
                        )
                    }
                }
            }

            if (voiceState == VoiceState.UNAVAILABLE) {
                Spacer(Modifier.height(if (compact) 6.dp else 10.dp))
                Text(
                    text = "Озвучка недоступна на этом устройстве",
                    color = soft,
                    fontSize = if (compact) 11.sp else 12.sp,
                    textAlign = TextAlign.Center,
                )
            }

            Spacer(Modifier.height(if (compact) 6.dp else 10.dp))
            Text(
                text = "Нажми в любом месте, чтобы закрыть",
                color = soft.copy(alpha = 0.8f),
                fontSize = footerFont,
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(4.dp))
        }
    }
}

/** Чип авторежима на заставке: показывает время до следующей прокрутки и выключает авто по тапу. */
@Composable
private fun AutoSpinChip(
    label: String,
    contentColor: Color,
    onDisable: () -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(50),
        color = contentColor.copy(alpha = 0.16f),
        border = BorderStroke(1.dp, contentColor.copy(alpha = 0.30f)),
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                role = Role.Button,
                onClickLabel = "Выключить авто прокрутку",
                onClick = onDisable,
            ),
    ) {
        Row(
            modifier = Modifier.padding(start = 12.dp, end = 8.dp, top = 8.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                imageVector = Icons.Rounded.Timer,
                contentDescription = null,
                tint = contentColor.copy(alpha = 0.9f),
                modifier = Modifier.size(15.dp),
            )
            Spacer(Modifier.width(6.dp))
            Text(
                text = label,
                color = contentColor,
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 0.3.sp,
                maxLines = 1,
            )
            Spacer(Modifier.width(6.dp))
            Icon(
                imageVector = Icons.Rounded.Close,
                contentDescription = "Выключить авто прокрутку",
                tint = contentColor.copy(alpha = 0.85f),
                modifier = Modifier.size(16.dp),
            )
        }
    }
}

private data class ConfettiParticle(
    val x: Float,
    val offset: Float,
    val speed: Float,
    val swayAmp: Float,
    val swayFreq: Float,
    val phase: Float,
    val widthDp: Float,
    val heightDp: Float,
    val spin: Float,
    val color: Color,
    val alpha: Float,
)

@Composable
private fun Confetti(modifier: Modifier = Modifier) {
    val particles = remember {
        val palette = listOf(
            Color.White,
            Gold,
            Color(0xFFE53935),
            Color(0xFF1E88E5),
            Color(0xFF43A047),
            Color(0xFFFF80AB),
            Color(0xFF80DEEA),
        )
        val rnd = Random(20261225)
        List(72) {
            ConfettiParticle(
                x = rnd.nextFloat(),
                offset = rnd.nextFloat() * 1.2f,
                speed = 0.08f + rnd.nextFloat() * 0.14f,
                swayAmp = 0.015f + rnd.nextFloat() * 0.04f,
                swayFreq = 0.6f + rnd.nextFloat() * 1.8f,
                phase = rnd.nextFloat() * 6.2832f,
                widthDp = 5f + rnd.nextFloat() * 7f,
                heightDp = 9f + rnd.nextFloat() * 9f,
                spin = -260f + rnd.nextFloat() * 520f,
                color = palette[rnd.nextInt(palette.size)],
                alpha = 0.55f + rnd.nextFloat() * 0.4f,
            )
        }
    }

    val time = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        time.animateTo(1f, tween(durationMillis = 16_000, easing = LinearEasing))
    }

    Canvas(modifier) {
        val t = time.value * 16f
        particles.forEach { p ->
            val y = ((p.offset + t * p.speed) % 1.15f - 0.075f) * size.height
            var nx = (p.x + sin(t * p.swayFreq + p.phase) * p.swayAmp) % 1f
            if (nx < 0f) nx += 1f
            val x = nx * size.width
            val w = p.widthDp * density
            val h = p.heightDp * density
            rotate(degrees = p.spin * t, pivot = Offset(x, y)) {
                drawRoundRect(
                    color = p.color,
                    topLeft = Offset(x - w / 2f, y - h / 2f),
                    size = Size(w, h),
                    cornerRadius = CornerRadius(2f * density, 2f * density),
                    alpha = p.alpha,
                )
            }
        }
    }
}
