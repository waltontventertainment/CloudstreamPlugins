package com.waltontventertainment.vidbox

import android.util.Base64
import com.fasterxml.jackson.annotation.JsonProperty
import com.lagradost.cloudstream3.Episode
import com.lagradost.cloudstream3.HomePageList
import com.lagradost.cloudstream3.HomePageResponse
import com.lagradost.cloudstream3.LoadResponse
import com.lagradost.cloudstream3.MainAPI
import com.lagradost.cloudstream3.MainPageRequest
import com.lagradost.cloudstream3.SearchResponse
import com.lagradost.cloudstream3.ShowStatus
import com.lagradost.cloudstream3.SubtitleFile
import com.lagradost.cloudstream3.mainPageOf
import com.lagradost.cloudstream3.newHomePageResponse
import com.lagradost.cloudstream3.newSubtitleFile
import com.lagradost.cloudstream3.TvType
import com.lagradost.cloudstream3.app
import com.lagradost.cloudstream3.newEpisode
import com.lagradost.cloudstream3.newMovieLoadResponse
import com.lagradost.cloudstream3.newMovieSearchResponse
import com.lagradost.cloudstream3.newTvSeriesLoadResponse
import com.lagradost.cloudstream3.newTvSeriesSearchResponse
import com.lagradost.cloudstream3.utils.AppUtils.parseJson
import com.lagradost.cloudstream3.utils.ExtractorLink
import com.lagradost.cloudstream3.utils.loadExtractor
import java.net.URLEncoder
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import javax.crypto.Cipher
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.SecretKeySpec

class VidboxProvider : MainAPI() {
    override var mainUrl = "https://vidbox.ac"
    override var name = "Vidbox"
    override var lang = "en"
    override val hasMainPage = true
    override val hasQuickSearch = false
    override val supportedTypes = setOf(TvType.Movie, TvType.TvSeries)

    private val tmdbUrl = "https://api.themoviedb.org/3"
    private val tmdbKey = "ef311eb0b9b07b9c73e9fb0a732cc150"
    private val vidrockUrl = "https://vidrock.net"
    private val subtitleUrl = "https://sub.vdrk.site/v2"

    private val vidrockKey = "7f3e9c2a8b5d1f4e6a9c3b7d2e5f8a1c4b6d9e2f5a8c1b4d7e9f2a5c8b1d4e7f"
        .chunked(2).map { it.toInt(16).toByte() }.toByteArray()

    override val mainPage = mainPageOf(
        "trending/all/day" to "Trending Now",
        "discover/movie" to "Popular Movies",
        "discover/tv" to "Popular TV Shows",
        "discover/movie" to "Latest Movies",
        "discover/movie" to "Top Rated Movies",
        "discover/tv" to "Top Rated TV Shows",
        "movie/now_playing" to "Now Playing",
        "movie/upcoming" to "Upcoming",
        "discover/movie" to "Action Movies",
        "discover/movie" to "Adventure Movies",
        "discover/movie" to "Animation Movies",
        "discover/movie" to "Comedy Movies",
        "discover/movie" to "Crime Movies",
        "discover/movie" to "Documentary Movies",
        "discover/movie" to "Drama Movies",
        "discover/movie" to "Family Movies",
        "discover/movie" to "Fantasy Movies",
        "discover/movie" to "History Movies",
        "discover/movie" to "Horror Movies",
        "discover/movie" to "Music Movies",
        "discover/movie" to "Mystery Movies",
        "discover/movie" to "Romance Movies",
        "discover/movie" to "Science Fiction Movies",
        "discover/movie" to "Thriller Movies",
        "discover/movie" to "War Movies",
        "discover/movie" to "Western Movies",
        "discover/tv" to "Action & Adventure TV",
        "discover/tv" to "Animation TV",
        "discover/tv" to "Comedy TV",
        "discover/tv" to "Crime TV",
        "discover/tv" to "Documentary TV",
        "discover/tv" to "Drama TV",
        "discover/tv" to "Family TV",
        "discover/tv" to "Kids TV",
        "discover/tv" to "Mystery TV",
        "discover/tv" to "Sci-Fi & Fantasy TV",
        "discover/tv" to "Soap TV",
        "discover/tv" to "Talk TV",
        "discover/tv" to "War & Politics TV",
        "discover/tv" to "Western TV",
    )

