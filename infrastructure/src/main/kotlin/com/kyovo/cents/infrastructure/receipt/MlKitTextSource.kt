package com.kyovo.cents.infrastructure.receipt

import android.content.Context
import android.net.Uri
import com.google.android.gms.tasks.Task
import com.google.mlkit.common.MlKitException
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import com.kyovo.cents.domain.exception.ReceiptNotReadableException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import java.io.IOException
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

class MlKitTextSource(private val context: Context) : ReceiptTextSource
{
    override suspend fun textOf(imageUri: String): String
    {
        try
        {
            return recognize(loadImage(imageUri))
        }
        catch (failure: IOException)
        {
            throw ReceiptNotReadableException("The picture could not be opened", failure)
        }
        catch (failure: MlKitException)
        {
            throw ReceiptNotReadableException("The text of the picture could not be recognized", failure)
        }
    }

    private suspend fun loadImage(imageUri: String): InputImage
    {
        return withContext(Dispatchers.IO) { InputImage.fromFilePath(context, Uri.parse(imageUri)) }
    }

    private suspend fun recognize(image: InputImage): String
    {
        TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS).use { recognizer ->
            return recognizer.process(image).await().text
        }
    }

    private suspend fun <T> Task<T>.await(): T
    {
        return suspendCancellableCoroutine { continuation ->
            addOnSuccessListener { result -> continuation.resume(result) }
            addOnFailureListener { failure -> continuation.resumeWithException(failure) }
            addOnCanceledListener { continuation.cancel() }
        }
    }
}
