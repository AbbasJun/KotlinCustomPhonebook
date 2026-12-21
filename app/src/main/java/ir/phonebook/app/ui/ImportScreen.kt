@file:OptIn(ExperimentalMaterial3Api::class)

package ir.phonebook.app.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import ir.phonebook.app.core.ContactField
import ir.phonebook.app.core.XlsxWriter

@Composable
fun ImportScreen(vm: MainViewModel, s: ImportSession) {
    val mobileMapped = ContactField.Mobile in s.mapping

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("ورود از فایل") },
                navigationIcon = {
                    IconButton(onClick = { vm.cancelImport() }) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "انصراف") }
                },
            )
        },
        bottomBar = {
            Column(
                Modifier
                    .navigationBarsPadding()
                    .padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                if (!mobileMapped) {
                    Text("برای ادامه، یکی از ستون‌ها را «موبایل» انتخاب کنید.", color = MaterialTheme.colorScheme.error)
                }
                Button(onClick = { vm.runImport() }, enabled = mobileMapped, modifier = Modifier.fillMaxWidth()) {
                    Text("شروع ورود اطلاعات")
                }
            }
        },
    ) { padding ->
        LazyColumn(
            Modifier.padding(padding),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            item {
                Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer)) {
                    Column(Modifier.padding(12.dp)) {
                        Text(s.fileName, fontWeight = FontWeight.Bold)
                        Text("${s.sheets.size} برگه • ${s.sheets.sumOf { it.rows.size }} ردیف")
                    }
                }
            }

            item { SectionTitle("۱) برگه‌ها و گروه‌ها") }
            item {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text("هر برگه یک گروه باشد", Modifier.weight(1f))
                    Switch(checked = s.assignGroups, onCheckedChange = { s.assignGroups = it })
                }
            }
            itemsIndexed(s.sheets) { i, sheet ->
                Card(Modifier.fillMaxWidth()) {
                    Row(Modifier.padding(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(checked = s.includes[i], onCheckedChange = { s.includes[i] = it })
                        Column(Modifier.weight(1f)) {
                            if (s.assignGroups) {
                                OutlinedTextField(
                                    value = s.groupNames[i],
                                    onValueChange = { s.groupNames[i] = it },
                                    label = { Text("نام گروه (برگه: ${sheet.name})") },
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth(),
                                )
                            } else {
                                Text(sheet.name, fontWeight = FontWeight.Medium)
                            }
                            Text("${sheet.rows.size} ردیف", style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
            }

            item { SectionTitle("۲) ستون‌های فایل") }
            item {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text("ردیف اول، عنوان ستون‌هاست", Modifier.weight(1f))
                    Switch(checked = s.hasHeader, onCheckedChange = { s.hasHeader = it })
                }
            }
            item {
                Text(
                    "برای هر ستون مشخص کنید چه اطلاعاتی دارد. ستون‌هایی که لازم ندارید روی «نادیده گرفتن» بمانند.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            itemsIndexed(List(s.columns) { it }) { _, col ->
                val firstSheet = s.sheets.firstOrNull { it.rows.isNotEmpty() }
                val header = if (s.hasHeader) firstSheet?.rows?.firstOrNull()?.getOrNull(col).orEmpty() else ""
                val sample = firstSheet?.rows
                    ?.drop(if (s.hasHeader) 1 else 0)
                    ?.take(4)
                    ?.mapNotNull { it.getOrNull(col)?.takeIf { v -> v.isNotBlank() } }
                    ?.joinToString("  ،  ")
                    .orEmpty()
                Card(Modifier.fillMaxWidth()) {
                    Row(Modifier.padding(10.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Column(Modifier.weight(1f)) {
                            Text(
                                "ستون ${XlsxWriter.columnName(col)}" + if (header.isNotEmpty()) " — $header" else "",
                                fontWeight = FontWeight.Bold,
                            )
                            Text(
                                sample.ifEmpty { "(خالی)" },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 2,
                            )
                        }
                        FieldDropdown(
                            value = s.mapping.getOrNull(col),
                            onSelect = { s.setMapping(col, it) },
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }

            item { SectionTitle("۳) شمارهٔ تکراری") }
            item {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text("اگر شماره از قبل در دفترچه بود، اطلاعات جدید روی آن بنشیند", Modifier.weight(1f))
                    Switch(checked = s.overwrite, onCheckedChange = { s.overwrite = it })
                }
            }
            item {
                Text(
                    "شماره‌ها خودکار به قالب 09xxxxxxxxx تبدیل می‌شوند (ارقام فارسی، +98 و صفر ابتدایی). ردیف‌هایی که شمارهٔ موبایل معتبر ندارند وارد نمی‌شوند و در پایان گزارش می‌شوند.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}
