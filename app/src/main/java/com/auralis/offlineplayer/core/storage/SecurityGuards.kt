package com.auralis.offlineplayer.core.storage

import android.net.Uri

object SecurityGuards {
    fun isAllowedContentUri(raw: String?): Boolean {
        if (raw.isNullOrBlank() || raw.length > 2048) return false
        val scheme = raw.substringBefore(':', "").lowercase()
        return scheme == "content"
    }

    fun parseAllowedContentUri(raw: String?): Uri? {
        if (!isAllowedContentUri(raw)) return null
        return runCatching { Uri.parse(raw) }.getOrNull()
            ?.takeIf { it.scheme.equals("content", ignoreCase = true) }
    }

    fun escapeSqlLike(raw: String): String = buildString(raw.length) {
        for (ch in raw) {
            if (ch == '\\' || ch == '%' || ch == '_') append('\\')
            append(ch)
        }
    }

    fun <T> sqlChunks(items: List<T>, maxBindArgs: Int = 500): List<List<T>> =
        if (items.isEmpty()) emptyList() else items.chunked(maxBindArgs.coerceIn(1, 900))
}
