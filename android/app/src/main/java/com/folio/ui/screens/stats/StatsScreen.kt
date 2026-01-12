package com.folio.ui.screens.stats

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.folio.data.model.Book
import com.folio.data.model.OwnershipStatus
import com.folio.data.model.ReadStatus
import com.folio.data.repository.BookRepository
import com.folio.ui.theme.*
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import javax.inject.Inject

data class Stats(
    val totalOwned: Int = 0,
    val totalWishlist: Int = 0,
    val totalRead: Int = 0,
    val totalReading: Int = 0,
    val totalUnread: Int = 0,
    val averageRating: Float = 0f,
    val genreDistribution: Map<String, Int> = emptyMap()
)

data class StatsUiState(
    val stats: Stats = Stats(),
    val isLoading: Boolean = true
)

@HiltViewModel
class StatsViewModel @Inject constructor(
    private val bookRepository: BookRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(StatsUiState())
    val uiState: StateFlow<StatsUiState> = _uiState.asStateFlow()

    init {
        loadStats()
    }

    private fun loadStats() {
        viewModelScope.launch {
            combine(
                bookRepository.getBooks(ownershipStatus = OwnershipStatus.owned),
                bookRepository.getBooks(ownershipStatus = OwnershipStatus.wishlist)
            ) { owned, wishlist ->
                val read = owned.filter { it.readStatus == ReadStatus.read }
                val reading = owned.filter { it.readStatus == ReadStatus.reading }
                val unread = owned.filter { it.readStatus == ReadStatus.unread }
                val rated = owned.filter { it.rating != null }
                val avgRating = if (rated.isNotEmpty())
                    rated.mapNotNull { it.rating }.average().toFloat()
                else 0f

                val genreDistribution = owned.groupBy { it.genre }
                    .mapValues { it.value.size }
                    .toList()
                    .sortedByDescending { it.second }
                    .take(5)
                    .toMap()

                Stats(
                    totalOwned = owned.size,
                    totalWishlist = wishlist.size,
                    totalRead = read.size,
                    totalReading = reading.size,
                    totalUnread = unread.size,
                    averageRating = avgRating,
                    genreDistribution = genreDistribution
                )
            }.collect { stats ->
                _uiState.update { it.copy(stats = stats, isLoading = false) }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StatsScreen(
    isAuthenticated: Boolean,
    onSignIn: () -> Unit,
    viewModel: StatsViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsState()

    Scaffold(
        topBar = {
            TopAppBar(title = { Text("Statistics") })
        }
    ) { padding ->
        if (!isAuthenticated) {
            Box(
                modifier = Modifier.fillMaxSize().padding(padding),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("Sign in to view statistics")
                    Spacer(modifier = Modifier.height(16.dp))
                    Button(onClick = onSignIn) { Text("Sign In") }
                }
            }
        } else if (uiState.isLoading) {
            Box(
                modifier = Modifier.fillMaxSize().padding(padding),
                contentAlignment = Alignment.Center
            ) {
                CircularProgressIndicator()
            }
        } else {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding)
                    .verticalScroll(rememberScrollState())
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                // Overview cards
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    StatCard(
                        title = "Owned",
                        value = uiState.stats.totalOwned.toString(),
                        icon = Icons.Default.Book,
                        modifier = Modifier.weight(1f)
                    )
                    StatCard(
                        title = "Read",
                        value = uiState.stats.totalRead.toString(),
                        icon = Icons.Default.CheckCircle,
                        modifier = Modifier.weight(1f)
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    StatCard(
                        title = "Reading",
                        value = uiState.stats.totalReading.toString(),
                        icon = Icons.Default.AutoStories,
                        modifier = Modifier.weight(1f)
                    )
                    StatCard(
                        title = "Avg Rating",
                        value = String.format("%.1f", uiState.stats.averageRating),
                        icon = Icons.Default.Star,
                        modifier = Modifier.weight(1f)
                    )
                }

                // Genre distribution
                Card(
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text(
                            "Top Genres",
                            style = MaterialTheme.typography.titleMedium
                        )
                        Spacer(modifier = Modifier.height(12.dp))

                        uiState.stats.genreDistribution.forEach { (genre, count) ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 4.dp),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(genre, style = MaterialTheme.typography.bodyMedium)
                                Text(
                                    "$count books",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            val progress = count.toFloat() / uiState.stats.totalOwned.coerceAtLeast(1)
                            LinearProgressIndicator(
                                progress = { progress },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(8.dp),
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                        }
                    }
                }

                // Wishlist card
                StatCard(
                    title = "On Wishlist",
                    value = uiState.stats.totalWishlist.toString(),
                    icon = Icons.Default.Favorite,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
    }
}

@Composable
private fun StatCard(
    title: String,
    value: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    modifier: Modifier = Modifier
) {
    Card(modifier = modifier) {
        Row(
            modifier = Modifier.padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Surface(
                shape = MaterialTheme.shapes.medium,
                color = MaterialTheme.colorScheme.primaryContainer
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    modifier = Modifier.padding(12.dp),
                    tint = MaterialTheme.colorScheme.onPrimaryContainer
                )
            }
            Column {
                Text(
                    text = value,
                    style = MaterialTheme.typography.headlineMedium
                )
                Text(
                    text = title,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}
