package ir.phonebook.app.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.TextButton
import androidx.compose.material3.Card
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.text.input.KeyboardType
import ir.phonebook.app.core.Digits
import ir.phonebook.app.data.GroupInfo

@Composable
fun GroupsScreen(vm: MainViewModel) {
    val groups by vm.groups.collectAsState()
    var showNew by remember { mutableStateOf(false) }
    var renaming by remember { mutableStateOf<GroupInfo?>(null) }
    var deleting by remember { mutableStateOf<GroupInfo?>(null) }
    var splitting by remember { mutableStateOf<GroupInfo?>(null) }

    Column(Modifier.fillMaxSize()) {
        Button(
            onClick = { showNew = true },
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
        ) { Text("گروه جدید") }

        if (groups.isEmpty()) {
            EmptyState(
                "هنوز گروهی ندارید",
                "گروه بسازید و مخاطبین را در آن‌ها قرار دهید. با ورود فایل اکسل چندبرگی، هر برگه خودکار یک گروه می‌شود.",
            )
        } else {
            LazyColumn(
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                items(groups, key = { it.id }) { g ->
                    Card(Modifier.fillMaxWidth().clickable { vm.showGroup(g.id) }) {
                        Row(
                            Modifier.padding(start = 16.dp, top = 8.dp, bottom = 8.dp, end = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(Modifier.weight(1f)) {
                                Text(g.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                Text("${g.count} نفر", color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            TextButton(onClick = { splitting = g }, enabled = g.count >= 2) { Text("تقسیم") }
                            IconButton(onClick = { renaming = g }) { Icon(Icons.Filled.Edit, contentDescription = "تغییر نام") }
                            IconButton(onClick = { deleting = g }) { Icon(Icons.Filled.Delete, contentDescription = "حذف گروه") }
                        }
                    }
                }
            }
        }
    }

    if (showNew) {
        NameDialog("گروه جدید", "", "ساخت", onConfirm = { vm.createGroup(it) }, onDismiss = { showNew = false })
    }
    renaming?.let { g ->
        NameDialog("تغییر نام گروه", g.name, "ذخیره", onConfirm = { vm.renameGroup(g.id, it) }, onDismiss = { renaming = null })
    }
    splitting?.let { g ->
        var partsText by remember { mutableStateOf("2") }
        var random by remember { mutableStateOf(false) }
        var deleteOriginal by remember { mutableStateOf(false) }
        val parts = partsText.toIntOrNull() ?: 0
        AlertDialog(
            onDismissRequest = { splitting = null },
            title = { Text("تقسیم گروه «${g.name}»") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("گروه به چند بخش مساوی تقسیم می‌شود و هر بخش یک گروه جدید می‌شود. برای تقسیم دستی (انتخاب نفرات)، در تب مخاطبین گروه را باز کنید، چند نفر را انتخاب کنید و «ساخت گروه جدید از این‌ها» را بزنید.")
                    OutlinedTextField(
                        value = partsText,
                        onValueChange = { partsText = Digits.toLatin(it).filter { c -> c in '0'..'9' }.take(2) },
                        label = { Text("تعداد بخش‌ها (۲ تا ${minOf(g.count, 50)})") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(selected = !random, onClick = { random = false }, label = { Text("به ترتیب") })
                        FilterChip(selected = random, onClick = { random = true }, label = { Text("تصادفی") })
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(checked = deleteOriginal, onCheckedChange = { deleteOriginal = it })
                        Text("گروه اصلی بعد از تقسیم حذف شود")
                    }
                }
            },
            confirmButton = {
                TextButton(
                    enabled = parts in 2..minOf(g.count, 50),
                    onClick = {
                        vm.splitGroup(g.id, g.name, parts, random, deleteOriginal)
                        splitting = null
                    },
                ) { Text("تقسیم کن") }
            },
            dismissButton = { TextButton(onClick = { splitting = null }) { Text("انصراف") } },
        )
    }
    deleting?.let { g ->
        ConfirmDialog(
            title = "حذف گروه «${g.name}»",
            text = "فقط خود گروه حذف می‌شود؛ مخاطبین آن در دفترچه باقی می‌مانند.",
            confirmLabel = "حذف گروه",
            onConfirm = { vm.deleteGroup(g.id) },
            onDismiss = { deleting = null },
        )
    }
}
