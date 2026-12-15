package cmov.grupo16.aegis.feature_scanner.data.repository

import android.graphics.Bitmap
import cmov.grupo16.aegis.core.model.Villain
import cmov.grupo16.aegis.core.network.NetworkResult
import cmov.grupo16.aegis.core.network.NvidiaApiService
import cmov.grupo16.aegis.core.network.dto.NvidiaChatRequest
import cmov.grupo16.aegis.core.network.dto.NvidiaContentPart
import cmov.grupo16.aegis.core.network.dto.NvidiaImageUrl
import cmov.grupo16.aegis.core.network.dto.NvidiaMessage
import cmov.grupo16.aegis.core.network.dto.NvidiaVillainResult
import cmov.grupo16.aegis.core.network.dto.extractCleanJson
import cmov.grupo16.aegis.di.AppContainer
import cmov.grupo16.aegis.feature_scanner.data.remote.FandomApiService
import cmov.grupo16.aegis.feature_scanner.data.util.ImageUtils
import cmov.grupo16.aegis.feature_scanner.domain.repository.VillainDetectionRepository
import com.google.gson.Gson
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import retrofit2.HttpException

class VillainDetectionRepositoryImpl(
    private val nvidiaApiService: NvidiaApiService = AppContainer.nvidiaApiService,
    private val fandomApiService: FandomApiService = AppContainer.fandomApiService,
    private val gson: Gson = AppContainer.gson
) : VillainDetectionRepository {

    private data class FandomLookup(
        val imageUrl: String?,
        val isHeroOnly: Boolean
    )

    override suspend fun detectVillain(
        bitmap: Bitmap,
        rotationDegrees: Int
    ): NetworkResult<Villain> = withContext(Dispatchers.IO) {
        try {
            // resize, rotate and encode image to Base64 data URL
            val base64DataUrl = ImageUtils.bitmapToBase64DataUrl(
                bitmap = bitmap,
                rotationDegrees = rotationDegrees
            )

            // first try at NVIDIA NIM
            var aiResult = askNvidia(base64DataUrl, rejectedHero = null)
                ?: return@withContext NetworkResult.Error("Could not parse villain data.")

            // fetches the image + categories in marvel-movies.fandom.com
            var fandomLookup = fetchFandomLookup(aiResult.villain)

            // if the fandom confirms it's a hero (it's not in Category:Villains) = 1 retry
            if (fandomLookup.isHeroOnly) {
                val retryResult = askNvidia(base64DataUrl, rejectedHero = aiResult.villain)
                if (retryResult != null) {
                    aiResult = retryResult
                    fandomLookup = fetchFandomLookup(aiResult.villain)
                }
            }

            NetworkResult.Success(
                Villain(
                    name = aiResult.villain,
                    officialImageUrl = fandomLookup.imageUrl,
                    threatLevel = aiResult.threatLevel.coerceIn(1, 5)
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            NetworkResult.Error(
                message = e.message ?: "Failed to analyze threat.",
                exception = e
            )
        }
    }

    private suspend fun askNvidia(
        base64DataUrl: String,
        rejectedHero: String?
    ): NvidiaVillainResult? {
        val userPrompt = if (rejectedHero != null) {
            "CORRECTION: \"$rejectedHero\" is a HERO, NOT a villain! Look again at the person's facial and body traits and pick a TRUE Marvel movie VILLAIN from Category:Villains instead."
        } else {
            "Carefully analyze this person's facial features, hair, build, expression, and clothing, and match them to the closest Marvel movie VILLAIN."
        }

        val messages = listOf(
            NvidiaMessage(role = "system", content = SYSTEM_PROMPT),
            NvidiaMessage(
                role = "user",
                content = listOf(
                    NvidiaContentPart(type = "text", text = userPrompt),
                    NvidiaContentPart(
                        type = "image_url",
                        imageUrl = NvidiaImageUrl(url = base64DataUrl)
                    )
                )
            )
        )

        var lastError: Exception? = null
        var responseContent: String? = null

        for (modelId in VISION_MODELS) {
            try {
                val isNemotron = modelId.startsWith("nvidia/nemotron")
                val response = nvidiaApiService.createChatCompletion(
                    NvidiaChatRequest(
                        model = modelId,
                        messages = messages,
                        chatTemplateKwargs = if (isNemotron) mapOf("enable_thinking" to false) else null
                    )
                )
                val content = response.choices.firstOrNull()?.message?.content
                if (!content.isNullOrBlank()) {
                    responseContent = content
                    break
                }
            } catch (e: HttpException) {
                lastError = e
                if (e.code() !in listOf(404, 410, 429, 500, 502, 503, 504)) {
                    throw e
                }
                // Tenta o próximo modelo da lista automaticamente
            }
        }

        val rawContent = responseContent
            ?: throw (lastError ?: IllegalStateException("No vision model returned a response."))
        val cleanJson = rawContent.extractCleanJson()
        return gson.fromJson(cleanJson, NvidiaVillainResult::class.java)
    }

    private suspend fun fetchFandomLookup(villainName: String): FandomLookup {
        return try {
            val normalizedTitle = villainName.trim().replace(" ", "_")
            if (normalizedTitle.isBlank()) return FandomLookup(null, isHeroOnly = false)

            val fandomResponse = fandomApiService.getVillainPageImage(title = normalizedTitle)
            val page = fandomResponse.query?.pages?.values?.firstOrNull()
            val imageUrl = page?.thumbnail?.source

            val categories = page?.categories.orEmpty().mapNotNull { it.title?.lowercase() }
            val hasVillainCategory = categories.any {
                it.contains("villain") || it.contains("antagonist")
            }
            val hasHeroCategory = categories.any {
                it.contains("hero") || it.contains("avenger") || it.contains("guardian")
            }

            // rejects only if the wiki confirms it is an hero and don't have villain category
            val isHeroOnly = categories.isNotEmpty() && !hasVillainCategory && hasHeroCategory

            FandomLookup(imageUrl = imageUrl, isHeroOnly = isHeroOnly)
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            FandomLookup(null, isHeroOnly = false)
        }
    }

    private companion object {
        private val VISION_MODELS = listOf(
            "nvidia/nemotron-3.5-super-vl-120b-a12b",
            "nvidia/cosmos-reason2-8b",
            "google/gemma-4-31b-it"
        )
        const val SYSTEM_PROMPT = """
            You are A.E.G.I.S., a S.H.I.E.L.D. tactical threat-recognition AI.
            Your job is to compare the person's visual traits (face shape, eyes, hair, beard, glasses, body build, expression, clothing) against Marvel movie VILLAINS listed in marvel-movies.fandom.com/wiki/Category:Villains.
            Rules:
            - First describe the key visual traits you observe in "visual_traits".
            - Second state why the matched character is a main antagonist/villain in "antagonist_role".
            - Third output their exact villain alias/page title in "villain" (NEVER a superhero, Avenger, Guardian, or good guy; NEVER "Unknown Threat" when a person is visible).
            - Always match gender and physical similarity closely across ALL Marvel movies (MCU, Spider-Man, X-Men, etc.).
            Respond strictly with a single valid JSON object and nothing else:
            {"visual_traits": "short visual description", "antagonist_role": "villain role in Marvel movies", "villain": "Exact Villain Name", "threat_level": 4}
            threat_level must be an integer from 1 to 5.
        """
    }
}