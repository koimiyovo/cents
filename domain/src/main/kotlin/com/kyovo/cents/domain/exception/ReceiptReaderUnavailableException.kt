package com.kyovo.cents.domain.exception

class ReceiptReaderUnavailableException(cause: Throwable?) :
    IllegalStateException("The on-device model that reads receipts is not available", cause)
