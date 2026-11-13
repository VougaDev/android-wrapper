package com.vougadev.shell.documents

/**
 * The `documents` extension of one app.
 *
 * - [receivePath]: the same-origin page opened when another app shares files to this one; it takes them with
 *   `VougaDevNative.sharedFiles()` (a sign-in first, when needed, keeps them waiting).
 * - [types]: the media types taken (the app's manifest declares the same in its `ACTION_SEND` filters); the refusal
 *   text names PDF, Word documents and photos, the default.
 * - [maxBytes]: the largest file taken, the site's own limit.
 * - [pageLimit]: the most pages one scan may have.
 */
data class DocumentsConfig(
    val receivePath: String,
    val types: Set<String> = DEFAULT_TYPES,
    val maxBytes: Long = 30L * 1024 * 1024,
    val pageLimit: Int = 50,
) {
    companion object {
        val DEFAULT_TYPES = setOf(
            "application/pdf",
            "application/vnd.openxmlformats-officedocument.wordprocessingml.document",
            "image/jpeg",
            "image/png",
            "image/webp",
        )
    }
}
