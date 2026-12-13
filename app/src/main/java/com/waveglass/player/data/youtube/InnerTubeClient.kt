package com.waveglass.player.data.youtube

import com.waveglass.player.data.model.AlbumSummary
import com.waveglass.player.data.model.ArtistProfile
import com.waveglass.player.data.model.ArtistSummary
import com.waveglass.player.data.model.Track
import com.waveglass.player.data.model.AlbumSummary
import com.waveglass.player.data.model.ArtistProfile
import com.waveglass.player.data.model.ArtistSummary
import com.waveglass.player.data.model.TrackSource
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.longOrNull
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonObject
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.schabi.newpipe.extractor.NewPipe
import org.schabi.newpipe.extractor.ServiceList
import org.schabi.newpipe.extractor.stream.StreamInfo
import org.schabi.newpipe.extractor.stream.StreamInfoItem
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit
import kotlin.math.abs

data class ResolvedStreams(
    val audioUrl: String,
    val videoOnlyUrl: String?,
    val durationMs: Long,
    val userAgent: String
)

class InnerTubeClient {
    val httpClient: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(25, TimeUnit.SECONDS)
        .followRedirects(true)
        .build()

    init {
        runCatching {
            NewPipe.init(NewPipeDownloader(httpClient))
        }
    }

    private val json = Json { ignoreUnknownKeys = true }
    private val mediaTypeJson = "application/json; charset=utf-8".toMediaType()

    @Volatile
    var activeStreamUserAgent: String = "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36"

    @Volatile
    var lastError: String? = null
        private set

    @Volatile
    private var cachedVisitorData: String? = null

    private data class CachedEntry(val streams: ResolvedStreams, val timestampMs: Long)
    private val streamCache = ConcurrentHashMap<String, CachedEntry>()
    private val cacheTtlMs = 25 * 60 * 1000L

    fun invalidateCache(videoId: String) {
        streamCache.remove(videoId)
    }

    suspend fun getFallbackStreamUrls(videoId: String): ResolvedStreams? = withContext(Dispatchers.IO) {
        streamCache.remove(videoId)
        val vd = ensureVisitorData()
        val vrUa = "com.google.android.apps.youtube.vr.oculus/1.60.19 (Linux; U; Android 12L; Quest 3 Build/SQ3A.220605.009.A1) gzip"
        fetchInnerTubePlayer(
            videoId = videoId,
            endpoint = "https://www.youtube.com/youtubei/v1/player?prettyPrint=false",
            clientName = "ANDROID_VR",
            clientVersion = "1.60.19",
            userAgent = vrUa,
            visitorData = vd,
            extraClientFields = {
                put("deviceMake", "Oculus")
                put("deviceModel", "Quest 3")
                put("androidSdkVersion", 32)
                put("osName", "Android")
                put("osVersion", "12L")
            }
        )?.let {
            streamCache[videoId] = CachedEntry(it, System.currentTimeMillis())
            activeStreamUserAgent = it.userAgent
            return@withContext it
        }
        fetchFromPiped(videoId)?.let {
            streamCache[videoId] = CachedEntry(it, System.currentTimeMillis())
            activeStreamUserAgent = it.userAgent
            return@withContext it
        }
        null
    }

    suspend fun prefetchStream(videoId: String) {
        val existing = streamCache[videoId]
        if (existing != null && System.currentTimeMillis() - existing.timestampMs < cacheTtlMs) return
        getStreamUrls(videoId)
    }

    private fun ensureVisitorData(): String? {
        cachedVisitorData?.let { return it }
        val req = Request.Builder()
            .url("https://music.youtube.com/sw.js_data")
            .header("User-Agent", "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36")
            .build()
        return runCatching {
            httpClient.newCall(req).execute().use { resp ->
                val raw = resp.body?.string() ?: return null
                val cleaned = raw.removePrefix(")]}'").trim()
                val match = Regex("\"(Cgt[a-zA-Z0-9_\\-=%]+|Cg[a-zA-Z0-9_\\-=%]{10,})\"").find(cleaned)
                val vd = match?.groupValues?.getOrNull(1)
                if (!vd.isNullOrBlank()) cachedVisitorData = vd
                vd
            }
        }.getOrNull()
    }

    private fun webRemixContext() = buildJsonObject {
        putJsonObject("client") {
            put("clientName", "WEB_REMIX")
            put("clientVersion", "1.20241120.01.00")
            put("hl", "ru")
            put("gl", "KZ")
            cachedVisitorData?.let { put("visitorData", it) }
        }
    }

