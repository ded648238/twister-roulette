package com.example.twisterroulette.ui

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.os.Build
import android.view.HapticFeedbackConstants
import androidx.compose.animation.animateColorAsState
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
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Celebration
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.Vibration
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.twisterroulette.audio.VoiceState
import com.example.twisterroulette.game.GameSettings
import com.example.twisterroulette.game.GameViewModel
import com.example.twisterroulette.game.TwisterColor
import com.example.twisterroulette.game.TwisterMove

@Composable
fun RouletteScreen(viewModel: GameViewModel) {
    val ui by viewModel.ui.collectAsStateWithLifecycle()
    val voiceEnabled by viewModel.voiceEnabled.collectAsStateWithLifecycle()
    val soundsEnabled by viewModel.soundsEnabled.collectAsStateWithLifecycle()
    val vibrationEnabled by viewModel.vibrationEnabled.collectAsStateWithLifecycle()
    val autoSpinEnabled by viewModel.autoSpinEnabled.collectAsStateWithLifecycle()
    val autoSpinIntervalSec by viewModel.autoSpinIntervalSec.collectAsStateWithLifecycle()
    val voiceState by viewModel.voiceState.collectAsStateWithLifecycle()

    var showSettings by rememberSaveable { mutableStateOf(false) }

    val view = LocalView.current
    val context = LocalContext.current
    val rotationProvider = remember(viewModel) { { viewModel.rotation } }

    // Пока приложение в фоне, авто прокрутка не запускается; при возврате продолжаем.
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner, viewModel) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_STOP -> viewModel.onAppBackgrounded()
                Lifecycle.Event.ON_START -> viewModel.onAppForegrounded()
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    // На жёлтом фоне результата иконки системных баров делаем тёмными.
    val lightSystemBars = ui.showResult && ui.result?.color == TwisterColor.YELLOW
    LaunchedEffect(lightSystemBars) {
        val window = context.findActivity()?.window ?: return@LaunchedEffect
        WindowCompat.getInsetsController(window, view).apply {
            isAppearanceLightStatusBars = lightSystemBars
            isAppearanceLightNavigationBars = lightSystemBars
        }
    }

    // Экран не гаснет, пока крутится колесо, висит результат или включена авто прокрутка.
    val keepScreenOn = ui.isSpinning || ui.showResult || autoSpinEnabled
    DisposableEffect(keepScreenOn) {
        view.keepScreenOn = keepScreenOn
        onDispose { view.keepScreenOn = false }
    }

    val tapHaptic: () -> Unit = {
        if (vibrationEnabled) {
            view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
        }
    }

    val autoSecondsLeft = rememberCountdownSeconds(ui.nextAutoSpinAtElapsedMs)
    val statusText = when {
        ui.isSpinning -> "Колесо замедляется…"
        autoSpinEnabled && ui.nextAutoSpinAtElapsedMs == null -> "Авто прокрутка включена"
        autoSpinEnabled && autoSecondsLeft > 0 -> "Следующая прокрутка через $autoSecondsLeft с"
        autoSpinEnabled -> "Следующая прокрутка сейчас…"
        else -> "Нажми на колесо или кнопку"
    }
    val statusAccent = when {
        ui.isSpinning -> Violet
        autoSpinEnabled && ui.nextAutoSpinAtElapsedMs == null -> Gold
        autoSpinEnabled && autoSecondsLeft > 0 -> Gold
        autoSpinEnabled -> Mint
        else -> TextSecondary
    }

    // Отдельный отклик в момент выпадения результата.
    LaunchedEffect(ui.showResult) {
        if (ui.showResult && vibrationEnabled) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                view.performHapticFeedback(HapticFeedbackConstants.CONFIRM)
            } else {
                view.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
            }
        }
    }

    val doSpin: () -> Unit = {
        if (!ui.isSpinning) {
            tapHaptic()
            viewModel.spin()
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    listOf(Color(0xFF1C1142), Ink, InkDeep)
                )
            )
    ) {
        BackgroundGlow(
            modifier = Modifier.fillMaxSize(),
            active = ui.isSpinning || autoSpinEnabled,
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(horizontal = 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Spacer(Modifier.height(8.dp))
            TopBar(
                spinning = ui.isSpinning,
                onSettings = {
                    tapHaptic()
                    showSettings = true
                },
            )
            Spacer(Modifier.height(12.dp))

            BoxWithConstraints(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                contentAlignment = Alignment.Center,
            ) {
                // Слот результата, кнопка, панель авто прокрутки и статус всегда
                // примыкают к колесу, а вся группа центрируется по высоте — на высоких
                // экранах не остаётся разрыва.
                val controlsHeight = 4.dp + ResultSlotHeight + 10.dp + SpinButtonHeight +
                    10.dp + AutoSpinPanelHeight + 10.dp + StatusLineHeight + 10.dp
                val wheelSize = minOf(maxWidth, maxHeight - controlsHeight)
                    .coerceIn(140.dp, 400.dp)
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState()),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    RouletteWheel(
                        rotation = rotationProvider,
                        spinning = ui.isSpinning,
                        onSpin = doSpin,
                        size = wheelSize,
                    )
                    Spacer(Modifier.height(4.dp))
                    // Результат этой прокрутки под колесом: виден после закрытия
                    // полноэкранной заставки и держится до начала следующей прокрутки.
                    ResultSlot(move = ui.result.takeIf { !ui.showResult })
                    Spacer(Modifier.height(10.dp))
                    SpinButton(spinning = ui.isSpinning, onClick = doSpin)
                    Spacer(Modifier.height(10.dp))
                    AutoSpinPanel(
                        enabled = autoSpinEnabled,
                        intervalSec = autoSpinIntervalSec,
                        onEnabledChange = { enabled ->
                            tapHaptic()
                            viewModel.setAutoSpinEnabled(enabled)
                        },
                        onIntervalChange = { seconds ->
                            tapHaptic()
                            viewModel.setAutoSpinIntervalSec(seconds)
                        },
                    )
                    Spacer(Modifier.height(10.dp))
                    StatusPill(text = statusText, accent = statusAccent)
                    Spacer(Modifier.height(10.dp))
                }
            }
        }

        if (ui.showResult) {
            ui.result?.let { move ->
                ResultOverlay(
                    move = move,
                    deadlineElapsedMs = ui.resultDeadlineElapsedMs,
                    voiceEnabled = voiceEnabled,
                    voiceState = voiceState,
                    autoSpinEnabled = autoSpinEnabled,
                    nextAutoSpinAtElapsedMs = ui.nextAutoSpinAtElapsedMs,
                    onDisableAutoSpin = {
                        tapHaptic()
                        viewModel.setAutoSpinEnabled(false)
                    },
                    onDismiss = { viewModel.dismissResult() },
                    onSpinAgain = {
                        tapHaptic()
                        viewModel.spinAgain()
                    },
                    onRepeatVoice = {
                        tapHaptic()
                        viewModel.repeatVoice()
                    },
                )
            }
        }
    }

    if (showSettings) {
        SettingsDialog(
            voiceEnabled = voiceEnabled,
            soundsEnabled = soundsEnabled,
            vibrationEnabled = vibrationEnabled,
            voiceState = voiceState,
            onVoiceChange = viewModel::setVoiceEnabled,
            onSoundsChange = viewModel::setSoundsEnabled,
            onVibrationChange = viewModel::setVibrationEnabled,
            onDismiss = { showSettings = false },
        )
    }
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

