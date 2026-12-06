package com.kyovo.cents.infrastructure.receipt

import java.io.IOException

class ReceiptModelCorruptedException : IOException("The downloaded receipt model does not match its checksum")
