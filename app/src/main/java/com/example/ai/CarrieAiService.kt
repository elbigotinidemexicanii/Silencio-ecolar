package com.example.ai

import android.content.Context
import android.speech.tts.TextToSpeech
import android.util.Log
import com.example.data.DialogueEntry
import com.example.data.SchoolZone
import com.example.data.SpeakerRole
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withTimeout
import org.json.JSONObject
import java.util.Locale

private const val TAG = "CarrieAiService"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L

private val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_SERVER_ERROR_PHRASES = listOf(
    "unavailable",
    "overloaded",
    "high demand",
    "resource exhausted",
    "resource_exhausted",
    "quota",
    "rate limit",
    "too many requests",
    "deadline exceeded",
)

data class AiMindGameResult(
    val speaker: SpeakerRole,
    val message: String,
    val isTrap: Boolean,
    val targetZoneHint: String,
    val behaviorHint: String // "LURE" | "TAUNT" | "SPOOF_FRIEND"
)

/**
 * Integrates Firebase AI Logic (Gemini) for Carrie's psychological mind games,
 * deceptive schoolgirl mimic dialogue, and classmate story messages,
 * plus Android TextToSpeech with pitch/rate modulation for character voices.
 */
class CarrieAiService(context: Context) : TextToSpeech.OnInitListener {
    private var tts: TextToSpeech? = runCatching { TextToSpeech(context.applicationContext, this) }.getOrNull()
    private var ttsReady: Boolean = false

    @Volatile var voiceVolume: Float = 0.90f

    override fun onInit(status: Int) {
        if (status == TextToSpeech.SUCCESS) {
            val esMx = Locale("es", "MX")
            val es = Locale("es", "ES")
            val result = tts?.setLanguage(esMx) ?: TextToSpeech.LANG_MISSING_DATA
            if (result == TextToSpeech.LANG_MISSING_DATA || result == TextToSpeech.LANG_NOT_SUPPORTED) {
                tts?.setLanguage(es)
            }
            ttsReady = true
        } else {
            Log.w(TAG, "TextToSpeech failed to initialize with status=$status")
        }
    }

    private val mindGameSchema = Schema.obj(
        properties = mapOf(
            "speakerMode" to Schema.enumeration(
                values = listOf("CARRIE_MIMIC", "CARRIE_MONSTER", "MATEO", "SOFIA"),
                description = "Quién habla: CARRIE_MIMIC finge ser niña pidiendo ayuda, CARRIE_MONSTER susurra amenaza, MATEO/SOFIA ayudan de verdad."
            ),
            "line" to Schema.string(
                description = "Una sola frase corta en español natural (máximo 18 palabras), inquietante y apropiada PG-13 sin gore."
            ),
            "isTrap" to Schema.boolean(
                description = "true si Carrie está engañando a Luisa para que salga o haga ruido."
            ),
            "zoneHint" to Schema.string(
                description = "Nombre corto del lugar de la escuela mencionado."
            )
        )
    )

    private val systemPrompt = content {
        text(
            "Eres el director narrativo de 'Silencio Escolar', un juego de terror psicológico PG-13 (sin sangre ni violencia gráfica) ambientado en una primaria en México/Latinoamérica. " +
                "La protagonista se llama Luisa y se esconde en el baño de niñas porque su compañera Carrie se transformó en una entidad oscura que escucha cualquier ruido. " +
                "Otros compañeros son Mateo (en la Biblioteca) y Sofía (cerca de los salones), y el conserje es Don Héctor. " +
                "Cuando Carrie finge voz de niña (CARRIE_MIMIC), habla tierna y asustada para engañar a Luisa y atraerla a una trampa. " +
                "Cuando Carrie revela su voz monstruosa (CARRIE_MONSTER), susurra que escucha su respiración o le pregunta por qué se esconde. " +
                "Responde estrictamente según el esquema JSON en español."
        )
    }

    private fun buildConfig(level: ThinkingLevel) = generationConfig {
        responseMimeType = "application/json"
        responseSchema = mindGameSchema
        maxOutputTokens = 4096
        thinkingConfig = thinkingConfig {
            thinkingLevel = level
        }
    }

