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
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.foundation.layout.Row
import rw.diamondhouse.ui.components.CornerPanel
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

/** Sign in with an email and password, once on each phone. [skip] is there only the first time the app is opened. */
@Composable
fun SignInScreen(
    problem: String?, lastEmail: String?, back: () -> Unit, skip: (() -> Unit)?,
    enter: (String, String, (String) -> Unit, () -> Unit) -> Unit, done: () -> Unit,
) {
    var email by rememberSaveable { mutableStateOf(lastEmail.orEmpty()) }
    // Not saved with the screen: a password must never be written to the phone.
    var password by remember { mutableStateOf("") }
    val work = remember { Work() }
    SubPage(
        back, showBack = skip == null,
        bottom = {
            (work.error ?: problem)?.let { Note(it, error = true) }
            PrimaryButton(if (work.busy) "Signing in…" else "Sign in", {
                when {
                    email.isBlank() -> work.error = "Enter your email"
                    password.isEmpty() -> work.error = "Enter your password"
                    else -> work.start({ e, d -> enter(email.trim(), password, e, d) }, done)
                }
            }, icon = Lucide.ArrowRight)
            if (skip != null) PrimaryButton("Use without signing in", skip, style = ButtonStyle.Alt)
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
        } else ScreenTitle("Sign in")
        FormCard {
            TextRow(Lucide.Mail, "Email", email, { email = it.take(120); work.error = null }, "you@example.com", KeyboardType.Email)
            // The password keyboard doesn't learn it or offer it in other apps.
            TextRow(Lucide.LockKeyhole, "Password", password, { password = it.take(128); work.error = null }, "Your password", KeyboardType.Password, PasswordVisualTransformation())
        }
        Note("Signing in turns on sync, so your building is also saved online in case the phone is lost. Without it, the app works on this phone only.")
    }
}

/** Who is signed in, for the account panel. */
fun BackupState.who(): String = when (step) {
    BackupStep.NotSetUp, BackupStep.SignedOut -> "Not signed in"
    else -> email
}

/**
 * The account, opened from Settings. It grows out of the account button like the bell's panel on Home:
 * who is signed in, the sync switch, older copies, and signing in or out.
 */
@Composable
fun AccountPanel(
    state: BackupState, switch: (Boolean) -> Unit, signOut: ((String) -> Unit, () -> Unit) -> Unit, close: () -> Unit, open: (String) -> Unit,
) {
    val work = remember { Work() }
    var sure by rememberSaveable { mutableStateOf(false) }
    val signedIn = state.step != BackupStep.NotSetUp && state.step != BackupStep.SignedOut
    CornerPanel("Account", close, icon = Lucide.UserRound) { shut ->
        val go: (String) -> Unit = { route -> shut { open(route) } }
        DhCard(Modifier.fillMaxWidth()) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                Glyph(Lucide.UserRound, 52.dp)
                Column(Modifier.weight(1f)) {
                    Text("Owner & manager", style = MaterialTheme.typography.titleMedium)
                    Text(state.who(), style = MaterialTheme.typography.bodyMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        }
        SyncCard(state, switch, go)
        if (!state.asks && state.step != BackupStep.Off && state.copies.isNotEmpty()) ListCard(listOf(Unit)) {
            ListRow("Older copies", "Go back to an earlier day", Lucide.History, onClick = { go(Routes.BACKUP) }, chevron = true)
        }
        work.error?.let { Note(it, error = true) }
        when {
            state.step == BackupStep.SignedOut -> PrimaryButton("Sign in", { go(Routes.SIGN_IN) }, icon = Lucide.ArrowRight)
            signedIn && sure -> {
                Note(if (state.step == BackupStep.Saved) "The building stays on this phone, but changes won't be synced." else "The last changes may not be online yet. They stay on this phone.")
                PrimaryButton("Yes, sign out", { work.start(signOut) { sure = false } }, style = ButtonStyle.Danger)
                PrimaryButton("Cancel", { sure = false }, style = ButtonStyle.Alt)
            }
            signedIn -> PrimaryButton("Sign out", { sure = true }, style = ButtonStyle.Alt)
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
