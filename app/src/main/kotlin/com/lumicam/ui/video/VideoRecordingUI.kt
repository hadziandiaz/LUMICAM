package com.lumicam.ui.video

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MicOff
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.lumicam.camera.video.VideoFrameRate
import com.lumicam.camera.video.VideoResolution

@Composable
fun VideoRecordingPanel(
    isRecording: Boolean = false,
    duration: Long = 0,
    resolution: VideoResolution = VideoResolution.FHD_1080,
    frameRate: VideoFrameRate = VideoFrameRate.FPS_30,
    audioEnabled: Boolean = true,
    onStartRecording: () -> Unit = {},
    onStopRecording: () -> Unit = {},
    onPauseRecording: () -> Unit = {},
    onResumeRecording: () -> Unit = {},
    onResolutionChange: (VideoResolution) -> Unit = {},
    onFrameRateChange: (VideoFrameRate) -> Unit = {},
    onAudioToggle: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val isExpanded = remember { mutableStateOf(false) }

    Column(
        modifier = modifier
            .clip(RoundedCornerShape(24.dp))
            .background(Color(0x4D000000))
            .padding(16.dp)
    ) {
        // Header with recording indicator
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.Default.Videocam,
                contentDescription = "Video",
                tint = if (isRecording) Color(0xFFFF4444) else Color(0xFF00D4FF),
                modifier = Modifier.size(20.dp)
            )

            Text(
                text = "Video",
                color = Color.White,
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(start = 8.dp)
            )

            Spacer(modifier = Modifier.weight(1f))

            // Recording indicator
            if (isRecording) {
                Box(
                    modifier = Modifier
                        .size(12.dp)
                        .clip(CircleShape)
                        .background(Color(0xFFFF4444))
                )

                Text(
                    text = formatDuration(duration),
                    color = Color(0xFFFF4444),
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(start = 8.dp)
                )
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        // Recording controls
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(50.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (!isRecording) {
                // Start recording button
                Box(
                    modifier = Modifier
                        .size(50.dp)
                        .clip(CircleShape)
                        .background(Color(0xFFFF4444))
                        .clickable { onStartRecording() },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.Videocam,
                        contentDescription = "Start Recording",
                        tint = Color.White,
                        modifier = Modifier.size(24.dp)
                    )
                }
            } else {
                // Pause/Resume button
                Box(
                    modifier = Modifier
                        .size(50.dp)
                        .clip(CircleShape)
                        .background(Color(0xFFFFA500))
                        .clickable { onPauseRecording() },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.Pause,
                        contentDescription = "Pause",
                        tint = Color.White,
                        modifier = Modifier.size(24.dp)
                    )
                }

                Spacer(modifier = Modifier.width(8.dp))

                // Stop recording button
                Box(
                    modifier = Modifier
                        .size(50.dp)
                        .clip(CircleShape)
                        .background(Color(0xFFFF4444))
                        .clickable { onStopRecording() },
                    contentAlignment = Alignment.Center
                ) {
                    Box(
                        modifier = Modifier
                            .size(16.dp)
                            .clip(RoundedCornerShape(2.dp))
                            .background(Color.White)
                    )
                }
            }

            Spacer(modifier = Modifier.weight(1f))

            // Audio toggle
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(
                        if (audioEnabled) Color(0xFF00D4FF)
                        else Color(0x66FFFFFF)
                    )
                    .clickable { onAudioToggle() },
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = if (audioEnabled) Icons.Default.Mic else Icons.Default.MicOff,
                    contentDescription = "Audio",
                    tint = if (audioEnabled) Color.Black else Color.White,
                    modifier = Modifier.size(20.dp)
                )
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        // Resolution and FPS info
        Row(
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(
                text = resolution.label,
                color = Color(0xFF00D4FF),
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier
                    .clip(RoundedCornerShape(4.dp))
                    .background(Color(0x33FFFFFF))
                    .padding(4.dp)
            )

            Spacer(modifier = Modifier.width(4.dp))

            Text(
                text = frameRate.label,
                color = Color(0xFF00D4FF),
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier
                    .clip(RoundedCornerShape(4.dp))
                    .background(Color(0x33FFFFFF))
                    .padding(4.dp)
            )
        }
    }
}

