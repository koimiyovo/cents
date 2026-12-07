package com.kyovo.cents.ui.transaction

import com.kyovo.cents.domain.exception.AccountNotFoundException
import com.kyovo.cents.domain.exception.CannotRecordTransactionOnArchivedAccountException
import com.kyovo.cents.domain.exception.CannotUpdateInitialDepositException
import com.kyovo.cents.domain.exception.CannotUpdateTransferException
import com.kyovo.cents.domain.exception.ExchangeRateUnavailableException
import com.kyovo.cents.domain.exception.InvalidTransferDestinationAmountException
import com.kyovo.cents.domain.exception.ProjectNotFoundException
import com.kyovo.cents.domain.exception.TransactionNotFoundException
import com.kyovo.cents.domain.exception.TransferToSameAccountException

internal fun submitFailureCausedBy(exception: Exception): SubmitFailure?
{
    return when (exception)
    {
        is AccountNotFoundException -> SubmitFailure.ACCOUNT_NOT_FOUND
        is CannotRecordTransactionOnArchivedAccountException -> SubmitFailure.ARCHIVED_ACCOUNT
        is ExchangeRateUnavailableException -> SubmitFailure.RATE_UNAVAILABLE
        is TransferToSameAccountException -> SubmitFailure.SAME_ACCOUNT
        is ProjectNotFoundException -> SubmitFailure.PROJECT_NOT_FOUND
        is InvalidTransferDestinationAmountException,
        is TransactionNotFoundException,
        is CannotUpdateInitialDepositException,
        is CannotUpdateTransferException -> SubmitFailure.TRANSACTION_UNAVAILABLE

        else -> null
    }
}
