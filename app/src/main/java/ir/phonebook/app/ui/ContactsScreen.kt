@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)

package ir.phonebook.app.ui

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import ir.phonebook.app.data.Contact

@Composable
fun ContactsScreen(vm: MainViewModel, onPickFile: () -> Unit, onPickFolder: () -> Unit) {
    val contacts by vm.visibleContacts.collectAsState()
    val groups by vm.groups.collectAsState()
    val total by vm.totalContacts.collectAsState()
    val query by vm.query.collectAsState()
    val filter by vm.groupFilter.collectAsState()

    var pickGroup by remember { mutableStateOf(false) }
    var confirmDelete by remember { mutableStateOf(false) }
    var newGroupFromSelection by remember { mutableStateOf(false) }

    Box(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize()) {
            if (total == 0) {
                EmptyState(
                    title = "هنوز مخاطبی ندارید",
                    body = "می‌توانید فایل اکسل (xlsx / xls)، CSV یا TXT را وارد کنید یا مخاطب را دستی اضافه کنید. اگر هر برگهٔ اکسل یک گروه باشد، گروه‌ها خودکار ساخته می‌شوند.",
                ) {
                    Button(onClick = onPickFile, modifier = Modifier.fillMaxWidth()) { Text("ورود از فایل اکسل") }
                    OutlinedButton(onClick = { vm.overlay = Overlay.ContactEditor(null) }, modifier = Modifier.fillMaxWidth()) {
                        Text("افزودن دستی مخاطب")
                    }
                    TextButton(onClick = { vm.exportSample() }) { Text("دریافت فایل نمونهٔ اکسل") }
                }
                return@Column
            }

            if (vm.backupFolder == null && !vm.backupNagDismissed) {
                androidx.compose.material3.Card(
                    Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 4.dp),
                    colors = androidx.compose.material3.CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer),
                ) {
                    Column(Modifier.padding(12.dp)) {
                        Text("اطلاعات فقط روی همین گوشی است. پشتیبان‌گیری خودکار هفتگی را فعال کنید.")
                        Row {
                            TextButton(onClick = onPickFolder) { Text("فعال‌سازی") }
                            TextButton(onClick = { vm.dismissBackupNag() }) { Text("بعداً") }
                        }
                    }
                }
            }

            OutlinedTextField(
                value = query,
                onValueChange = { vm.query.value = it },
                placeholder = { Text("جستجو: نام، فامیل، شماره، شرکت…") },
                leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                trailingIcon = {
                    if (query.isNotEmpty()) {
                        IconButton(onClick = { vm.query.value = "" }) { Icon(Icons.Filled.Clear, contentDescription = "پاک کردن") }
                    }
                },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 8.dp),
            )

            LazyRow(
                contentPadding = PaddingValues(horizontal = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                item {
                    FilterChip(selected = filter == null, onClick = { vm.showGroup(null) }, label = { Text("همه ($total)") })
                }
                items(groups, key = { it.id }) { g ->
                    FilterChip(selected = filter == g.id, onClick = { vm.showGroup(g.id) }, label = { Text("${g.name} (${g.count})") })
                }
            }

            if (vm.selectMode) {
                Row(
                    Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    AssistChip(onClick = { vm.selectAllVisible() }, label = { Text("انتخاب همه (${contacts.size})") })
                    if (vm.selectedIds.isNotEmpty()) {
                        AssistChip(onClick = { pickGroup = true }, label = { Text("افزودن به گروه") })
                        AssistChip(onClick = { newGroupFromSelection = true }, label = { Text("ساخت گروه جدید از این‌ها") })
                        if (filter != null) {
                            AssistChip(onClick = { vm.removeSelectedFromGroup() }, label = { Text("خروج از این گروه") })
                        }
                        AssistChip(onClick = { vm.sendSelectionToExport() }, label = { Text("افزودن به خروجی پیامک") })
                        AssistChip(onClick = { confirmDelete = true }, label = { Text("حذف") })
                    }
                }
            }

            Text(
                "${contacts.size} مخاطب",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
            )

            if (contacts.isEmpty()) {
                EmptyState("نتیجه‌ای پیدا نشد", "عبارت جستجو یا گروه انتخابی را تغییر دهید.")
            } else {
                LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 88.dp)) {
                    items(contacts, key = { it.id }) { c ->
                        ContactRow(
                            contact = c,
                            selectMode = vm.selectMode,
                            selected = c.id in vm.selectedIds,
                            onClick = {
                                if (vm.selectMode) vm.toggleSelect(c.id) else vm.overlay = Overlay.ContactEditor(c.id)
                            },
                            onLongClick = {
                                vm.selectMode = true
                                if (c.id !in vm.selectedIds) vm.toggleSelect(c.id)
                            },
                        )
                        HorizontalDivider()
                    }
                }
            }
        }

        if (total > 0 && !vm.selectMode) {
            ExtendedFloatingActionButton(
                onClick = { vm.overlay = Overlay.ContactEditor(null) },
                icon = { Icon(Icons.Filled.Add, contentDescription = null) },
                text = { Text("مخاطب جدید") },
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(16.dp),
            )
        }
    }

    if (pickGroup) {
        AlertDialog(
            onDismissRequest = { pickGroup = false },
            title = { Text("افزودن به کدام گروه؟") },
            text = {
                if (groups.isEmpty()) {
                    Text("هنوز گروهی ندارید. از تب «گروه‌ها» یک گروه بسازید.")
                } else {
                    LazyColumn {
                        items(groups, key = { it.id }) { g ->
                            TextButton(
                                onClick = {
                                    vm.addSelectedToGroup(g.id)
                                    pickGroup = false
                                },
                                modifier = Modifier.fillMaxWidth(),
                            ) { Text("${g.name} (${g.count})") }
                        }
                    }
                }
            },
            confirmButton = {},
            dismissButton = { TextButton(onClick = { pickGroup = false }) { Text("انصراف") } },
        )
    }
    if (newGroupFromSelection) {
        var name by remember { mutableStateOf("") }
        var moveOut by remember { mutableStateOf(true) }
        AlertDialog(
            onDismissRequest = { newGroupFromSelection = false },
            title = { Text("گروه جدید از ${vm.selectedIds.size} نفر انتخاب‌شده") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = name,
                        onValueChange = { name = it },
                        label = { Text("نام گروه جدید") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    if (filter != null) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Checkbox(checked = moveOut, onCheckedChange = { moveOut = it })
                            Text("از گروه فعلی خارج شوند (انتقال)")
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(
                    enabled = name.isNotBlank(),
                    onClick = {
                        vm.createGroupFromSelection(name, moveOut)
                        newGroupFromSelection = false
                    },
                ) { Text("ساخت گروه") }
            },
            dismissButton = { TextButton(onClick = { newGroupFromSelection = false }) { Text("انصراف") } },
        )
    }
    if (confirmDelete) {
        ConfirmDialog(
            title = "حذف مخاطبین",
            text = "${vm.selectedIds.size} مخاطب برای همیشه حذف می‌شود. ادامه می‌دهید؟",
            confirmLabel = "حذف",
            onConfirm = { vm.deleteSelected() },
            onDismiss = { confirmDelete = false },
        )
    }
}

@Composable
private fun ContactRow(
    contact: Contact,
    selectMode: Boolean,
    selected: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
) {
    ListItem(
        modifier = Modifier.combinedClickable(onClick = onClick, onLongClick = onLongClick),
        colors = ListItemDefaults.colors(
            containerColor = if (selected) MaterialTheme.colorScheme.primaryContainer else Color.Transparent,
        ),
        leadingContent = {
            if (selectMode) {
                Checkbox(checked = selected, onCheckedChange = { onClick() })
            } else {
                Box(
                    Modifier
                        .size(42.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primaryContainer),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        contact.displayName.firstOrNull()?.toString() ?: "?",
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                    )
                }
            }
        },
        headlineContent = { Text(contact.displayName, fontWeight = FontWeight.Medium) },
        supportingContent = {
            val extra = contact.companyName
            Text(if (contact.displayName == contact.mobile) "" else contact.mobile + if (extra.isNotEmpty() && extra != contact.displayName) " • $extra" else "")
        },
    )
}
