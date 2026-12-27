package com.phatna.music.data

import android.content.ContentValues
import android.content.Context
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.util.Log
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileInputStream
import java.net.HttpURLConnection
import java.net.URL

class SongRepository(private val context: Context) {
    private val metaLock = Any()

    val songsDir: File by lazy {
        val base = context.getExternalFilesDir(Environment.DIRECTORY_MUSIC) ?: context.filesDir
        File(base, "PhatnaMusic").apply { mkdirs() }
    }

    private val coversDir: File by lazy {
        File(songsDir, "covers").apply { mkdirs() }
    }

    private val metaFile: File by lazy {
        File(context.filesDir, "songs.json")
    }

    fun getSongs(): List<Song> = synchronized(metaLock) {
        if (!metaFile.exists()) return emptyList()
        return try {
            val arr = JSONArray(metaFile.readText(Charsets.UTF_8))
            buildList {
                for (i in 0 until arr.length()) {
                    val obj = arr.getJSONObject(i)
                    val path = obj.optString("filePath")
                    if (path.isNotBlank() && File(path).exists()) {
                        val cover = obj.optString("coverPath").takeIf { it.isNotBlank() && File(it).exists() }
                        add(
                            Song(
                                id = obj.optString("id"),
                                title = obj.optString("title"),
                                artist = obj.optString("artist"),
                                durationSec = obj.optLong("durationSec", 0L),
                                filePath = path,
                                coverPath = cover,
                                sizeBytes = obj.optLong("sizeBytes", File(path).length()),
                                addedAt = obj.optLong("addedAt", 0L)
                            )
                        )
                    }
                }
            }
        } catch (e: Exception) {
            Log.e("SongRepository", "Failed reading songs.json", e)
            emptyList()
        }
    }

    fun upsertSong(song: Song): List<Song> = synchronized(metaLock) {
        val updated = listOf(song) + getSongs().filterNot { it.id == song.id || it.filePath == song.filePath }
        saveMetaLocked(updated)
        updated
    }

    fun deleteSong(song: Song): List<Song> = synchronized(metaLock) {
        runCatching { File(song.filePath).delete() }
        song.coverPath?.let { runCatching { File(it).delete() } }
        val updated = getSongs().filterNot { it.id == song.id }
        saveMetaLocked(updated)
        updated
    }

    private fun saveMetaLocked(songs: List<Song>) {
        val arr = JSONArray()
        for (s in songs) {
            arr.put(
                JSONObject().apply {
                    put("id", s.id)
                    put("title", s.title)
                    put("artist", s.artist)
                    put("durationSec", s.durationSec)
                    put("filePath", s.filePath)
                    put("coverPath", s.coverPath ?: "")
                    put("sizeBytes", s.sizeBytes)
                    put("addedAt", s.addedAt)
                }
            )
        }
        val tmp = File(metaFile.parentFile, "songs.json.tmp")
        tmp.writeText(arr.toString(2), Charsets.UTF_8)
        tmp.renameTo(metaFile)
    }

    suspend fun downloadCover(id: String, thumbnailUrl: String): String? = withContext(Dispatchers.IO) {
        if (!thumbnailUrl.startsWith("http")) return@withContext null
        val target = File(coversDir, "$id.jpg")
        try {
            val conn = (URL(thumbnailUrl).openConnection() as HttpURLConnection).apply {
                connectTimeout = 10_000
                readTimeout = 10_000
                setRequestProperty("User-Agent", "Mozilla/5.0")
            }
            conn.inputStream.use { input ->
                val bytes = input.readBytes()
                if (bytes.isNotEmpty() && bytes.size <= 3 * 1024 * 1024) {
                    target.writeBytes(bytes)
                    return@withContext target.absolutePath
                }
            }
        } catch (e: Exception) {
            Log.w("SongRepository", "Cover download failed for $id", e)
        }
        null
    }

    suspend fun exportToPublicMusic(mp3File: File, title: String, artist: String): Boolean =
        withContext(Dispatchers.IO) {
            try {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    val safeName = title.replace(Regex("[\\\\/:*?\"<>|]+"), "_").take(80).ifBlank { mp3File.nameWithoutExtension }
                    val values = ContentValues().apply {
                        put(MediaStore.Audio.Media.DISPLAY_NAME, "$safeName.mp3")
                        put(MediaStore.Audio.Media.TITLE, title)
                        put(MediaStore.Audio.Media.ARTIST, artist)
                        put(MediaStore.Audio.Media.MIME_TYPE, "audio/mpeg")
                        put(MediaStore.Audio.Media.IS_MUSIC, 1)
                        put(MediaStore.Audio.Media.RELATIVE_PATH, "${Environment.DIRECTORY_MUSIC}/PhatnaMusic")
                        put(MediaStore.Audio.Media.IS_PENDING, 1)
                    }
                    val resolver = context.contentResolver
                    val uri = resolver.insert(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, values)
                        ?: return@withContext false
                    resolver.openOutputStream(uri)?.use { out ->
                        FileInputStream(mp3File).use { input -> input.copyTo(out) }
                    } ?: return@withContext false
                    values.clear()
                    values.put(MediaStore.Audio.Media.IS_PENDING, 0)
                    resolver.update(uri, values, null, null)
                    true
                } else {
                    val pubDir = File(
                        Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_MUSIC),
                        "PhatnaMusic"
                    ).apply { mkdirs() }
                    val safeName = title.replace(Regex("[\\\\/:*?\"<>|]+"), "_").take(80).ifBlank { mp3File.nameWithoutExtension }
                    mp3File.copyTo(File(pubDir, "$safeName.mp3"), overwrite = true)
                    true
                }
            } catch (e: Exception) {
                Log.w("SongRepository", "Public Music export skipped: ${e.message}")
                false
            }
        }
}
