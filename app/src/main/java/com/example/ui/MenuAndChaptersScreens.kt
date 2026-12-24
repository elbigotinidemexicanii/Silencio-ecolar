package com.example.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.MenuBook
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.R
import com.example.data.ChapterProgress
import com.example.data.GraphicsQuality
import com.example.data.PlayerSettings
import com.example.data.StoryLogEntity
import com.example.ui.theme.AmberKey
import com.example.ui.theme.BoneText
import com.example.ui.theme.BorderGlass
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

@Composable
fun MainMenuScreen(
    progress: ChapterProgress,
    onPlayClick: () -> Unit,
    onSettingsClick: () -> Unit,
    onArchiveClick: () -> Unit
) {
    val previewBg = if (LocalInspectionMode.current) painterResource(R.drawable.img_menu_school_hall_1798134698664) else null

    Box(modifier = Modifier.fillMaxSize().background(VoidNight)) {
        AsyncImage(
            model = R.drawable.img_menu_school_hall_1798134698664,
            contentDescription = "Pasillo oscuro de la escuela primaria",
            placeholder = previewBg,
            error = previewBg,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize()
        )
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.horizontalGradient(
                        colors = listOf(
                            VoidNight.copy(alpha = 0.94f),
                            VoidNight.copy(alpha = 0.72f),
                            VoidNight.copy(alpha = 0.25f)
                        )
                    )
                )
        )

        Row(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(horizontal = 32.dp, vertical = 20.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.Center
            ) {
                Surface(
                    color = CrimsonRibbon.copy(alpha = 0.22f),
                    shape = RoundedCornerShape(6.dp),
                    border = BorderStroke(1.dp, CrimsonRibbon.copy(alpha = 0.6f))
                ) {
                    Text(
                        text = "TERROR EN PRIMERA PERSONA · MICRÓFONO ACTIVO",
                        style = MaterialTheme.typography.labelSmall,
                        color = AmberKey,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }

                Spacer(Modifier.height(10.dp))

                Text(
                    text = "SILENCIO\nESCOLAR",
                    style = MaterialTheme.typography.displayLarge.copy(
                        fontSize = 44.sp,
                        lineHeight = 46.sp
                    ),
                    color = BoneText
                )

                Spacer(Modifier.height(6.dp))

                Text(
                    text = "Escóndete como Luisa. No hagas ruido o Carrie te escuchará.",
                    style = MaterialTheme.typography.bodyLarge,
                    color = FogText,
                    maxLines = 2
                )

                Spacer(Modifier.height(20.dp))

                Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                    Button(
                        onClick = onPlayClick,
                        colors = ButtonDefaults.buttonColors(containerColor = AmberKey, contentColor = VoidNight),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .height(52.dp)
                            .testTag("menu_play_button")
                    ) {
                        Icon(Icons.Default.PlayArrow, contentDescription = null, modifier = Modifier.size(22.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("JUGAR", style = MaterialTheme.typography.labelLarge.copy(fontSize = 15.sp, fontWeight = FontWeight.Bold))
                    }

                    OutlinedButton(
                        onClick = onSettingsClick,
                        border = BorderStroke(1.dp, BorderGlass),
                        colors = ButtonDefaults.outlinedButtonColors(
                            containerColor = SlateHall.copy(alpha = 0.78f),
                            contentColor = BoneText
                        ),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .height(52.dp)
                            .testTag("menu_settings_button")
                    ) {
                        Icon(Icons.Default.Settings, contentDescription = null, modifier = Modifier.size(20.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Ajustes")
                    }

                    OutlinedButton(
                        onClick = onArchiveClick,
                        border = BorderStroke(1.dp, BorderGlass),
                        colors = ButtonDefaults.outlinedButtonColors(
                            containerColor = SlateHall.copy(alpha = 0.78f),
                            contentColor = BoneText
                        ),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .height(52.dp)
                            .testTag("menu_archive_button")
                    ) {
                        Icon(Icons.Default.MenuBook, contentDescription = null, modifier = Modifier.size(20.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Historia")
                    }
                }
            }

            // Right-side local save status badge
            Surface(
                color = SlateHall.copy(alpha = 0.76f),
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.dp, BorderGlass),
                modifier = Modifier.width(210.dp)
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("PROGRESO LOCAL", style = MaterialTheme.typography.labelSmall, color = TealFlashlight)
                    Text(
                        text = if (progress.chapter1Completed) "Cap. 1 completado" else "Cap. 1 pendiente",
                        style = MaterialTheme.typography.titleMedium,
                        color = if (progress.chapter1Completed) CctvGreen else BoneText
                    )
                    Row(horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                        Text("Escapes:", style = MaterialTheme.typography.bodyMedium, color = FogText)
                        Text("${progress.totalEscapes}", style = MaterialTheme.typography.bodyMedium, color = BoneText)
                    }
                    Row(horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                        Text("Sustos:", style = MaterialTheme.typography.bodyMedium, color = FogText)
                        Text("${progress.totalScares}", style = MaterialTheme.typography.bodyMedium, color = CrimsonBright)
                    }
                    if (progress.bestSurvivalSeconds > 0) {
                        val mm = progress.bestSurvivalSeconds / 60
                        val ss = progress.bestSurvivalSeconds % 60
                        Row(horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                            Text("Mejor:", style = MaterialTheme.typography.bodyMedium, color = FogText)
                            Text(String.format("%02d:%02d", mm, ss), style = MaterialTheme.typography.labelSmall, color = AmberKey)
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun ChapterSelectScreen(
    progress: ChapterProgress,
    onBack: () -> Unit,
    onStartNewChapter1: () -> Unit,
    onContinueChapter1: () -> Unit
) {
    BackHandler(onBack = onBack)
    val c1Preview = if (LocalInspectionMode.current) painterResource(R.drawable.img_chapter_one_1798134698776) else null
    val c2Preview = if (LocalInspectionMode.current) painterResource(R.drawable.img_chapter_two_1798134698717) else null

    Box(modifier = Modifier.fillMaxSize().background(VoidNight)) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(horizontal = 24.dp, vertical = 16.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                IconButton(onClick = onBack, modifier = Modifier.testTag("chapters_back_button")) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Volver", tint = BoneText)
                }
                Text("SELECCIÓN DE CAPÍTULO", style = MaterialTheme.typography.headlineLarge, color = BoneText)
            }

            Spacer(Modifier.height(14.dp))

            Row(
                modifier = Modifier.fillMaxWidth().weight(1f),
                horizontalArrangement = Arrangement.spacedBy(18.dp)
            ) {
                // Chapter 1 — Playable
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = TileSurface,
                    border = BorderStroke(1.5.dp, AmberKey.copy(alpha = 0.72f)),
                    modifier = Modifier.weight(1f).fillMaxHeight()
                ) {
                    Box(modifier = Modifier.fillMaxSize()) {
                        AsyncImage(
                            model = R.drawable.img_chapter_one_1798134698776,
                            contentDescription = "Capítulo 1: El Baño de las 2:30",
                            placeholder = c1Preview,
                            error = c1Preview,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(
                                    Brush.verticalGradient(
                                        listOf(VoidNight.copy(alpha = 0.25f), VoidNight.copy(alpha = 0.92f))
                                    )
                                )
                        )
                        Column(
                            modifier = Modifier.fillMaxSize().padding(18.dp),
                            verticalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Surface(color = AmberKey, shape = RoundedCornerShape(6.dp)) {
                                    Text(
                                        "CAPÍTULO 1 · JUGABLE",
                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                        color = VoidNight,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                    )
                                }
                                if (progress.chapter1Completed) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Icon(Icons.Default.CheckCircle, contentDescription = "Completado", tint = CctvGreen, modifier = Modifier.size(18.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text("COMPLETADO", style = MaterialTheme.typography.labelSmall, color = CctvGreen)
                                    }
                                }
                            }

                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text("El Baño de las 2:30", style = MaterialTheme.typography.headlineMedium, color = BoneText)
                                Text(
                                    "Sobrevive en silencio, vigila a Carrie por las cámaras, busca la llave en la Dirección y abre la salida.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = FogText,
                                    maxLines = 2
                                )
                                Spacer(Modifier.height(6.dp))
                                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                    Button(
                                        onClick = onStartNewChapter1,
                                        colors = ButtonDefaults.buttonColors(containerColor = AmberKey, contentColor = VoidNight),
                                        modifier = Modifier.height(48.dp).testTag("chapter1_play_button")
                                    ) {
                                        Icon(Icons.Default.PlayArrow, contentDescription = null)
                                        Spacer(Modifier.width(4.dp))
                                        Text(if (progress.chapter1Completed) "Jugar de nuevo" else "Iniciar")
                                    }
                                    if (progress.hasSavedRun) {
                                        OutlinedButton(
                                            onClick = onContinueChapter1,
                                            border = BorderStroke(1.dp, TealFlashlight),
                                            modifier = Modifier.height(48.dp).testTag("chapter1_continue_button")
                                        ) {
                                            Text("Continuar", color = TealFlashlight)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // Chapter 2 — Coming Soon
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = TileSurface.copy(alpha = 0.7f),
                    border = BorderStroke(1.dp, BorderGlass),
                    modifier = Modifier.weight(1f).fillMaxHeight()
                ) {
                    Box(modifier = Modifier.fillMaxSize()) {
                        AsyncImage(
                            model = R.drawable.img_chapter_two_1798134698717,
                            contentDescription = "Capítulo 2: Próximamente",
                            placeholder = c2Preview,
                            error = c2Preview,
                            contentScale = ContentScale.Crop,
                            alpha = 0.45f,
                            modifier = Modifier.fillMaxSize()
                        )
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(
                                    Brush.verticalGradient(
                                        listOf(VoidNight.copy(alpha = 0.45f), VoidNight.copy(alpha = 0.94f))
                                    )
                                )
                        )
                        Column(
                            modifier = Modifier.fillMaxSize().padding(18.dp),
                            verticalArrangement = Arrangement.SpaceBetween
                        ) {
                            Surface(
                                color = TileElevated,
                                shape = RoundedCornerShape(6.dp),
                                border = BorderStroke(1.dp, BorderGlass)
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(Icons.Default.Lock, contentDescription = null, tint = FogText, modifier = Modifier.size(14.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("CAPÍTULO 2 · PRÓXIMAMENTE", style = MaterialTheme.typography.labelSmall, color = FogText)
                                }
                            }

                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text("El Sótano de Música", style = MaterialTheme.typography.headlineMedium, color = FogText)
                                Text(
                                    "Un piano suena solo bajo las escaleras después de la salida. Disponible próximamente.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = DimText
                                )
                                Spacer(Modifier.height(6.dp))
                                Surface(
                                    color = TileElevated.copy(alpha = 0.7f),
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier.height(48.dp)
                                ) {
                                    Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 16.dp)) {
                                        Text("PRÓXIMAMENTE", style = MaterialTheme.typography.labelLarge, color = FogText)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun SettingsScreen(
    settings: PlayerSettings,
    onUpdate: (PlayerSettings) -> Unit,
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)

    Box(modifier = Modifier.fillMaxSize().background(VoidNight)) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(horizontal = 24.dp, vertical = 14.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                IconButton(onClick = onBack, modifier = Modifier.testTag("settings_back_button")) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Volver", tint = BoneText)
                }
                Text("AJUSTES GRÁFICOS Y AUDIO", style = MaterialTheme.typography.headlineLarge, color = BoneText)
            }

            Spacer(Modifier.height(10.dp))

            Row(
                modifier = Modifier.fillMaxWidth().weight(1f),
                horizontalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                // Left card: Graphics & FPS
                Surface(
                    color = TileSurface,
                    shape = RoundedCornerShape(16.dp),
                    border = BorderStroke(1.dp, BorderGlass),
                    modifier = Modifier.weight(1f).fillMaxHeight()
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp).verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text("RENDIMIENTO Y GRÁFICOS", style = MaterialTheme.typography.labelSmall, color = AmberKey)

                        Text("Límite de FPS: ${settings.fpsCap} FPS", style = MaterialTheme.typography.titleMedium, color = BoneText)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf(30, 45, 60).forEach { fps ->
                                val selected = settings.fpsCap == fps
                                Surface(
                                    color = if (selected) AmberKey else TileElevated,
                                    shape = RoundedCornerShape(8.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp)
                                        .clip(RoundedCornerShape(8.dp))
                                        .clickable { onUpdate(settings.copy(fpsCap = fps)) }
                                        .testTag("fps_chip_$fps")
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Text(
                                            "$fps FPS",
                                            style = MaterialTheme.typography.labelLarge,
                                            color = if (selected) VoidNight else BoneText
                                        )
                                    }
                                }
                            }
                        }

                        Text("Calidad gráfica", style = MaterialTheme.typography.titleMedium, color = BoneText)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            GraphicsQuality.entries.forEach { q ->
                                val selected = settings.graphicsQuality == q
                                Surface(
                                    color = if (selected) TealFlashlight else TileElevated,
                                    shape = RoundedCornerShape(8.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp)
                                        .clip(RoundedCornerShape(8.dp))
                                        .clickable { onUpdate(settings.copy(graphicsQuality = q)) }
                                        .testTag("quality_chip_${q.name.lowercase()}")
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Text(
                                            q.label,
                                            style = MaterialTheme.typography.labelLarge,
                                            color = if (selected) VoidNight else BoneText
                                        )
                                    }
                                }
                            }
                        }

                        SettingSliderRow("Sensibilidad de cámara", settings.lookSensitivity) {
                            onUpdate(settings.copy(lookSensitivity = it))
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Invertir eje vertical (Y)", style = MaterialTheme.typography.bodyLarge, color = BoneText)
                            Switch(
                                checked = settings.invertY,
                                onCheckedChange = { onUpdate(settings.copy(invertY = it)) },
                                colors = SwitchDefaults.colors(checkedTrackColor = TealFlashlight)
                            )
                        }
                    }
                }

                // Right card: Mic & Horror Audio
                Surface(
                    color = TileSurface,
                    shape = RoundedCornerShape(16.dp),
                    border = BorderStroke(1.dp, BorderGlass),
                    modifier = Modifier.weight(1f).fillMaxHeight()
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp).verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text("MICRÓFONO Y SONIDO DE TERROR", style = MaterialTheme.typography.labelSmall, color = AmberKey)

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Icon(Icons.Default.Mic, contentDescription = null, tint = if (settings.micEnabled) CctvGreen else FogText)
                                Text("Detección de gritos (Mic)", style = MaterialTheme.typography.bodyLarge, color = BoneText)
                            }
                            Switch(
                                checked = settings.micEnabled,
                                onCheckedChange = { onUpdate(settings.copy(micEnabled = it)) },
                                colors = SwitchDefaults.colors(checkedTrackColor = CctvGreen)
                            )
                        }

                        SettingSliderRow("Sensibilidad del micrófono", settings.micSensitivity) {
                            onUpdate(settings.copy(micSensitivity = it))
                        }
                        SettingSliderRow("Volumen de atmósfera", settings.atmosphereVolume) {
                            onUpdate(settings.copy(atmosphereVolume = it))
                        }
                        SettingSliderRow("Sonidos de monstruo / latidos", settings.monsterVolume) {
                            onUpdate(settings.copy(monsterVolume = it))
                        }
                        SettingSliderRow("Voces IA y diálogos", settings.voiceVolume) {
                            onUpdate(settings.copy(voiceVolume = it))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SettingSliderRow(label: String, value: Float, onValueChange: (Float) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(label, style = MaterialTheme.typography.bodyMedium, color = FogText)
            Text("${(value * 100).toInt()}%", style = MaterialTheme.typography.labelSmall, color = AmberKey)
        }
        Slider(
            value = value,
            onValueChange = onValueChange,
            colors = SliderDefaults.colors(thumbColor = AmberKey, activeTrackColor = AmberKey, inactiveTrackColor = TileElevated),
            modifier = Modifier.height(34.dp)
        )
    }
}

@Composable
fun StoryArchiveScreen(
    logs: List<StoryLogEntity>,
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)

    Box(modifier = Modifier.fillMaxSize().background(VoidNight)) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(horizontal = 24.dp, vertical = 14.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                IconButton(onClick = onBack, modifier = Modifier.testTag("archive_back_button")) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Volver", tint = BoneText)
                }
                Text("REGISTRO DE DIÁLOGOS Y ENGAÑOS", style = MaterialTheme.typography.headlineLarge, color = BoneText)
            }

            Spacer(Modifier.height(10.dp))

            if (logs.isEmpty()) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Default.MenuBook, contentDescription = null, tint = DimText, modifier = Modifier.size(42.dp))
                        Text("Aún no hay diálogos guardados.", style = MaterialTheme.typography.titleMedium, color = FogText)
                        Text("Juega el Capítulo 1 para registrar pistas de Mateo, Sofía y engaños de Carrie.", style = MaterialTheme.typography.bodyMedium, color = DimText)
                    }
                }
            } else {
                LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxSize()) {
                    items(logs, key = { it.id }) { log ->
                        Surface(
                            color = TileSurface,
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, if (log.isTrap) CrimsonRibbon.copy(alpha = 0.65f) else BorderGlass),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                if (log.isTrap) {
                                    Icon(Icons.Default.Warning, contentDescription = "Trampa", tint = CrimsonBright, modifier = Modifier.size(20.dp))
                                }
                                Column(modifier = Modifier.weight(1f)) {
                                    Row(horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                                        Text(
                                            log.speakerName + if (log.isTrap) " (Posible trampa)" else "",
                                            style = MaterialTheme.typography.labelLarge,
                                            color = if (log.isTrap) CrimsonBright else AmberKey
                                        )
                                        Text(log.timestampLabel, style = MaterialTheme.typography.labelSmall, color = DimText)
                                    }
                                    Spacer(Modifier.height(2.dp))
                                    Text(
                                        log.content,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = BoneText,
                                        maxLines = 3,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
