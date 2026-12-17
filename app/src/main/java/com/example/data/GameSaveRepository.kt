package com.example.data

import android.content.Context
import com.example.R
import com.example.model.GameState
import com.example.model.SaveSlot
import com.example.model.toFirestoreWriteMap
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

class GameSaveRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUserId(): String {
        return auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in before accessing cloud saves.")
    }

    fun observeSaveSlots(userId: String): Flow<List<SaveSlot>> = flow {
        val uid = auth.currentUser?.uid
        if (uid.isNullOrBlank() || uid != userId) {
            emit(emptyList())
            return@flow
        }
        val path = "users/$uid/saves"
        emitAll(
            db.collection("users").document(uid).collection("saves")
                .snapshots()
                .map { snap ->
                    snap.toObjects(SaveSlot::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.updatedAt ?: it.createdAt }
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val toLog = firestoreError ?: (error as? Exception)
                    if (toLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(toLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    suspend fun saveGame(userId: String, slotId: String, state: GameState): Result<Unit> {
        val sanitizedSlotId = slotId.replace(Regex("[^a-zA-Z0-9_\\-]"), "_").take(64).ifBlank { "slot_main" }
        var docPath = "users/$userId/saves/$sanitizedSlotId"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Signed-in user changed; refusing cross-user save." }
            val docRef = db.collection("users").document(uid).collection("saves").document(sanitizedSlotId)
            docPath = docRef.path
            val existing = docRef.get().await()
            if (existing.exists()) {
                val updatePayload = state.toFirestoreWriteMap(uid, includeCreatedAt = false)
                docRef.update(updatePayload).await()
            } else {
                val createPayload = state.toFirestoreWriteMap(uid, includeCreatedAt = true)
                docRef.set(createPayload).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteSaveSlot(userId: String, slotId: String): Result<Unit> {
        var docPath = "users/$userId/saves/$slotId"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Signed-in user changed; refusing cross-user delete." }
            require(slotId.matches(Regex("^[a-zA-Z0-9_\\-]{1,128}$"))) { "Invalid save slot ID" }
            val docRef = db.collection("users").document(uid).collection("saves").document(slotId)
            docPath = docRef.path
            docRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }
}
