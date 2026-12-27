package com.openjarvis.next.vision

import android.content.Context
import android.net.Uri
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import com.openjarvis.next.data.JarvisSettings
import com.openjarvis.next.llm.CloudLlmClient
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume

/**
 * On-device ML Kit OCR + screen text summarization engine.
 */
class ScreenAnalyzer(
    private val context: Context,
    private val cloudLlmClient: CloudLlmClient
) {
    private val recognizer = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)

    suspend fun extractTextFromImage(uri: Uri): String = suspendCancellableCoroutine { cont ->
        val image = runCatching { InputImage.fromFilePath(context, uri) }.getOrNull()
        if (image == null) {
            cont.resume("")
            return@suspendCancellableCoroutine
        }
        recognizer.process(image)
            .addOnSuccessListener { result ->
                if (cont.isActive) cont.resume(result.text.trim())
            }
            .addOnFailureListener {
                if (cont.isActive) cont.resume("")
            }
    }

    suspend fun summarizeText(text: String, settings: JarvisSettings): String {
        if (text.isBlank()) return "No text found to summarize."
        return cloudLlmClient.summarizeText(
            text = text,
            settings = settings,
            instruction = "Summarize the screen or document text clearly in 3-5 short bullet points."
        )
    }
}
