package com.phatna.music.data

data class Song(
    val id: String,
    val title: String,
    val artist: String,
    val durationSec: Long,
    val filePath: String,
    val coverPath: String?,
    val sizeBytes: Long,
    val addedAt: Long
)

data class SearchResult(
    val id: String,
    val title: String,
    val artist: String,
    val durationSec: Long,
    val thumbnailUrl: String,
    val url: String
)

sealed interface DownloadState {
    data class Running(val progress: Float, val statusText: String) : DownloadState
    data object Done : DownloadState
    data class Error(val message: String) : DownloadState
}
