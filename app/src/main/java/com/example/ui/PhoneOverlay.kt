package com.example.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.filled.BatteryChargingFull
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Map
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.DialogueEntry
import com.example.data.GameHudState
import com.example.data.PhoneTab
import com.example.data.SpeakerRole
import com.example.data.StoryNote
import com.example.game.SchoolMap
import com.example.ui.theme.AmberKey
import com.example.ui.theme.BoneText
import com.example.ui.theme.BorderGlass
import com.example.ui.theme.CctvBg
import com.example.ui.theme.CctvGreen
import com.example.ui.theme.CrimsonBright
import com.example.ui.theme.CrimsonRibbon
import com.example.ui.theme.DimText
import com.example.ui.theme.FogText
import com.example.ui.theme.SlateHall
import com.example.ui.theme.TealFlashlight
import com.example.ui.theme.TileElevated
import com.example.ui.theme.TileSurface
import com.example.ui.theme.VoidNight
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

/**
 * Diegetic smartphone overlay.
 * When PhoneTab.CAMERAS is selected, the middle viewport stays transparent so
 * the live 3D OpenGL CCTV security camera feed renders in real time underneath!
 */
@Composable
fun SmartphoneOverlay(
    hud: GameHudState,
    messages: List<DialogueEntry>,
    notes: List<StoryNote>,
    onClose: () -> Unit,
    onSelectTab: (PhoneTab) -> Unit,
    onSelectCamera: (Int) -> Unit,
    onRequestAiCheck: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp, vertical = 12.dp)
    ) {
        if (hud.phoneTab == PhoneTab.CAMERAS) {
            // Subtle CRT static flicker over the live 3D CCTV feed
            if (hud.cameraStaticLevel > 0.05f) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val bars = (hud.cameraStaticLevel * 22).toInt().coerceAtLeast(3)
                    for (i in 0 until bars) {
                        val y = Random.nextFloat() * size.height
                        drawRect(
                            color = CctvGreen.copy(alpha = 0.08f + hud.cameraStaticLevel * 0.14f),
                            topLeft = Offset(0f, y),
                            size = Size(size.width, 3f + Random.nextFloat() * 5f)
                        )
                    }
                }
            }

            // CCTV corner frame overlay + camera switch bar at bottom
            val activeCam = SchoolMap.cctvCameras[hud.activeCameraIndex.coerceIn(0, SchoolMap.cctvCameras.lastIndex)]
            Column(
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                // Top camera HUD bar
                Row(
                    modifier = Modifier.fillMaxWidth().padding(top = 42.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        color = CctvBg.copy(alpha = 0.85f),
                        shape = RoundedCornerShape(8.dp),
                        border = BorderStroke(1.dp, CctvGreen.copy(alpha = 0.7f))
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Box(modifier = Modifier.size(9.dp).clip(CircleShape).background(CrimsonBright))
                            Text(
                                "REC · ${activeCam.code} · ${activeCam.label.uppercase()} · ${hud.timeLabel}",
                                style = MaterialTheme.typography.labelSmall,
                                color = CctvGreen
                            )
                            if (hud.carrieSeenOnCam) {
                                Surface(color = CrimsonBright, shape = RoundedCornerShape(4.dp)) {
                                    Text(
                                        "¡CARRIE DETECTADA!",
                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                        color = BoneText,
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                    )
                                }
                            }
                        }
                    }

                    PhoneTopTabsBar(hud, onSelectTab, onClose)
                }

                // Bottom camera selector strip
                Surface(
                    color = VoidNight.copy(alpha = 0.86f),
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, CctvGreen.copy(alpha = 0.55f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 6.dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        SchoolMap.cctvCameras.forEachIndexed { idx, cam ->
                            val selected = idx == hud.activeCameraIndex
                            Surface(
                                color = if (selected) CctvGreen else TileElevated,
                                shape = RoundedCornerShape(8.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .clip(RoundedCornerShape(8.dp))
                                    .clickable { onSelectCamera(idx) }
                                    .testTag("cctv_cam_$idx")
                            ) {
                                Column(
                                    verticalArrangement = Arrangement.Center,
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    modifier = Modifier.padding(horizontal = 4.dp)
                                ) {
                                    Text(
                                        cam.code,
                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                        color = if (selected) VoidNight else CctvGreen
                                    )
                                    Text(
                                        cam.zone.shortLabel,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (selected) VoidNight else FogText,
                                        maxLines = 1
                                    )
                                }
                            }
                        }
                    }
                }
            }
        } else {
            // Smartphone full panel for Messages / Map & Notes
            Surface(
                color = VoidNight.copy(alpha = 0.94f),
                shape = RoundedCornerShape(20.dp),
                border = BorderStroke(1.5.dp, BorderGlass),
                modifier = Modifier
                    .fillMaxWidth(0.76f)
                    .fillMaxHeight(0.84f)
                    .align(Alignment.Center)
            ) {
                Column(modifier = Modifier.fillMaxSize().padding(14.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Icon(Icons.Default.BatteryChargingFull, contentDescription = null, tint = CctvGreen, modifier = Modifier.size(18.dp))
                            Text("${(hud.phoneBattery * 100).toInt()}% · ${hud.timeLabel} · ${hud.dayPhase.label}", style = MaterialTheme.typography.labelSmall, color = FogText)
                        }
                        PhoneTopTabsBar(hud, onSelectTab, onClose)
                    }

                    Spacer(Modifier.height(10.dp))

                    if (hud.phoneTab == PhoneTab.MESSAGES) {
                        MessagesTabContent(
                            messages = messages,
                            aiStatus = hud.aiStatusText,
                            aiError = hud.aiErrorText,
                            onRequestAiCheck = onRequestAiCheck,
                            modifier = Modifier.weight(1f)
                        )
                    } else {
                        MapAndNotesTabContent(
                            hud = hud,
                            notes = notes,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun PhoneTopTabsBar(
    hud: GameHudState,
    onSelectTab: (PhoneTab) -> Unit,
    onClose: () -> Unit
) {
    Surface(
        color = SlateHall.copy(alpha = 0.92f),
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, BorderGlass)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(horizontal = 4.dp)) {
            PhoneTabButton("Cámaras", Icons.Default.Videocam, hud.phoneTab == PhoneTab.CAMERAS, "phone_tab_cams") {
                onSelectTab(PhoneTab.CAMERAS)
            }
            PhoneTabButton(
                if (hud.unreadMessages > 0) "Chat (${hud.unreadMessages})" else "Chat",
                Icons.AutoMirrored.Filled.Chat,
                hud.phoneTab == PhoneTab.MESSAGES,
                "phone_tab_chat"
            ) {
                onSelectTab(PhoneTab.MESSAGES)
            }
            PhoneTabButton("Mapa", Icons.Default.Map, hud.phoneTab == PhoneTab.MAP_NOTES, "phone_tab_map") {
                onSelectTab(PhoneTab.MAP_NOTES)
            }
            IconButton(onClick = onClose, modifier = Modifier.testTag("phone_close_button")) {
                Icon(Icons.Default.Close, contentDescription = "Cerrar celular", tint = BoneText)
            }
        }
    }
}

@Composable
private fun PhoneTabButton(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    selected: Boolean,
    tag: String,
    onClick: () -> Unit
) {
    Surface(
        color = if (selected) TealFlashlight else Color.Transparent,
        shape = RoundedCornerShape(8.dp),
        modifier = Modifier
            .height(48.dp)
            .clip(RoundedCornerShape(8.dp))
            .clickable(onClick = onClick)
            .testTag(tag)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            modifier = Modifier.padding(horizontal = 10.dp)
        ) {
            Icon(icon, contentDescription = label, tint = if (selected) VoidNight else BoneText, modifier = Modifier.size(18.dp))
            Text(label, style = MaterialTheme.typography.labelSmall, color = if (selected) VoidNight else BoneText)
        }
    }
}

@Composable
private fun MessagesTabContent(
    messages: List<DialogueEntry>,
    aiStatus: String?,
    aiError: String?,
    onRequestAiCheck: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("MENSAJES Y SEÑALES INTERCEPTADAS", style = MaterialTheme.typography.labelSmall, color = TealFlashlight)
            Button(
                onClick = onRequestAiCheck,
                colors = ButtonDefaults.buttonColors(containerColor = TileElevated, contentColor = AmberKey),
                modifier = Modifier.height(48.dp).testTag("phone_ai_refresh_button")
            ) {
                Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text("Escuchar señal IA", style = MaterialTheme.typography.labelSmall)
            }
        }

        if (aiStatus != null) {
            Text(aiStatus, style = MaterialTheme.typography.labelSmall, color = AmberKey)
        }
        if (aiError != null) {
            Surface(color = CrimsonRibbon.copy(alpha = 0.25f), shape = RoundedCornerShape(8.dp)) {
                Text("IA: $aiError", style = MaterialTheme.typography.labelSmall, color = CrimsonBright, modifier = Modifier.padding(8.dp))
            }
        }

        LazyColumn(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            items(messages, key = { it.id }) { m ->
                val isCarrie = m.speaker == SpeakerRole.CARRIE_MIMIC || m.speaker == SpeakerRole.CARRIE_MONSTER
                Surface(
                    color = if (isCarrie) CrimsonRibbon.copy(alpha = 0.16f) else TileSurface,
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, if (isCarrie) CrimsonRibbon.copy(alpha = 0.7f) else BorderGlass),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                if (m.isTrap) Icon(Icons.Default.Warning, contentDescription = "Trampa", tint = CrimsonBright, modifier = Modifier.size(15.dp))
                                Text(m.speaker.displayName, style = MaterialTheme.typography.labelLarge, color = if (isCarrie) CrimsonBright else TealFlashlight)
                            }
                            Text(m.timestampLabel, style = MaterialTheme.typography.labelSmall, color = DimText)
                        }
                        Text(m.text, style = MaterialTheme.typography.bodyMedium, color = BoneText)
                    }
                }
            }
        }
    }
}

