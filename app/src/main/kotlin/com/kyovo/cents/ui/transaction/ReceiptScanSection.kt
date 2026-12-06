package com.kyovo.cents.ui.transaction

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kyovo.cents.R
import com.kyovo.cents.ui.common.OutlinedFormButton
import com.kyovo.cents.ui.home.AccountsPalette

@Composable
internal fun ReceiptScanSection(
    palette: AccountsPalette,
    status: ReceiptScanStatus,
    onPictureChosen: (String) -> Unit
)
{
    val pickPicture = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { picture ->
        if (picture != null) onPictureChosen(picture.toString())
    }
    val imagesOnly = PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)

    Column(verticalArrangement = Arrangement.spacedBy(8.dp))
    {
        if (status == ReceiptScanStatus.READING)
        {
            ReadingReceipt(palette)
        }
        else
        {
            OutlinedFormButton(palette, stringResource(R.string.receipt_scan_button)) { pickPicture.launch(imagesOnly) }
        }
        ReceiptScanFailure(palette, status)
    }
}

@Composable
private fun ReadingReceipt(palette: AccountsPalette)
{
    Row(
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically
    )
    {
        CircularProgressIndicator(modifier = Modifier.size(20.dp), color = palette.iconToneGreen, strokeWidth = 2.dp)
        Text(
            text = stringResource(R.string.receipt_scan_reading),
            color = palette.textMuted,
            fontSize = 13.sp
        )
    }
}

@Composable
private fun ReceiptScanFailure(palette: AccountsPalette, status: ReceiptScanStatus)
{
    val message = when (status)
    {
        ReceiptScanStatus.NOT_READABLE -> R.string.receipt_scan_not_readable
        ReceiptScanStatus.UNAVAILABLE -> R.string.receipt_scan_unavailable
        ReceiptScanStatus.IDLE, ReceiptScanStatus.READING,
        ReceiptScanStatus.MODEL_MISSING, ReceiptScanStatus.DOWNLOADING_MODEL, ReceiptScanStatus.MODEL_DOWNLOAD_FAILED -> return
    }
    Text(text = stringResource(message), color = palette.error, fontSize = 13.sp)
}
