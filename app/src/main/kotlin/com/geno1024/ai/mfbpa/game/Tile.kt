package com.geno1024.ai.mfbpa.game

/**
 * Pure grid constants for the Block Party engine. No Android imports so the
 * whole simulation runs on the JVM in unit tests.
 *
 * Legend (one character per cell in level JSON `grid`):
 *   '.' air        '#' ground    '=' steel      '~' water     '!' lava
 *   'H' ladder     's' switch    'G' gate       '<' cannon<-  '>' cannon->
 *   'O' ring       'W' magic wood target block 'B' crate (non-target block)
 *   'I' iron block (unpushable, bomb-proof)     'C' ice block (bombable)
 *   '*' coin       '+' bomb pickup (+1)         'L' ladder pickup (+1)
 *   'k' brick pickup (+1)      '^' hedgehog     'P' player start
 */
object Tile {
    const val EMPTY = 0
    const val SOLID = 1
    const val STEEL = 2
    const val WATER = 3
    const val LAVA = 4
    const val LADDER = 5
    const val SWITCH = 6
    const val GATE = 7
    const val CANNON_L = 8
    const val CANNON_R = 9
    const val RING = 10
    const val SWITCH_BROKEN = 11
}

object BlockKind {
    const val NONE = 0
    const val WOOD = 1  // Magic wood block: the level target. Sink into liquid or bomb.
    const val CRATE = 2 // Crate / player-placed brick: non-target; placed bricks are unpushable.
    const val IRON = 3  // Unpushable, bomb-proof; falls under gravity and sinks.
    const val ICE = 4   // Pushable, bombable (one bomb breaks ice), non-target.
}

object ItemKind {
    const val NONE = 0
    const val COIN = 1
    const val BOMB = 2
    const val LADDER = 3
    const val BRICK = 4
}

enum class Theme(val labelZh: String, val labelEn: String) {
    GRASS("草原海岸", "Grass Coast"),
    ICE("寒冰洞窟", "Ice Caverns"),
    SKY("云端群岛", "Sky Islands"),
    LAVA("熔岩炼狱", "Lava Inferno"),
    CASTLE("酷霸王城堡", "Bowser Castle"),
    SHIP("跳关飞船", "Warpship"),
}

/**
 * Tunable design constants. Original MMF2 pixel/frame constants are not public;
 * these reproduce the documented mechanics:
 * - no jump; 1-tile steps up need ladders (or brick stepping stones); walking off
 *   ledges / down stairs works by gravity;
 * - push-out wedge trick: resting blocks directly above Mario's cell rest on his
 *   head (he holds them up), whereas blocks that have already fallen 2+ cells
 *   into him crush him (`CRUSH_MIN_FALL_DIST`);
 * - bombs also destroy hedgehogs and break switches (freezing gate state).
 */
object GameTuning {
    const val FPS = 60
    const val PLAYER_STEP_TICKS = 8
    const val PLAYER_CLIMB_TICKS = 9
    const val PLAYER_FALL_TICKS = 4
    const val BLOCK_FALL_TICKS = 4
    const val PROJECTILE_STEP_TICKS = 4
    const val HEDGEHOG_STEP_TICKS = 28

    /** Blocks reaching Mario after >= this many cells already fallen crush him;
     * resting blocks and gentler drops land on his head (he holds them up). */
    const val CRUSH_MIN_FALL_DIST = 2

    const val BOMB_FUSE_TICKS = 110
    const val BOMB_BLAST_RADIUS = 2
    const val CHAIN_FUSE_TICKS = 10

    const val BOSS_STUN_TICKS = 300
    const val BOSS_BURST_SPACING = 16
    const val BOSS_BOMB_ASSIST_TICKS = 420
    const val WARP_COOLDOWN_TICKS = 40
}
