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
import cmov.grupo16.aegis.feature_scanner.data.remote.WikipediaApiService
import cmov.grupo16.aegis.feature_scanner.data.remote.dto.FandomPage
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
    private val wikipediaApiService: WikipediaApiService = AppContainer.wikipediaApiService,
    private val gson: Gson = AppContainer.gson
) : VillainDetectionRepository {

    private data class VerifiedFandomVillain(
        val wikiTitle: String,
        val imageUrl: String?
    )

    override suspend fun detectVillain(
        bitmap: Bitmap,
        rotationDegrees: Int
    ): NetworkResult<Villain> = withContext(Dispatchers.IO) {
        try {
            val base64DataUrl = ImageUtils.bitmapToBase64DataUrl(
                bitmap = bitmap,
                rotationDegrees = rotationDegrees
            )

            val rejectedNames = mutableListOf<String>()

            repeat(MAX_DETECTION_ATTEMPTS) {
                val aiResult = askNvidia(base64DataUrl, rejectedNames)
                    ?: return@withContext NetworkResult.Error("Could not parse villain data.")

                val candidateName = aiResult.villain.trim()
                val verified = verifyFandomVillain(candidateName)

                if (verified != null) {
                    val cleanWikiName = verified.wikiTitle.substringBefore(" (").trim()
                    val finalImageUrl = verified.imageUrl
                        ?: fetchWikipediaFallbackImage(candidateName, cleanWikiName)

                    return@withContext NetworkResult.Success(
                        Villain(
                            name = candidateName.ifBlank { cleanWikiName },
                            officialImageUrl = finalImageUrl,
                            threatLevel = aiResult.threatLevel.coerceIn(1, 5)
                        )
                    )
                }

                if (candidateName.isNotBlank()) {
                    rejectedNames.add(candidateName)
                }
            }

            NetworkResult.Error(
                "No valid villain from marvel-movies.fandom.com (Category:Villains) could be confirmed. Please scan again."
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
        rejectedNames: List<String>
    ): NvidiaVillainResult? {
        val userPrompt = if (rejectedNames.isNotEmpty()) {
            val rejectedList = rejectedNames.joinToString(", ") { "\"$it\"" }
            "CORRECTION: $rejectedList are NOT valid pages in Category:Villains on marvel-movies.fandom.com (DC Comics characters, non-Marvel characters, heroes, and former villains are STRICTLY FORBIDDEN). Look again at the person's face and pick a DIFFERENT, TRUE Marvel movie villain listed directly under marvel-movies.fandom.com/wiki/Category:Villains."
        } else {
            "Carefully analyze this person's face, hair, build, expression, and clothing, and match them strictly to the closest Marvel movie VILLAIN listed in marvel-movies.fandom.com/wiki/Category:Villains (NEVER DC Comics)."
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
                        temperature = 0.2,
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
            }
        }

        val rawContent = responseContent
            ?: throw (lastError ?: IllegalStateException("No vision model returned a response."))
        val cleanJson = rawContent.extractCleanJson()
        return runCatching {
            gson.fromJson(cleanJson, NvidiaVillainResult::class.java)
        }.getOrNull()
    }

    /**
     * Valida estritamente se a personagem existe em marvel-movies.fandom.com
     * e pertence a Category:Villains. Devolve null se for DC, herói, Former Villain ou inexistente.
     */
    private suspend fun verifyFandomVillain(villainName: String): VerifiedFandomVillain? {
        val trimmed = villainName.trim()
        if (trimmed.isBlank()) return null

        return try {
            // 1) Tentativa exata (com redirects=1)
            val exactTitle = trimmed.replace(" ", "_")
            val exactResponse = fandomApiService.getVillainPageImage(title = exactTitle)
            val exactPage = exactResponse.query?.pages?.values?.firstOrNull()

            if (exactPage != null && exactPage.isConfirmedCategoryVillain()) {
                return VerifiedFandomVillain(
                    wikiTitle = exactPage.title ?: trimmed,
                    imageUrl = exactPage.thumbnail?.source?.takeIf { it.isValidPhotoUrl() }
                )
            }

            val exactExists = exactPage?.pageid != null && exactPage.pageid > 0
            val isDisambiguation = exactPage?.isDisambiguationPage() == true

            // Se a página exata existe, NÃO é desambiguação e NÃO está em Category:Villains -> rejeita (ex.: herói puro)
            if (exactExists && !isDisambiguation) {
                return null
            }

            // 2) Pesquisa sem "intitle:" (não suportado na Fandom)
            val searchResponse = fandomApiService.searchVillainPages(searchQuery = trimmed)
            val matchedPage = searchResponse.query?.pages?.values
                ?.filter { page ->
                    if (!page.isConfirmedCategoryVillain()) return@filter false

                    if (isDisambiguation) {
                        // Ex.: "Loki" -> "Loki Laufeyson" (index 1), "Green Goblin" -> "Norman Osborn" (index 2)
                        (page.index ?: Int.MAX_VALUE) <= 3
                    } else {
                        // Página não existia: exige correspondência no título para bloquear DC (ex.: "Joker" != "William Russoti")
                        titleMatchesQuery(page.title.orEmpty(), trimmed)
                    }
                }
                ?.sortedWith(
                    compareBy<FandomPage>(
                        { it.title.orEmpty().contains("(") }, // prefere página principal sem "(Earth-...)"
                        { it.index ?: Int.MAX_VALUE }
                    )
                )
                ?.firstOrNull()

            if (matchedPage != null) {
                VerifiedFandomVillain(
                    wikiTitle = matchedPage.title ?: trimmed,
                    imageUrl = matchedPage.thumbnail?.source?.takeIf { it.isValidPhotoUrl() }
                )
            } else {
                null
            }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            null
        }
    }

    private fun FandomPage.isConfirmedCategoryVillain(): Boolean {
        val validPageId = pageid != null && pageid > 0
        val inVillainsCategory = categories.orEmpty().any {
            it.title.equals("Category:Villains", ignoreCase = true)
        }
        return validPageId && inVillainsCategory
    }

    private fun FandomPage.isDisambiguationPage(): Boolean {
        val validPageId = pageid != null && pageid > 0
        val isDisambig = categories.orEmpty().any {
            it.title.equals("Category:Disambiguations", ignoreCase = true)
        }
        return validPageId && isDisambig
    }

    private fun titleMatchesQuery(pageTitle: String, query: String): Boolean {
        val stopWords = setOf("the", "of", "and", "dr", "doctor", "mr", "ms", "earth")
        val titleWords = pageTitle.lowercase()
            .split(Regex("[^a-z0-9]+"))
            .filter { it.length >= 3 && it !in stopWords }
            .toSet()
        val queryWords = query.lowercase()
            .split(Regex("[^a-z0-9]+"))
            .filter { it.length >= 3 && it !in stopWords }

        return queryWords.isNotEmpty() && queryWords.any { it in titleWords }
    }

    /**
     * Fallback na Wikipedia/Wikimedia caso a página da Fandom não tenha thumbnail.
     */
    private suspend fun fetchWikipediaFallbackImage(
        candidateName: String,
        wikiCleanName: String
    ): String? {
        val queries = listOfNotNull(
            "$candidateName Marvel",
            wikiCleanName.takeIf { !it.equals(candidateName, ignoreCase = true) }?.let { "$it Marvel" }
        )

        for (query in queries) {
            try {
                val response = wikipediaApiService.searchCharacterImage(searchQuery = query)
                val photoUrl = response.query?.pages?.values
                    ?.sortedBy { it.index ?: Int.MAX_VALUE }
                    ?.mapNotNull { it.thumbnail?.source }
                    ?.firstOrNull { it.isValidPhotoUrl() }

                if (photoUrl != null) return photoUrl
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                // Tenta a próxima query ou devolve null
            }
        }
        return null
    }

    private fun String.isValidPhotoUrl(): Boolean {
        if (isBlank()) return false
        val lower = lowercase()
        return !lower.endsWith(".svg") && !lower.contains(".svg/")
    }

    private companion object {
        private const val MAX_DETECTION_ATTEMPTS = 3

        private val VISION_MODELS = listOf(
            "nvidia/nemotron-3.5-super-vl-120b-a12b",
            "nvidia/cosmos-reason2-8b",
            "google/gemma-4-31b-it"
        )

        const val SYSTEM_PROMPT = """
            You are A.E.G.I.S., a S.H.I.E.L.D. tactical threat-recognition AI.
            Your ONLY job is to compare the person's visual traits (face shape, eyes, hair, beard, glasses, body build, expression, clothing) against Marvel movie VILLAINS listed in marvel-movies.fandom.com/wiki/Category:Villains.
            Strict Rules:
            - ONLY choose villains from Marvel movies (MCU, Raimi/Webb/Sony Spider-Man, Fox X-Men, Fantastic Four, Blade, Daredevil, etc.) that appear on marvel-movies.fandom.com/wiki/Category:Villains.
            - STRICTLY FORBIDDEN: NEVER output any DC Comics character (e.g., Joker, Harley Quinn, Lex Luthor, Bane, Penguin, Riddler, Two-Face, Catwoman, Darkseid, Deathstroke, General Zod, Poison Ivy, Scarecrow), Star Wars, anime, or non-Marvel characters.
            - STRICTLY FORBIDDEN: NEVER output pure superheroes, Avengers, Guardians, or X-Men heroes (e.g., Iron Man, Thor, Captain America, Spider-Man, Hulk, Black Widow).
            - NEVER output "Unknown Threat" when a person is visible.
            - Use the character's exact villain alias or Marvel Movies Wiki page title in "villain" (e.g., "Loki", "Thanos", "Ultron", "Red Skull", "Green Goblin", "Doctor Octopus", "Magneto", "Killmonger", "Hela", "Mysterio", "Vulture", "Baron Zemo", "Ronan the Accuser", "Gorr the God Butcher", "Kang the Conqueror", "Kingpin", "Mystique", "Electro", "Sandman", "Venom").
            - Match gender and physical similarity as closely as possible.
            Respond strictly with a single valid JSON object and nothing else:
            {"visual_traits": "short visual description", "antagonist_role": "villain role in Marvel movies", "villain": "Exact Villain Name", "threat_level": 4}
            threat_level must be an integer from 1 to 5.
        """
    }
}