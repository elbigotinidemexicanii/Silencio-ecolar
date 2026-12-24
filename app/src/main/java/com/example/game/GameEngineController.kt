package com.example.game

import com.example.data.CarrieBehavior
import com.example.data.DayPhase
import com.example.data.InteractableType
import com.example.data.ObjectiveStage
import com.example.data.SchoolZone
import com.example.data.StoryNote
import com.example.data.WorldInteractable
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin
import kotlin.random.Random

/**
 * Pure simulation state updated cleanly every frame by the game loop.
 * Decouples GL rendering, Compose UI, audio, and AI logic cleanly with zero thread races.
 */
class GameWorldState {
    // Player (Luisa)
    @Volatile var playerX = 4.2f
    @Volatile var playerZ = 6.2f
    @Volatile var playerYaw = 15f // degrees, 0 = looking -Z (north)
    @Volatile var playerPitch = -4f
    @Volatile var isCrouching = false
    @Volatile var isSprinting = false
    @Volatile var isHidingInStall = false
    @Volatile var flashlightOn = true
    @Volatile var stamina = 1.0f
    @Volatile var phoneBattery = 1.0f
    @Volatile var headBobPhase = 0f

    // Monster (Carrie)
    @Volatile var carrieX = 39.0f
    @Volatile var carrieZ = 14.0f
    @Volatile var carrieYaw = 180f
    @Volatile var carrieBehavior = CarrieBehavior.PATROL
    @Volatile var carrieAnimPhase = 0f
    @Volatile var carrieTargetX = 30.0f
    @Volatile var carrieTargetZ = 14.0f
    @Volatile var carrieWaypointIndex = 0
    @Volatile var carrieStateTimer = 0f
    @Volatile var breakerDistractionTimer = 0f

    // Time of Day: starts 14:30 (870 min), dismissal/night ~18:00 (1080 min)
    // Advances ~1 game minute per real second (3.5 real minutes to reach 18:00, or faster if key taken!)
    @Volatile var gameMinutes = 14f * 60f + 30f
    @Volatile var elapsedRealSeconds = 0f

    // World interactables & progression
    val interactables: List<WorldInteractable> = SchoolMap.initialInteractables()
    val notes: MutableList<StoryNote> = SchoolMap.initialNotes().toMutableList()
    @Volatile var hasMasterKey = false
    @Volatile var objectiveStage = ObjectiveStage.HIDE_AND_SURVIVE
    @Volatile var lightsFlickerOut = false

    // Camera mode (when phone CCTV is open)
    @Volatile var cctvActive = false
    @Volatile var activeCameraIndex = 0

    // Unified inputs (touch / gamepad / keyboard / mouse)
    @Volatile var moveForward = 0f // -1..1
    @Volatile var moveRight = 0f   // -1..1
    @Volatile var lookDeltaYaw = 0f
    @Volatile var lookDeltaPitch = 0f
    @Volatile var sprintHeld = false

    // Callbacks triggered by simulation events
    var onFootstep: ((Boolean) -> Unit)? = null
    var onCaughtJumpScare: ((String) -> Unit)? = null
    var onVictory: (() -> Unit)? = null
    var onAlert: ((String) -> Unit)? = null
    var onKeyCollected: (() -> Unit)? = null
    var onNoteCollected: ((StoryNote) -> Unit)? = null
    var onDoorSound: (() -> Unit)? = null
    var onBellSound: (() -> Unit)? = null
    var onDismissalBell: (() -> Unit)? = null

    private var stepAccumulator = 0f
    private var dismissalBellFired = false
    private var lastNoiseTriggerTime = 0f

    fun resetNewRun() {
        playerX = 4.2f
        playerZ = 6.2f
        playerYaw = 148f // looking toward bathroom door & mirror
        playerPitch = -3f
        isCrouching = true
        isSprinting = false
        isHidingInStall = false
        flashlightOn = true
        stamina = 1.0f
        phoneBattery = 1.0f
        carrieX = 39.0f
        carrieZ = 14.0f
        carrieYaw = -90f
        carrieBehavior = CarrieBehavior.PATROL
        carrieWaypointIndex = 2
        carrieTargetX = 30.0f
        carrieTargetZ = 14.0f
        carrieStateTimer = 6f
        breakerDistractionTimer = 0f
        gameMinutes = 14f * 60f + 30f
        elapsedRealSeconds = 0f
        hasMasterKey = false
        objectiveStage = ObjectiveStage.HIDE_AND_SURVIVE
        lightsFlickerOut = false
        cctvActive = false
        dismissalBellFired = false
        lastNoiseTriggerTime = -10f
        interactables.forEach {
            it.isUsed = false
            it.isOpen = (it.id == "stall_1")
        }
        notes.clear()
        notes.addAll(SchoolMap.initialNotes())
    }

