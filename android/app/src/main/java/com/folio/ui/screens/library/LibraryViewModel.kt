package com.folio.ui.screens.library

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.folio.data.model.Book
import com.folio.data.model.OwnershipStatus
import com.folio.data.model.ReadStatus
import com.folio.data.repository.BookFilter
import com.folio.data.repository.BookRepository
import com.folio.data.repository.BookSort
import com.folio.data.repository.SortDirection
import com.folio.data.repository.SortField
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import javax.inject.Inject

enum class ViewMode {
    GRID, LIST
}

data class LibraryUiState(
    val books: List<Book> = emptyList(),
    val isLoading: Boolean = true,
    val viewMode: ViewMode = ViewMode.GRID,
    val searchQuery: String = "",
    val filter: BookFilter = BookFilter(),
    val sort: BookSort = BookSort(),
    val showFilters: Boolean = false
)

@HiltViewModel
class LibraryViewModel @Inject constructor(
    private val bookRepository: BookRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(LibraryUiState())
    val uiState: StateFlow<LibraryUiState> = _uiState.asStateFlow()

    init {
        loadBooks()
    }

    private fun loadBooks() {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true) }

            bookRepository.getBooks(
                ownershipStatus = OwnershipStatus.owned,
                filter = _uiState.value.filter,
                sort = _uiState.value.sort,
                searchQuery = _uiState.value.searchQuery
            ).collect { books ->
                _uiState.update {
                    it.copy(books = books, isLoading = false)
                }
            }
        }
    }

    fun setViewMode(mode: ViewMode) {
        _uiState.update { it.copy(viewMode = mode) }
    }

    fun setSearchQuery(query: String) {
        _uiState.update { it.copy(searchQuery = query) }
        loadBooks()
    }

    fun setFilter(filter: BookFilter) {
        _uiState.update { it.copy(filter = filter) }
        loadBooks()
    }

    fun setSort(sort: BookSort) {
        _uiState.update { it.copy(sort = sort) }
        loadBooks()
    }

    fun toggleFilters() {
        _uiState.update { it.copy(showFilters = !it.showFilters) }
    }

    fun clearFilters() {
        _uiState.update {
            it.copy(
                filter = BookFilter(),
                searchQuery = ""
            )
        }
        loadBooks()
    }

    fun refresh() {
        loadBooks()
    }
}
