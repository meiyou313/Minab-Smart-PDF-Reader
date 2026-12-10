package com.minab.smartpdf.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey
import com.minab.smartpdf.domain.model.AiAction
import com.minab.smartpdf.domain.model.AiActionCategory
import com.minab.smartpdf.domain.model.AiModelInfo
import com.minab.smartpdf.domain.model.AiProviderConfig
import com.minab.smartpdf.domain.model.AiProviderType
import com.minab.smartpdf.domain.model.Flashcard
import com.minab.smartpdf.domain.model.PdfAiNote
import com.minab.smartpdf.domain.model.PdfBookmark
import com.minab.smartpdf.domain.model.PdfDocument
import com.minab.smartpdf.domain.model.PdfHighlight
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

@Entity(tableName = "documents")
data class PdfDocumentEntity(
    @PrimaryKey val uriString: String,
    val title: String,
    val fileSizeBytes: Long,
    val pageCount: Int,
    val lastPage: Int,
    val lastZoom: Float,
    val lastOpenedAt: Long,
    val folderName: String,
    val isFavorite: Boolean,
    val thumbnailPath: String?
) {
    fun toDomain() = PdfDocument(
        uriString = uriString,
        title = title,
        fileSizeBytes = fileSizeBytes,
        pageCount = pageCount,
        lastPage = lastPage,
        lastZoom = lastZoom,
        lastOpenedAt = lastOpenedAt,
        folderName = folderName,
        isFavorite = isFavorite,
        thumbnailPath = thumbnailPath
    )
}

fun PdfDocument.toEntity() = PdfDocumentEntity(
    uriString = uriString,
    title = title,
    fileSizeBytes = fileSizeBytes,
    pageCount = pageCount,
    lastPage = lastPage,
    lastZoom = lastZoom,
    lastOpenedAt = lastOpenedAt,
    folderName = folderName,
    isFavorite = isFavorite,
    thumbnailPath = thumbnailPath
)

@Entity(tableName = "bookmarks")
data class PdfBookmarkEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val documentUri: String,
    val pageNumber: Int,
    val label: String,
    val createdAt: Long
) {
    fun toDomain() = PdfBookmark(id, documentUri, pageNumber, label, createdAt)
}

fun PdfBookmark.toEntity() = PdfBookmarkEntity(id, documentUri, pageNumber, label, createdAt)

@Entity(tableName = "highlights")
data class PdfHighlightEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val documentUri: String,
    val pageNumber: Int,
    val selectedText: String,
    val colorHex: String,
    val rectsJson: String,
    val createdAt: Long
) {
    fun toDomain() = PdfHighlight(id, documentUri, pageNumber, selectedText, colorHex, rectsJson, createdAt)
}

fun PdfHighlight.toEntity() = PdfHighlightEntity(id, documentUri, pageNumber, selectedText, colorHex, rectsJson, createdAt)

@Entity(tableName = "ai_notes")
data class PdfAiNoteEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val documentUri: String,
    val pageNumber: Int,
    val quotedText: String,
    val actionTitle: String,
    val aiResponseMarkdown: String,
    val providerName: String,
    val modelId: String,
    val createdAt: Long
) {
    fun toDomain() = PdfAiNote(id, documentUri, pageNumber, quotedText, actionTitle, aiResponseMarkdown, providerName, modelId, createdAt)
}

fun PdfAiNote.toEntity() = PdfAiNoteEntity(id, documentUri, pageNumber, quotedText, actionTitle, aiResponseMarkdown, providerName, modelId, createdAt)

@Entity(tableName = "ai_cache")
data class AiCacheEntity(
    @PrimaryKey val cacheKey: String,
    val responseMarkdown: String,
    val providerName: String,
    val modelId: String,
    val createdAt: Long
)

@Entity(tableName = "flashcards")
data class FlashcardEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val documentUri: String,
    val deckName: String,
    val front: String,
    val back: String,
    val pageNumber: Int,
    val easeFactor: Float,
    val intervalDays: Int,
    val repetitions: Int,
    val nextReviewAt: Long,
    val createdAt: Long
) {
    fun toDomain() = Flashcard(id, documentUri, deckName, front, back, pageNumber, easeFactor, intervalDays, repetitions, nextReviewAt, createdAt)
}