    private val primaryModel: GenerativeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-4-hydrogen",
            generationConfig = buildConfig(ThinkingLevel.LOW),
            systemInstruction = systemPrompt
        )
    }

    private val fallbackModel: GenerativeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.5-flash-lite",
            generationConfig = buildConfig(ThinkingLevel.MINIMAL),
            systemInstruction = systemPrompt
        )
    }

    private fun isTransientAiFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) return true
        if (e is ServerException) {
            val message = e.message.orEmpty().lowercase()
            if ("app check" in message || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message)) {
                return false
            }
            return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message) ||
                TRANSIENT_SERVER_ERROR_PHRASES.any { it in message }
        }
        return false
    }

    private suspend fun <T> runWithFallback(block: suspend (GenerativeModel) -> T): T {
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { block(primaryModel) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary Gemini model timed out after ${PRIMARY_TIMEOUT_MS}ms; falling back", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) throw e
            Log.w(TAG, "Primary Gemini model transient error; falling back", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallbackModel) }
    }

    /**
     * Generates a fresh AI psychological line tailored to Luisa's current location, time, and objective.
     * Transparently propagates errors so ViewModel can report them cleanly.
     */
    suspend fun generateMindGameLine(
        luisaZone: SchoolZone,
        carrieZone: SchoolZone,
        timeLabel: String,
        hasKey: Boolean,
        micSpike: Boolean,
        forceTrap: Boolean
    ): AiMindGameResult {
        val prompt = buildString {
            append("Hora en la escuela: $timeLabel. ")
            append("Luisa está en: ${luisaZone.label}. ")
            append("Carrie ronda por: ${carrieZone.label}. ")
            append(if (hasKey) "Luisa ya tiene la llave de la dirección. " else "Luisa aún busca la llave en la Dirección. ")
            if (micSpike) {
                append("ACABA DE HACER UN RUIDO FUERTE con el micrófono. Genera una respuesta de CARRIE_MONSTER inquietante.")
            } else if (forceTrap) {
                append("Genera un engaño de CARRIE_MIMIC usando voz dulce de niña fingiendo necesitar ayuda para atraer a Luisa hacia una trampa.")
            } else {
                append("Elige entre un mensaje de trampa de CARRIE_MIMIC, un susurro de CARRIE_MONSTER o un mensaje breve de Mateo/Sofía.")
            }
        }

        val rawJson = runWithFallback { model ->
            val buffer = StringBuilder()
            model.generateContentStream(prompt).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) {
                    buffer.append(delta)
                }
            }
            buffer.toString()
        }

        if (rawJson.isBlank()) {
            throw IllegalStateException("El modelo IA devolvió una respuesta vacía.")
        }

        val obj = JSONObject(rawJson)
        val speakerMode = obj.optString("speakerMode", "CARRIE_MIMIC")
        val line = obj.optString("line").ifBlank { throw IllegalStateException("Respuesta IA sin texto.") }
        val isTrap = obj.optBoolean("isTrap", speakerMode == "CARRIE_MIMIC")
        val zoneHint = obj.optString("zoneHint", carrieZone.shortLabel)

        val speaker = when (speakerMode) {
            "CARRIE_MONSTER" -> SpeakerRole.CARRIE_MONSTER
            "MATEO" -> SpeakerRole.MATEO
            "SOFIA" -> SpeakerRole.SOFIA
            else -> SpeakerRole.CARRIE_MIMIC
        }

        return AiMindGameResult(
            speaker = speaker,
            message = line,
            isTrap = isTrap,
            targetZoneHint = zoneHint,
            behaviorHint = when {
                speaker == SpeakerRole.CARRIE_MIMIC -> "LURE"
                speaker == SpeakerRole.CARRIE_MONSTER -> "TAUNT"
                else -> "SPOOF_FRIEND"
            }
        )
    }

    fun speakDialogue(entry: DialogueEntry) {
        if (!ttsReady || voiceVolume <= 0.02f) return
        val params = android.os.Bundle().apply {
            putFloat(TextToSpeech.Engine.KEY_PARAM_VOLUME, voiceVolume.coerceIn(0f, 1f))
        }
        when (entry.speaker) {
            SpeakerRole.CARRIE_MIMIC -> {
                // Deceptively sweet childlike high pitch, slightly too slow
                tts?.setPitch(1.48f)
                tts?.setSpeechRate(0.86f)
            }
            SpeakerRole.CARRIE_MONSTER -> {
                // Deep eerie monster pitch, slow and ominous
                tts?.setPitch(0.52f)
                tts?.setSpeechRate(0.72f)
            }
            SpeakerRole.LUISA -> {
                tts?.setPitch(1.22f)
                tts?.setSpeechRate(0.98f)
            }
            SpeakerRole.SOFIA -> {
                tts?.setPitch(1.28f)
                tts?.setSpeechRate(1.06f)
            }
            SpeakerRole.MATEO -> {
                tts?.setPitch(1.05f)
                tts?.setSpeechRate(1.10f)
            }
            SpeakerRole.DON_HECTOR -> {
                tts?.setPitch(0.78f)
                tts?.setSpeechRate(0.90f)
            }
            SpeakerRole.NARRATOR -> {
                tts?.setPitch(0.88f)
                tts?.setSpeechRate(0.92f)
            }
        }
        runCatching {
            tts?.speak(entry.text, TextToSpeech.QUEUE_FLUSH, params, "dlg_${entry.id}")
        }
    }

    fun stopSpeaking() {
        runCatching { tts?.stop() }
    }

    fun release() {
        runCatching {
            tts?.stop()
            tts?.shutdown()
        }
        tts = null
    }
}
