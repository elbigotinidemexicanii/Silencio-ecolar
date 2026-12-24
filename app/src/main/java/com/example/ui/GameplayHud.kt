package com.example.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.DirectionsRun
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.FlashlightOff
import androidx.compose.material.icons.filled.FlashlightOn
import androidx.compose.material.icons.filled.Handyman
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MicOff
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PhoneAndroid
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material.icons.filled.WbSunny
import androidx.compose.material.icons.filled.WbTwilight
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.DayPhase
import com.example.data.GameHudState
import com.example.data.SpeakerRole
import com.example.ui.theme.AmberKey
import com.example.ui.theme.BoneText
import com.example.ui.theme.BorderGlass
import com.example.ui.theme.CctvGreen
import com.example.ui.theme.CrimsonBright
import com.example.ui.theme.CrimsonRibbon
import com.example.ui.theme.FogText
import com.example.ui.theme.SlateHall
import com.example.ui.theme.TealFlashlight
import com.example.ui.theme.TileElevated
import com.example.ui.theme.VoidNight
import com.example.ui.theme.WarningYellow
import kotlin.math.hypot

@Composable
fun GameplayHudOverlay(
    hud: GameHudState,
    lookSensitivity: Float,
    invertY: Boolean,
    micEnabledInSettings: Boolean,
    onMoveJoystick: (forward: Float, right: Float) -> Unit,
    onLookDrag: (dx: Float, dy: Float) -> Unit,
    onSprintChanged: (Boolean) -> Unit,
    onToggleCrouch: () -> Unit,
    onToggleFlashlight: () -> Unit,
    onInteract: () -> Unit,
    onTogglePhone: () -> Unit,
    onRequestMicPermission: () -> Unit,
    onTogglePause: () -> Unit,
    onOpenSettingsFromPause: () -> Unit,
    onExitToMenu: () -> Unit
) {
    val phaseIcon = when (hud.dayPhase) {
        DayPhase.DAY -> Icons.Default.WbSunny
        DayPhase.AFTERNOON -> Icons.Default.WbTwilight
        DayPhase.DUSK -> Icons.Default.WbTwilight
        DayPhase.NIGHT -> Icons.Default.DarkMode
    }
    val phaseTint = when (hud.dayPhase) {
        DayPhase.DAY -> AmberKey
        DayPhase.AFTERNOON -> WarningYellow
        DayPhase.DUSK -> CrimsonRibbon
        DayPhase.NIGHT -> TealFlashlight
    }

    Box(modifier = Modifier.fillMaxSize()) {
        // Right-half invisible touch-look surface (only when phone/pause closed)
        if (!hud.isPhoneOpen && !hud.isPaused) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(start = 180.dp, bottom = 110.dp)
                    .pointerInput(lookSensitivity, invertY) {
                        detectDragGestures { change, dragAmount ->
                            change.consume()
                            val sens = 0.14f + lookSensitivity * 0.28f
                            val dp = if (invertY) dragAmount.y * sens else -dragAmount.y * sens
                            onLookDrag(dragAmount.x * sens, dp)
                        }
                    }
            )
        }

        // Crosshair dot
        if (!hud.isPhoneOpen && !hud.isPaused) {
            Box(
                modifier = Modifier
                    .align(Alignment.Center)
                    .size(5.dp)
                    .clip(CircleShape)
                    .background(BoneText.copy(alpha = 0.65f))
            )
        }

        // Subtle danger vignette when Carrie is close
        if (hud.carrieDistance < 9.5f && !hud.isPaused) {
            val alpha = ((9.5f - hud.carrieDistance) / 9.5f * 0.34f).coerceIn(0f, 0.36f)
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(CrimsonRibbon.copy(alpha = alpha))
            )
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            // === TOP BAR: Date/Time/DayPhase | Objective | Mic Meter & Pause ===
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Surface(
                        color = VoidNight.copy(alpha = 0.78f),
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, BorderGlass)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(phaseIcon, contentDescription = hud.dayPhase.label, tint = phaseTint, modifier = Modifier.size(16.dp))
                            Text(
                                "${hud.dateLabel} · ${hud.timeLabel} · ${hud.dayPhase.label}",
                                style = MaterialTheme.typography.labelSmall,
                                color = BoneText
                            )
                        }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                        Surface(
                            color = SlateHall.copy(alpha = 0.78f),
                            shape = RoundedCornerShape(8.dp),
                            border = BorderStroke(1.dp, BorderGlass)
                        ) {
                            Text(
                                hud.currentZone.label + if (hud.isHidingInStall) " · ESCONDIDA" else "",
                                style = MaterialTheme.typography.labelSmall,
                                color = TealFlashlight,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                            )
                        }
                        if (hud.hasMasterKey) {
                            Surface(color = AmberKey, shape = RoundedCornerShape(8.dp)) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Icon(Icons.Default.Key, contentDescription = "Llave obtenida", tint = VoidNight, modifier = Modifier.size(14.dp))
                                    Text("LLAVE PRINCIPAL", style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold), color = VoidNight)
                                }
                            }
                        }
                    }
                }

                // Right cluster: Live Microphone Loudness Meter + Pause
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Surface(
                        color = if (hud.micDanger) CrimsonBright.copy(alpha = 0.85f) else VoidNight.copy(alpha = 0.78f),
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, if (hud.micDanger) BoneText else BorderGlass),
                        modifier = Modifier
                            .height(48.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .clickable(enabled = !hud.micPermissionGranted && micEnabledInSettings) {
                                onRequestMicPermission()
                            }
                            .testTag("mic_meter_badge")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                if (hud.micPermissionGranted && micEnabledInSettings) Icons.Default.Mic else Icons.Default.MicOff,
                                contentDescription = "Micrófono",
                                tint = when {
                                    hud.micDanger -> BoneText
                                    hud.micPermissionGranted && micEnabledInSettings -> CctvGreen
                                    else -> FogText
                                },
                                modifier = Modifier.size(18.dp)
                            )
                            if (hud.micPermissionGranted && micEnabledInSettings) {
                                MicWaveBars(level = hud.micLevel, danger = hud.micDanger)
                            } else {
                                Text(
                                    if (!micEnabledInSettings) "MIC OFF" else "ACTIVAR MIC",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = AmberKey
                                )
                            }
                        }
                    }

                    Surface(
                        color = VoidNight.copy(alpha = 0.78f),
                        shape = CircleShape,
                        border = BorderStroke(1.dp, BorderGlass)
                    ) {
                        IconButton(onClick = onTogglePause, modifier = Modifier.testTag("hud_pause_button")) {
                            Icon(Icons.Default.Pause, contentDescription = "Pausa", tint = BoneText)
                        }
                    }
                }
            }

            // === MIDDLE: Alert banners / Interact prompt / Subtitles ===
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                if (hud.alertBanner != null) {
                    Surface(
                        color = VoidNight.copy(alpha = 0.88f),
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, AmberKey)
                    ) {
                        Text(
                            hud.alertBanner,
                            style = MaterialTheme.typography.labelLarge,
                            color = AmberKey,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)
                        )
                    }
                }

                if (hud.interactPrompt != null && !hud.isPhoneOpen && !hud.isPaused) {
                    Surface(
                        color = SlateHall.copy(alpha = 0.9f),
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, TealFlashlight),
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .clickable { onInteract() }
                    ) {
                        Text(
                            "E · ${hud.interactPrompt}",
                            style = MaterialTheme.typography.labelLarge,
                            color = BoneText,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp)
                        )
                    }
                }

                if (hud.activeSubtitle != null && !hud.isPhoneOpen) {
                    val sub = hud.activeSubtitle
                    val isCarrie = sub.speaker == SpeakerRole.CARRIE_MIMIC || sub.speaker == SpeakerRole.CARRIE_MONSTER
                    Surface(
                        color = VoidNight.copy(alpha = 0.86f),
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, if (isCarrie) CrimsonBright else BorderGlass),
                        modifier = Modifier.padding(horizontal = 36.dp)
                    ) {
                        Text(
                            "${sub.speaker.displayName}: ${sub.text}",
                            style = MaterialTheme.typography.bodyMedium,
                            color = if (isCarrie) Color(0xFFFFB4BC) else BoneText,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)
                        )
                    }
                }
            }

            // === BOTTOM: Virtual Controls (Touch) & Stamina ===
            if (!hud.isPhoneOpen && !hud.isPaused) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Bottom
                ) {
                    // Left: Virtual Joystick + Crouch toggle
                    Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        VirtualJoystick(onMove = onMoveJoystick)
                        HudActionCircle(
                            icon = Icons.Default.VisibilityOff,
                            label = if (hud.isCrouching) "Agachada" else "Agachar",
                            active = hud.isCrouching,
                            activeColor = TealFlashlight,
                            tag = "hud_crouch_button",
                            onClick = onToggleCrouch
                        )
                    }

                    // Center compact objective & stamina strip
                    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            hud.objectiveText,
                            style = MaterialTheme.typography.labelSmall,
                            color = FogText,
                            maxLines = 1
                        )
                        LinearProgressIndicator(
                            progress = { hud.stamina.coerceIn(0f, 1f) },
                            color = if (hud.stamina < 0.25f) CrimsonBright else TealFlashlight,
                            trackColor = TileElevated.copy(alpha = 0.7f),
                            modifier = Modifier.width(130.dp).height(4.dp).clip(RoundedCornerShape(2.dp))
                        )
                    }

                    // Right: Sprint (hold), Flashlight, Interact, Phone/CCTV
                    Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        SprintHoldButton(isSprinting = hud.isSprinting, onSprintChanged = onSprintChanged)

                        HudActionCircle(
                            icon = if (hud.flashlightOn) Icons.Default.FlashlightOn else Icons.Default.FlashlightOff,
                            label = "Luz",
                            active = hud.flashlightOn,
                            activeColor = AmberKey,
                            tag = "hud_flashlight_button",
                            onClick = onToggleFlashlight
                        )

                        HudActionCircle(
                            icon = Icons.Default.Handyman,
                            label = "Usar",
                            active = hud.interactPrompt != null,
                            activeColor = AmberKey,
                            tag = "hud_interact_button",
                            onClick = onInteract
                        )

                        Box {
                            HudActionCircle(
                                icon = Icons.Default.PhoneAndroid,
                                label = "Cámaras",
                                active = hud.unreadMessages > 0,
                                activeColor = CctvGreen,
                                tag = "hud_phone_button",
                                onClick = onTogglePhone
                            )
                            if (hud.unreadMessages > 0) {
                                Box(
                                    modifier = Modifier
                                        .align(Alignment.TopEnd)
                                        .size(18.dp)
                                        .clip(CircleShape)
                                        .background(CrimsonBright),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text("${hud.unreadMessages.coerceAtMost(9)}", style = MaterialTheme.typography.labelSmall, color = BoneText)
                                }
                            }
                        }
                    }
                }
            } else {
                Spacer(Modifier.height(10.dp))
            }
        }

        // === PAUSE OVERLAY ===
        if (hud.isPaused) {
            Box(
                modifier = Modifier.fillMaxSize().background(VoidNight.copy(alpha = 0.82f)),
                contentAlignment = Alignment.Center
            ) {
                Surface(
                    color = SlateHall,
                    shape = RoundedCornerShape(18.dp),
                    border = BorderStroke(1.5.dp, BorderGlass),
                    modifier = Modifier.width(340.dp)
                ) {
                    Column(
                        modifier = Modifier.padding(22.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text("PAUSA", style = MaterialTheme.typography.headlineLarge, color = BoneText)
                        Text("${hud.currentZone.label} · ${hud.timeLabel}", style = MaterialTheme.typography.bodyMedium, color = FogText)
                        Spacer(Modifier.height(4.dp))
                        Button(
                            onClick = onTogglePause,
                            colors = ButtonDefaults.buttonColors(containerColor = AmberKey, contentColor = VoidNight),
                            modifier = Modifier.fillMaxWidth().height(48.dp).testTag("pause_resume_button")
                        ) {
                            Text("Reanudar")
                        }
                        OutlinedButton(
                            onClick = onOpenSettingsFromPause,
                            border = BorderStroke(1.dp, BorderGlass),
                            modifier = Modifier.fillMaxWidth().height(48.dp).testTag("pause_settings_button")
                        ) {
                            Icon(Icons.Default.Settings, contentDescription = null, tint = BoneText, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Ajustes gráficos / FPS", color = BoneText)
                        }
                        OutlinedButton(
                            onClick = onExitToMenu,
                            border = BorderStroke(1.dp, CrimsonRibbon),
                            modifier = Modifier.fillMaxWidth().height(48.dp).testTag("pause_menu_button")
                        ) {
                            Text("Guardar y volver al menú", color = CrimsonBright)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MicWaveBars(level: Float, danger: Boolean) {
    Row(horizontalArrangement = Arrangement.spacedBy(2.dp), verticalAlignment = Alignment.CenterVertically, modifier = Modifier.height(18.dp)) {
        val weights = listOf(0.45f, 0.75f, 1f, 0.8f, 0.55f)
        weights.forEachIndexed { idx, w ->
            val barH = (4f + (level * 14f * w)).coerceIn(4f, 18f)
            val color = when {
                danger -> BoneText
                level > 0.58f -> WarningYellow
                else -> CctvGreen
            }
            Box(
                modifier = Modifier
                    .width(3.dp)
                    .height(barH.dp)
                    .clip(RoundedCornerShape(2.dp))
                    .background(if (idx == 0 || level > 0.1f) color else color.copy(alpha = 0.45f))
            )
        }
    }
}

@Composable
private fun VirtualJoystick(onMove: (forward: Float, right: Float) -> Unit) {
    var knob by remember { mutableStateOf(Offset.Zero) }
    val maxRadius = 46f

    Box(
        modifier = Modifier
            .size(104.dp)
            .clip(CircleShape)
            .background(VoidNight.copy(alpha = 0.45f))
            .pointerInput(Unit) {
                detectDragGestures(
                    onDragEnd = {
                        knob = Offset.Zero
                        onMove(0f, 0f)
                    },
                    onDragCancel = {
                        knob = Offset.Zero
                        onMove(0f, 0f)
                    },
                    onDrag = { change, dragAmount ->
                        change.consume()
                        val raw = knob + dragAmount
                        val len = hypot(raw.x, raw.y)
                        val clamped = if (len > maxRadius) Offset(raw.x / len * maxRadius, raw.y / len * maxRadius) else raw
                        knob = clamped
                        onMove(-clamped.y / maxRadius, clamped.x / maxRadius)
                    }
                )
            }
            .testTag("virtual_joystick"),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val c = Offset(size.width / 2f, size.height / 2f)
            drawCircle(color = BorderGlass.copy(alpha = 0.65f), radius = size.minDimension * 0.44f, center = c)
            drawCircle(color = BoneText.copy(alpha = 0.65f), radius = 20.dp.toPx(), center = c + knob)
        }
    }
}

@Composable
private fun SprintHoldButton(
    isSprinting: Boolean,
    onSprintChanged: (Boolean) -> Unit
) {
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    LaunchedEffect(pressed) { onSprintChanged(pressed) }

    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Surface(
            color = if (pressed || isSprinting) AmberKey else VoidNight.copy(alpha = 0.72f),
            shape = CircleShape,
            border = BorderStroke(1.dp, if (pressed || isSprinting) AmberKey else BorderGlass),
            modifier = Modifier
                .size(54.dp)
                .clip(CircleShape)
                .clickable(interactionSource = interactionSource, indication = null) {}
                .testTag("hud_sprint_button")
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    Icons.AutoMirrored.Filled.DirectionsRun,
                    contentDescription = "Correr",
                    tint = if (pressed || isSprinting) VoidNight else BoneText,
                    modifier = Modifier.size(24.dp)
                )
            }
        }
        Text("Correr", style = MaterialTheme.typography.labelSmall, color = FogText)
    }
}

@Composable
private fun HudActionCircle(
    icon: ImageVector,
    label: String,
    active: Boolean,
    activeColor: Color,
    tag: String,
    onClick: () -> Unit
) {
    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Surface(
            color = if (active) activeColor.copy(alpha = 0.90f) else VoidNight.copy(alpha = 0.72f),
            shape = CircleShape,
            border = BorderStroke(1.dp, if (active) activeColor else BorderGlass),
            modifier = Modifier
                .size(50.dp)
                .clip(CircleShape)
                .clickable(onClick = onClick)
                .testTag(tag)
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(icon, contentDescription = label, tint = if (active) VoidNight else BoneText, modifier = Modifier.size(22.dp))
            }
        }
        Text(label, style = MaterialTheme.typography.labelSmall, color = FogText)
    }
}
