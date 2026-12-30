package com.geno1024.ai.mfbpa.game

import org.json.JSONArray
import org.json.JSONObject
import kotlin.math.abs
import kotlin.math.hypot

data class MapNode(
    val id: String,
    val x: Int,
    val y: Int,
    val kind: Kind,
    val island: Int, // 1..4 main islands, 5 = branch A, 6 = branch B, 7 = branch C, 8 = hidden Z
) {
    enum class Kind { NORMAL, BOSS, BRANCH, WARP }
}

data class MapEdge(
    val from: String,
    val to: String,
    val secret: Boolean = false,
)

data class IslandRegion(
    val number: Int,
    val nameZh: String,
    val nameEn: String,
    val cx: Int,
    val cy: Int,
    val rx: Int,
    val ry: Int,
    val theme: Theme,
)

/**
 * Original structure: 101 levels total.
 * - 77 main-chain levels: 1-1..1-22 (22), 2-1..2-25 (25), 3-1..3-18 (18), 4-1..4-12 (12)
 * - 21 side-branch levels: A-1..A-7, B-1..B-7, C-1..C-7
 * - 3 hidden Warpships: Z-1 (entered via 1-7 ring, warps map ahead to 1-20),
 *   Z-2 (entered via 2-3 brick-stack ring, warps to 3-1),
 *   Z-3 (entered via 3-4 ladder-up ring, warps to 3-15).
 * Warp rule: nodes along the skipped span turn green / passable, but the destination
 * level itself must still be cleared once by the player.
 */
object WorldMap {
    const val WORLD_WIDTH = 2760
    const val WORLD_HEIGHT = 860

    const val ISLAND1_LAST = 22
    const val ISLAND2_LAST = 25
    const val ISLAND3_LAST = 18
    const val ISLAND4_LAST = 12

    val islands = listOf(
        IslandRegion(1, "1 岛 · 微风草原", "Island 1 · Breezy Meadow", 410, 470, 330, 170, Theme.GRASS),
        IslandRegion(2, "2 岛 · 寒冰洞窟", "Island 2 · Frost Caverns", 1070, 430, 350, 180, Theme.ICE),
        IslandRegion(3, "3 岛 · 云端群岛", "Island 3 · Cloud Peaks", 1730, 470, 340, 170, Theme.SKY),
        IslandRegion(4, "4 岛 · 酷霸王城", "Island 4 · Bowser Keep", 2380, 460, 285, 170, Theme.CASTLE),
        IslandRegion(5, "支线 A", "Branch A", 400, 200, 225, 75, Theme.GRASS),
        IslandRegion(6, "支线 B", "Branch B", 1050, 155, 225, 75, Theme.ICE),
        IslandRegion(7, "支线 C · 筑城砖", "Branch C · Brickworks", 1730, 715, 235, 80, Theme.LAVA),
        IslandRegion(8, "隐藏跳关船", "Warpships", 0, 0, 0, 0, Theme.SHIP),
    )

    private fun chain(prefix: String, count: Int, coords: List<Pair<Int, Int>>): List<MapNode> {
        require(coords.size >= count) { "Not enough coords for $prefix" }
        return (0 until count).map { i ->
            val num = i + 1
            val (x, y) = coords[i]
            val kind = when (prefix) {
                "A", "B", "C" -> MapNode.Kind.BRANCH
                else -> MapNode.Kind.NORMAL
            }
            MapNode("$prefix-$num", x, y, kind, islandForPrefix(prefix))
        }
    }

    private fun islandForPrefix(prefix: String): Int = when (prefix) {
        "1" -> 1
        "2" -> 2
        "3" -> 3
        "4" -> 4
        "A" -> 5
        "B" -> 6
        else -> 7
    }