private val ResultSlotHeight: Dp = 72.dp
private val SpinButtonHeight: Dp = 68.dp
private val AutoSpinPanelHeight: Dp = 104.dp
private val StatusLineHeight: Dp = 30.dp

@Composable
private fun BackgroundGlow(
    modifier: Modifier = Modifier,
    active: Boolean = false,
) {
    val boost = if (active) 1f else 0.82f
    Canvas(modifier) {
        val w = size.width
        val h = size.height

        val violetCenter = Offset(w * 0.06f, h * 0.06f)
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(Violet.copy(alpha = 0.32f * boost), Color.Transparent),
                center = violetCenter,
                radius = w * 0.88f,
            ),
            radius = w * 0.88f,
            center = violetCenter,
        )
        val magentaCenter = Offset(w * 1.02f, h * 0.48f)
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(Magenta.copy(alpha = 0.14f * boost), Color.Transparent),
                center = magentaCenter,
                radius = w * 0.68f,
            ),
            radius = w * 0.68f,
            center = magentaCenter,
        )
        val goldCenter = Offset(w * 0.42f, h * 1.02f)
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(Gold.copy(alpha = 0.13f * boost), Color.Transparent),
                center = goldCenter,
                radius = w * 0.78f,
            ),
            radius = w * 0.78f,
            center = goldCenter,
        )

        // Тонкие декоративные окружности в углах.
        val ring = Color.White.copy(alpha = 0.05f)
        drawCircle(
            color = ring,
            radius = w * 0.52f,
            center = Offset(w * 1.02f, h * 0.10f),
            style = Stroke(width = 1.5.dp.toPx()),
        )
        drawCircle(
            color = ring.copy(alpha = 0.03f),
            radius = w * 0.70f,
            center = Offset(w * 1.02f, h * 0.10f),
            style = Stroke(width = 1.dp.toPx()),
        )
        drawCircle(
            color = ring,
            radius = w * 0.46f,
            center = Offset(w * -0.04f, h * 0.88f),
            style = Stroke(width = 1.5.dp.toPx()),
        )
        drawCircle(
            color = ring.copy(alpha = 0.03f),
            radius = w * 0.64f,
            center = Offset(w * -0.04f, h * 0.88f),
            style = Stroke(width = 1.dp.toPx()),
        )

        // Россыпь «звёзд» на фоне.
        val stars = listOf(
            0.14f to 0.16f, 0.24f to 0.10f, 0.80f to 0.14f, 0.90f to 0.24f,
            0.10f to 0.34f, 0.92f to 0.42f, 0.08f to 0.62f, 0.86f to 0.68f,
            0.16f to 0.78f, 0.78f to 0.84f, 0.28f to 0.94f, 0.68f to 0.94f,
            0.56f to 0.06f, 0.40f to 0.04f, 0.94f to 0.54f, 0.04f to 0.48f,
        )
        stars.forEachIndexed { index, (x, y) ->
            drawCircle(
                color = Color.White.copy(alpha = if (index % 3 == 0) 0.22f else 0.11f),
                radius = if (index % 3 == 0) 2.2.dp.toPx() else 1.4.dp.toPx(),
                center = Offset(w * x, h * y),
            )
        }
    }
}

