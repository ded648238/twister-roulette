package com.example.twisterroulette.ui

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.os.Build
import android.view.HapticFeedbackConstants
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Add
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
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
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
                    listOf(Color(0xFF1B1039), Ink, InkDeep)
                )
            )
    ) {
        BackgroundGlow(Modifier.fillMaxSize())

        Column(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(horizontal = 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Spacer(Modifier.height(6.dp))
            TopBar(
                spinning = ui.isSpinning,
                onSettings = {
                    tapHaptic()
                    showSettings = true
                },
            )
            Spacer(Modifier.height(8.dp))

            BoxWithConstraints(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                contentAlignment = Alignment.Center,
            ) {
                // Слот результата, кнопка, панель авто прокрутки и подсказка всегда
                // примыкают к колесу, а вся группа центрируется по высоте — на высоких
                // экранах не остаётся разрыва.
                val controlsHeight = 4.dp + ResultSlotHeight + 10.dp + SpinButtonHeight +
                    8.dp + AutoSpinPanelHeight + 8.dp + StatusLineHeight + 8.dp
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
                    Spacer(Modifier.height(8.dp))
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
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = statusText,
                        color = TextSecondary.copy(alpha = 0.85f),
                        fontSize = 13.sp,
                        textAlign = TextAlign.Center,
                        maxLines = 1,
                        modifier = Modifier.height(StatusLineHeight),
                    )
                    Spacer(Modifier.height(8.dp))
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
private val SpinButtonHeight: Dp = 66.dp
private val AutoSpinPanelHeight: Dp = 96.dp
private val StatusLineHeight: Dp = 20.dp

@Composable
private fun BackgroundGlow(modifier: Modifier = Modifier) {
    Canvas(modifier) {
        val w = size.width
        val h = size.height
        val violetCenter = Offset(w * 0.12f, h * 0.10f)
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(Color(0x668B7CFF), Color.Transparent),
                center = violetCenter,
                radius = w * 0.78f,
            ),
            radius = w * 0.78f,
            center = violetCenter,
        )
        val redCenter = Offset(w * 0.98f, h * 0.56f)
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(Color(0x3DE53935), Color.Transparent),
                center = redCenter,
                radius = w * 0.66f,
            ),
            radius = w * 0.66f,
            center = redCenter,
        )
        val goldCenter = Offset(w * 0.5f, h * 1.02f)
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(Color(0x2EFDD835), Color.Transparent),
                center = goldCenter,
                radius = w * 0.72f,
            ),
            radius = w * 0.72f,
            center = goldCenter,
        )
    }
}

@Composable
private fun TopBar(spinning: Boolean, onSettings: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = "ВЕЧЕРИНКА",
                color = Gold,
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 3.sp,
            )
            Text(
                text = "Твистер-рулетка",
                color = TextPrimary,
                fontSize = 25.sp,
                fontWeight = FontWeight.Black,
            )
        }
        Surface(
            shape = CircleShape,
            color = Color.White.copy(alpha = 0.08f),
            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.12f)),
        ) {
            IconButton(onClick = onSettings, enabled = !spinning) {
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
            .height(68.dp),
        shape = RoundedCornerShape(20.dp),
        color = accent.copy(alpha = 0.14f),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.5f)),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(12.dp)
                    .clip(CircleShape)
                    .background(accent),
            )
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "РЕЗУЛЬТАТ",
                    color = TextSecondary.copy(alpha = 0.75f),
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 2.sp,
                )
                Spacer(Modifier.height(1.dp))
                BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                    val titleSize = (maxWidth.value * 0.062f).coerceIn(14f, 20f).sp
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

