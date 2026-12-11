package com.minab.smartpdf.data.local

import androidx.room.Database
import androidx.room.RoomDatabase

@Database(
    entities = [
        PdfDocumentEntity::class,
        PdfBookmarkEntity::class,
        PdfHighlightEntity::class,
        PdfAiNoteEntity::class,
        AiCacheEntity::class,
        FlashcardEntity::class,
        AiProviderEntity::class,
        AiActionEntity::class
    ],
    version = 2,
    exportSchema = false
)
abstract class MinabDatabase : RoomDatabase() {
    abstract fun documentDao(): DocumentDao
    abstract fun bookmarkDao(): BookmarkDao
    abstract fun highlightDao(): HighlightDao
    abstract fun aiNoteDao(): AiNoteDao
    abstract fun aiCacheDao(): AiCacheDao
    abstract fun flashcardDao(): FlashcardDao
    abstract fun aiProviderDao(): AiProviderDao
    abstract fun aiActionDao(): AiActionDao
}
