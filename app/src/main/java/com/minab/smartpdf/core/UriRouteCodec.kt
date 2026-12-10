package com.minab.smartpdf.core

import java.util.Base64

/**
 * Lossless URL-safe Base64 codec for passing SAF content:// URIs through Jetpack Navigation routes
 * without double-decoding issues on %3A / %2F characters.
 */
object UriRouteCodec {

    fun encode(uriString: String): String =
        Base64.getUrlEncoder().withoutPadding().encodeToString(uriString.toByteArray(Charsets.UTF_8))

    fun decode(token: String): String {
        if (token.isBlank()) return ""
        return runCatching {
            val bytes = Base64.getUrlDecoder().decode(token)
            val decoded = String(bytes, Charsets.UTF_8)
            if (decoded.contains("://") || decoded.startsWith("/")) decoded else token
        }.getOrDefault(token)
    }
}
