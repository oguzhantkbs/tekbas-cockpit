package com.example.data

import android.content.ComponentName
import android.content.Context
import android.database.ContentObserver
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.media.MediaMetadataRetriever
import android.media.MediaPlayer
import android.net.Uri
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.view.KeyEvent
import androidx.core.content.ContextCompat
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import com.example.auto.TekbasAutoMediaService
import com.example.auto.TekbasMediaCatalog
import com.google.common.util.concurrent.ListenableFuture
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class TekbasMediaController(
    private val context: Context,
    private val scope: CoroutineScope
) {
    private val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
    private var mediaPlayer: MediaPlayer? = null
    private var controllerFuture: ListenableFuture<MediaController>? = null
    private var mediaController: MediaController? = null
    private var progressJob: Job? = null
    private var syncPlaylistJob: Job? = null
    private var audioFocusRequest: AudioFocusRequest? = null
    private var lastHiddenBuiltInIds: Set<String> = emptySet()
    private var lastCustomUris: List<String> = emptyList()
    private val metadataCache = mutableMapOf<String, MediaTrack>()
    private var lastNonZeroVolume: Int = 0

    private val builtInTracks = TekbasMediaCatalog.builtInTracks()

    private val _uiState = MutableStateFlow(
        MediaUiState(
            tracks = builtInTracks,
            currentTrack = builtInTracks.firstOrNull(),
            durationMs = builtInTracks.firstOrNull()?.durationMs ?: 0L,
            systemVolume = audioManager?.getStreamVolume(AudioManager.STREAM_MUSIC) ?: 6,
            maxVolume = (audioManager?.getStreamMaxVolume(AudioManager.STREAM_MUSIC) ?: 15).coerceAtLeast(1)
        )
    )
    val uiState: StateFlow<MediaUiState> = _uiState.asStateFlow()

    private val volumeObserver = object : ContentObserver(Handler(Looper.getMainLooper())) {
        override fun onChange(selfChange: Boolean) {
            refreshSystemVolume()
        }
    }

    private val controllerListener = object : Player.Listener {
        override fun onIsPlayingChanged(isPlaying: Boolean) {
            _uiState.update { it.copy(isPlaying = isPlaying, statusNote = if (isPlaying) null else it.statusNote) }
            if (isPlaying) {
                startProgressUpdater()
            } else {
                progressJob?.cancel()
            }
        }

        override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
            val ctrl = mediaController ?: return
            syncTrackFromMediaItem(mediaItem, ctrl)
        }

        override fun onPlaybackStateChanged(playbackState: Int) {
            val ctrl = mediaController ?: return
            if (playbackState == Player.STATE_READY) {
                val dur = ctrl.duration
                if (dur > 0L) {
                    _uiState.update { it.copy(durationMs = dur) }
                }
            }
        }

        override fun onShuffleModeEnabledChanged(shuffleModeEnabled: Boolean) {
            _uiState.update { it.copy(isShuffle = shuffleModeEnabled) }
        }

        override fun onRepeatModeChanged(repeatMode: Int) {
            _uiState.update { it.copy(isRepeat = repeatMode == Player.REPEAT_MODE_ONE) }
        }

        override fun onPlayerError(error: PlaybackException) {
            progressJob?.cancel()
            val fallbackTrack = _uiState.value.currentTrack
            if (fallbackTrack != null && _uiState.value.controlMode == MediaControlMode.INTERNAL_PLAYER) {
                runCatching { mediaController?.stop() }
                playTrackWithFallbackMediaPlayer(fallbackTrack)
            } else {
                _uiState.update {
                    it.copy(
                        isPlaying = false,
                        statusNote = "Ses dosyası açılamadı"
                    )
                }
            }
        }
    }

    init {
        runCatching {
            context.contentResolver.registerContentObserver(
                Settings.System.CONTENT_URI,
                true,
                volumeObserver
            )
        }
        refreshSystemVolume()
        connectToMediaService()
    }

    private fun connectToMediaService() {
        if (Build.FINGERPRINT.equals("robolectric", ignoreCase = true)) {
            return
        }
        runCatching {
            val sessionToken = SessionToken(context, ComponentName(context, TekbasAutoMediaService::class.java))
            val future = MediaController.Builder(context, sessionToken).buildAsync()
            controllerFuture = future
            future.addListener(
                {
                    val controller = runCatching { future.get() }.getOrNull() ?: return@addListener
                    mediaController = controller
                    controller.addListener(controllerListener)
                    if (mediaPlayer == null || controller.isPlaying) {
                        releasePlayerOnly()
                        syncStateFromController(controller)
                    }
                    if (lastHiddenBuiltInIds.isNotEmpty() || lastCustomUris.isNotEmpty()) {
                        syncPlaylist(lastCustomUris, lastHiddenBuiltInIds)
                    }
                },
                ContextCompat.getMainExecutor(context)
            )
        }
    }

    private fun syncStateFromController(controller: MediaController) {
        val currentItem = controller.currentMediaItem
        syncTrackFromMediaItem(currentItem, controller)
        val dur = controller.duration.takeIf { it > 0L }
            ?: _uiState.value.currentTrack?.durationMs
            ?: _uiState.value.durationMs
        _uiState.update {
            it.copy(
                isPlaying = controller.isPlaying,
                positionMs = controller.currentPosition.coerceAtLeast(0L),
                durationMs = dur,
                isShuffle = controller.shuffleModeEnabled,
                isRepeat = controller.repeatMode == Player.REPEAT_MODE_ONE
            )
        }
        if (controller.isPlaying) {
            startProgressUpdater()
        }
    }

    private fun syncTrackFromMediaItem(mediaItem: MediaItem?, controller: MediaController) {
        val targetId = mediaItem?.mediaId ?: return
        if (targetId in lastHiddenBuiltInIds) return
        val matched = _uiState.value.tracks.firstOrNull { it.id == targetId } ?: return
        val dur = controller.duration.takeIf { it > 0L } ?: matched.durationMs
        _uiState.update {
            it.copy(
                currentTrack = matched,
                durationMs = dur,
                positionMs = controller.currentPosition.coerceAtLeast(0L),
                statusNote = null
            )
        }
        scope.launch {
            val art = withContext(Dispatchers.IO) { extractAlbumArt(matched) }
            _uiState.update { state ->
                if (state.currentTrack?.id == matched.id) {
                    state.copy(currentAlbumArt = art)
                } else state
            }
        }
    }

    fun removeTrackImmediately(track: MediaTrack) {
        if (track.isBuiltIn) {
            lastHiddenBuiltInIds = lastHiddenBuiltInIds + track.id
        } else {
            val uri = track.contentUriString?.trim()
            if (!uri.isNullOrBlank()) {
                lastCustomUris = lastCustomUris.filterNot { it.trim() == uri }
            }
        }
        syncPlaylistJob?.cancel()
        val updatedTracks = _uiState.value.tracks.filterNot { it.id == track.id }
        val wasCurrent = _uiState.value.currentTrack?.id == track.id

        val ctrl = mediaController
        if (ctrl != null) {
            runCatching {
                val idx = (0 until ctrl.mediaItemCount).indexOfFirst { ctrl.getMediaItemAt(it).mediaId == track.id }
                if (idx >= 0) {
                    ctrl.removeMediaItem(idx)
                }
                if (updatedTracks.isEmpty()) {
                    ctrl.stop()
                    ctrl.clearMediaItems()
                }
            }
        } else if (wasCurrent) {
            releasePlayerOnly()
        }

        _uiState.update { current ->
            val nextCurrent = if (current.currentTrack?.id == track.id) {
                updatedTracks.firstOrNull()
            } else {
                current.currentTrack?.takeIf { c -> updatedTracks.any { it.id == c.id } } ?: updatedTracks.firstOrNull()
            }
            val sameTrack = current.currentTrack?.id == nextCurrent?.id && nextCurrent != null
            current.copy(
                tracks = updatedTracks,
                currentTrack = nextCurrent,
                isPlaying = if (updatedTracks.isEmpty() || (wasCurrent && ctrl == null)) false else current.isPlaying,
                positionMs = if (sameTrack) current.positionMs else 0L,
                durationMs = if (sameTrack) current.durationMs else (nextCurrent?.durationMs ?: 0L),
                currentAlbumArt = if (sameTrack) current.currentAlbumArt else null
            )
        }
    }

    fun syncPlaylist(uris: List<String>, hiddenBuiltInIds: Set<String> = emptySet()) {
        lastCustomUris = uris
        lastHiddenBuiltInIds = hiddenBuiltInIds
        syncPlaylistJob?.cancel()
        syncPlaylistJob = scope.launch {
            val customTracks = withContext(Dispatchers.IO) {
                uris.mapNotNull { uriStr ->
                    metadataCache[uriStr] ?: TekbasMediaCatalog.readMetadataForUri(context, uriStr)?.also {
                        metadataCache[uriStr] = it
                    }
                }
            }
            val visibleBuiltIn = builtInTracks.filter { it.id !in hiddenBuiltInIds }
            val combined = visibleBuiltIn + customTracks

            val previousCurrent = _uiState.value.currentTrack
            val currentRemoved = previousCurrent != null && combined.none { it.id == previousCurrent.id }

            val ctrl = mediaController
            if (ctrl != null) {
                runCatching {
                    val newIds = combined.map { it.id }
                    val ctrlIds = (0 until ctrl.mediaItemCount).map { ctrl.getMediaItemAt(it).mediaId }
                    if (combined.isEmpty()) {
                        ctrl.stop()
                        ctrl.clearMediaItems()
                    } else if (ctrlIds != newIds) {
                        val wasPlaying = ctrl.isPlaying
                        val pos = ctrl.currentPosition.coerceAtLeast(0L)
                        val activeId = ctrl.currentMediaItem?.mediaId
                        val items = combined.map { TekbasMediaCatalog.toMediaItem(context, it) }
                        val matchIdx = combined.indexOfFirst { it.id == activeId }
                        if (matchIdx >= 0) {
                            ctrl.setMediaItems(items, matchIdx, pos)
                            if (wasPlaying) ctrl.play()
                        } else {
                            ctrl.setMediaItems(items, 0, 0L)
                            ctrl.prepare()
                            if (wasPlaying) ctrl.play()
                        }
                    }
                }
            } else if (currentRemoved) {
                releasePlayerOnly()
            }

            _uiState.update { current ->
                val activeId = current.currentTrack?.id
                val preservedCurrent = combined.firstOrNull { it.id == activeId } ?: combined.firstOrNull()
                val sameTrack = current.currentTrack?.id == preservedCurrent?.id && preservedCurrent != null
                current.copy(
                    tracks = combined,
                    currentTrack = preservedCurrent,
                    isPlaying = if (combined.isEmpty() || (currentRemoved && ctrl == null)) false else current.isPlaying,
                    positionMs = if (sameTrack) current.positionMs else 0L,
                    durationMs = if (sameTrack && current.durationMs > 0L) {
                        current.durationMs
                    } else {
                        preservedCurrent?.durationMs ?: 0L
                    },
                    currentAlbumArt = if (sameTrack) current.currentAlbumArt else null
                )
            }
        }
    }

    private fun extractAlbumArt(track: MediaTrack): Bitmap? {
        val uriStr = track.contentUriString ?: return null
        val retriever = MediaMetadataRetriever()
        return try {
            retriever.setDataSource(context, Uri.parse(uriStr))
            val bytes = retriever.embeddedPicture ?: return null
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size, BitmapFactory.Options().apply { inPreferredConfig = Bitmap.Config.RGB_565 })?.let { CockpitNotificationBridgeService.downsampleBitmapSafe(it, 256) }
        } catch (_: Exception) {
            null
        } finally {
            runCatching { retriever.release() }
        }
    }

    fun setControlMode(mode: MediaControlMode) {
        if (mode == MediaControlMode.SYSTEM_MEDIA_KEYS) {
            runCatching { mediaController?.pause() }
            pauseInternalPlayback()
        }
        _uiState.update {
            it.copy(
                controlMode = mode,
                statusNote = if (mode == MediaControlMode.SYSTEM_MEDIA_KEYS) {
                    "Tuşlar aktif harici müzik uygulamasına yönlendirildi"
                } else null
            )
        }
    }

    fun togglePlayPause() {
        val state = _uiState.value
        if (state.controlMode == MediaControlMode.SYSTEM_MEDIA_KEYS) {
            sendMediaKey(KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE)
            _uiState.update { it.copy(statusNote = "Harici medya oynatıcıya Oynat/Duraklat gönderildi") }
            return
        }

        val ctrl = mediaController
        if (ctrl != null) {
            val handled = runCatching {
                if (ctrl.isPlaying) {
                    ctrl.pause()
                } else if (ctrl.mediaItemCount > 0) {
                    ctrl.prepare()
                    ctrl.play()
                } else {
                    val target = state.currentTrack ?: state.tracks.firstOrNull()
                    if (target == null) {
                        _uiState.update { it.copy(statusNote = "Önce Ses Ekle ile müzik seçin") }
                    } else {
                        playTrack(target)
                    }
                }
                true
            }.getOrDefault(false)
            if (handled) return
            val target = state.currentTrack ?: state.tracks.firstOrNull()
            if (target != null) {
                playTrackWithFallbackMediaPlayer(target)
            } else {
                _uiState.update { it.copy(statusNote = "Önce Ses Ekle ile müzik seçin") }
            }
            return
        }

        val player = mediaPlayer
        if (player != null) {
            if (runCatching { player.isPlaying }.getOrDefault(false)) {
                pauseInternalPlayback()
            } else {
                requestAudioFocus()
                runCatching {
                    player.setVolume(1f, 1f)
                    player.start()
                    _uiState.update { it.copy(isPlaying = true, statusNote = null) }
                    startProgressUpdater()
                }.onFailure {
                    val target = state.currentTrack ?: state.tracks.firstOrNull()
                    if (target != null) playTrack(target)
                }
            }
        } else {
            val target = state.currentTrack ?: state.tracks.firstOrNull()
            if (target == null) {
                _uiState.update { it.copy(statusNote = "Önce Ses Ekle ile müzik seçin") }
            } else {
                playTrack(target)
            }
        }
    }

    fun playTrack(track: MediaTrack) {
        _uiState.update {
            it.copy(
                controlMode = MediaControlMode.INTERNAL_PLAYER,
                currentTrack = track,
                positionMs = 0L,
                statusNote = null
            )
        }

        val ctrl = mediaController
        if (ctrl != null) {
            releasePlayerOnly()
            val started = runCatching {
                val tracks = _uiState.value.tracks.ifEmpty { listOf(track) }
                val controllerIndex = (0 until ctrl.mediaItemCount)
                    .indexOfFirst { ctrl.getMediaItemAt(it).mediaId == track.id }

                if (controllerIndex >= 0) {
                    ctrl.seekTo(controllerIndex, 0L)
                } else {
                    val items = tracks.map { TekbasMediaCatalog.toMediaItem(context, it) }
                    val targetIdx = tracks.indexOfFirst { it.id == track.id }.coerceAtLeast(0)
                    ctrl.setMediaItems(items, targetIdx, 0L)
                }
                ctrl.prepare()
                ctrl.play()
                true
            }.getOrDefault(false)

            if (started) {
                scope.launch {
                    val art = withContext(Dispatchers.IO) { extractAlbumArt(track) }
                    _uiState.update { state ->
                        if (state.currentTrack?.id == track.id) {
                            state.copy(currentAlbumArt = art)
                        } else state
                    }
                }
                return
            }
        }

        playTrackWithFallbackMediaPlayer(track)
    }

    private fun playTrackWithFallbackMediaPlayer(track: MediaTrack) {
        releasePlayerOnly()
        requestAudioFocus()

        scope.launch {
            val art = withContext(Dispatchers.IO) { extractAlbumArt(track) }
            val createdPlayer = withContext(Dispatchers.IO) {
                runCatching {
                    MediaPlayer().apply {
                    CabinAudioDspManager.publishAudioSessionId(context, this.audioSessionId)
                        setAudioAttributes(
                            AudioAttributes.Builder()
                                .setUsage(AudioAttributes.USAGE_MEDIA)
                                .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                                .build()
                        )
                        if (track.rawResId != null) {
                            val afd = context.resources.openRawResourceFd(track.rawResId)
                            setDataSource(afd.fileDescriptor, afd.startOffset, afd.length)
                            afd.close()
                        } else if (track.contentUriString != null) {
                            setDataSource(context, Uri.parse(track.contentUriString))
                        }
                        prepare()
                        setOnCompletionListener {
                            onTrackCompleted()
                        }
                        setOnErrorListener { _, _, _ ->
                            progressJob?.cancel()
                            _uiState.update {
                                it.copy(isPlaying = false, statusNote = "Ses oynatma hatası")
                            }
                            true
                        }
                    }
                }.getOrNull()
            }

            if (createdPlayer == null) {
                _uiState.update {
                    it.copy(
                        isPlaying = false,
                        currentAlbumArt = null,
                        statusNote = "Ses dosyası açılamadı"
                    )
                }
                return@launch
            }

            mediaPlayer = createdPlayer
            val realDuration = createdPlayer.duration.toLong().coerceAtLeast(track.durationMs)
            createdPlayer.start()
            _uiState.update {
                it.copy(
                    currentTrack = track,
                    isPlaying = true,
                    positionMs = 0L,
                    durationMs = realDuration,
                    currentAlbumArt = art,
                    statusNote = null
                )
            }
            startProgressUpdater()
        }
    }

    private fun onTrackCompleted() {
        val state = _uiState.value
        if (state.isRepeat) {
            state.currentTrack?.let { playTrack(it) }
        } else {
            nextTrack()
        }
    }

    fun nextTrack() {
        val state = _uiState.value
        if (state.controlMode == MediaControlMode.SYSTEM_MEDIA_KEYS) {
            sendMediaKey(KeyEvent.KEYCODE_MEDIA_NEXT)
            _uiState.update { it.copy(statusNote = "Harici medyada sonraki parçaya geçildi") }
            return
        }

        val ctrl = mediaController
        if (ctrl != null && ctrl.mediaItemCount > 0) {
            if (ctrl.hasNextMediaItem()) {
                ctrl.seekToNextMediaItem()
            } else {
                ctrl.seekTo(0, 0L)
            }
            ctrl.prepare()
            ctrl.play()
            return
        }

        val list = state.tracks
        if (list.isEmpty()) return
        val next = if (state.isShuffle && list.size > 1) {
            list.filter { it.id != state.currentTrack?.id }.random()
        } else {
            val idx = list.indexOfFirst { it.id == state.currentTrack?.id }
            list[(idx + 1) % list.size]
        }
        playTrack(next)
    }

    fun previousTrack() {
        val state = _uiState.value
        if (state.controlMode == MediaControlMode.SYSTEM_MEDIA_KEYS) {
            sendMediaKey(KeyEvent.KEYCODE_MEDIA_PREVIOUS)
            _uiState.update { it.copy(statusNote = "Harici medyada önceki parçaya geçildi") }
            return
        }

        val ctrl = mediaController
        if (ctrl != null && ctrl.mediaItemCount > 0) {
            if (ctrl.currentPosition > 3000L) {
                ctrl.seekTo(0L)
            } else if (ctrl.hasPreviousMediaItem()) {
                ctrl.seekToPreviousMediaItem()
                ctrl.prepare()
                ctrl.play()
            } else {
                ctrl.seekTo(ctrl.mediaItemCount - 1, 0L)
                ctrl.prepare()
                ctrl.play()
            }
            return
        }

        val player = mediaPlayer
        if (player != null && player.currentPosition > 3000) {
            seekTo(0L)
            return
        }
        val list = state.tracks
        if (list.isEmpty()) return
        val idx = list.indexOfFirst { it.id == state.currentTrack?.id }.coerceAtLeast(0)
        val prevIdx = if (idx - 1 < 0) list.lastIndex else idx - 1
        playTrack(list[prevIdx])
    }

    fun seekTo(positionMs: Long) {
        val ctrl = mediaController
        if (ctrl != null) {
            val dur = ctrl.duration.takeIf { it > 0L } ?: _uiState.value.durationMs
            val clamped = positionMs.coerceIn(0L, dur.coerceAtLeast(0L))
            ctrl.seekTo(clamped)
            _uiState.update { it.copy(positionMs = clamped) }
            return
        }

        val player = mediaPlayer ?: return
        val clamped = positionMs.coerceIn(0L, player.duration.toLong().coerceAtLeast(0L))
        runCatching {
            player.seekTo(clamped.toInt())
            _uiState.update { it.copy(positionMs = clamped) }
        }
    }

    fun toggleShuffle() {
        val newShuffle = !_uiState.value.isShuffle
        mediaController?.shuffleModeEnabled = newShuffle
        _uiState.update { it.copy(isShuffle = newShuffle) }
    }

    fun toggleRepeat() {
        val newRepeat = !_uiState.value.isRepeat
        mediaController?.repeatMode = if (newRepeat) Player.REPEAT_MODE_ONE else Player.REPEAT_MODE_ALL
        _uiState.update { it.copy(isRepeat = newRepeat) }
    }

    private fun isStreamMuted(am: AudioManager): Boolean {
        return runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                am.isStreamMute(AudioManager.STREAM_MUSIC)
            } else {
                false
            }
        }.getOrDefault(false)
    }

    fun setSystemVolume(level: Int) {
        val am = audioManager ?: return
        val max = am.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
        val target = level.coerceIn(0, max)
        if (target > 0) {
            lastNonZeroVolume = target
            runCatching {
                am.adjustStreamVolume(AudioManager.STREAM_MUSIC, AudioManager.ADJUST_UNMUTE, 0)
            }
            runCatching { mediaPlayer?.setVolume(1.0f, 1.0f) }
            runCatching { mediaController?.volume = 1.0f }
        }
        runCatching {
            am.setStreamVolume(AudioManager.STREAM_MUSIC, target, AudioManager.FLAG_SHOW_UI)
        }
        if (target > 0 && runCatching { am.getStreamVolume(AudioManager.STREAM_MUSIC) }.getOrDefault(target) == 0) {
            runCatching {
                am.adjustStreamVolume(AudioManager.STREAM_MUSIC, AudioManager.ADJUST_RAISE, 0)
            }
        }
        _uiState.update {
            it.copy(
                systemVolume = target,
                maxVolume = max,
                isMuted = target == 0
            )
        }
    }

    fun unmute() {
        val am = audioManager ?: return
        val max = am.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
        val restoreLevel = lastNonZeroVolume.takeIf { it > 0 } ?: (max * 0.45f).toInt().coerceAtLeast(2)
        setSystemVolume(restoreLevel)
    }

    fun toggleMute() {
        val am = audioManager ?: return
        val current = am.getStreamVolume(AudioManager.STREAM_MUSIC)
        val max = am.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
        val currentlyMuted = _uiState.value.isMuted || current == 0 || isStreamMuted(am)
        if (!currentlyMuted && current > 0) {
            lastNonZeroVolume = current
            setSystemVolume(0)
        } else {
            val restoreLevel = lastNonZeroVolume.takeIf { it > 0 } ?: (max * 0.45f).toInt().coerceAtLeast(2)
            setSystemVolume(restoreLevel)
        }
    }

    fun refreshSystemVolume() {
        val am = audioManager ?: return
        val current = am.getStreamVolume(AudioManager.STREAM_MUSIC)
        val max = am.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
        if (current > 0) {
            lastNonZeroVolume = current
        }
        val muted = current == 0 || isStreamMuted(am)
        _uiState.update {
            it.copy(
                systemVolume = current,
                maxVolume = max,
                isMuted = muted
            )
        }
    }

    private fun pauseInternalPlayback() {
        runCatching {
            if (mediaPlayer?.isPlaying == true) {
                mediaPlayer?.pause()
            }
        }
        progressJob?.cancel()
        _uiState.update { it.copy(isPlaying = false) }
    }

    private fun startProgressUpdater() {
        progressJob?.cancel()
        progressJob = scope.launch {
            while (true) {
                val ctrl = mediaController
                if (ctrl != null) {
                    if (ctrl.isPlaying) {
                        val pos = ctrl.currentPosition.coerceAtLeast(0L)
                        val dur = ctrl.duration.takeIf { it > 0L }
                        _uiState.update {
                            it.copy(
                                positionMs = pos,
                                durationMs = dur ?: it.durationMs
                            )
                        }
                    }
                } else {
                    val player = mediaPlayer
                    if (player != null && runCatching { player.isPlaying }.getOrDefault(false)) {
                        _uiState.update {
                            it.copy(
                                positionMs = runCatching { player.currentPosition.toLong() }.getOrDefault(it.positionMs),
                                durationMs = runCatching { player.duration.toLong() }.getOrDefault(it.durationMs).coerceAtLeast(it.durationMs)
                            )
                        }
                    }
                }
                delay(500L)
            }
        }
    }

    private fun sendMediaKey(keyCode: Int) {
        val am = audioManager ?: return
        val downEvent = KeyEvent(KeyEvent.ACTION_DOWN, keyCode)
        val upEvent = KeyEvent(KeyEvent.ACTION_UP, keyCode)
        runCatching {
            am.dispatchMediaKeyEvent(downEvent)
            am.dispatchMediaKeyEvent(upEvent)
        }
    }

    private fun requestAudioFocus(): Boolean {
        val am = audioManager ?: return true
        return runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                val focusReq = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN)
                    .setAudioAttributes(
                        AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_MEDIA)
                            .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                            .build()
                    )
                    .setWillPauseWhenDucked(false)
                    .setOnAudioFocusChangeListener { focusChange ->
                        when (focusChange) {
                            AudioManager.AUDIOFOCUS_LOSS,
                            AudioManager.AUDIOFOCUS_LOSS_TRANSIENT -> pauseInternalPlayback()
                            AudioManager.AUDIOFOCUS_LOSS_TRANSIENT_CAN_DUCK -> {
                                runCatching { mediaPlayer?.setVolume(0.25f, 0.25f) }
                            }
                            AudioManager.AUDIOFOCUS_GAIN -> {
                                runCatching { mediaPlayer?.setVolume(1.0f, 1.0f) }
                            }
                        }
                    }
                    .build()
                audioFocusRequest = focusReq
                am.requestAudioFocus(focusReq) == AudioManager.AUDIOFOCUS_REQUEST_GRANTED
            } else {
                @Suppress("DEPRECATION")
                am.requestAudioFocus(
                    null,
                    AudioManager.STREAM_MUSIC,
                    AudioManager.AUDIOFOCUS_GAIN
                ) == AudioManager.AUDIOFOCUS_REQUEST_GRANTED
            }
        }.getOrDefault(true)
    }

    private fun releasePlayerOnly() {
        progressJob?.cancel()
        runCatching {
            mediaPlayer?.stop()
        }
        runCatching {
            mediaPlayer?.release()
        }
        mediaPlayer = null
    }

    fun release() {
        runCatching { context.contentResolver.unregisterContentObserver(volumeObserver) }
        mediaController?.removeListener(controllerListener)
        controllerFuture?.let { future ->
            runCatching { MediaController.releaseFuture(future) }
        }
        controllerFuture = null
        mediaController = null
        releasePlayerOnly()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            audioFocusRequest?.let { req -> runCatching { audioManager?.abandonAudioFocusRequest(req) } }
        }
    }
}
