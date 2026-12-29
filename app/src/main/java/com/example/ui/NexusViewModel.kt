package com.example.ui

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.CommandChannel
import com.example.data.CommandLog
import com.example.data.CoreMode
import com.example.data.HudNotification
import com.example.data.HudStage
import com.example.data.ModuleCategory
import com.example.data.ModuleStatus
import com.example.data.NexusRepository
import com.example.data.NotificationSeverity
import com.example.data.NotificationSource
import com.example.data.SystemModule
import com.example.data.ThemeMode
import com.example.data.UiState
import com.example.data.UserProfile
import com.example.network.LiveSocketClient
import com.example.network.SocketFrame
import com.example.network.SocketSnapshot
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class NexusViewModel(
    private val repository: NexusRepository,
    private val currentUserId: String,
    private val displayName: String
) : ViewModel() {

    private val socketClient = LiveSocketClient()

    val socketSnapshot: StateFlow<SocketSnapshot> = socketClient.snapshot
    val socketFrames: StateFlow<List<SocketFrame>> = socketClient.recentFrames

    private val _toastMessage = MutableSharedFlow<String>(extraBufferCapacity = 16)
    val toastMessage: SharedFlow<String> = _toastMessage.asSharedFlow()

    private val _liveBanner = MutableStateFlow<HudNotification?>(null)
    val liveBanner: StateFlow<HudNotification?> = _liveBanner.asStateFlow()

    private val _bootSequenceTrigger = MutableStateFlow(0)
    val bootSequenceTrigger: StateFlow<Int> = _bootSequenceTrigger.asStateFlow()

    private val _isBootPlaying = MutableStateFlow(false)
    val isBootPlaying: StateFlow<Boolean> = _isBootPlaying.asStateFlow()

    private val _activeLocalStage = MutableStateFlow<HudStage?>(null)
    val activeLocalStage: StateFlow<HudStage?> = _activeLocalStage.asStateFlow()

    private var seenNotificationIds: Set<String>? = null

    val profileState: StateFlow<UiState<UserProfile?>> = repository.observeProfile(currentUserId)
        .map<UserProfile?, UiState<UserProfile?>> { UiState.Success(it) }
        .catch { error ->
            val fsError = unwrapFirestoreError(error)
            if (fsError == null && error is CancellationException) throw error
            Log.w(TAG, "Error observing profile", fsError ?: error)
            emit(UiState.Error((fsError ?: error).message ?: "Failed to load profile"))
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
            initialValue = UiState.Loading
        )

    val modulesState: StateFlow<UiState<List<SystemModule>>> = repository.observeModules(currentUserId)
        .map<List<SystemModule>, UiState<List<SystemModule>>> { UiState.Success(it) }
        .catch { error ->
            val fsError = unwrapFirestoreError(error)
            if (fsError == null && error is CancellationException) throw error
            Log.w(TAG, "Error observing modules", fsError ?: error)
            emit(UiState.Error((fsError ?: error).message ?: "Failed to observe modules"))
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
            initialValue = UiState.Loading
        )

    val notificationsState: StateFlow<UiState<List<HudNotification>>> =
        repository.observeNotifications(currentUserId)
            .map<List<HudNotification>, UiState<List<HudNotification>>> { list ->
                handleIncomingNotifications(list)
                UiState.Success(list)
            }
            .catch { error ->
                val fsError = unwrapFirestoreError(error)
                if (fsError == null && error is CancellationException) throw error
                Log.w(TAG, "Error observing notifications", fsError ?: error)
                emit(UiState.Error((fsError ?: error).message ?: "Failed to observe alerts"))
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
                initialValue = UiState.Loading
            )

    val commandsState: StateFlow<UiState<List<CommandLog>>> =
        repository.observeCommands(currentUserId)
            .map<List<CommandLog>, UiState<List<CommandLog>>> { UiState.Success(it) }
            .catch { error ->
                val fsError = unwrapFirestoreError(error)
                if (fsError == null && error is CancellationException) throw error
                Log.w(TAG, "Error observing commands", fsError ?: error)
                emit(UiState.Error((fsError ?: error).message ?: "Failed to observe logs"))
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
                initialValue = UiState.Loading
            )

    init {
        viewModelScope.launch {
            repository.ensureUserProfile(displayName).onFailure {
                _toastMessage.tryEmit(it.message ?: "Unable to initialize profile")
            }
        }
        viewModelScope.launch {
            socketClient.frames.collect { frame ->
                if (frame.direction == SocketFrame.Direction.IN) {
                    repository.addNotification(
                        title = "WebSocket Frame Received",
                        message = frame.payload.take(200),
                        severity = NotificationSeverity.INFO,
                        source = NotificationSource.WEBSOCKET
                    )
                    repository.logCommand(
                        action = "WS_FRAME_IN",
                        target = "RELAY",
                        result = frame.payload.take(100),
                        channel = CommandChannel.WEBSOCKET
                    )
                }
            }
        }
    }

    private fun handleIncomingNotifications(list: List<HudNotification>) {
        val currentIds = list.map { it.id }.toSet()
        val previous = seenNotificationIds
        if (previous == null) {
            seenNotificationIds = currentIds
            return
        }
        val newest = list.firstOrNull { it.id !in previous && !it.read }
        seenNotificationIds = currentIds
        val bannersEnabled = (profileState.value as? UiState.Success)?.data?.notificationsEnabled ?: true
        if (newest != null && bannersEnabled) {
            _liveBanner.value = newest
        }
    }

    fun dismissBanner() {
        _liveBanner.value = null
    }

    fun triggerBootSequence() {
        _isBootPlaying.value = true
        _activeLocalStage.value = HudStage.BOOT
        _bootSequenceTrigger.value += 1
        viewModelScope.launch {
            repository.logCommand("BOOT_SEQUENCE", "HUD_CORE", "Sequence initiated", CommandChannel.HUD)
        }
    }

    fun onBootSequenceComplete() {
        _isBootPlaying.value = false
        _activeLocalStage.value = HudStage.VORTEX
        viewModelScope.launch {
            repository.updateProfilePreferences(hudStage = HudStage.VORTEX)
            repository.addNotification(
                title = "Systems Fully Operational",
                message = "Holographic core boot sequence completed.",
                severity = NotificationSeverity.SUCCESS,
                source = NotificationSource.CORE
            )
            repository.logCommand("BOOT_COMPLETE", "HUD_CORE", "Operational vortex engaged", CommandChannel.HUD)
        }
    }

    fun selectHudStage(stage: HudStage) {
        _isBootPlaying.value = (stage == HudStage.BOOT)
        _activeLocalStage.value = stage
        viewModelScope.launch {
            repository.updateProfilePreferences(hudStage = stage)
                .onFailure { _toastMessage.tryEmit(it.message ?: "Failed to update stage") }
            repository.logCommand("SET_STAGE", "HUD_CORE", stage.label, CommandChannel.HUD)
        }
    }

    fun setThemeMode(mode: ThemeMode) {
        viewModelScope.launch {
            repository.updateProfilePreferences(themeMode = mode)
                .onSuccess { _toastMessage.tryEmit("Theme set to ${mode.label}") }
                .onFailure { _toastMessage.tryEmit(it.message ?: "Failed to save theme") }
        }
    }

    fun setCoreMode(mode: CoreMode) {
        viewModelScope.launch {
            repository.updateProfilePreferences(coreMode = mode)
                .onSuccess { _toastMessage.tryEmit("Core palette: ${mode.label}") }
                .onFailure { _toastMessage.tryEmit(it.message ?: "Failed to switch core mode") }
            repository.logCommand("SET_CORE_PALETTE", "HUD_CORE", mode.label, CommandChannel.HUD)
        }
    }

    fun setNotificationsEnabled(enabled: Boolean) {
        viewModelScope.launch {
            repository.updateProfilePreferences(notificationsEnabled = enabled)
                .onFailure { _toastMessage.tryEmit(it.message ?: "Failed to save preference") }
        }
    }

    fun updateDisplayName(name: String) {
        if (name.isBlank()) {
            _toastMessage.tryEmit("Display name cannot be blank")
            return
        }
        viewModelScope.launch {
            repository.updateProfilePreferences(displayName = name)
                .onSuccess { _toastMessage.tryEmit("Operator name updated") }
                .onFailure { _toastMessage.tryEmit(it.message ?: "Failed to update name") }
        }
    }

    fun saveModule(
        existingId: String?,
        name: String,
        category: ModuleCategory,
        status: ModuleStatus,
        loadPercent: Int,
        latencyMs: Int,
        enabled: Boolean,
        notes: String
    ) {
        viewModelScope.launch {
            repository.saveModule(
                existingId = existingId,
                name = name,
                category = category,
                status = status,
                loadPercent = loadPercent,
                latencyMs = latencyMs,
                enabled = enabled,
                notes = notes
            ).onSuccess {
                _toastMessage.tryEmit(if (existingId == null) "Module deployed" else "Module updated")
                repository.logCommand(
                    action = if (existingId == null) "DEPLOY_MODULE" else "UPDATE_MODULE",
                    target = name.take(40),
                    result = "${status.label} • ${loadPercent}% load",
                    channel = CommandChannel.FIRESTORE
                )
            }.onFailure {
                _toastMessage.tryEmit(it.message ?: "Could not save module")
            }
        }
    }

    fun toggleModuleEnabled(module: SystemModule, enabled: Boolean) {
        viewModelScope.launch {
            repository.toggleModuleEnabled(module, enabled)
                .onSuccess {
                    repository.logCommand(
                        action = if (enabled) "ENABLE_MODULE" else "STANDBY_MODULE",
                        target = module.name.take(40),
                        result = if (enabled) "Online" else "Standby",
                        channel = CommandChannel.FIRESTORE
                    )
                }
                .onFailure { _toastMessage.tryEmit(it.message ?: "Toggle failed") }
        }
    }

    fun deleteModule(module: SystemModule) {
        viewModelScope.launch {
            repository.deleteModule(module.id)
                .onSuccess {
                    _toastMessage.tryEmit("Removed ${module.name}")
                    repository.logCommand("DELETE_MODULE", module.name.take(40), "Removed", CommandChannel.FIRESTORE)
                }
                .onFailure { _toastMessage.tryEmit(it.message ?: "Delete failed") }
        }
    }

    fun initializeCoreSubsystems() {
        viewModelScope.launch {
            repository.initializeCoreSubsystems()
                .onSuccess { _toastMessage.tryEmit("Core subsystems initialized") }
                .onFailure { _toastMessage.tryEmit(it.message ?: "Initialization failed") }
        }
    }

    fun broadcastNotification(
        title: String,
        message: String,
        severity: NotificationSeverity,
        source: NotificationSource
    ) {
        viewModelScope.launch {
            repository.addNotification(title, message, severity, source)
                .onSuccess {
                    _toastMessage.tryEmit("Real-time alert broadcast")
                    repository.logCommand("BROADCAST_ALERT", source.label, title.take(60), CommandChannel.FIRESTORE)
                }
                .onFailure { _toastMessage.tryEmit(it.message ?: "Alert dispatch failed") }
        }
    }

    fun markNotificationRead(id: String, read: Boolean) {
        viewModelScope.launch {
            repository.setNotificationRead(id, read)
                .onFailure { _toastMessage.tryEmit(it.message ?: "Update failed") }
        }
    }

    fun markAllRead(notifications: List<HudNotification>) {
        val unreadIds = notifications.filter { !it.read && it.id.isNotBlank() }.map { it.id }
        if (unreadIds.isEmpty()) return
        viewModelScope.launch {
            repository.markAllNotificationsRead(unreadIds)
                .onSuccess { _toastMessage.tryEmit("All alerts marked read") }
                .onFailure { _toastMessage.tryEmit(it.message ?: "Failed to update alerts") }
        }
    }

    fun deleteNotification(id: String) {
        viewModelScope.launch {
            repository.deleteNotification(id)
                .onFailure { _toastMessage.tryEmit(it.message ?: "Delete failed") }
        }
    }

    fun connectWebSocket(endpoint: String) {
        val clean = endpoint.trim()
        val res = socketClient.connect(clean)
        viewModelScope.launch {
            repository.updateProfilePreferences(wsEndpoint = clean)
            if (res.isSuccess) {
                repository.logCommand("WS_CONNECT", "RELAY", clean.take(100), CommandChannel.WEBSOCKET)
            } else {
                _toastMessage.tryEmit(res.exceptionOrNull()?.message ?: "Invalid WebSocket URL")
            }
        }
    }

    fun disconnectWebSocket() {
        socketClient.disconnect()
        viewModelScope.launch {
            repository.logCommand("WS_DISCONNECT", "RELAY", "Closed by operator", CommandChannel.WEBSOCKET)
        }
    }

    fun sendWebSocketMessage(payload: String) {
        val sent = socketClient.send(payload)
        if (sent) {
            viewModelScope.launch {
                repository.logCommand("WS_FRAME_OUT", "RELAY", payload.take(100), CommandChannel.WEBSOCKET)
            }
        } else {
            _toastMessage.tryEmit("Connect to a WebSocket relay before sending frames")
        }
    }

    fun pingWebSocket() {
        if (!socketClient.sendPing()) {
            _toastMessage.tryEmit("WebSocket is not connected")
        }
    }

    fun releaseSocket() {
        socketClient.disconnect(quiet = true)
    }

    override fun onCleared() {
        super.onCleared()
        socketClient.release()
    }

    private fun unwrapFirestoreError(error: Throwable): FirebaseFirestoreException? =
        generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()

    private companion object {
        const val TAG = "NexusVM"
        const val STOP_TIMEOUT_MS = 5000L
    }
}
