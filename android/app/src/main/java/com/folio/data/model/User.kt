package com.folio.data.model

import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.ServerTimestamp

data class UserSettings(
    val syncFrequencyHours: Int = 24,
    val lastSyncedAt: Timestamp? = null,
    val publicShareEnabled: Boolean = false,
    val publicShareId: String? = null
)

data class User(
    @DocumentId
    val id: String = "",
    val email: String = "",
    val displayName: String = "",
    val photoUrl: String? = null,
    val settings: UserSettings = UserSettings(),
    @ServerTimestamp
    val createdAt: Timestamp? = null
)
