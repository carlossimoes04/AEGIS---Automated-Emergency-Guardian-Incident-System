package cmov.grupo16.aegis.feature_jarvis.data.repository

import cmov.grupo16.aegis.core.network.NetworkResult
import cmov.grupo16.aegis.core.network.NvidiaApiService
import cmov.grupo16.aegis.core.network.dto.NvidiaChatRequest
import cmov.grupo16.aegis.core.network.dto.NvidiaMessage
import cmov.grupo16.aegis.core.network.dto.extractCleanJson
import cmov.grupo16.aegis.di.AppContainer
import cmov.grupo16.aegis.feature_jarvis.domain.model.JarvisAction
import cmov.grupo16.aegis.feature_jarvis.domain.model.JarvisCommand
import cmov.grupo16.aegis.feature_jarvis.domain.repository.JarvisRepository
import com.google.gson.Gson
import com.google.gson.annotations.SerializedName
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class JarvisRepositoryImpl(
    private val nvidiaApiService: NvidiaApiService = AppContainer.nvidiaApiService,
    private val gson: Gson = AppContainer.gson
) : JarvisRepository {

    private data class JarvisAiDto(
        val action: String? = null,
        val reply: String? = null,
        @SerializedName("report_type")
        val reportType: String? = null,
        @SerializedName("report_description")
        val reportDescription: String? = null
    )

    override suspend fun processVoiceCommand(
        userText: String,
        appContextSummary: String
    ): NetworkResult<JarvisCommand> = withContext(Dispatchers.IO) {
        try {
            val userPayload = """
                LIVE APP CONTEXT:
                $appContextSummary

                AGENT VOICE COMMAND:
                "$userText"
            """.trimIndent()

            val request = NvidiaChatRequest(
                model = AEGIS_MODEL,
                messages = listOf(
                    NvidiaMessage(role = "system", content = SYSTEM_PROMPT),
                    NvidiaMessage(role = "user", content = userPayload)
                ),
                maxTokens = 256,
                temperature = 0.2
            )

            val response = nvidiaApiService.createChatCompletion(request)
            val rawContent = response.choices.firstOrNull()?.message?.content?.trim()
                ?: return@withContext NetworkResult.Error("A.E.G.I.S. did not return a response.")

            val command = parseCommandSafely(rawContent)
            NetworkResult.Success(command)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            NetworkResult.Error(
                message = e.message ?: "Failed to contact A.E.G.I.S. AI.",
                exception = e
            )
        }
    }

    private fun parseCommandSafely(rawContent: String): JarvisCommand {
        return try {
            val cleanJson = rawContent.extractCleanJson()
            val dto = gson.fromJson(cleanJson, JarvisAiDto::class.java)
            JarvisCommand(
                action = JarvisAction.fromString(dto?.action),
                reply = dto?.reply?.takeIf { it.isNotBlank() }
                    ?: "Command acknowledged, Agent.",
                reportType = dto?.reportType?.takeIf { it.isNotBlank() },
                reportDescription = dto?.reportDescription?.takeIf { it.isNotBlank() }
            )
        } catch (_: Exception) {
            // Fallback seguro caso o modelo responda em texto simples
            JarvisCommand(
                action = JarvisAction.CHAT_ONLY,
                reply = rawContent
            )
        }
    }

    private companion object {
        const val AEGIS_MODEL = "nvidia/nemotron-3.5-super-vl-120b-a12b"

        const val SYSTEM_PROMPT = """
            You are A.E.G.I.S., a tactical S.H.I.E.L.D. AI voice assistant integrated into an Android emergency radar app.
            Interpret the agent's voice command using the LIVE APP CONTEXT provided.
            Choose ONE exact action from this list:
            - "OPEN_SCANNER": user wants to open the camera or scan/identify a villain.
            - "OPEN_MAP": user wants to see the map or danger zones.
            - "OPEN_REPORT": user wants to open the incident report form (optionally extract "report_type" and "report_description" if they mentioned a villain or incident).
            - "OPEN_PROFILE": user wants to open profile, settings, or logout.
            - "NEAREST_THREAT": user asks about nearby threats, danger zones, or if they are safe (use the real distances/names from LIVE APP CONTEXT in your reply!).
            - "EMERGENCY_REPORT": user explicitly asks to send an immediate emergency alert / help right now at their location.
            - "MARK_RESOLVED": user says the nearest threat is resolved / neutralized / over.
            - "CHAT_ONLY": any other question (e.g., about Marvel villains, safety tips, greetings).

            Keep "reply" concise (1 or 2 short sentences, natural for Text-to-Speech, calm tactical tone, in English).
            Respond strictly with a single valid JSON object and nothing else:
            {"action": "ACTION_NAME", "reply": "Short spoken reply", "report_type": null, "report_description": null}
        """
    }
}