    private val island1Coords = listOf(
        150 to 545, 215 to 505, 285 to 535, 350 to 495, 420 to 530,
        490 to 495, 560 to 520, 625 to 465, 570 to 420, 495 to 435,
        420 to 405, 345 to 435, 275 to 395, 205 to 420, 195 to 345,
        255 to 305, 330 to 330, 405 to 305, 480 to 330, 545 to 300,
        605 to 345, 640 to 400,
    )
    private val island2Coords = listOf(
        765 to 505, 820 to 455, 880 to 485, 940 to 445, 1005 to 470,
        1070 to 430, 1135 to 465, 1200 to 425, 1265 to 455, 1310 to 395,
        1250 to 355, 1185 to 385, 1120 to 345, 1055 to 370, 990 to 335,
        925 to 365, 860 to 335, 800 to 370, 835 to 295, 900 to 275,
        970 to 280, 1040 to 265, 1110 to 285, 1180 to 265, 1250 to 290,
    )
    private val island3Coords = listOf(
        1435 to 525, 1495 to 480, 1560 to 510, 1625 to 470, 1690 to 500,
        1755 to 465, 1820 to 495, 1885 to 455, 1955 to 480, 1965 to 405,
        1905 to 370, 1840 to 400, 1775 to 360, 1710 to 390, 1645 to 350,
        1580 to 385, 1520 to 340, 1590 to 295,
    )
    private val island4Coords = listOf(
        2125 to 530, 2185 to 480, 2245 to 515, 2305 to 465, 2365 to 500,
        2425 to 455, 2485 to 490, 2540 to 435, 2505 to 360, 2415 to 375,
        2315 to 350, 2220 to 305,
    )
    private val branchACoords = listOf(
        245 to 225, 305 to 180, 370 to 218, 435 to 178, 495 to 215, 548 to 175, 595 to 212,
    )
    private val branchBCoords = listOf(
        885 to 172, 945 to 125, 1005 to 168, 1065 to 122, 1125 to 168, 1185 to 130, 1235 to 175,
    )
    private val branchCCoords = listOf(
        1520 to 715, 1580 to 680, 1640 to 725, 1700 to 682, 1760 to 730, 1820 to 688, 1880 to 725,
    )

    val nodes: List<MapNode> = buildList {
        addAll(chain("1", ISLAND1_LAST, island1Coords).map { n ->
            if (n.id == "1-22") n.copy(kind = MapNode.Kind.BOSS) else n
        })
        addAll(chain("2", ISLAND2_LAST, island2Coords).map { n ->
            if (n.id == "2-25") n.copy(kind = MapNode.Kind.BOSS) else n
        })
        addAll(chain("3", ISLAND3_LAST, island3Coords).map { n ->
            if (n.id == "3-18") n.copy(kind = MapNode.Kind.BOSS) else n
        })
        addAll(chain("4", ISLAND4_LAST, island4Coords).map { n ->
            if (n.id == "4-12") n.copy(kind = MapNode.Kind.BOSS) else n
        })
        addAll(chain("A", 7, branchACoords))
        addAll(chain("B", 7, branchBCoords))
        addAll(chain("C", 7, branchCCoords))
        add(MapNode("Z-1", 600, 165, MapNode.Kind.WARP, 8))
        add(MapNode("Z-2", 890, 575, MapNode.Kind.WARP, 8))
        add(MapNode("Z-3", 1645, 575, MapNode.Kind.WARP, 8))
    }

    val nodesById: Map<String, MapNode> = nodes.associateBy { it.id }

    /** Global main-chain order used for warpship skips (77 main levels). */
    val mainOrder: List<String> =
        (1..ISLAND1_LAST).map { "1-$it" } +
            (1..ISLAND2_LAST).map { "2-$it" } +
            (1..ISLAND3_LAST).map { "3-$it" } +
            (1..ISLAND4_LAST).map { "4-$it" }

    private fun consecutive(prefix: String, count: Int): List<MapEdge> =
        (1 until count).map { MapEdge("$prefix-$it", "$prefix-${it + 1}") }

    val edges: List<MapEdge> = buildList {
        addAll(consecutive("1", ISLAND1_LAST))
        addAll(consecutive("2", ISLAND2_LAST))
        addAll(consecutive("3", ISLAND3_LAST))
        addAll(consecutive("4", ISLAND4_LAST))
        add(MapEdge("1-22", "2-1"))
        add(MapEdge("2-25", "3-1"))
        add(MapEdge("3-18", "4-1"))

        addAll(consecutive("A", 7))
        add(MapEdge("1-5", "A-1"))
        add(MapEdge("A-7", "1-14"))

        addAll(consecutive("B", 7))
        add(MapEdge("2-6", "B-1"))
        add(MapEdge("B-7", "2-19"))

        addAll(consecutive("C", 7))
        add(MapEdge("3-6", "C-1"))
        add(MapEdge("C-7", "3-16"))

        // Secret Warpship links: drawn only once the Warpship has been discovered.
        add(MapEdge("1-7", "Z-1", secret = true))
        add(MapEdge("2-3", "Z-2", secret = true))
        add(MapEdge("3-4", "Z-3", secret = true))
    }

