package com.minab.smartpdf.ai

import com.minab.smartpdf.domain.model.AiModelInfo
import com.minab.smartpdf.domain.model.AiProviderConfig
import com.minab.smartpdf.domain.model.AiRequest
import com.minab.smartpdf.domain.model.AiStreamEvent
import com.minab.smartpdf.domain.model.ConnectionTestResult
import com.minab.smartpdf.domain.model.ProxyConfig
import kotlinx.coroutines.flow.Flow

interface AiProvider {
    suspend fun listModels(
        config: AiProviderConfig,
        decryptedKeys: List<String>,
        proxyConfig: ProxyConfig
    ): Result<List<AiModelInfo>>

    suspend fun testConnection(
        config: AiProviderConfig,
        decryptedKeys: List<String>,
        proxyConfig: ProxyConfig
    ): ConnectionTestResult

    fun streamCompletion(
        config: AiProviderConfig,
        decryptedKeys: List<String>,
        request: AiRequest,
        proxyConfig: ProxyConfig
    ): Flow<AiStreamEvent>
}
