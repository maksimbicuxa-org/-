package com.example.game.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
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
import androidx.compose.material.icons.automirrored.filled.DirectionsRun
import androidx.compose.material.icons.filled.Campaign
import androidx.compose.material.icons.filled.FlashlightOff
import androidx.compose.material.icons.filled.FlashlightOn
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.Radar
import androidx.compose.material.icons.filled.TouchApp
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.game.model.DenisState
import com.example.game.model.GameHudState
import com.example.game.model.GamePhase
import com.example.ui.theme.AbyssalBlack
import com.example.ui.theme.BoneSteelText
import com.example.ui.theme.EmergencyCrimsonBright
import com.example.ui.theme.HazardAmber
import com.example.ui.theme.HazardAmberBright
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.MutedSteelText
import com.example.ui.theme.PhosphorGreen
import com.example.ui.theme.PhosphorGreenBg
import com.example.ui.theme.PhosphorGreenDim
import com.example.ui.theme.RussoOneFontFamily
import com.example.ui.theme.SafeOlive
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin

@Composable
fun AtmosphericOverlay(dangerLevel: Float, flashAlpha: Float, lockerSlitAlpha: Float) {
    // Radial vignette + danger crimson pulse
    Canvas(modifier = Modifier.fillMaxSize()) {
        val center = Offset(size.width / 2f, size.height / 2f)
        val outer = hypot(size.width, size.height) * 0.56f
        drawRect(
            brush = Brush.radialGradient(
                colors = listOf(Color.Transparent, Color.Black.copy(alpha = 0.45f)),
                center = center,
                radius = outer
            )
        )
        if (dangerLevel > 0.02f) {
            drawRect(
                brush = Brush.radialGradient(
                    colors = listOf(
                        Color.Transparent,
                        Color(0xFFA8120C).copy(alpha = (dangerLevel * 0.62f).coerceIn(0f, 0.72f))
                    ),
                    center = center,
                    radius = outer * 0.85f
                )
            )
        }
        // Locker steel louver vent slits (classic Alien: Isolation hiding effect!)
        if (lockerSlitAlpha > 0.02f) {
            val a = lockerSlitAlpha.coerceIn(0f, 0.96f)
            // Side dark door frames
            drawRect(Color.Black.copy(alpha = a), Offset.Zero, Size(size.width * 0.16f, size.height))
            drawRect(Color.Black.copy(alpha = a), Offset(size.width * 0.84f, 0f), Size(size.width * 0.16f, size.height))
            // Horizontal louver slats
            val bandH = size.height / 7.5f
            for (i in 0..7) {
                val y = i * bandH
                drawRect(
                    Color(0xFF07090B).copy(alpha = a),
                    Offset(0f, y),
                    Size(size.width, bandH * 0.56f)
                )
                drawLine(
                    Color(0xFF283236).copy(alpha = a * 0.65f),
                    Offset(0f, y + bandH * 0.56f),
                    Offset(size.width, y + bandH * 0.56f),
                    strokeWidth = 3f
                )
            }
        }
        // Subtle flashbang / fuse power surge overlay
        if (flashAlpha > 0.01f) {
            drawRect(Color(0xFFE6F1FF).copy(alpha = flashAlpha.coerceIn(0f, 0.92f)))
        }
    }
}

