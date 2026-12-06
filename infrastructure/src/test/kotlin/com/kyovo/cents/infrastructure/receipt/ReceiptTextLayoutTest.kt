package com.kyovo.cents.infrastructure.receipt

import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test

class ReceiptTextLayoutTest
{
    private val layout = ReceiptTextLayout()

    private fun piece(text: String, left: Int, top: Int, bottom: Int): PositionedText
    {
        return PositionedText(text, left, top, bottom)
    }

    @Test
    fun `given no text when laying out then the text is empty`()
    {
        // Given
        val pieces = emptyList<PositionedText>()

        // When
        val text = layout.textOf(pieces)

        // Then
        assertThat(text).isEmpty()
    }

    @Test
    fun `given a label and an amount at the same height when laying out then they are on the same line`()
    {
        // Given
        val pieces = listOf(piece("TOTAL EUR", 20, 400, 440), piece("9,10", 600, 402, 442))

        // When
        val text = layout.textOf(pieces)

        // Then
        assertThat(text).isEqualTo("TOTAL EUR 9,10")
    }

    @Test
    fun `given pieces in any order when laying out then a line reads from left to right`()
    {
        // Given
        val pieces = listOf(piece("9,10", 600, 400, 440), piece("TOTAL", 20, 400, 440), piece("EUR", 300, 400, 440))

        // When
        val text = layout.textOf(pieces)

        // Then
        assertThat(text).isEqualTo("TOTAL EUR 9,10")
    }

    @Test
    fun `given pieces at different heights when laying out then the lines read from top to bottom`()
    {
        // Given
        val pieces = listOf(piece("TOTAL", 20, 500, 540), piece("CARREFOUR", 20, 100, 140), piece("Pain", 20, 300, 340))

        // When
        val text = layout.textOf(pieces)

        // Then
        assertThat(text).isEqualTo("CARREFOUR\nPain\nTOTAL")
    }

    @Test
    fun `given a column of labels and a column of amounts when laying out then each label is followed by its amount`()
    {
        // Given
        val labels = listOf(piece("Pain", 20, 300, 340), piece("Lait", 20, 360, 400), piece("TOTAL EUR", 20, 500, 540))
        val amounts = listOf(piece("1,20", 600, 301, 341), piece("1,05", 600, 362, 402), piece("9,10", 600, 502, 542))

        // When
        val text = layout.textOf(labels + amounts)

        // Then
        assertThat(text).isEqualTo("Pain 1,20\nLait 1,05\nTOTAL EUR 9,10")
    }

    @Test
    fun `given a piece slightly lower than the next line starts when laying out then it stays on its own line`()
    {
        // Given
        val pieces = listOf(piece("Pain", 20, 300, 340), piece("Lait", 20, 345, 385))

        // When
        val text = layout.textOf(pieces)

        // Then
        assertThat(text).isEqualTo("Pain\nLait")
    }
}
