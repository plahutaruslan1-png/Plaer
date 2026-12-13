package com.waveglass.player.data.youtube

import com.waveglass.player.data.model.Track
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
import java.util.concurrent.TimeUnit
import kotlin.math.abs

data class ResolvedStreams(
    val audioUrl: String,
    val videoOnlyUrl: String?,
    val durationMs: Long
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
    var lastError: String? = null
        private set

    private fun webRemixContext() = buildJsonObject {
        putJsonObject("client") {
            put("clientName", "WEB_REMIX")
            put("clientVersion", "1.20241120.01.00")
            put("hl", "ru")
            put("gl", "KZ")
        }
    }

    suspend fun searchSongs(query: String): List<Track> = withContext(Dispatchers.IO) {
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

    suspend fun getRadioQueue(seedVideoId: String): List<Track> = withContext(Dispatchers.IO) {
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
        lastError = null

        // 1. ANDROID_VR client (returns direct unencrypted URLs without PoToken)
        fetchInnerTubePlayer(
            videoId = videoId,
            endpoint = "https://www.youtube.com/youtubei/v1/player?prettyPrint=false",
            clientName = "ANDROID_VR",
            clientVersion = "1.60.19",
            userAgent = "com.google.android.apps.youtube.vr.oculus/1.60.19 (Linux; U; Android 12L; Quest 3 Build/SQ3A.220605.009.A1) gzip",
            extraClientFields = {
                put("deviceMake", "Oculus")
                put("deviceModel", "Quest 3")
                put("androidSdkVersion", 32)
                put("osName", "Android")
                put("osVersion", "12L")
            }
        )?.let { return@withContext it }

        // 2. NewPipeExtractor
        val newPipeRes = runCatching {
            val info = StreamInfo.getInfo(ServiceList.YouTube, "https://www.youtube.com/watch?v=$videoId")
            val audioUrl = info.audioStreams
                .filter { !it.content.isNullOrBlank() }
                .maxByOrNull { it.averageBitrate }
                ?.content
                ?: return@runCatching null

            val videoUrl = info.videoOnlyStreams
                .filter { !it.content.isNullOrBlank() && (it.format?.mimeType?.contains("mp4") == true) }
                .minByOrNull { abs(it.height - 480) }
                ?.content

            ResolvedStreams(
                audioUrl = audioUrl,
                videoOnlyUrl = videoUrl,
                durationMs = (info.duration.coerceAtLeast(0L)) * 1000L
            )
        }.onFailure { lastError = "NewPipe: ${it.message}" }.getOrNull()

        if (newPipeRes != null) return@withContext newPipeRes

        // 3. IOS client fallback
        fetchInnerTubePlayer(
            videoId = videoId,
            endpoint = "https://www.youtube.com/youtubei/v1/player?prettyPrint=false",
            clientName = "IOS",
            clientVersion = "19.45.4",
            userAgent = "com.google.ios.youtube/19.45.4 (iPhone16,2; U; CPU iOS 18_1_0 like Mac OS X)",
            extraClientFields = {
                put("deviceMake", "Apple")
                put("deviceModel", "iPhone16,2")
                put("osName", "iPhone")
                put("osVersion", "18.1.0.22B83")
            }
        )?.let { return@withContext it }

        // 4. Piped public API fallback
        fetchFromPiped(videoId)?.let { return@withContext it }

        if (lastError == null) {
            lastError = "Не удалось получить аудиопоток (все 4 источника не ответили)"
        }
        null
    }

    private fun fetchInnerTubePlayer(
        videoId: String,
        endpoint: String,
        clientName: String,
        clientVersion: String,
        userAgent: String,
        extraClientFields: kotlinx.serialization.json.JsonObjectBuilder.() -> Unit
    ): ResolvedStreams? {
        val body = buildJsonObject {
            putJsonObject("context") {
                putJsonObject("client") {
                    put("clientName", clientName)
                    put("clientVersion", clientVersion)
                    put("hl", "ru")
                    put("gl", "KZ")
                    extraClientFields()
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
                val status = root["playabilityStatus"]?.jsonObject?.get("status")?.jsonPrimitive?.contentOrNull
                val streamingData = root["streamingData"]?.jsonObject
                if (streamingData == null) {
                    lastError = "$clientName status=$status"
                    return null
                }
                val adaptive = streamingData["adaptiveFormats"]?.jsonArray ?: JsonArray(emptyList())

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
                bestAudioUrl?.let { ResolvedStreams(it, bestVideoUrl, durationMs) }
            }
        }.onFailure { lastError = "$clientName: ${it.message}" }.getOrNull()
    }

    private fun fetchFromPiped(videoId: String): ResolvedStreams? {
        val instances = listOf(
            "https://pipedapi.kavin.rocks",
            "https://pipedapi.adminforge.de"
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

                    ResolvedStreams(audioUrl, videoUrl, durSec * 1000L)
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
