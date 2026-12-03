package com.lumicam.ui.filters

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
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
import com.lumicam.processing.filters.FilterCategory
import com.lumicam.processing.filters.FilterLibrary
import com.lumicam.processing.filters.FilterPreset

@Composable
fun FilterSelector(
    selectedFilter: FilterPreset? = null,
    onFilterSelect: (FilterPreset) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val filters = FilterLibrary.getAllFilters()
    
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .background(Color(0x4D000000))
            .padding(12.dp)
    ) {
        Text(
            text = "Filters",
            color = Color.White,
            fontSize = 12.sp,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(bottom = 8.dp)
        )

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(end = 8.dp)
        ) {
            filters.forEach { filter ->
                FilterThumbnail(
                    filter = filter,
                    isSelected = filter.id == selectedFilter?.id,
                    onSelect = { onFilterSelect(filter) }
                )

                Spacer(modifier = Modifier.width(8.dp))
            }
        }
    }
}

@Composable
fun FilterThumbnail(
    filter: FilterPreset,
    isSelected: Boolean = false,
    onSelect: () -> Unit = {}
) {
    Column(
        modifier = Modifier
            .clip(RoundedCornerShape(12.dp))
            .background(
                if (isSelected) Color(0xFF00D4FF) else Color(0x66FFFFFF)
            )
            .clickable { onSelect() }
            .padding(8.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // Thumbnail preview (placeholder)
        Box(
            modifier = Modifier
                .size(60.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(Color(0x33FFFFFF))
        )

        Spacer(modifier = Modifier.height(4.dp))

        Text(
            text = filter.name,
            color = if (isSelected) Color.Black else Color.White,
            fontSize = 10.sp,
            fontWeight = FontWeight.Bold
        )

        Text(
            text = filter.category.name.lowercase(),
            color = if (isSelected) Color.Black else Color(0xFFB3B3B3),
            fontSize = 8.sp
        )
    }
}

@Composable
fun FilterIntensitySlider(
    intensity: Float = 1.0f,
    onIntensityChange: (Float) -> Unit = {},
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(Color(0x4D000000))
            .padding(12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Intensity",
                color = Color.White,
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.weight(1f)
            )

            Text(
                text = "%.0f%%".format(intensity * 100),
                color = Color(0xFF00D4FF),
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold
            )
        }

        Spacer(modifier = Modifier.height(8.dp))

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(24.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(Color(0x33FFFFFF))
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(intensity)
                    .height(24.dp)
                    .background(
                        color = Color(0xFF00D4FF),
                        shape = RoundedCornerShape(12.dp)
                    )
            )
        }
    }
}

@Composable
fun FilterCategoryTabs(
    selectedCategory: FilterCategory? = null,
    onCategorySelect: (FilterCategory) -> Unit = {},
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = 8.dp)
    ) {
        FilterCategory.values().forEach { category ->
            Box(
                modifier = Modifier
                    .height(36.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(
                        if (category == selectedCategory) Color(0xFF00D4FF)
                        else Color(0x66FFFFFF)
                    )
                    .clickable { onCategorySelect(category) }
                    .padding(horizontal = 12.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = category.name.lowercase().replace('_', ' '),
                    color = if (category == selectedCategory) Color.Black else Color.White,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold
                )
            }

            Spacer(modifier = Modifier.width(4.dp))
        }
    }
}

@Composable
fun FilterPreview(
    filterName: String = "Natural",
    description: String = "Neutral, true-to-life colors",
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(Color(0x4D000000))
            .padding(12.dp)
    ) {
        Text(
            text = filterName,
            color = Color.White,
            fontSize = 12.sp,
            fontWeight = FontWeight.Bold
        )

        Spacer(modifier = Modifier.height(4.dp))

        Text(
            text = description,
            color = Color(0xFFB3B3B3),
            fontSize = 10.sp,
            lineHeight = 12.sp
        )
    }
}

@Composable
fun FilterComparisonView(
    originalImageName: String = "Original",
    filteredImageName: String = "With Filter",
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(120.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        // Original
        Column(
            modifier = Modifier
                .weight(1f)
                .height(120.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(Color(0x33FFFFFF))
                .padding(8.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .background(Color(0x1A000000), RoundedCornerShape(4.dp))
            )

            Spacer(modifier = Modifier.height(4.dp))

            Text(
                text = originalImageName,
                color = Color(0xFFB3B3B3),
                fontSize = 9.sp
            )
        }

        Spacer(modifier = Modifier.width(8.dp))

        // Filtered
        Column(
            modifier = Modifier
                .weight(1f)
                .height(120.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(Color(0x33FFFFFF))
                .padding(8.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .background(Color(0x2600D4FF), RoundedCornerShape(4.dp))
            )

            Spacer(modifier = Modifier.height(4.dp))

            Text(
                text = filteredImageName,
                color = Color(0xFF00D4FF),
                fontSize = 9.sp
            )
        }
    }
}
