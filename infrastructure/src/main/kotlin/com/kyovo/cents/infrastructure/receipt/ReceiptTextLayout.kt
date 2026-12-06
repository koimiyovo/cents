package com.kyovo.cents.infrastructure.receipt

class ReceiptTextLayout
{
    fun textOf(pieces: List<PositionedText>): String
    {
        return rowsOf(pieces).joinToString("\n") { row -> lineOf(row) }
    }

    private fun rowsOf(pieces: List<PositionedText>): List<List<PositionedText>>
    {
        val rows = mutableListOf<MutableList<PositionedText>>()
        for (piece in pieces.sortedBy { it.centerY })
        {
            val currentRow = rows.lastOrNull()
            if (currentRow != null && currentRow.first().coversHeight(piece.centerY))
            {
                currentRow.add(piece)
            }
            else
            {
                rows.add(mutableListOf(piece))
            }
        }
        return rows
    }

    private fun lineOf(row: List<PositionedText>): String
    {
        return row.sortedBy { it.left }.joinToString(" ") { it.text }
    }
}