@Composable
private fun MapAndNotesTabContent(
    hud: GameHudState,
    notes: List<StoryNote>,
    modifier: Modifier = Modifier
) {
    Row(modifier = modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        // Left: Schematic school blueprint
        Surface(
            color = Color(0xFF0A141D),
            shape = RoundedCornerShape(12.dp),
            border = BorderStroke(1.dp, TealFlashlight.copy(alpha = 0.55f)),
            modifier = Modifier.weight(1.1f).fillMaxHeight()
        ) {
            Box(modifier = Modifier.fillMaxSize().padding(8.dp)) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val sx = size.width / SchoolMap.WORLD_W
                    val sz = size.height / SchoolMap.WORLD_D
                    // Rooms grid outlines
                    for (r in 0 until SchoolMap.ROWS) {
                        for (c in 0 until SchoolMap.COLS) {
                            val cell = SchoolMap.cellAt(c, r)
                            if (cell == 1) {
                                drawRect(
                                    color = Color(0xFF284256),
                                    topLeft = Offset(c * SchoolMap.TILE * sx, r * SchoolMap.TILE * sz),
                                    size = Size(SchoolMap.TILE * sx + 0.5f, SchoolMap.TILE * sz + 0.5f)
                                )
                            } else if (cell == 2) {
                                drawRect(
                                    color = Color(0xFF142A1E),
                                    topLeft = Offset(c * SchoolMap.TILE * sx, r * SchoolMap.TILE * sz),
                                    size = Size(SchoolMap.TILE * sx + 0.5f, SchoolMap.TILE * sz + 0.5f)
                                )
                            }
                        }
                    }
                    // Principal Key marker (amber)
                    if (!hud.hasMasterKey) {
                        drawCircle(color = AmberKey, radius = 7f, center = Offset(41.4f * sx, 4.2f * sz))
                    }
                    // Exit marker (green)
                    drawRect(color = CctvGreen, topLeft = Offset(22.2f * sx, 33.8f * sz), size = Size(3.6f * sx, 1.4f * sz))

                    // Luisa player dot + look arrow
                    val px = hud.playerX * sx
                    val pz = hud.playerZ * sz
                    val yawRad = Math.toRadians(hud.playerYaw.toDouble())
                    drawLine(
                        color = TealFlashlight,
                        start = Offset(px, pz),
                        end = Offset(px + sin(yawRad).toFloat() * 18f, pz - cos(yawRad).toFloat() * 18f),
                        strokeWidth = 3f
                    )
                    drawCircle(color = TealFlashlight, radius = 6f, center = Offset(px, pz))
                }
                Text("BAÑO", style = MaterialTheme.typography.labelSmall, color = FogText, modifier = Modifier.align(Alignment.TopStart).padding(16.dp))
                Text("LLAVE: DIRECCIÓN", style = MaterialTheme.typography.labelSmall, color = AmberKey, modifier = Modifier.align(Alignment.TopEnd).padding(14.dp))
                Text("ENTRADA / SALIDA", style = MaterialTheme.typography.labelSmall, color = CctvGreen, modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 14.dp))
            }
        }

        // Right: Collected clues & notes
        Column(modifier = Modifier.weight(0.9f).fillMaxHeight(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text("PISTAS (${notes.count { it.isCollected }}/${notes.size})", style = MaterialTheme.typography.labelSmall, color = AmberKey)
            LazyColumn(verticalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.weight(1f)) {
                items(notes, key = { it.id }) { n ->
                    Surface(
                        color = if (n.isCollected) TileSurface else VoidNight,
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, if (n.isCollected) TealFlashlight.copy(alpha = 0.5f) else BorderGlass)
                    ) {
                        Column(modifier = Modifier.padding(10.dp)) {
                            Text(
                                if (n.isCollected) n.title else "??? · ${n.locationLabel}",
                                style = MaterialTheme.typography.labelLarge,
                                color = if (n.isCollected) AmberKey else DimText
                            )
                            Text(
                                if (n.isCollected) n.content else "Explora la escuela para leer esta pista.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = if (n.isCollected) BoneText else DimText
                            )
                        }
                    }
                }
            }
        }
    }
}