    private val adjacency: Map<String, List<String>> by lazy {
        val m = HashMap<String, MutableList<String>>()
        for (e in edges) {
            m.getOrPut(e.from) { mutableListOf() }.add(e.to)
            m.getOrPut(e.to) { mutableListOf() }.add(e.from)
        }
        m.mapValues { it.value.toList() }
    }

    fun neighbors(id: String): List<String> = adjacency[id].orEmpty()

    fun isWarpNode(id: String): Boolean = id == "Z-1" || id == "Z-2" || id == "Z-3"

    /** Non-secret neighbors used for unlock propagation on level clear. */
    fun unlockNeighbors(id: String): List<String> =
        neighbors(id).filterNot { isWarpNode(it) }

    fun isEdgeVisible(edge: MapEdge, discoveredWarps: Set<String>): Boolean =
        !edge.secret || edge.to in discoveredWarps || edge.from in discoveredWarps

    /**
     * Levels unlocked / passable (shown green):
     * - `1-1` initially;
     * - every non-secret neighbor of a cleared level;
     * - levels granted by Warpship skips (`warpGranted`), including the warp destination
     *   (which still must be cleared once itself);
     * - Warpship Z nodes once discovered via their hidden ring (or cleared).
     */
    fun computeUnlocked(
        cleared: Set<String>,
        warpGranted: Set<String> = emptySet(),
        discoveredWarps: Set<String> = emptySet(),
    ): Set<String> {
        val result = HashSet<String>()
        result += "1-1"
        result += warpGranted.filter { it in nodesById }
        for (id in cleared) {
            if (id in nodesById) {
                result += id
                result += unlockNeighbors(id)
            }
        }
        result += discoveredWarps.filter { isWarpNode(it) }
        result += cleared.filter { isWarpNode(it) }
        return result
    }

    /**
     * Warpship unlock set: main-chain nodes from [originId] through [targetId]
     * inclusive. Skipped intermediate nodes become passable (green); target also
     * becomes passable and must still be cleared once.
     */
    fun warpUnlockSet(originId: String, targetId: String): Set<String> {
        val a = mainOrder.indexOf(originId)
        val b = mainOrder.indexOf(targetId)
        if (a < 0 || b < 0 || a > b) {
            return if (targetId in mainOrder) setOf(targetId) else emptySet()
        }
        return mainOrder.subList(a, b + 1).toSet()
    }

    fun suggestedNextLevel(clearedId: String, unlocked: Set<String>, cleared: Set<String>): String? {
        val idx = mainOrder.indexOf(clearedId)
        if (idx >= 0) {
            for (i in idx + 1 until mainOrder.size) {
                val candidate = mainOrder[i]
                if (candidate !in cleared && candidate in unlocked) return candidate
            }
        }
        val branches = listOf("A", "B", "C").flatMap { p -> (1..7).map { "$p-$it" } }
        for (b in branches) {
            if (b !in cleared && b in unlocked) return b
        }
        val idxAll = mainOrder.indexOf(clearedId)
        if (idxAll >= 0) {
            for (i in 0 until idxAll) {
                val candidate = mainOrder[i]
                if (candidate !in cleared && candidate in unlocked) return candidate
            }
        }
        return nodes.firstOrNull { !isWarpNode(it.id) && it.id !in cleared && it.id in unlocked }?.id
    }

