package com.github.soundpod.service

import com.github.soundpod.models.Lyrics
import com.github.soundpod.models.LyricsTranslation
import com.google.android.gms.tasks.Task
import com.google.mlkit.common.model.DownloadConditions
import com.google.mlkit.nl.languageid.LanguageIdentification
import com.google.mlkit.nl.translate.TranslateLanguage
import com.google.mlkit.nl.translate.Translation
import com.google.mlkit.nl.translate.TranslatorOptions
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import kotlinx.coroutines.suspendCancellableCoroutine

data class LyricsTranslationLanguage(
    val code: String,
    val label: String
)

sealed interface LyricsTranslationStatus {
    data object Idle : LyricsTranslationStatus
    data object DownloadingModel : LyricsTranslationStatus
    data object Translating : LyricsTranslationStatus
    data object Translated : LyricsTranslationStatus
    data class Error(val message: String? = null) : LyricsTranslationStatus
}

object LyricsTranslationManager {
    val supportedLanguages = listOf(
        LyricsTranslationLanguage(TranslateLanguage.SPANISH, "Español"),
        LyricsTranslationLanguage(TranslateLanguage.ENGLISH, "English"),
        LyricsTranslationLanguage(TranslateLanguage.PORTUGUESE, "Português"),
        LyricsTranslationLanguage(TranslateLanguage.FRENCH, "Français"),
        LyricsTranslationLanguage(TranslateLanguage.ITALIAN, "Italiano"),
        LyricsTranslationLanguage(TranslateLanguage.GERMAN, "Deutsch"),
    )

    private val timestampRegex = "(\\[(\\d{2,}):(\\d{2})(?:\\.(\\d{1,3}))?])".toRegex()

    suspend fun translate(
        songId: String,
        lyrics: Lyrics,
        targetLanguage: LyricsTranslationLanguage,
        onStatusChange: (LyricsTranslationStatus) -> Unit = {}
    ): LyricsTranslation = withContext(Dispatchers.IO) {
        val sourceText = lyrics.synced?.takeIf { it.isNotBlank() }
            ?: lyrics.fixed?.takeIf { it.isNotBlank() }
            ?: error("No lyrics available")

        val sourceLanguage = detectSourceLanguage(sourceText, targetLanguage.code)

        if (sourceLanguage == targetLanguage.code) {
            return@withContext LyricsTranslation(
                songId = songId,
                languageCode = targetLanguage.code,
                fixedTranslated = lyrics.fixed,
                syncedTranslated = lyrics.synced
            )
        }

        val options = TranslatorOptions.Builder()
            .setSourceLanguage(sourceLanguage)
            .setTargetLanguage(targetLanguage.code)
            .build()

        val translator = Translation.getClient(options)
        try {
            val conditions = DownloadConditions.Builder().build()
            onStatusChange(LyricsTranslationStatus.DownloadingModel)
            translator.downloadModelIfNeeded(conditions).await()

            onStatusChange(LyricsTranslationStatus.Translating)
            LyricsTranslation(
                songId = songId,
                languageCode = targetLanguage.code,
                fixedTranslated = lyrics.fixed?.takeIf { it.isNotBlank() }?.let { fixed ->
                    translator.translatePreservingParagraphs(fixed)
                },
                syncedTranslated = lyrics.synced?.takeIf { it.isNotBlank() }?.let { synced ->
                    translator.translateLrc(synced)
                }
            )
        } finally {
            translator.close()
        }
    }

    private suspend fun detectSourceLanguage(text: String, targetLanguage: String): String {
        val identifier = LanguageIdentification.getClient()
        return try {
            val sample = stripLrcTimestamps(text)
                .lineSequence()
                .filter { it.isNotBlank() }
                .take(12)
                .joinToString(" ")
                .take(1000)

            val tag = identifier.identifyLanguage(sample).await()
            TranslateLanguage.fromLanguageTag(tag)
                ?: fallbackSourceLanguage(targetLanguage)
        } catch (_: Exception) {
            fallbackSourceLanguage(targetLanguage)
        } finally {
            identifier.close()
        }
    }

    private fun fallbackSourceLanguage(targetLanguage: String): String {
        return if (targetLanguage == TranslateLanguage.ENGLISH) {
            TranslateLanguage.SPANISH
        } else {
            TranslateLanguage.ENGLISH
        }
    }

    private suspend fun com.google.mlkit.nl.translate.Translator.translatePreservingParagraphs(
        text: String
    ): String {
        val translatedLines = mutableListOf<String>()
        text.lineSequence().forEach { line ->
            translatedLines += if (line.isBlank()) line else translate(line).await()
        }
        return translatedLines.joinToString("\n")
    }

    private suspend fun com.google.mlkit.nl.translate.Translator.translateLrc(
        lrc: String
    ): String {
        val translatedLines = mutableListOf<String>()
        lrc.lineSequence().forEach { line ->
            val timestamps = timestampRegex.findAll(line).map { it.value }.toList()
            val lyricText = timestampRegex.replace(line, "").trim()

            translatedLines += when {
                timestamps.isEmpty() -> line
                lyricText.isBlank() -> timestamps.joinToString("")
                else -> timestamps.joinToString("") + " " + translate(lyricText).await()
            }
        }
        return translatedLines.joinToString("\n")
    }

    private fun stripLrcTimestamps(text: String): String {
        return timestampRegex.replace(text, "")
    }
}

private suspend fun <T> Task<T>.await(): T = suspendCancellableCoroutine { continuation ->
    addOnSuccessListener { result ->
        continuation.resume(result)
    }
    addOnFailureListener { exception ->
        continuation.resumeWithException(exception)
    }
    addOnCanceledListener {
        continuation.cancel()
    }
}
