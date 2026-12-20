package com.example.game.ui

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.game.model.GameHudState
import com.example.game.model.GameSettings
import com.example.game.model.GraphicsQuality
import com.example.ui.theme.AbyssalBlack
import com.example.ui.theme.BoneSteelText
import com.example.ui.theme.EmergencyCrimson
import com.example.ui.theme.EmergencyCrimsonBright
import com.example.ui.theme.EmergencyCrimsonDark
import com.example.ui.theme.HazardAmber
import com.example.ui.theme.HazardAmberBright
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.MutedSteelText
import com.example.ui.theme.PhosphorGreen
import com.example.ui.theme.RussoOneFontFamily
import com.example.ui.theme.SafeOlive

@Composable
fun MainMenuScreen(
    bestTimeSeconds: Int?,
    onStartCutscene: () -> Unit,
    onStartDirect: () -> Unit,
    onOpenSettings: () -> Unit
) {
    val pulse by rememberInfiniteTransition(label = "titleGlow").animateFloat(
        initialValue = 0.85f,
        targetValue = 1.0f,
        animationSpec = infiniteRepeatable(tween(2400), RepeatMode.Reverse),
        label = "glow"
    )

    Box(modifier = Modifier.fillMaxSize()) {
        // Photorealistic generated Factory #13 corridor hero art
        Image(
            painter = painterResource(id = R.drawable.img_factory_menu_bg_1797800553574),
            contentDescription = stringResource(id = R.string.cd_menu_bg),
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize()
        )
        // Moody left-weighted cinema scrim matching original web menu aesthetic
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.horizontalGradient(
                        colorStops = arrayOf(
                            0.0f to AbyssalBlack.copy(alpha = 0.94f),
                            0.48f to AbyssalBlack.copy(alpha = 0.78f),
                            1.0f to AbyssalBlack.copy(alpha = 0.25f)
                        )
                    )
                )
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(horizontal = 32.dp, vertical = 20.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.Center
        ) {
            Text(
                text = stringResource(id = R.string.menu_eyebrow),
                style = MaterialTheme.typography.labelSmall,
                color = HazardAmber,
                letterSpacing = 2.6.sp
            )
            Spacer(Modifier.height(8.dp))
            Text(
                text = stringResource(id = R.string.game_title),
                fontFamily = RussoOneFontFamily,
                fontSize = 64.sp,
                lineHeight = 62.sp,
                letterSpacing = 6.sp,
                color = EmergencyCrimson.copy(alpha = pulse)
            )
            Text(
                text = stringResource(id = R.string.game_subtitle),
                fontFamily = RussoOneFontFamily,
                fontSize = 18.sp,
                letterSpacing = 6.sp,
                color = BoneSteelText
            )
            Spacer(Modifier.height(14.dp))
            Text(
                text = stringResource(id = R.string.menu_desc),
                style = MaterialTheme.typography.bodyMedium,
                color = MutedSteelText,
                modifier = Modifier.widthIn(max = 460.dp)
            )
            Spacer(Modifier.height(22.dp))
            Row(
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IndustrialButton(
                    text = stringResource(id = R.string.btn_start_shift),
                    primary = true,
                    tag = "start_shift_button",
                    onClick = onStartCutscene
                )
                IndustrialButton(
                    text = "БЕЗ КАТСЦЕНЫ",
                    primary = false,
                    tag = "skip_intro_start_button",
                    onClick = onStartDirect
                )
                IndustrialButton(
                    text = stringResource(id = R.string.btn_settings),
                    primary = false,
                    tag = "settings_button",
                    onClick = onOpenSettings
                )
            }
            Spacer(Modifier.height(16.dp))
            Row(
                horizontalArrangement = Arrangement.spacedBy(16.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "OPENGLES 2.0 • PBR-LITE • 3D АУДИО • ТР-13",
                    style = MaterialTheme.typography.labelSmall,
                    color = Color(0xFF6A747B)
                )
                if (bestTimeSeconds != null) {
                    Text(
                        text = "РЕКОРД: ${formatTime(bestTimeSeconds)}",
                        style = MaterialTheme.typography.labelSmall,
                        color = PhosphorGreen
                    )
                }
            }
        }
    }
}

