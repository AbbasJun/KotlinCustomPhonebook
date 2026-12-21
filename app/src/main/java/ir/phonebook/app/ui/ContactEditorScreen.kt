@file:OptIn(ExperimentalMaterial3Api::class)

package ir.phonebook.app.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import ir.phonebook.app.core.Digits
import ir.phonebook.app.core.Fa
import ir.phonebook.app.core.ImportMapper
import ir.phonebook.app.core.MobileNormalizer
import ir.phonebook.app.data.Contact

@Composable
fun ContactEditorScreen(vm: MainViewModel, contactId: Long?) {
    val groups by vm.groups.collectAsState()

    var loaded by rememberSaveable { mutableStateOf(contactId == null) }
    var mobile by rememberSaveable { mutableStateOf("") }
    var firstName by rememberSaveable { mutableStateOf("") }
    var lastName by rememberSaveable { mutableStateOf("") }
    var company by rememberSaveable { mutableStateOf("") }
    var email by rememberSaveable { mutableStateOf("") }
    var nickName by rememberSaveable { mutableStateOf("") }
    var gender by rememberSaveable { mutableStateOf("") }
    var phone by rememberSaveable { mutableStateOf("") }
    var fax by rememberSaveable { mutableStateOf("") }
    var postal by rememberSaveable { mutableStateOf("") }
    var address by rememberSaveable { mutableStateOf("") }
    var groupIds by rememberSaveable { mutableStateOf(listOf<Long>()) }
    var showErrors by rememberSaveable { mutableStateOf(false) }
    var confirmDelete by remember { mutableStateOf(false) }

    LaunchedEffect(contactId) {
        if (!loaded && contactId != null) {
            val data = vm.loadForEdit(contactId)
            if (data == null) {
                vm.overlay = null
            } else {
                val (c, g) = data
                mobile = c.mobile; firstName = c.firstName; lastName = c.lastName; company = c.companyName
                email = c.email; nickName = c.nickName; gender = c.gender; phone = c.phone; fax = c.fax
                postal = c.postalCode; address = c.address; groupIds = g.toList()
                loaded = true
            }
        }
    }

    val normalized = MobileNormalizer.normalize(mobile)
    val mobileError = (showErrors || mobile.isNotBlank()) && normalized == null

    fun save() {
        showErrors = true
        val m = normalized ?: return
        vm.saveContact(
            Contact(
                id = contactId ?: 0L,
                mobile = m,
                firstName = Fa.clean(firstName),
                lastName = Fa.clean(lastName),
                companyName = Fa.clean(company),
                email = Fa.clean(email).lowercase(),
                nickName = Fa.clean(nickName),
                gender = gender,
                phone = Digits.toLatin(Fa.clean(phone)),
                fax = Digits.toLatin(Fa.clean(fax)),
                postalCode = Digits.toLatin(Fa.clean(postal)),
                address = Fa.clean(address),
            ),
            groupIds.toSet(),
        )
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(if (contactId == null) "مخاطب جدید" else "ویرایش مخاطب") },
                navigationIcon = {
                    IconButton(onClick = { vm.overlay = null }) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "بازگشت") }
                },
                actions = {
                    if (contactId != null) {
                        IconButton(onClick = { confirmDelete = true }) { Icon(Icons.Filled.Delete, contentDescription = "حذف") }
                    }
                },
            )
        },
    ) { padding ->
        Column(
            Modifier
                .padding(padding)
                .fillMaxSize()
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            OutlinedTextField(
                value = mobile,
                onValueChange = { mobile = it },
                label = { Text("موبایل *") },
                placeholder = { Text("09123456789") },
                isError = mobileError,
                supportingText = { if (mobileError) Text("شمارهٔ موبایل معتبر نیست (مثال: 09123456789)") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
            TextField2("نام", firstName) { firstName = it }
            TextField2("نام خانوادگی", lastName) { lastName = it }
            TextField2("شرکت / سازمان", company) { company = it }
            TextField2("ایمیل", email, KeyboardType.Email) { email = it }
            TextField2("لقب", nickName) { nickName = it }

            Text("جنسیت", style = MaterialTheme.typography.labelLarge)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("" to "نامشخص", ImportMapper.GENDER_MALE to "مرد", ImportMapper.GENDER_FEMALE to "زن").forEach { (value, label) ->
                    FilterChip(selected = gender == value, onClick = { gender = value }, label = { Text(label) })
                }
            }

            TextField2("تلفن ثابت", phone, KeyboardType.Phone) { phone = it }
            TextField2("فکس", fax, KeyboardType.Phone) { fax = it }
            TextField2("کد پستی", postal, KeyboardType.Number) { postal = it }
            OutlinedTextField(
                value = address,
                onValueChange = { address = it },
                label = { Text("آدرس") },
                minLines = 2,
                modifier = Modifier.fillMaxWidth(),
            )

            SectionTitle("گروه‌ها")
            if (groups.isEmpty()) {
                Text("هنوز گروهی ساخته نشده است (از تب «گروه‌ها»).", color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            groups.forEach { g ->
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(
                        checked = g.id in groupIds,
                        onCheckedChange = { groupIds = if (it) groupIds + g.id else groupIds - g.id },
                    )
                    Text(g.name)
                }
            }

            Button(onClick = { save() }, enabled = loaded, modifier = Modifier.fillMaxWidth()) { Text("ذخیره") }
        }
    }

    if (confirmDelete && contactId != null) {
        ConfirmDialog(
            title = "حذف مخاطب",
            text = "این مخاطب برای همیشه حذف می‌شود.",
            confirmLabel = "حذف",
            onConfirm = { vm.deleteContact(contactId) },
            onDismiss = { confirmDelete = false },
        )
    }
}

@Composable
private fun TextField2(label: String, value: String, keyboard: KeyboardType = KeyboardType.Text, onChange: (String) -> Unit) {
    OutlinedTextField(
        value = value,
        onValueChange = onChange,
        label = { Text(label) },
        keyboardOptions = KeyboardOptions(keyboardType = keyboard),
        singleLine = true,
        modifier = Modifier.fillMaxWidth(),
    )
}
