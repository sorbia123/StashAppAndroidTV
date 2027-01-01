package com.github.damontecres.stashapp.mobile.ui.home

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.github.damontecres.stashapp.mobile.api.type.ResolutionEnum

data class AdvancedFilterState(
    val minRating: Int? = null,
    val resolution: ResolutionEnum? = null,
    val organized: Boolean? = null,
    val minDurationMinutes: Int? = null,
    val maxDurationMinutes: Int? = null,
    val minOCounter: Int? = null,
    val hasMarkers: Boolean? = null,
    val performerFavorite: Boolean? = null,
) {
    fun activeCount(): Int {
        var count = 0
        if (minRating != null) count++
        if (resolution != null) count++
        if (organized != null) count++
        if ((minDurationMinutes != null) || (maxDurationMinutes != null)) count++
        if (minOCounter != null) count++
        if (hasMarkers != null) count++
        if (performerFavorite != null) count++
        return count
    }
}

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
    var minDurationMinutes by remember { mutableStateOf(initialFilter.minDurationMinutes) }
    var maxDurationMinutes by remember { mutableStateOf(initialFilter.maxDurationMinutes) }
    var minOCounter by remember { mutableStateOf(initialFilter.minOCounter) }
    var hasMarkers by remember { mutableStateOf(initialFilter.hasMarkers) }
    var performerFavorite by remember { mutableStateOf(initialFilter.performerFavorite) }

    val currentActiveState = remember(
        minRating, resolution, organized, minDurationMinutes,
        maxDurationMinutes, minOCounter, hasMarkers, performerFavorite
    ) {
        AdvancedFilterState(
            minRating = minRating,
            resolution = resolution,
            organized = organized,
            minDurationMinutes = minDurationMinutes,
            maxDurationMinutes = maxDurationMinutes,
            minOCounter = minOCounter,
            hasMarkers = hasMarkers,
            performerFavorite = performerFavorite
        )
    }

    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(24.dp),
            verticalArrangement = Arrangement.spacedBy(20.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Advanced Filters",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold
                )

                if (currentActiveState.activeCount() > 0) {
                    Badge(
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary
                    ) {
                        Text(
                            text = "${currentActiveState.activeCount()} Active",
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                            style = MaterialTheme.typography.labelMedium
                        )
                    }
                }
            }

            // 1. Minimum Rating Filter
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "Minimum Rating: ${minRating?.let { "${it / 20}★" } ?: "All"}",
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold
                )
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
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

            // 2. Resolution Filter
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "Resolution",
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold
                )
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    val resolutions = listOf(
                        null to "All",
                        ResolutionEnum.FOUR_K to "4K",
                        ResolutionEnum.FULL_HD to "1080p",
                        ResolutionEnum.STANDARD_HD to "720p",
                        ResolutionEnum.STANDARD to "480p",
                        ResolutionEnum.LOW to "Low"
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

            // 3. Duration Filter
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "Duration",
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold
                )
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    val durationPresets = listOf(
                        Triple(null, null, "All"),
                        Triple(0, 10, "< 10 min"),
                        Triple(10, 30, "10 - 30 min"),
                        Triple(30, 60, "30 - 60 min"),
                        Triple(60, null, "> 60 min")
                    )
                    durationPresets.forEach { (minMins, maxMins, label) ->
                        val selected = minDurationMinutes == minMins && maxDurationMinutes == maxMins
                        FilterChip(
                            selected = selected,
                            onClick = {
                                minDurationMinutes = minMins
                                maxDurationMinutes = maxMins
                            },
                            label = { Text(label) }
                        )
                    }
                }
            }

            // 4. O-Counter Threshold Filter
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "O-Counter Minimum",
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold
                )
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    listOf(null to "All", 1 to "1+", 5 to "5+", 10 to "10+", 20 to "20+").forEach { (oCount, label) ->
                        FilterChip(
                            selected = minOCounter == oCount,
                            onClick = { minOCounter = oCount },
                            label = { Text(label) }
                        )
                    }
                }
            }

            // 5. Organized Filter
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "Organized Status",
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold
                )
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

            // 6. Scene Markers Filter
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "Scene Markers",
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    listOf(null to "All", true to "Has Markers", false to "No Markers").forEach { (hasM, label) ->
                        FilterChip(
                            selected = hasMarkers == hasM,
                            onClick = { hasMarkers = hasM },
                            label = { Text(label) }
                        )
                    }
                }
            }

            // 7. Favorite Performers Filter
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "Performer Filter",
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    listOf(null to "All Performers", true to "Favorite Performers Only").forEach { (pref, label) ->
                        FilterChip(
                            selected = performerFavorite == pref,
                            onClick = { performerFavorite = pref },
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
                        minDurationMinutes = null
                        maxDurationMinutes = null
                        minOCounter = null
                        hasMarkers = null
                        performerFavorite = null
                    }
                ) {
                    Text("Reset All")
                }

                Button(
                    modifier = Modifier.weight(1f),
                    onClick = {
                        onApplyFilter(currentActiveState)
                        onDismiss()
                    }
                ) {
                    val count = currentActiveState.activeCount()
                    Text(if (count > 0) "Apply ($count)" else "Apply Filters")
                }
            }
            Spacer(modifier = Modifier.height(24.dp))
        }
    }
}