@Composable
private fun TopBar(spinning: Boolean, onSettings: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(48.dp)
                .shadow(
                    elevation = 12.dp,
                    shape = RoundedCornerShape(16.dp),
                    ambientColor = Gold.copy(alpha = 0.35f),
                    spotColor = Gold.copy(alpha = 0.35f),
                )
                .clip(RoundedCornerShape(16.dp))
                .background(Brush.linearGradient(listOf(GoldLight, Gold, GoldDeep))),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = Icons.Rounded.Celebration,
                contentDescription = null,
                tint = Color(0xFF2A1B00),
                modifier = Modifier.size(26.dp),
            )
        }
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Surface(
                shape = RoundedCornerShape(50),
                color = Gold.copy(alpha = 0.14f),
                border = BorderStroke(1.dp, Gold.copy(alpha = 0.28f)),
            ) {
                Text(
                    text = "ВЕЧЕРИНКА",
                    color = Gold,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 2.4.sp,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                )
            }
            Spacer(Modifier.height(5.dp))
            Text(
                text = "Твистер-рулетка",
                color = TextPrimary,
                fontSize = 25.sp,
                fontWeight = FontWeight.Black,
                letterSpacing = (-0.4).sp,
            )
        }
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = Color.White.copy(alpha = 0.06f),
            border = BorderStroke(1.dp, GlassBorder),
        ) {
            IconButton(
                onClick = onSettings,
                enabled = !spinning,
                modifier = Modifier.size(48.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Settings,
                    contentDescription = "Настройки",
                    tint = if (spinning) TextSecondary.copy(alpha = 0.35f) else TextPrimary,
                )
            }
        }
    }
}

/** Фиксированное место под колесом, чтобы колесо не дёргалось при появлении результата. */
@Composable
private fun ResultSlot(move: TwisterMove?) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(ResultSlotHeight),
        contentAlignment = Alignment.Center,
    ) {
        if (move != null) {
            UnderWheelResult(move)
        } else {
            ResultPlaceholder()
        }
    }
}

@Composable
private fun ResultPlaceholder() {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .height(68.dp),
        shape = RoundedCornerShape(22.dp),
        color = Color.White.copy(alpha = 0.025f),
        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.07f)),
    ) {
        Row(
            modifier = Modifier.fillMaxSize(),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(8.dp)
                    .clip(CircleShape)
                    .background(Gold.copy(alpha = 0.35f)),
            )
            Spacer(Modifier.width(10.dp))
            Text(
                text = "Комбинация появится после прокрутки",
                color = TextSecondary.copy(alpha = 0.55f),
                fontSize = 12.sp,
                fontWeight = FontWeight.Medium,
            )
        }
    }
}

