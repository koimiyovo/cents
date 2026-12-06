package com.kyovo.cents.infrastructure.receipt

interface ReceiptTextSource
{
    suspend fun textOf(imageUri: String): String
}
