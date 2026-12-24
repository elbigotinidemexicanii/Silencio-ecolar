package com.example.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Replay
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.data.DialogueEntry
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
import com.example.ui.theme.VoidNight
import kotlinx.coroutines.delay
import kotlin.math.roundToInt
import kotlin.random.Random

@Composable
fun IntroStoryScreen(
    entry: DialogueEntry,
    stepIndex: Int,
    totalSteps: Int,
    onNext: () -> Unit,
    onSkip: () -> Unit
) {
    BackHandler(onBack = onSkip)
    val isCarrie = entry.speaker == SpeakerRole.CARRIE_MIMIC || entry.speaker == SpeakerRole.CARRIE_MONSTER
    val bgRes = if (isCarrie) R.drawable.img_carrie_shadow_1798134700360 else R.drawable.img_chapter_one_1798134698776
    val preview = if (LocalInspectionMode.current) painterResource(bgRes) else null

    Box(modifier = Modifier.fillMaxSize().background(VoidNight)) {
        AsyncImage(
            model = bgRes,
            contentDescription = "Escena de introducción",
            placeholder = preview,
            error = preview,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize()
        )
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        listOf(VoidNight.copy(alpha = 0.25f), VoidNight.copy(alpha = 0.90f))
                    )
                )
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(horizontal = 28.dp, vertical = 18.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(color = SlateHall.copy(alpha = 0.78f), shape = RoundedCornerShape(8.dp), border = BorderStroke(1.dp, BorderGlass)) {
                    Text(
                        "CAPÍTULO 1 · ${stepIndex + 1} / $totalSteps",
                        style = MaterialTheme.typography.labelSmall,
                        color = AmberKey,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                    )
                }
                OutlinedButton(
                    onClick = onSkip,
                    border = BorderStroke(1.dp, BorderGlass),
                    modifier = Modifier.height(48.dp).testTag("intro_skip_button")
                ) {
                    Icon(Icons.Default.SkipNext, contentDescription = null, tint = FogText)
                    Spacer(Modifier.width(4.dp))
                    Text("Saltar", color = BoneText)
                }
            }

            Surface(
                color = VoidNight.copy(alpha = 0.88f),
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(1.5.dp, if (isCarrie) CrimsonBright.copy(alpha = 0.8f) else BorderGlass),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(18.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            entry.speaker.displayName + if (entry.isTrap) "  ·  VOZ SOSPECHOSA" else "",
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                            color = if (isCarrie) CrimsonBright else TealFlashlight
                        )
                        Text(
                            entry.text,
                            style = MaterialTheme.typography.titleMedium,
                            color = BoneText
                        )
                    }
                    Button(
                        onClick = onNext,
                        colors = ButtonDefaults.buttonColors(containerColor = AmberKey, contentColor = VoidNight),
                        modifier = Modifier.height(50.dp).testTag("intro_next_button")
                    ) {
                        Text(if (stepIndex == totalSteps - 1) "ESCONDERSE" else "Siguiente")
                        Spacer(Modifier.width(4.dp))
                        Icon(Icons.Default.PlayArrow, contentDescription = null)
                    }
                }
            }
        }
    }
}

@Composable
fun JumpScareScreen(
    deathReason: String,
    onRetry: () -> Unit,
    onMenu: () -> Unit
) {
    BackHandler(onBack = onMenu)
    val scale = remember { Animatable(0.7f) }
    var shakeX by remember { mutableFloatStateOf(0f) }
    var shakeY by remember { mutableFloatStateOf(0f) }
    var showOverlay by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        scale.animateTo(1.24f, animationSpec = tween(220))
        repeat(16) {
            shakeX = Random.nextFloat() * 36f - 18f
            shakeY = Random.nextFloat() * 28f - 14f
            delay(45L)
        }
        shakeX = 0f
        shakeY = 0f
        delay(220L)
        showOverlay = true
    }

    val preview = if (LocalInspectionMode.current) painterResource(R.drawable.img_carrie_shadow_1798134700360) else null

    Box(modifier = Modifier.fillMaxSize().background(VoidNight)) {
        AsyncImage(
            model = R.drawable.img_carrie_shadow_1798134700360,
            contentDescription = "Carrie aparece repentinamente",
            placeholder = preview,
            error = preview,
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .fillMaxSize()
                .offset { IntOffset(shakeX.roundToInt(), shakeY.roundToInt()) }
                .graphicsLayer(scaleX = scale.value, scaleY = scale.value)
        )
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    if (showOverlay) VoidNight.copy(alpha = 0.78f)
                    else CrimsonRibbon.copy(alpha = 0.24f)
                )
        )

        if (showOverlay) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .windowInsetsPadding(WindowInsets.safeDrawing)
                    .padding(32.dp),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text("CARRIE TE ENCONTRÓ", style = MaterialTheme.typography.displayLarge, color = CrimsonBright)
                Spacer(Modifier.height(10.dp))
                Text(deathReason.ifBlank { "No guardaste silencio." }, style = MaterialTheme.typography.titleMedium, color = BoneText)
                Spacer(Modifier.height(26.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                    Button(
                        onClick = onRetry,
                        colors = ButtonDefaults.buttonColors(containerColor = CrimsonBright, contentColor = BoneText),
                        modifier = Modifier.height(50.dp).testTag("scare_retry_button")
                    ) {
                        Icon(Icons.Default.Replay, contentDescription = null)
                        Spacer(Modifier.width(6.dp))
                        Text("Reintentar Capítulo 1")
                    }
                    OutlinedButton(
                        onClick = onMenu,
                        border = BorderStroke(1.dp, BorderGlass),
                        modifier = Modifier.height(50.dp).testTag("scare_menu_button")
                    ) {
                        Text("Menú principal", color = BoneText)
                    }
                }
            }
        }
    }
}

