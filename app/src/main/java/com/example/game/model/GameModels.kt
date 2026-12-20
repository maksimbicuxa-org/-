package com.example.game.model

import kotlin.math.sqrt

enum class GamePhase {
    MENU,
    CUTSCENE,
    PLAYING,
    PAUSED,
    CAUGHT,
    ESCAPED
}

enum class GraphicsQuality(val label: String) {
    HIGH("Высокое (Блик + искры + зерно)"),
    MEDIUM("Среднее (Оптимально)"),
    LOW("Низкое (Макс. FPS)")
}

enum class DenisState(val label: String) {
    PATROL("ПАТРУЛЬ"),
    INVESTIGATE("ИЩЕТ ШУМ"),
    HUNT("ПОГОНЯ"),
    SEARCH("ПРОВЕРЯЕТ"),
    CAUGHT("ПОЙМАН")
}

enum class InteractableType {
    FUSE,
    SUBSTATION,
    EXIT_GATE,
    BATTERY
}

data class Vec3(val x: Float, val y: Float, val z: Float) {
    fun distXZ(ox: Float, oz: Float): Float {
        val dx = x - ox
        val dz = z - oz
        return sqrt(dx * dx + dz * dz)
    }
}

data class GameSettings(
    val quality: GraphicsQuality = GraphicsQuality.HIGH,
    val exposure: Float = 1.28f,
    val volume: Float = 0.8f,
    val lookSensitivity: Float = 1.0f,
    val showTracker: Boolean = true,
    val showSubtitles: Boolean = true,
    val invertY: Boolean = false
)

data class InteractableItem(
    val id: String,
    val type: InteractableType,
    val title: String,
    val zoneName: String,
    val pos: Vec3,
    val collected: Boolean = false,
    val powered: Boolean = false
)

data class LockerSpot(
    val id: String,
    val pos: Vec3,
    val facingYawDeg: Float,
    val zoneName: String
)

data class FactoryLight(
    val pos: Vec3,
    val r: Float,
    val g: Float,
    val b: Float,
    val intensity: Float,
    val radius: Float,
    val kind: LightKind
)

enum class LightKind {
    FLUORESCENT,
    EMERGENCY_RED,
    FURNACE_AMBER,
    SUBSTATION_STATUS,
    SPARK_ARC,
    EXIT_STATUS
}

data class ZoneRect(
    val name: String,
    val minX: Int,
    val maxX: Int,
    val minZ: Int,
    val maxZ: Int
)

data class TrackerBlip(
    val relX: Float, // -1..1 right
    val relZ: Float, // -1..1 forward
    val intensity: Float
)

data class GameHudState(
    val phase: GamePhase = GamePhase.MENU,
    val stamina: Float = 1f,
    val battery: Float = 1f,
    val flashlightOn: Boolean = true,
    val crouching: Boolean = false,
    val sprinting: Boolean = false,
    val hiding: Boolean = false,
    val noiseLevel: Float = 0f,
    val fusesCollected: Int = 0,
    val fusesTotal: Int = 3,
    val powerRestored: Boolean = false,
    val objectiveTitle: String = "Найти 3 предохранителя",
    val objectiveHint: String = "Котельная • РМЦ • Насосная",
    val currentZone: String = "ЮЖНАЯ ПРОХОДНАЯ",
    val zoneBannerText: String? = null,
    val interactionPrompt: String? = null,
    val canInteract: Boolean = false,
    val subtitle: String? = null,
    val compassHeadingDeg: Float = 0f,
    val compassDir: String = "С",
    val targetAngleDeg: Float = 0f,
    val targetDistMeters: Float = 0f,
    val clockText: String = "03:17",
    val denisDistance: Float = 40f,
    val denisState: DenisState = DenisState.PATROL,
    val dangerLevel: Float = 0f,
    val flashAlpha: Float = 0f,
    val cutsceneProgress: Float = 0f,
    val trackerOpen: Boolean = true,
    val trackerBlip: TrackerBlip? = null,
    val trackerSweepDeg: Float = 0f,
    val elapsedSeconds: Int = 0,
    val timesHided: Int = 0,
    val shoutsUsed: Int = 0,
    val caughtCount: Int = 0,
    val shoutCooldown: Float = 0f,
    val playerX: Float = 0f,
    val playerZ: Float = 0f,
    val playerYawRad: Float = 0f,
    val denisX: Float = 0f,
    val denisZ: Float = 0f,
    val settings: GameSettings = GameSettings(),
    val bestTimeSeconds: Int? = null
)
