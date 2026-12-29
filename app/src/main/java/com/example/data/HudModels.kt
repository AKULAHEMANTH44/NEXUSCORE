package com.example.data

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

enum class ThemeMode(val label: String) {
    DARK("Dark"),
    LIGHT("Light"),
    SYSTEM("System");

    companion object {
        fun fromRaw(raw: String?): ThemeMode =
            entries.firstOrNull { it.name == raw } ?: DARK
    }
}

enum class CoreMode(val label: String) {
    CYAN("Cyan Core"),
    GOLD("Gold Vortex");

    companion object {
        fun fromRaw(raw: String?): CoreMode =
            entries.firstOrNull { it.name == raw } ?: CYAN
    }
}

enum class HudStage(val label: String, val caption: String) {
    BOOT("BOOT", "Running full system initialization"),
    RETICLE("RETICLE", "Biometric targeting lock engaged"),
    GLOBE("GLOBE", "Global holographic mesh active"),
    HELIX("HELIX", "Deep neural conduit synchronized"),
    PANORAMA("PANORAMA", "Panoramic command deck online"),
    ECLIPSE("ECLIPSE", "Orbital eclipse telemetry active"),
    VORTEX("VORTEX", "Core systems fully operational");

    companion object {
        val selectableStages: List<HudStage> = listOf(RETICLE, GLOBE, HELIX, PANORAMA, ECLIPSE, VORTEX)
        fun fromRaw(raw: String?): HudStage =
            entries.firstOrNull { it.name == raw } ?: PANORAMA
    }
}

enum class ModuleCategory(val label: String) {
    CORE("Core"),
    NETWORK("Network"),
    DATABASE("Database"),
    SECURITY("Security"),
    STREAM("Stream");

    companion object {
        fun fromRaw(raw: String?): ModuleCategory =
            entries.firstOrNull { it.name == raw } ?: CORE
    }
}

enum class ModuleStatus(val label: String) {
    OPERATIONAL("Operational"),
    SYNCING("Syncing"),
    STANDBY("Standby"),
    ALERT("Alert");

    companion object {
        fun fromRaw(raw: String?): ModuleStatus =
            entries.firstOrNull { it.name == raw } ?: OPERATIONAL
    }
}

enum class NotificationSeverity(val label: String) {
    INFO("Info"),
    SUCCESS("Success"),
    WARNING("Warning"),
    CRITICAL("Critical");

    companion object {
        fun fromRaw(raw: String?): NotificationSeverity =
            entries.firstOrNull { it.name == raw } ?: INFO
    }
}

enum class NotificationSource(val label: String) {
    CORE("Core"),
    AUTH("Auth"),
    DATABASE("Database"),
    WEBSOCKET("WebSocket"),
    SYSTEM("System");

    companion object {
        fun fromRaw(raw: String?): NotificationSource =
            entries.firstOrNull { it.name == raw } ?: SYSTEM
    }
}

enum class CommandChannel(val label: String) {
    FIRESTORE("Firestore"),
    WEBSOCKET("WebSocket"),
    HUD("HUD");

    companion object {
        fun fromRaw(raw: String?): CommandChannel =
            entries.firstOrNull { it.name == raw } ?: HUD
    }
}

@Keep
@IgnoreExtraProperties
data class UserProfile(
    val userId: String = "",
    val displayName: String = "Operator",
    val themeMode: String = ThemeMode.DARK.name,
    val coreMode: String = CoreMode.CYAN.name,
    val hudStage: String = HudStage.PANORAMA.name,
    val wsEndpoint: String = "",
    val notificationsEnabled: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class SystemModule(
    @DocumentId val id: String = "",
    val userId: String = "",
    val name: String = "",
    val category: String = ModuleCategory.CORE.name,
    val status: String = ModuleStatus.OPERATIONAL.name,
    val loadPercent: Long = 0L,
    val latencyMs: Long = 0L,
    val enabled: Boolean = true,
    val notes: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class HudNotification(
    @DocumentId val id: String = "",
    val userId: String = "",
    val title: String = "",
    val message: String = "",
    val severity: String = NotificationSeverity.INFO.name,
    val source: String = NotificationSource.SYSTEM.name,
    val read: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class CommandLog(
    @DocumentId val id: String = "",
    val userId: String = "",
    val action: String = "",
    val target: String = "",
    val result: String = "",
    val channel: String = CommandChannel.HUD.name,
    @ServerTimestamp val createdAt: Timestamp? = null
)