@Composable
fun VictoryScreen(
    elapsedSeconds: Int,
    notesFound: Int,
    totalNotes: Int,
    onReturnToMenu: () -> Unit
) {
    BackHandler(onBack = onReturnToMenu)
    val preview = if (LocalInspectionMode.current) painterResource(R.drawable.img_menu_school_hall_1798134698664) else null
    val mm = elapsedSeconds / 60
    val ss = elapsedSeconds % 60

    Box(modifier = Modifier.fillMaxSize().background(VoidNight)) {
        AsyncImage(
            model = R.drawable.img_menu_school_hall_1798134698664,
            contentDescription = "Salida de la escuela al amanecer",
            placeholder = preview,
            error = preview,
            contentScale = ContentScale.Crop,
            alpha = 0.52f,
            modifier = Modifier.fillMaxSize()
        )
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        listOf(Color(0xFF0E1D24).copy(alpha = 0.72f), VoidNight.copy(alpha = 0.94f))
                    )
                )
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(32.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Surface(color = CctvGreen.copy(alpha = 0.18f), shape = RoundedCornerShape(8.dp), border = BorderStroke(1.dp, CctvGreen)) {
                Text(
                    "CAPÍTULO 1 COMPLETADO",
                    style = MaterialTheme.typography.labelSmall,
                    color = CctvGreen,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                )
            }
            Spacer(Modifier.height(10.dp))
            Text("¡ESCAPASTE DE LA ESCUELA!", style = MaterialTheme.typography.displayLarge, color = AmberKey)
            Spacer(Modifier.height(8.dp))
            Text(
                "Luisa abrió el candado principal con la llave de la Dirección y salió con vida.",
                style = MaterialTheme.typography.titleMedium,
                color = BoneText
            )
            Spacer(Modifier.height(20.dp))

            Row(horizontalArrangement = Arrangement.spacedBy(24.dp)) {
                Surface(color = SlateHall.copy(alpha = 0.85f), shape = RoundedCornerShape(12.dp), border = BorderStroke(1.dp, BorderGlass)) {
                    Column(modifier = Modifier.padding(horizontal = 20.dp, vertical = 12.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("TIEMPO", style = MaterialTheme.typography.labelSmall, color = FogText)
                        Text(String.format("%02d:%02d", mm, ss), style = MaterialTheme.typography.headlineMedium, color = AmberKey)
                    }
                }
                Surface(color = SlateHall.copy(alpha = 0.85f), shape = RoundedCornerShape(12.dp), border = BorderStroke(1.dp, BorderGlass)) {
                    Column(modifier = Modifier.padding(horizontal = 20.dp, vertical = 12.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("PISTAS", style = MaterialTheme.typography.labelSmall, color = FogText)
                        Text("$notesFound / $totalNotes", style = MaterialTheme.typography.headlineMedium, color = TealFlashlight)
                    }
                }
            }

            Spacer(Modifier.height(24.dp))

            Button(
                onClick = onReturnToMenu,
                colors = ButtonDefaults.buttonColors(containerColor = AmberKey, contentColor = VoidNight),
                modifier = Modifier.height(52.dp).testTag("victory_menu_button")
            ) {
                Text("VOLVER AL MENÚ (VER CAPÍTULO 2)", style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold))
            }
        }
    }
}