@Composable
private fun UnderWheelResult(move: TwisterMove) {
    val accent = Color(move.color.argb)
    val wordColor = lerp(accent, Color.White, 0.15f)
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .height(68.dp)
            .shadow(
                elevation = 10.dp,
                shape = RoundedCornerShape(22.dp),
                ambientColor = accent.copy(alpha = 0.28f),
                spotColor = accent.copy(alpha = 0.28f),
            ),
        shape = RoundedCornerShape(22.dp),
        color = Color.Transparent,
        border = BorderStroke(1.dp, accent.copy(alpha = 0.55f)),
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .clip(RoundedCornerShape(22.dp))
                .background(
                    Brush.horizontalGradient(
                        listOf(
                            accent.copy(alpha = 0.28f),
                            accent.copy(alpha = 0.10f),
                            Color.White.copy(alpha = 0.04f),
                        )
                    )
                ),
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .size(42.dp)
                        .clip(CircleShape)
                        .background(accent.copy(alpha = 0.22f))
                        .border(1.dp, accent.copy(alpha = 0.45f), CircleShape),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(text = move.limb.emoji, fontSize = 21.sp)
                }
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "РЕЗУЛЬТАТ",
                        color = TextSecondary.copy(alpha = 0.75f),
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 2.sp,
                    )
                    Spacer(Modifier.height(2.dp))
                    BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                        val titleSize = (maxWidth.value * 0.064f).coerceIn(13.5f, 19f).sp
                        Text(
                            text = buildAnnotatedString {
                                append(move.limb.displayName.uppercase())
                                append(" · ")
                                withStyle(SpanStyle(color = wordColor)) {
                                    append(move.color.displayName.uppercase())
                                }
                            },
                            color = TextPrimary,
                            fontSize = titleSize,
                            fontWeight = FontWeight.Black,
                            maxLines = 1,
                            softWrap = false,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun AutoSpinPanel(
    enabled: Boolean,
    intervalSec: Int,
    onEnabledChange: (Boolean) -> Unit,
    onIntervalChange: (Int) -> Unit,
) {
    val shape = RoundedCornerShape(24.dp)
    val borderColor by animateColorAsState(
        targetValue = if (enabled) Gold.copy(alpha = 0.48f) else GlassBorder,
        label = "autoPanelBorder",
    )
    val panelTint by animateColorAsState(
        targetValue = if (enabled) Gold.copy(alpha = 0.10f) else Color.White.copy(alpha = 0.055f),
        label = "autoPanelTint",
    )
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .height(AutoSpinPanelHeight),
        shape = shape,
        color = Color.Transparent,
        border = BorderStroke(1.dp, borderColor),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .clip(shape)
                .background(
                    Brush.verticalGradient(
                        listOf(panelTint, Color.White.copy(alpha = 0.025f))
                    )
                )
                .padding(horizontal = 12.dp, vertical = 8.dp),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .clip(RoundedCornerShape(16.dp))
                    .toggleable(
                        value = enabled,
                        role = Role.Switch,
                        onValueChange = onEnabledChange,
                    )
                    .padding(horizontal = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(
                            if (enabled) Gold.copy(alpha = 0.18f) else Color.White.copy(alpha = 0.06f)
                        ),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Timer,
                        contentDescription = null,
                        tint = if (enabled) Gold else TextSecondary.copy(alpha = 0.85f),
                        modifier = Modifier.size(19.dp),
                    )
                }
                Spacer(Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Авто прокрутка",
                        color = TextPrimary,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Text(
                        text = if (enabled) "Идёт по расписанию" else "Игра вдвоём без ведущего",
                        color = TextSecondary.copy(alpha = 0.68f),
                        fontSize = 11.sp,
                    )
                }
                Switch(
                    checked = enabled,
                    onCheckedChange = null,
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = Color(0xFF241800),
                        checkedTrackColor = Gold,
                        uncheckedThumbColor = TextSecondary,
                        uncheckedTrackColor = Color.White.copy(alpha = 0.12f),
                        uncheckedBorderColor = Color.White.copy(alpha = 0.25f),
                    ),
                )
            }
            Spacer(Modifier.height(4.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "Интервал",
                    color = TextSecondary.copy(alpha = 0.9f),
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Medium,
                )
                Spacer(Modifier.weight(1f))
                Surface(
                    shape = RoundedCornerShape(50),
                    color = Color.White.copy(alpha = 0.055f),
                    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.09f)),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 2.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        IntervalStepButton(
                            icon = Icons.Rounded.Remove,
                            contentDescription = "Уменьшить интервал",
                            enabled = intervalSec > GameSettings.AUTO_SPIN_MIN_SEC,
                            onClick = { onIntervalChange(intervalSec - GameSettings.AUTO_SPIN_STEP_SEC) },
                        )
                        Text(
                            text = "$intervalSec с",
                            color = if (enabled) Gold else TextPrimary,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold,
                            textAlign = TextAlign.Center,
                            modifier = Modifier
                                .widthIn(min = 54.dp)
                                .padding(horizontal = 2.dp),
                        )
                        IntervalStepButton(
                            icon = Icons.Rounded.Add,
                            contentDescription = "Увеличить интервал",
                            enabled = intervalSec < GameSettings.AUTO_SPIN_MAX_SEC,
                            onClick = { onIntervalChange(intervalSec + GameSettings.AUTO_SPIN_STEP_SEC) },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun IntervalStepButton(
    icon: ImageVector,
    contentDescription: String,
    enabled: Boolean,
    onClick: () -> Unit,
) {
    Surface(
        shape = CircleShape,
        color = Color.White.copy(alpha = if (enabled) 0.09f else 0.025f),
        modifier = Modifier
            .size(38.dp)
            .clip(CircleShape)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                enabled = enabled,
                role = Role.Button,
                onClick = onClick,
            ),
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                tint = if (enabled) TextPrimary else TextSecondary.copy(alpha = 0.35f),
                modifier = Modifier.size(20.dp),
            )
        }
    }
}

