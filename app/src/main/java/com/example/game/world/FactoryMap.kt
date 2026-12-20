package com.example.game.world

import com.example.game.model.FactoryLight
import com.example.game.model.InteractableItem
import com.example.game.model.InteractableType
import com.example.game.model.LightKind
import com.example.game.model.LockerSpot
import com.example.game.model.Vec3
import com.example.game.model.ZoneRect
import java.util.ArrayDeque
import kotlin.math.floor
import kotlin.math.hypot

/**
 * Tile types for Factory #13 ("Металлургический завод №13").
 * 0 = floor (concrete / oil puddles)
 * 1 = concrete wall (Soviet teal dado + hazard stripe)
 * 2 = rusted steel wall / bulkhead
 * 3 = heavy blast furnace / machinery block
 * 4 = concrete support pillar
 */
class FactoryMap {
    val width = 26
    val height = 30
    val cellSize = 3.8f
    val wallHeight = 4.4f

    // 26 cols (x), 30 rows (z). Row 0 = North (Substation), Row 29 = South (Exit Gate)
    private val rawLayout = arrayOf(
        "22222222222222222222222222", // 0
        "20000000020000002000000002", // 1  North: Substation (center)
        "20033000020000002003300002", // 2
        "20033000000040000003300002", // 3
        "20000000020000002000000002", // 4
        "20000000020000002000000002", // 5
        "22220022222200222222002222", // 6
        "20000000000000000000000002", // 7  Upper transverse corridor
        "20040000040000004000004002", // 8
        "20000000000000000000000002", // 9
        "11100111100222200111100111", // 10
        "10000000100233200100000001", // 11 Boiler (W), Furnace Core (center), Pump (E)
        "10033000100000000100033001", // 12
        "10033000000400400000033001", // 13
        "10000000100000000100000001", // 14
        "10000000100000000100000001", // 15
        "11110011100200200111001111", // 16
        "10000000000000000000000001", // 17 Main assembly hall
        "10040003000040000030004001", // 18
        "10000000000000000000000001", // 19
        "10000000000000000000000001", // 20
        "11100111100111100111100111", // 21
        "10000000100000000100000001", // 22 PMC/RMC Repair Shop (W), Hallway (C), Warehouse (E)
        "10030000100400400100030001", // 23
        "10000000000000000000000001", // 24
        "10000000100000000100000001", // 25
        "11110011100000000111001111", // 26
        "10000000000000000000000001", // 27 South security gate foyer
        "10004000000000000000400001", // 28
        "22222222222222222222222222"  // 29 South boundary
    )

    val grid: Array<IntArray> = Array(height) { z ->
        IntArray(width) { x -> rawLayout[z][x].digitToInt() }
    }

    val zones: List<ZoneRect> = listOf(
        ZoneRect("ПОДСТАНЦИЯ", 9, 16, 0, 5),
        ZoneRect("СЕВЕРНЫЙ СКЛАД", 0, 8, 0, 5),
        ZoneRect("ТУРБИННЫЙ ЗАЛ", 17, 25, 0, 5),
        ZoneRect("КОТЕЛЬНАЯ", 0, 8, 10, 16),
        ZoneRect("ПЕЧНОЙ ЗАЛ", 9, 16, 10, 16),
        ZoneRect("НАСОСНАЯ", 17, 25, 10, 16),
        ZoneRect("ГЛАВНЫЙ ЦЕХ", 0, 25, 17, 20),
        ZoneRect("РМЦ", 0, 8, 21, 26),
        ZoneRect("ЦЕНТРАЛЬНЫЙ ПРОЛЁТ", 9, 16, 21, 26),
        ZoneRect("СКЛАД ЗАПЧАСТЕЙ", 17, 25, 21, 26),
        ZoneRect("ЮЖНАЯ ПРОХОДНАЯ", 0, 25, 27, 29)
    )

    val playerSpawn = cellCenter(12, 27, 1.68f)
    val denisSpawn = cellCenter(12, 13, 0f)

