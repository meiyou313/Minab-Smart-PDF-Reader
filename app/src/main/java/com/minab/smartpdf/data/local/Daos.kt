package com.minab.smartpdf.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface DocumentDao {
    @Query("SELECT * FROM documents ORDER BY lastOpenedAt DESC")
    fun observeAll(): Flow<List<PdfDocumentEntity>>

    @Query("SELECT * FROM documents WHERE uriString = :uri LIMIT 1")
    suspend fun getByUri(uri: String): PdfDocumentEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: PdfDocumentEntity)

    @Query("UPDATE documents SET lastPage = :page, lastZoom = :zoom, lastOpenedAt = :timestamp WHERE uriString = :uri")
    suspend fun updateProgress(uri: String, page: Int, zoom: Float, timestamp: Long)

    @Query("UPDATE documents SET isFavorite = :favorite WHERE uriString = :uri")
    suspend fun setFavorite(uri: String, favorite: Boolean)

    @Query("UPDATE documents SET folderName = :folder WHERE uriString = :uri")
    suspend fun setFolder(uri: String, folder: String)

    @Query("UPDATE documents SET title = :title WHERE uriString = :uri")
    suspend fun rename(uri: String, title: String)

    @Query("DELETE FROM documents WHERE uriString = :uri")
    suspend fun deleteByUri(uri: String)
}

@Dao
interface BookmarkDao {
    @Query("SELECT * FROM bookmarks WHERE documentUri = :uri ORDER BY pageNumber ASC")
    fun observeForDocument(uri: String): Flow<List<PdfBookmarkEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(entity: PdfBookmarkEntity): Long

    @Query("DELETE FROM bookmarks WHERE documentUri = :uri AND pageNumber = :page")
    suspend fun deleteByPage(uri: String, page: Int)

    @Query("DELETE FROM bookmarks WHERE id = :id")
    suspend fun deleteById(id: Long)
}

@Dao
interface HighlightDao {
    @Query("SELECT * FROM highlights WHERE documentUri = :uri ORDER BY pageNumber ASC, createdAt DESC")
    fun observeForDocument(uri: String): Flow<List<PdfHighlightEntity>>

    @Query("SELECT * FROM highlights WHERE documentUri = :uri ORDER BY pageNumber ASC, createdAt DESC")
    suspend fun getForDocument(uri: String): List<PdfHighlightEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(entity: PdfHighlightEntity): Long

    @Query("DELETE FROM highlights WHERE id = :id")
    suspend fun deleteById(id: Long)
}

@Dao
interface AiNoteDao {
    @Query("SELECT * FROM ai_notes WHERE documentUri = :uri ORDER BY pageNumber ASC, createdAt DESC")
    fun observeForDocument(uri: String): Flow<List<PdfAiNoteEntity>>

    @Query("SELECT * FROM ai_notes WHERE documentUri = :uri ORDER BY pageNumber ASC, createdAt DESC")
    suspend fun getForDocument(uri: String): List<PdfAiNoteEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(entity: PdfAiNoteEntity): Long

    @Query("DELETE FROM ai_notes WHERE id = :id")
    suspend fun deleteById(id: Long)
}

@Dao
interface AiCacheDao {
    @Query("SELECT * FROM ai_cache WHERE cacheKey = :key LIMIT 1")
    suspend fun get(key: String): AiCacheEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun put(entity: AiCacheEntity)

    @Query("DELETE FROM ai_cache")
    suspend fun clearAll()

    @Query("SELECT COUNT(*) FROM ai_cache")
    fun observeCount(): Flow<Int>
}

@Dao
interface FlashcardDao {
    @Query("SELECT * FROM flashcards ORDER BY nextReviewAt ASC, createdAt DESC")
    fun observeAll(): Flow<List<FlashcardEntity>>

    @Query("SELECT * FROM flashcards WHERE nextReviewAt <= :nowMs ORDER BY nextReviewAt ASC")
    fun observeDue(nowMs: Long): Flow<List<FlashcardEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: FlashcardEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(entities: List<FlashcardEntity>)

    @Query("DELETE FROM flashcards WHERE id = :id")
    suspend fun deleteById(id: Long)
}

@Dao
interface AiProviderDao {
    @Query("SELECT * FROM ai_providers ORDER BY priorityOrder ASC")
    fun observeAll(): Flow<List<AiProviderEntity>>

    @Query("SELECT * FROM ai_providers ORDER BY priorityOrder ASC")
    suspend fun getAll(): List<AiProviderEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: AiProviderEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(entities: List<AiProviderEntity>)

    @Query("UPDATE ai_providers SET isDefault = (id = :id)")
    suspend fun setDefault(id: String)

    @Query("DELETE FROM ai_providers WHERE id = :id")
    suspend fun deleteById(id: String)
}

@Dao
interface AiActionDao {
    @Query("SELECT * FROM ai_actions ORDER BY sortOrder ASC")
    fun observeAll(): Flow<List<AiActionEntity>>

    @Query("SELECT * FROM ai_actions ORDER BY sortOrder ASC")
    suspend fun getAll(): List<AiActionEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: AiActionEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(entities: List<AiActionEntity>)

    @Query("DELETE FROM ai_actions WHERE id = :id")
    suspend fun deleteById(id: String)

    @Query("DELETE FROM ai_actions")
    suspend fun deleteAll()
}
