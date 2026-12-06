package com.kyovo.cents.infrastructure.receipt

data class PositionedText(val text: String, val left: Int, val top: Int, val bottom: Int)
{
    val centerY: Int
        get() = (top + bottom) / 2

    fun coversHeight(y: Int): Boolean
    {
        return y in top..bottom
    }
}
