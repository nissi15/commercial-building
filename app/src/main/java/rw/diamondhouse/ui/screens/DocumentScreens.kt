package rw.diamondhouse.ui.screens

import rw.diamondhouse.ui.components.SlideToConfirm
import rw.diamondhouse.ui.components.LocalToast
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import rw.diamondhouse.data.DocumentFiles
import rw.diamondhouse.data.db.DocumentEntity
import rw.diamondhouse.data.db.DocumentKind
import rw.diamondhouse.domain.Books
import rw.diamondhouse.ui.DocumentDraft
import rw.diamondhouse.ui.Routes
import rw.diamondhouse.ui.components.ButtonStyle
import rw.diamondhouse.ui.components.ChoiceRow
import rw.diamondhouse.ui.components.CircleButton
import rw.diamondhouse.ui.components.DhCard
import rw.diamondhouse.ui.components.Glyph
import rw.diamondhouse.ui.components.ListCard
import rw.diamondhouse.ui.components.ListRow
import rw.diamondhouse.ui.components.Note
import rw.diamondhouse.ui.components.PrimaryButton
import rw.diamondhouse.ui.components.RowDivider
import rw.diamondhouse.ui.components.ScreenTitle
import rw.diamondhouse.ui.components.SubPage
import rw.diamondhouse.ui.components.SumRow
import rw.diamondhouse.ui.components.TextRow
import rw.diamondhouse.ui.components.dateText
import rw.diamondhouse.ui.icons.Lucide
import rw.diamondhouse.ui.openDocument
import rw.diamondhouse.ui.shareDocument

private const val WHOLE_BUILDING = "Whole building"
private const val ONLY_HERE = "Files stay on this phone. They are not in the online copy, so keep the originals too."

private enum class DocumentSort(val label: String, val order: Comparator<DocumentEntity>) {
    Newest("Newest first", compareByDescending<DocumentEntity> { it.id }),
    Name("Name A–Z", compareBy<DocumentEntity> { it.name.lowercase() }),
    Type("Type", compareBy<DocumentEntity> { it.kind.name }.thenByDescending { it.id }),
}

private fun Books.owner(d: DocumentEntity) = d.tenantId?.let { details(it)?.name } ?: WHOLE_BUILDING

/** Every document, or one tenant's. */
@Composable
fun DocumentsScreen(books: Books, tenantId: Long?, back: () -> Unit, open: (String) -> Unit) {
    var query by rememberSaveable { mutableStateOf("") }
    var sort by rememberSaveable { mutableStateOf(DocumentSort.Newest) }
    val shown = remember(books, query, sort, tenantId) {
        val words = query.trim()
        books.documents.filter { d ->
            (tenantId == null || d.tenantId == tenantId) && listOf(d.name, books.owner(d), d.kind.name).any { it.contains(words, true) }
        }.sortedWith(sort.order)
    }
    val add = { open(Routes.addDocument(tenantId)) }
    SubPage(
        back, action = { CircleButton(Lucide.Plus, "New document", add) },
        bottom = { PrimaryButton("Add document", add, icon = Lucide.Paperclip) },
    ) {
        ScreenTitle("Documents", tenantId?.let { books.details(it)?.name })
        if (books.documents.isNotEmpty()) {
            SearchField(query, { query = it }, "Search by file or tenant")
            CountAndSort(shown.size, "document", DocumentSort.entries, sort, { it.label }, { sort = it })
        }
        ListCard(shown, empty = if (query.isBlank()) "No documents yet" else "No documents found") { d ->
            ListRow(d.name, "${books.owner(d)} · ${d.kind}", Lucide.FileText, onClick = { open(Routes.document(d.id)) }, chevron = true)
        }
        Note(ONLY_HERE)
    }
}