fun Flashcard.toEntity() = FlashcardEntity(id, documentUri, deckName, front, back, pageNumber, easeFactor, intervalDays, repetitions, nextReviewAt, createdAt)

@Entity(tableName = "ai_providers")
data class AiProviderEntity(
    @PrimaryKey val id: String,
    val displayName: String,
    val type: String,
    val baseUrl: String,
    val encryptedKeysJson: String,
    val activeKeyIndex: Int,
    val selectedModel: String,
    val fastModel: String,
    val deepModel: String,
    val availableModelsJson: String,
    val isEnabled: Boolean,
    val isDefault: Boolean,
    val isFallback: Boolean,
    val priorityOrder: Int,
    val temperature: Float,
    val maxOutputTokens: Int,
    val thinkingBudget: Int,
    val isVerified: Boolean = false,
    val lastLatencyMs: Long = 0L
) {
    fun toDomain(json: Json): AiProviderConfig = AiProviderConfig(
        id = id,
        displayName = displayName,
        type = runCatching { AiProviderType.valueOf(type) }.getOrDefault(AiProviderType.CUSTOM_OPENAI),
        baseUrl = baseUrl,
        encryptedKeys = runCatching { json.decodeFromString<List<String>>(encryptedKeysJson) }.getOrDefault(emptyList()),
        activeKeyIndex = activeKeyIndex,
        selectedModel = selectedModel,
        fastModel = fastModel,
        deepModel = deepModel,
        availableModels = runCatching { json.decodeFromString<List<AiModelInfo>>(availableModelsJson) }.getOrDefault(emptyList()),
        isEnabled = isEnabled,
        isDefault = isDefault,
        isFallback = isFallback,
        priorityOrder = priorityOrder,
        temperature = temperature,
        maxOutputTokens = maxOutputTokens,
        thinkingBudget = thinkingBudget,
        isVerified = isVerified,
        lastLatencyMs = lastLatencyMs
    )
}

fun AiProviderConfig.toEntity(json: Json) = AiProviderEntity(
    id = id,
    displayName = displayName,
    type = type.name,
    baseUrl = baseUrl,
    encryptedKeysJson = json.encodeToString(encryptedKeys),
    activeKeyIndex = activeKeyIndex,
    selectedModel = selectedModel,
    fastModel = fastModel,
    deepModel = deepModel,
    availableModelsJson = json.encodeToString(availableModels),
    isEnabled = isEnabled,
    isDefault = isDefault,
    isFallback = isFallback,
    priorityOrder = priorityOrder,
    temperature = temperature,
    maxOutputTokens = maxOutputTokens,
    thinkingBudget = thinkingBudget,
    isVerified = isVerified,
    lastLatencyMs = lastLatencyMs
)

@Entity(tableName = "ai_actions")
data class AiActionEntity(
    @PrimaryKey val id: String,
    val titleFa: String,
    val titleEn: String,
    val titleAr: String,
    val category: String,
    val iconName: String,
    val promptTemplate: String,
    val isEnabled: Boolean,
    val isPinned: Boolean,
    val sortOrder: Int,
    val isCustom: Boolean,
    val preferredProviderId: String?,
    val preferredModelId: String?,
    val supportsVision: Boolean
) {
    fun toDomain() = AiAction(
        id = id,
        titleFa = titleFa,
        titleEn = titleEn,
        titleAr = titleAr,
        category = runCatching { AiActionCategory.valueOf(category) }.getOrDefault(AiActionCategory.UNDERSTAND_TRANSLATE),
        iconName = iconName,
        promptTemplate = promptTemplate,
        isEnabled = isEnabled,
        isPinned = isPinned,
        sortOrder = sortOrder,
        isCustom = isCustom,
        preferredProviderId = preferredProviderId,
        preferredModelId = preferredModelId,
        supportsVision = supportsVision
    )
}

fun AiAction.toEntity() = AiActionEntity(
    id = id,
    titleFa = titleFa,
    titleEn = titleEn,
    titleAr = titleAr,
    category = category.name,
    iconName = iconName,
    promptTemplate = promptTemplate,
    isEnabled = isEnabled,
    isPinned = isPinned,
    sortOrder = sortOrder,
    isCustom = isCustom,
    preferredProviderId = preferredProviderId,
    preferredModelId = preferredModelId,
    supportsVision = supportsVision
)
