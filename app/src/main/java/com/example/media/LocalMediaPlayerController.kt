package com.example.media

import android.content.Context
import android.content.Intent
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.net.Uri
import android.provider.OpenableColumns
import android.util.Log
import com.example.data.local.LocalMediaEntity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

private const val TAG = "LocalMediaPlayer"

data class PlaybackState(
    val activeItem: LocalMediaEntity? = null,
    val isPlaying: Boolean = false,
    val isVideo: Boolean = false,
    val positionMs: Int = 0,
    val durationMs: Int = 0,
    val statusMessage: String = ""
)

class LocalMediaPlayerController(context: Context) {

    private val appContext = context.applicationContext
    private var mediaPlayer: MediaPlayer? = null
    private var tickerJob: Job? = null
    private val scope = CoroutineScope(Dispatchers.Main)

    private val _playbackState = MutableStateFlow(PlaybackState())
    val playbackState: StateFlow<PlaybackState> = _playbackState.asStateFlow()

    fun inspectPickedUri(uri: Uri): LocalMediaEntity {
        runCatching {
            appContext.contentResolver.takePersistableUriPermission(
                uri,
                Intent.FLAG_GRANT_READ_URI_PERMISSION
            )
        }
        val mime = appContext.contentResolver.getType(uri) ?: "application/octet-stream"
        var title = uri.lastPathSegment ?: "Local File"
        var sizeBytes = 0L

        runCatching {
            appContext.contentResolver.query(uri, null, null, null, null)?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val nameIdx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    val sizeIdx = cursor.getColumnIndex(OpenableColumns.SIZE)
                    if (nameIdx >= 0) title = cursor.getString(nameIdx) ?: title
                    if (sizeIdx >= 0) sizeBytes = cursor.getLong(sizeIdx)
                }
            }
        }

        val category = when {
            mime.startsWith("audio/") || title.endsWith(".mp3", true) || title.endsWith(".wav", true) || title.endsWith(".m4a", true) -> "AUDIO"
            mime.startsWith("video/") || title.endsWith(".mp4", true) || title.endsWith(".mkv", true) || title.endsWith(".webm", true) -> "VIDEO"
            mime.startsWith("application/pdf") || mime.startsWith("text/") -> "DOCUMENT"
            else -> "OTHER"
        }

        return LocalMediaEntity(
            title = title,
            uriString = uri.toString(),
            mimeType = mime,
            category = category,
            sizeBytes = sizeBytes
        )
    }

    fun playItem(item: LocalMediaEntity) {
        stop()
        if (item.category == "VIDEO") {
            _playbackState.value = PlaybackState(
                activeItem = item,
                isPlaying = true,
                isVideo = true,
                statusMessage = "Playing video: ${item.title}"
            )
            return
        }

        if (item.category == "DOCUMENT" || item.category == "OTHER") {
            openExternally(item)
            return
        }

        try {
            val uri = Uri.parse(item.uriString)
            val player = MediaPlayer().apply {
                setAudioAttributes(
                    AudioAttributes.Builder()
                        .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                        .setUsage(AudioAttributes.USAGE_MEDIA)
                        .build()
                )
                setDataSource(appContext, uri)
                setOnPreparedListener { mp ->
                    mp.start()
                    _playbackState.value = PlaybackState(
                        activeItem = item,
                        isPlaying = true,
                        isVideo = false,
                        positionMs = 0,
                        durationMs = mp.duration.coerceAtLeast(0),
                        statusMessage = "Playing ${item.title}"
                    )
                    startTicker()
                }
                setOnCompletionListener {
                    _playbackState.value = _playbackState.value.copy(
                        isPlaying = false,
                        positionMs = 0,
                        statusMessage = "Finished ${item.title}"
                    )
                    tickerJob?.cancel()
                }
                setOnErrorListener { _, what, extra ->
                    Log.e(TAG, "MediaPlayer error what=$what extra=$extra")
                    _playbackState.value = _playbackState.value.copy(
                        isPlaying = false,
                        statusMessage = "Unable to play ${item.title}"
                    )
                    true
                }
                prepareAsync()
            }
            mediaPlayer = player
        } catch (e: Exception) {
            Log.e(TAG, "Failed to play local audio", e)
            _playbackState.value = PlaybackState(
                activeItem = item,
                isPlaying = false,
                statusMessage = e.localizedMessage ?: "Playback failed"
            )
        }
    }

    fun togglePlayPause() {
        val player = mediaPlayer ?: return
        try {
            if (player.isPlaying) {
                player.pause()
                _playbackState.value = _playbackState.value.copy(isPlaying = false)
            } else {
                player.start()
                _playbackState.value = _playbackState.value.copy(isPlaying = true)
                startTicker()
            }
        } catch (_: Exception) {
        }
    }

    fun seekTo(positionMs: Int) {
        runCatching {
            mediaPlayer?.seekTo(positionMs)
            _playbackState.value = _playbackState.value.copy(positionMs = positionMs)
        }
    }

    fun stop() {
        tickerJob?.cancel()
        runCatching {
            mediaPlayer?.stop()
            mediaPlayer?.release()
        }
        mediaPlayer = null
        _playbackState.value = PlaybackState()
    }

    fun openExternally(item: LocalMediaEntity): Pair<Boolean, String> {
        return try {
            val intent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(Uri.parse(item.uriString), item.mimeType)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            appContext.startActivity(intent)
            _playbackState.value = _playbackState.value.copy(statusMessage = "Opened ${item.title}")
            true to "Opened ${item.title}"
        } catch (e: Exception) {
            _playbackState.value = _playbackState.value.copy(statusMessage = "No app available to open ${item.title}")
            false to "No app available to open ${item.title}"
        }
    }

    private fun startTicker() {
        tickerJob?.cancel()
        tickerJob = scope.launch {
            while (isActive) {
                val mp = mediaPlayer ?: break
                if (mp.isPlaying) {
                    _playbackState.value = _playbackState.value.copy(
                        positionMs = mp.currentPosition,
                        durationMs = mp.duration.coerceAtLeast(0)
                    )
                }
                delay(400L)
            }
        }
    }

    fun release() {
        stop()
    }
}
