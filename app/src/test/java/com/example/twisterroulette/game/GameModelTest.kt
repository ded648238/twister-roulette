package com.example.twisterroulette.game

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class GameModelTest {

    @Test
    fun moves_contain16UniqueCombinationsInSpinnerOrder() {
        val moves = WheelMath.moves
        assertEquals(16, moves.size)
        assertEquals((0 until 16).toList(), moves.map { it.index })

        val combos = moves.map { it.limb to it.color }
        assertEquals(16, combos.toSet().size)

        TwisterColor.entries.forEach { color ->
            assertEquals(4, moves.count { it.color == color })
        }
        Limb.entries.forEach { limb ->
            assertEquals(4, moves.count { it.limb == limb })
        }

        // Порядок как на классическом спиннере: верх-право — правая рука,
        // низ-право — правая нога, низ-лево — левая нога, верх-лево — левая рука.
        assertEquals(Limb.RIGHT_HAND, moves[0].limb)
        assertEquals(TwisterColor.RED, moves[0].color)
        assertEquals(TwisterColor.BLUE, moves[3].color)
        assertEquals(Limb.RIGHT_FOOT, moves[4].limb)
        assertEquals(Limb.LEFT_FOOT, moves[8].limb)
        assertEquals(Limb.LEFT_HAND, moves[12].limb)
        assertEquals(TwisterColor.BLUE, moves[15].color)
    }

    @Test
    fun moves_areGroupedByQuadrantLimbFourInARow() {
        assertEquals(
            listOf(Limb.RIGHT_HAND, Limb.RIGHT_FOOT, Limb.LEFT_FOOT, Limb.LEFT_HAND),
            WheelMath.QUADRANT_LIMBS,
        )
        assertEquals(
            listOf(
                TwisterColor.RED,
                TwisterColor.YELLOW,
                TwisterColor.GREEN,
                TwisterColor.BLUE,
            ),
            WheelMath.RING_COLORS,
        )
        for (quadrant in 0 until WheelMath.QUADRANT_COUNT) {
            val slice = WheelMath.moves.subList(
                quadrant * WheelMath.SECTORS_PER_QUADRANT,
                (quadrant + 1) * WheelMath.SECTORS_PER_QUADRANT,
            )
            assertEquals(1, slice.map { it.limb }.toSet().size)
            assertEquals(WheelMath.QUADRANT_LIMBS[quadrant], slice.first().limb)
            assertEquals(WheelMath.RING_COLORS, slice.map { it.color })
        }
    }

    @Test
    fun normalizeDegrees_handlesNegativeAndLargeAngles() {
        assertEquals(0f, WheelMath.normalizeDegrees(0f), 0.001f)
        assertEquals(350f, WheelMath.normalizeDegrees(-10f), 0.001f)
        assertEquals(10f, WheelMath.normalizeDegrees(370f), 0.001f)
        assertEquals(45f, WheelMath.normalizeDegrees(3600f + 45f), 0.001f)
        assertEquals(315f, WheelMath.normalizeDegrees(-360f - 45f), 0.001f)
    }

    @Test
    fun sectorAtNeedle_zeroAngleIsFirstSectorJustRightOfTop() {
        assertEquals(0, WheelMath.sectorAtNeedle(0f))
        assertEquals(0, WheelMath.sectorAtNeedle(360f))
        assertEquals(0, WheelMath.sectorAtNeedle(-360f))
        assertEquals(0, WheelMath.sectorAtNeedle(720f))
        // Чуть левее 12 часов — последний сектор (верх-лево, синий).
        assertEquals(15, WheelMath.sectorAtNeedle(-0.01f))
    }

    @Test
    fun sectorAtNeedle_knownAngles() {
        val sweep = WheelMath.SWEEP_DEG
        assertEquals(22.5f, sweep, 0.0001f)
        assertEquals(0, WheelMath.sectorAtNeedle(sweep - 0.01f))
        assertEquals(1, WheelMath.sectorAtNeedle(sweep))
        assertEquals(1, WheelMath.sectorAtNeedle(sweep + 0.01f))
        assertEquals(2, WheelMath.sectorAtNeedle(2f * sweep))
        assertEquals(4, WheelMath.sectorAtNeedle(90f))
        assertEquals(8, WheelMath.sectorAtNeedle(180f))
        assertEquals(12, WheelMath.sectorAtNeedle(270f))
        assertEquals(15, WheelMath.sectorAtNeedle(360f - 0.01f))
        assertEquals(15, WheelMath.sectorAtNeedle(-sweep + 0.01f))
        assertEquals(0, WheelMath.sectorAtNeedle(360f))
    }

    @Test
    fun sectorAtNeedle_coversAllSectorsAndIsStableInsideSector() {
        val sweep = WheelMath.SWEEP_DEG
        for (index in 0 until WheelMath.SECTOR_COUNT) {
            val center = WheelMath.sectorCenterDegrees(index)
            for (offset in listOf(-0.45f, -0.2f, 0f, 0.2f, 0.45f)) {
                for (turn in -2..2) {
                    val angle = center + offset * sweep + turn * 360f
                    assertEquals(
                        "index=$index offset=$offset angle=$angle",
                        index,
                        WheelMath.sectorAtNeedle(angle),
                    )
                }
            }
        }
    }

    @Test
    fun quadrantAtNeedle_matchesLimbOrderClockwiseFromTopRight() {
        assertEquals(0, WheelMath.quadrantAtNeedle(0f))
        assertEquals(0, WheelMath.quadrantAtNeedle(89.9f))
        assertEquals(1, WheelMath.quadrantAtNeedle(90f))
        assertEquals(1, WheelMath.quadrantAtNeedle(135f))
        assertEquals(2, WheelMath.quadrantAtNeedle(180f))
        assertEquals(3, WheelMath.quadrantAtNeedle(270f))
        assertEquals(3, WheelMath.quadrantAtNeedle(359.9f))
        assertEquals(0, WheelMath.quadrantAtNeedle(360f))
        assertEquals(3, WheelMath.quadrantAtNeedle(-90f))

        for (angle in listOf(0f, 11.25f, 45f, 100f, 179f, 200f, 280f, 350f)) {
            val quadrant = WheelMath.quadrantAtNeedle(angle)
            val move = WheelMath.moveAtNeedle(angle)
            assertEquals(WheelMath.QUADRANT_LIMBS[quadrant], move.limb)
            assertEquals(WheelMath.moves[WheelMath.sectorAtNeedle(angle)], move)
            assertEquals(quadrant, move.index / WheelMath.SECTORS_PER_QUADRANT)
        }
    }

    @Test
    fun targetNeedleAngle_landsExactlyOnRequestedSector() {
        val currents = listOf(0f, 5.5f, 11.25f, 123.4f, 337.5f, 359.9f, 720f, -17f)
        val jitters = listOf(-0.3f, -0.15f, 0f, 0.15f, 0.3f)
        for (index in 0 until WheelMath.SECTOR_COUNT) {
            for (current in currents) {
                for (turns in 0..8) {
                    for (jitter in jitters) {
                        val target = WheelMath.targetNeedleAngle(current, index, turns, jitter)
                        val landed = WheelMath.sectorAtNeedle(WheelMath.normalizeDegrees(target))
                        assertEquals(
                            "index=$index current=$current turns=$turns jitter=$jitter target=$target",
                            index,
                            landed,
                        )
                        assertEquals(WheelMath.moves[index], WheelMath.moveAtNeedle(target))
                    }
                }
            }
        }
    }

    @Test
    fun targetNeedleAngle_alwaysSpinsClockwiseAtLeastRequestedTurns() {
        val currents = listOf(0f, 12.3f, 200f, 337.5f, 359.99f)
        for (index in 0 until WheelMath.SECTOR_COUNT) {
            for (current in currents) {
                for (turns in 1..8) {
                    val target = WheelMath.targetNeedleAngle(current, index, turns, jitterSectorFraction = 0.2f)
                    assertTrue(
                        "Должно быть не меньше $turns оборотов: current=$current target=$target",
                        target - current >= turns * 360f - 0.01f,
                    )
                    assertTrue("Стрелка идёт только вперёд: current=$current target=$target", target > current)
                }
            }
        }
    }

    @Test
    fun targetNeedleAngle_clampsExcessiveJitterInsideSector() {
        for (jitter in listOf(-10f, -1f, 1f, 10f)) {
            for (index in 0 until WheelMath.SECTOR_COUNT) {
                val target = WheelMath.targetNeedleAngle(0f, index, 6, jitter)
                val finalAngle = WheelMath.normalizeDegrees(target)
                assertEquals(index, WheelMath.sectorAtNeedle(finalAngle))
                val center = WheelMath.sectorCenterDegrees(index)
                assertTrue(
                    "index=$index jitter=$jitter",
                    angularDiff(finalAngle, center) <= 0.4f * WheelMath.SWEEP_DEG + 0.01f,
                )
            }
        }
    }

    @Test
    fun targetNeedleAngle_rejectsInvalidArguments() {
        val badIndex = runCatching { WheelMath.targetNeedleAngle(0f, 16, 6) }.isFailure
        val negativeIndex = runCatching { WheelMath.targetNeedleAngle(0f, -1, 6) }.isFailure
        val badTurns = runCatching { WheelMath.targetNeedleAngle(0f, 0, -1) }.isFailure
        assertTrue(badIndex)
        assertTrue(negativeIndex)
        assertTrue(badTurns)
    }

    @Test
    fun moveAtNeedle_jitteredStopReturnsRequestedMove() {
        for (index in 0 until WheelMath.SECTOR_COUNT) {
            assertEquals(WheelMath.moves[index], WheelMath.moveAtNeedle(WheelMath.sectorCenterDegrees(index)))
            for (step in -4..4) {
                val jitter = step / 10f
                for (current in listOf(0f, 123.4f, 337.5f)) {
                    val target = WheelMath.targetNeedleAngle(current, index, 7, jitter)
                    val finalAngle = WheelMath.normalizeDegrees(target)
                    assertEquals(
                        "index=$index jitter=$jitter current=$current",
                        WheelMath.moves[index],
                        WheelMath.moveAtNeedle(finalAngle),
                    )
                    val center = WheelMath.sectorCenterDegrees(index)
                    assertTrue(
                        "index=$index jitter=$jitter current=$current",
                        angularDiff(finalAngle, center) < WheelMath.SWEEP_DEG / 2f,
                    )
                }
            }
        }
    }

    @Test
    fun spokenPhrase_matchesTwisterCallout() {
        val leftFootYellow = WheelMath.moves.first {
            it.limb == Limb.LEFT_FOOT && it.color == TwisterColor.YELLOW
        }
        assertEquals("Выпало: левая нога, жёлтый.", Phrases.spoken(leftFootYellow))

        val rightHandBlue = WheelMath.moves.first {
            it.limb == Limb.RIGHT_HAND && it.color == TwisterColor.BLUE
        }
        assertEquals("Выпало: правая рука, синий.", Phrases.spoken(rightHandBlue))

        val leftHandRed = TwisterMove(0, Limb.LEFT_HAND, TwisterColor.RED)
        assertEquals("Выпало: левая рука, красный.", Phrases.spoken(leftHandRed))
    }

    @Test
    fun shortTitle_usesReadableFormat() {
        val move = TwisterMove(0, Limb.RIGHT_FOOT, TwisterColor.GREEN)
        assertEquals("Правая нога · зелёный", move.shortTitle)
        assertEquals("Правая", Limb.RIGHT_FOOT.sideWord)
        assertEquals("нога", Limb.RIGHT_FOOT.kindWord)
        assertEquals("Левая", Limb.LEFT_HAND.sideWord)
        assertEquals("рука", Limb.LEFT_HAND.kindWord)
    }

    private fun angularDiff(a: Float, b: Float): Float {
        val d = WheelMath.normalizeDegrees(a - b)
        return if (d > 180f) 360f - d else d
    }
}