@Composable
private fun SpinButton(spinning: Boolean, onClick: () -> Unit) {
    val shape = RoundedCornerShape(24.dp)
    val gradient = if (spinning) {
        listOf(Gold.copy(alpha = 0.38f), GoldDeep.copy(alpha = 0.32f))
    } else {
        listOf(Color(0xFFFFEC8A), Gold, Color(0xFFF2A51A))
    }
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(SpinButtonHeight)
            .shadow(
                elevation = if (spinning) 2.dp else 16.dp,
                shape = shape,
                ambientColor = Gold.copy(alpha = 0.42f),
                spotColor = Gold.copy(alpha = 0.5f),
            )
            .clip(shape)
            .background(Brush.verticalGradient(gradient))
            .border(
                1.dp,
                Brush.verticalGradient(
                    listOf(Color.White.copy(alpha = 0.65f), Color.White.copy(alpha = 0.05f))
                ),
                shape,
            )
            .clickable(
                enabled = !spinning,
                role = Role.Button,
                onClickLabel = "Крутить",
                onClick = onClick,
            ),
        contentAlignment = Alignment.Center,
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
        ) {
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(CircleShape)
                    .background(Color(0xFF241800).copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center,
            ) {
                if (spinning) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(20.dp),
                        color = Color(0xFF241800),
                        strokeWidth = 2.5.dp,
                    )
                } else {
                    Icon(
                        imageVector = Icons.Rounded.Refresh,
                        contentDescription = null,
                        tint = Color(0xFF241800),
                        modifier = Modifier.size(24.dp),
                    )
                }
            }
            Spacer(Modifier.width(12.dp))
            Text(
                text = if (spinning) "КРУТИМ…" else "КРУТИТЬ",
                color = Color(0xFF241800),
                fontSize = 22.sp,
                fontWeight = FontWeight.Black,
                letterSpacing = 1.8.sp,
            )
        }
    }
}

@Composable
private fun StatusPill(text: String, accent: Color) {
    val shape = RoundedCornerShape(50)
    Surface(
        modifier = Modifier.height(StatusLineHeight),
        shape = shape,
        color = Color.White.copy(alpha = 0.045f),
        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.07f)),
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 14.dp),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(7.dp)
                    .clip(CircleShape)
                    .background(accent),
            )
            Spacer(Modifier.width(8.dp))
            Text(
                text = text,
                color = TextSecondary.copy(alpha = 0.9f),
                fontSize = 12.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
            )
        }
    }
}

