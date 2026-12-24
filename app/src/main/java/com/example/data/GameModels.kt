package com.example.data

enum class GameScreen {
    MENU,
    CHAPTER_SELECT,
    SETTINGS,
    STORY_ARCHIVE,
    INTRO_STORY,
    GAMEPLAY,
    JUMP_SCARE,
    VICTORY
}

enum class GraphicsQuality(val label: String, val renderScale: Float, val fogDensity: Float) {
    LOW("Baja", 0.72f, 0.068f),
    MEDIUM("Media", 0.88f, 0.052f),
    HIGH("Alta", 1.0f, 0.044f);

    companion object {
        fun fromName(name: String): GraphicsQuality =
            entries.firstOrNull { it.name == name } ?: MEDIUM
    }
}

enum class DayPhase(val label: String) {
    DAY("DÍA"),
    AFTERNOON("TARDE"),
    DUSK("ATARDECER"),
    NIGHT("NOCHE")
}

enum class SchoolZone(val label: String, val shortLabel: String) {
    BATHROOM("Baño de Niñas", "Baños"),
    WEST_HALL("Pasillo Oeste", "Pasillo O."),
    CLASS_1A("Salón 1°A", "1°A"),
    CLASS_2B("Salón 2°B", "2°B"),
    COURTYARD("Patio Central", "Patio"),
    LIBRARY("Biblioteca", "Biblio"),
    CAFETERIA("Cafetería", "Cafetería"),
    EAST_HALL("Pasillo Este", "Pasillo E."),
    JANITOR("Conserjería", "Conserj."),
    PRINCIPAL("Dirección del Director", "Dirección"),
    ENTRANCE("Entrada Principal", "Entrada")
}

enum class CarrieBehavior {
    PATROL,
    MIMIC_LURE,
    INVESTIGATE_NOISE,
    HUNT,
    STALK_WAITING
}

enum class PhoneTab {
    CAMERAS,
    MESSAGES,
    MAP_NOTES
}

enum class ObjectiveStage {
    HIDE_AND_SURVIVE,
    FIND_PRINCIPAL_KEY,
    UNLOCK_ENTRANCE
}

enum class SpeakerRole(val displayName: String) {
    LUISA("Luisa"),
    CARRIE_MIMIC("¿Carrie?"),
    CARRIE_MONSTER("Carrie"),
    MATEO("Mateo"),
    SOFIA("Sofía"),
    DON_HECTOR("Don Héctor"),
    NARRATOR("Escuela Primaria")
}

data class DialogueEntry(
    val id: Long,
    val speaker: SpeakerRole,
    val text: String,
    val isTrap: Boolean = false,
    val isPhoneMessage: Boolean = false,
    val timestampLabel: String = "",
    val zoneHint: String? = null
)

data class StoryNote(
    val id: String,
    val title: String,
    val author: String,
    val locationLabel: String,
    val content: String,
    val isCollected: Boolean = false
)

data class CctvCameraDef(
    val id: Int,
    val code: String,
    val label: String,
    val zone: SchoolZone,
    val x: Float,
    val y: Float,
    val z: Float,
    val yawDeg: Float,
    val pitchDeg: Float
)

data class PlayerSettings(
    val fpsCap: Int = 60,
    val graphicsQuality: GraphicsQuality = GraphicsQuality.MEDIUM,
    val micEnabled: Boolean = true,
    val micSensitivity: Float = 0.62f,
    val lookSensitivity: Float = 0.72f,
    val atmosphereVolume: Float = 0.75f,
    val monsterVolume: Float = 0.85f,
    val voiceVolume: Float = 0.90f,
    val invertY: Boolean = false
)

data class ChapterProgress(
    val chapter1Completed: Boolean = false,
    val bestSurvivalSeconds: Int = 0,
    val totalEscapes: Int = 0,
    val totalScares: Int = 0,
    val hasSavedRun: Boolean = false,
    val savedX: Float = 4.2f,
    val savedZ: Float = 6.2f,
    val savedYaw: Float = 0f,
    val savedGameMinutes: Float = 14 * 60 + 30f, // 14:30
    val savedHasKey: Boolean = false,
    val savedStage: ObjectiveStage = ObjectiveStage.HIDE_AND_SURVIVE,
    val savedClueIds: String = ""
)

data class GameHudState(
    val dateLabel: String = "JUE 15 OCT",
    val timeLabel: String = "14:30",
    val dayPhase: DayPhase = DayPhase.AFTERNOON,
    val currentZone: SchoolZone = SchoolZone.BATHROOM,
    val objectiveStage: ObjectiveStage = ObjectiveStage.HIDE_AND_SURVIVE,
    val objectiveText: String = "Sobrevive en silencio hasta la salida (18:00) o busca la llave en Dirección",
    val hasMasterKey: Boolean = false,
    val isCrouching: Boolean = false,
    val isSprinting: Boolean = false,
    val isHidingInStall: Boolean = false,
    val flashlightOn: Boolean = true,
    val stamina: Float = 1f,
    val phoneBattery: Float = 1f,
    val micLevel: Float = 0f,
    val micDanger: Boolean = false,
    val micPermissionGranted: Boolean = false,
    val carrieDistance: Float = 28f,
    val carrieBehavior: CarrieBehavior = CarrieBehavior.PATROL,
    val interactPrompt: String? = null,
    val isPhoneOpen: Boolean = false,
    val phoneTab: PhoneTab = PhoneTab.CAMERAS,
    val activeCameraIndex: Int = 0,
    val cameraStaticLevel: Float = 0f,
    val activeSubtitle: DialogueEntry? = null,
    val unreadMessages: Int = 0,
    val isPaused: Boolean = false,
    val alertBanner: String? = null,
    val collectedNotesCount: Int = 0,
    val totalNotesCount: Int = 5,
    val playerX: Float = 4.2f,
    val playerZ: Float = 6.2f,
    val playerYaw: Float = 0f,
    val aiStatusText: String? = null,
    val aiErrorText: String? = null,
    val carrieSeenOnCam: Boolean = false,
    val elapsedRealSeconds: Int = 0,
    val deathReason: String = ""
)

data class WorldInteractable(
    val id: String,
    val label: String,
    val x: Float,
    val y: Float,
    val z: Float,
    val radius: Float = 2.0f,
    val type: InteractableType,
    var isOpen: Boolean = false,
    var isUsed: Boolean = false,
    val noteId: String? = null
)

enum class InteractableType {
    STALL_DOOR,
    SINK_FAUCET,
    LOCKER,
    BREAKER_BOX,
    NOTE,
    PRINCIPAL_KEY_DESK,
    MAIN_EXIT_DOOR,
    CLASSROOM_DOOR,
    BELL_SWITCH
}