@Composable
fun CutsceneOverlay(
    state: GameHudState,
    onSkip: () -> Unit
) {
    Box(modifier = Modifier.fillMaxSize()) {
        // Cinema letterbox bars
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight(0.12f)
                .background(Color.Black)
                .align(Alignment.TopCenter)
        )
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight(0.13f)
                .background(Color.Black)
                .align(Alignment.BottomCenter)
        )

        // Top timeline bar + Skip button
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.TopCenter)
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(horizontal = 20.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(8.dp)
                        .clip(CircleShape)
                        .background(EmergencyCrimsonBright)
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = "АРХИВ КАМЕРЫ • ЗАВОД №13",
                    style = MaterialTheme.typography.labelMedium,
                    color = HazardAmberBright
                )
            }
            Box(
                modifier = Modifier
                    .testTag("skip_cutscene_button")
                    .border(1.dp, HazardAmber.copy(alpha = 0.65f), RoundedCornerShape(2.dp))
                    .background(Color.Black.copy(alpha = 0.72f))
                    .clickable(onClick = onSkip)
                    .padding(horizontal = 18.dp, vertical = 12.dp)
            ) {
                Text(
                    text = "ПРОПУСТИТЬ ▸",
                    style = MaterialTheme.typography.labelMedium,
                    color = BoneSteelText
                )
            }
        }

        // Subtitle & subtle progress strip in lower letterbox
        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(horizontal = 32.dp, vertical = 14.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            AnimatedVisibility(visible = !state.subtitle.isNullOrBlank(), enter = fadeIn(), exit = fadeOut()) {
                Text(
                    text = state.subtitle.orEmpty(),
                    style = MaterialTheme.typography.titleMedium.copy(fontSize = 16.sp),
                    color = BoneSteelText,
                    textAlign = TextAlign.Center
                )
            }
            Spacer(Modifier.height(10.dp))
            Box(
                modifier = Modifier
                    .fillMaxWidth(0.5f)
                    .height(2.dp)
                    .background(Color.White.copy(alpha = 0.16f))
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(state.cutsceneProgress.coerceIn(0f, 1f))
                        .fillMaxHeight()
                        .background(HazardAmber)
                )
            }
        }
    }
}

