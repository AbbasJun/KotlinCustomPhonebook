@file:OptIn(ExperimentalMaterial3Api::class)

package ir.phonebook.app.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TriStateCheckbox
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import ir.phonebook.app.core.Digits
import ir.phonebook.app.core.ExportFormat
import ir.phonebook.app.core.Fa
import ir.phonebook.app.core.Separator
import ir.phonebook.app.data.GroupRule
import ir.phonebook.app.data.PickMode
import ir.phonebook.app.data.PhoneBookRepository

@Composable
fun ExportScreen(vm: MainViewModel) {
    val groups by vm.groups.collectAsState()
    val total by vm.totalContacts.collectAsState()
    val clipboard = LocalClipboardManager.current
    val memberships by vm.memberships.collectAsState()
    val allContacts by vm.allContacts.collectAsState()
    var showPicker by remember { mutableStateOf(false) }
    var nameFor by remember { mutableStateOf<Boolean?>(null) }
    var pickerGroup by remember { mutableStateOf<Long?>(null) }
    // شناسهٔ اعضای هر گروه (برای نمایش تیک کامل/نیمه مثل ویندوز)
    val membersOf = remember(memberships) {
        memberships.groupBy { it.groupId }.mapValues { e -> e.value.map { it.contactId }.toSet() }
    }
    val allIds = remember(allContacts) { allContacts.map { it.id }.toSet() }

    val hasSelection = vm.exportRules.isNotEmpty() || vm.manualIds.isNotEmpty()

    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        item {
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer)) {
                Text(
                    "این‌جا مشخص می‌کنید پیامک به چه کسانی برود؛ برنامه یک فایل شماره‌ها می‌سازد که مستقیم در سایت ارسال پیامک آپلود می‌شود.",
                    modifier = Modifier.padding(12.dp),
                )
            }
        }

        item { SectionTitle("۱) انتخاب از گروه‌ها") }
        item {
            val gid = PhoneBookRepository.ALL_CONTACTS
            GroupRuleCard(
                name = "همهٔ مخاطبین",
                size = total,
                rule = vm.exportRules[gid],
                manualCount = vm.manualIds.count { it in allIds },
                onToggle = { toggleGroup(vm, gid, allIds) },
                onPick = {
                    pickerGroup = null
                    showPicker = true
                },
                onChange = { vm.setRule(gid, it) },
            )
        }
        items(groups, key = { it.id }) { g ->
            val members = membersOf[g.id].orEmpty()
            GroupRuleCard(
                name = g.name,
                size = g.count,
                rule = vm.exportRules[g.id],
                manualCount = vm.manualIds.count { it in members },
                onToggle = { toggleGroup(vm, g.id, members) },
                onPick = {
                    pickerGroup = g.id
                    showPicker = true
                },
                onChange = { vm.setRule(g.id, it) },
            )
        }

        item { SectionTitle("۲) افراد انتخابی (دستی)") }
        item {
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("${vm.manualIds.size} نفر به‌صورت دستی انتخاب شده")
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(onClick = {
                            pickerGroup = null
                            showPicker = true
                        }) { Text("انتخاب افراد") }
                        if (vm.manualIds.isNotEmpty()) {
                            TextButton(onClick = { vm.updateManualIds(emptySet()) }) { Text("پاک کردن") }
                        }
                    }
                }
            }
        }

        item { SectionTitle("۳) قالب فایل خروجی") }
        item {
            Row(
                Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                ExportFormat.values().forEach { f ->
                    FilterChip(selected = vm.exportFormat == f, onClick = { vm.exportFormat = f }, label = { Text(f.label) })
                }
            }
        }
        item {
            if (vm.exportFormat == ExportFormat.TXT) {
                Column {
                    Text("جداکنندهٔ شماره‌ها:", style = MaterialTheme.typography.labelLarge)
                    Separator.values().forEach { s ->
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            RadioButton(selected = vm.separator == s, onClick = { vm.separator = s })
                            Text(s.label)
                        }
                    }
                    Text(
                        "فایل TXT با رمزگذاری UTF-8 ساخته می‌شود.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            } else {
                Text(
                    "شماره‌ها در Sheet1 و ستون A قرار می‌گیرند و ردیف اول (عنوان) توسط سایت‌های پیامک نادیده گرفته می‌شود.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 8.dp)) {
                Button(onClick = { vm.buildExport() }, enabled = hasSelection, modifier = Modifier.weight(1f)) {
                    Text("ساخت لیست شماره‌ها")
                }
                if (hasSelection) {
                    TextButton(onClick = { vm.clearExportSelection() }) { Text("پاک کردن انتخاب‌ها") }
                }
            }
        }

        val numbers = vm.exportNumbers
        if (numbers != null && numbers.isNotEmpty()) {
            item {
                Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)) {
                    Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("${numbers.size} شمارهٔ یکتا آماده شد", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        Text(
                            numbers.take(5).joinToString("  •  ") + if (numbers.size > 5) "  …" else "",
                            style = MaterialTheme.typography.bodyMedium,
                        )
                        Button(onClick = { nameFor = false }, modifier = Modifier.fillMaxWidth()) {
                            Text("ذخیرهٔ فایل در گوشی")
                        }
                        OutlinedButton(onClick = { nameFor = true }, modifier = Modifier.fillMaxWidth()) {
                            Text("اشتراک‌گذاری فایل (تلگرام، ایمیل، …)")
                        }
                        OutlinedButton(
                            onClick = {
                                clipboard.setText(AnnotatedString(vm.numbersAsText()))
                                vm.say("شماره‌ها کپی شد.")
                            },
                            modifier = Modifier.fillMaxWidth(),
                        ) { Text("کپی شماره‌ها (برای چسباندن در سایت)") }
                    }
                }
            }
        }
    }

    nameFor?.let { share ->
        var fileName by remember { mutableStateOf("") }
        androidx.compose.material3.AlertDialog(
            onDismissRequest = { nameFor = null },
            title = { Text("نام فایل خروجی") },
            text = {
                OutlinedTextField(
                    value = fileName,
                    onValueChange = { fileName = it },
                    label = { Text("نام فایل را بنویسید") },
                    placeholder = { Text(vm.defaultNumbersName()) },
                    suffix = { Text(".${vm.exportFormat.extension}") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    vm.deliverNumbers(share, fileName)
                    nameFor = null
                }) { Text(if (share) "اشتراک‌گذاری" else "ذخیره") }
            },
            dismissButton = { TextButton(onClick = { nameFor = null }) { Text("انصراف") } },
        )
    }

    if (showPicker) {
        ContactPickerDialog(vm, pickerGroup, onDismiss = { showPicker = false })
    }
}

