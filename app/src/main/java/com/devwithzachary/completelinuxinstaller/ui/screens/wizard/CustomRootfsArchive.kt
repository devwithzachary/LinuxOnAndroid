package com.devwithzachary.completelinuxinstaller.ui.screens.wizard

import android.net.Uri
import java.util.Locale

data class CustomRootfsArchive(
    val uri: Uri,
    val fileName: String,
    val sizeBytes: Long
) {
    val formattedSize: String
        get() = when {
            sizeBytes <= 0L -> "Unknown size"
            sizeBytes >= 1024L * 1024L * 1024L -> String.format(Locale.US, "%.1f GB", sizeBytes / (1024.0 * 1024.0 * 1024.0))
            sizeBytes >= 1024L * 1024L -> String.format(Locale.US, "%.1f MB", sizeBytes / (1024.0 * 1024.0))
            else -> "${(sizeBytes / 1024L).coerceAtLeast(1L)} KB"
        }
}
