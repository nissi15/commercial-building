package rw.diamondhouse.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import rw.diamondhouse.data.Backup
import rw.diamondhouse.data.BackupState
import rw.diamondhouse.data.BackupStep
import rw.diamondhouse.data.CloudCopy
import rw.diamondhouse.ui.Routes
import rw.diamondhouse.ui.components.ButtonStyle
import rw.diamondhouse.ui.components.DhCard
import rw.diamondhouse.ui.components.Glyph
import rw.diamondhouse.ui.components.ListCard
import rw.diamondhouse.ui.components.ListRow
import rw.diamondhouse.ui.components.Note
import rw.diamondhouse.ui.components.PrimaryButton
import rw.diamondhouse.ui.components.ScreenTitle
import rw.diamondhouse.ui.components.SubPage
import rw.diamondhouse.ui.components.SumRow
import rw.diamondhouse.ui.components.SwitchRow
import rw.diamondhouse.ui.components.TagTone
import rw.diamondhouse.ui.components.TextRow
import rw.diamondhouse.ui.components.dateText
import rw.diamondhouse.ui.icons.Lucide
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter

private val clock = DateTimeFormatter.ofPattern("HH:mm")

/** "Today 14:05" or "12 Dec 2026, 14:05", in the phone's own time. */
fun momentText(at: Instant): String {
    val t = at.atZone(ZoneId.systemDefault())
    return if (t.toLocalDate() == LocalDate.now()) "Today ${t.format(clock)}" else "${dateText(t.toLocalDate())}, ${t.format(clock)}"
}

private fun count(n: Int, one: String) = if (n == 1) "1 $one" else "$n ${one}s"
private fun CloudCopy.holds() = "${count(tenants, "tenant")} · ${count(payments, "payment")}"

/** The short label on Home, its colour and its icon. */
fun BackupState.tag() = when (step) {
    BackupStep.Sample -> Triple("Sample", TagTone.Neutral, Lucide.Building2)
    BackupStep.NotSetUp, BackupStep.SignedOut, BackupStep.Off -> Triple("Sync off", TagTone.Neutral, Lucide.CloudOff)
    BackupStep.Waiting -> Triple("Not synced", TagTone.Warn, Lucide.CloudOff)
    BackupStep.Saving -> Triple("Syncing", TagTone.Neutral, Lucide.Cloud)
    BackupStep.Saved -> Triple("Synced", TagTone.Good, Lucide.Check)
    BackupStep.Choose -> Triple("Needs you", TagTone.Warn, Lucide.CircleAlert)
}

/** True when only the manager can say which building to use. */
val BackupState.asks get() = step == BackupStep.Choose || step == BackupStep.Sample && copies.isNotEmpty()

/** The sync switch. Nothing else is needed day to day; a second row appears only when there is something to decide. */
@Composable
fun SyncCard(state: BackupState, switch: (Boolean) -> Unit, open: (String) -> Unit) {
    val signedIn = state.step != BackupStep.NotSetUp && state.step != BackupStep.SignedOut
    ListCard(if (state.asks) listOf(false, true) else listOf(false)) { ask ->
        if (ask) ListRow(
            if (state.step == BackupStep.Sample || state.phoneIsEmpty) "Get my building" else "Which building is right?",
            "Saved online ${state.copies.firstOrNull()?.let { momentText(it.savedAt) }.orEmpty()}", Lucide.CircleAlert, onClick = { open(Routes.BACKUP) }, chevron = true,
        ) else SwitchRow("Sync", state.headline(), Lucide.Cloud, signedIn && state.step != BackupStep.Off) { on ->
            when {
                state.step == BackupStep.NotSetUp -> Unit
                signedIn -> switch(on)
                else -> open(Routes.SIGN_IN)
            }
        }
    }
    // "No internet" is already said in the row, and it puts itself right.
    state.problem?.takeIf { it != Backup.NO_INTERNET }?.let { Note(it, error = true) }
}

