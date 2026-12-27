package com.phatna.music.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.media3.common.Player
import coil.compose.AsyncImage
import com.phatna.music.EngineInitState
import com.phatna.music.data.DownloadState
import com.phatna.music.data.SearchResult
import com.phatna.music.data.Song
import com.phatna.music.ui.theme.*
import java.io.File

@Composable
fun PhatnaMusicScreen(vm: MainViewModel) {
    val engineState by vm.engineState.collectAsState()
    val songs by vm.songs.collectAsState()
    val query by vm.searchQuery.collectAsState()
    val results by vm.searchResults.collectAsState()
    val isSearching by vm.isSearching.collectAsState()
    val searchError by vm.searchError.collectAsState()
    val downloads by vm.downloads.collectAsState()
    val ytDlpVersion by vm.ytDlpVersion.collectAsState()
    val isUpdating by vm.isUpdatingYtDlp.collectAsState()
    val statusMsg by vm.statusMessage.collectAsState()
    val currentSong by vm.currentSong.collectAsState()
    val isPlaying by vm.isPlaying.collectAsState()
    val positionMs by vm.positionMs.collectAsState()
    val durationMs by vm.durationMs.collectAsState()
    val shuffleEnabled by vm.shuffleEnabled.collectAsState()
    val repeatMode by vm.repeatMode.collectAsState()
    val selectedTab by vm.selectedTab.collectAsState()

    val snackbarHostState = remember { SnackbarHostState() }
    var songToDelete by remember { mutableStateOf<Song?>(null) }

    LaunchedEffect(statusMsg) {
        statusMsg?.let {
            snackbarHostState.showSnackbar(it)
            vm.clearMessage()
        }
    }

    Scaffold(
        containerColor = BgDark,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(BgDark)
                    .statusBarsPadding()
                    .padding(horizontal = 16.dp, vertical = 12.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(Brush.linearGradient(listOf(AccentPurple, AccentCyan))),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.MusicNote,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(24.dp)
                        )
                    }
                    Spacer(Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Phatna Music",
                            color = TextPrimary,
                            fontSize = 20.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "ស្តាប់ Offline • ស្វែងរក & ដោនឡូត MP3",
                            color = TextMuted,
                            fontSize = 12.sp
                        )
                    }
                }

                Spacer(Modifier.height(12.dp))

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TabPill(
                        label = "ចម្រៀង (${songs.size})",
                        icon = Icons.Rounded.LibraryMusic,
                        selected = selectedTab == 0,
                        modifier = Modifier.weight(1f),
                        onClick = { vm.selectTab(0) }
                    )
                    TabPill(
                        label = "ស្វែងរក",
                        icon = Icons.Rounded.Search,
                        selected = selectedTab == 1,
                        modifier = Modifier.weight(1f),
                        onClick = { vm.selectTab(1) }
                    )
                    TabPill(
                        label = "កំណត់",
                        icon = Icons.Rounded.Settings,
                        selected = selectedTab == 2,
                        modifier = Modifier.weight(0.9f),
                        onClick = { vm.selectTab(2) }
                    )
                }
            }
        },
        bottomBar = {
            PlayerBar(
                song = currentSong,
                isPlaying = isPlaying,
                positionMs = positionMs,
                durationMs = durationMs,
                shuffleEnabled = shuffleEnabled,
                repeatMode = repeatMode,
                onTogglePlay = vm::togglePlayPause,
                onNext = vm::skipNext,
                onPrev = vm::skipPrevious,
                onSeek = vm::seekTo,
                onToggleShuffle = vm::toggleShuffle,
                onCycleRepeat = vm::cycleRepeatMode
            )
        }
    ) { padding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            when (selectedTab) {
                0 -> LibraryTab(
                    songs = songs,
                    currentSongId = currentSong?.id,
                    onPlay = { song ->
                        val realIdx = songs.indexOfFirst { it.id == song.id }
                        if (realIdx >= 0) vm.playSong(realIdx)
                    },
                    onDeleteRequest = { songToDelete = it },
                    onGoSearch = { vm.selectTab(1) }
                )

                1 -> SearchTab(
                    engineState = engineState,
                    query = query,
                    results = results,
                    isSearching = isSearching,
                    errorText = searchError,
                    savedIds = remember(songs) { songs.map { it.id }.toSet() },
                    downloads = downloads,
                    onQueryChange = vm::updateQuery,
                    onSearch = vm::performSearch,
                    onDownload = vm::downloadSong,
                    onCancelDownload = vm::cancelDownload,
                    onRetryInit = vm::retryEngineInit
                )

                2 -> SettingsTab(
                    engineState = engineState,
                    ytDlpVersion = ytDlpVersion,
                    isUpdating = isUpdating,
                    songCount = songs.size,
                    songsDir = vm.songsDirPath,
                    onUpdateStable = { vm.updateYtDlp(nightly = false) },
                    onUpdateNightly = { vm.updateYtDlp(nightly = true) },
                    onRetryInit = vm::retryEngineInit
                )
            }
        }
    }

    songToDelete?.let { song ->
        AlertDialog(
            onDismissRequest = { songToDelete = null },
            containerColor = SurfaceCard,
            titleContentColor = TextPrimary,
            textContentColor = TextMuted,
            title = { Text("លុបចម្រៀង?") },
            text = { Text("តើប្អូនចង់លុប «${song.title}» ចេញពីទូរស័ព្ទមែនទេ?") },
            confirmButton = {
                TextButton(
                    onClick = {
                        vm.deleteSong(song)
                        songToDelete = null
                    }
                ) {
                    Text("លុប", color = DangerRed, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { songToDelete = null }) {
                    Text("បោះបង់", color = TextMuted)
                }
            }
        )
    }
}

