package com.kyovo.cents.domain.model

import java.math.BigDecimal
import java.time.LocalDate

data class ReceiptDraft(
    val merchant: String?,
    val date: LocalDate?,
    val total: BigDecimal?
)
