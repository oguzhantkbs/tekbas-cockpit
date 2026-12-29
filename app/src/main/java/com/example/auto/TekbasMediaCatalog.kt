package com.example.auto

import android.content.ContentResolver
import android.content.Context
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.provider.OpenableColumns
import androidx.annotation.OptIn
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.RawResourceDataSource
import com.example.R
import com.example.data.MediaTrack
import java.util.Locale

object TekbasMediaCatalog {
    const val ROOT_ID = "tekbas_root"
    const val TAB_ALL_ID = "tab_all"
    const val TAB_CABIN_ID = "tab_cabin"
    const val TAB_LOCAL_ID = "tab_local"

    fun builtInTracks(): List<MediaTrack> = emptyList()

    fun readMetadataForUri(context: Context, uriString: String): MediaTrack? {
        val uri = runCatching { Uri.parse(uriString) }.getOrNull() ?: return null
        var title: String? = null
        var artist: String? = null
        var duration = 0L

        val retriever = MediaMetadataRetriever()
        try {
            retriever.setDataSource(context, uri)
            title = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_TITLE)
            artist = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ARTIST)
            duration = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
                ?.toLongOrNull() ?: 0L
        } catch (_: Exception) {
            // File might no longer be accessible
        } finally {
            runCatching { retriever.release() }
        }

        if (title.isNullOrBlank()) {
            title = queryDisplayName(context, uri) ?: "Yerel Ses Dosyası"
        }

        return MediaTrack(
            id = "uri_$uriString",
            title = title.substringBeforeLast("."),
            artist = artist?.takeIf { it.isNotBlank() } ?: "Cihaz Belleği",
            sourceLabel = "Yerel Dosya",
            durationMs = duration,
            contentUriString = uriString,
            isBuiltIn = false
        )
    }

    private fun queryDisplayName(context: Context, uri: Uri): String? {
        return runCatching {
            context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
                ?.use { cursor ->
                    if (cursor.moveToFirst()) {
                        val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                        if (idx >= 0) cursor.getString(idx) else null
                    } else null
                }
        }.getOrNull()
    }

    fun buildRootItem(): MediaItem {
        return MediaItem.Builder()
            .setMediaId(ROOT_ID)
            .setMediaMetadata(
                MediaMetadata.Builder()
                    .setTitle("Tekbaş Oto")
                    .setIsBrowsable(true)
                    .setIsPlayable(false)
                    .setMediaType(MediaMetadata.MEDIA_TYPE_FOLDER_MIXED)
                    .build()
            )
            .build()
    }

    fun buildBrowseTabs(
        context: Context,
        hasLocalTracks: Boolean,
        hasCabinTracks: Boolean = true
    ): List<MediaItem> {
        val iconUri = drawableUri(context, R.drawable.ic_tekbas_auto_attribution)
        val tabs = mutableListOf(
            browsableFolderItem(
                id = TAB_ALL_ID,
                title = "Tüm Parçalar",
                subtitle = "Tekbaş Oto Çalma Listesi",
                artworkUri = iconUri
            )
        )
        if (hasCabinTracks) {
            tabs.add(
                browsableFolderItem(
                    id = TAB_CABIN_ID,
                    title = "Tekbaş Kabin",
                    subtitle = "Dahili Sürüş Sesleri",
                    artworkUri = iconUri
                )
            )
        }
        if (hasLocalTracks) {
            tabs.add(
                browsableFolderItem(
                    id = TAB_LOCAL_ID,
                    title = "Cihaz Müziği",
                    subtitle = "Eklenen Ses Dosyaları",
                    artworkUri = iconUri
                )
            )
        }
        return tabs
    }

    private fun browsableFolderItem(
        id: String,
        title: String,
        subtitle: String,
        artworkUri: Uri
    ): MediaItem {
        return MediaItem.Builder()
            .setMediaId(id)
            .setMediaMetadata(
                MediaMetadata.Builder()
                    .setTitle(title)
                    .setSubtitle(subtitle)
                    .setArtworkUri(artworkUri)
                    .setIsBrowsable(true)
                    .setIsPlayable(false)
                    .setMediaType(MediaMetadata.MEDIA_TYPE_FOLDER_PLAYLISTS)
                    .build()
            )
            .build()
    }

    @OptIn(UnstableApi::class)
    fun toMediaItem(context: Context, track: MediaTrack): MediaItem {
        val uri: Uri = when {
            track.rawResId != null -> RawResourceDataSource.buildRawResourceUri(track.rawResId)
            track.contentUriString != null -> Uri.parse(track.contentUriString)
            else -> Uri.EMPTY
        }
        val defaultArtUri = drawableUri(context, R.drawable.default_album_art_1797536967659)

        val metadata = MediaMetadata.Builder()
            .setTitle(track.title)
            .setArtist(track.artist)
            .setAlbumTitle("Tekbaş Oto • ${track.sourceLabel}")
            .setSubtitle("${track.artist} • ${track.sourceLabel}")
            .setArtworkUri(defaultArtUri)
            .setIsBrowsable(false)
            .setIsPlayable(true)
            .setMediaType(MediaMetadata.MEDIA_TYPE_MUSIC)
            .build()

        return MediaItem.Builder()
            .setMediaId(track.id)
            .setUri(uri)
            .setMediaMetadata(metadata)
            .build()
    }

    fun filterForSearch(tracks: List<MediaTrack>, query: String): List<MediaTrack> {
        val q = query.trim().lowercase(Locale.forLanguageTag("tr-TR"))
        if (q.isBlank()) return tracks
        return tracks.filter {
            it.title.lowercase(Locale.forLanguageTag("tr-TR")).contains(q) ||
                it.artist.lowercase(Locale.forLanguageTag("tr-TR")).contains(q) ||
                it.sourceLabel.lowercase(Locale.forLanguageTag("tr-TR")).contains(q)
        }.ifEmpty { tracks }
    }

    private fun drawableUri(context: Context, resId: Int): Uri {
        return Uri.Builder()
            .scheme(ContentResolver.SCHEME_ANDROID_RESOURCE)
            .authority(context.packageName)
            .appendPath("drawable")
            .appendPath(context.resources.getResourceEntryName(resId))
            .build()
    }
}
