package com.example.util

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember

@Composable
fun rememberDecodedBase64Bytes(base64: String?): ByteArray? {
    val cached = remember(base64) { ImageUtils.getCachedBase64Bytes(base64) }
    val decoded by produceState(initialValue = cached, key1 = base64) {
        value = when {
            base64.isNullOrBlank() -> null
            cached != null -> cached
            else -> ImageUtils.decodeBase64ToBytesAsync(base64)
        }
    }
    return decoded
}