    suspend fun searchSongs(query: String): List<Track> = withContext(Dispatchers.IO) {
        ensureVisitorData()
        val ytMusicResults = searchViaWebRemix(query)
        if (ytMusicResults.isNotEmpty()) return@withContext ytMusicResults

        runCatching {
            val extractor = ServiceList.YouTube.getSearchExtractor(query)
            extractor.fetchPage()
            extractor.initialPage.items
                .filterIsInstance<StreamInfoItem>()
                .mapNotNull { item ->
                    val vid = extractVideoId(item.url) ?: return@mapNotNull null
                    Track(
                        id = "yt_$vid",
                        title = item.name ?: "Без названия",
                        artist = item.uploaderName ?: "YouTube",
                        durationMs = (item.duration.coerceAtLeast(0L)) * 1000L,
                        artworkUrl = item.thumbnails.lastOrNull()?.url,
                        source = TrackSource.YOUTUBE,
                        youtubeVideoId = vid,
                        hasVideoClip = true
                    )
                }
        }.getOrElse { emptyList() }
    }

    private fun searchViaWebRemix(query: String): List<Track> {
        val body = buildJsonObject {
            put("context", webRemixContext())
            put("query", query)
            put("params", "EgWKAQIIAWoKEAMQBBAJEAoQBQ%3D%3D")
        }.toString().toRequestBody(mediaTypeJson)

        val req = Request.Builder()
            .url("https://music.youtube.com/youtubei/v1/search?prettyPrint=false")
            .post(body)
            .header("User-Agent", "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36")
            .header("Origin", "https://music.youtube.com")
            .build()

        return runCatching {
            httpClient.newCall(req).execute().use { resp ->
                val raw = resp.body?.string() ?: return emptyList()
                parseSearchOrShelfTracks(json.parseToJsonElement(raw))
            }
        }.getOrElse { emptyList() }
    }

    suspend fun searchArtists(query: String): List<ArtistSummary> = withContext(Dispatchers.IO) {
        ensureVisitorData()
        val body = buildJsonObject {
            put("context", webRemixContext())
            put("query", query)
            put("params", "EgWKAQIgAWoKEAMQBBAJEAoQBQ%3D%3D") // Artists filter
        }.toString().toRequestBody(mediaTypeJson)

        val req = Request.Builder()
            .url("https://music.youtube.com/youtubei/v1/search?prettyPrint=false")
            .post(body)
            .header("User-Agent", "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36")
            .header("Origin", "https://music.youtube.com")
            .build()

        runCatching {
            httpClient.newCall(req).execute().use { resp ->
                val raw = resp.body?.string() ?: return@withContext emptyList()
                val root = json.parseToJsonElement(raw)
                val artists = mutableListOf<ArtistSummary>()
                collectRenderers(root, "musicResponsiveListItemRenderer") { renderer ->
                    val browseId = findStringByKey(renderer["navigationEndpoint"], "browseId")
                        ?: return@collectRenderers
                    if (!browseId.startsWith("UC")) return@collectRenderers
                    val flexColumns = renderer["flexColumns"]?.jsonArray ?: return@collectRenderers
                    val name = extractRunsText(flexColumns.getOrNull(0)) ?: return@collectRenderers
                    val sub = extractRunsText(flexColumns.getOrNull(1)) ?: "Исполнитель"
                    val thumb = extractBestThumbnail(renderer["thumbnail"])
                    artists.add(ArtistSummary(browseId = browseId, name = name, subtitle = sub, thumbnailUrl = thumb))
                }
                artists.distinctBy { it.browseId }
            }
        }.getOrElse { emptyList() }
    }

