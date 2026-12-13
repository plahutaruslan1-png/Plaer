package com.waveglass.player.data.lyrics

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.net.URLEncoder
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit

data class LyricLine(
    val timeMs: Long,
    val text: String
)

data class TrackLyrics(
    val syncedLines: List<LyricLine> = emptyList(),
    val plainLines: List<String> = emptyList()
) {
    val isEmpty: Boolean get() = syncedLines.isEmpty() && plainLines.isEmpty()
}

class LyricsRepository {
    private val client = OkHttpClient.Builder()
        .connectTimeout(8, TimeUnit.SECONDS)
        .readTimeout(10, TimeUnit.SECONDS)
        .build()

    private val cache = ConcurrentHashMap<String, TrackLyrics?>()

    suspend fun getLyrics(trackId: String, title: String, artist: String): TrackLyrics? =
        withContext(Dispatchers.IO) {
            cache[trackId]?.let { return@withContext it }

            val cleanTitle = cleanTrackTitle(title)
            val cleanArtist = cleanPrimaryArtist(artist)
            if (cleanTitle.isBlank()) return@withContext null

            val encodedTrack = URLEncoder.encode(cleanTitle, "UTF-8")
            val encodedArtist = URLEncoder.encode(cleanArtist, "UTF-8")

            val directUrl = "https://lrclib.net/api/get?artist_name=$encodedArtist&track_name=$encodedTrack"
            var result = fetchAndParseSingle(directUrl)

            if (result == null || result.isEmpty) {
                val query = URLEncoder.encode("$cleanArtist $cleanTitle".trim(), "UTF-8")
                val searchUrl = "https://lrclib.net/api/search?q=$query"
                result = fetchAndParseSearch(searchUrl)
            }

            if (result != null && !result.isEmpty) {
                cache[trackId] = result
                result
            } else {
                null
            }
        }

    private fun fetchAndParseSingle(url: String): TrackLyrics? {
        return try {
            val req = Request.Builder()
                .url(url)
                .header("User-Agent", "WaveGlassPlayer/1.0")
                .build()
            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return null
                val body = resp.body?.string() ?: return null
                parseLyricsJson(JSONObject(body))
            }
        } catch (_: Exception) {
            null
        }
    }

    private fun fetchAndParseSearch(url: String): TrackLyrics? {
        return try {
            val req = Request.Builder()
                .url(url)
                .header("User-Agent", "WaveGlassPlayer/1.0")
                .build()
            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return null
                val body = resp.body?.string() ?: return null
                val arr = JSONArray(body)
                for (i in 0 until arr.length()) {
                    val parsed = parseLyricsJson(arr.getJSONObject(i))
                    if (parsed != null && !parsed.isEmpty) return parsed
                }
                null
            }
        } catch (_: Exception) {
            null
        }
    }

    private fun parseLyricsJson(json: JSONObject): TrackLyrics? {
        val syncedRaw = json.optString("syncedLyrics", "").takeIf { it.isNotBlank() && it != "null" }
        val plainRaw = json.optString("plainLyrics", "").takeIf { it.isNotBlank() && it != "null" }

        val synced = syncedRaw?.let { parseLrc(it) } ?: emptyList()
        val plain = plainRaw?.lines()?.map { it.trimEnd() } ?: emptyList()
        val result = TrackLyrics(syncedLines = synced, plainLines = plain)
        return if (result.isEmpty) null else result
    }

    private fun parseLrc(lrc: String): List<LyricLine> {
        val regex = Regex("\\[(\\d{1,2}):(\\d{2})(?:\\.(\\d{1,3}))?\\](.*)")
        val lines = mutableListOf<LyricLine>()
        lrc.lines().forEach { rawLine ->
            val match = regex.find(rawLine.trim()) ?: return@forEach
            val min = match.groupValues[1].toLongOrNull() ?: 0L
            val sec = match.groupValues[2].toLongOrNull() ?: 0L
            val fracRaw = match.groupValues[3]
            val msPart = when (fracRaw.length) {
                0 -> 0L
                1 -> (fracRaw.toLongOrNull() ?: 0L) * 100L
                2 -> (fracRaw.toLongOrNull() ?: 0L) * 10L
                else -> fracRaw.take(3).toLongOrNull() ?: 0L
            }
            val text = match.groupValues[4].trim()
            if (text.isNotEmpty()) {
                lines.add(LyricLine(timeMs = min * 60_000L + sec * 1_000L + msPart, text = text))
            }
        }
        return lines.sortedBy { it.timeMs }
    }

    private fun cleanTrackTitle(title: String): String {
        return title
            .replace(Regex("\\s*[\\(\\[](?:official|video|audio|lyrics|clip|hd|4k|feat\\.?|ft\\.?)[^\\)\\]]*[\\)\\]]", RegexOption.IGNORE_CASE), "")
            .trim()
    }

    private fun cleanPrimaryArtist(artist: String): String {
        if (artist.equals("Неизвестный исполнитель", ignoreCase = true)) return ""
        return artist
            .split(Regex("\\s*(?:,|&|\\sи\\s|\\sfeat\\.?\\s|\\sft\\.?\\s|\\sx\\s|\\s×\\s|\\s/\\s)\\s*", RegexOption.IGNORE_CASE))
            .firstOrNull()
            ?.trim()
            ?: artist.trim()
    }
}
