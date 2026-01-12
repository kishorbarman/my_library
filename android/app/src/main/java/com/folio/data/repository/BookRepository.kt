package com.folio.data.repository

import android.net.Uri
import com.folio.data.model.Book
import com.folio.data.model.BookFormData
import com.folio.data.model.BookRecognitionResult
import com.folio.data.model.OwnershipStatus
import com.folio.data.model.ReadStatus
import com.google.firebase.Timestamp
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import com.google.firebase.functions.FirebaseFunctions
import com.google.firebase.storage.FirebaseStorage
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

data class BookFilter(
    val genre: String? = null,
    val readStatus: ReadStatus? = null,
    val rating: Int? = null
)

enum class SortField {
    TITLE, DATE_ADDED, RATING, PUBLICATION_YEAR
}

enum class SortDirection {
    ASC, DESC
}

data class BookSort(
    val field: SortField = SortField.DATE_ADDED,
    val direction: SortDirection = SortDirection.DESC
)

@Singleton
class BookRepository @Inject constructor(
    private val firestore: FirebaseFirestore,
    private val storage: FirebaseStorage,
    private val functions: FirebaseFunctions,
    private val authRepository: AuthRepository
) {
    private val booksCollection = firestore.collection("books")

    fun getBooks(
        ownershipStatus: OwnershipStatus = OwnershipStatus.owned,
        filter: BookFilter = BookFilter(),
        sort: BookSort = BookSort(),
        searchQuery: String = ""
    ): Flow<List<Book>> = callbackFlow {
        val userId = authRepository.currentUserId
        if (userId == null) {
            trySend(emptyList())
            close()
            return@callbackFlow
        }

        var query: Query = booksCollection
            .whereEqualTo("userId", userId)
            .whereEqualTo("ownershipStatus", ownershipStatus.name)

        // Apply filters
        filter.genre?.let {
            query = query.whereEqualTo("genre", it)
        }
        filter.readStatus?.let {
            query = query.whereEqualTo("readStatus", it.name)
        }
        filter.rating?.let {
            query = query.whereEqualTo("rating", it)
        }

        // Apply sorting
        val sortFieldName = when (sort.field) {
            SortField.TITLE -> "title"
            SortField.DATE_ADDED -> "dateAdded"
            SortField.RATING -> "rating"
            SortField.PUBLICATION_YEAR -> "publicationYear"
        }
        val direction = when (sort.direction) {
            SortDirection.ASC -> Query.Direction.ASCENDING
            SortDirection.DESC -> Query.Direction.DESCENDING
        }
        query = query.orderBy(sortFieldName, direction)

        val listener = query.addSnapshotListener { snapshot, error ->
            if (error != null) {
                close(error)
                return@addSnapshotListener
            }

            val books = snapshot?.documents?.mapNotNull { doc ->
                doc.toObject(Book::class.java)
            } ?: emptyList()

            // Client-side search filtering
            val filteredBooks = if (searchQuery.isNotBlank()) {
                val searchLower = searchQuery.lowercase()
                books.filter { book ->
                    book.title.lowercase().contains(searchLower) ||
                    book.authors.any { it.lowercase().contains(searchLower) } ||
                    book.notes?.lowercase()?.contains(searchLower) == true ||
                    book.publisher?.lowercase()?.contains(searchLower) == true ||
                    book.isbn10?.contains(searchQuery) == true ||
                    book.isbn13?.contains(searchQuery) == true
                }
            } else {
                books
            }

            trySend(filteredBooks)
        }

        awaitClose { listener.remove() }
    }

    suspend fun getBook(bookId: String): Book? {
        return try {
            val snapshot = booksCollection.document(bookId).get().await()
            snapshot.toObject(Book::class.java)
        } catch (e: Exception) {
            null
        }
    }

    suspend fun addBook(formData: BookFormData, coverImageUri: Uri?): Result<String> {
        val userId = authRepository.currentUserId
            ?: return Result.failure(Exception("Not authenticated"))

        return try {
            val now = Timestamp.now()
            val authors = formData.authors.split(",", "&")
                .map { it.trim() }
                .filter { it.isNotBlank() }
                .ifEmpty { listOf("Unknown Author") }

            val book = Book(
                title = formData.title,
                authors = authors,
                coverImageUrl = formData.coverImageUrl,
                isbn10 = formData.isbn10.ifBlank { null },
                isbn13 = formData.isbn13.ifBlank { null },
                genre = formData.genre,
                publisher = formData.publisher.ifBlank { null },
                publicationYear = formData.publicationYear.toIntOrNull(),
                readStatus = formData.readStatus,
                rating = formData.rating,
                notes = formData.notes.ifBlank { null },
                edition = formData.edition.ifBlank { null },
                format = formData.format,
                condition = formData.condition,
                location = formData.location.ifBlank { null },
                ownershipStatus = formData.ownershipStatus,
                userId = userId,
                dateAdded = now,
                createdAt = now,
                updatedAt = now
            )

            val docRef = booksCollection.add(book).await()

            // Upload cover image if provided (optional, don't fail if upload fails)
            if (coverImageUri != null) {
                try {
                    val coverUrl = uploadCoverImage(docRef.id, coverImageUri)
                    booksCollection.document(docRef.id)
                        .update("coverImageUrl", coverUrl)
                        .await()
                } catch (e: Exception) {
                    // Cover upload failed, but book was added - continue without cover
                    e.printStackTrace()
                }
            }

            Result.success(docRef.id)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun updateBook(bookId: String, formData: BookFormData): Result<Unit> {
        return try {
            val authors = formData.authors.split(",", "&")
                .map { it.trim() }
                .filter { it.isNotBlank() }

            val updates = mapOf(
                "title" to formData.title,
                "authors" to authors,
                "isbn10" to formData.isbn10.ifBlank { null },
                "isbn13" to formData.isbn13.ifBlank { null },
                "genre" to formData.genre,
                "publisher" to formData.publisher.ifBlank { null },
                "publicationYear" to formData.publicationYear.toIntOrNull(),
                "readStatus" to formData.readStatus.name,
                "rating" to formData.rating,
                "notes" to formData.notes.ifBlank { null },
                "edition" to formData.edition.ifBlank { null },
                "format" to formData.format.name,
                "condition" to formData.condition?.name,
                "location" to formData.location.ifBlank { null },
                "ownershipStatus" to formData.ownershipStatus.name,
                "updatedAt" to Timestamp.now()
            )

            booksCollection.document(bookId).update(updates).await()
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun deleteBook(bookId: String): Result<Unit> {
        return try {
            booksCollection.document(bookId).delete().await()

            // Also delete cover image
            try {
                val userId = authRepository.currentUserId
                if (userId != null) {
                    storage.reference
                        .child("covers/$userId/$bookId.jpg")
                        .delete()
                        .await()
                }
            } catch (e: Exception) {
                // Ignore if image doesn't exist
            }

            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun checkDuplicate(
        isbn: String? = null,
        title: String? = null,
        authors: List<String>? = null
    ): Book? {
        val userId = authRepository.currentUserId ?: return null

        try {
            // Check by ISBN first
            if (!isbn.isNullOrBlank()) {
                val isbn13Query = booksCollection
                    .whereEqualTo("userId", userId)
                    .whereEqualTo("isbn13", isbn)
                    .limit(1)
                    .get()
                    .await()

                if (!isbn13Query.isEmpty) {
                    return isbn13Query.documents[0].toObject(Book::class.java)
                }

                val isbn10Query = booksCollection
                    .whereEqualTo("userId", userId)
                    .whereEqualTo("isbn10", isbn)
                    .limit(1)
                    .get()
                    .await()

                if (!isbn10Query.isEmpty) {
                    return isbn10Query.documents[0].toObject(Book::class.java)
                }
            }

            // Check by title (basic matching)
            if (!title.isNullOrBlank()) {
                val titleQuery = booksCollection
                    .whereEqualTo("userId", userId)
                    .limit(100)
                    .get()
                    .await()

                val titleLower = title.lowercase()
                val authorsLower = authors?.map { it.lowercase() } ?: emptyList()

                for (doc in titleQuery.documents) {
                    val book = doc.toObject(Book::class.java) ?: continue
                    val bookTitleLower = book.title.lowercase()

                    if (bookTitleLower == titleLower ||
                        bookTitleLower.contains(titleLower) ||
                        titleLower.contains(bookTitleLower)
                    ) {
                        val bookAuthorsLower = book.authors.map { it.lowercase() }
                        val hasMatchingAuthor = authorsLower.any { author ->
                            bookAuthorsLower.any { bookAuthor ->
                                bookAuthor.contains(author) || author.contains(bookAuthor)
                            }
                        }

                        if (hasMatchingAuthor || authorsLower.isEmpty()) {
                            return book
                        }
                    }
                }
            }
        } catch (e: Exception) {
            // Return null on error
        }

        return null
    }

    private suspend fun uploadCoverImage(bookId: String, uri: Uri): String {
        val userId = authRepository.currentUserId
            ?: throw Exception("Not authenticated")

        val ref = storage.reference.child("covers/$userId/$bookId.jpg")
        ref.putFile(uri).await()
        return ref.downloadUrl.await().toString()
    }

    suspend fun recognizeBookFromImage(imageUri: Uri): Result<BookRecognitionResult> {
        val userId = authRepository.currentUserId
            ?: return Result.failure(Exception("Not authenticated"))

        return try {
            // Upload image to temp location in Firebase Storage
            val tempId = UUID.randomUUID().toString()
            val ref = storage.reference.child("temp/$userId/$tempId.jpg")
            ref.putFile(imageUri).await()
            val imageUrl = ref.downloadUrl.await().toString()

            // Call the recognizeBook Cloud Function
            val data = hashMapOf("imageUrl" to imageUrl)
            val result = functions
                .getHttpsCallable("recognizeBook")
                .call(data)
                .await()

            @Suppress("UNCHECKED_CAST")
            val resultData = result.data as? Map<String, Any?>
                ?: return Result.failure(Exception("Invalid response from server"))

            // Parse the response
            val bookData = BookRecognitionResult(
                title = resultData["title"] as? String ?: "",
                authors = (resultData["authors"] as? List<*>)?.filterIsInstance<String>() ?: emptyList(),
                isbn10 = resultData["isbn10"] as? String,
                isbn13 = resultData["isbn13"] as? String,
                publisher = resultData["publisher"] as? String,
                publicationYear = (resultData["publicationYear"] as? Number)?.toInt(),
                genre = resultData["genre"] as? String ?: "Other",
                coverImageUrl = resultData["coverImageUrl"] as? String ?: imageUrl,
                confidence = (resultData["confidence"] as? Number)?.toDouble() ?: 0.0
            )

            // Clean up temp image (don't wait, don't fail if cleanup fails)
            try {
                ref.delete()
            } catch (_: Exception) {}

            Result.success(bookData)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
}