private fun BackupState.headline() = when (step) {
    BackupStep.NotSetUp -> "Not set up yet"
    BackupStep.SignedOut, BackupStep.Off -> "Off. Kept on this phone only"
    BackupStep.Sample -> "The sample building is not sent"
    BackupStep.Waiting -> if (problem == Backup.NO_INTERNET) "Waiting for internet" else "Not synced yet"
    BackupStep.Saving -> "Syncing…"
    BackupStep.Saved -> savedAt?.let { "Synced · ${momentText(it)}" } ?: "Synced"
    BackupStep.Choose -> "Stopped until you choose"
}

/** Says when something is being done, and stops a second tap. */
private class Work {
    var busy by mutableStateOf(false)
    var error by mutableStateOf<String?>(null)
    fun start(run: (onError: (String) -> Unit, onDone: () -> Unit) -> Unit, done: () -> Unit) {
        if (busy) return
        busy = true; error = null
        run({ busy = false; error = it }, { busy = false; done() })
    }
}

/** The licence code, typed once on each phone. [skip] is there only the first time the app is opened. */
@Composable
fun LicenceScreen(problem: String?, back: () -> Unit, skip: (() -> Unit)?, enter: (String, (String) -> Unit, () -> Unit) -> Unit, done: () -> Unit) {
    // Not saved with the screen: a code must never be written to the phone.
    var code by remember { mutableStateOf("") }
    val work = remember { Work() }
    SubPage(
        back, showBack = skip == null,
        bottom = {
            (work.error ?: problem)?.let { Note(it, error = true) }
            PrimaryButton(if (work.busy) "Checking…" else "Continue", {
                if (code.isBlank()) work.error = "Enter your licence code"
                else work.start({ e, d -> enter(code, e, d) }, done)
            }, icon = Lucide.ArrowRight)
            if (skip != null) PrimaryButton("Use without a code", skip, style = ButtonStyle.Alt)
        },
    ) {
        if (skip != null) Column(
            Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Spacer(Modifier.height(40.dp))
            Glyph(Lucide.Building2, 64.dp)
            Spacer(Modifier.height(6.dp))
            Text("Diamond House", style = MaterialTheme.typography.headlineLarge)
            Text("Owner & manager", style = MaterialTheme.typography.bodyMedium)
            Spacer(Modifier.height(18.dp))
        } else ScreenTitle("Licence code")
        // The password keyboard doesn't learn the code or offer it in other apps.
        FormCard { TextRow(Lucide.LockKeyhole, "Licence code", code, { code = it.take(64); work.error = null }, "Type your code", KeyboardType.Password) }
        Note("The code turns on sync, so your building is also saved online in case the phone is lost. Without it, the app works on this phone only.")
    }
}

/** What to show for the account. An address only appears on a phone that signed in before there were licence codes. */
fun BackupState.licence(): String = when {
    step == BackupStep.NotSetUp || step == BackupStep.SignedOut -> "No licence code yet"
    email == Backup.LICENCE_LOGIN -> "Licence code entered"
    else -> email
}

@Composable
fun AccountScreen(
    state: BackupState, switch: (Boolean) -> Unit, signOut: ((String) -> Unit, () -> Unit) -> Unit, back: () -> Unit, open: (String) -> Unit,
) {
    val work = remember { Work() }
    var sure by rememberSaveable { mutableStateOf(false) }
    val signedIn = state.step != BackupStep.NotSetUp && state.step != BackupStep.SignedOut
    SubPage(
        back, focus = sure,
        bottom = when {
            state.step == BackupStep.SignedOut -> { { PrimaryButton("Enter licence code", { open(Routes.SIGN_IN) }, icon = Lucide.ArrowRight) } }
            signedIn -> { {
                work.error?.let { Note(it, error = true) }
                if (sure) {
                    Note(if (state.step == BackupStep.Saved) "The building stays on this phone, but changes won't be synced." else "The last changes may not be online yet. They stay on this phone.")
                    PrimaryButton("Yes, remove it", { work.start(signOut) { sure = false } }, style = ButtonStyle.Danger)
                    PrimaryButton("Cancel", { sure = false }, style = ButtonStyle.Alt)
                } else PrimaryButton(if (state.email == Backup.LICENCE_LOGIN) "Remove licence code" else "Sign out of this email", { sure = true }, style = ButtonStyle.Alt)
            } }
            else -> null
        },
    ) {
        ScreenTitle("Account")
        DhCard(Modifier.fillMaxWidth()) {
            Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Glyph(Lucide.UserRound, 56.dp)
                Text("Owner & manager", style = MaterialTheme.typography.headlineSmall)
                Text(state.licence(), style = MaterialTheme.typography.bodyMedium, textAlign = TextAlign.Center)
            }
        }
        SyncCard(state, switch, open)
        if (!state.asks && state.step != BackupStep.Off && state.copies.isNotEmpty()) ListCard(listOf(Unit)) {
            ListRow("Older copies", "Go back to an earlier day", Lucide.History, onClick = { open(Routes.BACKUP) }, chevron = true)
        }
    }
}

