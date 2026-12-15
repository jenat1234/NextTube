package com.nexttube.player.ui.screens.search

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.PlaylistPlay
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.nexttube.player.domain.model.Playlist
import com.nexttube.player.domain.model.VideoItem
import com.nexttube.player.ui.components.VideoCompactRow

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SearchScreen(
    allVideos: List<VideoItem>,
    playlists: List<Playlist>,
    searchHistory: List<String>,
    onBack: () -> Unit,
    onSubmitQuery: (String) -> Unit,
    onRemoveHistoryItem: (String) -> Unit,
    onClearHistory: () -> Unit,
    onPlayVideo: (List<VideoItem>, Int) -> Unit,
    onOpenPlaylist: (Playlist) -> Unit
) {
    var query by remember { mutableStateOf("") }

    val matchingVideos = remember(query, allVideos) {
        val q = query.trim().lowercase()
        if (q.isEmpty()) emptyList()
        else allVideos.filter {
            it.title.lowercase().contains(q) ||
                it.displayName.lowercase().contains(q) ||
                it.folderName.lowercase().contains(q)
        }
    }

    val matchingPlaylists = remember(query, playlists) {
        val q = query.trim().lowercase()
        if (q.isEmpty()) emptyList()
        else playlists.filter { it.name.lowercase().contains(q) }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                title = {
                    TextField(
                        value = query,
                        onValueChange = { query = it },
                        placeholder = { Text("Search title, file, folder, playlist...") },
                        singleLine = true,
                        colors = TextFieldDefaults.colors(
                            focusedContainerColor = Color.Transparent,
                            unfocusedContainerColor = Color.Transparent,
                            focusedIndicatorColor = Color.Transparent,
                            unfocusedIndicatorColor = Color.Transparent
                        ),
                        modifier = Modifier.fillMaxWidth()
                    )
                },
                actions = {
                    if (query.isNotEmpty()) {
                        IconButton(onClick = { query = "" }) {
                            Icon(Icons.Default.Clear, contentDescription = "Clear")
                        }
                    }
                }
            )
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(bottom = 24.dp)
        ) {
            if (query.isBlank()) {
                if (searchHistory.isNotEmpty()) {
                    item {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 8.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Recent Searches", style = MaterialTheme.typography.titleSmall)
                            TextButton(onClick = onClearHistory) {
                                Text("Clear All")
                            }
                        }
                    }
                    items(searchHistory) { item ->
                        ListItem(
                            headlineContent = { Text(item) },
                            leadingContent = { Icon(Icons.Default.History, contentDescription = null) },
                            trailingContent = {
                                IconButton(onClick = { onRemoveHistoryItem(item) }) {
                                    Icon(Icons.Default.Clear, contentDescription = "Remove")
                                }
                            },
                            modifier = Modifier.clickable { query = item }
                        )
                    }
                }
            } else {
                if (matchingPlaylists.isNotEmpty()) {
                    item {
                        Text(
                            text = "Playlists",
                            style = MaterialTheme.typography.titleSmall,
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                        )
                    }
                    items(matchingPlaylists) { pl ->
                        ListItem(
                            headlineContent = { Text(pl.name) },
                            supportingContent = { Text("${pl.videoCount} videos") },
                            leadingContent = { Icon(Icons.Default.PlaylistPlay, contentDescription = null) },
                            modifier = Modifier.clickable {
                                onSubmitQuery(query)
                                onOpenPlaylist(pl)
                            }
                        )
                    }
                }

                item {
                    Text(
                        text = "Videos (${matchingVideos.size})",
                        style = MaterialTheme.typography.titleSmall,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                    )
                }

                itemsIndexed(matchingVideos, key = { _, v -> v.id }) { idx, video ->
                    VideoCompactRow(
                        video = video,
                        onClick = {
                            onSubmitQuery(query)
                            onPlayVideo(matchingVideos, idx)
                        }
                    )
                }
            }
        }
    }
}
