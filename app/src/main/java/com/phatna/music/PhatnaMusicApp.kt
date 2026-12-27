package com.phatna.music

import android.app.Application
import android.util.Log
import com.yausername.ffmpeg.FFmpeg
import com.yausername.youtubedl_android.YoutubeDL
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

sealed interface EngineInitState {
    data object Loading : EngineInitState
    data object Ready : EngineInitState
    data class Error(val message: String) : EngineInitState
}

class PhatnaMusicApp : Application() {
    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val _engineState = MutableStateFlow<EngineInitState>(EngineInitState.Loading)
    val engineState: StateFlow<EngineInitState> = _engineState.asStateFlow()

    override fun onCreate() {
        super.onCreate()
        initEngineAsync()
    }

    fun initEngineAsync() {
        if (_engineState.value is EngineInitState.Ready) return
        _engineState.value = EngineInitState.Loading
        appScope.launch {
            try {
                YoutubeDL.getInstance().init(this@PhatnaMusicApp)
                FFmpeg.getInstance().init(this@PhatnaMusicApp)
                _engineState.value = EngineInitState.Ready
            } catch (e: Exception) {
                Log.e("PhatnaMusicApp", "Failed to initialize yt-dlp/ffmpeg", e)
                _engineState.value = EngineInitState.Error(e.message ?: "Init failed")
            }
        }
    }
}
