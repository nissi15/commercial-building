package rw.diamondhouse.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import rw.diamondhouse.DiamondHouseApplication
import rw.diamondhouse.data.EntryRefused
import rw.diamondhouse.data.Repository
import rw.diamondhouse.data.Settings
import rw.diamondhouse.data.db.PayMethod
import rw.diamondhouse.domain.Books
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

class BooksViewModel(private val repository: Repository, val settings: Settings) : ViewModel() {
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
                BooksViewModel(app.repository, app.settings)
            }
        }
    }
}