@Composable
private fun GroupRuleCard(
    name: String,
    size: Int,
    rule: GroupRule?,
    manualCount: Int,
    onToggle: () -> Unit,
    onPick: () -> Unit,
    onChange: (GroupRule?) -> Unit,
) {
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(horizontal = 8.dp, vertical = 4.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                TriStateCheckbox(
                    state = when {
                        rule != null || (size > 0 && manualCount >= size) -> ToggleableState.On
                        manualCount > 0 -> ToggleableState.Indeterminate
                        else -> ToggleableState.Off
                    },
                    onClick = onToggle,
                )
                Column(Modifier.weight(1f)) {
                    Text(name, fontWeight = FontWeight.Medium)
                    if (rule == null && manualCount in 1 until size) {
                        Text(
                            "$manualCount از $size نفر دستی انتخاب شده",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.primary,
                        )
                    }
                }
                Text("$size نفر", color = MaterialTheme.colorScheme.onSurfaceVariant)
                TextButton(onClick = onPick) { Text("افراد") }
            }
            if (rule != null) {
                Row(
                    Modifier
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    PickMode.values().forEach { m ->
                        FilterChip(selected = rule.mode == m, onClick = { onChange(rule.copy(mode = m)) }, label = { Text(m.label) })
                    }
                }
                if (rule.mode != PickMode.ALL) {
                    var text by remember(name) { mutableStateOf(rule.count.toString()) }
                    OutlinedTextField(
                        value = text,
                        onValueChange = { raw ->
                            val digits = Digits.toLatin(raw).filter { it in '0'..'9' }.take(6)
                            text = digits
                            digits.toIntOrNull()?.let { onChange(rule.copy(count = it)) }
                        },
                        label = { Text("تعداد نفرات") },
                        supportingText = { if (size > 0 && (text.toIntOrNull() ?: 0) > size) Text("بیشتر از اعضای گروه است؛ همهٔ اعضا انتخاب می‌شوند.") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier
                            .padding(horizontal = 8.dp, vertical = 4.dp)
                            .width(180.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun ContactPickerDialog(vm: MainViewModel, initialGroup: Long?, onDismiss: () -> Unit) {
    val all by vm.allContacts.collectAsState()
    val groups by vm.groups.collectAsState()
    val memberships by vm.memberships.collectAsState()
    var query by remember { mutableStateOf("") }
    var groupId by remember { mutableStateOf(initialGroup) }
    var firstN by remember { mutableStateOf("") }
    var picked by remember { mutableStateOf(vm.manualIds) }
    val sorted = remember(all) { all.sortedBy { it.displayName } }
    val shown = remember(sorted, query, groupId, memberships) {
        var list = sorted
        val gid = groupId
        if (gid != null) {
            val ids = memberships.filter { it.groupId == gid }.map { it.contactId }.toHashSet()
            list = list.filter { it.id in ids }
        }
        val k = Fa.key(query)
        if (k.isNotEmpty()) {
            list = list.filter { Fa.key("${it.firstName} ${it.lastName} ${it.nickName} ${it.companyName} ${it.mobile}").contains(k) }
        }
        list
    }

    fun pickedIn(gid: Long): Int = memberships.count { it.groupId == gid && it.contactId in picked }

    androidx.compose.ui.window.Dialog(
        onDismissRequest = onDismiss,
        properties = androidx.compose.ui.window.DialogProperties(usePlatformDefaultWidth = false),
    ) {
        androidx.compose.material3.Surface(
            Modifier
                .fillMaxWidth(0.94f)
                .fillMaxSize(0.9f),
            shape = MaterialTheme.shapes.extraLarge,
        ) {
            Column(Modifier.padding(12.dp)) {
                Text("انتخاب افراد (${picked.size} نفر)", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Row(
                    Modifier
                        .horizontalScroll(rememberScrollState())
                        .padding(vertical = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    FilterChip(selected = groupId == null, onClick = { groupId = null }, label = { Text("همه") })
                    groups.forEach { g ->
                        FilterChip(selected = groupId == g.id, onClick = { groupId = g.id }, label = { Text("${g.name} (${pickedIn(g.id)}/${g.count})") })
                    }
                }
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    placeholder = { Text("جستجو") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                Row(
                    Modifier
                        .horizontalScroll(rememberScrollState())
                        .padding(top = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    TextButton(onClick = { picked = picked + shown.map { it.id } }) { Text("انتخاب همهٔ ${shown.size} نفر") }
                    TextButton(onClick = { picked = picked - shown.map { it.id }.toSet() }) { Text("لغو انتخاب این‌ها") }
                }
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = firstN,
                        onValueChange = { firstN = Digits.toLatin(it).filter { c -> c in '0'..'9' }.take(5) },
                        label = { Text("تعداد") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.width(110.dp),
                    )
                    OutlinedButton(
                        enabled = (firstN.toIntOrNull() ?: 0) > 0,
                        onClick = { picked = picked + shown.take(firstN.toInt()).map { it.id } },
                    ) { Text("انتخاب N نفر اول این فهرست") }
                }
                LazyColumn(Modifier.weight(1f)) {
                    items(shown, key = { it.id }) { c ->
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .padding(vertical = 2.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Checkbox(
                                checked = c.id in picked,
                                onCheckedChange = { picked = if (it) picked + c.id else picked - c.id },
                            )
                            Column {
                                Text(c.displayName)
                                Text(c.mobile, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    TextButton(onClick = onDismiss) { Text("انصراف") }
                    Button(onClick = {
                        vm.updateManualIds(picked)
                        onDismiss()
                    }) { Text("تأیید") }
                }
            }
        }
    }
}

/** کلیک روی تیک گروه: روشن/خاموش کردن کل گروه؛ اگر همهٔ اعضا دستی انتخاب شده بودند، انتخاب دستی‌شان برداشته می‌شود. */
private fun toggleGroup(vm: MainViewModel, groupId: Long, members: Set<Long>) {
    val rule = vm.exportRules[groupId]
    val manualAll = members.isNotEmpty() && vm.manualIds.containsAll(members)
    when {
        rule != null -> vm.setRule(groupId, null)
        manualAll -> vm.updateManualIds(vm.manualIds - members)
        else -> vm.setRule(groupId, GroupRule())
    }
}
