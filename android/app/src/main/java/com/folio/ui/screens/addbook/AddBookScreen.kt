package com.folio.ui.screens.addbook

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import coil.compose.AsyncImage
import com.folio.data.model.*
import com.folio.data.repository.BookRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import javax.inject.Inject

data class AddBookUiState(
    val formData: BookFormData = BookFormData(),
    val coverUri: Uri? = null,
    val isLoading: Boolean = false,
    val isRecognizing: Boolean = false,
    val recognitionConfidence: Double? = null,
    val recognitionError: String? = null,
    val error: String? = null
)

@HiltViewModel
class AddBookViewModel @Inject constructor(
    private val bookRepository: BookRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(AddBookUiState())
    val uiState: StateFlow<AddBookUiState> = _uiState.asStateFlow()

    fun updateFormData(formData: BookFormData) {
        _uiState.update { it.copy(formData = formData) }
    }

    fun setCoverUri(uri: Uri?) {
        _uiState.update { it.copy(coverUri = uri, recognitionConfidence = null, recognitionError = null) }
    }

    fun recognizeFromImage(uri: Uri) {
        _uiState.update {
            it.copy(
                coverUri = uri,
                isRecognizing = true,
                recognitionError = null,
                recognitionConfidence = null
            )
        }

        viewModelScope.launch {
            val result = bookRepository.recognizeBookFromImage(uri)
            result.fold(
                onSuccess = { recognition ->
                    val newFormData = recognition.toFormData()
                    _uiState.update {
                        it.copy(
                            formData = newFormData,
                            isRecognizing = false,
                            recognitionConfidence = recognition.confidence,
                            recognitionError = null
                        )
                    }
                },
                onFailure = { e ->
                    _uiState.update {
                        it.copy(
                            isRecognizing = false,
                            recognitionError = "Couldn't extract details - please fill manually",
                            recognitionConfidence = null
                        )
                    }
                }
            )
        }
    }

    fun clearRecognitionState() {
        _uiState.update {
            it.copy(
                coverUri = null,
                recognitionConfidence = null,
                recognitionError = null,
                formData = BookFormData()
            )
        }
    }

    fun addBook(onSuccess: (String) -> Unit) {
        val formData = _uiState.value.formData
        if (formData.title.isBlank()) {
            _uiState.update { it.copy(error = "Title is required") }
            return
        }

        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, error = null) }

            val result = bookRepository.addBook(formData, _uiState.value.coverUri)
            result.fold(
                onSuccess = { bookId ->
                    _uiState.update { it.copy(isLoading = false) }
                    onSuccess(bookId)
                },
                onFailure = { e ->
                    _uiState.update { it.copy(isLoading = false, error = e.message) }
                }
            )
        }
    }
}

