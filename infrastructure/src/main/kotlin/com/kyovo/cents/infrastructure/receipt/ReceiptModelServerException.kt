package com.kyovo.cents.infrastructure.receipt

import java.io.IOException

class ReceiptModelServerException(val statusCode: Int) :
    IOException("The server answered $statusCode when the receipt model was asked for")
