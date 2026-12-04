package com.lumicam.gallery.player

import android.content.Context
import android.media.MediaPlayer
import android.net.Uri
import androidx.compose.runtime.mutableStateOf
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.withContext
import java.io.IOException

data class PlayerState(
    val isPlaying: Boolean = false,
    val currentPosition: Long = 0,
    val duration: Long = 0,
    val isLoading: Boolean = false,
    val error: String? = null,
    val volume: Float = 1.0f,
    val playbackSpeed: Float = 1.0f
)

enum class PlaybackSpeed(val value: Float) {
    SLOW_HALF(0.5f),
    SLOW(0.75f),
    NORMAL(1.0f),
    FAST(1.25f),
    FAST_DOUBLE(1.5f),
    DOUBLE(2.0f)
}

class VideoPlayer(private val context: Context) {

    private var mediaPlayer: MediaPlayer? = null

    private val _playerState = MutableStateFlow(PlayerState())
    val playerState: StateFlow<PlayerState> = _playerState

    /**
     * Prepare video for playback
     */
    suspend fun prepareVideo(uri: Uri): Boolean = withContext(Dispatchers.IO) {
        return@withContext try {
            releasePlayer()

            mediaPlayer = MediaPlayer().apply {
                setDataSource(context, uri)
                setOnPreparedListener { mp ->
                    _playerState.value = _playerState.value.copy(
                        duration = mp.duration.toLong(),
                        isLoading = false
                    )
                }

                setOnErrorListener { _, what, extra ->
                    _playerState.value = _playerState.value.copy(
                        error = "Error: $what, $extra",
                        isLoading = false
                    )
                    true
                }

                setOnCompletionListener {
                    _playerState.value = _playerState.value.copy(
                        isPlaying = false,
                        currentPosition = 0
                    )
                }

                prepareAsync()
                _playerState.value = _playerState.value.copy(isLoading = true)
            }

            true
        } catch (e: IOException) {
            _playerState.value = _playerState.value.copy(
                error = "Failed to load video: ${e.message}",
                isLoading = false
            )
            false
        } catch (e: Exception) {
            _playerState.value = _playerState.value.copy(
                error = "Unexpected error: ${e.message}",
                isLoading = false
            )
            false
        }
    }

    /**
     * Play video
     */
    fun play() {
        mediaPlayer?.apply {
            if (!isPlaying) {
                start()
                _playerState.value = _playerState.value.copy(isPlaying = true)
                startProgressTracking()
            }
        }
    }

    /**
     * Pause video
     */
    fun pause() {
        mediaPlayer?.apply {
            if (isPlaying) {
                pause()
                _playerState.value = _playerState.value.copy(isPlaying = false)
            }
        }
    }

    /**
     * Stop video
     */
    fun stop() {
        mediaPlayer?.apply {
            stop()
            _playerState.value = PlayerState()
        }
    }

    /**
     * Seek to position
     */
    fun seek(positionMs: Long) {
        mediaPlayer?.apply {
            if (currentPosition >= 0 && positionMs <= duration) {
                seekTo(positionMs.toInt())
                _playerState.value = _playerState.value.copy(
                    currentPosition = positionMs
                )
            }
        }
    }

    /**
     * Set volume (0.0 to 1.0)
     */
    fun setVolume(volume: Float) {
        val normalizedVolume = volume.coerceIn(0.0f, 1.0f)
        mediaPlayer?.setVolume(normalizedVolume, normalizedVolume)
        _playerState.value = _playerState.value.copy(volume = normalizedVolume)
    }

    /**
     * Set playback speed
     */
    fun setPlaybackSpeed(speed: Float) {
        mediaPlayer?.apply {
            if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.M) {
                playbackParams = playbackParams.setSpeed(speed.coerceIn(0.5f, 2.0f))
                _playerState.value = _playerState.value.copy(playbackSpeed = speed)
            }
        }
    }

    /**
     * Skip forward
     */
    fun skipForward(seconds: Long = 10) {
        mediaPlayer?.apply {
            val newPosition = (currentPosition + seconds * 1000).coerceAtMost(duration.toLong())
            seek(newPosition)
        }
    }

    /**
     * Skip backward
     */
    fun skipBackward(seconds: Long = 10) {
        mediaPlayer?.apply {
            val newPosition = (currentPosition - seconds * 1000).coerceAtLeast(0)
            seek(newPosition)
        }
    }

    private fun startProgressTracking() {
        // Update position periodically
        mediaPlayer?.apply {
            val updateInterval = 100L  // Update every 100ms
            if (_playerState.value.isPlaying) {
                kotlinx.coroutines.GlobalScope.launch(Dispatchers.Main) {
                    while (_playerState.value.isPlaying) {
                        if (mediaPlayer?.isPlaying == true) {
                            _playerState.value = _playerState.value.copy(
                                currentPosition = mediaPlayer?.currentPosition?.toLong() ?: 0
                            )
                        }
                        kotlinx.coroutines.delay(updateInterval)
                    }
                }
            }
        }
    }

    /**
     * Release player resources
     */
    fun releasePlayer() {
        mediaPlayer?.apply {
            if (isPlaying) {
                stop()
            }
            release()
        }
        mediaPlayer = null
        _playerState.value = PlayerState()
    }

    /**
     * Check if player is ready
     */
    fun isReady(): Boolean = mediaPlayer != null

    fun onDestroy() {
        releasePlayer()
    }
}