@Composable
fun SettingsOverlay(
    settings: GameSettings,
    onChange: (GameSettings) -> Unit,
    onClose: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.78f))
            .clickable(enabled = true, onClick = {}),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 520.dp)
                .fillMaxWidth(0.9f)
                .background(Color(0xFF0B1015), RoundedCornerShape(4.dp))
                .border(1.dp, HazardAmber.copy(alpha = 0.5f), RoundedCornerShape(4.dp))
                .padding(22.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = "НАСТРОЙКИ ЗАВОДА №13",
                fontFamily = RussoOneFontFamily,
                fontSize = 18.sp,
                letterSpacing = 2.sp,
                color = HazardAmberBright
            )

            Text("КАЧЕСТВО ГРАФИКИ", style = MaterialTheme.typography.labelSmall, color = MutedSteelText)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                GraphicsQuality.entries.forEach { q ->
                    val selected = settings.quality == q
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .background(
                                if (selected) EmergencyCrimsonDark else Color(0xFF141B22),
                                RoundedCornerShape(3.dp)
                            )
                            .border(
                                1.dp,
                                if (selected) HazardAmberBright else Color(0xFF333E47),
                                RoundedCornerShape(3.dp)
                            )
                            .clickable { onChange(settings.copy(quality = q)) }
                            .padding(vertical = 10.dp, horizontal = 6.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = when (q) {
                                GraphicsQuality.HIGH -> "ВЫСОКОЕ"
                                GraphicsQuality.MEDIUM -> "СРЕДНЕЕ"
                                GraphicsQuality.LOW -> "НИЗКОЕ"
                            },
                            fontFamily = JetBrainsMonoFontFamily,
                            fontSize = 10.sp,
                            color = if (selected) BoneSteelText else MutedSteelText
                        )
                    }
                }
            }

            SettingSlider("ЯРКОСТЬ", settings.exposure, 0.85f..1.85f) {
                onChange(settings.copy(exposure = it))
            }
            SettingSlider("ГРОМКОСТЬ", settings.volume, 0f..1f) {
                onChange(settings.copy(volume = it))
            }
            SettingSlider("ЧУВСТВИТЕЛЬНОСТЬ ОБЗОРА", settings.lookSensitivity, 0.5f..2.0f) {
                onChange(settings.copy(lookSensitivity = it))
            }
            SettingToggle("ДЕТЕКТОР ДВИЖЕНИЯ (ТР-13)", settings.showTracker) {
                onChange(settings.copy(showTracker = it))
            }
            SettingToggle("СУБТИТРЫ", settings.showSubtitles) {
                onChange(settings.copy(showSubtitles = it))
            }
            Spacer(Modifier.height(6.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                IndustrialButton(
                    text = stringResource(id = R.string.btn_close),
                    primary = true,
                    tag = "close_settings_button",
                    onClick = onClose
                )
            }
        }
    }
}

@Composable
fun PauseOverlay(
    onResume: () -> Unit,
    onSettings: () -> Unit,
    onRestart: () -> Unit,
    onMenu: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.72f)),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .width(340.dp)
                .background(Color(0xFF0A0F14), RoundedCornerShape(4.dp))
                .border(1.dp, HazardAmber.copy(alpha = 0.5f), RoundedCornerShape(4.dp))
                .padding(24.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = "ПАУЗА",
                fontFamily = RussoOneFontFamily,
                fontSize = 30.sp,
                letterSpacing = 5.sp,
                color = HazardAmberBright
            )
            Spacer(Modifier.height(6.dp))
            IndustrialButton("ПРОДОЛЖИТЬ", true, "resume_button", Modifier.fillMaxWidth(), onResume)
            IndustrialButton("НАСТРОЙКИ", false, "pause_settings_button", Modifier.fillMaxWidth(), onSettings)
            IndustrialButton("ЗАНОВО", false, "restart_pause_button", Modifier.fillMaxWidth(), onRestart)
            IndustrialButton("В МЕНЮ", false, "menu_pause_button", Modifier.fillMaxWidth(), onMenu)
        }
    }
}

