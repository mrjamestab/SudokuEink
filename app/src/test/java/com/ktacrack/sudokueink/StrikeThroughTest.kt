package com.ktacrack.sudokueink

import androidx.compose.ui.geometry.Offset
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class StrikeThroughTest {
    @Test
    fun acceptsLineAcrossCenterInEitherDirection() {
        val line = listOf(Offset(0.13f, 0.47f), Offset(0.46f, 0.49f), Offset(0.87f, 0.52f))
        assertTrue(isStrikeThrough(listOf(line)))
        assertTrue(isStrikeThrough(listOf(line.reversed())))
    }

    @Test
    fun acceptsTwoDiagonalsCrossingOverTheDigit() {
        val right = listOf(Offset(0.25f, 0.22f), Offset(0.5f, 0.49f), Offset(0.75f, 0.77f))
        val left = listOf(Offset(0.77f, 0.23f), Offset(0.49f, 0.49f), Offset(0.23f, 0.75f))
        assertTrue(isStrikeThrough(listOf(right, left)))
    }

    @Test
    fun acceptsWideDiagonalAndRejectsOffCenterLine() {
        assertTrue(isStrikeThrough(listOf(listOf(Offset(0.11f, 0.81f), Offset(0.90f, 0.20f)))))
        assertFalse(isStrikeThrough(listOf(listOf(Offset(0.1f, 0.18f), Offset(0.9f, 0.20f)))))
    }

    @Test
    fun leavesWrittenDigitsForTheRecognizer() {
        val one = listOf(Offset(0.49f, 0.15f), Offset(0.51f, 0.85f))
        val seven = listOf(Offset(0.18f, 0.2f), Offset(0.81f, 0.2f), Offset(0.4f, 0.84f))
        val sevenBar = listOf(Offset(0.33f, 0.49f), Offset(0.72f, 0.49f))
        val four = listOf(Offset(0.55f, 0.2f), Offset(0.23f, 0.54f), Offset(0.78f, 0.54f))
        assertFalse(isStrikeThrough(listOf(one)))
        assertFalse(isStrikeThrough(listOf(seven, sevenBar)))
        assertFalse(isStrikeThrough(listOf(four, one)))
        assertFalse(isStrikeThrough(listOf(listOf(Offset(0.4f, 0.5f), Offset(0.6f, 0.5f)))))
    }
}
