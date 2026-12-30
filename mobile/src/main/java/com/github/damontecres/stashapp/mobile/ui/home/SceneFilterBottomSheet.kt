package com.github.damontecres.stashapp.mobile.ui.home

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.github.damontecres.stashapp.mobile.api.type.ResolutionEnum

data class AdvancedFilterState(
    val minRating: Int? = null,
    val resolution: ResolutionEnum? = null,
    val organized: Boolean? = null
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SceneFilterBottomSheet(
    initialFilter: AdvancedFilterState,
    onApplyFilter: (AdvancedFilterState) -> Unit,
    onDismiss: () -> Unit
) {
    var minRating by remember { mutableStateOf(initialFilter.minRating) }
    var resolution by remember { mutableStateOf(initialFilter.resolution) }
    var organized by remember { mutableStateOf(initialFilter.organized) }

    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(24.dp),
            verticalArrangement = Arrangement.spacedBy(20.dp)
        ) {
            Text(
                text = "Advanced Filters",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold
            )

            // Minimum Rating Filter
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(text = "Minimum Rating: ${minRating ?: 0}★", style = MaterialTheme.typography.bodyMedium)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    listOf(null, 20, 40, 60, 80, 100).forEach { rating ->
                        val label = if (rating == null) "All" else "${rating / 20}★"
                        FilterChip(
                            selected = minRating == rating,
                            onClick = { minRating = rating },
                            label = { Text(label) }
                        )
                    }
                }
            }

            // Resolution Filter
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(text = "Resolution", style = MaterialTheme.typography.bodyMedium)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    val resolutions = listOf(
                        null to "All",
                        ResolutionEnum.FOUR_K to "4K",
                        ResolutionEnum.FULL_HD to "1080p",
                        ResolutionEnum.STANDARD_HD to "720p"
                    )
                    resolutions.forEach { (res, label) ->
                        FilterChip(
                            selected = resolution == res,
                            onClick = { resolution = res },
                            label = { Text(label) }
                        )
                    }
                }
            }

            // Organized Filter
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(text = "Organized", style = MaterialTheme.typography.bodyMedium)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    listOf(null to "All", true to "Yes", false to "No").forEach { (org, label) ->
                        FilterChip(
                            selected = organized == org,
                            onClick = { organized = org },
                            label = { Text(label) }
                        )
                    }
                }
            }

            // Action Buttons
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                OutlinedButton(
                    modifier = Modifier.weight(1f),
                    onClick = {
                        minRating = null
                        resolution = null
                        organized = null
                    }
                ) {
                    Text("Reset")
                }

                Button(
                    modifier = Modifier.weight(1f),
                    onClick = {
                        onApplyFilter(AdvancedFilterState(minRating, resolution, organized))
                        onDismiss()
                    }
                ) {
                    Text("Apply Filters")
                }
            }
            Spacer(modifier = Modifier.height(24.dp))
        }
    }
}
