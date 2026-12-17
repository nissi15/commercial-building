package rw.diamondhouse.ui.screens

import rw.diamondhouse.ui.icons.Lucide
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import rw.diamondhouse.BuildConfig
import rw.diamondhouse.data.BackupState
import rw.diamondhouse.domain.Books
import rw.diamondhouse.ui.Routes
import rw.diamondhouse.ui.components.CircleButton
import rw.diamondhouse.ui.components.ListCard
import rw.diamondhouse.ui.components.ListRow
import rw.diamondhouse.ui.components.Note

private data class Entry(val title: String, val icon: ImageVector, val value: String? = null, val subtitle: String? = null)

@Composable
fun MoreScreen(
    books: Books, backup: BackupState, switch: (Boolean) -> Unit, signOut: ((String) -> Unit, () -> Unit) -> Unit, open: (String) -> Unit,
) {
    var account by rememberSaveable { mutableStateOf(false) }
    if (account) AccountPanel(backup, switch, signOut, { account = false }, open)
    TabPage {
        Row(Modifier.fillMaxWidth().padding(top = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("Settings", style = MaterialTheme.typography.headlineLarge, modifier = Modifier.weight(1f))
            CircleButton(Lucide.UserRound, "Account", { account = true })
        }
        Section("Building", listOf(
            Entry("Rooms", Lucide.DoorOpen, books.rooms.size.toString()),
            Entry("Maintenance", Lucide.Wrench, "${books.openRepairs} open"),
            Entry("Agreements", Lucide.ScrollText),
            Entry("Documents", Lucide.Files),
        ), open)
        val toClose = books.nextToClose
        if (toClose != null) ListCard(listOf(toClose)) { m ->
            ListRow("Close ${m.label}", "This month is over", Lucide.CalendarCheck, onClick = { open(Routes.month(m.month)) }, chevron = true)
        }
        Section("Management", listOf(
            Entry("Reminders", Lucide.MessageSquare),
            Entry("Expenses", Lucide.Wallet),
            Entry("Activity history", Lucide.History),
            Entry("Import tenants", Lucide.FileInput),
        ), open)
        SyncCard(backup, switch, open)
        Note("Diamond House ${BuildConfig.VERSION_NAME}")
    }
}

@Composable
private fun Section(title: String, entries: List<Entry>, open: (String) -> Unit) {
    Text(title, style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(top = 2.dp))
    ListCard(entries) { e ->
        ListRow(e.title, e.subtitle, e.icon, onClick = { open(route(e.title)) }, chevron = e.value == null) {
            if (e.value != null) Text(e.value, style = MaterialTheme.typography.titleSmall)
        }
    }
}

private fun route(title: String) = when (title) {
    "Reminders" -> Routes.reminders()
    "Rooms" -> Routes.rooms()
    "Agreements" -> Routes.agreements()
    "Import tenants" -> Routes.IMPORT
    "Maintenance" -> Routes.REPAIRS
    "Documents" -> Routes.documents()
    "Expenses" -> Routes.expenses()
    else -> Routes.HISTORY
}