    val exitGatePos = Vec3(cellCenterX(12) + cellSize * 0.5f, 1.6f, 28.9f * cellSize)

    val patrolCells: List<Pair<Int, Int>> = listOf(
        12 to 24, 5 to 24, 20 to 24,
        4 to 19, 12 to 19, 21 to 19,
        4 to 14, 12 to 14, 21 to 14,
        4 to 8, 12 to 8, 21 to 8,
        12 to 4, 5 to 4, 21 to 4
    )

    val lockers: List<LockerSpot> = listOf(
        LockerSpot("locker_south", cellCenter(9, 27, 0f), 90f, "ЮЖНАЯ ПРОХОДНАЯ"),
        LockerSpot("locker_rmc", cellCenter(6, 22, 0f), 180f, "РМЦ"),
        LockerSpot("locker_hall_w", cellCenter(1, 19, 0f), 90f, "ГЛАВНЫЙ ЦЕХ"),
        LockerSpot("locker_hall_e", cellCenter(24, 19, 0f), -90f, "ГЛАВНЫЙ ЦЕХ"),
        LockerSpot("locker_boiler", cellCenter(6, 11, 0f), 180f, "КОТЕЛЬНАЯ"),
        LockerSpot("locker_pump", cellCenter(19, 11, 0f), 180f, "НАСОСНАЯ"),
        LockerSpot("locker_upper", cellCenter(12, 7, 0f), 0f, "ВЕРХНИЙ КОРИДОР"),
        LockerSpot("locker_sub", cellCenter(10, 2, 0f), 90f, "ПОДСТАНЦИЯ")
    )

    val sparkEmitters: List<Vec3> = listOf(
        cellCenter(11, 23, 2.2f),
        cellCenter(4, 12, 2.5f),
        cellCenter(13, 12, 2.9f),
        cellCenter(21, 13, 2.3f),
        cellCenter(12, 3, 2.8f),
        cellCenter(15, 27, 2.6f)
    )

    val steamVents: List<Vec3> = listOf(
        cellCenter(10, 26, 0.4f),
        cellCenter(5, 19, 0.35f),
        cellCenter(19, 19, 0.35f),
        cellCenter(2, 14, 0.5f),
        cellCenter(13, 15, 0.45f),
        cellCenter(22, 12, 0.45f),
        cellCenter(8, 8, 0.4f),
        cellCenter(18, 8, 0.4f)
    )

    val staticLights: List<FactoryLight> = listOf(
        // Southern gate emergency red & cool work lamp
        FactoryLight(cellCenter(12, 27, 3.85f), 0.95f, 0.22f, 0.16f, 2.2f, 18f, LightKind.EMERGENCY_RED),
        FactoryLight(cellCenter(12, 23, 3.8f), 0.65f, 0.85f, 0.95f, 1.8f, 19f, LightKind.FLUORESCENT),
        // Main hall & furnace glow
        FactoryLight(cellCenter(12, 18, 3.9f), 0.62f, 0.82f, 0.92f, 2.0f, 22f, LightKind.FLUORESCENT),
        FactoryLight(cellCenter(4, 18, 3.8f), 1.0f, 0.45f, 0.18f, 1.9f, 18f, LightKind.FURNACE_AMBER),
        FactoryLight(cellCenter(21, 18, 3.8f), 0.95f, 0.18f, 0.14f, 1.8f, 17f, LightKind.EMERGENCY_RED),
        // Boiler, furnace core, pump
        FactoryLight(cellCenter(3, 13, 3.6f), 1.0f, 0.48f, 0.16f, 2.5f, 20f, LightKind.FURNACE_AMBER),
        FactoryLight(cellCenter(12, 12, 3.6f), 1.0f, 0.36f, 0.12f, 3.0f, 22f, LightKind.FURNACE_AMBER),
        FactoryLight(cellCenter(22, 13, 3.6f), 0.55f, 0.88f, 0.92f, 2.2f, 20f, LightKind.FLUORESCENT),
        // Repair & warehouse
        FactoryLight(cellCenter(3, 23, 3.7f), 0.72f, 0.88f, 0.96f, 2.1f, 18f, LightKind.FLUORESCENT),
        FactoryLight(cellCenter(22, 23, 3.7f), 1.0f, 0.46f, 0.18f, 1.9f, 17f, LightKind.FURNACE_AMBER),
        // Upper corridor & Substation
        FactoryLight(cellCenter(6, 8, 3.8f), 0.92f, 0.19f, 0.14f, 2.0f, 18f, LightKind.EMERGENCY_RED),
        FactoryLight(cellCenter(19, 8, 3.8f), 0.58f, 0.82f, 0.92f, 1.9f, 18f, LightKind.FLUORESCENT),
        FactoryLight(cellCenter(12, 2, 3.8f), 0.95f, 0.25f, 0.15f, 2.5f, 20f, LightKind.SUBSTATION_STATUS),
        FactoryLight(cellCenter(12, 28, 3.6f), 0.95f, 0.2f, 0.15f, 2.0f, 15f, LightKind.EXIT_STATUS),
        // Sparks
        FactoryLight(cellCenter(11, 23, 2.1f), 0.7f, 0.88f, 1.0f, 2.2f, 11f, LightKind.SPARK_ARC),
        FactoryLight(cellCenter(13, 12, 2.6f), 1.0f, 0.75f, 0.45f, 2.0f, 12f, LightKind.SPARK_ARC)
    )

