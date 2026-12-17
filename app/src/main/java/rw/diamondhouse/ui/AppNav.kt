package rw.diamondhouse.ui

import rw.diamondhouse.ui.components.ToastHost
import rw.diamondhouse.ui.components.LocalToast
import androidx.compose.runtime.remember
import androidx.compose.runtime.CompositionLocalProvider
import rw.diamondhouse.ui.icons.Doodles
import rw.diamondhouse.ui.icons.Lucide
import android.os.Bundle
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.zIndex
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NamedNavArgument
import androidx.navigation.NavType
import androidx.navigation.navArgument
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import rw.diamondhouse.data.BackupStep
import rw.diamondhouse.domain.Books
import rw.diamondhouse.ui.components.pressable
import rw.diamondhouse.ui.screens.AccountScreen
import rw.diamondhouse.ui.screens.AgreementScreen
import rw.diamondhouse.ui.screens.BackupScreen
import rw.diamondhouse.ui.screens.RestoreScreen
import rw.diamondhouse.ui.screens.LicenceScreen
import rw.diamondhouse.ui.screens.AgreementsScreen
import rw.diamondhouse.ui.screens.ArchiveScreen
import rw.diamondhouse.ui.screens.ChangeRentScreen
import rw.diamondhouse.ui.screens.AddDocumentScreen
import rw.diamondhouse.ui.screens.ChangeScreen
import rw.diamondhouse.ui.screens.CompareScreen
import rw.diamondhouse.ui.screens.DocumentScreen
import rw.diamondhouse.ui.screens.DocumentsScreen
import rw.diamondhouse.ui.screens.EditExpenseScreen
import rw.diamondhouse.ui.screens.EditRepairScreen
import rw.diamondhouse.ui.screens.ExpenseScreen
import rw.diamondhouse.ui.screens.ExpensesScreen
import rw.diamondhouse.ui.screens.HistoryScreen
import rw.diamondhouse.ui.screens.PeriodScreen
import rw.diamondhouse.ui.screens.RepairScreen
import rw.diamondhouse.ui.screens.RepairsScreen
import rw.diamondhouse.ui.screens.EditTenantScreen
import rw.diamondhouse.ui.screens.EndAgreementScreen
import rw.diamondhouse.ui.screens.HomeScreen
import rw.diamondhouse.ui.screens.AgreementEndedScreen
import rw.diamondhouse.ui.screens.ImportReviewScreen
import rw.diamondhouse.ui.screens.ImportScreen
import rw.diamondhouse.ui.screens.MoneyScreen
import rw.diamondhouse.ui.screens.MonthScreen
import rw.diamondhouse.ui.screens.MoreScreen
import rw.diamondhouse.ui.screens.asks
import rw.diamondhouse.ui.screens.NewRoomScreen
import rw.diamondhouse.ui.screens.NewTenantScreen
import rw.diamondhouse.ui.screens.RenewScreen
import rw.diamondhouse.ui.screens.RoomScreen
import rw.diamondhouse.ui.screens.RoomsScreen
import rw.diamondhouse.ui.screens.TenantDetailsScreen
import rw.diamondhouse.ui.screens.TenantsScreen
import rw.diamondhouse.ui.screens.DueScreen
import rw.diamondhouse.ui.screens.PayScreen
import rw.diamondhouse.ui.screens.PickTenantScreen
import rw.diamondhouse.ui.screens.ReceiptScreen
import rw.diamondhouse.ui.screens.ReceiptsScreen
import rw.diamondhouse.ui.screens.RemindersScreen
import rw.diamondhouse.ui.screens.ReverseScreen
import rw.diamondhouse.ui.screens.SavedScreen
import rw.diamondhouse.ui.screens.StatementScreen
import rw.diamondhouse.ui.screens.StatusScreen
import rw.diamondhouse.ui.screens.TenantScreen
import rw.diamondhouse.ui.theme.Dh
import java.time.LocalDate
import java.time.YearMonth

private data class Tab(val route: String, val icon: ImageVector, val label: String)

private val tabs = listOf(
    Tab(Routes.HOME, Lucide.House, "Home"),
    Tab(Routes.TENANTS, Lucide.Users, "Tenants"),
    Tab(Routes.MONEY, Lucide.ChartNoAxesColumn, "Money"),
    Tab(Routes.MORE, Lucide.Settings, "More"),
)

private fun text(name: String) = navArgument(name) { defaultValue = "" }
private fun Bundle.month(): YearMonth? = getString("month")?.takeIf { it.isNotEmpty() }?.let(YearMonth::parse)
private fun number(name: String) = navArgument(name) { type = NavType.LongType; defaultValue = -1L }

