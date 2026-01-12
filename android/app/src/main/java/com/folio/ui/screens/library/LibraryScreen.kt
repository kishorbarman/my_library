package com.folio.ui.screens.library

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.folio.data.model.Book
import com.folio.data.model.ReadStatus
import com.folio.data.repository.BookFilter
import com.folio.data.repository.BookSort
import com.folio.data.repository.SortDirection
import com.folio.data.repository.SortField
import com.folio.ui.components.BookGridCard
import com.folio.ui.components.BookListCard

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LibraryScreen(
    isAuthenticated: Boolean,
    onSignIn: () -> Unit,
    onBookClick: (String) -> Unit,
    onAddBook: () -> Unit,
    viewModel: LibraryViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsState()

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text("My Library")
                        Text(
                            text = "${uiState.books.size} books",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                },
                actions = {
                    // View mode toggle
                    IconButton(onClick = {
                        viewModel.setViewMode(
                            if (uiState.viewMode == ViewMode.GRID) ViewMode.LIST else ViewMode.GRID
                        )
                    }) {
                        Icon(
                            imageVector = if (uiState.viewMode == ViewMode.GRID)
                                Icons.Default.ViewList else Icons.Default.GridView,
                            contentDescription = "Toggle view"
                        )
                    }

                    // Filter toggle
                    IconButton(onClick = { viewModel.toggleFilters() }) {
                        Icon(
                            imageVector = Icons.Default.FilterList,
                            contentDescription = "Filters"
                        )
                    }
                }
            )
        },
        floatingActionButton = {
            if (isAuthenticated) {
                FloatingActionButton(
                    onClick = onAddBook,
                    containerColor = MaterialTheme.colorScheme.primary
                ) {
                    Icon(
                        imageVector = Icons.Default.Add,
                        contentDescription = "Add Book"
                    )
                }
            }
        }
    ) { padding ->
        if (!isAuthenticated) {
            // Sign in prompt
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Book,
                        contentDescription = null,
                        modifier = Modifier.size(64.dp),
                        tint = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = "Sign in to view your library",
                        style = MaterialTheme.typography.titleMedium
                    )
                    Button(onClick = onSignIn) {
                        Text("Sign in with Google")
                    }
                }
            }
        } else {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding)
            ) {
                // Search bar
                OutlinedTextField(
                    value = uiState.searchQuery,
                    onValueChange = { viewModel.setSearchQuery(it) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                    placeholder = { Text("Search books...") },
                    leadingIcon = {
                        Icon(Icons.Default.Search, contentDescription = null)
                    },
                    trailingIcon = {
                        if (uiState.searchQuery.isNotBlank()) {
                            IconButton(onClick = { viewModel.setSearchQuery("") }) {
                                Icon(Icons.Default.Clear, contentDescription = "Clear")
                            }
                        }
                    },
                    singleLine = true,
                    shape = MaterialTheme.shapes.large
                )

                // Filters panel
                AnimatedVisibility(visible = uiState.showFilters) {
                    FilterPanel(
                        filter = uiState.filter,
                        sort = uiState.sort,
                        onFilterChange = { viewModel.setFilter(it) },
                        onSortChange = { viewModel.setSort(it) },
                        onClear = { viewModel.clearFilters() }
                    )
                }

                // Content
                if (uiState.isLoading) {
                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center
                    ) {
                        CircularProgressIndicator()
                    }
                } else if (uiState.books.isEmpty()) {
                    EmptyState(
                        message = if (uiState.searchQuery.isNotBlank() || uiState.filter != BookFilter())
                            "No books match your search"
                        else
                            "Your library is empty",
                        onAddBook = onAddBook
                    )
                } else {
                    when (uiState.viewMode) {
                        ViewMode.GRID -> BookGrid(
                            books = uiState.books,
                            onBookClick = onBookClick
                        )
                        ViewMode.LIST -> BookList(
                            books = uiState.books,
                            onBookClick = onBookClick
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun FilterPanel(
    filter: BookFilter,
    sort: BookSort,
    onFilterChange: (BookFilter) -> Unit,
    onSortChange: (BookSort) -> Unit,
    onClear: () -> Unit
) {
    var expandedSort by remember { mutableStateOf(false) }
    var expandedStatus by remember { mutableStateOf(false) }
    var expandedGenre by remember { mutableStateOf(false) }

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp),
        shape = MaterialTheme.shapes.medium,
        tonalElevation = 2.dp
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Filters", style = MaterialTheme.typography.titleSmall)
                TextButton(onClick = onClear) {
                    Text("Clear all")
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                // Sort dropdown
                ExposedDropdownMenuBox(
                    expanded = expandedSort,
                    onExpandedChange = { expandedSort = it },
                    modifier = Modifier.weight(1f)
                ) {
                    OutlinedTextField(
                        value = when (sort.field) {
                            SortField.DATE_ADDED -> "Date Added"
                            SortField.TITLE -> "Title"
                            SortField.RATING -> "Rating"
                            SortField.PUBLICATION_YEAR -> "Year"
                        },
                        onValueChange = {},
                        readOnly = true,
                        label = { Text("Sort by") },
                        trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = expandedSort) },
                        modifier = Modifier.menuAnchor()
                    )
                    ExposedDropdownMenu(
                        expanded = expandedSort,
                        onDismissRequest = { expandedSort = false }
                    ) {
                        DropdownMenuItem(
                            text = { Text("Date Added") },
                            onClick = {
                                onSortChange(BookSort(SortField.DATE_ADDED, SortDirection.DESC))
                                expandedSort = false
                            }
                        )
                        DropdownMenuItem(
                            text = { Text("Title") },
                            onClick = {
                                onSortChange(BookSort(SortField.TITLE, SortDirection.ASC))
                                expandedSort = false
                            }
                        )
                        DropdownMenuItem(
                            text = { Text("Rating") },
                            onClick = {
                                onSortChange(BookSort(SortField.RATING, SortDirection.DESC))
                                expandedSort = false
                            }
                        )
                    }
                }

                // Status filter
                ExposedDropdownMenuBox(
                    expanded = expandedStatus,
                    onExpandedChange = { expandedStatus = it },
                    modifier = Modifier.weight(1f)
                ) {
                    OutlinedTextField(
                        value = filter.readStatus?.name?.replaceFirstChar { it.uppercase() } ?: "All",
                        onValueChange = {},
                        readOnly = true,
                        label = { Text("Status") },
                        trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = expandedStatus) },
                        modifier = Modifier.menuAnchor()
                    )
                    ExposedDropdownMenu(
                        expanded = expandedStatus,
                        onDismissRequest = { expandedStatus = false }
                    ) {
                        DropdownMenuItem(
                            text = { Text("All") },
                            onClick = {
                                onFilterChange(filter.copy(readStatus = null))
                                expandedStatus = false
                            }
                        )
                        ReadStatus.entries.forEach { status ->
                            DropdownMenuItem(
                                text = { Text(status.name.replaceFirstChar { it.uppercase() }) },
                                onClick = {
                                    onFilterChange(filter.copy(readStatus = status))
                                    expandedStatus = false
                                }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun BookGrid(
    books: List<Book>,
    onBookClick: (String) -> Unit
) {
    LazyVerticalGrid(
        columns = GridCells.Adaptive(minSize = 150.dp),
        contentPadding = PaddingValues(16.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        items(books, key = { it.id }) { book ->
            BookGridCard(
                book = book,
                onClick = { onBookClick(book.id) }
            )
        }
    }
}

@Composable
private fun BookList(
    books: List<Book>,
    onBookClick: (String) -> Unit
) {
    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        items(books, key = { it.id }) { book ->
            BookListCard(
                book = book,
                onClick = { onBookClick(book.id) }
            )
        }
    }
}

@Composable
private fun EmptyState(
    message: String,
    onAddBook: () -> Unit
) {
    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Icon(
                imageVector = Icons.Default.Book,
                contentDescription = null,
                modifier = Modifier.size(64.dp),
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = message,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Button(onClick = onAddBook) {
                Icon(Icons.Default.Add, contentDescription = null)
                Spacer(modifier = Modifier.width(8.dp))
                Text("Add your first book")
            }
        }
    }
}