@Composable
private fun SettingsDialog(
    voiceEnabled: Boolean,
    soundsEnabled: Boolean,
    vibrationEnabled: Boolean,
    voiceState: VoiceState,
    onVoiceChange: (Boolean) -> Unit,
    onSoundsChange: (Boolean) -> Unit,
    onVibrationChange: (Boolean) -> Unit,
    onDismiss: () -> Unit,
) {
    val voiceUnavailable = voiceState == VoiceState.UNAVAILABLE
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = SurfaceDark,
        titleContentColor = TextPrimary,
        textContentColor = TextSecondary,
        shape = RoundedCornerShape(30.dp),
        title = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(42.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(Gold.copy(alpha = 0.16f)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Settings,
                        contentDescription = null,
                        tint = Gold,
                        modifier = Modifier.size(22.dp),
                    )
                }
                Spacer(Modifier.width(12.dp))
                Column {
                    Text(
                        text = "Настройки",
                        color = TextPrimary,
                        fontWeight = FontWeight.Black,
                        fontSize = 22.sp,
                    )
                    Text(
                        text = "Звук и отклик",
                        color = TextSecondary.copy(alpha = 0.75f),
                        fontSize = 12.sp,
                    )
                }
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                SettingRow(
                    icon = Icons.AutoMirrored.Rounded.VolumeUp,
                    accent = Violet,
                    title = "Озвучка результата",
                    subtitle = when (voiceState) {
                        VoiceState.INITIALIZING -> "Инициализация голосового движка…"
                        VoiceState.READY -> "Русский голос найден"
                        VoiceState.READY_FALLBACK -> "Русский голос не найден — используется системный"
                        VoiceState.UNAVAILABLE -> "Русский голос не найден. Установите его в настройках синтеза речи Android"
                    },
                    checked = voiceEnabled && !voiceUnavailable,
                    enabled = !voiceUnavailable,
                    onCheckedChange = onVoiceChange,
                )
                SettingRow(
                    icon = Icons.Rounded.MusicNote,
                    accent = Gold,
                    title = "Звуки колеса",
                    subtitle = "Тики при прокрутке и звук финиша",
                    checked = soundsEnabled,
                    enabled = true,
                    onCheckedChange = onSoundsChange,
                )
                SettingRow(
                    icon = Icons.Rounded.Vibration,
                    accent = Magenta,
                    title = "Вибрация",
                    subtitle = "Отклик при нажатии и выпадении",
                    checked = vibrationEnabled,
                    enabled = true,
                    onCheckedChange = onVibrationChange,
                )
            }
        },
        confirmButton = {
            Button(
                onClick = onDismiss,
                shape = RoundedCornerShape(50),
                colors = ButtonDefaults.buttonColors(
                    containerColor = Gold,
                    contentColor = Color(0xFF241800),
                ),
                contentPadding = PaddingValues(horizontal = 24.dp, vertical = 10.dp),
            ) {
                Text(
                    text = "Готово",
                    fontWeight = FontWeight.Black,
                    fontSize = 16.sp,
                )
            }
        },
    )
}

@Composable
private fun SettingRow(
    icon: ImageVector,
    accent: Color,
    title: String,
    subtitle: String,
    checked: Boolean,
    enabled: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .toggleable(
                value = checked,
                enabled = enabled,
                role = Role.Switch,
                onValueChange = onCheckedChange,
            ),
        shape = RoundedCornerShape(18.dp),
        color = Color.White.copy(alpha = if (enabled) 0.055f else 0.025f),
        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.06f)),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 11.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .clip(RoundedCornerShape(13.dp))
                    .background(accent.copy(alpha = if (enabled) 0.16f else 0.07f)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = if (enabled) accent else TextSecondary.copy(alpha = 0.5f),
                    modifier = Modifier.size(21.dp),
                )
            }
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    color = if (enabled) TextPrimary else TextPrimary.copy(alpha = 0.5f),
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold,
                )
                Text(
                    text = subtitle,
                    color = TextSecondary.copy(alpha = 0.75f),
                    fontSize = 12.sp,
                    lineHeight = 16.sp,
                )
            }
            Spacer(Modifier.width(8.dp))
            Switch(
                checked = checked,
                onCheckedChange = null,
                enabled = enabled,
                colors = SwitchDefaults.colors(
                    checkedThumbColor = Color(0xFF241800),
                    checkedTrackColor = Gold,
                    uncheckedThumbColor = TextSecondary,
                    uncheckedTrackColor = Color.White.copy(alpha = 0.12f),
                    uncheckedBorderColor = Color.White.copy(alpha = 0.25f),
                ),
            )
        }
    }
}