    override suspend fun getMainPage(page: Int, request: MainPageRequest): HomePageResponse {
        val builder = StringBuilder("$tmdbUrl/${request.data}?api_key=$tmdbKey&page=$page&include_adult=false")
        when (request.name) {
            "Popular Movies", "Popular TV Shows",
            "Action Movies", "Adventure Movies", "Animation Movies", "Comedy Movies",
            "Crime Movies", "Documentary Movies", "Drama Movies", "Family Movies",
            "Fantasy Movies", "History Movies", "Horror Movies", "Music Movies",
            "Mystery Movies", "Romance Movies", "Science Fiction Movies",
            "Thriller Movies", "War Movies", "Western Movies",
            "Action & Adventure TV", "Animation TV", "Comedy TV", "Crime TV",
            "Documentary TV", "Drama TV", "Family TV", "Kids TV", "Mystery TV",
            "Sci-Fi & Fantasy TV", "Soap TV", "Talk TV", "War & Politics TV",
            "Western TV" ->
                builder.append("&sort_by=popularity.desc")
            "Latest Movies" ->
                builder.append("&sort_by=primary_release_date.desc")
        }
        when (request.name) {
            "Top Rated Movies", "Top Rated TV Shows" ->
                builder.append("&sort_by=vote_average.desc&vote_count.gte=200")
            "Action Movies", "Action & Adventure TV" ->
                builder.append("&with_genres=").append(if (request.name == "Action Movies") "28" else "10759")
            "Adventure Movies" -> builder.append("&with_genres=12")
            "Animation Movies", "Animation TV" ->
                builder.append("&with_genres=16")
            "Comedy Movies", "Comedy TV" ->
                builder.append("&with_genres=35")
            "Crime Movies", "Crime TV" ->
                builder.append("&with_genres=80")
            "Documentary Movies", "Documentary TV" ->
                builder.append("&with_genres=99")
            "Drama Movies", "Drama TV" ->
                builder.append("&with_genres=").append(if (request.name == "Drama Movies") "18" else "18")
            "Family Movies", "Family TV" ->
                builder.append("&with_genres=").append(if (request.name == "Family Movies") "10751" else "10751")
            "Fantasy Movies" -> builder.append("&with_genres=14")
            "History Movies" -> builder.append("&with_genres=36")
            "Horror Movies" -> builder.append("&with_genres=27")
            "Music Movies" -> builder.append("&with_genres=10402")
            "Mystery Movies", "Mystery TV" ->
                builder.append("&with_genres=9648")
            "Romance Movies" -> builder.append("&with_genres=10749")
            "Science Fiction Movies" -> builder.append("&with_genres=878")
            "Thriller Movies" -> builder.append("&with_genres=53")
            "War Movies" -> builder.append("&with_genres=10752")
            "Western Movies", "Western TV" ->
                builder.append("&with_genres=").append(if (request.name == "Western Movies") "37" else "37")
            "Kids TV" -> builder.append("&with_genres=10762")
            "Sci-Fi & Fantasy TV" -> builder.append("&with_genres=10765")
            "Soap TV" -> builder.append("&with_genres=10766")
            "Talk TV" -> builder.append("&with_genres=10767")
            "War & Politics TV" -> builder.append("&with_genres=10768")
        }
        if (request.name == "Latest Movies") {
            builder.append("&primary_release_date.lte=").append(today())
        }

        val pageData = appJson<TmdbPage>(builder.toString())
        val items = pageData.results.mapNotNull {
            val type = it.mediaType
                ?: if (request.data.endsWith("/tv")) "tv" else "movie"
            it.toSearchResponse(type)
        }
        return newHomePageResponse(listOf(HomePageList(request.name, items)), pageData.page < pageData.totalPages)
    }

    override suspend fun search(query: String): List<SearchResponse> {
        val url = "$tmdbUrl/search/multi?api_key=$tmdbKey&include_adult=false&query=${encode(query)}"
        val page = appJson<TmdbPage>(url)
        return page.results.mapNotNull { it.toSearchResponse(it.mediaType ?: "movie") }
    }

