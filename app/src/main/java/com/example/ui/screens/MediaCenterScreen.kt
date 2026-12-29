package com.example.ui.screens

import android.app.Activity
import android.content.Intent
import android.net.Uri
import android.provider.MediaStore
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Repeat
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.AppCategory
import com.example.data.InstalledAppInfo
import com.example.data.MediaControlMode
import com.example.data.MediaTrack
import com.example.data.MediaUiState
import com.example.ui.components.EqualizerBars
import androidx.compose.material.icons.filled.Restore
import androidx.compose.ui.text.style.TextAlign
import com.example.ui.theme.LocalCockpitPalette
import java.util.Locale

@Composable
fun MediaCenterScreen(
    mediaState: MediaUiState,
    installedMediaApps: List<InstalledAppInfo>,
    onTogglePlayPause: () -> Unit,
    onPlayTrack: (MediaTrack) -> Unit,
    onNextTrack: () -> Unit,
    onPrevTrack: () -> Unit,
    onSeekTo: (Long) -> Unit,
    onToggleShuffle: () -> Unit,
    onToggleRepeat: () -> Unit,
    onSelectControlMode: (MediaControlMode) -> Unit,
    onSetVolume: (Int) -> Unit,
    onToggleMute: () -> Unit,
    onAddCustomAudioUri: (android.net.Uri) -> Unit = {},
    onAddCustomAudioUris: (List<android.net.Uri>) -> Unit = { uris -> uris.forEach(onAddCustomAudioUri) },
    onRemoveCustomTrack: (MediaTrack) -> Unit,
    hiddenBuiltInCount: Int = 0,
    onRestoreBuiltInTracks: () -> Unit = {},
    onLaunchExternalApp: (InstalledAppInfo) -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalCockpitPalette.current
    val context = LocalContext.current

    val persistAndAddUris: (List<Uri>) -> Unit = { uris ->
        val uniqueUris = uris.distinct()
        if (uniqueUris.isNotEmpty()) {
            uniqueUris.forEach { uri ->
                runCatching {
                    context.contentResolver.takePersistableUriPermission(
                        uri,
                        Intent.FLAG_GRANT_READ_URI_PERMISSION
                    )
                }
            }
            onAddCustomAudioUris(uniqueUris)
        }
    }

    val audioPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenMultipleDocuments()
    ) { uris ->
        persistAndAddUris(uris)
    }

    val fallbackGetContentLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            val data = result.data
            val picked = mutableListOf<Uri>()
            val clip = data?.clipData
            if (clip != null) {
                for (i in 0 until clip.itemCount) {
                    clip.getItemAt(i)?.uri?.let(picked::add)
                }
            } else {
                data?.data?.let(picked::add)
            }
            persistAndAddUris(picked)
        }
    }

    val launchAudioPicker: () -> Unit = {
        runCatching {
            audioPickerLauncher.launch(arrayOf("audio/*"))
        }.onFailure {
            val getContentIntent = Intent(Intent.ACTION_GET_CONTENT).apply {
                type = "audio/*"
                addCategory(Intent.CATEGORY_OPENABLE)
                putExtra(Intent.EXTRA_ALLOW_MULTIPLE, true)
            }
            runCatching {
                fallbackGetContentLauncher.launch(
                    Intent.createChooser(getContentIntent, "Ses Dosyası Seç")
                )
            }.onFailure {
                val pickIntent = Intent(Intent.ACTION_PICK, MediaStore.Audio.Media.EXTERNAL_CONTENT_URI)
                runCatching {
                    fallbackGetContentLauncher.launch(pickIntent)
                }.onFailure {
                    Toast.makeText(context, "Cihazda dosya seçici bulunamadı", Toast.LENGTH_SHORT).show()
                }
            }
        }
    }

    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val isPortrait = maxHeight > maxWidth
        val compactHeight = !isPortrait && maxHeight < 420.dp

        val renderPlayerPane: @Composable (Modifier) -> Unit = { paneModifier ->
            // LEFT / TOP PANE: Active Player, Artwork, Transport Controls, System Volume
            Surface(
                modifier = paneModifier,
                shape = RoundedCornerShape(24.dp),
                color = palette.surface.copy(alpha = 0.94f),
                border = BorderStroke(1.dp, palette.border)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .let { if (compactHeight) it.verticalScroll(rememberScrollState()) else it }
                        .padding(16.dp),
                    verticalArrangement = Arrangement.SpaceBetween
                ) {
                    // Mode Switcher: Internal Player vs External System Media Keys
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(palette.elevated)
                            .padding(4.dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        MediaControlMode.entries.forEach { mode ->
                            val selected = mode == mediaState.controlMode
                            Surface(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(40.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .clickable { onSelectControlMode(mode) }
                                    .testTag("media_mode_${mode.name.lowercase()}"),
                                shape = RoundedCornerShape(10.dp),
                                color = if (selected) palette.accent else Color.Transparent
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Text(
                                        text = mode.label,
                                        style = MaterialTheme.typography.labelLarge,
                                        color = if (selected) palette.onAccent else palette.textSecondary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    // Album Art + Track Metadata
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        Surface(
                            modifier = Modifier.size(if (compactHeight) 86.dp else 108.dp),
                            shape = RoundedCornerShape(18.dp),
                            border = BorderStroke(
                                1.5.dp,
                                if (mediaState.isPlaying) palette.accent else palette.border
                            )
                        ) {
                            val artBitmap = mediaState.currentAlbumArt
                            if (artBitmap != null) {
                                Image(
                                    bitmap = artBitmap.asImageBitmap(),
                                    contentDescription = "Albüm Kapağı",
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize()
                                )
                            } else {
                                Image(
                                    painter = painterResource(id = R.drawable.default_album_art_1797536967659),
                                    contentDescription = "Varsayılan Albüm Kapağı",
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize()
                                )
                            }
                        }

                        Column(modifier = Modifier.weight(1f)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                EqualizerBars(
                                    isPlaying = mediaState.isPlaying,
                                    accentColor = palette.accent
                                )
                                Text(
                                    text = if (mediaState.controlMode == MediaControlMode.SYSTEM_MEDIA_KEYS) {
                                        "Harici Medya Kontrolü"
                                    } else {
                                        mediaState.currentTrack?.sourceLabel ?: "Stüdyo"
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = palette.accent
                                )
                            }
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = if (mediaState.controlMode == MediaControlMode.SYSTEM_MEDIA_KEYS) {
                                    "Aktif Müzik Uygulaması"
                                } else {
                                    mediaState.currentTrack?.title ?: "Parça Seçin"
                                },
                                style = MaterialTheme.typography.headlineMedium,
                                color = palette.textPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = if (mediaState.controlMode == MediaControlMode.SYSTEM_MEDIA_KEYS) {
                                    "Spotify, YouTube Music vb. kontrol edilir"
                                } else {
                                    mediaState.currentTrack?.artist ?: "Tekbaş Medya Merkezi"
                                },
                                style = MaterialTheme.typography.bodyMedium,
                                color = palette.textSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            mediaState.statusNote?.let { note ->
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = note,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = palette.accentSecondary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }

                    // Interactive Seekbar
                    Column(modifier = Modifier.fillMaxWidth()) {
                        val totalDuration = mediaState.durationMs.coerceAtLeast(1L)
                        val progress = (mediaState.positionMs.toFloat() / totalDuration.toFloat()).coerceIn(0f, 1f)
                        Slider(
                            value = progress,
                            onValueChange = { fraction ->
                                onSeekTo((fraction * totalDuration).toLong())
                            },
                            enabled = mediaState.controlMode == MediaControlMode.INTERNAL_PLAYER && mediaState.currentTrack != null,
                            colors = SliderDefaults.colors(
                                thumbColor = palette.accent,
                                activeTrackColor = palette.accent,
                                inactiveTrackColor = palette.border
                            ),
                            modifier = Modifier.fillMaxWidth()
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = formatMs(mediaState.positionMs),
                                style = MaterialTheme.typography.labelMedium,
                                color = palette.textSecondary
                            )
                            Text(
                                text = formatMs(mediaState.durationMs),
                                style = MaterialTheme.typography.labelMedium,
                                color = palette.textSecondary
                            )
                        }
                    }

                    // Large Automotive Transport Controls
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceEvenly,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(
                            onClick = onToggleShuffle,
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("media_shuffle_button")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Shuffle,
                                contentDescription = "Karıştır",
                                tint = if (mediaState.isShuffle) palette.accent else palette.textMuted,
                                modifier = Modifier.size(22.dp)
                            )
                        }

                        IconButton(
                            onClick = onPrevTrack,
                            modifier = Modifier
                                .size(54.dp)
                                .clip(CircleShape)
                                .background(palette.elevated)
                                .testTag("media_prev_button")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.SkipPrevious,
                                contentDescription = "Önceki Parça",
                                tint = palette.textPrimary,
                                modifier = Modifier.size(28.dp)
                            )
                        }

                        IconButton(
                            onClick = onTogglePlayPause,
                            modifier = Modifier
                                .size(66.dp)
                                .clip(CircleShape)
                                .background(palette.accent)
                                .testTag("media_play_pause_button")
                        ) {
                            Icon(
                                imageVector = if (mediaState.isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                                contentDescription = if (mediaState.isPlaying) "Duraklat" else "Oynat",
                                tint = palette.onAccent,
                                modifier = Modifier.size(34.dp)
                            )
                        }

                        IconButton(
                            onClick = onNextTrack,
                            modifier = Modifier
                                .size(54.dp)
                                .clip(CircleShape)
                                .background(palette.elevated)
                                .testTag("media_next_button")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.SkipNext,
                                contentDescription = "Sonraki Parça",
                                tint = palette.textPrimary,
                                modifier = Modifier.size(28.dp)
                            )
                        }

                        IconButton(
                            onClick = onToggleRepeat,
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("media_repeat_button")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Repeat,
                                contentDescription = "Tekrarla",
                                tint = if (mediaState.isRepeat) palette.accent else palette.textMuted,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                    }

                    // System Volume Control Strip
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .background(palette.elevated.copy(alpha = 0.7f))
                            .padding(horizontal = 8.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        IconButton(
                            onClick = onToggleMute,
                            modifier = Modifier.size(48.dp)
                        ) {
                            Icon(
                                imageVector = if (mediaState.isMuted) Icons.AutoMirrored.Filled.VolumeOff else Icons.AutoMirrored.Filled.VolumeUp,
                                contentDescription = "Ses Kapat",
                                tint = if (mediaState.isMuted) palette.accentSecondary else palette.textPrimary
                            )
                        }
                        Slider(
                            value = mediaState.systemVolume.toFloat(),
                            onValueChange = { onSetVolume(it.toInt()) },
                            valueRange = 0f..mediaState.maxVolume.toFloat().coerceAtLeast(1f),
                            modifier = Modifier.weight(1f),
                            colors = SliderDefaults.colors(
                                thumbColor = palette.accentSecondary,
                                activeTrackColor = palette.accentSecondary,
                                inactiveTrackColor = palette.border
                            )
                        )
                        Text(
                            text = "${mediaState.systemVolume}/${mediaState.maxVolume}",
                            style = MaterialTheme.typography.labelMedium,
                            color = palette.textSecondary,
                            modifier = Modifier.padding(end = 8.dp)
                        )
                    }
                }
            }
        }

        val renderPlaylistPane: @Composable (Modifier) -> Unit = { paneModifier ->
            // RIGHT / BOTTOM PANE: Playlist Queue + Import Audio File + External Media Apps
            Surface(
                modifier = paneModifier,
                shape = RoundedCornerShape(24.dp),
                color = palette.surface.copy(alpha = 0.94f),
                border = BorderStroke(1.dp, palette.border)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(16.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Çalma Listesi",
                                style = MaterialTheme.typography.titleLarge,
                                color = palette.textPrimary
                            )
                            Text(
                                text = "${mediaState.tracks.size} parça hazır",
                                style = MaterialTheme.typography.bodyMedium,
                                color = palette.textSecondary
                            )
                        }
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            if (hiddenBuiltInCount > 0) {
                                Button(
                                    onClick = onRestoreBuiltInTracks,
                                    shape = RoundedCornerShape(14.dp),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = palette.elevated,
                                        contentColor = palette.textPrimary
                                    ),
                                    border = BorderStroke(1.dp, palette.border),
                                    modifier = Modifier
                                        .height(48.dp)
                                        .testTag("restore_builtin_tracks_button"),
                                    contentPadding = PaddingValues(horizontal = 12.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Restore,
                                        contentDescription = "Dahili Parçaları Geri Yükle",
                                        tint = palette.accent,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.width(5.dp))
                                    Text(
                                        text = "Dahili ($hiddenBuiltInCount)",
                                        style = MaterialTheme.typography.labelLarge
                                    )
                                }
                            }
                            Button(
                                onClick = launchAudioPicker,
                                shape = RoundedCornerShape(14.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = palette.accent.copy(alpha = 0.16f),
                                    contentColor = palette.accent
                                ),
                                border = BorderStroke(1.dp, palette.accent.copy(alpha = 0.45f)),
                                modifier = Modifier
                                    .height(48.dp)
                                    .testTag("add_audio_file_button"),
                                contentPadding = PaddingValues(horizontal = 14.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Add,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = "Ses Ekle",
                                    style = MaterialTheme.typography.labelLarge
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    if (mediaState.tracks.isEmpty()) {
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxWidth(),
                            contentAlignment = Alignment.Center
                        ) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.padding(20.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.MusicNote,
                                    contentDescription = null,
                                    tint = palette.textMuted,
                                    modifier = Modifier.size(40.dp)
                                )
                                Text(
                                    text = "Çalma listesi boş",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = palette.textPrimary
                                )
                                Text(
                                    text = "\"Ses Ekle\" ile telefon veya multimedya belleğinizden bir ya da birden fazla müzik seçip ekleyebilirsiniz.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = palette.textSecondary,
                                    textAlign = TextAlign.Center
                                )
                            }
                        }
                    } else {
                        LazyColumn(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            items(mediaState.tracks, key = { it.id }) { track ->
                                val isActive = track.id == mediaState.currentTrack?.id &&
                                    mediaState.controlMode == MediaControlMode.INTERNAL_PLAYER
                                Surface(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(16.dp))
                                        .clickable { onPlayTrack(track) }
                                        .testTag("track_row_${track.id}"),
                                    shape = RoundedCornerShape(16.dp),
                                    color = if (isActive) palette.accent.copy(alpha = 0.14f) else palette.elevated,
                                    border = BorderStroke(
                                        1.dp,
                                        if (isActive) palette.accent.copy(alpha = 0.55f) else palette.border
                                    )
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 12.dp, vertical = 8.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(40.dp)
                                                .clip(RoundedCornerShape(10.dp))
                                                .background(if (isActive) palette.accent else palette.surface),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Icon(
                                                imageVector = Icons.Filled.MusicNote,
                                                contentDescription = null,
                                                tint = if (isActive) palette.onAccent else palette.textSecondary,
                                                modifier = Modifier.size(20.dp)
                                            )
                                        }

                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = track.title,
                                                style = MaterialTheme.typography.titleMedium,
                                                color = if (isActive) palette.accent else palette.textPrimary,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Text(
                                                text = "${track.artist} • ${track.sourceLabel}",
                                                style = MaterialTheme.typography.bodyMedium,
                                                color = palette.textSecondary,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }

                                        Text(
                                            text = formatMs(track.durationMs),
                                            style = MaterialTheme.typography.labelMedium,
                                            color = palette.textMuted
                                        )

                                        IconButton(
                                            onClick = { onRemoveCustomTrack(track) },
                                            modifier = Modifier
                                                .size(48.dp)
                                                .testTag("remove_track_${track.id}")
                                        ) {
                                            Icon(
                                                imageVector = Icons.Filled.Close,
                                                contentDescription = "Parçayı Kaldır",
                                                tint = palette.textMuted,
                                                modifier = Modifier.size(20.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    if (installedMediaApps.isNotEmpty()) {
                        Spacer(modifier = Modifier.height(10.dp))
                        Text(
                            text = "Yüklü Medya Uygulamaları",
                            style = MaterialTheme.typography.labelLarge,
                            color = palette.textSecondary
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        LazyRow(
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            items(installedMediaApps, key = { it.packageName }) { app ->
                                Surface(
                                    modifier = Modifier
                                        .height(52.dp)
                                        .clip(RoundedCornerShape(14.dp))
                                        .clickable { onLaunchExternalApp(app) },
                                    shape = RoundedCornerShape(14.dp),
                                    color = palette.elevated,
                                    border = BorderStroke(1.dp, palette.border)
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 12.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        app.icon?.let { bmp ->
                                            Image(
                                                bitmap = bmp,
                                                contentDescription = app.label,
                                                modifier = Modifier
                                                    .size(28.dp)
                                                    .clip(RoundedCornerShape(7.dp))
                                            )
                                        }
                                        Text(
                                            text = app.label,
                                            style = MaterialTheme.typography.labelLarge,
                                            color = palette.textPrimary,
                                            maxLines = 1
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        if (isPortrait) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                renderPlayerPane(
                    Modifier
                        .fillMaxWidth()
                        .height(430.dp)
                )
                renderPlaylistPane(
                    Modifier
                        .fillMaxWidth()
                        .height(380.dp)
                )
            }
        } else {
            Row(
                modifier = Modifier.fillMaxSize(),
                horizontalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                renderPlayerPane(
                    Modifier
                        .weight(1.08f)
                        .fillMaxHeight()
                )
                renderPlaylistPane(
                    Modifier
                        .weight(1f)
                        .fillMaxHeight()
                )
            }
        }
    }
}

private fun formatMs(ms: Long): String {
    val totalSec = (ms / 1000L).coerceAtLeast(0L)
    val mins = totalSec / 60
    val secs = totalSec % 60
    return String.format(Locale.US, "%02d:%02d", mins, secs)
}
