package com.kyovo.cents.domain.exception

open class ReceiptReaderUnavailableException(cause: Throwable?) :
    IllegalStateException("The on-device model that reads receipts is not available", cause)