    fun restoreRun(
        x: Float,
        z: Float,
        yaw: Float,
        minutes: Float,
        hasKey: Boolean,
        stage: ObjectiveStage,
        clueCsv: String
    ) {
        resetNewRun()
        if (!SchoolMap.collides(x, z)) {
            playerX = x
            playerZ = z
        }
        playerYaw = yaw
        gameMinutes = minutes.coerceIn(14f * 60f + 30f, 19f * 60f)
        hasMasterKey = hasKey
        objectiveStage = stage
        val ids = clueCsv.split(",").filter { it.isNotBlank() }.toSet()
        for (i in notes.indices) {
            if (notes[i].id in ids) notes[i] = notes[i].copy(isCollected = true)
        }
        if (hasKey) {
            interactables.firstOrNull { it.type == InteractableType.PRINCIPAL_KEY_DESK }?.isUsed = true
        }
    }

    fun currentDayPhase(): DayPhase = when {
        gameMinutes < 15f * 60f + 45f -> DayPhase.DAY
        gameMinutes < 16f * 60f + 55f -> DayPhase.AFTERNOON
        gameMinutes < 17f * 60f + 45f -> DayPhase.DUSK
        else -> DayPhase.NIGHT
    }

    fun formattedTime(): String {
        val total = gameMinutes.toInt() % (24 * 60)
        val hh = total / 60
        val mm = total % 60
        return String.format("%02d:%02d", hh, mm)
    }

    fun currentZone(): SchoolZone = SchoolMap.zoneAt(playerX, playerZ)
    fun carrieZone(): SchoolZone = SchoolMap.zoneAt(carrieX, carrieZ)
    fun carrieDistance(): Float = hypot(carrieX - playerX, carrieZ - playerZ)

    fun notifyNoiseEvent(x: Float, z: Float, fromMic: Boolean) {
        if (elapsedRealSeconds - lastNoiseTriggerTime < 2.2f) return
        lastNoiseTriggerTime = elapsedRealSeconds
        carrieTargetX = x
        carrieTargetZ = z
        carrieBehavior = if (fromMic) CarrieBehavior.HUNT else CarrieBehavior.INVESTIGATE_NOISE
        carrieStateTimer = if (fromMic) 14f else 10f
        if (fromMic) {
            onAlert?.invoke("¡Carrie escuchó tu voz!")
        }
    }

    fun nearestInteractable(): WorldInteractable? {
        var best: WorldInteractable? = null
        var bestDist = Float.MAX_VALUE
        for (it in interactables) {
            if (it.type == InteractableType.PRINCIPAL_KEY_DESK && hasMasterKey) continue
            if (it.type == InteractableType.NOTE && notes.firstOrNull { n -> n.id == it.noteId }?.isCollected == true) continue
            val d = hypot(it.x - playerX, it.z - playerZ)
            if (d <= it.radius && d < bestDist) {
                bestDist = d
                best = it
            }
        }
        return best
    }

    fun triggerInteract(): String? {
        val target = nearestInteractable() ?: return null
        return when (target.type) {
            InteractableType.STALL_DOOR -> {
                target.isOpen = !target.isOpen
                isHidingInStall = !target.isOpen && playerZ < 5.0f && playerX < 9.5f
                if (isHidingInStall) isCrouching = true
                onDoorSound?.invoke()
                if (target.isOpen) "Saliste del cubículo" else "Te escondiste en el cubículo"
            }
            InteractableType.LOCKER -> {
                target.isOpen = !target.isOpen
                isHidingInStall = !target.isOpen
                if (isHidingInStall) isCrouching = true
                onDoorSound?.invoke()
                if (target.isOpen) "Saliste del casillero" else "Escondida dentro del casillero"
            }
            InteractableType.SINK_FAUCET -> {
                target.isOpen = !target.isOpen
                onDoorSound?.invoke()
                notifyNoiseEvent(target.x, target.z, fromMic = false)
                "Abriste la llave del agua (distracción)"
            }
            InteractableType.BREAKER_BOX -> {
                lightsFlickerOut = !lightsFlickerOut
                breakerDistractionTimer = 11f
                onDoorSound?.invoke()
                notifyNoiseEvent(target.x, target.z, fromMic = false)
                "¡Cortaste la luz! Carrie va hacia Conserjería"
            }
            InteractableType.BELL_SWITCH -> {
                onBellSound?.invoke()
                notifyNoiseEvent(target.x, target.z, fromMic = false)
                "¡Timbre activado! Carrie corre hacia la Cafetería"
            }
            InteractableType.NOTE -> {
                val idx = notes.indexOfFirst { it.id == target.noteId }
                if (idx >= 0) {
                    val updated = notes[idx].copy(isCollected = true)
                    notes[idx] = updated
                    onNoteCollected?.invoke(updated)
                    "Nota guardada: ${updated.title}"
                } else null
            }
            InteractableType.PRINCIPAL_KEY_DESK -> {
                if (!hasMasterKey) {
                    hasMasterKey = true
                    target.isUsed = true
                    objectiveStage = ObjectiveStage.UNLOCK_ENTRANCE
                    onKeyCollected?.invoke()
                    onAlert?.invoke("¡Obtuviste la Llave Principal! Ve a la Entrada")
                    "¡Llave Principal recogida!"
                } else null
            }
            InteractableType.MAIN_EXIT_DOOR -> {
                if (hasMasterKey) {
                    onVictory?.invoke()
                    "¡Abriendo la puerta principal!"
                } else {
                    objectiveStage = ObjectiveStage.FIND_PRINCIPAL_KEY
                    onDoorSound?.invoke()
                    onAlert?.invoke("Cerrada con candado. La llave está en la Dirección.")
                    "Cerrada: busca la llave en la Dirección"
                }
            }
            InteractableType.CLASSROOM_DOOR -> {
                target.isOpen = !target.isOpen
                onDoorSound?.invoke()
                null
            }
        }
    }