    fun createInteractables(): List<InteractableItem> = listOf(
        InteractableItem(
            id = "fuse_boiler",
            type = InteractableType.FUSE,
            title = "Предохранитель «К-1»",
            zoneName = "Котельная",
            pos = cellCenter(2, 11, 1.15f)
        ),
        InteractableItem(
            id = "fuse_rmc",
            type = InteractableType.FUSE,
            title = "Предохранитель «Р-2»",
            zoneName = "РМЦ",
            pos = cellCenter(2, 24, 1.15f)
        ),
        InteractableItem(
            id = "fuse_pump",
            type = InteractableType.FUSE,
            title = "Предохранитель «Н-3»",
            zoneName = "Насосная",
            pos = cellCenter(23, 11, 1.15f)
        ),
        InteractableItem(
            id = "battery_1",
            type = InteractableType.BATTERY,
            title = "Батарея Д-37",
            zoneName = "Склад запчастей",
            pos = cellCenter(23, 24, 1.05f)
        ),
        InteractableItem(
            id = "battery_2",
            type = InteractableType.BATTERY,
            title = "Батарея Д-37",
            zoneName = "Северный склад",
            pos = cellCenter(3, 1, 1.05f)
        ),
        InteractableItem(
            id = "substation",
            type = InteractableType.SUBSTATION,
            title = "Рубильник подстанции",
            zoneName = "Подстанция",
            pos = cellCenter(12, 1, 1.35f)
        ),
        InteractableItem(
            id = "exit_gate",
            type = InteractableType.EXIT_GATE,
            title = "Ворота проходной",
            zoneName = "Южная проходная",
            pos = Vec3(cellCenterX(12) + cellSize * 0.5f, 1.3f, 28.45f * cellSize)
        )
    )

    fun cellCenterX(cx: Int): Float = (cx + 0.5f) * cellSize
    fun cellCenterZ(cz: Int): Float = (cz + 0.5f) * cellSize
    fun cellCenter(cx: Int, cz: Int, y: Float): Vec3 = Vec3(cellCenterX(cx), y, cellCenterZ(cz))

    fun worldToCellX(wx: Float): Int = floor(wx / cellSize).toInt().coerceIn(0, width - 1)
    fun worldToCellZ(wz: Float): Int = floor(wz / cellSize).toInt().coerceIn(0, height - 1)

    fun tileAt(cx: Int, cz: Int): Int {
        if (cx < 0 || cz < 0 || cx >= width || cz >= height) return 2
        return grid[cz][cx]
    }

    fun isSolid(cx: Int, cz: Int): Boolean = tileAt(cx, cz) != 0