@Composable
private fun AutoSpinPanel(
    enabled: Boolean,
    intervalSec: Int,
    onEnabledChange: (Boolean) -> Unit,
    onIntervalChange: (Int) -> Unit,
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .height(AutoSpinPanelHeight),
        shape = RoundedCornerShape(22.dp),
        color = Color.White.copy(alpha = 0.06f),
        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.10f)),
    ) {
        Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .clip(RoundedCornerShape(14.dp))
                    .toggleable(
                        value = enabled,
                        role = Role.Switch,
                        onValueChange = onEnabledChange,
                    )
                    .padding(horizontal = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    imageVector = Icons.Rounded.Timer,
                    contentDescription = null,
                    tint = if (enabled) Gold else TextSecondary.copy(alpha = 0.85f),
                    modifier = Modifier.size(20.dp),
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = "Авто прокрутка",
                    color = TextPrimary,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold,
                )
                Spacer(Modifier.weight(1f))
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
                )
                Spacer(Modifier.weight(1f))
                IntervalStepButton(
                    icon = Icons.Rounded.Remove,
                    contentDescription = "Уменьшить интервал",
                    enabled = intervalSec > GameSettings.AUTO_SPIN_MIN_SEC,
                    onClick = { onIntervalChange(intervalSec - GameSettings.AUTO_SPIN_STEP_SEC) },
                )
                Text(
                    text = "$intervalSec с",
                    color = if (enabled) Gold else TextPrimary,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.widthIn(min = 58.dp),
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

@Composable
private fun IntervalStepButton(
    icon: ImageVector,
    contentDescription: String,
    enabled: Boolean,
    onClick: () -> Unit,
) {
    Surface(
        shape = CircleShape,
        color = Color.White.copy(alpha = if (enabled) 0.10f else 0.04f),
        modifier = Modifier
            .size(34.dp)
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
    Button(
        onClick = onClick,
        enabled = !spinning,
        modifier = Modifier
            .fillMaxWidth()
            .height(SpinButtonHeight),
        shape = RoundedCornerShape(22.dp),
        colors = ButtonDefaults.buttonColors(
            containerColor = Gold,
            contentColor = Color(0xFF241800),
            disabledContainerColor = Gold.copy(alpha = 0.35f),
            disabledContentColor = Color(0xFF241800).copy(alpha = 0.75f),
        ),
        elevation = ButtonDefaults.buttonElevation(
            defaultElevation = 8.dp,
            pressedElevation = 2.dp,
            disabledElevation = 0.dp,
        ),
    ) {
        if (spinning) {
            CircularProgressIndicator(
                modifier = Modifier.size(22.dp),
                color = Color(0xFF241800),
                strokeWidth = 2.5.dp,
            )
        } else {
            Icon(
                imageVector = Icons.Rounded.Refresh,
                contentDescription = null,
                modifier = Modifier.size(28.dp),
            )
        }
        Spacer(Modifier.width(12.dp))
        Text(
            text = if (spinning) "КРУТИМ…" else "КРУТИТЬ",
            fontSize = 22.sp,
            fontWeight = FontWeight.Black,
            letterSpacing = 1.5.sp,
        )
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
        shape = RoundedCornerShape(28.dp),
        title = {
            Text(
                text = "Настройки",
                fontWeight = FontWeight.Black,
                fontSize = 22.sp,
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                SettingRow(
                    icon = Icons.AutoMirrored.Rounded.VolumeUp,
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
                HorizontalDivider(color = Color.White.copy(alpha = 0.08f))
                SettingRow(
                    icon = Icons.Rounded.MusicNote,
                    title = "Звуки колеса",
                    subtitle = "Тики при прокрутке и звук финиша",
                    checked = soundsEnabled,
                    enabled = true,
                    onCheckedChange = onSoundsChange,
                )
                HorizontalDivider(color = Color.White.copy(alpha = 0.08f))
                SettingRow(
                    icon = Icons.Rounded.Vibration,
                    title = "Вибрация",
                    subtitle = "Отклик при нажатии и выпадении",
                    checked = vibrationEnabled,
                    enabled = true,
                    onCheckedChange = onVibrationChange,
                )
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text(
                    text = "Готово",
                    color = Gold,
                    fontWeight = FontWeight.Bold,
                    fontSize = 16.sp,
                )
            }
        },
    )
}

@Composable
private fun SettingRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    checked: Boolean,
    enabled: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .toggleable(
                value = checked,
                enabled = enabled,
                role = Role.Switch,
                onValueChange = onCheckedChange,
            )
            .padding(horizontal = 4.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(40.dp)
                .clip(CircleShape)
                .background(Color.White.copy(alpha = 0.08f)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (enabled) Gold else TextSecondary.copy(alpha = 0.5f),
                modifier = Modifier.size(22.dp),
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
