package com.folio.data.model

import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.ServerTimestamp

enum class ReadStatus {
    unread, reading, read
}

enum class BookFormat {
    hardcover, paperback, ebook, audiobook
}

enum class BookCondition {
    new, like_new, good, fair, poor
}

enum class OwnershipStatus {
    owned, wishlist
}

data class LendingInfo(
    val borrowerName: String = "",
    val dateLent: Timestamp? = null,
    val expectedReturnDate: Timestamp? = null
)

data class Book(
    @DocumentId
    val id: String = "",

    // Essential Fields
    val title: String = "",
    val authors: List<String> = emptyList(),
    val coverImageUrl: String = "",
    val isbn10: String? = null,
    val isbn13: String? = null,
    val genre: String = "Other",
    val publisher: String? = null,
    val publicationYear: Int? = null,

    // Personal Tracking
    val readStatus: ReadStatus = ReadStatus.unread,
    val rating: Int? = null,
    val notes: String? = null,
    val dateAdded: Timestamp? = null,
    val dateRead: Timestamp? = null,

    // Physical Details
    val edition: String? = null,
    val format: BookFormat = BookFormat.paperback,
    val condition: BookCondition? = null,
    val location: String? = null,

    // Ownership
    val ownershipStatus: OwnershipStatus = OwnershipStatus.owned,

    // Lending
    val lendingInfo: LendingInfo? = null,

    // Metadata
    val userId: String = "",
    @ServerTimestamp
    val createdAt: Timestamp? = null,
    @ServerTimestamp
    val updatedAt: Timestamp? = null
) {
    companion object {
        val GENRES = listOf(
            "Fiction",
            "Non-Fiction",
            "Science Fiction",
            "Fantasy",
            "Mystery/Thriller",
            "Romance",
            "Biography/Memoir",
            "History",
            "Science",
            "Technology",
            "Self-Help",
            "Business",
            "Philosophy",
            "Religion",
            "Art",
            "Cooking",
            "Travel",
            "Children's",
            "Young Adult",
            "Poetry",
            "Other"
        )
    }
}

// Form data for creating/editing books
data class BookFormData(
    val title: String = "",
    val authors: String = "",
    val coverImageUrl: String = "",
    val isbn10: String = "",
    val isbn13: String = "",
    val genre: String = "Fiction",
    val publisher: String = "",
    val publicationYear: String = "",
    val readStatus: ReadStatus = ReadStatus.unread,
    val rating: Int? = null,
    val notes: String = "",
    val edition: String = "",
    val format: BookFormat = BookFormat.paperback,
    val condition: BookCondition? = null,
    val location: String = "",
    val ownershipStatus: OwnershipStatus = OwnershipStatus.owned
)

// Result from book recognition Cloud Function
data class BookRecognitionResult(
    val title: String = "",
    val authors: List<String> = emptyList(),
    val isbn10: String? = null,
    val isbn13: String? = null,
    val publisher: String? = null,
    val publicationYear: Int? = null,
    val genre: String = "Other",
    val coverImageUrl: String? = null,
    val confidence: Double = 0.0
) {
    fun toFormData(): BookFormData = BookFormData(
        title = title,
        authors = authors.joinToString(", "),
        coverImageUrl = coverImageUrl ?: "",
        isbn10 = isbn10 ?: "",
        isbn13 = isbn13 ?: "",
        genre = if (genre in Book.GENRES) genre else "Other",
        publisher = publisher ?: "",
        publicationYear = publicationYear?.toString() ?: ""
    )
}