    /** Nearest visible map node in a screen direction from [currentId] for keyboard/D-pad travel. */
    fun nearestInDirection(
        currentId: String,
        dx: Int,
        dy: Int,
        unlocked: Set<String>,
        discoveredWarps: Set<String> = emptySet(),
    ): String? {
        val cur = nodesById[currentId] ?: return "1-1"
        val candidates = nodes.filter { n ->
            n.id != currentId && (!isWarpNode(n.id) || n.id in discoveredWarps || n.id in unlocked)
        }
        var best: String? = null
        var bestScore = Double.MAX_VALUE
        for (n in candidates) {
            val vx = (n.x - cur.x).toDouble()
            val vy = (n.y - cur.y).toDouble()
            val forward = vx * dx + vy * dy
            if (forward <= 8.0) continue
            val perpendicular = abs(vx * dy - vy * dx)
            val dist = hypot(vx, vy)
            val score = perpendicular * 3.0 + dist + (if (n.id in unlocked) 0.0 else 60.0)
            if (score < bestScore) {
                bestScore = score
                best = n.id
            }
        }
        return best ?: candidates.minByOrNull { n ->
            hypot((n.x - cur.x).toDouble(), (n.y - cur.y).toDouble())
        }?.id
    }
}

/** Persistent progress model + JSON codec (pure JVM). */
data class ProgressData(
    val cleared: MutableSet<String> = mutableSetOf(),
    val warpGranted: MutableSet<String> = mutableSetOf(),
    val discoveredWarps: MutableSet<String> = mutableSetOf(),
    val bestCoins: MutableMap<String, Int> = mutableMapOf(),
    var lastPlayedNode: String = "1-1",
    var cursorNode: String = "1-1",
) {
    val unlocked: Set<String>
        get() = WorldMap.computeUnlocked(cleared, warpGranted, discoveredWarps)

    fun recordClear(level: LevelData, coinsCollected: Int) {
        cleared += level.id
        if (WorldMap.isWarpNode(level.id) && !level.warpUnlocks.isNullOrBlank()) {
            val origin = warpOriginFor(level.id)
            if (origin != null) {
                warpGranted += WorldMap.warpUnlockSet(origin, level.warpUnlocks)
            }
            val target = level.warpUnlocks
            cursorNode = target
            lastPlayedNode = target
        } else {
            lastPlayedNode = level.id
            cursorNode = level.id
        }
        val prev = bestCoins[level.id] ?: 0
        if (coinsCollected > prev) bestCoins[level.id] = coinsCollected
    }

    fun discoverWarp(zId: String) {
        if (WorldMap.isWarpNode(zId)) {
            discoveredWarps += zId
            if (cursorNode !in cleared) cursorNode = zId
        }
    }

    fun toJson(): JSONObject = JSONObject().apply {
        put("version", 1)
        put("cleared", JSONArray(cleared.sorted()))
        put("warpGranted", JSONArray(warpGranted.sorted()))
        put("discoveredWarps", JSONArray(discoveredWarps.sorted()))
        val coins = JSONObject()
        bestCoins.forEach { (k, v) -> coins.put(k, v) }
        put("bestCoins", coins)
        put("lastPlayedNode", lastPlayedNode)
        put("cursorNode", cursorNode)
    }

    companion object {
        fun warpOriginFor(zId: String): String? = when (zId) {
            "Z-1" -> "1-7"
            "Z-2" -> "2-3"
            "Z-3" -> "3-4"
            else -> null
        }

        fun fromJson(json: String?): ProgressData {
            if (json.isNullOrBlank()) return ProgressData()
            return runCatching {
                val o = JSONObject(json)
                fun strings(arr: JSONArray?): MutableSet<String> {
                    val s = mutableSetOf<String>()
                    if (arr != null) for (i in 0 until arr.length()) s += arr.optString(i)
                    return s
                }
                val coins = mutableMapOf<String, Int>()
                o.optJSONObject("bestCoins")?.let { co ->
                    co.keys().forEach { k -> coins[k] = co.optInt(k, 0) }
                }
                ProgressData(
                    cleared = strings(o.optJSONArray("cleared")),
                    warpGranted = strings(o.optJSONArray("warpGranted")),
                    discoveredWarps = strings(o.optJSONArray("discoveredWarps")),
                    bestCoins = coins,
                    lastPlayedNode = o.optString("lastPlayedNode", "1-1"),
                    cursorNode = o.optString("cursorNode", "1-1"),
                )
            }.getOrElse { ProgressData() }
        }
    }
}