class VideoPlayerRepository(context: Context) {
    private val player = VideoPlayer(context)

    fun getPlayer(): VideoPlayer = player

    suspend fun loadVideo(uri: Uri): Boolean {
        return player.prepareVideo(uri)
    }

    fun play() = player.play()
    fun pause() = player.pause()
    fun stop() = player.stop()
    fun seek(positionMs: Long) = player.seek(positionMs)
    fun setVolume(volume: Float) = player.setVolume(volume)
    fun setPlaybackSpeed(speed: Float) = player.setPlaybackSpeed(speed)
    fun skipForward(seconds: Long = 10) = player.skipForward(seconds)
    fun skipBackward(seconds: Long = 10) = player.skipBackward(seconds)

    fun getPlayerState(): StateFlow<PlayerState> = player.playerState

    fun release() = player.releasePlayer()
}

class PlaybackController(private val player: VideoPlayer) {

    /**
     * Play/Pause toggle
     */
    fun togglePlayPause() {
        val state = player.playerState.value
        if (state.isPlaying) {
            player.pause()
        } else {
            player.play()
        }
    }

    /**
     * Go to beginning
     */
    fun goToBeginning() {
        player.seek(0)
    }

    /**
     * Go to end
     */
    fun goToEnd() {
        player.seek(player.playerState.value.duration)
    }

    /**
     * Jump to percentage
     */
    fun jumpToPercentage(percentage: Float) {
        val duration = player.playerState.value.duration
        val position = (duration * percentage / 100f).toLong()
        player.seek(position)
    }

    /**
     * Get current time display string
     */
    fun getTimeDisplay(): String {
        val state = player.playerState.value
        return formatTime(state.currentPosition) + " / " + formatTime(state.duration)
    }

    private fun formatTime(ms: Long): String {
        val seconds = (ms / 1000) % 60
        val minutes = (ms / 60000) % 60
        val hours = ms / 3600000

        return when {
            hours > 0 -> String.format("%d:%02d:%02d", hours, minutes, seconds)
            minutes > 0 -> String.format("%d:%02d", minutes, seconds)
            else -> String.format("0:%02d", seconds)
        }
    }

    /**
     * Get progress percentage
     */
    fun getProgressPercentage(): Float {
        val state = player.playerState.value
        return if (state.duration > 0) {
            (state.currentPosition.toFloat() / state.duration) * 100f
        } else {
            0f
        }
    }
}

class SubtitleManager {

    data class Subtitle(
        val startTime: Long,     // ms
        val endTime: Long,       // ms
        val text: String
    )

    private val subtitles = mutableListOf<Subtitle>()

    /**
     * Load subtitles from file
     */
    suspend fun loadSubtitles(filePath: String): Boolean = withContext(Dispatchers.IO) {
        return@withContext try {
            // Parse SRT format subtitles
            val file = java.io.File(filePath)
            if (!file.exists()) return@withContext false

            val content = file.readText()
            subtitles.clear()

            content.split("\n\n").forEach { block ->
                val lines = block.trim().split("\n")
                if (lines.size >= 3) {
                    try {
                        val timeLine = lines[1]
                        val (start, end) = parseTimeRange(timeLine)
                        val text = lines.drop(2).joinToString("\n")

                        subtitles.add(Subtitle(start, end, text))
                    } catch (e: Exception) {
                        // Skip malformed subtitle
                    }
                }
            }

            subtitles.isNotEmpty()
        } catch (e: Exception) {
            false
        }
    }

    /**
     * Get subtitle at time
     */
    fun getSubtitleAtTime(timeMs: Long): String? {
        return subtitles.find { it.startTime <= timeMs && timeMs < it.endTime }?.text
    }

    private fun parseTimeRange(timeLine: String): Pair<Long, Long> {
        // Format: 00:00:01,000 --> 00:00:03,000
        val parts = timeLine.split(" --> ")
        return Pair(parseTime(parts[0].trim()), parseTime(parts[1].trim()))
    }

    private fun parseTime(timeStr: String): Long {
        val parts = timeStr.split(":").toMutableList()
        val lastPart = parts.last().replace(",", ".")
        parts[parts.size - 1] = lastPart

        val hours = parts[0].toLong()
        val minutes = parts[1].toLong()
        val seconds = parts[2].split(".")[0].toLong()
        val millis = parts[2].split(".").getOrNull(1)?.take(3)?.toInt() ?: 0

        return (hours * 3600000) + (minutes * 60000) + (seconds * 1000) + millis
    }
}