@Composable
fun DocumentScreen(
    books: Books, id: Long, files: DocumentFiles, remove: (DocumentEntity, (String) -> Unit, () -> Unit) -> Unit,
    back: () -> Unit, open: (String) -> Unit,
) {
    val d = books.documents.firstOrNull { it.id == id } ?: return
    val context = LocalContext.current
    val file = remember(d.file) { files.find(d.file) }
    val toast = LocalToast.current
    var error by rememberSaveable { mutableStateOf<String?>(null) }
    var removing by rememberSaveable { mutableStateOf(false) }
    SubPage(
        back, focus = removing,
        bottom = {
            error?.let { Note(it, error = true) }
            if (removing) {
                Note("The file is deleted from this app. The original is not touched.")
                SlideToConfirm("Slide to remove", { remove(d, { error = it }, { toast("Document removed"); back() }) }, danger = true)
                PrimaryButton("Cancel", { removing = false; error = null }, style = ButtonStyle.Alt)
            } else {
                if (file != null) {
                    PrimaryButton("Open", { error = if (context.openDocument(d, file)) null else "No app on this phone can open this file" }, icon = Lucide.FileText)
                    PrimaryButton("Share", { context.shareDocument(d, file) }, icon = Lucide.ArrowUpRight, style = ButtonStyle.Alt)
                }
                PrimaryButton("Remove", { removing = true; error = null }, style = ButtonStyle.Alt)
            }
        },
    ) {
        ScreenTitle("Document details")
        DhCard(Modifier.fillMaxWidth(), padding = PaddingValues(18.dp), spacing = 8.dp) {
            Glyph(Lucide.FileText)
            Text(d.name, style = MaterialTheme.typography.headlineSmall)
            RowDivider()
            SumRow("Type", d.kind.name)
            SumRow("Tenant", books.owner(d))
            SumRow("Added", dateText(d.addedOn))
        }
        if (file == null) Note("The file itself is not on this phone. It is only on the phone where it was added.", error = true)
        if (d.tenantId != null && books.tenant(d.tenantId) != null) ListCard(
            listOf(
                Triple("View agreement", Lucide.ScrollText, Routes.agreement(d.tenantId)),
                Triple("View tenant", Lucide.UserRound, Routes.tenant(d.tenantId)),
            ),
        ) { (title, icon, route) -> ListRow(title, icon = icon, onClick = { open(route) }, chevron = true) }
    }
}

@Composable
fun AddDocumentScreen(
    books: Books, tenantId: Long?, nameOf: (Uri) -> String,
    add: (DocumentDraft, (String) -> Unit, () -> Unit) -> Unit, back: () -> Unit,
) {
    var picked by rememberSaveable { mutableStateOf<Uri?>(null) }
    var name by rememberSaveable { mutableStateOf("") }
    var tenant by rememberSaveable { mutableStateOf(tenantId) }
    var kind by rememberSaveable { mutableStateOf(DocumentKind.Agreement) }
    var error by rememberSaveable { mutableStateOf<String?>(null) }
    var saving by remember { mutableStateOf(false) }
    val pick = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) { picked = uri; error = null; name = nameOf(uri).substringBeforeLast('.').take(80) }
    }
    val choose = { pick.launch(arrayOf("*/*")) }
    val toast = LocalToast.current
    val tenants = remember(books) { listOf<Long?>(null) + books.tenants.sortedBy { it.name.lowercase() }.map { it.id } }
    SubPage(
        back,
        bottom = {
            error?.let { Note(it, error = true) }
            val file = picked
            if (file == null) PrimaryButton("Choose file", choose, icon = Lucide.Paperclip)
            else {
                PrimaryButton(if (saving) "Saving…" else "Save document", {
                    if (!saving) {
                        saving = true; error = null
                        add(DocumentDraft(file, name, kind, tenant), { error = it; saving = false }, { toast("Document added"); back() })
                    }
                }, icon = Lucide.Check)
                PrimaryButton("Choose another file", choose, style = ButtonStyle.Alt)
            }
        },
    ) {
        ScreenTitle("Add document")
        FormCard {
            TextRow(Lucide.Paperclip, "Name", name, { name = it.take(80); error = null }, if (picked == null) "Choose a file first" else "Name")
            RowDivider()
            ChoiceRow(Lucide.UserRound, "Tenant", tenants, tenant, { t -> t?.let { books.details(it)?.name } ?: WHOLE_BUILDING }) { tenant = it }
            RowDivider()
            ChoiceRow(Lucide.FileText, "Type", DocumentKind.entries, kind, { it.name }) { kind = it }
        }
        Note("A PDF, a photo or a Word file, up to 20 MB. $ONLY_HERE")
    }
}
