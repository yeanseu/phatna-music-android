package com.phatna.music.ui

import android.app.Application
import android.content.ComponentName
import android.net.Uri
import androidx.core.content.ContextCompat
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import com.phatna.music.EngineInitState
import com.phatna.music.PhatnaMusicApp
import com.phatna.music.data.DownloadState
import com.phatna.music.data.SearchResult
import com.phatna.music.data.Song
import com.phatna.music.data.SongRepository
import com.phatna.music.data.YtDlpService
import com.phatna.music.player.PlaybackService
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.io.File

class MainViewModel(application: Application) : AndroidViewModel(application) {
    private val app = application as PhatnaMusicApp
    private val repo = SongRepository(application)

    val engineState: StateFlow<EngineInitState> = app.engineState

    private val _songs = MutableStateFlow<List<Song>>(repo.getSongs())
    val songs: StateFlow<List<Song>> = _songs.asStateFlow()

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    private val _searchResults = MutableStateFlow<List<SearchResult>>(emptyList())
    val searchResults: StateFlow<List<SearchResult>> = _searchResults.asStateFlow()

    private val _isSearching = MutableStateFlow(false)
    val isSearching: StateFlow<Boolean> = _isSearching.asStateFlow()

    private val _searchError = MutableStateFlow<String?>(null)
    val searchError: StateFlow<String?> = _searchError.asStateFlow()

    private val _downloads = MutableStateFlow<Map<String, DownloadState>>(emptyMap())
    val downloads: StateFlow<Map<String, DownloadState>> = _downloads.asStateFlow()

    private val _ytDlpVersion = MutableStateFlow("...")
    val ytDlpVersion: StateFlow<String> = _ytDlpVersion.asStateFlow()

    private val _isUpdatingYtDlp = MutableStateFlow(false)
    val isUpdatingYtDlp: StateFlow<Boolean> = _isUpdatingYtDlp.asStateFlow()

    private val _statusMessage = MutableStateFlow<String?>(null)
    val statusMessage: StateFlow<String?> = _statusMessage.asStateFlow()

    // Player states synced from MediaController
    private val _currentSong = MutableStateFlow<Song?>(null)
    val currentSong: StateFlow<Song?> = _currentSong.asStateFlow()

    private val _isPlaying = MutableStateFlow(false)
    val isPlaying: StateFlow<Boolean> = _isPlaying.asStateFlow()

    private val _positionMs = MutableStateFlow(0L)
    val positionMs: StateFlow<Long> = _positionMs.asStateFlow()

    private val _durationMs = MutableStateFlow(0L)
    val durationMs: StateFlow<Long> = _durationMs.asStateFlow()

    private val _shuffleEnabled = MutableStateFlow(false)
    val shuffleEnabled: StateFlow<Boolean> = _shuffleEnabled.asStateFlow()

    private val _repeatMode = MutableStateFlow(Player.REPEAT_MODE_ALL)
    val repeatMode: StateFlow<Int> = _repeatMode.asStateFlow()

    private val _selectedTab = MutableStateFlow(0)
    val selectedTab: StateFlow<Int> = _selectedTab.asStateFlow()

    val songsDirPath: String get() = repo.songsDir.absolutePath

    private var controller: MediaController? = null

    init {
        connectController()
        viewModelScope.launch {
            engineState.collect { st ->
                if (st is EngineInitState.Ready) {
                    _ytDlpVersion.value = YtDlpService.getVersion(app)
                }
            }
        }
        viewModelScope.launch {
            while (isActive) {
                controller?.let { c ->
                    _positionMs.value = c.currentPosition.coerceAtLeast(0L)
                    _durationMs.value = c.duration.coerceAtLeast(0L)
                }
                delay(500L)
            }
        }
    }

