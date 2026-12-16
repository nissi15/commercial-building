package rw.diamondhouse.data

import android.content.ContentResolver
import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import java.io.File
import java.io.IOException
import java.util.UUID

/** A file copied into the app's own folder. */
class KeptFile(val file: String, val type: String)

/** The files behind Documents. They stay in the app's own folder, where other apps can't read them. */
class DocumentFiles(context: Context) {
    private val files: ContentResolver = context.contentResolver
    private val folder = File(context.filesDir, "documents")

    fun find(file: String): File? = File(folder, file).takeIf { it.isFile }

    /** The name the file had where the manager picked it. */
    fun nameOf(uri: Uri): String = try {
        files.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { if (it.moveToFirst()) it.getString(0) else null }
    } catch (_: RuntimeException) {
        null
    } ?: uri.lastPathSegment?.substringAfterLast('/').orEmpty()

    /** Copies a picked file in. The original can then be moved or deleted. */
    fun keep(uri: Uri): KeptFile {
        val ending = nameOf(uri).substringAfterLast('.', "").filter(Char::isLetterOrDigit).take(8).lowercase()
        val kept = File(folder.apply { mkdirs() }, UUID.randomUUID().toString() + if (ending.isEmpty()) "" else ".$ending")
        try {
            val from = files.openInputStream(uri) ?: throw IOException("No file")
            from.use { input ->
                kept.outputStream().use { out ->
                    val part = ByteArray(64 * 1024)
                    var total = 0L
                    while (true) {
                        val n = input.read(part)
                        if (n < 0) break
                        total += n
                        if (total > MAX_BYTES) throw EntryRefused("This file is bigger than 20 MB")
                        out.write(part, 0, n)
                    }
                    if (total == 0L) throw EntryRefused("This file is empty")
                }
            }
        } catch (e: Exception) {
            kept.delete()
            throw e as? EntryRefused ?: EntryRefused("This file can't be read. Choose it again")
        }
        return KeptFile(kept.name, files.getType(uri) ?: "application/octet-stream")
    }

    fun delete(file: String) { File(folder, file).delete() }

    private companion object { const val MAX_BYTES = 20L * 1024 * 1024 }
}
