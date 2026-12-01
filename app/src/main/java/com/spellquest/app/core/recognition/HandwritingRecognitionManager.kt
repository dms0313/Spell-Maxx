package com.spellquest.app.core.recognition

import com.google.mlkit.common.model.DownloadConditions
import com.google.mlkit.common.model.RemoteModelManager
import com.google.mlkit.vision.digitalink.recognition.DigitalInkRecognition
import com.google.mlkit.vision.digitalink.recognition.DigitalInkRecognitionModel
import com.google.mlkit.vision.digitalink.recognition.DigitalInkRecognitionModelIdentifier
import com.google.mlkit.vision.digitalink.recognition.DigitalInkRecognizer
import com.google.mlkit.vision.digitalink.recognition.DigitalInkRecognizerOptions
import com.google.mlkit.vision.digitalink.recognition.Ink
import com.google.mlkit.vision.digitalink.recognition.RecognitionContext
import com.google.mlkit.vision.digitalink.recognition.WritingArea
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext

class HandwritingRecognitionManager : InkReader, AutoCloseable {
    private val model by lazy {
        val id = requireNotNull(DigitalInkRecognitionModelIdentifier.fromLanguageTag("en-US"))
        DigitalInkRecognitionModel.builder(id).build()
    }
    private val models by lazy { RemoteModelManager.getInstance() }
    private var client: DigitalInkRecognizer? = null
    private val changes = MutableStateFlow(ModelStatus.CHECKING)
    val status = changes.asStateFlow()
    private val update = Mutex()

    suspend fun check() = update.withLock {
        try {
            changes.value = if (models.isModelDownloaded(model).await()) ModelStatus.READY else ModelStatus.MISSING
        } catch (e: CancellationException) { throw e }
        catch (_: Exception) { changes.value = ModelStatus.UNAVAILABLE }
    }

    suspend fun download() = update.withLock {
        changes.value = ModelStatus.DOWNLOADING
        try {
            models.download(model, DownloadConditions.Builder().build()).await()
            changes.value = ModelStatus.READY
        } catch (e: CancellationException) { throw e }
        catch (_: Exception) { changes.value = ModelStatus.UNAVAILABLE }
    }

    override suspend fun read(document: InkDocument): Reading {
        if (status.value != ModelStatus.READY) return Reading.Retry("Download handwriting first, or use the keyboard.")
        if (!document.hasInk) return Reading.Retry("Write something first.")
        val pages = document.pages.dropLastWhile { it.strokes.isEmpty() }
        if (pages.any { it.strokes.isEmpty() }) return Reading.Retry("There’s an empty ${if (document.cells) "letter cell" else "line"} in your writing.")
        return try {
            val recognizer = client ?: DigitalInkRecognition.getClient(
                DigitalInkRecognizerOptions.builder(model).build()
            ).also { client = it }
            val groups = pages.map { page ->
                val ink = withContext(Dispatchers.Default) {
                    val ink = Ink.builder()
                    page.strokes.forEach { stroke ->
                        val builder = Ink.Stroke.builder()
                        stroke.points.forEach { builder.addPoint(Ink.Point.create(it.x, it.y, it.time)) }
                        ink.addStroke(builder.build())
                    }
                    ink.build()
                }
                val context = RecognitionContext.builder()
                    .setWritingArea(WritingArea(page.width, page.height)).build()
                recognizer.recognize(ink, context).await().candidates.map { it.text }
            }
            CandidateRanking.combine(groups, document.cells)
        } catch (e: CancellationException) { throw e }
        catch (_: Exception) { Reading.Retry("I couldn’t read that writing. Try again or type your answer.") }
    }

    override fun close() { client?.close(); client = null }
}