    private fun connectController() {
        val token = SessionToken(app, ComponentName(app, PlaybackService::class.java))
        val future = MediaController.Builder(app, token).buildAsync()
        future.addListener(
            {
                runCatching {
                    val mc = future.get()
                    controller = mc
                    mc.repeatMode = Player.REPEAT_MODE_ALL
                    _isPlaying.value = mc.isPlaying
                    _shuffleEnabled.value = mc.shuffleModeEnabled
                    _repeatMode.value = mc.repeatMode
                    syncCurrentSong(mc.currentMediaItem?.mediaId)

                    mc.addListener(object : Player.Listener {
                        override fun onIsPlayingChanged(isPlaying: Boolean) {
                            _isPlaying.value = isPlaying
                        }

                        override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
                            syncCurrentSong(mediaItem?.mediaId)
                        }

                        override fun onShuffleModeEnabledChanged(shuffleModeEnabled: Boolean) {
                            _shuffleEnabled.value = shuffleModeEnabled
                        }

                        override fun onRepeatModeChanged(repeatMode: Int) {
                            _repeatMode.value = repeatMode
                        }
                    })
                }
            },
            ContextCompat.getMainExecutor(app)
        )
    }

    private fun syncCurrentSong(mediaId: String?) {
        _currentSong.value = mediaId?.let { id -> _songs.value.find { it.id == id } }
    }

    fun selectTab(tab: Int) {
        _selectedTab.value = tab
    }

    fun updateQuery(q: String) {
        _searchQuery.value = q
    }

    fun clearMessage() {
        _statusMessage.value = null
    }

    fun retryEngineInit() {
        app.initEngineAsync()
    }

    fun handleSharedText(text: String) {
        val url = YtDlpService.extractYoutubeUrl(text) ?: return
        _searchQuery.value = url
        _selectedTab.value = 1
        performSearch()
    }

    fun performSearch() {
        val q = _searchQuery.value.trim()
        if (q.isEmpty()) return
        if (engineState.value !is EngineInitState.Ready) {
            _statusMessage.value = "កំពុងរៀបចំប្រព័ន្ធ yt-dlp... សូមរង់ចាំបន្តិច"
            return
        }
        viewModelScope.launch {
            _isSearching.value = true
            _searchError.value = null
            try {
                _searchResults.value = YtDlpService.search(q)
                if (_searchResults.value.isEmpty()) {
                    _searchError.value = "រកមិនឃើញបទចម្រៀងទេ សូមសាកពាក្យផ្សេង!"
                }
            } catch (e: Exception) {
                _searchError.value = "ស្វែងរកមិនបាន៖ ${e.message ?: "ពិនិត្យ Internet របស់អ្នក"}"
            } finally {
                _isSearching.value = false
            }
        }
    }

    fun downloadSong(item: SearchResult) {
        if (engineState.value !is EngineInitState.Ready) {
            _statusMessage.value = "កំពុងរៀបចំប្រព័ន្ធ yt-dlp... សូមរង់ចាំបន្តិច"
            return
        }
        val current = _downloads.value[item.id]
        if (current is DownloadState.Running) return

        val processId = "dl_${item.id}"
        _downloads.update { it + (item.id to DownloadState.Running(0f, "កំពុងចាប់ផ្តើម...")) }

        viewModelScope.launch {
            try {
                val mp3File = YtDlpService.downloadMp3(
                    item = item,
                    outputDir = repo.songsDir,
                    processId = processId
                ) { pct, _ ->
                    val label = if (pct >= 99f) "កំពុងបំលែងជា MP3..." else "កំពុងដោនឡូត ${pct.toInt()}%"
                    _downloads.update { it + (item.id to DownloadState.Running(pct, label)) }
                }

                val coverPath = repo.downloadCover(item.id, item.thumbnailUrl)
                val song = Song(
                    id = item.id,
                    title = item.title,
                    artist = item.artist,
                    durationSec = item.durationSec,
                    filePath = mp3File.absolutePath,
                    coverPath = coverPath,
                    sizeBytes = mp3File.length(),
                    addedAt = System.currentTimeMillis()
                )
                _songs.value = repo.upsertSong(song)
                repo.exportToPublicMusic(mp3File, item.title, item.artist)

                _downloads.update { it + (item.id to DownloadState.Done) }
                _statusMessage.value = "ដោនឡូតរួចរាល់៖ ${item.title}"
            } catch (e: Exception) {
                val msg = e.message ?: "ដោនឡូតបរាជ័យ"
                _downloads.update { it + (item.id to DownloadState.Error(msg)) }
                _statusMessage.value = "បរាជ័យ៖ $msg"
            }
        }
    }

    fun cancelDownload(videoId: String) {
        YtDlpService.cancelDownload("dl_$videoId")
        _downloads.update { it - videoId }
    }

    fun deleteSong(song: Song) {
        val wasCurrent = _currentSong.value?.id == song.id
        _songs.value = repo.deleteSong(song)
        if (wasCurrent) {
            controller?.stop()
            controller?.clearMediaItems()
            _currentSong.value = null
            _positionMs.value = 0L
            _durationMs.value = 0L
        } else {
            controller?.let { mc ->
                for (i in mc.mediaItemCount - 1 downTo 0) {
                    if (mc.getMediaItemAt(i).mediaId == song.id) {
                        mc.removeMediaItem(i)
                    }
                }
            }
        }
        _statusMessage.value = "បានលុប៖ ${song.title}"
    }

    fun playSong(index: Int) {
        val list = _songs.value
        if (index !in list.indices) return
        val mc = controller ?: return

        val mediaItems = list.map { song ->
            val meta = MediaMetadata.Builder()
                .setTitle(song.title)
                .setArtist(song.artist)
                .apply {
                    song.coverPath?.let { setArtworkUri(Uri.fromFile(File(it))) }
                }
                .build()

            MediaItem.Builder()
                .setMediaId(song.id)
                .setUri(Uri.fromFile(File(song.filePath)))
                .setMediaMetadata(meta)
                .build()
        }

        mc.setMediaItems(mediaItems, index, 0L)
        mc.prepare()
        mc.play()
        _currentSong.value = list[index]
    }

    fun togglePlayPause() {
        val mc = controller ?: return
        if (mc.mediaItemCount == 0 && _songs.value.isNotEmpty()) {
            playSong(0)
            return
        }
        if (mc.isPlaying) mc.pause() else mc.play()
    }

    fun skipNext() {
        controller?.seekToNextMediaItem()
    }

    fun skipPrevious() {
        val mc = controller ?: return
        if (mc.currentPosition > 3_000L) mc.seekTo(0L) else mc.seekToPreviousMediaItem()
    }

    fun seekTo(positionMs: Long) {
        controller?.seekTo(positionMs)
        _positionMs.value = positionMs
    }

    fun toggleShuffle() {
        val mc = controller ?: return
        mc.shuffleModeEnabled = !mc.shuffleModeEnabled
    }

    fun cycleRepeatMode() {
        val mc = controller ?: return
        mc.repeatMode = when (mc.repeatMode) {
            Player.REPEAT_MODE_ALL -> Player.REPEAT_MODE_ONE
            Player.REPEAT_MODE_ONE -> Player.REPEAT_MODE_OFF
            else -> Player.REPEAT_MODE_ALL
        }
    }

    fun updateYtDlp(nightly: Boolean = false) {
        if (_isUpdatingYtDlp.value) return
        if (engineState.value !is EngineInitState.Ready) {
            _statusMessage.value = "សូមរង់ចាំ yt-dlp រៀបចំរួចសិន"
            return
        }
        viewModelScope.launch {
            _isUpdatingYtDlp.value = true
            try {
                val msg = YtDlpService.updateYtDlp(app, nightly)
                _ytDlpVersion.value = YtDlpService.getVersion(app)
                _statusMessage.value = msg
            } catch (e: Exception) {
                _statusMessage.value = "Update បរាជ័យ៖ ${e.message ?: "ពិនិត្យ Internet"}"
            } finally {
                _isUpdatingYtDlp.value = false
            }
        }
    }

    override fun onCleared() {
        controller?.release()
        controller = null
        super.onCleared()
    }
}