/** The copies kept online. It also asks which building to use, when only the manager can say. */
@Composable
fun BackupScreen(
    state: BackupState, device: String, keepPhone: ((String) -> Unit, () -> Unit) -> Unit, back: () -> Unit, open: (String) -> Unit,
) {
    val work = remember { Work() }
    val newest = state.copies.firstOrNull()
    val fresh = state.step == BackupStep.Sample || state.phoneIsEmpty
    SubPage(
        back,
        bottom = if (!state.asks) null else { {
            work.error?.let { Note(it, error = true) }
            if (newest != null) PrimaryButton(if (fresh) "Get my building" else "Use the online copy", { open(Routes.restore(newest.revision)) }, icon = Lucide.Cloud)
            if (!fresh) PrimaryButton(if (work.busy) "Saving…" else "Keep this phone's building", { work.start(keepPhone, back) }, icon = Lucide.Smartphone, style = ButtonStyle.Alt)
        } },
    ) {
        ScreenTitle(if (!state.asks) "Older copies" else if (fresh) "Get my building" else "Which building is right?")
        if (state.asks) Note(
            if (fresh) "Your building is saved online. Get it to use it on this phone."
            else "The online copy was not made from what is on this phone. Choose one. The other is kept in this list.",
        )
        ListCard(state.copies, "No copies online yet") { c ->
            ListRow(
                momentText(c.savedAt), c.holds() + if (c.device != device) " · other phone" else "", Lucide.History,
                onClick = { open(Routes.restore(c.revision)) }, chevron = true,
            )
        }
        Note("The last copy of each day is kept for 60 days, then the last of each month. Tap one to go back to it.")
    }
}

/** Asks before putting an online copy on this phone. */
@Composable
fun RestoreScreen(
    state: BackupState, revision: Long, restore: (Long, (String) -> Unit, () -> Unit) -> Unit, back: () -> Unit, done: () -> Unit,
) {
    val copy = state.copies.firstOrNull { it.revision == revision }
    val work = remember { Work() }
    // Sample and empty phones have nothing to lose.
    val replaces = state.step != BackupStep.Sample && !state.phoneIsEmpty
    SubPage(
        back,
        bottom = {
            work.error?.let { Note(it, error = true) }
            if (copy != null) PrimaryButton(
                if (work.busy) "Getting it…" else "Yes, use this copy", { work.start({ e, d -> restore(revision, e, d) }, done) },
                icon = Lucide.Cloud, style = if (replaces) ButtonStyle.Danger else ButtonStyle.Primary,
            )
            PrimaryButton("Cancel", back, style = ButtonStyle.Alt)
        },
    ) {
        ScreenTitle("Use this copy?")
        if (copy == null) Note("This copy is no longer kept.") else {
            DhCard(Modifier.fillMaxWidth(), spacing = 4.dp) {
                SumRow("Saved", momentText(copy.savedAt))
                SumRow("Tenants", copy.tenants.toString())
                SumRow("Payments", copy.payments.toString())
            }
            Note(
                if (replaces) "It replaces what is on this phone, including payments recorded after it. What is on the phone now is saved online first, so you can come back to it."
                else "Your building will be on this phone, with all its tenants, payments and receipts.",
            )
        }
    }
}