    suspend fun getArtistProfile(artist: ArtistSummary): ArtistProfile = withContext(Dispatchers.IO) {
        ensureVisitorData()
        val body = buildJsonObject {
            put("context", webRemixContext())
            put("browseId", artist.browseId)
        }.toString().toRequestBody(mediaTypeJson)

        val req = Request.Builder()
            .url("https://music.youtube.com/youtubei/v1/browse?prettyPrint=false")
            .post(body)
            .header("User-Agent", "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36")
            .header("Origin", "https://music.youtube.com")
            .build()

        val parsed = runCatching {
            httpClient.newCall(req).execute().use { resp ->
                val raw = resp.body?.string() ?: return@use null
                val root = json.parseToJsonElement(raw).jsonObject
                val header = root["header"]?.jsonObject?.get("musicImmersiveHeaderRenderer")?.jsonObject
                    ?: root["header"]?.jsonObject?.get("musicVisualHeaderRenderer")?.jsonObject
                val name = extractRunsText(header?.get("title")) ?: artist.name
                val desc = extractRunsText(header?.get("description"))
                val sub = extractRunsText(header?.get("subscriptionButton")?.jsonObject?.get("subscribeButtonRenderer")?.jsonObject?.get("subscriberCountText"))
                    ?: artist.subtitle
                val thumb = extractBestThumbnail(header?.get("thumbnail"))
                    ?: artist.thumbnailUrl

                val tracks = parseSearchOrShelfTracks(root)
                val albums = mutableListOf<AlbumSummary>()
                collectRenderers(root, "musicTwoRowItemRenderer") { item ->
                    val bId = findStringByKey(item["navigationEndpoint"], "browseId") ?: return@collectRenderers
                    if (!bId.startsWith("MPREb")) return@collectRenderers
                    val title = extractRunsText(item["title"]) ?: return@collectRenderers
                    val aSub = extractRunsText(item["subtitle"]) ?: ""
                    val aThumb = extractBestThumbnail(item["thumbnailRenderer"])
                    albums.add(AlbumSummary(browseId = bId, title = title, subtitle = aSub, thumbnailUrl = aThumb))
                }

                ArtistProfile(
                    browseId = artist.browseId,
                    name = name,
                    subtitle = sub,
                    description = desc,
                    thumbnailUrl = thumb?.replace("w544-h544", "w800-h800"),
                    topTracks = tracks,
                    albums = albums.distinctBy { it.browseId }
                )
            }
        }.getOrNull()

        if (parsed != null && parsed.topTracks.isNotEmpty()) return@withContext parsed

        // Ensure topTracks is populated even if browse layout changes
        val fallbackTracks = searchSongs(artist.name)
        (parsed ?: ArtistProfile(browseId = artist.browseId, name = artist.name, subtitle = artist.subtitle, thumbnailUrl = artist.thumbnailUrl))
            .copy(topTracks = fallbackTracks)
    }

    suspend fun getRadioQueue(seedVideoId: String): List<Track> = withContext(Dispatchers.IO) {
        ensureVisitorData()
        val body = buildJsonObject {
            put("context", webRemixContext())
            put("videoId", seedVideoId)
            put("playlistId", "RDAMVM$seedVideoId")
            put("isAudioOnly", true)
        }.toString().toRequestBody(mediaTypeJson)

        val req = Request.Builder()
            .url("https://music.youtube.com/youtubei/v1/next?prettyPrint=false")
            .post(body)
            .header("User-Agent", "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36")
            .header("Origin", "https://music.youtube.com")
            .build()

        runCatching {
            httpClient.newCall(req).execute().use { resp ->
                val raw = resp.body?.string() ?: return@withContext emptyList()
                parseRadioTracks(json.parseToJsonElement(raw))
            }
        }.getOrElse { emptyList() }
    }

