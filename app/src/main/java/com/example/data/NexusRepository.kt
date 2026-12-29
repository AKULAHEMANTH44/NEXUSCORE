package com.example.data

import com.google.firebase.Firebase
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

class NexusRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    private fun requireUserId(): String {
        return auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")
    }

    private fun userDoc(uid: String) = db.collection("users").document(uid)
    private fun modulesCol(uid: String) = userDoc(uid).collection("modules")
    private fun notificationsCol(uid: String) = userDoc(uid).collection("notifications")
    private fun commandsCol(uid: String) = userDoc(uid).collection("commands")

    fun observeProfile(userId: String): Flow<UserProfile?> = flow {
        val path = "users/$userId"
        emitAll(
            userDoc(userId)
                .snapshots()
                .map { snapshot ->
                    if (snapshot.exists()) {
                        snapshot.toObject(
                            UserProfile::class.java,
                            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                        )
                    } else null
                }
                .catch { error ->
                    val fsError = findFirestoreError(error)
                    if (fsError == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == userId) {
                        handleFirestoreError(fsError ?: error, OperationType.GET, path)
                    }
                    throw error
                }
        )
    }

    fun observeModules(userId: String): Flow<List<SystemModule>> = flow {
        val path = "users/$userId/modules"
        emitAll(
            modulesCol(userId)
                .orderBy("createdAt", Query.Direction.ASCENDING)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        SystemModule::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    val fsError = findFirestoreError(error)
                    if (fsError == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == userId) {
                        handleFirestoreError(fsError ?: error, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    fun observeNotifications(userId: String): Flow<List<HudNotification>> = flow {
        val path = "users/$userId/notifications"
        emitAll(
            notificationsCol(userId)
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .limit(60)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        HudNotification::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    val fsError = findFirestoreError(error)
                    if (fsError == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == userId) {
                        handleFirestoreError(fsError ?: error, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    fun observeCommands(userId: String): Flow<List<CommandLog>> = flow {
        val path = "users/$userId/commands"
        emitAll(
            commandsCol(userId)
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .limit(50)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        CommandLog::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    val fsError = findFirestoreError(error)
                    if (fsError == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == userId) {
                        handleFirestoreError(fsError ?: error, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    suspend fun ensureUserProfile(displayName: String): Result<Unit> {
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}"
        return try {
            val uid = requireUserId()
            path = "users/$uid"
            val docRef = userDoc(uid)
            val existing = docRef.get().await()
            if (!existing.exists()) {
                val safeName = displayName.trim().ifEmpty { "Operator" }.take(60)
                val payload = mapOf(
                    "userId" to uid,
                    "displayName" to safeName,
                    "themeMode" to ThemeMode.DARK.name,
                    "coreMode" to CoreMode.CYAN.name,
                    "hudStage" to HudStage.PANORAMA.name,
                    "notificationsEnabled" to true,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                docRef.set(payload).await()
                addNotificationInternal(
                    uid = uid,
                    title = "NexusCore Online",
                    message = "Authenticated session established. Real-time cloud sync active.",
                    severity = NotificationSeverity.SUCCESS,
                    source = NotificationSource.AUTH
                )
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun updateProfilePreferences(
        themeMode: ThemeMode? = null,
        coreMode: CoreMode? = null,
        hudStage: HudStage? = null,
        wsEndpoint: String? = null,
        notificationsEnabled: Boolean? = null,
        displayName: String? = null
    ): Result<Unit> {
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}"
        return try {
            val uid = requireUserId()
            path = "users/$uid"
            val updates = mutableMapOf<String, Any>("updatedAt" to FieldValue.serverTimestamp())
            themeMode?.let { updates["themeMode"] = it.name }
            coreMode?.let { updates["coreMode"] = it.name }
            hudStage?.let { updates["hudStage"] = it.name }
            wsEndpoint?.let { updates["wsEndpoint"] = it.trim().take(240) }
            notificationsEnabled?.let { updates["notificationsEnabled"] = it }
            displayName?.let {
                val cleaned = it.trim().take(60)
                require(cleaned.isNotEmpty()) { "Display name cannot be blank" }
                updates["displayName"] = cleaned
            }
            userDoc(uid).update(updates).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun saveModule(
        existingId: String?,
        name: String,
        category: ModuleCategory,
        status: ModuleStatus,
        loadPercent: Int,
        latencyMs: Int,
        enabled: Boolean,
        notes: String
    ): Result<Unit> {
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}/modules"
        return try {
            val uid = requireUserId()
            val cleanName = name.trim().take(48)
            require(cleanName.isNotEmpty()) { "Module name is required." }
            val cleanLoad = loadPercent.coerceIn(0, 100)
            val cleanLatency = latencyMs.coerceIn(0, 9999)
            val cleanNotes = notes.trim().take(200)

            if (existingId.isNullOrBlank()) {
                val docRef = modulesCol(uid).document()
                path = docRef.path
                val payload = mutableMapOf<String, Any>(
                    "userId" to uid,
                    "name" to cleanName,
                    "category" to category.name,
                    "status" to status.name,
                    "loadPercent" to cleanLoad,
                    "latencyMs" to cleanLatency,
                    "enabled" to enabled,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                if (cleanNotes.isNotEmpty()) {
                    payload["notes"] = cleanNotes
                }
                docRef.set(payload).await()
            } else {
                val docRef = modulesCol(uid).document(existingId)
                path = docRef.path
                val updates = mutableMapOf<String, Any>(
                    "name" to cleanName,
                    "category" to category.name,
                    "status" to status.name,
                    "loadPercent" to cleanLoad,
                    "latencyMs" to cleanLatency,
                    "enabled" to enabled,
                    "notes" to cleanNotes,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                docRef.update(updates).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun toggleModuleEnabled(module: SystemModule, enabled: Boolean): Result<Unit> {
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}/modules/${module.id}"
        return try {
            val uid = requireUserId()
            require(module.id.isNotBlank()) { "Module ID missing" }
            val docRef = modulesCol(uid).document(module.id)
            path = docRef.path
            val nextStatus = if (enabled) ModuleStatus.OPERATIONAL.name else ModuleStatus.STANDBY.name
            docRef.update(
                mapOf(
                    "enabled" to enabled,
                    "status" to nextStatus,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteModule(moduleId: String): Result<Unit> {
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}/modules/$moduleId"
        return try {
            val uid = requireUserId()
            require(moduleId.isNotBlank()) { "Module ID missing" }
            val docRef = modulesCol(uid).document(moduleId)
            path = docRef.path
            docRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun initializeCoreSubsystems(): Result<Unit> {
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}/modules"
        return try {
            val uid = requireUserId()
            val batch = db.batch()
            val defaults = listOf(
                Triple("Core Reactor HUD", ModuleCategory.CORE, Triple(ModuleStatus.OPERATIONAL, 42, 8)),
                Triple("Cloud Auth Gateway", ModuleCategory.SECURITY, Triple(ModuleStatus.OPERATIONAL, 18, 14)),
                Triple("Firestore Live Bus", ModuleCategory.DATABASE, Triple(ModuleStatus.SYNCING, 34, 21)),
                Triple("WebSocket Relay", ModuleCategory.STREAM, Triple(ModuleStatus.STANDBY, 0, 0)),
                Triple("Edge Telemetry Mesh", ModuleCategory.NETWORK, Triple(ModuleStatus.OPERATIONAL, 56, 17))
            )
            defaults.forEach { (name, category, metrics) ->
                val docRef = modulesCol(uid).document()
                batch.set(
                    docRef,
                    mapOf(
                        "userId" to uid,
                        "name" to name,
                        "category" to category.name,
                        "status" to metrics.first.name,
                        "loadPercent" to metrics.second,
                        "latencyMs" to metrics.third,
                        "enabled" to (metrics.first != ModuleStatus.STANDBY),
                        "notes" to "Initialized core subsystem",
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }
            path = "users/$uid/modules (batch)"
            batch.commit().await()
            addNotificationInternal(
                uid = uid,
                title = "Subsystems Initialized",
                message = "5 core telemetry modules are now synchronized with Cloud Firestore.",
                severity = NotificationSeverity.SUCCESS,
                source = NotificationSource.CORE
            )
            logCommandInternal(uid, "INIT_SUBSYSTEMS", "MODULES", "5 subsystems deployed", CommandChannel.FIRESTORE)
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun addNotification(
        title: String,
        message: String,
        severity: NotificationSeverity,
        source: NotificationSource
    ): Result<Unit> {
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}/notifications"
        return try {
            val uid = requireUserId()
            path = "users/$uid/notifications"
            addNotificationInternal(uid, title, message, severity, source)
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    private suspend fun addNotificationInternal(
        uid: String,
        title: String,
        message: String,
        severity: NotificationSeverity,
        source: NotificationSource
    ) {
        val cleanTitle = title.trim().take(60)
        val cleanMessage = message.trim().take(240)
        require(cleanTitle.isNotEmpty()) { "Notification title is required" }
        require(cleanMessage.isNotEmpty()) { "Notification message is required" }
        notificationsCol(uid).document().set(
            mapOf(
                "userId" to uid,
                "title" to cleanTitle,
                "message" to cleanMessage,
                "severity" to severity.name,
                "source" to source.name,
                "read" to false,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
        ).await()
    }

    suspend fun setNotificationRead(notificationId: String, read: Boolean): Result<Unit> {
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}/notifications/$notificationId"
        return try {
            val uid = requireUserId()
            require(notificationId.isNotBlank()) { "Notification ID missing" }
            val docRef = notificationsCol(uid).document(notificationId)
            path = docRef.path
            docRef.update(
                mapOf(
                    "read" to read,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun markAllNotificationsRead(unreadIds: List<String>): Result<Unit> {
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}/notifications"
        return try {
            val uid = requireUserId()
            if (unreadIds.isEmpty()) return Result.success(Unit)
            val batch = db.batch()
            unreadIds.take(400).forEach { id ->
                batch.update(
                    notificationsCol(uid).document(id),
                    mapOf(
                        "read" to true,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }
            path = "users/$uid/notifications (batch)"
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteNotification(notificationId: String): Result<Unit> {
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}/notifications/$notificationId"
        return try {
            val uid = requireUserId()
            val docRef = notificationsCol(uid).document(notificationId)
            path = docRef.path
            docRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun logCommand(
        action: String,
        target: String,
        result: String,
        channel: CommandChannel
    ): Result<Unit> {
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}/commands"
        return try {
            val uid = requireUserId()
            path = "users/$uid/commands"
            logCommandInternal(uid, action, target, result, channel)
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    private suspend fun logCommandInternal(
        uid: String,
        action: String,
        target: String,
        result: String,
        channel: CommandChannel
    ) {
        commandsCol(uid).document().set(
            mapOf(
                "userId" to uid,
                "action" to action.trim().ifEmpty { "EVENT" }.take(64),
                "target" to target.trim().ifEmpty { "CORE" }.take(48),
                "result" to result.trim().ifEmpty { "OK" }.take(120),
                "channel" to channel.name,
                "createdAt" to FieldValue.serverTimestamp()
            )
        ).await()
    }

    private fun findFirestoreError(error: Throwable): FirebaseFirestoreException? =
        generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
}

fun Timestamp?.toEpochMillisSafe(): Long = this?.toDate()?.time ?: 0L
