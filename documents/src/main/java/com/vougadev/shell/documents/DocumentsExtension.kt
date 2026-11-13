package com.vougadev.shell.documents

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.IntentCompat
import com.google.mlkit.vision.documentscanner.GmsDocumentScannerOptions
import com.google.mlkit.vision.documentscanner.GmsDocumentScanning
import com.google.mlkit.vision.documentscanner.GmsDocumentScanningResult
import com.vougadev.shell.Attachment
import com.vougadev.shell.Extension
import com.vougadev.shell.ExtensionHost
import com.vougadev.shell.web.NativeBridge
import org.json.JSONObject
import java.io.IOException
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * THE `documents` EXTENSION: what Safari or Chrome cannot hand a page.
 *
 * - `scanDocument()`: Google's document scanner (Play services' own screen: edges found, pages straightened, several
 *   pages) makes one PDF, given to the page as `{ok: true, file: {name, type, size, data}}` (`data` in base64);
 *   `{ok: false, error}` with `cancelled`, `unavailable` (no scanner on this phone), `too_large` or `busy` (a scan already open).
 * - `sharedFiles()`: the files another app shared to this one (the phone's Share), `{ok: true, files: [...]}`, handed
 *   over once. A share opens [DocumentsConfig.receivePath], whose page asks for them.
 */
class DocumentsExtension(val config: DocumentsConfig) : Extension {

    override val feature = "documents"

    override fun attach(host: ExtensionHost): Attachment {
        val activity = host.activity
        var waiting: ((JSONObject) -> Unit)? = null
        val launcher = activity.registerForActivityResult(ActivityResultContracts.StartIntentSenderForResult()) { result ->
            val answer = waiting ?: return@registerForActivityResult
            waiting = null
            val pdf = GmsDocumentScanningResult.fromActivityResultIntent(result.data)?.pdf
            answer(if (result.resultCode != Activity.RESULT_OK || pdf == null) refused("cancelled") else scanned(activity, pdf.uri))
        }
        return object : Attachment {
            override fun bridgeMethods(): Map<String, NativeBridge.Method> = linkedMapOf(
                "scanDocument" to NativeBridge.Method { _, answer ->
                    if (waiting != null) return@Method answer(refused("busy"))
                    val options = GmsDocumentScannerOptions.Builder()
                        .setGalleryImportAllowed(true)
                        .setPageLimit(config.pageLimit)
                        .setResultFormats(GmsDocumentScannerOptions.RESULT_FORMAT_PDF)
                        .setScannerMode(GmsDocumentScannerOptions.SCANNER_MODE_FULL)
                        .build()
                    GmsDocumentScanning.getClient(options).getStartScanIntent(activity)
                        .addOnSuccessListener { sender ->
                            waiting = answer
                            launcher.launch(IntentSenderRequest.Builder(sender).build())
                        }
                        .addOnFailureListener { answer(refused("unavailable")) }
                },
                "sharedFiles" to NativeBridge.Method { _, answer ->
                    answer(NativeBridge.ok().put("files", Inbox.take(activity)))
                },
            )
        }
    }

    override fun pageFor(context: Context, intent: Intent): String? {
        val uris = when (intent.action) {
            Intent.ACTION_SEND -> listOfNotNull(IntentCompat.getParcelableExtra(intent, Intent.EXTRA_STREAM, Uri::class.java))
            Intent.ACTION_SEND_MULTIPLE -> IntentCompat.getParcelableArrayListExtra(intent, Intent.EXTRA_STREAM, Uri::class.java).orEmpty()
            else -> return null
        }
        intent.removeExtra(Intent.EXTRA_STREAM)
        if (Inbox.receive(context, uris, config) == 0) {
            val app = context.applicationInfo.loadLabel(context.packageManager)
            Toast.makeText(context, context.getString(R.string.documents_none_taken, app, config.maxBytes / (1024 * 1024)), Toast.LENGTH_LONG).show()
            return null
        }
        return config.receivePath
    }

    override suspend fun forget(context: Context) = Inbox.forget(context)

    private fun scanned(context: Context, pdf: Uri): JSONObject {
        val read = try {
            context.contentResolver.openInputStream(pdf)?.use { Inbox.readAtMost(it, config.maxBytes) to true }
        } catch (_: IOException) {
            null
        } ?: return refused("cancelled")
        val bytes = read.first ?: return refused("too_large")
        val stamp = SimpleDateFormat("yyyy-MM-dd HH.mm", Locale.ROOT).format(Date())
        return NativeBridge.ok().put("file", Inbox.payload(context.getString(R.string.documents_scan_name, stamp) + ".pdf", "application/pdf", bytes))
    }

    private fun refused(reason: String) = NativeBridge.refused(reason)
}
