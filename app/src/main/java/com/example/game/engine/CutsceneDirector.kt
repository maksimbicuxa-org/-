package com.example.game.engine

import com.example.game.model.Vec3
import com.example.game.world.FactoryMap
import kotlin.math.sin

data class CutsceneFrame(
    val camPos: Vec3,
    val lookAt: Vec3,
    val fov: Float,
    val flashIntensity: Float,
    val denisPos: Vec3,
    val denisYawDeg: Float,
    val denisHeadYawOffset: Float,
    val subtitle: String?,
    val progress: Float,
    val sirenBoost: Float,
    val dangerBoost: Float,
    val lockerSlitAlpha: Float,
    val flashBang: Float,
    val finished: Boolean
)

/**
 * Real-time 3D introductory cutscene inside Factory #13 (23 seconds, 4 cinematic shots).
 * Runs directly on the live GL world with flickering lamps, sparks, steam, and stalking Denis.
 */
class CutsceneDirector(private val map: FactoryMap) {
    val durationSec = 23.0f

    fun evaluate(tRaw: Float): CutsceneFrame {
        val t = tRaw.coerceIn(0f, durationSec)
        val finished = tRaw >= durationSec
        val p = t / durationSec

        return when {
            // Shot 1 (0..5.5s): Slow wide crane sweep across wet South Gate foyer under emergency red beacon
            t < 5.5f -> {
                val k = smooth(t / 5.5f)
                val cx = map.cellCenterX(10) + k * 9.5f
                val cy = 3.1f - k * 1.15f
                val cz = map.cellCenterZ(27) + 1.1f - k * 1.4f
                val lx = map.cellCenterX(12) + 1.8f
                val ly = 1.65f
                val lz = map.cellCenterZ(22)
                val sub = when {
                    t < 0.7f -> null
                    t < 3.4f -> "24 ОКТЯБРЯ 2007 • 03:17 • МЕТАЛЛУРГИЧЕСКИЙ ЗАВОД №13"
                    else -> "Ночная смена закончилась. Проходная обесточена."
                }
                CutsceneFrame(
                    camPos = Vec3(cx, cy, cz),
                    lookAt = Vec3(lx, ly, lz),
                    fov = 62f,
                    flashIntensity = 0f,
                    denisPos = map.cellCenter(12, 18, 0f),
                    denisYawDeg = 0f,
                    denisHeadYawOffset = sin(t * 0.9f) * 18f,
                    subtitle = sub,
                    progress = p,
                    sirenBoost = 0.7f,
                    dangerBoost = 0.08f,
                    lockerSlitAlpha = 0f,
                    flashBang = if (t < 0.45f) (1f - t / 0.45f) * 0.85f else 0f,
                    finished = false
                )
            }

            // Shot 2 (5.5..11.0s): Low dolly pushing down the central corridor past sparking electrical cabinet
            t < 11.0f -> {
                val k = smooth((t - 5.5f) / 5.5f)
                val cx = map.cellCenterX(12) + sin(t * 1.4f) * 0.35f
                val cy = 0.95f + k * 0.65f
                val cz = map.cellCenterZ(25) - k * 12.5f
                val lx = map.cellCenterX(12) + sin(t * 0.6f) * 1.2f
                val ly = 1.75f
                val lz = map.cellCenterZ(17)
                val sub = if (t < 8.5f) {
                    "Оборудование ещё гудит в темноте, а пар закрывает проходы."
                } else {
                    "Стой... Ты слышишь тяжёлые шаги?"
                }
                CutsceneFrame(
                    camPos = Vec3(cx, cy, cz),
                    lookAt = Vec3(lx, ly, lz),
                    fov = 58f,
                    flashIntensity = 0.35f + (sin(t * 19f) * 0.12f).coerceAtLeast(0f),
                    denisPos = map.cellCenter(12, 17, 0f),
                    denisYawDeg = 180f,
                    denisHeadYawOffset = sin(t * 1.2f) * 28f,
                    subtitle = sub,
                    progress = p,
                    sirenBoost = 0.95f,
                    dangerBoost = 0.22f,
                    lockerSlitAlpha = 0f,
                    flashBang = if (t in 5.5f..5.75f) 0.25f else 0f,
                    finished = false
                )
            }

            // Shot 3 (11.0..17.5s): Denis steps out into the steam-filled Main Hall, amber visor burning
            t < 17.5f -> {
                val k = smooth((t - 11.0f) / 6.5f)
                val dz = map.cellCenterZ(16) + k * 6.8f
                val dx = map.cellCenterX(12) + sin(t * 0.7f) * 0.45f
                val cx = map.cellCenterX(13) + 1.6f - k * 1.1f
                val cy = 1.48f + sin(t * 3.1f) * 0.04f
                val cz = map.cellCenterZ(20) + 1.8f
                val sub = when {
                    t < 14.3f -> "БРИГАДИР ДЕНИС: «Са-а-аня... Смена ещё не кончилась...»"
                    else -> "Он не ушёл с завода. Он ждёт тебя в темноте."
                }
                CutsceneFrame(
                    camPos = Vec3(cx, cy, cz),
                    lookAt = Vec3(dx, 1.55f, dz),
                    fov = 48f - k * 4f,
                    flashIntensity = 0.0f,
                    denisPos = Vec3(dx, 0f, dz),
                    denisYawDeg = 0f,
                    denisHeadYawOffset = if (t > 14.5f) sin((t - 14.5f) * 2.2f) * 35f else 0f,
                    subtitle = sub,
                    progress = p,
                    sirenBoost = 1.25f,
                    dangerBoost = 0.35f + k * 0.35f,
                    lockerSlitAlpha = 0f,
                    flashBang = 0f,
                    finished = false
                )
            }

            // Shot 4 (17.5..23.0s): Peeking through rusted hiding locker vent slits as Denis looks right at us!
            else -> {
                val local = (t - 17.5f).coerceAtLeast(0f)
                val k = smooth(local / 5.5f)
                val cx = map.cellCenterX(12) + 0.15f + sin(local * 7.5f) * 0.04f * (1f - k * 0.4f)
                val cy = 1.62f + sin(local * 2.4f) * 0.03f
                val cz = map.cellCenterZ(27)
                val denisZ = map.cellCenterZ(22) + k * 3.2f
                val sub = when {
                    t < 20.6f -> "Найди 3 предохранителя: Котельная, РМЦ и Насосная."
                    else -> "Запусти подстанцию. Прячься в шкафах. Беги к воротам."
                }
                CutsceneFrame(
                    camPos = Vec3(cx, cy, cz),
                    lookAt = Vec3(map.cellCenterX(12) + sin(local * 1.1f) * 0.4f, 1.55f, denisZ),
                    fov = 56f + k * 10f,
                    flashIntensity = if (t > 21.6f) ((t - 21.6f) / 0.35f).coerceIn(0f, 1f) else 0f,
                    denisPos = Vec3(map.cellCenterX(12), 0f, denisZ),
                    denisYawDeg = 0f,
                    denisHeadYawOffset = sin(local * 4f) * 14f,
                    subtitle = sub,
                    progress = p,
                    sirenBoost = 1.3f,
                    dangerBoost = (1f - k * 0.6f) * 0.72f,
                    lockerSlitAlpha = (1f - smooth((local - 3.6f) / 1.4f)).coerceIn(0f, 0.92f),
                    flashBang = if (t in 21.55f..21.85f) 0.5f * (1f - (t - 21.55f) / 0.3f) else 0f,
                    finished = finished
                )
            }
        }
    }

    private fun smooth(x: Float): Float {
        val c = x.coerceIn(0f, 1f)
        return c * c * (3f - 2f * c)
    }
}
