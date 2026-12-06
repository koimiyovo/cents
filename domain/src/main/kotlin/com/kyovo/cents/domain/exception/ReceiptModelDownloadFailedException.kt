package com.kyovo.cents.domain.exception

class ReceiptModelDownloadFailedException(cause: Throwable) :
    RuntimeException("The on-device model that reads receipts could not be downloaded", cause)