@Composable
fun GameplayHud(
    state: GameHudState,
    onMoveChange: (forward: Float, strafe: Float) -> Unit,
    onLookDelta: (dx: Float, dy: Float) -> Unit,
    onSprintChange: (Boolean) -> Unit,
    onToggleCrouch: () -> Unit,
    onToggleFlashlight: () -> Unit,
    onToggleTracker: () -> Unit,
    onInteract: () -> Unit,
    onShout: () -> Unit,
    onPause: () -> Unit
) {
    Box(modifier = Modifier.fillMaxSize()) {
        // Right-half drag-to-look touch surface (behind HUD buttons)
        Box(
            modifier = Modifier
                .fillMaxWidth(0.58f)
                .fillMaxHeight()
                .align(Alignment.CenterEnd)
                .pointerInput(Unit) {
                    detectDragGestures { change, dragAmount ->
                        change.consume()
                        onLookDelta(dragAmount.x, dragAmount.y)
                    }
                }
        )

        // Subtle center reticle
        Box(
            modifier = Modifier
                .align(Alignment.Center)
                .size(if (state.canInteract) 10.dp else 4.dp)
                .clip(CircleShape)
                .background(if (state.canInteract) HazardAmberBright else Color.White.copy(alpha = 0.8f))
                .border(
                    width = if (state.canInteract) 1.5.dp else 0.dp,
                    color = if (state.canInteract) AbyssalBlack else Color.Transparent,
                    shape = CircleShape
                )
        )

        // Top HUD row: Objective | Compass | Tracker toggle + Pause
        Box(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(horizontal = 16.dp, vertical = 10.dp)
        ) {
            // Objective panel (top-left)
            Column(
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .background(
                        Brush.horizontalGradient(
                            listOf(Color.Black.copy(alpha = 0.72f), Color.Transparent)
                        )
                    )
                    .border(
                        width = 0.dp,
                        color = Color.Transparent
                    )
                    .padding(start = 10.dp, top = 6.dp, end = 20.dp, bottom = 6.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(modifier = Modifier.width(3.dp).height(34.dp).background(if (state.powerRestored) SafeOlive else HazardAmber))
                    Spacer(Modifier.width(10.dp))
                    Column {
                        Text(
                            text = "ЗАДАЧА • ${if (state.powerRestored) "ВЫХОД" else "${state.fusesCollected}/${state.fusesTotal}"}",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (state.powerRestored) SafeOlive else HazardAmberBright
                        )
                        Text(
                            text = state.objectiveTitle,
                            style = MaterialTheme.typography.titleMedium.copy(fontSize = 13.sp),
                            color = BoneSteelText
                        )
                        Text(
                            text = state.objectiveHint,
                            style = MaterialTheme.typography.labelSmall,
                            color = MutedSteelText
                        )
                    }
                }
            }

            // Compass strip (top-center)
            Row(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .background(Color.Black.copy(alpha = 0.6f), RoundedCornerShape(2.dp))
                    .border(1.dp, HazardAmber.copy(alpha = 0.35f), RoundedCornerShape(2.dp))
                    .padding(horizontal = 14.dp, vertical = 5.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = state.compassDir,
                    fontFamily = JetBrainsMonoFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 12.sp,
                    color = HazardAmberBright
                )
                Text(
                    text = "${state.currentZone}",
                    style = MaterialTheme.typography.labelSmall,
                    color = BoneSteelText
                )
                Text(
                    text = state.clockText,
                    style = MaterialTheme.typography.labelSmall,
                    color = HazardAmber
                )
                if (state.denisState == DenisState.HUNT) {
                    Text(
                        text = "● ОПАСНОСТЬ",
                        style = MaterialTheme.typography.labelSmall,
                        color = EmergencyCrimsonBright
                    )
                }
            }

            // Top-right: Alien: Isolation Motion Tracker CRT widget + Pause/Tracker toggles
            Column(
                modifier = Modifier.align(Alignment.TopEnd),
                horizontalAlignment = Alignment.End
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    IconButton(
                        onClick = onToggleTracker,
                        modifier = Modifier
                            .testTag("tracker_toggle_button")
                            .background(Color.Black.copy(alpha = 0.62f), RoundedCornerShape(4.dp))
                    ) {
                        Icon(
                            imageVector = Icons.Default.Radar,
                            contentDescription = "Детектор движения",
                            tint = if (state.trackerOpen) PhosphorGreen else MutedSteelText,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                    IconButton(
                        onClick = onPause,
                        modifier = Modifier
                            .testTag("pause_button")
                            .background(Color.Black.copy(alpha = 0.62f), RoundedCornerShape(4.dp))
                    ) {
                        Icon(
                            imageVector = Icons.Default.Pause,
                            contentDescription = "Пауза",
                            tint = BoneSteelText,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }
                Spacer(Modifier.height(6.dp))
                AnimatedVisibility(visible = state.trackerOpen, enter = fadeIn(), exit = fadeOut()) {
                    MotionTrackerRadar(state = state)
                }
            }

            // Zone banner announcement
            AnimatedVisibility(
                visible = !state.zoneBannerText.isNullOrBlank(),
                enter = fadeIn(),
                exit = fadeOut(),
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = 48.dp)
            ) {
                Text(
                    text = state.zoneBannerText.orEmpty(),
                    fontFamily = RussoOneFontFamily,
                    fontSize = 14.sp,
                    letterSpacing = 3.sp,
                    color = BoneSteelText,
                    modifier = Modifier
                        .background(Color.Black.copy(alpha = 0.55f))
                        .border(1.dp, HazardAmber.copy(alpha = 0.35f))
                        .padding(horizontal = 18.dp, vertical = 5.dp)
                )
            }

            // Subtitle bar
            AnimatedVisibility(
                visible = !state.subtitle.isNullOrBlank(),
                enter = fadeIn(),
                exit = fadeOut(),
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 104.dp)
            ) {
                Text(
                    text = state.subtitle.orEmpty(),
                    style = MaterialTheme.typography.titleMedium.copy(fontSize = 14.sp),
                    color = BoneSteelText,
                    textAlign = TextAlign.Center,
                    modifier = Modifier
                        .background(Color.Black.copy(alpha = 0.62f), RoundedCornerShape(3.dp))
                        .padding(horizontal = 14.dp, vertical = 6.dp)
                )
            }

            // Bottom-left: Stamina/Battery mini bars + Virtual Joystick
            Column(
                modifier = Modifier.align(Alignment.BottomStart),
                horizontalAlignment = Alignment.Start
            ) {
                StatusBars(state = state)
                Spacer(Modifier.height(10.dp))
                VirtualJoystick(onMoveChange = onMoveChange)
            }

            // Interact floating prompt button (center-bottom above action bar)
            AnimatedVisibility(
                visible = state.canInteract,
                enter = fadeIn(),
                exit = fadeOut(),
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 30.dp)
            ) {
                Row(
                    modifier = Modifier
                        .testTag("interact_button")
                        .background(Color(0xFF2B2012).copy(alpha = 0.92f), RoundedCornerShape(3.dp))
                        .border(1.dp, HazardAmberBright, RoundedCornerShape(3.dp))
                        .clickable(onClick = onInteract)
                        .padding(horizontal = 18.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.TouchApp,
                        contentDescription = "Действие",
                        tint = HazardAmberBright,
                        modifier = Modifier.size(20.dp)
                    )
                    Text(
                        text = state.interactionPrompt.orEmpty().uppercase(),
                        fontFamily = JetBrainsMonoFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 11.sp,
                        letterSpacing = 1.sp,
                        color = BoneSteelText
                    )
                }
            }

            // Bottom-right: Tactile Action Buttons (Flashlight, Crouch, Sprint, Shout)
            Column(
                modifier = Modifier.align(Alignment.BottomEnd),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                horizontalAlignment = Alignment.End
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    HudActionButton(
                        icon = Icons.Default.Campaign,
                        label = if (state.shoutCooldown > 0.1f) "${state.shoutCooldown.toInt()}с" else "КРИК",
                        active = state.shoutCooldown <= 0.1f,
                        accentColor = EmergencyCrimsonBright,
                        tag = "shout_button",
                        onClick = onShout
                    )
                    HudActionButton(
                        icon = if (state.flashlightOn) Icons.Default.FlashlightOn else Icons.Default.FlashlightOff,
                        label = "СВЕТ",
                        active = state.flashlightOn,
                        accentColor = HazardAmberBright,
                        tag = "flashlight_button",
                        onClick = onToggleFlashlight
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    HudActionButton(
                        icon = Icons.Default.KeyboardArrowDown,
                        label = if (state.crouching) "ПРИСЕЛ" else "ТИХО",
                        active = state.crouching,
                        accentColor = PhosphorGreen,
                        tag = "crouch_button",
                        onClick = onToggleCrouch
                    )
                    HudActionButton(
                        icon = Icons.AutoMirrored.Filled.DirectionsRun,
                        label = "БЕГ",
                        active = state.sprinting,
                        accentColor = HazardAmberBright,
                        tag = "sprint_button",
                        onClick = { onSprintChange(!state.sprinting) }
                    )
                }
            }
        }
    }
}

