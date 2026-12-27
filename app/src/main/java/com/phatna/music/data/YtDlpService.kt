package com.phatna.music.data

import android.content.Context
import com.yausername.youtubedl_android.YoutubeDL
import com.yausername.youtubedl_android.YoutubeDLRequest
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File

object YtDlpService {
    private val YOUTUBE_URL_RE = Regex("^https?://(?:www\\.|m\\.|music\\.)?(?:youtube\\.com|youtu\\.be)/\\S+$")
    private val VIDEO_ID_RE = Regex("^[A-Za-z0-9_-]{6,20}$")

    fun extractYoutubeUrl(text: String): String? {
        val trimmed = text.trim()
        return Regex("https?://(?:www\\.|m\\.|music\\.)?(?:youtube\\.com|youtu\\.be)/\\S+").find(trimmed)?.value
    }

    suspend fun search(query: String): List<SearchResult> = withContext(Dispatchers.IO) {
        val q = query.trim()
        if (q.isEmpty()) return@withContext emptyList()

        val isUrl = YOUTUBE_URL_RE.matches(q)
        val target = if (isUrl) q else "ytsearch10:$q"
        val request = YoutubeDLRequest(target).apply {
            addOption("--dump-single-json")
            addOption("--no-warnings")
            addOption("--no-playlist")
            if (!isUrl) {
                addOption("--flat-playlist")
            }
        }

        val response = YoutubeDL.getInstance().execute(request, null, null)
        val root = JSONObject(response.out.trim())

        if (isUrl) {
            val id = root.optString("id")
            if (id.isBlank()) return@withContext emptyList()
            val thumb = root.optString("thumbnail").ifBlank {
                "https://i.ytimg.com/vi/$id/hqdefault.jpg"
            }
            return@withContext listOf(
                SearchResult(
                    id = id,
                    title = root.optString("title", "Unknown Title"),
                    artist = root.optString("artist")
                        .ifBlank { root.optString("uploader") }
                        .ifBlank { root.optString("channel", "YouTube") },
                    durationSec = root.optDouble("duration", 0.0).toLong(),
                    thumbnailUrl = thumb,
                    url = "https://www.youtube.com/watch?v=$id"
                )
            )
        }

        val entries = root.optJSONArray("entries") ?: return@withContext emptyList()
        buildList {
            for (i in 0 until entries.length()) {
                val obj = entries.optJSONObject(i) ?: continue
                val id = obj.optString("id")
                if (!VIDEO_ID_RE.matches(id)) continue
                val thumbs = obj.optJSONArray("thumbnails")
                val thumb = obj.optString("thumbnail").ifBlank {
                    if (thumbs != null && thumbs.length() > 0) {
                        thumbs.optJSONObject(thumbs.length() - 1)?.optString("url") ?: ""
                    } else ""
                }.ifBlank { "https://i.ytimg.com/vi/$id/hqdefault.jpg" }

                add(
                    SearchResult(
                        id = id,
                        title = obj.optString("title", "Unknown Title"),
                        artist = obj.optString("channel")
                            .ifBlank { obj.optString("uploader", "YouTube") },
                        durationSec = obj.optDouble("duration", 0.0).toLong(),
                        thumbnailUrl = thumb,
                        url = "https://www.youtube.com/watch?v=$id"
                    )
                )
            }
        }
    }

    suspend fun downloadMp3(
        item: SearchResult,
        outputDir: File,
        processId: String,
        onProgress: (Float, Long) -> Unit
    ): File = withContext(Dispatchers.IO) {
        val safeId = item.id.replace(Regex("[^A-Za-z0-9_-]"), "_")
        val request = YoutubeDLRequest(item.url).apply {
            addOption("-f", "bestaudio/best")
            addOption("-x")
            addOption("--audio-format", "mp3")
            addOption("--audio-quality", "192K")
            addOption("--no-playlist")
            addOption("--no-mtime")
            addOption("-o", File(outputDir, "$safeId.%(ext)s").absolutePath)
        }

        YoutubeDL.getInstance().execute(request, processId) { progress, etaInSeconds, _ ->
            onProgress(progress.coerceIn(0f, 100f), etaInSeconds)
        }

        val mp3File = File(outputDir, "$safeId.mp3")
        if (!mp3File.exists()) {
            throw IllegalStateException("រកមិនឃើញ file MP3 បន្ទាប់ពីបំលែង")
        }
        mp3File
    }

    fun cancelDownload(processId: String) {
        runCatching { YoutubeDL.getInstance().destroyProcessById(processId) }
    }

    suspend fun getVersion(context: Context): String = withContext(Dispatchers.IO) {
        runCatching { YoutubeDL.getInstance().versionName(context) ?: "Unknown" }.getOrDefault("Unknown")
    }

    suspend fun updateYtDlp(context: Context, nightly: Boolean): String = withContext(Dispatchers.IO) {
        val channel = if (nightly) {
            YoutubeDL.UpdateChannel.NIGHTLY
        } else {
            YoutubeDL.UpdateChannel.STABLE
        }
        val status = YoutubeDL.getInstance().updateYoutubeDL(context, channel)
        val ver = YoutubeDL.getInstance().versionName(context) ?: ""
        when (status) {
            YoutubeDL.UpdateStatus.DONE -> "បាន Update yt-dlp ជោគជ័យ! ($ver)"
            YoutubeDL.UpdateStatus.ALREADY_UP_TO_DATE -> "yt-dlp ថ្មីស្រាប់ហើយ! ($ver)"
            null -> "មិនអាចពិនិត្យ Update បានទេ"
        }
    }
}
