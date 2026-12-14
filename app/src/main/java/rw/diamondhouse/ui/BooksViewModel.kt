package rw.diamondhouse.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import rw.diamondhouse.DiamondHouseApplication
import rw.diamondhouse.data.Repository
import rw.diamondhouse.domain.Books

class BooksViewModel(val repository: Repository) : ViewModel() {
    /** Null until the database has been read for the first time. */
    val books: StateFlow<Books?> = repository.books.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    companion object {
        val Factory = viewModelFactory {
            initializer { BooksViewModel((this[APPLICATION_KEY] as DiamondHouseApplication).repository) }
        }
    }
}