@Composable
fun VideoSettingsPanel(
    resolution: VideoResolution = VideoResolution.FHD_1080,
    frameRate: VideoFrameRate = VideoFrameRate.FPS_30,
    onResolutionChange: (VideoResolution) -> Unit = {},
    onFrameRateChange: (VideoFrameRate) -> Unit = {},
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .background(Color(0x4D000000))
            .padding(12.dp)
    ) {
        Text(
            text = "Video Settings",
            color = Color.White,
            fontSize = 12.sp,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(bottom = 8.dp)
        )

        // Resolution selector
        Text(
            text = "Resolution",
            color = Color(0xFFB3B3B3),
            fontSize = 10.sp,
            modifier = Modifier.padding(bottom = 4.dp)
        )

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 8.dp)
        ) {
            listOf(VideoResolution.HD_720, VideoResolution.FHD_1080, VideoResolution.UHD_4K).forEach { res ->
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(32.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(
                            if (res == resolution) Color(0xFF00D4FF)
                            else Color(0x66FFFFFF)
                        )
                        .clickable { onResolutionChange(res) },
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = res.label,
                        color = if (res == resolution) Color.Black else Color.White,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold
                    )
                }

                if (res != VideoResolution.UHD_4K) {
                    Spacer(modifier = Modifier.width(4.dp))
                }
            }
        }

        // Frame rate selector
        Text(
            text = "Frame Rate",
            color = Color(0xFFB3B3B3),
            fontSize = 10.sp,
            modifier = Modifier.padding(bottom = 4.dp)
        )

        Row(
            modifier = Modifier.fillMaxWidth()
        ) {
            listOf(VideoFrameRate.FPS_24, VideoFrameRate.FPS_30, VideoFrameRate.FPS_60).forEach { fps ->
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(32.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(
                            if (fps == frameRate) Color(0xFF00D4FF)
                            else Color(0x66FFFFFF)
                        )
                        .clickable { onFrameRateChange(fps) },
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = fps.label,
                        color = if (fps == frameRate) Color.Black else Color.White,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold
                    )
                }

                if (fps != VideoFrameRate.FPS_60) {
                    Spacer(modifier = Modifier.width(4.dp))
                }
            }
        }
    }
}

@Composable
fun VideoTimerDisplay(
    duration: Long = 0,
    isRecording: Boolean = false,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(
                if (isRecording) Color(0xBFFF4444)
                else Color(0x4D000000)
            )
            .padding(12.dp),
        contentAlignment = Alignment.Center
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (isRecording) {
                Box(
                    modifier = Modifier
                        .size(8.dp)
                        .clip(CircleShape)
                        .background(Color.White)
                )

                Spacer(modifier = Modifier.width(8.dp))
            }

            Text(
                text = formatDuration(duration),
                color = if (isRecording) Color.White else Color(0xFF00D4FF),
                fontSize = 16.sp,
                fontWeight = FontWeight.Bold
            )
        }
    }
}

@Composable
fun VideoBitrateIndicator(
    bitrate: Int = 10000000,  // in bps
    fileSize: Long = 0,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(Color(0x4D000000))
            .padding(12.dp)
    ) {
        Text(
            text = "Bitrate",
            color = Color(0xFFB3B3B3),
            fontSize = 10.sp,
            modifier = Modifier.padding(bottom = 4.dp)
        )

        Text(
            text = formatBitrate(bitrate),
            color = Color(0xFF00D4FF),
            fontSize = 14.sp,
            fontWeight = FontWeight.Bold
        )

        if (fileSize > 0) {
            Spacer(modifier = Modifier.height(4.dp))

            Text(
                text = "File: ${formatFileSize(fileSize)}",
                color = Color(0xFFB3B3B3),
                fontSize = 10.sp
            )
        }
    }
}

fun formatDuration(millis: Long): String {
    val seconds = (millis / 1000) % 60
    val minutes = (millis / (1000 * 60)) % 60
    val hours = (millis / (1000 * 60 * 60))

    return if (hours > 0) {
        "%02d:%02d:%02d".format(hours, minutes, seconds)
    } else {
        "%02d:%02d".format(minutes, seconds)
    }
}

fun formatBitrate(bitrate: Int): String {
    return when {
        bitrate >= 1000000 -> "%.1f Mbps".format(bitrate / 1000000f)
        bitrate >= 1000 -> "%.0f Kbps".format(bitrate / 1000f)
        else -> "$bitrate bps"
    }
}

fun formatFileSize(bytes: Long): String {
    return when {
        bytes >= 1000000000 -> "%.2f GB".format(bytes / 1000000000f)
        bytes >= 1000000 -> "%.2f MB".format(bytes / 1000000f)
        bytes >= 1000 -> "%.2f KB".format(bytes / 1000f)
        else -> "$bytes B"
    }
}
