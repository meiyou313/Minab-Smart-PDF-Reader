package com.minab.smartpdf.di

import android.content.Context
import androidx.room.Room
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.minab.smartpdf.ai.AiOrchestrator
import com.minab.smartpdf.ai.AnthropicProvider
import com.minab.smartpdf.ai.GeminiProvider
import com.minab.smartpdf.ai.OpenAiCompatibleProvider
import com.minab.smartpdf.ai.ProxyOkHttpFactory
import com.minab.smartpdf.core.KeystoreCrypto
import com.minab.smartpdf.core.UpdateChecker
import com.minab.smartpdf.data.BackupManager
import com.minab.smartpdf.data.local.AiActionDao
import com.minab.smartpdf.data.local.AiCacheDao
import com.minab.smartpdf.data.local.AiNoteDao
import com.minab.smartpdf.data.local.AiProviderDao
import com.minab.smartpdf.data.local.BookmarkDao
import com.minab.smartpdf.data.local.DocumentDao
import com.minab.smartpdf.data.local.FlashcardDao
import com.minab.smartpdf.data.local.HighlightDao
import com.minab.smartpdf.data.local.MinabDatabase
import com.minab.smartpdf.data.local.SettingsDataStore
import com.minab.smartpdf.pdf.PdfThumbnailGenerator
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import kotlinx.serialization.json.Json
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object AppModule {

    @Provides
    @Singleton
    fun provideJson(): Json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
        prettyPrint = true
    }

    private val MIGRATION_1_2 = object : Migration(1, 2) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL("ALTER TABLE ai_providers ADD COLUMN isVerified INTEGER NOT NULL DEFAULT 0")
            db.execSQL("ALTER TABLE ai_providers ADD COLUMN lastLatencyMs INTEGER NOT NULL DEFAULT 0")
        }
    }

    @Provides
    @Singleton
    fun provideDatabase(@ApplicationContext context: Context): MinabDatabase =
        Room.databaseBuilder(context, MinabDatabase::class.java, "minab_smart_pdf.db")
            .addMigrations(MIGRATION_1_2)
            .fallbackToDestructiveMigration()
            .build()

    @Provides fun provideDocumentDao(db: MinabDatabase): DocumentDao = db.documentDao()
    @Provides fun provideBookmarkDao(db: MinabDatabase): BookmarkDao = db.bookmarkDao()
    @Provides fun provideHighlightDao(db: MinabDatabase): HighlightDao = db.highlightDao()
    @Provides fun provideAiNoteDao(db: MinabDatabase): AiNoteDao = db.aiNoteDao()
    @Provides fun provideAiCacheDao(db: MinabDatabase): AiCacheDao = db.aiCacheDao()
    @Provides fun provideFlashcardDao(db: MinabDatabase): FlashcardDao = db.flashcardDao()
    @Provides fun provideAiProviderDao(db: MinabDatabase): AiProviderDao = db.aiProviderDao()
    @Provides fun provideAiActionDao(db: MinabDatabase): AiActionDao = db.aiActionDao()

    @Provides
    @Singleton
    fun provideSettingsDataStore(
        @ApplicationContext context: Context,
        json: Json
    ): SettingsDataStore = SettingsDataStore(context, json)

    @Provides
    @Singleton
    fun provideKeystoreCrypto(): KeystoreCrypto = KeystoreCrypto()

    @Provides
    @Singleton
    fun provideProxyOkHttpFactory(): ProxyOkHttpFactory = ProxyOkHttpFactory()

    @Provides
    @Singleton
    fun provideGeminiProvider(factory: ProxyOkHttpFactory): GeminiProvider = GeminiProvider(factory)

    @Provides
    @Singleton
    fun provideOpenAiProvider(factory: ProxyOkHttpFactory): OpenAiCompatibleProvider = OpenAiCompatibleProvider(factory)

    @Provides
    @Singleton
    fun provideAnthropicProvider(factory: ProxyOkHttpFactory): AnthropicProvider = AnthropicProvider(factory)

    @Provides
    @Singleton
    fun provideAiOrchestrator(
        providerDao: AiProviderDao,
        actionDao: AiActionDao,
        cacheDao: AiCacheDao,
        settingsDataStore: SettingsDataStore,
        crypto: KeystoreCrypto,
        geminiProvider: GeminiProvider,
        openAiProvider: OpenAiCompatibleProvider,
        anthropicProvider: AnthropicProvider,
        json: Json
    ): AiOrchestrator = AiOrchestrator(
        providerDao, actionDao, cacheDao, settingsDataStore, crypto,
        geminiProvider, openAiProvider, anthropicProvider, json
    )

    @Provides
    @Singleton
    fun provideBackupManager(json: Json): BackupManager = BackupManager(json)

    @Provides
    @Singleton
    fun providePdfThumbnailGenerator(@ApplicationContext context: Context): PdfThumbnailGenerator =
        PdfThumbnailGenerator(context)

    @Provides
    @Singleton
    fun provideUpdateChecker(factory: ProxyOkHttpFactory): UpdateChecker =
        UpdateChecker(factory)
}
