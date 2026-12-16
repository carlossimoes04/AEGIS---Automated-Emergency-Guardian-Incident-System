package cmov.grupo16.aegis.feature_scanner.data.remote.dto

data class FandomResponse(
    val query: FandomQuery? = null
)

data class FandomQuery(
    val pages: Map<String, FandomPage>? = null
)

data class FandomPage(
    val pageid: Int? = null,
    val title: String? = null,
    val index: Int? = null,
    val thumbnail: FandomThumbnail? = null,
    val categories: List<FandomCategory>? = null
)

data class FandomThumbnail(
    val source: String? = null,
    val width: Int? = null,
    val height: Int? = null
)

data class FandomCategory(val title: String? = null)