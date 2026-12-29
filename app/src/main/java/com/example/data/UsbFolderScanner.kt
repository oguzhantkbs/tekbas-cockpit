package com.example.data

import android.content.ContentUris
import android.content.Context
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

data class UsbAudioFolder(
    val folderName: String,
    val tracks: List<MediaTrack>
)

object UsbFolderScanner {

    suspend fun scanFolders(context: Context): List<UsbAudioFolder> = withContext(Dispatchers.IO) {
        val resolver = context.contentResolver
        val isApi29Plus = Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q

        val volumeUris: List<Uri> = if (isApi29Plus) {
            runCatching {
                MediaStore.getExternalVolumeNames(context)
                    .map { MediaStore.Audio.Media.getContentUri(it) }
                    .ifEmpty { listOf(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI) }
            }.getOrDefault(listOf(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI))
        } else {
            listOf(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI)
        }

        @Suppress("DEPRECATION")
        val projection = if (isApi29Plus) {
            arrayOf(
                MediaStore.Audio.Media._ID,
                MediaStore.Audio.Media.TITLE,
                MediaStore.Audio.Media.ARTIST,
                MediaStore.Audio.Media.DURATION,
                MediaStore.Audio.Media.RELATIVE_PATH,
                MediaStore.Audio.Media.DATA
            )
        } else {
            arrayOf(
                MediaStore.Audio.Media._ID,
                MediaStore.Audio.Media.TITLE,
                MediaStore.Audio.Media.ARTIST,
                MediaStore.Audio.Media.DURATION,
                MediaStore.Audio.Media.DATA
            )
        }

        val selection = "${MediaStore.Audio.Media.IS_MUSIC} != 0"
        val sortOrder = if (isApi29Plus) {
            "${MediaStore.Audio.Media.RELATIVE_PATH} ASC, ${MediaStore.Audio.Media.TITLE} ASC"
        } else {
            "${MediaStore.Audio.Media.TITLE} ASC"
        }

        val grouped = linkedMapOf<String, MutableList<MediaTrack>>()
        val seenUris = hashSetOf<String>()

        for (volumeUri in volumeUris) {
            runCatching {
                resolver.query(volumeUri, projection, selection, null, sortOrder)?.use { cursor ->
                    val idIdx = cursor.getColumnIndex(MediaStore.Audio.Media._ID)
                    val titleIdx = cursor.getColumnIndex(MediaStore.Audio.Media.TITLE)
                    val artistIdx = cursor.getColumnIndex(MediaStore.Audio.Media.ARTIST)
                    val durIdx = cursor.getColumnIndex(MediaStore.Audio.Media.DURATION)
                    val relIdx = if (isApi29Plus) cursor.getColumnIndex(MediaStore.Audio.Media.RELATIVE_PATH) else -1
                    @Suppress("DEPRECATION")
                    val dataIdx = cursor.getColumnIndex(MediaStore.Audio.Media.DATA)

                    while (cursor.moveToNext()) {
                        val id = if (idIdx >= 0) cursor.getLong(idIdx) else continue
                        val uri = ContentUris.withAppendedId(volumeUri, id)
                        val uriStr = uri.toString()
                        if (!seenUris.add(uriStr)) continue

                        val title = if (titleIdx >= 0) cursor.getString(titleIdx).orEmpty().ifBlank { "Parça $id" } else "Parça $id"
                        val artist = if (artistIdx >= 0) cursor.getString(artistIdx).orEmpty().ifBlank { "Bilinmeyen Sanatçı" } else "Bilinmeyen Sanatçı"
                        val durationMs = if (durIdx >= 0) cursor.getLong(durIdx).coerceAtLeast(0L) else 0L
                        val relPath = if (relIdx >= 0) cursor.getString(relIdx).orEmpty() else ""
                        val rawPath = if (dataIdx >= 0) cursor.getString(dataIdx).orEmpty() else ""

                        val folderName = when {
                            relPath.isNotBlank() -> relPath.trim('/', '\\').split('/', '\\').lastOrNull().orEmpty().ifBlank { "USB / Müzik" }
                            rawPath.contains('/') -> rawPath.substringBeforeLast('/').substringAfterLast('/').ifBlank { "USB / Müzik" }
                            else -> "USB / Müzik"
                        }

                        val track = MediaTrack(
                            id = "usb_${uriStr.hashCode()}",
                            title = title,
                            artist = artist,
                            sourceLabel = folderName,
                            durationMs = durationMs,
                            contentUriString = uriStr,
                            isBuiltIn = false
                        )
                        grouped.getOrPut(folderName) { mutableListOf() }.add(track)
                    }
                }
            }
        }

        grouped.map { (folder, tracks) -> UsbAudioFolder(folder, tracks) }
    }
}