    suspend fun getStreamUrls(videoId: String): ResolvedStreams? = withContext(Dispatchers.IO) {
        val cached = streamCache[videoId]
        if (cached != null && System.currentTimeMillis() - cached.timestampMs < cacheTtlMs) {
            activeStreamUserAgent = cached.streams.userAgent
            return@withContext cached.streams
        }

        lastError = null
        val errors = mutableListOf<String>()

        // 1. Primary: NewPipeExtractor v0.27.1 (includes 2026 reload/n-sig/client fixes)
        val newPipeRes = runCatching {
            val info = StreamInfo.getInfo(ServiceList.YouTube, "https://www.youtube.com/watch?v=$videoId")
            val audioUrl = info.audioStreams
                .filter { !it.content.isNullOrBlank() }
                .maxByOrNull { it.averageBitrate }
                ?.content
                ?: info.videoStreams.firstOrNull { !it.content.isNullOrBlank() }?.content
                ?: return@runCatching null

            val desc = info.description?.content ?: ""
            val uploader = info.uploaderName ?: ""
            val isStaticCoverVideo = uploader.endsWith("- Topic", ignoreCase = true) ||
                desc.contains("Provided to YouTube by", ignoreCase = true) ||
                desc.contains("Auto-generated by YouTube", ignoreCase = true)

            val videoUrl = if (isStaticCoverVideo) {
                null
            } else {
                info.videoOnlyStreams
                    .filter { !it.content.isNullOrBlank() && (it.format?.mimeType?.contains("mp4") == true) }
                    .minByOrNull { abs(it.height - 480) }
                    ?.content
            }

            ResolvedStreams(
                audioUrl = audioUrl,
                videoOnlyUrl = videoUrl,
                durationMs = (info.duration.coerceAtLeast(0L)) * 1000L,
                userAgent = "Mozilla/5.0 (Windows NT 10.0; Win64; x64; rv:140.0) Gecko/20100101 Firefox/140.0"
            )
        }.onFailure { errors.add("NP: ${it.message}") }.getOrNull()

        if (newPipeRes != null) {
            streamCache[videoId] = CachedEntry(newPipeRes, System.currentTimeMillis())
            activeStreamUserAgent = newPipeRes.userAgent
            return@withContext newPipeRes
        }

        val vd = ensureVisitorData()

        // 2. ANDROID_VR fallback
        val vrUa = "com.google.android.apps.youtube.vr.oculus/1.60.19 (Linux; U; Android 12L; Quest 3 Build/SQ3A.220605.009.A1) gzip"
        fetchInnerTubePlayer(
            videoId = videoId,
            endpoint = "https://www.youtube.com/youtubei/v1/player?prettyPrint=false",
            clientName = "ANDROID_VR",
            clientVersion = "1.60.19",
            userAgent = vrUa,
            visitorData = vd,
            extraClientFields = {
                put("deviceMake", "Oculus")
                put("deviceModel", "Quest 3")
                put("androidSdkVersion", 32)
                put("osName", "Android")
                put("osVersion", "12L")
            }
        )?.let {
            activeStreamUserAgent = it.userAgent
            return@withContext it
        }
        lastError?.let { errors.add(it) }

        // 3. WEB_EMBEDDED_PLAYER fallback
        fetchInnerTubePlayer(
            videoId = videoId,
            endpoint = "https://www.youtube.com/youtubei/v1/player?prettyPrint=false",
            clientName = "WEB_EMBEDDED_PLAYER",
            clientVersion = "1.20260101.00.00",
            userAgent = "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36",
            visitorData = vd,
            extraClientFields = {},
            includeThirdPartyEmbed = true,
            videoIdForEmbed = videoId
        )?.let {
            activeStreamUserAgent = it.userAgent
            return@withContext it
        }
        lastError?.let { errors.add(it) }

        // 4. Piped public API fallback
        fetchFromPiped(videoId)?.let {
            activeStreamUserAgent = it.userAgent
            return@withContext it
        }

        lastError = errors.distinct().joinToString(" | ").ifBlank { "YouTube не отдал аудиопоток" }
        null
    }

