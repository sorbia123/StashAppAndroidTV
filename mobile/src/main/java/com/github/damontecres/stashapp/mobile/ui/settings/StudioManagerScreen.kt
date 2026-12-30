package com.github.damontecres.stashapp.mobile.ui.settings

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import coil3.compose.AsyncImage
import com.github.damontecres.stashapp.mobile.ui.home.BackArrowIcon
import com.github.damontecres.stashapp.mobile.util.fixStashMediaUrl
import kotlinx.coroutines.delay
import kotlin.time.Duration.Companion.milliseconds

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StudioManagerScreen(
    serverUrl: String,
    apiKey: String,
    username: String,
    password: String,
    onBack: () -> Unit,
    onStudioClick: (studioId: String, studioName: String) -> Unit,
    viewModel: StudioManagerViewModel = viewModel()
) {
    val state by viewModel.state.collectAsState()
    var searchQuery by remember { mutableStateOf("") }

    LaunchedEffect(Unit) {
        viewModel.loadStudios(serverUrl, apiKey, username, password)
    }

    var isInitialSearch by remember { mutableStateOf(true) }
    LaunchedEffect(searchQuery) {
        if (isInitialSearch) {
            isInitialSearch = false
            return@LaunchedEffect
        }
        delay(400.milliseconds)
        viewModel.loadStudios(serverUrl, apiKey, username, password, searchQuery)
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Studios") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        BackArrowIcon()
                    }
                }
            )
        }
    ) { paddingValues ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
        ) {
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                label = { Text("Search studios...") },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp)
            )

            when {
                state.isLoading -> {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator()
                    }
                }
                state.studios.isEmpty() -> {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Text("No studios found", style = MaterialTheme.typography.bodyLarge)
                    }
                }
                else -> {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        items(state.studios) { studio ->
                            val imageUrl = fixStashMediaUrl(studio.image_path ?: "", serverUrl, apiKey)
                            Card(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { onStudioClick(studio.id, studio.name) },
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(16.dp)
                                ) {
                                    if (imageUrl.isNotBlank()) {
                                        AsyncImage(
                                            model = imageUrl,
                                            contentDescription = studio.name,
                                            contentScale = ContentScale.Crop,
                                            modifier = Modifier
                                                .size(56.dp)
                                                .padding(2.dp)
                                        )
                                    }
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(text = studio.name, style = MaterialTheme.typography.titleMedium)
                                        Text(text = "${studio.scene_count ?: 0} scenes", style = MaterialTheme.typography.bodySmall)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
