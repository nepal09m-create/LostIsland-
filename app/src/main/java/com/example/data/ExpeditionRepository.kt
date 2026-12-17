package com.example.data

import android.content.Context
import com.example.R
import com.example.model.ExpeditionLobby
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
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
import kotlin.random.Random

class ExpeditionRepository(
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
            ?: throw IllegalStateException("User must be signed in before accessing expeditions.")
    }

    fun observeOpenExpeditions(): Flow<List<ExpeditionLobby>> = flow {
        val uid = auth.currentUser?.uid
        if (uid.isNullOrBlank()) {
            emit(emptyList())
            return@flow
        }
        val path = "expeditions"
        emitAll(
            db.collection(path)
                .whereEqualTo("status", "waiting")
                .snapshots()
                .map { snap ->
                    snap.toObjects(ExpeditionLobby::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.updatedAt ?: it.createdAt }
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val toLog = firestoreError ?: (error as? Exception)
                    if (toLog != null && auth.currentUser != null) {
                        handleFirestoreError(toLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    fun observeMyExpeditions(userId: String): Flow<List<ExpeditionLobby>> = flow {
        val uid = auth.currentUser?.uid
        if (uid.isNullOrBlank() || uid != userId) {
            emit(emptyList())
            return@flow
        }
        val path = "expeditions"
        emitAll(
            db.collection(path)
                .whereArrayContains("memberUids", uid)
                .snapshots()
                .map { snap ->
                    snap.toObjects(ExpeditionLobby::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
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

    suspend fun createLobby(
        hostName: String,
        islandId: String,
        missionTitle: String
    ): Result<String> {
        var docPath = "expeditions"
        return try {
            val uid = requireUserId()
            val cleanName = hostName.trim().take(50).ifBlank { "Commander" }
            val cleanMission = missionTitle.trim().take(80).ifBlank { "Island Expedition" }
            val code = "ISLE-${Random.nextInt(100, 999)}"
            val docRef = db.collection("expeditions").document()
            docPath = docRef.path
            val payload = mapOf(
                "hostUid" to uid,
                "hostName" to cleanName,
                "roomCode" to code,
                "islandId" to islandId.take(40),
                "missionTitle" to cleanMission,
                "status" to "waiting",
                "memberUids" to listOf(uid),
                "memberNames" to mapOf(uid to cleanName),
                "readyUids" to listOf(uid),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            docRef.set(payload).await()
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun joinLobbyById(lobby: ExpeditionLobby, playerName: String): Result<Unit> {
        val docPath = "expeditions/${lobby.id}"
        return try {
            val uid = requireUserId()
            require(lobby.id.isNotBlank()) { "Lobby ID required" }
            if (uid in lobby.memberUids) return Result.success(Unit)
            require(lobby.memberUids.size < 4) { "Squad lobby is full (max 4 players)." }
            val cleanName = playerName.trim().take(50).ifBlank { "Survivor" }
            val newMembers = (lobby.memberUids + uid).distinct().take(4)
            val newNames = lobby.memberNames.toMutableMap().apply { put(uid, cleanName) }
            db.collection("expeditions").document(lobby.id).update(
                mapOf(
                    "memberUids" to newMembers,
                    "memberNames" to newNames,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun toggleReady(lobby: ExpeditionLobby): Result<Unit> {
        val docPath = "expeditions/${lobby.id}"
        return try {
            val uid = requireUserId()
            require(uid in lobby.memberUids) { "Must be a squad member to toggle ready." }
            val updatedReady = if (uid in lobby.readyUids) {
                lobby.readyUids.filter { it != uid }
            } else {
                (lobby.readyUids + uid).distinct().take(4)
            }
            db.collection("expeditions").document(lobby.id).update(
                mapOf(
                    "readyUids" to updatedReady,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun updateLobbyStatus(lobby: ExpeditionLobby, newStatus: String): Result<Unit> {
        val docPath = "expeditions/${lobby.id}"
        return try {
            val uid = requireUserId()
            check(lobby.hostUid == uid) { "Only the expedition host can change mission status." }
            require(newStatus in listOf("waiting", "active", "completed")) { "Invalid status" }
            db.collection("expeditions").document(lobby.id).update(
                mapOf(
                    "status" to newStatus,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteLobby(lobbyId: String): Result<Unit> {
        val docPath = "expeditions/$lobbyId"
        return try {
            requireUserId()
            require(lobbyId.matches(Regex("^[a-zA-Z0-9_\\-]{1,128}$"))) { "Invalid lobby ID" }
            db.collection("expeditions").document(lobbyId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }
}
