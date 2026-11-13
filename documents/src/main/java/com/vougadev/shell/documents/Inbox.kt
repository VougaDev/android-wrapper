package com.vougadev.shell.documents

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import android.util.Base64
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.IOException

/**
 * Files shared to the app, copied into its private cache the moment they arrive (the sender's read grant ends with the
 * screen), until the page takes them once with `sharedFiles()`. Emptied on sign-out.
 */
internal object Inbox {

    private const val DIR = "documents-inbox"

    /** One file as the page receives it: `{name, type, size, data}`, `data` in base64. */
    fun payload(name: String, type: String, bytes: ByteArray): JSONObject = JSONObject()
        .put("name", name)
        .put("type", type)
        .put("size", bytes.size)
        .put("data", Base64.encodeToString(bytes, Base64.NO_WRAP))

    /** A name the site can show: the sender's, without a path or control characters, never empty. */
    fun cleanName(raw: String?, fallback: String): String {
        val name = raw.orEmpty().substringAfterLast('/').substringAfterLast('\\').filter { it >= ' ' && it != '\u007f' }.trim()
        return name.take(200).ifEmpty { fallback }
    }

    /**
     * Copies the taken [uris] into the inbox (what the page has not taken yet is replaced: one share at a time).
     * Returns how many were taken: a type outside [config], a file too large or unreadable is left out.
     */
    // shortcut: copied on the main thread (a shared file is a few MB); move to a background thread if an ANR shows up.
    fun receive(context: Context, uris: List<Uri>, config: DocumentsConfig): Int {
        val dir = File(context.cacheDir, DIR)
        dir.deleteRecursively()
        dir.mkdirs()
        var taken = 0
        uris.forEachIndexed { i, uri ->
            val type = context.contentResolver.getType(uri)?.lowercase() ?: return@forEachIndexed
            if (type !in config.types) return@forEachIndexed
            val bytes = try {
                context.contentResolver.openInputStream(uri)?.use { readAtMost(it, config.maxBytes) }
            } catch (_: IOException) {
                null
            } catch (_: SecurityException) {
                null
            } ?: return@forEachIndexed
            val name = cleanName(displayName(context, uri), "document-${i + 1}")
            File(dir, "$i.bin").writeBytes(bytes)
            File(dir, "$i.json").writeText(JSONObject().put("name", name).put("type", type).toString())
            taken++
        }
        return taken
    }

    /** The waiting files, handed over once. */
    fun take(context: Context): JSONArray {
        val dir = File(context.cacheDir, DIR)
        val files = JSONArray()
        dir.listFiles { f -> f.name.endsWith(".json") }?.sortedBy { it.name.substringBefore('.').toIntOrNull() ?: 0 }?.forEach { meta ->
            val data = File(dir, meta.name.replace(".json", ".bin"))
            if (!data.isFile) return@forEach
            val m = JSONObject(meta.readText())
            files.put(payload(m.getString("name"), m.getString("type"), data.readBytes()))
        }
        dir.deleteRecursively()
        return files
    }

    fun forget(context: Context) {
        File(context.cacheDir, DIR).deleteRecursively()
    }

    /** The stream's bytes, or null when it holds more than [max]. */
    fun readAtMost(input: java.io.InputStream, max: Long): ByteArray? {
        val out = java.io.ByteArrayOutputStream()
        val buffer = ByteArray(64 * 1024)
        while (true) {
            val n = input.read(buffer)
            if (n < 0) return out.toByteArray()
            if (out.size() + n > max) return null
            out.write(buffer, 0, n)
        }
    }

    private fun displayName(context: Context, uri: Uri): String? = try {
        context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
            if (c.moveToFirst() && !c.isNull(0)) c.getString(0) else null
        }
    } catch (_: RuntimeException) {
        null
    } ?: uri.lastPathSegment
}
