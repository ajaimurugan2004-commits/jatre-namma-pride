package com.jatre.nammapride.data.repository

import android.net.Uri
import com.google.firebase.Timestamp
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import com.google.firebase.storage.FirebaseStorage
import com.google.firebase.firestore.FirebaseFirestoreSettings
import com.jatre.nammapride.data.model.Alert
import com.jatre.nammapride.data.model.Event
import com.jatre.nammapride.data.model.LostFoundItem
import com.jatre.nammapride.data.model.Story
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await
import java.util.UUID

class FestivalRepository(
    private val firestore: FirebaseFirestore = FirebaseFirestore.getInstance(),
    private val storage: FirebaseStorage = FirebaseStorage.getInstance()
) {
    init {
        val settings = FirebaseFirestoreSettings.Builder()
            .setPersistenceEnabled(true)
            .build()
        firestore.firestoreSettings = settings
    }

    suspend fun loadEvents(): List<Event> =
        firestore.collection("live_schedule")
            .limit(100)
            .get().await().documents.mapNotNull { doc ->
            doc.toObject(Event::class.java)?.copy(id = doc.id)
        }

    fun observeAlerts(): Flow<List<Alert>> = callbackFlow {
        val listener = firestore.collection("parking_safety")
            .orderBy("timestamp", Query.Direction.DESCENDING)
            .limit(30)
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    close(error)
                    return@addSnapshotListener
                }
                val alerts = snapshot?.documents?.mapNotNull { it.toObject(Alert::class.java)?.copy(id = it.id) } ?: emptyList()
                trySend(alerts)
            }
        awaitClose { listener.remove() }
    }

    suspend fun loadLiveEvents(): List<Event> =
        firestore.collection("live_schedule")
            .whereEqualTo("liveStatus", "live")
            .limit(20)
            .get()
            .await()
            .documents
            .mapNotNull { it.toObject(Event::class.java)?.copy(id = it.id) }

    suspend fun loadStories(): List<Story> =
        firestore.collection("cultural_stories")
            .limit(50)
            .get().await().documents.mapNotNull { doc ->
            doc.toObject(Story::class.java)?.copy(id = doc.id)
        }

    suspend fun loadLostFound(): List<LostFoundItem> =
        firestore.collection("lost_found")
            .orderBy("timestamp", Query.Direction.DESCENDING)
            .limit(50)
            .get()
            .await()
            .documents
            .mapNotNull { it.toObject(LostFoundItem::class.java)?.copy(id = it.id) }

    suspend fun loadAlerts(): List<Alert> =
        firestore.collection("parking_safety")
            .orderBy("timestamp", Query.Direction.DESCENDING)
            .limit(30)
            .get()
            .await()
            .documents
            .mapNotNull { it.toObject(Alert::class.java)?.copy(id = it.id) }

    suspend fun createLostFound(
        itemName: String,
        description: String,
        status: String,
        reportedBy: String,
        imageUri: Uri?
    ): String {
        require(itemName.isNotBlank()) { "Item name is required" }
        val imageUrl = imageUri?.let { uploadLostFoundImage(it) }.orEmpty()
        val ref = firestore.collection("lost_found").document()
        ref.set(
            LostFoundItem(
                id = ref.id,
                itemName = itemName.trim(),
                imageUrl = imageUrl,
                description = description.trim(),
                status = status,
                reportedBy = reportedBy,
                timestamp = Timestamp.now()
            )
        ).await()
        return ref.id
    }

    suspend fun markResolved(itemId: String) {
        firestore.collection("lost_found").document(itemId).update("status", "resolved").await()
    }

    private suspend fun uploadLostFoundImage(uri: Uri): String {
        val ref = storage.reference.child("lost_found/${UUID.randomUUID()}.jpg")
        ref.putFile(uri).await()
        return ref.downloadUrl.await().toString()
    }
}
