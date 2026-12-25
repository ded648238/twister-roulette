package com.example.twisterroulette.game

import kotlin.math.floor

/** Цвета классического Twister. [argb] — непрозрачный цвет для Compose/Canvas. */
enum class TwisterColor(
    val displayName: String,
    val argb: Long,
) {
    RED("Красный", 0xFFE53935),
    YELLOW("Жёлтый", 0xFFFDD835),
    GREEN("Зелёный", 0xFF43A047),
    BLUE("Синий", 0xFF1E88E5);

    val lowerName: String get() = displayName.lowercase()
}

/** Конечности: комбинация стороны и типа. */
enum class Limb(
    val displayName: String,
    val emoji: String,
) {
    LEFT_HAND("Левая рука", "🖐️"),
    RIGHT_HAND("Правая рука", "🖐️"),
    LEFT_FOOT("Левая нога", "🦶"),
    RIGHT_FOOT("Правая нога", "🦶");

    /** Сторона для подписи на колесе: «Левая» / «Правая». */
    val sideWord: String get() = displayName.substringBefore(' ')

    /** Тип конечности для подписи на колесе: «рука» / «нога». */
    val kindWord: String get() = displayName.substringAfter(' ')

    val isHand: Boolean get() = name.endsWith("HAND")
    val isRight: Boolean get() = name.startsWith("RIGHT")
}

/** Исход одного вращения: сектор обода + конечность (квадрант) + цвет. */
data class TwisterMove(
    val index: Int,
    val limb: Limb,
    val color: TwisterColor,
) {
    val shortTitle: String get() = "${limb.displayName} · ${color.lowerName}"
}

/**
 * Чистая математика рулетки в стиле классического спиннера Twister:
 * поле разделено на 4 квадранта-конечности, по ободу идут 16 цветных секторов
 * (по 4 на квадрант). Стрелка вращается по часовой стрелке; угол 0° — 12 часов.
 */
object WheelMath {
    const val SECTOR_COUNT = 16
    const val QUADRANT_COUNT = 4
    const val SECTORS_PER_QUADRANT = 4
    const val SWEEP_DEG = 360f / SECTOR_COUNT
    const val QUADRANT_DEG = 360f / QUADRANT_COUNT

    /** Экранный угол «12 часов» (0° drawArc — направление вправо). */
    const val TOP_DEG = -90f

    /** Порядок цветов на ободе по часовой стрелке внутри каждого квадранта. */
    val RING_COLORS: List<TwisterColor> = listOf(
        TwisterColor.RED,
        TwisterColor.YELLOW,
        TwisterColor.GREEN,
        TwisterColor.BLUE,
    )

    /**
     * Квадранты по часовой стрелке, начиная с верхнего правого:
     * верх-право — правая рука, низ-право — правая нога,
     * низ-лево — левая нога, верх-лево — левая рука.
     */
    val QUADRANT_LIMBS: List<Limb> = listOf(
        Limb.RIGHT_HAND,
        Limb.RIGHT_FOOT,
        Limb.LEFT_FOOT,
        Limb.LEFT_HAND,
    )

    /** 16 исходов: индекс = номер сектора обода (0 — сразу справа от 12 часов). */
    val moves: List<TwisterMove> = buildList {
        var index = 0
        for (limb in QUADRANT_LIMBS) {
            for (color in RING_COLORS) {
                add(TwisterMove(index = index++, limb = limb, color = color))
            }
        }
    }

    fun normalizeDegrees(degrees: Float): Float {
        val mod = degrees % 360f
        return if (mod < 0f) mod + 360f else mod
    }

    /**
     * Номер сектора обода (0..15), на который указывает стрелка.
     * [needleAngleDeg] — угол поворота стрелки по часовой стрелке от 12 часов.
     */
    fun sectorAtNeedle(needleAngleDeg: Float): Int {
        val angle = normalizeDegrees(needleAngleDeg)
        val raw = floor(angle / SWEEP_DEG).toInt()
        return ((raw % SECTOR_COUNT) + SECTOR_COUNT) % SECTOR_COUNT
    }

    /** Номер квадранта (0..3) под стрелкой. */
    fun quadrantAtNeedle(needleAngleDeg: Float): Int =
        floor(normalizeDegrees(needleAngleDeg) / QUADRANT_DEG)
            .toInt()
            .coerceIn(0, QUADRANT_COUNT - 1)

    /** Исход, на который указывает стрелка. */
    fun moveAtNeedle(needleAngleDeg: Float): TwisterMove = moves[sectorAtNeedle(needleAngleDeg)]

    /** Угол центра сектора по часовой стрелке от 12 часов. */
    fun sectorCenterDegrees(sectorIndex: Int): Float = (sectorIndex + 0.5f) * SWEEP_DEG

    /**
     * Целевой угол стрелки: текущий угол + [turns] полных оборотов + доводка до
     * сектора [sectorIndex]. [jitterSectorFraction] слегка смещает остановку от
     * центра сектора (доля ширины сектора, |jitter| <= 0.4), чтобы выпадение не
     * выглядело механически идеальным. Угол всегда растёт (стрелка идёт по часовой).
     */
    fun targetNeedleAngle(
        currentDeg: Float,
        sectorIndex: Int,
        turns: Int,
        jitterSectorFraction: Float = 0f,
    ): Float {
        require(sectorIndex in 0 until SECTOR_COUNT) { "sectorIndex=$sectorIndex" }
        require(turns >= 0) { "turns=$turns" }
        val jitter = jitterSectorFraction.coerceIn(-0.4f, 0.4f)
        val desired = normalizeDegrees(
            sectorCenterDegrees(sectorIndex) + jitter * SWEEP_DEG
        )
        val current = normalizeDegrees(currentDeg)
        val delta = normalizeDegrees(desired - current)
        return currentDeg + turns * 360f + delta
    }
}

/** Тексты для озвучки. */
object Phrases {
    fun spoken(move: TwisterMove): String =
        "Выпало: ${move.limb.displayName.lowercase()}, ${move.color.lowerName}."
}
