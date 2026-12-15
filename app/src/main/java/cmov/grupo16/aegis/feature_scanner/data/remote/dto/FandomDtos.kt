package cmov.grupo16.aegis.feature_scanner.data.remote.dto

/**
 * Root response wrapper returned by the MCU Fandom MediaWiki API.
 */
data class FandomResponse(
    val query: FandomQuery? = null
)

/**
 * Holds the query results, mapping dynamic page IDs (e.g., "12345" or "-1" if not found)
 * to their corresponding wiki page details.
 */
data class FandomQuery(
    val pages: Map<String, FandomPage>? = null
)

/**
 * Represents a single MCU Fandom wiki page for a matched villain.
 */
data class FandomPage(
    val pageid: Int? = null,
    val title: String? = null,
    val thumbnail: FandomThumbnail? = null,
    val categories: List<FandomCategory>? = null
)

/**
 * Metadata for the official page thumbnail image, including its direct URL and dimensions.
 */
data class FandomThumbnail(
    val source: String? = null,
    val width: Int? = null,
    val height: Int? = null
)

data class FandomCategory(val title: String? = null)