@Composable
fun AddBookScreen(
    onNavigateBack: () -> Unit,
    onBookAdded: (String) -> Unit,
    viewModel: AddBookViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsState()

    val imagePickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri: Uri? ->
        uri?.let { viewModel.recognizeFromImage(it) }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Add Book") },
                navigationIcon = {
                    IconButton(onClick = onNavigateBack) {
                        Icon(Icons.Default.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    TextButton(
                        onClick = { viewModel.addBook(onBookAdded) },
                        enabled = !uiState.isLoading && !uiState.isRecognizing
                    ) {
                        if (uiState.isLoading) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(20.dp),
                                strokeWidth = 2.dp
                            )
                        } else {
                            Text("Save")
                        }
                    }
                }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Error message
            uiState.error?.let { error ->
                Card(
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.errorContainer
                    )
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            Icons.Default.Error,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.error
                        )
                        Text(
                            error,
                            color = MaterialTheme.colorScheme.onErrorContainer
                        )
                    }
                }
            }

            // Cover image section with recognition
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
                )
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    // Cover image preview
                    Box(
                        modifier = Modifier
                            .size(width = 120.dp, height = 180.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(MaterialTheme.colorScheme.surfaceVariant)
                            .clickable(enabled = !uiState.isRecognizing) {
                                imagePickerLauncher.launch("image/*")
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        when {
                            uiState.isRecognizing -> {
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.Center
                                ) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(32.dp),
                                        strokeWidth = 3.dp
                                    )
                                    Spacer(modifier = Modifier.height(8.dp))
                                    Text(
                                        "Analyzing...",
                                        style = MaterialTheme.typography.labelSmall
                                    )
                                }
                            }
                            uiState.coverUri != null -> {
                                AsyncImage(
                                    model = uiState.coverUri,
                                    contentDescription = "Cover",
                                    modifier = Modifier.fillMaxSize(),
                                    contentScale = ContentScale.Crop
                                )
                            }
                            else -> {
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    Icon(
                                        Icons.Default.AddPhotoAlternate,
                                        contentDescription = null,
                                        modifier = Modifier.size(40.dp),
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Spacer(modifier = Modifier.height(8.dp))
                                    Text(
                                        "Add Cover",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    // Single button for adding cover
                    Button(
                        onClick = { imagePickerLauncher.launch("image/*") },
                        enabled = !uiState.isRecognizing,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Default.CameraAlt, contentDescription = null)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(if (uiState.coverUri == null) "Add Cover Image" else "Change Cover")
                    }

                    // Recognition status
                    uiState.recognitionConfidence?.let { confidence ->
                        Spacer(modifier = Modifier.height(8.dp))
                        Card(
                            colors = CardDefaults.cardColors(
                                containerColor = MaterialTheme.colorScheme.primaryContainer
                            )
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    Icons.Default.AutoAwesome,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp),
                                    tint = MaterialTheme.colorScheme.primary
                                )
                                Text(
                                    "Auto-filled (${(confidence * 100).toInt()}% confident)",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                            }
                        }
                    }

                    uiState.recognitionError?.let { error ->
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            error,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center
                        )
                    }

                    // Remove cover button
                    if (uiState.coverUri != null && !uiState.isRecognizing) {
                        TextButton(
                            onClick = { viewModel.clearRecognitionState() }
                        ) {
                            Text("Remove & Clear", color = MaterialTheme.colorScheme.error)
                        }
                    }

                    // Helper text
                    if (uiState.coverUri == null) {
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            "Add a photo of the book cover to auto-fill details",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            }

            // Title
            OutlinedTextField(
                value = uiState.formData.title,
                onValueChange = { viewModel.updateFormData(uiState.formData.copy(title = it)) },
                label = { Text("Title *") },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                enabled = !uiState.isRecognizing
            )

            // Authors
            OutlinedTextField(
                value = uiState.formData.authors,
                onValueChange = { viewModel.updateFormData(uiState.formData.copy(authors = it)) },
                label = { Text("Author(s)") },
                placeholder = { Text("Separate multiple with commas") },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                enabled = !uiState.isRecognizing
            )

            // ISBN
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                OutlinedTextField(
                    value = uiState.formData.isbn13,
                    onValueChange = { viewModel.updateFormData(uiState.formData.copy(isbn13 = it)) },
                    label = { Text("ISBN-13") },
                    modifier = Modifier.weight(1f),
                    singleLine = true,
                    enabled = !uiState.isRecognizing
                )
                OutlinedTextField(
                    value = uiState.formData.isbn10,
                    onValueChange = { viewModel.updateFormData(uiState.formData.copy(isbn10 = it)) },
                    label = { Text("ISBN-10") },
                    modifier = Modifier.weight(1f),
                    singleLine = true,
                    enabled = !uiState.isRecognizing
                )
            }

            // Genre dropdown
            var genreExpanded by remember { mutableStateOf(false) }
            ExposedDropdownMenuBox(
                expanded = genreExpanded,
                onExpandedChange = { if (!uiState.isRecognizing) genreExpanded = it }
            ) {
                OutlinedTextField(
                    value = uiState.formData.genre,
                    onValueChange = {},
                    readOnly = true,
                    label = { Text("Genre") },
                    trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = genreExpanded) },
                    modifier = Modifier.fillMaxWidth().menuAnchor(),
                    enabled = !uiState.isRecognizing
                )
                ExposedDropdownMenu(
                    expanded = genreExpanded,
                    onDismissRequest = { genreExpanded = false }
                ) {
                    Book.GENRES.forEach { genre ->
                        DropdownMenuItem(
                            text = { Text(genre) },
                            onClick = {
                                viewModel.updateFormData(uiState.formData.copy(genre = genre))
                                genreExpanded = false
                            }
                        )
                    }
                }
            }

            // Publisher and Year
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                OutlinedTextField(
                    value = uiState.formData.publisher,
                    onValueChange = { viewModel.updateFormData(uiState.formData.copy(publisher = it)) },
                    label = { Text("Publisher") },
                    modifier = Modifier.weight(1f),
                    singleLine = true,
                    enabled = !uiState.isRecognizing
                )
                OutlinedTextField(
                    value = uiState.formData.publicationYear,
                    onValueChange = { viewModel.updateFormData(uiState.formData.copy(publicationYear = it)) },
                    label = { Text("Year") },
                    modifier = Modifier.weight(0.5f),
                    singleLine = true,
                    enabled = !uiState.isRecognizing
                )
            }

            // Format dropdown
            var formatExpanded by remember { mutableStateOf(false) }
            ExposedDropdownMenuBox(
                expanded = formatExpanded,
                onExpandedChange = { if (!uiState.isRecognizing) formatExpanded = it }
            ) {
                OutlinedTextField(
                    value = uiState.formData.format.name.replaceFirstChar { it.uppercase() },
                    onValueChange = {},
                    readOnly = true,
                    label = { Text("Format") },
                    trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = formatExpanded) },
                    modifier = Modifier.fillMaxWidth().menuAnchor(),
                    enabled = !uiState.isRecognizing
                )
                ExposedDropdownMenu(
                    expanded = formatExpanded,
                    onDismissRequest = { formatExpanded = false }
                ) {
                    BookFormat.entries.forEach { format ->
                        DropdownMenuItem(
                            text = { Text(format.name.replaceFirstChar { it.uppercase() }) },
                            onClick = {
                                viewModel.updateFormData(uiState.formData.copy(format = format))
                                formatExpanded = false
                            }
                        )
                    }
                }
            }

            // Ownership
            var ownershipExpanded by remember { mutableStateOf(false) }
            ExposedDropdownMenuBox(
                expanded = ownershipExpanded,
                onExpandedChange = { if (!uiState.isRecognizing) ownershipExpanded = it }
            ) {
                OutlinedTextField(
                    value = if (uiState.formData.ownershipStatus == OwnershipStatus.owned)
                        "I own this book" else "Add to wishlist",
                    onValueChange = {},
                    readOnly = true,
                    label = { Text("Ownership") },
                    trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = ownershipExpanded) },
                    modifier = Modifier.fillMaxWidth().menuAnchor(),
                    enabled = !uiState.isRecognizing
                )
                ExposedDropdownMenu(
                    expanded = ownershipExpanded,
                    onDismissRequest = { ownershipExpanded = false }
                ) {
                    DropdownMenuItem(
                        text = { Text("I own this book") },
                        onClick = {
                            viewModel.updateFormData(uiState.formData.copy(ownershipStatus = OwnershipStatus.owned))
                            ownershipExpanded = false
                        }
                    )
                    DropdownMenuItem(
                        text = { Text("Add to wishlist") },
                        onClick = {
                            viewModel.updateFormData(uiState.formData.copy(ownershipStatus = OwnershipStatus.wishlist))
                            ownershipExpanded = false
                        }
                    )
                }
            }

            // Location
            OutlinedTextField(
                value = uiState.formData.location,
                onValueChange = { viewModel.updateFormData(uiState.formData.copy(location = it)) },
                label = { Text("Location") },
                placeholder = { Text("e.g., Office shelf") },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                enabled = !uiState.isRecognizing
            )

            // Notes
            OutlinedTextField(
                value = uiState.formData.notes,
                onValueChange = { viewModel.updateFormData(uiState.formData.copy(notes = it)) },
                label = { Text("Notes") },
                modifier = Modifier.fillMaxWidth(),
                minLines = 3,
                enabled = !uiState.isRecognizing
            )

            Spacer(modifier = Modifier.height(32.dp))
        }
    }
}
