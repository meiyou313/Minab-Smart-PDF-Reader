package com.minab.smartpdf.domain.model

import kotlinx.serialization.Serializable

@Serializable
enum class ThemeMode {
    SYSTEM,
    LIGHT,
    DARK,
    AMOLED,
    SEPIA
}

@Serializable
enum class AccentPalette {
    INDIGO_SCHOLAR,
    EMERALD_TEAL,
    AMBER_PAPER,
    CRIMSON_INK,
    SLATE_MONO
}

@Serializable
enum class AppLanguage(val tag: String, val isRtl: Boolean) {
    FA("fa", true),
    EN("en", false),
    AR("ar", true)
}

@Serializable
enum class FlashcardRating(val quality: Int) {
    AGAIN(1),
    HARD(2),
    GOOD(4),
    EASY(5)
}

@Serializable
data class AppSettings(
    val hasCompletedOnboarding: Boolean = false,
    val hasAcceptedExternalAiDisclosure: Boolean = false,
    val appLanguage: AppLanguage = AppLanguage.FA,
    val aiOutputLanguage: AppLanguage = AppLanguage.FA,
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val useDynamicColor: Boolean = true,
    val accentPalette: AccentPalette = AccentPalette.INDIGO_SCHOLAR,
    val fontScale: Float = 1.0f,
    val aiResponseFontScale: Float = 1.0f,
    val hapticFeedback: Boolean = true,
    val defaultScrollMode: PdfScrollMode = PdfScrollMode.VERTICAL,
    val defaultColorFilter: PdfColorFilter = PdfColorFilter.NORMAL,
    val defaultZoomMode: PdfZoomMode = PdfZoomMode.FIT_WIDTH,
    val defaultRenderEngine: PdfRenderEngine = PdfRenderEngine.SMART_PDFJS,
    val keepScreenOn: Boolean = true,
    val lockOrientation: Boolean = false,
    val volumeKeysPaging: Boolean = false,
    val autoHideToolbar: Boolean = true,
    val readerBrightness: Float = -1f, // -1f means system default
    val defaultDifficulty: DifficultyLevel = DifficultyLevel.MEDIUM,
    val defaultResponseLength: ResponseLength = ResponseLength.MEDIUM,
    val contextScope: ContextScope = ContextScope.SURROUNDING_PARAGRAPH,
    val enableAiCache: Boolean = true,
    val enableFallbackProvider: Boolean = true,
    val enableStreaming: Boolean = true,
    val proxyConfig: ProxyConfig = ProxyConfig(),
    val monthlyInputTokens: Long = 0L,
    val monthlyOutputTokens: Long = 0L,
    val tokenMonthKey: String = "",
    val autoCheckUpdates: Boolean = true
)

data class Flashcard(
    val id: Long = 0,
    val documentUri: String,
    val deckName: String,
    val front: String,
    val back: String,
    val pageNumber: Int,
    val easeFactor: Float = 2.5f,
    val intervalDays: Int = 0,
    val repetitions: Int = 0,
    val nextReviewAt: Long = 0L,
    val createdAt: Long = System.currentTimeMillis()
)