@Composable
private fun StatusBars(state: GameHudState) {
    Column(
        modifier = Modifier
            .width(156.dp)
            .background(Color.Black.copy(alpha = 0.56f), RoundedCornerShape(3.dp))
            .border(1.dp, HazardAmber.copy(alpha = 0.25f), RoundedCornerShape(3.dp))
            .padding(horizontal = 8.dp, vertical = 6.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        MiniBar("СИЛЫ", state.stamina, if (state.stamina < 0.25f) EmergencyCrimsonBright else BoneSteelText)
        MiniBar("СВЕТ", state.battery, if (state.battery < 0.25f) EmergencyCrimsonBright else HazardAmberBright)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = when {
                    state.hiding -> "В ШКАФУ"
                    state.crouching -> "СКРЫТНО"
                    state.sprinting -> "БЕГ"
                    else -> "СТОЯ"
                },
                style = MaterialTheme.typography.labelSmall,
                color = if (state.hiding) PhosphorGreen else MutedSteelText
            )
            Text(
                text = if (state.noiseLevel > 0.65f) "ШУМ!" else "",
                style = MaterialTheme.typography.labelSmall,
                color = EmergencyCrimsonBright
            )
        }
    }
}

@Composable
private fun MiniBar(label: String, value: Float, color: Color) {
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
        Text(
            text = label,
            fontFamily = JetBrainsMonoFontFamily,
            fontSize = 8.sp,
            color = MutedSteelText,
            modifier = Modifier.width(34.dp)
        )
        Box(
            modifier = Modifier
                .weight(1f)
                .height(4.dp)
                .background(Color.White.copy(alpha = 0.16f))
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(value.coerceIn(0f, 1f))
                    .fillMaxHeight()
                    .background(color)
            )
        }
    }
}

