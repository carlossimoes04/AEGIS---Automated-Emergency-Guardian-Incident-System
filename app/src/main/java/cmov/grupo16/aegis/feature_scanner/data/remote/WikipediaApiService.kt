package cmov.grupo16.aegis.feature_scanner.data.remote

import okhttp3.OkHttpClient
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import retrofit2.http.GET
import retrofit2.http.Query

data class WikipediaResponse(
    val query: WikipediaQuery? = null
)

data class WikipediaQuery(
    val pages: Map<String, WikipediaPage>? = null
)

data class WikipediaPage(
    val pageid: Int? = null,
    val title: String? = null,
    val index: Int? = null,
    val thumbnail: WikipediaThumbnail? = null
)

data class WikipediaThumbnail(
    val source: String? = null,
    val width: Int? = null,
    val height: Int? = null
)

interface WikipediaApiService {

    @GET("w/api.php")
    suspend fun searchCharacterImage(
        @Query("gsrsearch") searchQuery: String,
        @Query("action") action: String = "query",
        @Query("generator") generator: String = "search",
        @Query("gsrlimit") limit: Int = 5,
        @Query("prop") prop: String = "pageimages",
        @Query("piprop") imageProp: String = "thumbnail",
        @Query("pithumbsize") thumbSize: Int = 600,
        @Query("redirects") redirects: Int = 1,
        @Query("format") format: String = "json"
    ): WikipediaResponse

    companion object {
        private const val BASE_URL = "https://en.wikipedia.org/"

        fun create(): WikipediaApiService {
            val client = OkHttpClient.Builder()
                .addInterceptor { chain ->
                    val request = chain.request().newBuilder()
                        .header("User-Agent", "AEGIS-Android/1.0 (CMOV-FCUL)")
                        .build()
                    chain.proceed(request)
                }
                .build()

            return Retrofit.Builder()
                .baseUrl(BASE_URL)
                .client(client)
                .addConverterFactory(GsonConverterFactory.create())
                .build()
                .create(WikipediaApiService::class.java)
        }
    }
}