@Composable
private fun TabPill(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    selected: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val bgModifier = if (selected) {
        Modifier.background(Brush.linearGradient(listOf(AccentPurple, AccentCyan)))
    } else {
        Modifier
            .background(SurfaceCard)
            .border(1.dp, BorderColor, RoundedCornerShape(12.dp))
    }
    Row(
        modifier = modifier
            .height(42.dp)
            .clip(RoundedCornerShape(12.dp))
            .then(bgModifier)
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = if (selected) Color.White else TextMuted,
            modifier = Modifier.size(17.dp)
        )
        Spacer(Modifier.width(5.dp))
        Text(
            text = label,
            color = if (selected) Color.White else TextMuted,
            fontSize = 13.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun LibraryTab(
    songs: List<Song>,
    currentSongId: String?,
    onPlay: (Song) -> Unit,
    onDeleteRequest: (Song) -> Unit,
    onGoSearch: () -> Unit
) {
    var filter by remember { mutableStateOf("") }
    val filtered = remember(songs, filter) {
        val f = filter.trim().lowercase()
        if (f.isEmpty()) songs
        else songs.filter {
            it.title.lowercase().contains(f) || it.artist.lowercase().contains(f)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 14.dp)
    ) {
        OutlinedTextField(
            value = filter,
            onValueChange = { filter = it },
            placeholder = { Text("ស្វែងរកក្នុងចម្រៀងដែលមាន...", color = TextMuted) },
            leadingIcon = { Icon(Icons.Rounded.Search, null, tint = TextMuted) },
            singleLine = true,
            shape = RoundedCornerShape(12.dp),
            colors = OutlinedTextFieldDefaults.colors(
                focusedContainerColor = SurfaceCard,
                unfocusedContainerColor = SurfaceCard,
                focusedBorderColor = AccentCyan,
                unfocusedBorderColor = BorderColor,
                focusedTextColor = TextPrimary,
                unfocusedTextColor = TextPrimary
            ),
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 10.dp)
        )

        if (filtered.isEmpty()) {
            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(
                        imageVector = Icons.Rounded.LibraryMusic,
                        contentDescription = null,
                        tint = TextMuted,
                        modifier = Modifier.size(56.dp)
                    )
                    Spacer(Modifier.height(12.dp))
                    Text(
                        text = if (songs.isEmpty()) "មិនទាន់មានចម្រៀងទេ" else "រកមិនឃើញបទនេះទេ",
                        color = TextPrimary,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = "ចុចផ្ទាំង «ស្វែងរក» ដើម្បីដោនឡូត MP3 ទុកស្តាប់ Offline!",
                        color = TextMuted,
                        fontSize = 13.sp,
                        textAlign = TextAlign.Center
                    )
                    if (songs.isEmpty()) {
                        Spacer(Modifier.height(14.dp))
                        Button(
                            onClick = onGoSearch,
                            colors = ButtonDefaults.buttonColors(containerColor = AccentPurple),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Icon(Icons.Rounded.Search, null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("ស្វែងរកចម្រៀង")
                        }
                    }
                }
            }
        } else {
            LazyColumn(
                verticalArrangement = Arrangement.spacedBy(8.dp),
                contentPadding = PaddingValues(bottom = 12.dp)
            ) {
                items(filtered, key = { it.id }) { song ->
                    val isCurrent = song.id == currentSongId
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(if (isCurrent) SurfaceCardActive else SurfaceCard)
                            .border(
                                width = 1.dp,
                                color = if (isCurrent) AccentCyan else Color.Transparent,
                                shape = RoundedCornerShape(14.dp)
                            )
                            .clickable { onPlay(song) }
                            .padding(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        CoverBox(coverPath = song.coverPath, remoteUrl = null, size = 54)
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = song.title,
                                color = if (isCurrent) AccentCyan else TextPrimary,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Spacer(Modifier.height(3.dp))
                            val meta = buildList {
                                add(song.artist)
                                if (song.durationSec > 0) add(formatDuration(song.durationSec * 1000))
                                add("%.1f MB".format(song.sizeBytes / (1024f * 1024f)))
                            }.joinToString(" • ")
                            Text(
                                text = meta,
                                color = TextMuted,
                                fontSize = 12.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        IconButton(onClick = { onDeleteRequest(song) }) {
                            Icon(Icons.Rounded.DeleteOutline, "លុប", tint = DangerRed)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SearchTab(
    engineState: EngineInitState,
    query: String,
    results: List<SearchResult>,
    isSearching: Boolean,
    errorText: String?,
    savedIds: Set<String>,
    downloads: Map<String, DownloadState>,
    onQueryChange: (String) -> Unit,
    onSearch: () -> Unit,
    onDownload: (SearchResult) -> Unit,
    onCancelDownload: (String) -> Unit,
    onRetryInit: () -> Unit
) {
    val focus = LocalFocusManager.current
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 14.dp)
    ) {
        when (engineState) {
            is EngineInitState.Loading -> {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 10.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(SurfaceCard)
                        .padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        strokeWidth = 2.dp,
                        color = AccentCyan
                    )
                    Spacer(Modifier.width(10.dp))
                    Text(
                        "កំពុងរៀបចំ yt-dlp លើកដំបូង... សូមរង់ចាំបន្តិច",
                        color = TextMuted,
                        fontSize = 12.sp
                    )
                }
            }
            is EngineInitState.Error -> {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 10.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(Color(0xFF3A1A22))
                        .padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        "Init បរាជ័យ៖ ${engineState.message}",
                        color = DangerRed,
                        fontSize = 12.sp,
                        modifier = Modifier.weight(1f)
                    )
                    TextButton(onClick = onRetryInit) { Text("សាកវិញ", color = Color.White) }
                }
            }
            EngineInitState.Ready -> Unit
        }

        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(bottom = 10.dp)
        ) {
            OutlinedTextField(
                value = query,
                onValueChange = onQueryChange,
                placeholder = { Text("ឈ្មោះបទ ឬ link YouTube...", color = TextMuted) },
                singleLine = true,
                shape = RoundedCornerShape(12.dp),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(onSearch = {
                    focus.clearFocus()
                    onSearch()
                }),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = SurfaceCard,
                    unfocusedContainerColor = SurfaceCard,
                    focusedBorderColor = AccentCyan,
                    unfocusedBorderColor = BorderColor,
                    focusedTextColor = TextPrimary,
                    unfocusedTextColor = TextPrimary
                ),
                modifier = Modifier.weight(1f)
            )
            Spacer(Modifier.width(8.dp))
            Button(
                onClick = {
                    focus.clearFocus()
                    onSearch()
                },
                enabled = !isSearching && query.isNotBlank(),
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(containerColor = AccentPurple),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 15.dp)
            ) {
                if (isSearching) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        strokeWidth = 2.dp,
                        color = Color.White
                    )
                } else {
                    Text("ស្វែងរក", fontWeight = FontWeight.Bold)
                }
            }
        }

        if (isSearching) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    CircularProgressIndicator(color = AccentCyan)
                    Spacer(Modifier.height(10.dp))
                    Text("កំពុងស្វែងរក...", color = TextMuted)
                }
            }
        } else if (errorText != null && results.isEmpty()) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text(errorText, color = TextMuted, textAlign = TextAlign.Center)
            }
        } else if (results.isEmpty()) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text(
                    "វាយឈ្មោះបទចម្រៀង (ខ្មែរ/អង់គ្លេស)\nឬ paste link YouTube រួចចុច «ស្វែងរក»\n\nប្អូនក៏អាច Share ពី YouTube មក Phatna Music ផ្ទាល់បានដែរ!",
                    color = TextMuted,
                    fontSize = 13.sp,
                    textAlign = TextAlign.Center
                )
            }
        } else {
            LazyColumn(
                verticalArrangement = Arrangement.spacedBy(8.dp),
                contentPadding = PaddingValues(bottom = 12.dp)
            ) {
                items(results, key = { it.id }) { item ->
                    val dlState = downloads[item.id]
                    val alreadySaved = item.id in savedIds

                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(SurfaceCard)
                            .padding(10.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            CoverBox(coverPath = null, remoteUrl = item.thumbnailUrl, size = 56)
                            Spacer(Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = item.title,
                                    color = TextPrimary,
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Spacer(Modifier.height(2.dp))
                                val sub = buildList {
                                    add(item.artist)
                                    if (item.durationSec > 0) add(formatDuration(item.durationSec * 1000))
                                }.joinToString(" • ")
                                Text(
                                    text = sub,
                                    color = TextMuted,
                                    fontSize = 12.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Spacer(Modifier.width(8.dp))
                            when {
                                dlState is DownloadState.Running -> {
                                    IconButton(onClick = { onCancelDownload(item.id) }) {
                                        Icon(Icons.Rounded.Close, "បោះបង់", tint = DangerRed)
                                    }
                                }
                                alreadySaved || dlState is DownloadState.Done -> {
                                    Box(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(10.dp))
                                            .background(SuccessGreen)
                                            .padding(horizontal = 10.dp, vertical = 7.dp)
                                    ) {
                                        Text(
                                            "✓ មានហើយ",
                                            color = Color(0xFF052E16),
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                }
                                else -> {
                                    Button(
                                        onClick = { onDownload(item) },
                                        shape = RoundedCornerShape(10.dp),
                                        colors = ButtonDefaults.buttonColors(containerColor = AccentPurple),
                                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                                    ) {
                                        Icon(Icons.Rounded.Download, null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text("MP3", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                    }
                                }
                            }
                        }

                        if (dlState is DownloadState.Running) {
                            Spacer(Modifier.height(8.dp))
                            LinearProgressIndicator(
                                progress = { (dlState.progress / 100f).coerceIn(0f, 1f) },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(6.dp)
                                    .clip(RoundedCornerShape(4.dp)),
                                color = AccentCyan,
                                trackColor = BorderColor
                            )
                            Spacer(Modifier.height(4.dp))
                            Text(dlState.statusText, color = AccentCyan, fontSize = 11.sp)
                        } else if (dlState is DownloadState.Error) {
                            Spacer(Modifier.height(6.dp))
                            Text("Error: ${dlState.message}", color = DangerRed, fontSize = 11.sp, maxLines = 2)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SettingsTab(
    engineState: EngineInitState,
    ytDlpVersion: String,
    isUpdating: Boolean,
    songCount: Int,
    songsDir: String,
    onUpdateStable: () -> Unit,
    onUpdateNightly: () -> Unit,
    onRetryInit: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Card(
            colors = CardDefaults.cardColors(containerColor = SurfaceCard),
            shape = RoundedCornerShape(16.dp)
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Text("ប្រព័ន្ធទាញយក (yt-dlp)", color = TextPrimary, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(6.dp))
                val stateLabel = when (engineState) {
                    is EngineInitState.Loading -> "កំពុងរៀបចំ..."
                    is EngineInitState.Ready -> "រួចរាល់ (Version: $ytDlpVersion)"
                    is EngineInitState.Error -> "មានបញ្ហា៖ ${engineState.message}"
                }
                Text(stateLabel, color = TextMuted, fontSize = 13.sp)
                Spacer(Modifier.height(8.dp))
                Text(
                    "ពេល YouTube ប្តូរប្រព័ន្ធ ឬដោនឡូត Error សូមចុច Update yt-dlp នៅទីនេះ — មិនបាច់ដំឡើង APK ថ្មីទេ!",
                    color = TextMuted,
                    fontSize = 12.sp
                )
                Spacer(Modifier.height(14.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = onUpdateStable,
                        enabled = !isUpdating && engineState is EngineInitState.Ready,
                        colors = ButtonDefaults.buttonColors(containerColor = AccentPurple),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        if (isUpdating) {
                            CircularProgressIndicator(Modifier.size(16.dp), strokeWidth = 2.dp, color = Color.White)
                            Spacer(Modifier.width(6.dp))
                        }
                        Text("Update (Stable)", fontSize = 13.sp, fontWeight = FontWeight.Bold)
                    }
                    OutlinedButton(
                        onClick = onUpdateNightly,
                        enabled = !isUpdating && engineState is EngineInitState.Ready,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("Nightly", color = AccentCyan, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                    }
                }
                if (engineState is EngineInitState.Error) {
                    Spacer(Modifier.height(8.dp))
                    TextButton(onClick = onRetryInit) {
                        Text("សាករៀបចំឡើងវិញ", color = AccentCyan)
                    }
                }
            }
        }

        Card(
            colors = CardDefaults.cardColors(containerColor = SurfaceCard),
            shape = RoundedCornerShape(16.dp)
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Text("ព័ត៌មាន App & ទីតាំងរក្សាទុក", color = TextPrimary, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(6.dp))
                Text("ចម្រៀង Offline សរុប៖ $songCount បទ", color = TextMuted, fontSize = 13.sp)
                Spacer(Modifier.height(4.dp))
                Text("ក៏មានចម្លងចូល Music/PhatnaMusic លើទូរស័ព្ទដែរ", color = TextMuted, fontSize = 12.sp)
                Spacer(Modifier.height(6.dp))
                Text(songsDir, color = TextMuted.copy(alpha = 0.8f), fontSize = 11.sp)
            }
        }
    }
}

@Composable
private fun PlayerBar(
    song: Song?,
    isPlaying: Boolean,
    positionMs: Long,
    durationMs: Long,
    shuffleEnabled: Boolean,
    repeatMode: Int,
    onTogglePlay: () -> Unit,
    onNext: () -> Unit,
    onPrev: () -> Unit,
    onSeek: (Long) -> Unit,
    onToggleShuffle: () -> Unit,
    onCycleRepeat: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(Color(0xFF0F172A))
            .navigationBarsPadding()
            .border(width = 1.dp, color = BorderColor, shape = RoundedCornerShape(topStart = 18.dp, topEnd = 18.dp))
            .padding(horizontal = 14.dp, vertical = 10.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            CoverBox(coverPath = song?.coverPath, remoteUrl = null, size = 44)
            Spacer(Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = song?.title ?: "មិនទាន់មានបទកំពុងចាក់",
                    color = TextPrimary,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = song?.artist ?: "ជ្រើសបទពី «ចម្រៀង»",
                    color = TextMuted,
                    fontSize = 12.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        val total = durationMs.coerceAtLeast(1L)
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(formatDuration(positionMs), color = TextMuted, fontSize = 11.sp)
            Slider(
                value = (positionMs.toFloat() / total.toFloat()).coerceIn(0f, 1f),
                onValueChange = { onSeek((it * total).toLong()) },
                enabled = song != null && durationMs > 0L,
                colors = SliderDefaults.colors(
                    thumbColor = AccentCyan,
                    activeTrackColor = AccentCyan,
                    inactiveTrackColor = BorderColor
                ),
                modifier = Modifier
                    .weight(1f)
                    .padding(horizontal = 8.dp)
            )
            Text(formatDuration(durationMs), color = TextMuted, fontSize = 11.sp)
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onToggleShuffle) {
                Icon(
                    imageVector = Icons.Rounded.Shuffle,
                    contentDescription = "Shuffle",
                    tint = if (shuffleEnabled) AccentCyan else TextMuted
                )
            }
            IconButton(onClick = onPrev) {
                Icon(Icons.Rounded.SkipPrevious, "Prev", tint = TextPrimary, modifier = Modifier.size(30.dp))
            }
            Box(
                modifier = Modifier
                    .size(50.dp)
                    .clip(CircleShape)
                    .background(Brush.linearGradient(listOf(AccentPurple, AccentCyan)))
                    .clickable(onClick = onTogglePlay),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                    contentDescription = "Play/Pause",
                    tint = Color.White,
                    modifier = Modifier.size(30.dp)
                )
            }
            IconButton(onClick = onNext) {
                Icon(Icons.Rounded.SkipNext, "Next", tint = TextPrimary, modifier = Modifier.size(30.dp))
            }
            IconButton(onClick = onCycleRepeat) {
                Icon(
                    imageVector = if (repeatMode == Player.REPEAT_MODE_ONE) Icons.Rounded.RepeatOne else Icons.Rounded.Repeat,
                    contentDescription = "Repeat",
                    tint = if (repeatMode != Player.REPEAT_MODE_OFF) AccentCyan else TextMuted
                )
            }
        }
    }
}

@Composable
private fun CoverBox(coverPath: String?, remoteUrl: String?, size: Int) {
    val model: Any? = when {
        !coverPath.isNullOrBlank() && File(coverPath).exists() -> File(coverPath)
        !remoteUrl.isNullOrBlank() -> remoteUrl
        else -> null
    }
    if (model != null) {
        AsyncImage(
            model = model,
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .size(size.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(SurfaceCardActive)
        )
    } else {
        Box(
            modifier = Modifier
                .size(size.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(SurfaceCardActive),
            contentAlignment = Alignment.Center
        ) {
            Icon(Icons.Rounded.MusicNote, null, tint = AccentCyan, modifier = Modifier.size((size / 2).dp))
        }
    }
}

private fun formatDuration(ms: Long): String {
    val totalSec = (ms / 1000L).coerceAtLeast(0L)
    val m = totalSec / 60L
    val s = totalSec % 60L
    return "%d:%02d".format(m, s)
}
