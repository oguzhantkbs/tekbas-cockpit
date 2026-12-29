package com.example.auto

import android.app.PendingIntent
import android.content.Intent
import androidx.annotation.OptIn
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.session.LibraryResult
import androidx.media3.session.MediaLibraryService
import androidx.media3.session.MediaSession
import androidx.media3.session.SessionError
import com.example.MainActivity
import com.example.data.CockpitPreferencesRepository
import com.example.data.MediaTrack
import com.google.common.collect.ImmutableList
import com.google.common.util.concurrent.Futures
import com.google.common.util.concurrent.ListenableFuture
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@OptIn(UnstableApi::class)
class TekbasAutoMediaService : MediaLibraryService() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var mediaLibrarySession: MediaLibrarySession? = null
    private lateinit var player: ExoPlayer

    @Volatile
    private var catalogTracks: List<MediaTrack> = TekbasMediaCatalog.builtInTracks()

    override fun onCreate() {
        super.onCreate()

        player = com.example.data.HiFiAudioConfigurer.createBuilder(this)
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(C.USAGE_MEDIA)
                    .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC)
                    .build(),
                true
            )
            .setHandleAudioBecomingNoisy(true)
            .build()

        player.repeatMode = Player.REPEAT_MODE_ALL
        if (catalogTracks.isNotEmpty()) {
            val initialItems = catalogTracks.map { TekbasMediaCatalog.toMediaItem(this, it) }
            player.setMediaItems(initialItems)
            player.prepare()
        }

        val launchIntent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val sessionActivityPendingIntent = PendingIntent.getActivity(
            this,
            100,
            launchIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        mediaLibrarySession = MediaLibrarySession.Builder(this, com.example.data.HiFiAudioConfigurer.attachDsp(this, player), LibrarySessionCallback())
            .setSessionActivity(sessionActivityPendingIntent)
            .build()

        observeUserTracks()
    }

    private fun observeUserTracks() {
        val prefsRepo = CockpitPreferencesRepository(applicationContext)
        serviceScope.launch {
            prefsRepo.preferencesFlow
                .map { it.customAudioUris to it.hiddenBuiltInTrackIds }
                .distinctUntilChanged()
                .collect { (uris, hiddenIds) ->
                    val customTracks = withContext(Dispatchers.IO) {
                        uris.mapNotNull { TekbasMediaCatalog.readMetadataForUri(applicationContext, it) }
                    }
                    val cabinTracks = TekbasMediaCatalog.builtInTracks().filter { it.id !in hiddenIds }
                    val updated = cabinTracks + customTracks
                    catalogTracks = updated
                    syncPlayerPlaylistPreservingCurrent(updated)
                    val tabCount = 1 + (if (cabinTracks.isNotEmpty()) 1 else 0) + (if (customTracks.isNotEmpty()) 1 else 0)
                    mediaLibrarySession?.notifyChildrenChanged(TekbasMediaCatalog.ROOT_ID, tabCount, null)
                    mediaLibrarySession?.notifyChildrenChanged(TekbasMediaCatalog.TAB_ALL_ID, updated.size, null)
                    mediaLibrarySession?.notifyChildrenChanged(TekbasMediaCatalog.TAB_CABIN_ID, cabinTracks.size, null)
                    mediaLibrarySession?.notifyChildrenChanged(TekbasMediaCatalog.TAB_LOCAL_ID, customTracks.size, null)
                }
        }
    }

    private fun syncPlayerPlaylistPreservingCurrent(tracks: List<MediaTrack>) {
        if (tracks.isEmpty()) {
            player.stop()
            player.clearMediaItems()
            return
        }
        val newItems = tracks.map { TekbasMediaCatalog.toMediaItem(this, it) }
        val newIds = newItems.map { it.mediaId }
        val currentIds = (0 until player.mediaItemCount).map { player.getMediaItemAt(it).mediaId }
        if (currentIds == newIds) {
            return
        }

        val currentId = player.currentMediaItem?.mediaId
        val wasPlaying = player.isPlaying
        val currentPos = player.currentPosition.coerceAtLeast(0L)
        val matchingIndex = newItems.indexOfFirst { it.mediaId == currentId }

        if (matchingIndex >= 0 && player.mediaItemCount > 0) {
            player.setMediaItems(newItems, matchingIndex, currentPos)
            if (wasPlaying) player.play()
        } else {
            player.setMediaItems(newItems, 0, 0L)
            player.prepare()
            if (wasPlaying) player.play()
        }
    }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaLibrarySession? {
        return mediaLibrarySession
    }

    override fun onTaskRemoved(rootIntent: Intent?) {
        if (!player.playWhenReady || player.mediaItemCount == 0 || player.playbackState == Player.STATE_ENDED) {
            stopSelf()
        }
    }

    override fun onDestroy() {
        mediaLibrarySession?.run {
            player.release()
            release()
            mediaLibrarySession = null
        }
        serviceScope.cancel()
        super.onDestroy()
    }

    private inner class LibrarySessionCallback : MediaLibrarySession.Callback {

        override fun onConnect(
            session: MediaSession,
            controller: MediaSession.ControllerInfo
        ): MediaSession.ConnectionResult {
            return MediaSession.ConnectionResult.AcceptedResultBuilder(session).build()
        }

        override fun onGetLibraryRoot(
            session: MediaLibrarySession,
            browser: MediaSession.ControllerInfo,
            params: LibraryParams?
        ): ListenableFuture<LibraryResult<MediaItem>> {
            return Futures.immediateFuture(
                LibraryResult.ofItem(TekbasMediaCatalog.buildRootItem(), params)
            )
        }

        override fun onGetChildren(
            session: MediaLibrarySession,
            browser: MediaSession.ControllerInfo,
            parentId: String,
            page: Int,
            pageSize: Int,
            params: LibraryParams?
        ): ListenableFuture<LibraryResult<ImmutableList<MediaItem>>> {
            val allTracks = catalogTracks
            val localTracks = allTracks.filter { !it.isBuiltIn }
            val cabinTracks = allTracks.filter { it.isBuiltIn }

            val items: List<MediaItem> = when (parentId) {
                TekbasMediaCatalog.ROOT_ID ->
                    TekbasMediaCatalog.buildBrowseTabs(
                        applicationContext,
                        hasLocalTracks = localTracks.isNotEmpty(),
                        hasCabinTracks = cabinTracks.isNotEmpty()
                    )
                TekbasMediaCatalog.TAB_ALL_ID ->
                    allTracks.map { TekbasMediaCatalog.toMediaItem(applicationContext, it) }
                TekbasMediaCatalog.TAB_CABIN_ID ->
                    cabinTracks.map { TekbasMediaCatalog.toMediaItem(applicationContext, it) }
                TekbasMediaCatalog.TAB_LOCAL_ID ->
                    localTracks.map { TekbasMediaCatalog.toMediaItem(applicationContext, it) }
                else -> emptyList()
            }

            return Futures.immediateFuture(
                LibraryResult.ofItemList(ImmutableList.copyOf(items), params)
            )
        }

        override fun onGetItem(
            session: MediaLibrarySession,
            browser: MediaSession.ControllerInfo,
            mediaId: String
        ): ListenableFuture<LibraryResult<MediaItem>> {
            val item = resolveSingleItem(mediaId)
            return if (item != null) {
                Futures.immediateFuture(LibraryResult.ofItem(item, null))
            } else {
                Futures.immediateFuture(LibraryResult.ofError(SessionError.ERROR_BAD_VALUE))
            }
        }

        override fun onAddMediaItems(
            mediaSession: MediaSession,
            controller: MediaSession.ControllerInfo,
            mediaItems: MutableList<MediaItem>
        ): ListenableFuture<MutableList<MediaItem>> {
            val resolved = resolveRequestedMediaItems(mediaItems).toMutableList()
            return Futures.immediateFuture(resolved)
        }

        override fun onSetMediaItems(
            mediaSession: MediaSession,
            controller: MediaSession.ControllerInfo,
            mediaItems: MutableList<MediaItem>,
            startIndex: Int,
            startPositionMs: Long
        ): ListenableFuture<MediaSession.MediaItemsWithStartPosition> {
            val allItems = catalogTracks.map { TekbasMediaCatalog.toMediaItem(applicationContext, it) }
            if (mediaItems.isEmpty()) {
                return Futures.immediateFuture(
                    MediaSession.MediaItemsWithStartPosition(allItems, 0, 0L)
                )
            }

            val firstId = mediaItems.first().mediaId
            return when (firstId) {
                TekbasMediaCatalog.TAB_ALL_ID,
                TekbasMediaCatalog.ROOT_ID -> Futures.immediateFuture(
                    MediaSession.MediaItemsWithStartPosition(allItems, 0, 0L)
                )
                TekbasMediaCatalog.TAB_CABIN_ID -> {
                    val cabinItems = catalogTracks.filter { it.isBuiltIn }
                        .map { TekbasMediaCatalog.toMediaItem(applicationContext, it) }
                    Futures.immediateFuture(
                        MediaSession.MediaItemsWithStartPosition(cabinItems, 0, 0L)
                    )
                }
                TekbasMediaCatalog.TAB_LOCAL_ID -> {
                    val localItems = catalogTracks.filter { !it.isBuiltIn }
                        .map { TekbasMediaCatalog.toMediaItem(applicationContext, it) }
                        .ifEmpty { allItems }
                    Futures.immediateFuture(
                        MediaSession.MediaItemsWithStartPosition(localItems, 0, 0L)
                    )
                }
                else -> {
                    val resolved = resolveRequestedMediaItems(mediaItems)
                    // If Android Auto tapped a single song from browse tree, queue full playlist starting at that track
                    if (resolved.size == 1) {
                        val targetId = resolved.first().mediaId
                        val idxInAll = allItems.indexOfFirst { it.mediaId == targetId }
                        if (idxInAll >= 0) {
                            return Futures.immediateFuture(
                                MediaSession.MediaItemsWithStartPosition(
                                    allItems,
                                    idxInAll,
                                    startPositionMs.coerceAtLeast(0L)
                                )
                            )
                        }
                    }
                    Futures.immediateFuture(
                        MediaSession.MediaItemsWithStartPosition(
                            resolved.ifEmpty { allItems },
                            startIndex.coerceIn(0, (resolved.size - 1).coerceAtLeast(0)),
                            startPositionMs.coerceAtLeast(0L)
                        )
                    )
                }
            }
        }

        override fun onSearch(
            session: MediaLibrarySession,
            browser: MediaSession.ControllerInfo,
            query: String,
            params: LibraryParams?
        ): ListenableFuture<LibraryResult<Void>> {
            val matches = TekbasMediaCatalog.filterForSearch(catalogTracks, query)
            session.notifySearchResultChanged(browser, query, matches.size, params)
            return Futures.immediateFuture(LibraryResult.ofVoid())
        }

        override fun onGetSearchResult(
            session: MediaLibrarySession,
            browser: MediaSession.ControllerInfo,
            query: String,
            page: Int,
            pageSize: Int,
            params: LibraryParams?
        ): ListenableFuture<LibraryResult<ImmutableList<MediaItem>>> {
            val matches = TekbasMediaCatalog.filterForSearch(catalogTracks, query)
                .map { TekbasMediaCatalog.toMediaItem(applicationContext, it) }
            return Futures.immediateFuture(
                LibraryResult.ofItemList(ImmutableList.copyOf(matches), params)
            )
        }

        private fun resolveSingleItem(mediaId: String): MediaItem? {
            if (mediaId == TekbasMediaCatalog.ROOT_ID) {
                return TekbasMediaCatalog.buildRootItem()
            }
            val tabs = TekbasMediaCatalog.buildBrowseTabs(
                applicationContext,
                hasLocalTracks = catalogTracks.any { !it.isBuiltIn },
                hasCabinTracks = catalogTracks.any { it.isBuiltIn }
            )
            tabs.firstOrNull { it.mediaId == mediaId }?.let { return it }

            val track = catalogTracks.firstOrNull { it.id == mediaId } ?: return null
            return TekbasMediaCatalog.toMediaItem(applicationContext, track)
        }

        private fun resolveRequestedMediaItems(requested: List<MediaItem>): List<MediaItem> {
            return requested.mapNotNull { req ->
                if (req.localConfiguration != null) {
                    req
                } else {
                    val track = catalogTracks.firstOrNull { it.id == req.mediaId }
                        ?: catalogTracks.firstOrNull {
                            val searchQuery = req.requestMetadata.searchQuery
                            !searchQuery.isNullOrBlank() &&
                                it.title.contains(searchQuery, ignoreCase = true)
                        }
                        ?: catalogTracks.firstOrNull()
                    track?.let { TekbasMediaCatalog.toMediaItem(applicationContext, it) }
                }
            }
        }
    }
}