@Composable
fun EndScreenOverlay(
    escaped: Boolean,
    state: GameHudState,
    onRestart: () -> Unit,
    onMenu: () -> Unit
) {
    val bg = if (escaped) {
        Brush.radialGradient(listOf(Color(0xFF142A1B).copy(alpha = 0.90f), AbyssalBlack.copy(alpha = 0.96f)))
    } else {
        Brush.radialGradient(listOf(Color(0xFF450706).copy(alpha = 0.88f), Color(0xFF060000).copy(alpha = 0.97f)))
    }
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(bg),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 520.dp)
                .padding(28.dp),
            horizontalAlignment = Alignment.Start
        ) {
            Text(
                text = stringResource(id = if (escaped) R.string.win_eyebrow else R.string.death_eyebrow),
                style = MaterialTheme.typography.labelSmall,
                color = if (escaped) SafeOlive else HazardAmber
            )
            Spacer(Modifier.height(8.dp))
            Text(
                text = stringResource(id = if (escaped) R.string.win_title else R.string.death_title),
                fontFamily = RussoOneFontFamily,
                fontSize = 56.sp,
                letterSpacing = 5.sp,
                color = if (escaped) SafeOlive else EmergencyCrimsonBright
            )
            Text(
                text = stringResource(id = if (escaped) R.string.win_subtitle else R.string.death_subtitle),
                fontFamily = RussoOneFontFamily,
                fontSize = 18.sp,
                letterSpacing = 4.sp,
                color = BoneSteelText
            )
            Spacer(Modifier.height(10.dp))
            Text(
                text = stringResource(id = if (escaped) R.string.win_desc else R.string.death_desc),
                style = MaterialTheme.typography.bodyMedium,
                color = MutedSteelText
            )
            Spacer(Modifier.height(14.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Color.Black.copy(alpha = 0.45f))
                    .border(1.dp, HazardAmber.copy(alpha = 0.35f))
                    .padding(14.dp),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                StatChip("ВРЕМЯ", formatTime(state.elapsedSeconds))
                StatChip("ПРЕДОХР.", "${state.fusesCollected}/${state.fusesTotal}")
                StatChip("ШКАФОВ", "${state.timesHided}")
                StatChip("КРИКОВ", "${state.shoutsUsed}")
            }
            Spacer(Modifier.height(18.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                IndustrialButton(
                    text = stringResource(id = if (escaped) R.string.btn_new_shift else R.string.btn_restart),
                    primary = true,
                    tag = "restart_end_button",
                    onClick = onRestart
                )
                IndustrialButton(
                    text = stringResource(id = R.string.btn_main_menu),
                    primary = false,
                    tag = "menu_end_button",
                    onClick = onMenu
                )
            }
        }
    }
}

@Composable
private fun StatChip(label: String, value: String) {
    Column {
        Text(label, style = MaterialTheme.typography.labelSmall, color = MutedSteelText)
        Text(value, fontFamily = JetBrainsMonoFontFamily, fontWeight = FontWeight.Bold, fontSize = 15.sp, color = HazardAmberBright)
    }
}

@Composable
private fun SettingSlider(label: String, value: Float, range: ClosedFloatingPointRange<Float>, onValue: (Float) -> Unit) {
    Column {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(label, style = MaterialTheme.typography.labelSmall, color = BoneSteelText)
            Text("%.2f".format(value), style = MaterialTheme.typography.labelSmall, color = HazardAmberBright)
        }
        Slider(
            value = value,
            onValueChange = onValue,
            valueRange = range,
            colors = SliderDefaults.colors(thumbColor = HazardAmberBright, activeTrackColor = HazardAmber)
        )
    }
}

@Composable
private fun SettingToggle(label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, style = MaterialTheme.typography.labelSmall, color = BoneSteelText)
        Switch(
            checked = checked,
            onCheckedChange = onChange,
            colors = SwitchDefaults.colors(checkedThumbColor = AbyssalBlack, checkedTrackColor = PhosphorGreen)
        )
    }
}

@Composable
fun IndustrialButton(
    text: String,
    primary: Boolean,
    tag: String,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Row(
        modifier = modifier
            .testTag(tag)
            .background(
                if (primary) EmergencyCrimsonDark.copy(alpha = 0.92f) else Color(0xFF141A20).copy(alpha = 0.9f),
                RoundedCornerShape(2.dp)
            )
            .border(
                1.dp,
                if (primary) EmergencyCrimsonBright else HazardAmber.copy(alpha = 0.55f),
                RoundedCornerShape(2.dp)
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 20.dp, vertical = 13.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center
    ) {
        Text(
            text = text,
            fontFamily = RussoOneFontFamily,
            fontSize = 13.sp,
            letterSpacing = 2.sp,
            color = BoneSteelText
        )
    }
}

private fun formatTime(sec: Int): String {
    val m = sec / 60
    val s = sec % 60
    return "%02d:%02d".format(m, s)
}
