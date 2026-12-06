package com.kyovo.cents.ui.transaction

import android.content.Context
import android.net.ConnectivityManager
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withLink
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.kyovo.cents.R
import com.kyovo.cents.ui.common.SubmitButton
import com.kyovo.cents.ui.home.AccountsPalette
import com.kyovo.cents.ui.home.DialogCancelButton

private const val GEMMA_TERMS_URL = "https://ai.google.dev/gemma/terms"
private const val GEMMA_PROHIBITED_USE_URL = "https://ai.google.dev/gemma/prohibited_use_policy"

@Composable
internal fun ReceiptModelDialog(
    palette: AccountsPalette,
    status: ReceiptScanStatus,
    onDownload: () -> Unit,
    onDismiss: () -> Unit
)
{
    val context = LocalContext.current
    val isOnMeteredNetwork = remember { context.isOnMeteredNetwork() }

    Dialog(onDismissRequest = onDismiss)
    {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(28.dp))
                .background(palette.background)
                .padding(24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        )
        {
            Text(
                text = stringResource(R.string.receipt_model_title),
                color = palette.textPrimary,
                fontSize = 22.sp,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = stringResource(R.string.receipt_model_body),
                color = palette.textSecondary,
                fontSize = 14.sp
            )
            if (isOnMeteredNetwork)
            {
                Text(text = stringResource(R.string.receipt_model_metered), color = palette.iconToneGold, fontSize = 14.sp)
            }
            if (status == ReceiptScanStatus.MODEL_DOWNLOAD_FAILED)
            {
                Text(text = stringResource(R.string.receipt_model_failed), color = palette.error, fontSize = 14.sp)
            }
            GemmaLicenceLinks(palette)
            Column(verticalArrangement = Arrangement.spacedBy(8.dp))
            {
                SubmitButton(
                    palette,
                    stringResource(
                        if (status == ReceiptScanStatus.MODEL_DOWNLOAD_FAILED) R.string.receipt_model_retry
                        else R.string.receipt_model_download
                    ),
                    onDownload
                )
                DialogCancelButton(palette, onDismiss)
            }
        }
    }
}

@Composable
private fun GemmaLicenceLinks(palette: AccountsPalette)
{
    val label = stringResource(R.string.receipt_model_licence)
    val terms = stringResource(R.string.receipt_model_terms)
    val policy = stringResource(R.string.receipt_model_policy)
    val text = buildAnnotatedString {
        append("$label ")
        withLink(LinkAnnotation.Url(GEMMA_TERMS_URL)) { append(terms) }
        append(" · ")
        withLink(LinkAnnotation.Url(GEMMA_PROHIBITED_USE_URL)) { append(policy) }
    }
    Text(text = text, color = palette.textMuted, fontSize = 12.sp)
}

private fun Context.isOnMeteredNetwork(): Boolean
{
    val connectivity = getSystemService(ConnectivityManager::class.java)
    return connectivity.isActiveNetworkMetered
}
