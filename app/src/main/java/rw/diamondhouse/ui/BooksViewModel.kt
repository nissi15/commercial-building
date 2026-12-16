package rw.diamondhouse.ui

import android.content.ContentResolver
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import rw.diamondhouse.DiamondHouseApplication
import rw.diamondhouse.data.Backup
import rw.diamondhouse.data.DocumentFiles
import rw.diamondhouse.data.EntryRefused
import rw.diamondhouse.data.Repository
import rw.diamondhouse.data.Settings
import rw.diamondhouse.data.WordFile
import rw.diamondhouse.data.db.DocumentEntity
import rw.diamondhouse.data.db.DocumentKind
import rw.diamondhouse.data.db.PayMethod
import rw.diamondhouse.domain.Books
import rw.diamondhouse.domain.ImportRow
import rw.diamondhouse.domain.TenantList
import java.io.IOException
import java.time.LocalDate
import java.time.YearMonth

/** What the manager typed on Record payment. */
data class PaymentDraft(
    val tenantId: Long,
    val amount: Long,
    val receivedOn: LocalDate,
    val method: PayMethod,
    val reference: String,
    val applyFrom: YearMonth?,
)

/** What the manager chose on Add document. */
data class DocumentDraft(val file: Uri, val name: String, val kind: DocumentKind, val tenantId: Long?)

/** Saves something, then calls onDone, or shows why it was refused. */
typealias Save = (onError: (String) -> Unit, onDone: () -> Unit, change: suspend Repository.() -> Unit) -> Unit

/** The Word file the manager chose, and how to read it. */
data class ImportSource(val file: Uri, val companyFirst: Boolean, val start: LocalDate, val end: LocalDate)

class BooksViewModel(
    private val repository: Repository, val settings: Settings, private val files: ContentResolver, val backup: Backup, val documents: DocumentFiles,
) : ViewModel() {
    /** Null until the database has been read for the first time. */
    val books: StateFlow<Books?> = repository.books.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    /** True while a change is being saved, so a double tap cannot save it twice. */
    private var busy = false

    fun record(d: PaymentDraft, onError: (String) -> Unit, onSaved: (Long) -> Unit) = write(onError) {
        onSaved(repository.recordPayment(d.tenantId, d.amount, d.receivedOn, d.method, d.reference, d.applyFrom))
    }

    fun reverse(paymentId: Long, reason: String, onError: (String) -> Unit, onDone: () -> Unit) = write(onError) {
        repository.reversePayment(paymentId, reason)
        onDone()
    }

    val save: Save = { onError, onDone, change -> write(onError) { repository.change(); onDone() } }

    fun addDocument(d: DocumentDraft, onError: (String) -> Unit, onDone: () -> Unit) = write(onError) {
        val kept = withContext(Dispatchers.IO) { documents.keep(d.file) }
        try {
            repository.addDocument(d.name, d.kind, d.tenantId, kept)
        } catch (e: Throwable) {
            documents.delete(kept.file)
            throw e
        }
        onDone()
    }

    fun removeDocument(d: DocumentEntity, onError: (String) -> Unit, onDone: () -> Unit) = write(onError) {
        repository.removeDocument(d.id)
        documents.delete(d.file)
        onDone()
    }

    /** Rows read from a Word file, waiting to be checked. Kept only in memory until they are imported. */
    private val rows = MutableStateFlow<List<ImportRow>?>(null)
    val importRows: StateFlow<List<ImportRow>?> = rows

    fun readList(source: ImportSource, onError: (String) -> Unit, onRead: () -> Unit) = write(onError) {
        val read = withContext(Dispatchers.IO) {
            val tables = try {
                files.openInputStream(source.file)?.use(WordFile::tables) ?: throw IOException("No file")
            } catch (_: IOException) {
                throw EntryRefused("This isn't a Word file (.docx). An older .doc file must be saved as .docx first.")
            }
            tables.firstNotNullOfOrNull { TenantList.read(it, source.companyFirst, source.start, source.end) }
        }
        if (read.isNullOrEmpty()) throw EntryRefused("No tenant table was found. It needs headings for names and amounts.")
        rows.value = read
        onRead()
    }

    fun changeImportRow(row: ImportRow) = rows.update { all -> all?.map { if (it.number == row.number) row else it } }

    /** Runs one of the backup's own jobs. It doesn't hold up saving: both wait for the database in turn. */
    fun online(onError: (String) -> Unit, onDone: () -> Unit, job: suspend Backup.() -> Unit) {
        viewModelScope.launch {
            try {
                backup.job()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                onError((e as? EntryRefused)?.message ?: "That didn't work. Nothing was changed. Please try again.")
                return@launch
            }
            onDone()
        }
    }

    private fun write(onError: (String) -> Unit, block: suspend () -> Unit) {
        if (busy) return
        busy = true
        viewModelScope.launch {
            try {
                block()
            } catch (e: CancellationException) {
                throw e
            } catch (e: EntryRefused) {
                onError(e.message ?: SAVE_FAILED)
            } catch (_: Exception) {
                onError(SAVE_FAILED)
            } finally {
                busy = false
            }
        }
    }

    companion object {
        private const val SAVE_FAILED = "That could not be saved. Please try again."
        val Factory = viewModelFactory {
            initializer {
                val app = this[APPLICATION_KEY] as DiamondHouseApplication
                BooksViewModel(app.repository, app.settings, app.contentResolver, app.backup, DocumentFiles(app))
            }
        }
    }
}