    fun getZoneName(wx: Float, wz: Float): String {
        val cx = worldToCellX(wx)
        val cz = worldToCellZ(wz)
        return zones.firstOrNull { cx in it.minX..it.maxX && cz in it.minZ..it.maxZ }?.name
            ?: "ТЕРРИТОРИЯ ЗАВОДА"
    }

    /**
     * Resolves circle-vs-grid AABB collisions smoothly so player slides along walls.
     */
    fun resolveCollision(x: Float, z: Float, radius: Float): Pair<Float, Float> {
        var rx = x
        var rz = z
        val minCx = worldToCellX(rx - radius) - 1
        val maxCx = worldToCellX(rx + radius) + 1
        val minCz = worldToCellZ(rz - radius) - 1
        val maxCz = worldToCellZ(rz + radius) + 1

        for (cz in minCz..maxCz) {
            for (cx in minCx..maxCx) {
                if (!isSolid(cx, cz)) continue
                val boxMinX = cx * cellSize
                val boxMaxX = boxMinX + cellSize
                val boxMinZ = cz * cellSize
                val boxMaxZ = boxMinZ + cellSize
                val closestX = rx.coerceIn(boxMinX, boxMaxX)
                val closestZ = rz.coerceIn(boxMinZ, boxMaxZ)
                val dx = rx - closestX
                val dz = rz - closestZ
                val distSq = dx * dx + dz * dz
                if (distSq < radius * radius) {
                    val dist = kotlin.math.sqrt(distSq)
                    if (dist > 0.0001f) {
                        val push = radius - dist
                        rx += (dx / dist) * push
                        rz += (dz / dist) * push
                    } else {
                        rx += radius * 0.5f
                    }
                }
            }
        }
        return rx to rz
    }

    /**
     * Fast ray-march line-of-sight check between two world coordinates.
     */
    fun hasLineOfSight(ax: Float, az: Float, bx: Float, bz: Float): Boolean {
        val dist = hypot(bx - ax, bz - az)
        if (dist < 0.2f) return true
        val steps = (dist / 0.55f).toInt().coerceAtLeast(2)
        val dx = (bx - ax) / steps
        val dz = (bz - az) / steps
        var x = ax
        var z = az
        for (i in 1 until steps) {
            x += dx
            z += dz
            if (isSolid(worldToCellX(x), worldToCellZ(z))) return false
        }
        return true
    }

    /**
     * BFS shortest path on the grid returning next waypoint in world coords.
     */
    fun findNextPathStep(startX: Float, startZ: Float, goalX: Float, goalZ: Float): Vec3? {
        val sx = worldToCellX(startX)
        val sz = worldToCellZ(startZ)
        val gx = worldToCellX(goalX)
        val gz = worldToCellZ(goalZ)
        if (sx == gx && sz == gz) return Vec3(goalX, 0f, goalZ)

        val visited = BooleanArray(width * height)
        val parent = IntArray(width * height) { -1 }
        val queue = ArrayDeque<Int>()
        val startIdx = sz * width + sx
        val goalIdx = gz * width + gx
        visited[startIdx] = true
        queue.add(startIdx)

        val dirs = intArrayOf(1, 0, -1, 0, 0, 1, 0, -1)
        var found = false
        while (queue.isNotEmpty()) {
            val cur = queue.removeFirst()
            if (cur == goalIdx) {
                found = true
                break
            }
            val cx = cur % width
            val cz = cur / width
            for (d in 0 until 4) {
                val nx = cx + dirs[d * 2]
                val nz = cz + dirs[d * 2 + 1]
                if (nx !in 0 until width || nz !in 0 until height) continue
                if (isSolid(nx, nz)) continue
                val nIdx = nz * width + nx
                if (!visited[nIdx]) {
                    visited[nIdx] = true
                    parent[nIdx] = cur
                    queue.add(nIdx)
                }
            }
        }
        if (!found) return null

        var step = goalIdx
        while (parent[step] != -1 && parent[step] != startIdx) {
            step = parent[step]
        }
        val tx = step % width
        val tz = step / width
        return cellCenter(tx, tz, 0f)
    }
}
