package com.kyovo.cents.infrastructure.receipt

import android.content.Context
import android.net.Uri
import com.google.android.gms.tasks.Task
import com.google.mlkit.common.MlKitException
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.Text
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
    private val layout = ReceiptTextLayout()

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
            return layoutOf(recognizer.process(image).await())
        }
    }

    private fun layoutOf(recognized: Text): String
    {
        val pieces = recognized.textBlocks
            .flatMap { block -> block.lines }
            .mapNotNull { line -> positionedTextOf(line) }
        if (pieces.isEmpty()) return recognized.text
        return layout.textOf(pieces)
    }

    private fun positionedTextOf(line: Text.Line): PositionedText?
    {
        val box = line.boundingBox ?: return null
        return PositionedText(line.text, box.left, box.top, box.bottom)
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
