package rw.diamondhouse.ui.screens

import rw.diamondhouse.ui.icons.Lucide
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.offset
import androidx.compose.ui.zIndex
import rw.diamondhouse.ui.icons.Doodles
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import rw.diamondhouse.data.SampleData
import rw.diamondhouse.ui.components.CircleButton
import rw.diamondhouse.ui.components.DhCard
import rw.diamondhouse.ui.components.ListCard
import rw.diamondhouse.ui.components.ListRow
import rw.diamondhouse.ui.components.Money
import rw.diamondhouse.ui.components.PrimaryButton
import rw.diamondhouse.ui.components.pressable
import rw.diamondhouse.ui.components.rwf
import rw.diamondhouse.ui.components.rwfShort
import rw.diamondhouse.ui.theme.Dh

@Composable
fun MoneyScreen(open: (String) -> Unit) {
    TabPage {
        Row(Modifier.fillMaxWidth().padding(top = 6.dp).zIndex(1f), verticalAlignment = Alignment.Top) {
            Column(Modifier.weight(1f)) {
                Text("Money", style = MaterialTheme.typography.headlineLarge)
                Row(Modifier.pressable { open("Monthly totals") }, verticalAlignment = Alignment.CenterVertically) {
                    Text(SampleData.MONTH, style = MaterialTheme.typography.bodyMedium)
                    Icon(Lucide.ChevronDown, null, tint = Dh.Muted, modifier = Modifier.size(17.dp))
                }
            }
            Image(Doodles.Cloud, null, Modifier.padding(end = 6.dp).size(92.dp, 64.dp).offset(y = 16.dp))
            CircleButton(Lucide.ReceiptText, "All receipts", { open("All receipts") })
        }

        DhCard {
            Text("Rent collected", style = MaterialTheme.typography.bodyMedium)
            Money(SampleData.RENT_COLLECTED)
            Line("Outstanding", SampleData.outstanding)
            Line("Expenses", SampleData.EXPENSES_TOTAL)
            PrimaryButton("Record payment", { open("Choose tenant") }, icon = Lucide.Plus)
        }

        Row(horizontalArrangement = Arrangement.spacedBy(11.dp)) {
            Stat(Lucide.Wallet, SampleData.PAYMENT_COUNT.toString(), "Payments", Modifier.weight(1f)) { open("Payment history") }
            Stat(Lucide.ChartNoAxesColumn, rwfShort(SampleData.EXPENSES_TOTAL), "Expenses", Modifier.weight(1f)) { open("Expenses") }
        }

        Row(Modifier.fillMaxWidth().padding(top = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("Recent payments", style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
            Text("View all", style = MaterialTheme.typography.labelMedium, modifier = Modifier.pressable { open("Payment history") })
        }
        ListCard(SampleData.recentPayments) { p ->
            ListRow(p.tenant, "${p.date} · ${p.method}", Lucide.ArrowDownLeft, onClick = { open("Receipt") }) {
                Column(horizontalAlignment = Alignment.End) {
                    Text(rwf(p.amount), style = MaterialTheme.typography.titleSmall)
                    Text(p.receipt, style = MaterialTheme.typography.bodySmall)
                }
            }
        }
    }
}

@Composable
private fun Line(label: String, amount: Long) {
    Row(Modifier.fillMaxWidth()) {
        Text(label, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
        Text("${rwf(amount)} RWF", style = MaterialTheme.typography.titleSmall)
    }
}