    private fun fetchInnerTubePlayer(
        videoId: String,
        endpoint: String,
        clientName: String,
        clientVersion: String,
        userAgent: String,
        visitorData: String?,
        extraClientFields: kotlinx.serialization.json.JsonObjectBuilder.() -> Unit,
        includeThirdPartyEmbed: Boolean = false,
        videoIdForEmbed: String = ""
    ): ResolvedStreams? {
        val body = buildJsonObject {
            putJsonObject("context") {
                putJsonObject("client") {
                    put("clientName", clientName)
                    put("clientVersion", clientVersion)
                    put("hl", "ru")
                    put("gl", "KZ")
                    if (!visitorData.isNullOrBlank()) put("visitorData", visitorData)
                    extraClientFields()
                }
                if (includeThirdPartyEmbed) {
                    putJsonObject("thirdParty") {
                        put("embedUrl", "https://www.youtube.com/watch?v=$videoIdForEmbed")
                    }
                }
            }
            put("videoId", videoId)
            put("contentCheckOk", true)
            put("racyCheckOk", true)
        }.toString().toRequestBody(mediaTypeJson)

        val req = Request.Builder()
            .url(endpoint)
            .post(body)
            .header("User-Agent", userAgent)
            .build()

        return runCatching {
            httpClient.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) {
                    lastError = "$clientName HTTP ${resp.code}"
                    return null
                }
                val raw = resp.body?.string() ?: return null
                val root = json.parseToJsonElement(raw).jsonObject
                val statusObj = root["playabilityStatus"]?.jsonObject
                val status = statusObj?.get("status")?.jsonPrimitive?.contentOrNull
                val reason = statusObj?.get("reason")?.jsonPrimitive?.contentOrNull
                val streamingData = root["streamingData"]?.jsonObject
                if (streamingData == null) {
                    lastError = "$clientName: $status ${reason ?: ""}".trim()
                    return null
                }

                val adaptive = streamingData["adaptiveFormats"]?.jsonArray ?: JsonArray(emptyList())
                val formats = streamingData["formats"]?.jsonArray ?: JsonArray(emptyList())

                var bestAudioUrl: String? = null
                var bestAudioBitrate = -1
                var bestVideoUrl: String? = null
                var bestVideoHeight = -1
                var durationMs = 0L

                for (item in adaptive) {
                    val obj = item.jsonObject
                    val mime = obj["mimeType"]?.jsonPrimitive?.contentOrNull ?: continue
                    val url = obj["url"]?.jsonPrimitive?.contentOrNull ?: continue
                    val bitrate = obj["bitrate"]?.jsonPrimitive?.intOrNull ?: 0
                    val dur = obj["approxDurationMs"]?.jsonPrimitive?.contentOrNull?.toLongOrNull() ?: 0L
                    if (dur > 0) durationMs = dur

                    if (mime.startsWith("audio/") && bitrate > bestAudioBitrate) {
                        bestAudioBitrate = bitrate
                        bestAudioUrl = url
                    } else if (mime.startsWith("video/mp4")) {
                        val height = obj["height"]?.jsonPrimitive?.intOrNull ?: 0
                        if (height in 360..480 && height > bestVideoHeight) {
                            bestVideoHeight = height
                            bestVideoUrl = url
                        }
                    }
                }

                // Fallback to muxed formats (e.g. itag 18) if adaptiveFormats had no direct url
                if (bestAudioUrl == null) {
                    for (item in formats) {
                        val obj = item.jsonObject
                        val url = obj["url"]?.jsonPrimitive?.contentOrNull ?: continue
                        val dur = obj["approxDurationMs"]?.jsonPrimitive?.contentOrNull?.toLongOrNull() ?: 0L
                        if (dur > 0) durationMs = dur
                        bestAudioUrl = url
                        if (bestVideoUrl == null) bestVideoUrl = url
                        break
                    }
                }

                if (bestAudioUrl == null) {
                    lastError = "$clientName: нет прямых URL (возможно cipher)"
                    return null
                }
                ResolvedStreams(bestAudioUrl, bestVideoUrl, durationMs, userAgent)
            }
        }.onFailure { lastError = "$clientName: ${it.message}" }.getOrNull()
    }

    private fun fetchFromPiped(videoId: String): ResolvedStreams? {
        val instances = listOf(
            "https://pipedapi.kavin.rocks",
            "https://pipedapi.adminforge.de",
            "https://pipedapi.leptons.xyz"
        )
        for (base in instances) {
            val res = runCatching {
                val req = Request.Builder()
                    .url("$base/streams/$videoId")
                    .header("User-Agent", "WaveGlassPlayer/1.0")
                    .build()
                httpClient.newCall(req).execute().use { resp ->
                    if (!resp.isSuccessful) return@runCatching null
                    val raw = resp.body?.string() ?: return@runCatching null
                    val root = json.parseToJsonElement(raw).jsonObject
                    val durSec = root["duration"]?.jsonPrimitive?.longOrNull ?: 0L
                    val audioUrl = root["audioStreams"]?.jsonArray
                        ?.mapNotNull { it.jsonObject }
                        ?.maxByOrNull { it["bitrate"]?.jsonPrimitive?.intOrNull ?: 0 }
                        ?.get("url")?.jsonPrimitive?.contentOrNull
                        ?: return@runCatching null
                    val videoUrl = root["videoStreams"]?.jsonArray
                        ?.mapNotNull { it.jsonObject }
                        ?.firstOrNull {
                            val vOnly = it["videoOnly"]?.jsonPrimitive?.contentOrNull == "true"
                            val mime = it["mimeType"]?.jsonPrimitive?.contentOrNull ?: ""
                            vOnly && mime.contains("mp4")
                        }?.get("url")?.jsonPrimitive?.contentOrNull

                    ResolvedStreams(audioUrl, videoUrl, durSec * 1000L, "WaveGlassPlayer/1.0")
                }
            }.getOrNull()
            if (res != null) return res
        }
        return null
    }

    private fun extractVideoId(url: String?): String? {
        if (url.isNullOrBlank()) return null
        val match = Regex("[?&]v=([a-zA-Z0-9_-]{11})").find(url)
        return match?.groupValues?.getOrNull(1)
    }

    private fun parseSearchOrShelfTracks(root: JsonElement): List<Track> {
        val tracks = mutableListOf<Track>()
        collectRenderers(root, "musicResponsiveListItemRenderer") { renderer ->
            val videoId = renderer["playlistItemData"]?.jsonObject?.get("videoId")?.jsonPrimitive?.contentOrNull
                ?: findStringByKey(renderer["overlay"], "videoId")
                ?: return@collectRenderers

            val flexColumns = renderer["flexColumns"]?.jsonArray ?: return@collectRenderers
            val title = extractRunsText(flexColumns.getOrNull(0)) ?: return@collectRenderers
            val secondLine = extractRunsText(flexColumns.getOrNull(1)) ?: "YouTube Music"
            val artist = secondLine.split("•").firstOrNull()?.trim() ?: secondLine
            val thumb = extractBestThumbnail(renderer["thumbnail"])

            tracks.add(
                Track(
                    id = "yt_$videoId",
                    title = title,
                    artist = artist,
                    artworkUrl = thumb,
                    source = TrackSource.YOUTUBE,
                    youtubeVideoId = videoId,
                    hasVideoClip = true
                )
            )
        }
        return tracks.distinctBy { it.id }
    }

    private fun parseRadioTracks(root: JsonElement): List<Track> {
        val tracks = mutableListOf<Track>()
        collectRenderers(root, "playlistPanelVideoRenderer") { renderer ->
            val videoId = renderer["videoId"]?.jsonPrimitive?.contentOrNull ?: return@collectRenderers
            val title = extractRunsText(renderer["title"]) ?: return@collectRenderers
            val artist = extractRunsText(renderer["shortBylineText"]) ?: "YouTube Music"
            val thumb = extractBestThumbnail(renderer["thumbnail"])

            tracks.add(
                Track(
                    id = "yt_$videoId",
                    title = title,
                    artist = artist.split("•").firstOrNull()?.trim() ?: artist,
                    artworkUrl = thumb,
                    source = TrackSource.YOUTUBE,
                    youtubeVideoId = videoId,
                    hasVideoClip = true
                )
            )
        }
        return tracks.distinctBy { it.id }
    }

    private fun collectRenderers(element: JsonElement?, targetKey: String, onFound: (JsonObject) -> Unit) {
        when (element) {
            is JsonObject -> {
                element[targetKey]?.let { if (it is JsonObject) onFound(it) }
                for (value in element.values) collectRenderers(value, targetKey, onFound)
            }
            is JsonArray -> for (item in element) collectRenderers(item, targetKey, onFound)
            else -> Unit
        }
    }

    private fun findStringByKey(element: JsonElement?, key: String): String? {
        when (element) {
            is JsonObject -> {
                element[key]?.jsonPrimitive?.contentOrNull?.let { return it }
                for (v in element.values) findStringByKey(v, key)?.let { return it }
            }
            is JsonArray -> for (item in element) findStringByKey(item, key)?.let { return it }
            else -> Unit
        }
        return null
    }

    private fun extractRunsText(element: JsonElement?): String? {
        val obj = element as? JsonObject ?: return null
        val textObj = obj["musicResponsiveListItemFlexColumnRenderer"]?.jsonObject?.get("text")?.jsonObject
            ?: obj["text"]?.jsonObject
            ?: obj
        val runs = textObj["runs"]?.jsonArray ?: return null
        return runs.mapNotNull { it.jsonObject["text"]?.jsonPrimitive?.contentOrNull }
            .joinToString("")
            .takeIf { it.isNotBlank() }
    }

    private fun extractBestThumbnail(element: JsonElement?): String? {
        val thumbnails = findThumbnailsArray(element) ?: return null
        val last = thumbnails.lastOrNull()?.jsonObject ?: return null
        return last["url"]?.jsonPrimitive?.contentOrNull?.replace("w120-h120", "w544-h544")
    }

    private fun findThumbnailsArray(element: JsonElement?): JsonArray? {
        when (element) {
            is JsonObject -> {
                element["thumbnails"]?.let { if (it is JsonArray) return it }
                for (v in element.values) findThumbnailsArray(v)?.let { return it }
            }
            is JsonArray -> for (item in element) findThumbnailsArray(item)?.let { return it }
            else -> Unit
        }
        return null
    }
}
