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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.lumicam.camera.video.VideoProfile
import com.lumicam.camera.video.VideoProfileManager
import com.lumicam.camera.video.VideoGradingPresets

@Composable
fun VideoProfileSelector(
    currentProfile: VideoProfile = VideoProfile.STANDARD,
    onProfileSelect: (VideoProfile) -> Unit = {},
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .background(Color(0x4D000000))
            .padding(12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.Default.Palette,
                contentDescription = "Video Profile",
                tint = Color.White,
                modifier = Modifier.size(16.dp)
            )

            Text(
                text = "Video Profile",
                color = Color.White,
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(start = 8.dp)
            )
        }

        Spacer(modifier = Modifier.height(8.dp))

        Row(
            modifier = Modifier.fillMaxWidth()
        ) {
            VideoProfile.values().forEach { profile ->
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(44.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(
                            if (profile == currentProfile) Color(0xFF00D4FF)
                            else Color(0x66FFFFFF)
                        )
                        .clickable { onProfileSelect(profile) },
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = profile.profileName,
                            color = if (profile == currentProfile) Color.Black else Color.White,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold
                        )

                        Text(
                            text = profile.colorSpace,
                            color = if (profile == currentProfile) Color.Black else Color(0xFFB3B3B3),
                            fontSize = 8.sp
                        )
                    }
                }

                if (profile != VideoProfile.values().last()) {
                    Spacer(modifier = Modifier.padding(horizontal = 2.dp))
                }
            }
        }
    }
}

@Composable
fun VideoProfileInfo(
    profile: VideoProfile = VideoProfile.STANDARD,
    modifier: Modifier = Modifier
) {
    val profileManager = VideoProfileManager()
    val description = profileManager.getProfileDescription(profile)

    Column(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(Color(0x33FFFFFF))
            .padding(12.dp)
    ) {
        Text(
            text = "Profile Details",
            color = Color.White,
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(bottom = 8.dp)
        )

        Text(
            text = description,
            color = Color(0xFFE0E0E0),
            fontSize = 10.sp,
            lineHeight = 14.sp
        )

        Spacer(modifier = Modifier.height(8.dp))

        Text(
            text = "Recommendation: ${profileManager.getExposureRecommendation(profile)}",
            color = Color(0xFF00D4FF),
            fontSize = 9.sp,
            fontStyle = androidx.compose.ui.text.font.FontStyle.Italic
        )
    }
}

@Composable
fun VideoGradingPresetsPanel(
    onPresetSelect: (String) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val presets = VideoGradingPresets.getAllPresets()

    Column(
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .background(Color(0x4D000000))
            .padding(12.dp)
    ) {
        Text(
            text = "Grading Presets",
            color = Color.White,
            fontSize = 12.sp,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(bottom = 8.dp)
        )

        Column {
            presets.forEach { preset ->
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(40.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(Color(0x33FFFFFF))
                        .clickable { onPresetSelect(preset.name) }
                        .padding(8.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = preset.name,
                            color = Color.White,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.weight(1f)
                        )

                        Text(
                            text = preset.profile.profileName,
                            color = Color(0xFF00D4FF),
                            fontSize = 9.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier
                                .clip(RoundedCornerShape(4.dp))
                                .background(Color(0x66FFFFFF))
                                .padding(4.dp)
                        )
                    }
                }

                if (preset != presets.last()) {
                    Spacer(modifier = Modifier.height(4.dp))
                }
            }
        }
    }
}

@Composable
fun VideoExposureGuide(
    profile: VideoProfile = VideoProfile.STANDARD,
    modifier: Modifier = Modifier
) {
    val guideText = when (profile) {
        VideoProfile.STANDARD -> "Expose normally. Metering for important subject areas."
        VideoProfile.FLAT -> "Expose slightly brighter (0.5-1.0 EV over). Preserves detail in shadows."
        VideoProfile.LOG -> "Expose to 70% brightness. LOG captures maximum dynamic range."
    }

    Box(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(Color(0x4D00D4FF))
            .padding(12.dp)
    ) {
        Row(
            verticalAlignment = Alignment.Top
        ) {
            Text(
                text = "💡",
                fontSize = 14.sp,
                modifier = Modifier.padding(end = 8.dp)
            )

            Text(
                text = guideText,
                color = Color.Black,
                fontSize = 11.sp,
                lineHeight = 14.sp
            )
        }
    }
}

@Composable
fun VideoDynamicRangeIndicator(
    profile: VideoProfile = VideoProfile.STANDARD,
    modifier: Modifier = Modifier
) {
    val dynamicRange = when (profile) {
        VideoProfile.STANDARD -> 100
        VideoProfile.FLAT -> 120
        VideoProfile.LOG -> 180
    }

    Column(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(Color(0x4D000000))
            .padding(12.dp)
    ) {
        Text(
            text = "Dynamic Range",
            color = Color(0xFFB3B3B3),
            fontSize = 10.sp,
            modifier = Modifier.padding(bottom = 8.dp)
        )

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(24.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(Color(0x33FFFFFF)),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(dynamicRange / 180f)
                    .height(24.dp)
                    .background(
                        color = when (profile) {
                            VideoProfile.STANDARD -> Color(0xFF4CAF50)
                            VideoProfile.FLAT -> Color(0xFF2196F3)
                            VideoProfile.LOG -> Color(0xFFFF9800)
                        },
                        shape = RoundedCornerShape(12.dp)
                    )
            )
        }

        Spacer(modifier = Modifier.height(8.dp))

        Text(
            text = "$dynamicRange% - ${profile.profileName}",
            color = Color(0xFF00D4FF),
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold
        )
    }
}

@Composable
fun VideoColorSpaceIndicator(
    colorSpace: String = "Rec.709",
    bitDepth: Int = 8,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .clip(RoundedCornerShape(8.dp))
                .background(Color(0x4D000000))
                .padding(8.dp)
        ) {
            Column {
                Text(
                    text = "Color Space",
                    color = Color(0xFFB3B3B3),
                    fontSize = 9.sp
                )

                Text(
                    text = colorSpace,
                    color = Color(0xFF00D4FF),
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }

        Spacer(modifier = Modifier.width(8.dp))

        Box(
            modifier = Modifier
                .clip(RoundedCornerShape(8.dp))
                .background(Color(0x4D000000))
                .padding(8.dp)
        ) {
            Column {
                Text(
                    text = "Bit Depth",
                    color = Color(0xFFB3B3B3),
                    fontSize = 9.sp
                )

                Text(
                    text = "${bitDepth}-bit",
                    color = Color(0xFF00D4FF),
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}
