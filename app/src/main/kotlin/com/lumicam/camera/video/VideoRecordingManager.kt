package com.lumicam.camera.video

import android.content.Context
import android.media.MediaRecorder
import androidx.camera.core.AspectRatio
import androidx.camera.video.FileOutputOptions
import androidx.camera.video.Quality
import androidx.camera.video.QualitySelector
import androidx.camera.video.Recorder
import androidx.camera.video.VideoCapture
import androidx.camera.video.VideoRecordEvent
import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import com.google.common.util.concurrent.ListenableFuture
import java.io.File
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.concurrent.Executor

enum class VideoResolution(val width: Int, val height: Int, val label: String) {
    HD_720(1280, 720, "720p"),
    FHD_1080(1920, 1080, "1080p"),
    QHD_1440(2560, 1440, "1440p"),
    UHD_4K(3840, 2160, "4K")
}

enum class VideoFrameRate(val fps: Int, val label: String) {
    FPS_24(24, "24 fps"),
    FPS_30(30, "30 fps"),
    FPS_60(60, "60 fps")
}

data class VideoCaptureSetting(
    val resolution: VideoResolution = VideoResolution.FHD_1080,
    val frameRate: VideoFrameRate = VideoFrameRate.FPS_30,
    val enableAudio: Boolean = true,
    val audioSource: Int = MediaRecorder.AudioSource.MIC,
    val videoBitrate: Int = 10000000,  // 10 Mbps
    val audioBitrate: Int = 128000     // 128 Kbps
)

data class RecordingState(
    val isRecording: Boolean = false,
    val duration: Long = 0,  // in milliseconds
    val fileSize: Long = 0,
    val videoFile: File? = null,
    val error: String? = null
)

class VideoRecordingManager(
    private val context: Context,
    private val recorder: Recorder?,
    private val executor: Executor
) {

    private var videoCapture: VideoCapture<Recorder>? = null
    private var recordingState = MutableLiveData<RecordingState>()
    private var currentRecording: androidx.camera.video.Recording? = null
    private var recordingStartTime = 0L

    init {
        recordingState.value = RecordingState()
    }

    fun getRecordingState(): LiveData<RecordingState> = recordingState

    fun initializeVideoCapture(settings: VideoCaptureSetting = VideoCaptureSetting()) {
        if (recorder == null) return

        val qualitySelector = QualitySelector.from(
            when (settings.resolution) {
                VideoResolution.HD_720 -> Quality.SD
                VideoResolution.FHD_1080 -> Quality.HD
                VideoResolution.QHD_1440 -> Quality.FHD
                VideoResolution.UHD_4K -> Quality.UHD
            }
        )

        videoCapture = VideoCapture.withOutput(recorder)
            .apply {
                setTargetRotation(android.view.Surface.ROTATION_0)
            }
    }

    fun startRecording(settings: VideoCaptureSetting = VideoCaptureSetting()): Boolean {
        if (videoCapture == null) return false

        val outputDir = File(context.getExternalFilesDir(null), "videos")
        if (!outputDir.exists()) outputDir.mkdirs()

        val videoFile = File(
            outputDir,
            "VID_${SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(System.currentTimeMillis())}.mp4"
        )

        val fileOutputOptions = FileOutputOptions.Builder(videoFile).build()

        try {
            recordingStartTime = System.currentTimeMillis()
            
            currentRecording = videoCapture?.output
                ?.prepareRecording(context, fileOutputOptions)
                ?.apply {
                    if (settings.enableAudio) {
                        withAudioEnabled()
                    }
                }
                ?.start(executor) { event ->
                    when (event) {
                        is VideoRecordEvent.Start -> {
                            recordingState.postValue(
                                RecordingState(isRecording = true, videoFile = videoFile)
                            )
                        }
                        is VideoRecordEvent.Pause -> {
                            // Handle pause
                        }
                        is VideoRecordEvent.Resume -> {
                            // Handle resume
                        }
                        is VideoRecordEvent.Finalize -> {
                            val duration = System.currentTimeMillis() - recordingStartTime
                            recordingState.postValue(
                                RecordingState(
                                    isRecording = false,
                                    duration = duration,
                                    fileSize = videoFile.length(),
                                    videoFile = videoFile,
                                    error = if (event.hasError()) event.error.toString() else null
                                )
                            )
                        }
                        else -> {}
                    }
                }

            return true
        } catch (e: Exception) {
            recordingState.postValue(
                RecordingState(
                    isRecording = false,
                    error = "Recording failed: ${e.message}"
                )
            )
            return false
        }
    }

    fun stopRecording() {
        currentRecording?.stop()
        currentRecording = null
    }

    fun pauseRecording() {
        currentRecording?.pause()
    }

    fun resumeRecording() {
        currentRecording?.resume()
    }

    fun getAvailableResolutions(): List<VideoResolution> {
        return VideoResolution.values().toList()
    }

    fun getAvailableFrameRates(): List<VideoFrameRate> {
        return VideoFrameRate.values().toList()
    }

    fun isRecording(): Boolean = recordingState.value?.isRecording ?: false

    fun getCurrentDuration(): Long = recordingState.value?.duration ?: 0

    fun shutdown() {
        stopRecording()
    }
}

data class VideoMetadata(
    val resolution: VideoResolution,
    val frameRate: VideoFrameRate,
    val duration: Long,
    val fileSize: Long,
    val audioEnabled: Boolean,
    val timestamp: Long = System.currentTimeMillis()
)