    override suspend fun load(url: String): LoadResponse {
        val parts = url.trim('/').split('/').let {
            if (it.firstOrNull() == "watch") it.drop(1) else it
        }
        val type = parts.getOrNull(0) ?: throw IllegalArgumentException("Invalid URL")
        val id = parts.getOrNull(1) ?: throw IllegalArgumentException("Invalid URL")

        return if (type == "movie") {
            val details = appJson<MovieDetails>(
                "$tmdbUrl/movie/$id?api_key=$tmdbKey&append_to_response=credits",
            )
            newMovieLoadResponse(
                details.title,
                "/movie/$id",
                TvType.Movie,
                "/watch/movie/$id",
            ) {
                posterUrl = details.posterPath?.let { "$IMAGE_BASE/w500$it" }
                backgroundPosterUrl = details.backdropPath?.let { "$IMAGE_BASE/w1280$it" }
                plot = buildPlot(details.overview, details.tagline)
                year = details.releaseDate?.take(4)?.toIntOrNull()
                tags = details.genres.map { it.name }
                duration = details.runtime
            }
        } else {
            val details = appJson<TvDetails>("$tmdbUrl/tv/$id?api_key=$tmdbKey")
            val episodes = mutableListOf<Episode>()
            val seasons = details.seasons.filter { it.episodeCount > 0 }
                .let { all -> all.filter { it.seasonNumber > 0 }.ifEmpty { all } }
                .sortedBy { it.seasonNumber }

            for (seasonSummary in seasons) {
                val seasonDetails = appJson<SeasonDetails>(
                    "$tmdbUrl/tv/$id/season/${seasonSummary.seasonNumber}?api_key=$tmdbKey",
                )
                seasonDetails.episodes.forEach { episode ->
                    val date = episode.airDate?.toEpochMillis()
                    episodes.add(
                        newEpisode("/watch/tv/$id?s=${episode.seasonNumber}&e=${episode.episodeNumber}") {
                            name = "S${episode.seasonNumber} E${episode.episodeNumber}" +
                                (episode.name?.takeIf { it.isNotBlank() }?.let { " - $it" } ?: "")
                            this.season = episode.seasonNumber
                            this.episode = episode.episodeNumber
                            this.date = date
                            this.posterUrl = episode.stillPath?.let { "$IMAGE_BASE/w300$it" }
                            this.description = episode.overview
                        },
                    )
                }
            }

            newTvSeriesLoadResponse(details.name, "/tv/$id", TvType.TvSeries, episodes.reversed()) {
                posterUrl = details.posterPath?.let { "$IMAGE_BASE/w500$it" }
                backgroundPosterUrl = details.backdropPath?.let { "$IMAGE_BASE/w1280$it" }
                plot = buildPlot(details.overview, details.tagline)
                year = details.firstAirDate?.take(4)?.toIntOrNull()
                tags = details.genres.map { it.name }
                showStatus = when (details.status) {
                    "Returning Series", "In Production" -> ShowStatus.Ongoing
                    "Ended" -> ShowStatus.Completed
                    "Canceled" -> ShowStatus.Completed
                    else -> ShowStatus.Completed
                }
            }
        }
    }

    override suspend fun loadLinks(
        data: String,
        isCasting: Boolean,
        subtitleCallback: (SubtitleFile) -> Unit,
        callback: (ExtractorLink) -> Unit,
    ): Boolean {
        val parts = data.trim('/').split('/')
        val type = parts.getOrNull(1) ?: return false
        val id = parts.getOrNull(2) ?: return false
        val season = data.substringAfter("?s=", "").substringBefore("&").toIntOrNull() ?: 0
        val episodeNumber = data.substringAfter("&e=", "").toIntOrNull() ?: 0
        val mediaPath = if (type == "movie") "movie/$id" else "tv/$id/$season/$episodeNumber"

        var found = false
        try {
            val subtitleList = app.get("$subtitleUrl/$mediaPath", headers = vidrockHeaders).text
            parseJson<List<SubtitleDto>>(subtitleList).forEach {
                if (!it.file.isNullOrBlank()) {
                    subtitleCallback(newSubtitleFile(it.label ?: "Subtitle", it.file))
                }
            }
        } catch (_: Exception) {
        }

        val serverMap = try {
            appJson<Map<String, VidrockServer?>>(
                "$vidrockUrl/api/$mediaPath",
                vidrockHeaders,
            )
        } catch (_: Exception) {
            emptyMap()
        }

        for ((name, server) in serverMap) {
            val encrypted = server?.url?.takeIf { it.isNotBlank() } ?: continue
            val streamUrl = decryptVidrock(encrypted) ?: continue
            found = loadExtractor(streamUrl, "$vidrockUrl/", subtitleCallback, callback) || found
        }

        val embeds = if (type == "movie") {
            listOf(
                "VidRift" to "https://embed.vidrift.net/embed/movie/$id?autoplay=true",
                "111Movies" to "https://111movies.net/movie/$id",
                "VidLink" to "https://vidlink.pro/movie/$id",
                "XPass" to "https://play.xpass.top/e/movie/$id",
                "VidNest" to "https://vidnest.fun/movie/$id",
                "VidSrc" to "https://vidsrc.sh/embed/movie/$id?autoplay=1",
            )
        } else {
            listOf(
                "VidRift" to "https://embed.vidrift.net/embed/tv/$id/$season/$episodeNumber?autoplay=true",
                "111Movies" to "https://111movies.net/tv/$id/$season/$episodeNumber",
                "VidLink" to "https://vidlink.pro/tv/$id/$season/$episodeNumber",
                "XPass" to "https://play.xpass.top/e/tv/$id/$season/$episodeNumber",
                "VidNest" to "https://vidnest.fun/tv/$id/$season/$episodeNumber",
                "VidSrc" to "https://vidsrc.sh/embed/tv/$id/$season/$episodeNumber?autoplay=1",
            )
        }

        embeds.forEach { (name, embedUrl) ->
            found = found or loadExtractor(embedUrl, mainUrl, subtitleCallback, callback)
        }

        return found
    }

