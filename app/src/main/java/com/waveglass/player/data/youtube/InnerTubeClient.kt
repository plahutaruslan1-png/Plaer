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
import java.util.concurrent.TimeUnit

data class ResolvedStreams(
    val audioUrl: String,
    val videoOnlyUrl: String?,
    val durationMs: Long
)

class InnerTubeClient {
    private val client = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(20, TimeUnit.SECONDS)
        .build()

    private val json = Json { ignoreUnknownKeys = true }
    private val mediaTypeJson = "application/json; charset=utf-8".toMediaType()

    private fun webRemixContext() = buildJsonObject {
        putJsonObject("client") {
            put("clientName", "WEB_REMIX")
            put("clientVersion", "1.20241120.01.00")
            put("hl", "ru")
            put("gl", "KZ")
        }
    }

    private fun androidMusicContext() = buildJsonObject {
        putJsonObject("client") {
            put("clientName", "ANDROID_MUSIC")
            put("clientVersion", "7.29.52")
            put("androidSdkVersion", 34)
            put("hl", "ru")
            put("gl", "KZ")
        }
    }

    suspend fun searchSongs(query: String): List<Track> = withContext(Dispatchers.IO) {
        val body = buildJsonObject {
            put("context", webRemixContext())
            put("query", query)
            put("params", "EgWKAQIIAWoKEAMQBBAJEAoQBQ%3D%3D") // Songs filter
        }.toString().toRequestBody(mediaTypeJson)

        val req = Request.Builder()
            .url("https://music.youtube.com/youtubei/v1/search?prettyPrint=false")
            .post(body)
            .header("User-Agent", "Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36")
            .header("Origin", "https://music.youtube.com")
            .build()

        runCatching {
            client.newCall(req).execute().use { resp ->
                val raw = resp.body?.string() ?: return@withContext emptyList()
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
            .header("User-Agent", "Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36")
            .header("Origin", "https://music.youtube.com")
            .build()

        runCatching {
            client.newCall(req).execute().use { resp ->
                val raw = resp.body?.string() ?: return@withContext emptyList()
                parseRadioTracks(json.parseToJsonElement(raw))
            }
        }.getOrElse { emptyList() }
    }

    private fun iosMusicContext() = buildJsonObject {
        putJsonObject("client") {
            put("clientName", "IOS_MUSIC")
            put("clientVersion", "7.29.1")
            put("deviceModel", "iPhone16,2")
            put("hl", "ru")
            put("gl", "KZ")
        }
    }

    suspend fun getStreamUrls(videoId: String): ResolvedStreams? = withContext(Dispatchers.IO) {
        fetchStreamsWithContext(
            videoId = videoId,
            clientContext = androidMusicContext(),
            userAgent = "com.google.android.apps.youtube.music/7.29.52 (Linux; U; Android 14)"
        ) ?: fetchStreamsWithContext(
            videoId = videoId,
            clientContext = iosMusicContext(),
            userAgent = "com.google.ios.youtubemusic/7.29.1 (iPhone16,2; U; CPU iOS 17_5 like Mac OS X)"
        )
    }

    private fun fetchStreamsWithContext(
        videoId: String,
        clientContext: JsonObject,
        userAgent: String
    ): ResolvedStreams? {
        val body = buildJsonObject {
            put("context", clientContext)
            put("videoId", videoId)
        }.toString().toRequestBody(mediaTypeJson)

        val req = Request.Builder()
            .url("https://music.youtube.com/youtubei/v1/player?prettyPrint=false")
            .post(body)
            .header("User-Agent", userAgent)
            .build()

        return runCatching {
            client.newCall(req).execute().use { resp ->
                val raw = resp.body?.string() ?: return null
                val root = json.parseToJsonElement(raw).jsonObject
                val streamingData = root["streamingData"]?.jsonObject ?: return null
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

                    if (mime.startsWith("audio/")) {
                        if (bitrate > bestAudioBitrate) {
                            bestAudioBitrate = bitrate
                            bestAudioUrl = url
                        }
                    } else if (mime.startsWith("video/mp4")) {
                        val height = obj["height"]?.jsonPrimitive?.intOrNull ?: 0
                        if (height in 360..480 && height > bestVideoHeight) {
                            bestVideoHeight = height
                            bestVideoUrl = url
                        } else if (bestVideoUrl == null && height in 240..720) {
                            bestVideoHeight = height
                            bestVideoUrl = url
                        }
                    }
                }

                val finalAudio = bestAudioUrl ?: return null
                ResolvedStreams(
                    audioUrl = finalAudio,
                    videoOnlyUrl = bestVideoUrl,
                    durationMs = durationMs
                )
            }
        }.getOrNull()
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
                for (value in element.values) {
                    collectRenderers(value, targetKey, onFound)
                }
            }
            is JsonArray -> {
                for (item in element) {
                    collectRenderers(item, targetKey, onFound)
                }
            }
            else -> Unit
        }
    }

    private fun findStringByKey(element: JsonElement?, key: String): String? {
        when (element) {
            is JsonObject -> {
                element[key]?.jsonPrimitive?.contentOrNull?.let { return it }
                for (v in element.values) {
                    findStringByKey(v, key)?.let { return it }
                }
            }
            is JsonArray -> {
                for (item in element) {
                    findStringByKey(item, key)?.let { return it }
                }
            }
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
                for (v in element.values) {
                    findThumbnailsArray(v)?.let { return it }
                }
            }
            is JsonArray -> {
                for (item in element) {
                    findThumbnailsArray(item)?.let { return it }
                }
            }
            else -> Unit
        }
        return null
    }
}