    fun step(dtRaw: Float) {
        val dt = dtRaw.coerceIn(0.001f, 0.05f)
        elapsedRealSeconds += dt

        // Advance school clock: ~1.15 game minutes per real second (14:30 -> 18:00 in ~3 min)
        gameMinutes += dt * 1.15f
        if (!dismissalBellFired && gameMinutes >= 18f * 60f) {
            dismissalBellFired = true
            if (!hasMasterKey) {
                objectiveStage = ObjectiveStage.FIND_PRINCIPAL_KEY
            }
            onDismissalBell?.invoke()
            onAlert?.invoke("18:00 — ¡Hora de salida! Busca la llave en la Dirección y escapa.")
        }

        // Camera look (touch drag / right stick / mouse)
        playerYaw = (playerYaw + lookDeltaYaw) % 360f
        playerPitch = (playerPitch + lookDeltaPitch).coerceIn(-55f, 55f)
        lookDeltaYaw = 0f
        lookDeltaPitch = 0f

        // Drain/recharge phone battery subtly
        if (cctvActive) {
            phoneBattery = (phoneBattery - dt * 0.0045f).coerceAtLeast(0.12f)
        } else {
            phoneBattery = (phoneBattery + dt * 0.002f).coerceAtMost(1f)
        }

        // Player movement (allow looking around inside phone, slow walk)
        val rawMag = hypot(moveForward, moveRight)
        val moving = rawMag > 0.08f
        isSprinting = moving && sprintHeld && !isCrouching && !cctvActive && stamina > 0.06f

        if (isSprinting) {
            stamina = (stamina - dt * 0.24f).coerceAtLeast(0f)
        } else {
            stamina = (stamina + dt * 0.16f).coerceAtMost(1f)
        }

        val speed = when {
            isHidingInStall -> 0f
            cctvActive -> 1.1f
            isCrouching -> 1.65f
            isSprinting -> 5.1f
            else -> 3.05f
        }

        if (moving && speed > 0f) {
            isHidingInStall = false
            val rad = Math.toRadians(playerYaw.toDouble())
            val fwdX = sin(rad).toFloat()
            val fwdZ = -cos(rad).toFloat()
            val rightX = cos(rad).toFloat()
            val rightZ = sin(rad).toFloat()

            val norm = rawMag.coerceAtLeast(1f)
            val dx = (fwdX * (moveForward / norm) + rightX * (moveRight / norm)) * speed * dt
            val dz = (fwdZ * (moveForward / norm) + rightZ * (moveRight / norm)) * speed * dt

            // Slide collision independently on X and Z
            val nextX = playerX + dx
            if (!SchoolMap.collides(nextX, playerZ)) playerX = nextX
            val nextZ = playerZ + dz
            if (!SchoolMap.collides(playerX, nextZ)) playerZ = nextZ

            val bobRate = if (isSprinting) 13.5f else if (isCrouching) 5.5f else 8.8f
            headBobPhase += dt * bobRate
            stepAccumulator += dt * (if (isSprinting) 2.9f else if (isCrouching) 1.0f else 1.8f)
            if (stepAccumulator >= 1f) {
                stepAccumulator = 0f
                onFootstep?.invoke(isSprinting)
                // Sprinting generates noise Carrie can hear if close!
                if (isSprinting && carrieDistance() < 12f) {
                    notifyNoiseEvent(playerX, playerZ, fromMic = false)
                }
            }
        } else {
            headBobPhase *= 0.9f
        }

        // === CARRIE AI UPDATE ===
        if (breakerDistractionTimer > 0f) {
            breakerDistractionTimer -= dt
            if (breakerDistractionTimer <= 0f) lightsFlickerOut = false
        }

        val distToLuisa = carrieDistance()
        val hasLos = SchoolMap.hasLineOfSight(carrieX, carrieZ, playerX, playerZ)
        val seeRange = if (isHidingInStall) 1.2f else if (flashlightOn) 11.5f else 6.8f
        if (hasLos && distToLuisa < seeRange && !isHidingInStall) {
            carrieBehavior = CarrieBehavior.HUNT
            carrieTargetX = playerX
            carrieTargetZ = playerZ
            carrieStateTimer = 7.5f
        }

        carrieStateTimer -= dt
        when (carrieBehavior) {
            CarrieBehavior.PATROL -> {
                val wp = SchoolMap.patrolWaypoints[carrieWaypointIndex]
                carrieTargetX = wp.first
                carrieTargetZ = wp.second
                if (hypot(carrieX - wp.first, carrieZ - wp.second) < 1.3f) {
                    carrieWaypointIndex = (carrieWaypointIndex + 1 + Random.nextInt(3)) % SchoolMap.patrolWaypoints.size
                    if (Random.nextFloat() < 0.25f) {
                        carrieBehavior = CarrieBehavior.MIMIC_LURE
                        carrieStateTimer = 8f
                    }
                }
            }
            CarrieBehavior.MIMIC_LURE -> {
                // Slowly stalks closer toward nearby hallway and pretends to cry
                if (carrieStateTimer <= 0f) {
                    carrieBehavior = CarrieBehavior.PATROL
                }
            }
            CarrieBehavior.INVESTIGATE_NOISE -> {
                if (hypot(carrieX - carrieTargetX, carrieZ - carrieTargetZ) < 1.4f || carrieStateTimer <= 0f) {
                    carrieBehavior = CarrieBehavior.PATROL
                }
            }
            CarrieBehavior.HUNT -> {
                if (carrieStateTimer <= 0f) {
                    carrieBehavior = CarrieBehavior.PATROL
                } else if (hasLos && !isHidingInStall) {
                    carrieTargetX = playerX
                    carrieTargetZ = playerZ
                }
            }
            CarrieBehavior.STALK_WAITING -> {
                if (carrieStateTimer <= 0f) carrieBehavior = CarrieBehavior.PATROL
            }
        }

        // Faster at night for escalating tension!
        val nightSpeedBoost = if (currentDayPhase() == DayPhase.NIGHT) 1.24f else 1.0f
        val carrieSpeed = when (carrieBehavior) {
            CarrieBehavior.HUNT -> 3.85f * nightSpeedBoost
            CarrieBehavior.INVESTIGATE_NOISE -> 2.95f * nightSpeedBoost
            CarrieBehavior.MIMIC_LURE -> 2.1f
            CarrieBehavior.STALK_WAITING -> 0.5f
            CarrieBehavior.PATROL -> 2.05f * nightSpeedBoost
        }

        val (stepX, stepZ) = SchoolMap.findNextStep(carrieX, carrieZ, carrieTargetX, carrieTargetZ)
        val vx = stepX - carrieX
        val vz = stepZ - carrieZ
        val vLen = hypot(vx, vz)
        if (vLen > 0.1f) {
            val nx = vx / vLen
            val nz = vz / vLen
            carrieX += nx * carrieSpeed * dt
            carrieZ += nz * carrieSpeed * dt
            carrieYaw = Math.toDegrees(atan2(nx.toDouble(), -nz.toDouble())).toFloat()
            carrieAnimPhase += dt * (carrieSpeed * 2.2f)
        } else {
            carrieAnimPhase += dt * 1.4f
        }

        // Catch check -> Jump Scare!
        val catchDist = if (isHidingInStall) 0.9f else 1.52f
        if (distToLuisa < catchDist && carrieBehavior != CarrieBehavior.STALK_WAITING) {
            val reason = if (elapsedRealSeconds - lastNoiseTriggerTime < 4.5f) {
                "Carrie escuchó tu ruido y te encontró en ${currentZone().label}."
            } else {
                "Carrie te atrapó en ${currentZone().label}."
            }
            onCaughtJumpScare?.invoke(reason)
        }
    }
}
