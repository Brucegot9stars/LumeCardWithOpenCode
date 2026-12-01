package com.lumecard.app.platform

internal const val MAX_TEXT_FILE_BYTES = 64L * 1024 * 1024

expect suspend fun pickSaveFile(
    suggestedName: String,
    mimeType: String = "*/*"
): String?

expect suspend fun pickOpenFile(
    mimeType: String = "*/*",
    initialDirectory: String? = null
): String?

expect fun readFileContent(path: String): String?

expect fun writeFileContent(path: String, content: String): Boolean

/** Open a file picker for images, audio, and video files. Returns absolute path (Desktop) or content URI (Android). */
expect suspend fun pickMediaFile(): String?

/** Extract parent directory from a file path (absolute path on Desktop) or return null if not possible. */
expect fun fileParentDirectory(filePath: String): String?