@Composable
private fun MotionTrackerRadar(state: GameHudState) {
    Column(
        modifier = Modifier
            .width(114.dp)
            .background(PhosphorGreenBg.copy(alpha = 0.88f), RoundedCornerShape(4.dp))
            .border(1.5.dp, PhosphorGreen.copy(alpha = 0.55f), RoundedCornerShape(4.dp))
            .padding(5.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Canvas(modifier = Modifier.size(98.dp)) {
            val w = size.width
            val h = size.height
            val cx = w / 2f
            val cy = h / 2f
            val r = minOf(w, h) * 0.48f

            // Subtle CRT scanlines
            for (y in 0 until h.toInt() step 5) {
                drawLine(Color.Black.copy(alpha = 0.25f), Offset(0f, y.toFloat()), Offset(w, y.toFloat()), 1f)
            }
            // Radar rings & crosshair
            drawCircle(PhosphorGreenDim, r, Offset(cx, cy), style = Stroke(1.2f))
            drawCircle(PhosphorGreenDim, r * 0.66f, Offset(cx, cy), style = Stroke(1f))
            drawCircle(PhosphorGreenDim, r * 0.33f, Offset(cx, cy), style = Stroke(1f))
            drawLine(PhosphorGreenDim, Offset(cx, cy - r), Offset(cx, cy + r), 1f)
            drawLine(PhosphorGreenDim, Offset(cx - r, cy), Offset(cx + r, cy), 1f)

            // Sweeping beam line
            val sweepRad = (state.trackerSweepDeg - 90f) * (PI / 180.0)
            drawLine(
                color = PhosphorGreen.copy(alpha = 0.72f),
                start = Offset(cx, cy),
                end = Offset(cx + cos(sweepRad).toFloat() * r, cy + sin(sweepRad).toFloat() * r),
                strokeWidth = 2f,
                cap = StrokeCap.Round
            )

            // Player center marker (pointing up)
            val pPath = Path().apply {
                moveTo(cx, cy - 5f)
                lineTo(cx - 4f, cy + 4f)
                lineTo(cx + 4f, cy + 4f)
                close()
            }
            drawPath(pPath, color = PhosphorGreen)

            // Objective directional chevron on outer ring
            val objRad = (state.targetAngleDeg - 90f) * (PI / 180.0)
            drawCircle(
                color = if (state.powerRestored) SafeOlive else HazardAmberBright,
                radius = 4f,
                center = Offset(cx + cos(objRad).toFloat() * (r - 2f), cy + sin(objRad).toFloat() * (r - 2f))
            )

            // Denis pulsing radar blip!
            val blip = state.trackerBlip
            if (blip != null && blip.intensity > 0.04f) {
                val bx = cx + blip.relX * r * 0.92f
                val by = cy - blip.relZ * r * 0.92f
                drawCircle(
                    color = PhosphorGreen.copy(alpha = blip.intensity * 0.38f),
                    radius = 12f * (1.2f - blip.intensity * 0.4f),
                    center = Offset(bx, by)
                )
                drawCircle(
                    color = Color(0xFFB6FFD0).copy(alpha = blip.intensity),
                    radius = 4.5f,
                    center = Offset(bx, by)
                )
            }
            // Frame corner bezel
            drawRoundRect(
                color = PhosphorGreen.copy(alpha = 0.2f),
                topLeft = Offset.Zero,
                size = size,
                cornerRadius = CornerRadius(4f, 4f),
                style = Stroke(1f)
            )
        }
        Spacer(Modifier.height(2.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = "ТР-13",
                fontFamily = JetBrainsMonoFontFamily,
                fontSize = 8.sp,
                color = PhosphorGreen
            )
            Text(
                text = if (state.denisDistance < 34f) "${state.denisDistance.toInt()}м" else "—",
                fontFamily = JetBrainsMonoFontFamily,
                fontSize = 8.sp,
                color = if (state.denisDistance < 12f) EmergencyCrimsonBright else PhosphorGreen
            )
        }
    }
}

@Composable
private fun VirtualJoystick(onMoveChange: (forward: Float, strafe: Float) -> Unit) {
    var knobOffset by remember { mutableStateOf(Offset.Zero) }
    val maxRadiusPx = 88f

    Box(
        modifier = Modifier
            .size(116.dp)
            .clip(CircleShape)
            .background(Color.Black.copy(alpha = 0.38f))
            .border(1.5.dp, HazardAmber.copy(alpha = 0.42f), CircleShape)
            .pointerInput(Unit) {
                detectDragGestures(
                    onDragEnd = {
                        knobOffset = Offset.Zero
                        onMoveChange(0f, 0f)
                    },
                    onDragCancel = {
                        knobOffset = Offset.Zero
                        onMoveChange(0f, 0f)
                    },
                    onDrag = { change, dragAmount ->
                        change.consume()
                        val next = knobOffset + dragAmount
                        val d = hypot(next.x, next.y)
                        val clamped = if (d > maxRadiusPx) {
                            Offset(next.x / d * maxRadiusPx, next.y / d * maxRadiusPx)
                        } else next
                        knobOffset = clamped
                        onMoveChange(-clamped.y / maxRadiusPx, clamped.x / maxRadiusPx)
                    }
                )
            },
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val c = Offset(size.width / 2f, size.height / 2f)
            drawCircle(Color.White.copy(alpha = 0.14f), 6.dp.toPx(), c)
            val knob = c + knobOffset * 0.55f
            drawCircle(HazardAmber.copy(alpha = 0.32f), 24.dp.toPx(), knob)
            drawCircle(HazardAmberBright.copy(alpha = 0.85f), 24.dp.toPx(), knob, style = Stroke(2f))
        }
    }
}

@Composable
private fun HudActionButton(
    icon: ImageVector,
    label: String,
    active: Boolean,
    accentColor: Color,
    tag: String,
    onClick: () -> Unit
) {
    Column(
        modifier = Modifier
            .testTag(tag)
            .size(58.dp)
            .clip(RoundedCornerShape(4.dp))
            .background(
                if (active) accentColor.copy(alpha = 0.24f) else Color.Black.copy(alpha = 0.58f)
            )
            .border(
                width = 1.dp,
                color = if (active) accentColor else Color.White.copy(alpha = 0.24f),
                shape = RoundedCornerShape(4.dp)
            )
            .clickable(onClick = onClick),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = if (active) accentColor else BoneSteelText,
            modifier = Modifier.size(21.dp)
        )
        Spacer(Modifier.height(2.dp))
        Text(
            text = label,
            fontFamily = JetBrainsMonoFontFamily,
            fontSize = 8.sp,
            color = if (active) accentColor else MutedSteelText
        )
    }
}