    private fun decryptVidrock(data: String): String? = try {
        val bytes = Base64.decode(data, Base64.URL_SAFE or Base64.NO_WRAP)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(
            Cipher.DECRYPT_MODE,
            SecretKeySpec(vidrockKey, "AES"),
            GCMParameterSpec(128, bytes, 0, 12),
        )
        String(cipher.doFinal(bytes, 12, bytes.size - 12), Charsets.UTF_8)
    } catch (_: Exception) {
        null
    }

    private suspend inline fun <reified T> appJson(url: String, headers: Map<String, String> = emptyMap()): T =
        parseJson(app.get(url, headers = headers).text)

    private val vidrockHeaders = mapOf(
        "Referer" to "$vidrockUrl/",
        "Origin" to vidrockUrl,
    )

    private fun TmdbItem.toSearchResponse(defaultType: String): SearchResponse? {
        val type = mediaType ?: defaultType
        val title = if (type == "movie") title else name
        if (title.isNullOrBlank()) return null
        val url = "/$type/$id"
        val poster = posterPath?.let { "$IMAGE_BASE/w500$it" }
        return if (type == "movie") {
            newMovieSearchResponse(title, url, TvType.Movie) { this.posterUrl = poster }
        } else {
            newTvSeriesSearchResponse(title, url, TvType.TvSeries) { this.posterUrl = poster }
        }
    }

    private fun encode(value: String): String =
        URLEncoder.encode(value, Charsets.UTF_8.name())

    private fun today(): String =
        SimpleDateFormat("yyyy-MM-dd", Locale.ROOT).apply {
            timeZone = TimeZone.getTimeZone("UTC")
        }.format(Date())

    private fun buildPlot(overview: String?, tagline: String?): String? = buildString {
        if (!tagline.isNullOrBlank()) append(tagline).append("\n\n")
        if (!overview.isNullOrBlank()) append(overview)
    }.trim().ifEmpty { null }

    private fun String.toEpochMillis(): Long? =
        try {
            SimpleDateFormat("yyyy-MM-dd", Locale.US).parse(this)?.time
        } catch (_: Exception) {
            null
        }

    companion object {
        private const val IMAGE_BASE = "https://image.tmdb.org/t/p"
    }
}

data class TmdbPage(
    val page: Int,
    @JsonProperty("total_pages") val totalPages: Int,
    val results: List<TmdbItem>,
)

data class TmdbItem(
    val id: Long,
    @JsonProperty("media_type") val mediaType: String? = null,
    val title: String? = null,
    val name: String? = null,
    @JsonProperty("poster_path") val posterPath: String? = null,
)

data class NamedDto(val name: String)

data class MovieDetails(
    val title: String,
    val overview: String? = null,
    val tagline: String? = null,
    @JsonProperty("poster_path") val posterPath: String? = null,
    @JsonProperty("backdrop_path") val backdropPath: String? = null,
    @JsonProperty("release_date") val releaseDate: String? = null,
    val runtime: Int? = null,
    @JsonProperty("vote_average") val voteAverage: Double? = null,
    val genres: List<NamedDto> = emptyList(),
)

data class TvDetails(
    val name: String,
    val overview: String? = null,
    val tagline: String? = null,
    @JsonProperty("poster_path") val posterPath: String? = null,
    @JsonProperty("backdrop_path") val backdropPath: String? = null,
    @JsonProperty("first_air_date") val firstAirDate: String? = null,
    val status: String? = null,
    @JsonProperty("vote_average") val voteAverage: Double? = null,
    val genres: List<NamedDto> = emptyList(),
    val seasons: List<SeasonSummary> = emptyList(),
)

data class SeasonSummary(
    @JsonProperty("season_number") val seasonNumber: Int,
    @JsonProperty("episode_count") val episodeCount: Int = 0,
)

data class SeasonDetails(val episodes: List<EpisodeDto> = emptyList())

data class EpisodeDto(
    @JsonProperty("episode_number") val episodeNumber: Int,
    @JsonProperty("season_number") val seasonNumber: Int,
    val name: String? = null,
    val overview: String? = null,
    @JsonProperty("air_date") val airDate: String? = null,
    @JsonProperty("still_path") val stillPath: String? = null,
)

data class VidrockServer(
    val url: String = "",
)

data class SubtitleDto(
    val label: String? = null,
    val file: String? = null,
)
