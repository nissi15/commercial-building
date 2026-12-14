package rw.diamondhouse.ui.screens

import rw.diamondhouse.ui.icons.Lucide
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import rw.diamondhouse.ui.components.CircleButton
import rw.diamondhouse.ui.components.DhCard
import rw.diamondhouse.ui.components.ScreenTitle
import rw.diamondhouse.ui.theme.Dh

/** Scrollable page for a bottom-tab screen. Leaves room for the floating nav bar. */
@Composable
fun TabPage(content: @Composable ColumnScope.() -> Unit) {
    Column(
        Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 14.dp),
        verticalArrangement = Arrangement.spacedBy(11.dp),
    ) {
        Spacer(Modifier.height(2.dp))
        content()
        Spacer(Modifier.height(110.dp))
    }
}

@Composable
fun SearchField(value: String, onChange: (String) -> Unit, placeholder: String) {
    val shape = RoundedCornerShape(16.dp)
    Row(
        Modifier.fillMaxWidth()
            .shadow(3.dp, shape, ambientColor = Color(0x10172441), spotColor = Color(0x10172441))
            .clip(shape).background(Dh.Card).padding(horizontal = 14.dp, vertical = 13.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(Lucide.Search, null, tint = Dh.Muted, modifier = Modifier.size(19.dp))
        Box(Modifier.weight(1f).padding(start = 9.dp)) {
            if (value.isEmpty()) Text(placeholder, style = MaterialTheme.typography.bodyLarge, color = Dh.Muted)
            BasicTextField(value, onChange, singleLine = true, textStyle = MaterialTheme.typography.bodyLarge, modifier = Modifier.fillMaxWidth())
        }
    }
}

/** Stand-in for screens that arrive in step 3. Shows the name so navigation can be checked. */
@Composable
fun ComingSoonScreen(title: String, back: () -> Unit) {
    Column(
        Modifier.fillMaxSize().statusBarsPadding().padding(horizontal = 14.dp),
        verticalArrangement = Arrangement.spacedBy(11.dp),
    ) {
        Spacer(Modifier.height(6.dp))
        CircleButton(Lucide.ArrowLeft, "Back", back)
        ScreenTitle(title, "Coming in a later step")
        DhCard {
            Text("This screen is in the design PDF and will be built after the data layer.", style = MaterialTheme.typography.bodyMedium)
        }
    }
}