@Composable
fun DiamondHouseApp(vm: BooksViewModel = viewModel(factory = BooksViewModel.Factory)) {
    val books by vm.books.collectAsStateWithLifecycle()
    val online by vm.backup.state.collectAsStateWithLifecycle()
    var justSignedIn by rememberSaveable { mutableStateOf(false) }
    var welcomed by rememberSaveable { mutableStateOf(vm.settings.welcomed || online.step != BackupStep.SignedOut) }
    if (!welcomed) {
        val enter = { vm.settings.welcomed = true; welcomed = true }
        LicenceScreen(online.problem, {}, enter, { code, error, done -> vm.online(error, done) { enterCode(code) } }, { justSignedIn = true; enter() })
        return
    }
    val nav = rememberNavController()
    val entry by nav.currentBackStackEntryAsState()
    val current = entry?.destination?.route
    val open: (String) -> Unit = { route -> nav.navigate(route) }
    val back: () -> Unit = { nav.popBackStack() }
    // The month Home shows. Empty is the current one.
    var period by rememberSaveable { mutableStateOf("") }
    val switch: (Boolean) -> Unit = { on -> vm.online({}, {}) { switch(on) } }
    // A new phone goes straight to the building waiting online.
    LaunchedEffect(justSignedIn) {
        if (justSignedIn && vm.backup.state.value.asks) open(Routes.BACKUP)
        justSignedIn = false
    }

    // The message that drops from the top. The time makes the same message show again.
    val toast = remember { mutableStateOf<Pair<String, Long>?>(null) }
    CompositionLocalProvider(LocalToast provides { text -> toast.value = text to System.nanoTime() }) {
    Box(Modifier.fillMaxSize().background(Dh.Canvas)) {
        NavHost(
            nav, startDestination = "home",
            enterTransition = { fadeIn(tween(160)) }, exitTransition = { fadeOut(tween(120)) },
            popEnterTransition = { fadeIn(tween(160)) }, popExitTransition = { fadeOut(tween(120)) },
        ) {
            fun page(route: String, vararg args: NamedNavArgument, content: @Composable (Books, Bundle) -> Unit) {
                composable(route, args.toList()) { e -> books?.let { content(it, e.arguments ?: Bundle.EMPTY) } }
            }
            page(Routes.HOME) { b, _ -> HomeScreen(b, online, period.takeIf { it.isNotEmpty() }?.let(YearMonth::parse), { period = "" }, open) }
            page(Routes.TENANTS) { b, _ -> TenantsScreen(b, open) }
            page(Routes.MONEY) { b, _ -> MoneyScreen(b, open) }
            page(Routes.MORE) { b, _ -> MoreScreen(b, online, switch, open) }

            page(Routes.PICK) { b, _ -> PickTenantScreen(b, back, open) }
            page(Routes.PAY, number("id")) { b, a ->
                PayScreen(b, a.getLong("id"), back) { draft, onError ->
                    vm.record(draft, onError) { id ->
                        // The form leaves the stack, so Back cannot save the same payment again.
                        nav.navigate(Routes.saved(id)) { popUpTo(Routes.PAY) { inclusive = true } }
                    }
                }
            }
            page(Routes.SAVED, number("id")) { b, a ->
                // Back to where recording started, skipping Choose tenant.
                SavedScreen(b, a.getLong("id"), { if (!nav.popBackStack(Routes.PICK, inclusive = true)) nav.popBackStack() }, open)
            }
            page(Routes.RECEIPT, number("id")) { b, a -> ReceiptScreen(b, a.getLong("id"), back, open) }
            page(Routes.REVERSE, number("id")) { b, a ->
                val id = a.getLong("id")
                ReverseScreen(b, id, back) { reason, onError -> vm.reverse(id, reason, onError) { nav.popBackStack() } }
            }
            page(Routes.TENANT, number("id")) { b, a -> TenantScreen(b, a.getLong("id"), back, open) }
            page(Routes.STATEMENT, number("id")) { b, a -> StatementScreen(b, a.getLong("id"), back, open) }
            page(Routes.DUE) { b, _ -> DueScreen(b, back, open) }
            page(Routes.STATUS, text("month")) { b, a -> StatusScreen(b, a.month(), back, open) }
            page(Routes.RECEIPTS, number("tenant"), navArgument("month") { defaultValue = "" }) { b, a ->
                ReceiptsScreen(b, a.getLong("tenant").takeIf { it > 0 }, a.month(), back, open)
            }
            page(Routes.REMINDERS, number("tenant")) { b, a ->
                RemindersScreen(
                    b, a.getLong("tenant").takeIf { it > 0 },
                    vm.settings.reminderTemplate, { vm.settings.reminderTemplate = it }, back,
                )
            }
            page(Routes.NEW_TENANT, text("room")) { b, a ->
                NewTenantScreen(b, a.getString("room").orEmpty(), vm.save, back) { id ->
                    nav.navigate(Routes.tenant(id)) { popUpTo(Routes.NEW_TENANT) { inclusive = true } }
                }
            }
            page(Routes.DETAILS, number("id")) { b, a -> TenantDetailsScreen(b, a.getLong("id"), back, open) }
            page(Routes.EDIT_TENANT, number("id")) { b, a -> EditTenantScreen(b, a.getLong("id"), vm.save, back) }
            page(Routes.ARCHIVE, number("id")) { b, a ->
                // The tenant's own page is gone once they are archived, so go back past it.
                ArchiveScreen(b, a.getLong("id"), vm.save, back) {
                    if (!nav.popBackStack(Routes.TENANT, inclusive = true)) nav.popBackStack(Routes.HOME, inclusive = false)
                }
            }
            page(Routes.AGREEMENTS, text("archived")) { b, a -> AgreementsScreen(b, a.getString("archived") == "true", vm.save, back, open) }
            page(Routes.AGREEMENT, number("id")) { b, a -> AgreementScreen(b, a.getLong("id"), vm.save, back, open) }
            page(Routes.CHANGE_RENT, number("id")) { b, a -> ChangeRentScreen(b, a.getLong("id"), vm.save, back) }
            page(Routes.RENEW, number("id")) { b, a -> RenewScreen(b, a.getLong("id"), vm.save, back) }
            page(Routes.END_AGREEMENT, number("id")) { b, a ->
                val id = a.getLong("id")
                EndAgreementScreen(b, id, vm.save, back) {
                    nav.navigate(Routes.agreementEnded(id)) { popUpTo(Routes.END_AGREEMENT) { inclusive = true } }
                }
            }
            page(Routes.AGREEMENT_ENDED, number("id")) { b, a -> AgreementEndedScreen(b, a.getLong("id"), back, open) }
            page(Routes.ROOMS, text("vacant")) { b, a -> RoomsScreen(b, a.getString("vacant") == "true", back, open) }
            page(Routes.ROOM, text("code")) { b, a -> RoomScreen(b, a.getString("code").orEmpty(), vm.save, back, open) }
            page(Routes.NEW_ROOM) { _, _ -> NewRoomScreen(vm.save, back) }
            page(Routes.MONTH, text("month")) { b, a -> MonthScreen(b, YearMonth.parse(a.getString("month")), vm.save, back, open) }
            val toTenants = {
                nav.popBackStack(Routes.HOME, inclusive = false)
                nav.navigate(Routes.TENANTS) { launchSingleTop = true }
            }
            page(Routes.IMPORT) { _, _ ->
                val sample by vm.settings.sampleMode.collectAsStateWithLifecycle()
                ImportScreen(
                    LocalDate.now(), sample,
                    { source, onError -> vm.readList(source, onError) { nav.navigate(Routes.IMPORT_REVIEW) } },
                    vm.save, back, toTenants,
                )
            }
            page(Routes.IMPORT_REVIEW) { b, _ ->
                val sample by vm.settings.sampleMode.collectAsStateWithLifecycle()
                val rows by vm.importRows.collectAsStateWithLifecycle()
                val read = rows
                // The rows live in memory only. If Android closed the app, the file has to be chosen again.
                if (read == null) LaunchedEffect(Unit) { back() }
                else ImportReviewScreen(b, read, sample, vm::changeImportRow, vm.save, back, toTenants)
            }
            page(Routes.ACCOUNT) { _, _ -> AccountScreen(online, switch, { error, done -> vm.online(error, done) { signOut() } }, back, open) }
            page(Routes.SIGN_IN) { _, _ ->
                LicenceScreen(online.problem, back, null, { code, error, done -> vm.online(error, done) { enterCode(code) } }) {
                    back()
                    if (vm.backup.state.value.asks) open(Routes.BACKUP)
                }
            }
            page(Routes.BACKUP) { _, _ ->
                BackupScreen(online, vm.backup.device, { error, done -> vm.online(error, done) { keepThisPhone() } }, back, open)
            }
            page(Routes.RESTORE, number("id")) { _, a ->
                RestoreScreen(online, a.getLong("id"), { revision, error, done -> vm.online(error, done) { restore(revision) } }, back) {
                    nav.popBackStack(Routes.HOME, inclusive = false)
                }
            }
            page(Routes.EXPENSES, text("month")) { b, a -> ExpensesScreen(b, a.month(), back, open) }
            page(Routes.EXPENSE, number("id")) { b, a -> ExpenseScreen(b, a.getLong("id"), vm.save, back, open) }
            page(Routes.EDIT_EXPENSE, number("id")) { b, a -> EditExpenseScreen(b, a.getLong("id"), vm.save, back) }
            page(Routes.REPAIRS) { b, _ -> RepairsScreen(b, back, open) }
            page(Routes.REPAIR, number("id")) { b, a -> RepairScreen(b, a.getLong("id"), vm.save, back, open) }
            page(Routes.EDIT_REPAIR, number("id"), text("room")) { b, a -> EditRepairScreen(b, a.getLong("id"), a.getString("room").orEmpty(), vm.save, back) }
            page(Routes.DOCUMENTS, number("tenant")) { b, a -> DocumentsScreen(b, a.getLong("tenant").takeIf { it > 0 }, back, open) }
            page(Routes.DOCUMENT, number("id")) { b, a -> DocumentScreen(b, a.getLong("id"), vm.documents, vm::removeDocument, back, open) }
            page(Routes.ADD_DOCUMENT, number("tenant")) { b, a ->
                AddDocumentScreen(b, a.getLong("tenant").takeIf { it > 0 }, vm.documents::nameOf, vm::addDocument, back)
            }
            page(Routes.HISTORY) { b, _ -> HistoryScreen(b, back, open) }
            page(Routes.CHANGE, number("id")) { b, a -> ChangeScreen(b, a.getLong("id"), back, open) }
            page(Routes.PERIOD) { b, _ ->
                PeriodScreen(b, period.takeIf { it.isNotEmpty() }?.let(YearMonth::parse) ?: b.current.month, { m ->
                    period = if (m == b.current.month) "" else m.toString()
                    back()
                }, back, open)
            }
            page(Routes.COMPARE) { b, _ -> CompareScreen(b, back, open) }
        }
        // A tenant's page keeps the bar with Tenants lit, as in the design.
        val tab = if (current == Routes.TENANT) Routes.TENANTS else current
        val showBar = tabs.any { it.route == tab }
        if (showBar) {
            // Cards fade out before the phone's own buttons, so the two never overlap.
            Column(Modifier.align(Alignment.BottomCenter).fillMaxWidth()) {
                Box(Modifier.fillMaxWidth().height(36.dp).background(Brush.verticalGradient(listOf(Dh.Canvas.copy(alpha = 0f), Dh.Canvas))))
                Spacer(Modifier.fillMaxWidth().background(Dh.Canvas).navigationBarsPadding())
            }
        }
        if (current == "home") {
            Image(
                Doodles.Cash, null,
                // Sits low beside the bar and tucks under its left end, as in the design.
                Modifier.align(Alignment.BottomStart).navigationBarsPadding()
                    .padding(start = 8.dp, bottom = 12.dp).size(56.dp).zIndex(0.5f),
            )
        }
        if (showBar) {
            FloatingNav(tab) { route ->
                // Home is the base of the stack. Other tabs sit one level above it,
                // so Back from any tab returns Home, and Back from Home leaves the app.
                if (route == "home") nav.popBackStack("home", inclusive = false)
                else nav.navigate(route) {
                    popUpTo("home")
                    launchSingleTop = true
                }
            }
        }
        ToastHost(toast)
    }
    }
}

/** The floating pill bar from the design: four icons, the active one on a grey circle. */
@Composable
private fun androidx.compose.foundation.layout.BoxScope.FloatingNav(current: String?, go: (String) -> Unit) {
    Row(
        Modifier
            .align(Alignment.BottomCenter)
            .zIndex(1f)
            .navigationBarsPadding()
            .padding(bottom = 14.dp)
            .width(300.dp)
            .shadow(18.dp, CircleShape, ambientColor = Color(0x1F21293D), spotColor = Color(0x4021293D))
            .clip(CircleShape)
            .background(Color.White)
            .padding(horizontal = 9.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        tabs.forEach { tab ->
            val on = tab.route == current
            Box(
                Modifier.size(50.dp).clip(CircleShape)
                    .background(if (on) Dh.AccentSoft else Color.Transparent)
                    .semantics { selected = on; role = Role.Tab }
                    .pressable { go(tab.route) },
                contentAlignment = Alignment.Center,
            ) { Icon(tab.icon, tab.label, tint = if (on) Dh.Accent else Dh.Muted, modifier = Modifier.size(22.dp)) }
        }
    }
}
