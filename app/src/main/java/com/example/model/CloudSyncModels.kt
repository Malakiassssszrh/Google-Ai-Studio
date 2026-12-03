package com.example.model

import androidx.annotation.Keep
import androidx.compose.runtime.Immutable
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

@Keep
@IgnoreExtraProperties
data class NoticeDto(
    @DocumentId val id: String = "",
    val titulo: String = "",
    val texto: String = "",
    val tipo: String = "Aviso",
    val destino: String = "todos",
    val autor: String = "",
    val autorUid: String = "",
    val recipientUid: String? = null,
    val data: String = "",
    val imageUrl: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class StudentSyncDto(
    @DocumentId val id: String = "",
    val uid: String = "",
    val studentName: String = "",
    val portalRole: String = "student",
    val completedUnitKeys: List<String> = emptyList(),
    val taskAnswers: Map<String, String> = emptyMap(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Immutable
data class CloudStudentRecord(
    val uid: String,
    val studentName: String,
    val completedUnitKeys: Set<String>,
    val taskAnswers: Map<String, String>,
    val updatedAtMillis: Long
)

@Immutable
data class CloudSyncUiState(
    val isSyncActive: Boolean = false,
    val cloudNotices: List<NoticeItem> = emptyList(),
    val isLoadingNotices: Boolean = false,
    val noticesError: String? = null,
    val ownCloudSync: StudentSyncDto? = null,
    val classCloudRecords: Map<String, CloudStudentRecord> = emptyMap(),
    val isSyncingClassOverview: Boolean = false,
    val lastSyncedAtLabel: String? = null
)
