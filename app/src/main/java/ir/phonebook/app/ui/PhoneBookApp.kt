@file:OptIn(ExperimentalMaterial3Api::class)

package ir.phonebook.app.ui

import android.content.Intent
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.List
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Send
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import ir.phonebook.app.core.ExportFormat

@Composable
fun PhoneBookApp(vm: MainViewModel) {
    val snackbar = remember { SnackbarHostState() }
    val context = LocalContext.current

    LaunchedEffect(Unit) {
        vm.messages.collect { snackbar.showSnackbar(it) }
    }

    val openLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) vm.openFile(uri)
    }
    val saveTxt = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/plain")) { vm.finishSave(it) }
    val saveXlsx = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument(ExportFormat.XLSX.mime)) { vm.finishSave(it) }
    val treeLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
        if (uri != null) vm.chooseBackupFolder(uri)
    }
    val pickFile: () -> Unit = { openLauncher.launch(arrayOf("*/*")) }
    val pickFolder: () -> Unit = { treeLauncher.launch(null) }

    LaunchedEffect(vm.outFile) {
        val f = vm.outFile ?: return@LaunchedEffect
        if (f.share) vm.prepareShare()
        else if (f.mime == "text/plain") saveTxt.launch(f.name)
        else saveXlsx.launch(f.name)
    }
    LaunchedEffect(vm.pendingShare) {
        val intent = vm.pendingShare ?: return@LaunchedEffect
        vm.pendingShare = null
        context.startActivity(Intent.createChooser(intent, "اشتراک‌گذاری"))
    }

    BackHandler(enabled = vm.importSession != null) { vm.cancelImport() }
    BackHandler(enabled = vm.importSession == null && vm.overlay != null) { vm.overlay = null }
    BackHandler(enabled = vm.importSession == null && vm.overlay == null && vm.selectMode) { vm.clearSelection() }
    BackHandler(enabled = vm.importSession == null && vm.overlay == null && !vm.selectMode && vm.tab != Tab.Contacts) {
        vm.tab = Tab.Contacts
    }

    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Box(Modifier.fillMaxSize()) {
            val session = vm.importSession
            val overlay = vm.overlay
            when {
                session != null -> ImportScreen(vm, session)
                overlay is Overlay.ContactEditor -> ContactEditorScreen(vm, overlay.contactId)
                else -> MainScaffold(vm, pickFile, pickFolder)
            }

            SnackbarHost(
                snackbar,
                Modifier
                    .align(Alignment.BottomCenter)
                    .navigationBarsPadding()
                    .padding(bottom = 80.dp),
            )

            if (vm.busy) {
                Box(
                    Modifier
                        .fillMaxSize()
                        .background(Color(0x66000000))
                        .clickable(enabled = true, onClick = {}),
                    contentAlignment = Alignment.Center,
                ) { CircularProgressIndicator() }
            }

            val report = vm.importReport
            if (report != null) {
                AlertDialog(
                    onDismissRequest = { vm.importReport = null },
                    title = { Text("ورود اطلاعات انجام شد") },
                    text = {
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text("مخاطب جدید: ${report.added}")
                            if (report.updated > 0) Text("به‌روزرسانی‌شده: ${report.updated}")
                            if (report.existingSkipped > 0) Text("قبلاً موجود بودند (بدون تغییر): ${report.existingSkipped}")
                            if (report.duplicatesMerged > 0) Text("تکراری درون فایل (ادغام شد): ${report.duplicatesMerged}")
                            if (report.groupsTouched > 0) Text("گروه‌های درگیر: ${report.groupsTouched}")
                            if (report.invalid > 0) {
                                Text(
                                    "ردیف‌های ردشده (شمارهٔ موبایل نامعتبر): ${report.invalid}",
                                    color = MaterialTheme.colorScheme.error,
                                )
                                report.invalidSamples.forEach {
                                    Text(it, style = MaterialTheme.typography.bodySmall)
                                }
                            }
                        }
                    },
                    confirmButton = { TextButton(onClick = { vm.importReport = null }) { Text("باشه") } },
                )
            }
        }
    }
}

@Composable
private fun MainScaffold(vm: MainViewModel, onPickFile: () -> Unit, onPickFolder: () -> Unit) {
    var menuOpen by remember { mutableStateOf(false) }
    var showSettings by remember { mutableStateOf(false) }
    var confirmWipe by remember { mutableStateOf(false) }

    Scaffold(
        topBar = {
            if (vm.tab == Tab.Contacts && vm.selectMode) {
                TopAppBar(
                    title = { Text("${vm.selectedIds.size} نفر انتخاب شده") },
                    navigationIcon = {
                        IconButton(onClick = { vm.clearSelection() }) { Icon(Icons.Filled.Close, contentDescription = "لغو انتخاب") }
                    },
                )
            } else {
                TopAppBar(
                    title = {
                        Text(
                            when (vm.tab) {
                                Tab.Contacts -> "دفترچه تلفن"
                                Tab.Groups -> "گروه‌ها"
                                Tab.Export -> "خروجی برای پیامک"
                            }
                        )
                    },
                    actions = {
                        if (vm.tab == Tab.Contacts) {
                            TextButton(onClick = onPickFile) { Text("ورود از فایل") }
                        }
                        Box {
                            IconButton(onClick = { menuOpen = true }) { Icon(Icons.Filled.MoreVert, contentDescription = "منو") }
                            DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                                DropdownMenuItem(text = { Text("ورود از فایل (اکسل / CSV / TXT)") }, onClick = {
                                    menuOpen = false
                                    onPickFile()
                                })
                                DropdownMenuItem(text = { Text("انتخاب چندتایی مخاطبین") }, onClick = {
                                    menuOpen = false
                                    vm.tab = Tab.Contacts
                                    vm.selectMode = true
                                })
                                DropdownMenuItem(text = { Text("پشتیبان‌گیری (فایل اکسل)") }, onClick = {
                                    menuOpen = false
                                    vm.exportBackup()
                                })
                                DropdownMenuItem(text = { Text("دریافت فایل نمونهٔ اکسل") }, onClick = {
                                    menuOpen = false
                                    vm.exportSample()
                                })
                                DropdownMenuItem(text = { Text("تنظیمات و درباره") }, onClick = {
                                    menuOpen = false
                                    showSettings = true
                                })
                                DropdownMenuItem(
                                    text = { Text("حذف همهٔ اطلاعات", color = MaterialTheme.colorScheme.error) },
                                    onClick = {
                                        menuOpen = false
                                        confirmWipe = true
                                    },
                                )
                            }
                        }
                    },
                )
            }
        },
        bottomBar = {
            NavigationBar {
                NavigationBarItem(
                    selected = vm.tab == Tab.Contacts,
                    onClick = { vm.tab = Tab.Contacts },
                    icon = { Icon(Icons.Filled.Person, contentDescription = null) },
                    label = { Text("مخاطبین") },
                )
                NavigationBarItem(
                    selected = vm.tab == Tab.Groups,
                    onClick = { vm.tab = Tab.Groups },
                    icon = { Icon(Icons.Filled.List, contentDescription = null) },
                    label = { Text("گروه‌ها") },
                )
                NavigationBarItem(
                    selected = vm.tab == Tab.Export,
                    onClick = { vm.tab = Tab.Export },
                    icon = { Icon(Icons.Filled.Send, contentDescription = null) },
                    label = { Text("خروجی پیامک") },
                )
            }
        },
    ) { padding ->
        Box(Modifier.padding(padding)) {
            when (vm.tab) {
                Tab.Contacts -> ContactsScreen(vm, onPickFile, onPickFolder)
                Tab.Groups -> GroupsScreen(vm)
                Tab.Export -> ExportScreen(vm)
            }
        }
    }

    if (showSettings) SettingsDialog(vm, onPickFolder, onDismiss = { showSettings = false })
    if (confirmWipe) {
        ConfirmDialog(
            title = "حذف همهٔ اطلاعات",
            text = "تمام مخاطبین و گروه‌ها برای همیشه پاک می‌شوند. اگر پشتیبان نگرفته‌اید، ابتدا از منو «پشتیبان‌گیری» را بزنید. ادامه می‌دهید؟",
            confirmLabel = "بله، حذف شود",
            onConfirm = { vm.deleteEverything() },
            onDismiss = { confirmWipe = false },
        )
    }
}

@Composable
private fun SettingsDialog(vm: MainViewModel, onPickFolder: () -> Unit, onDismiss: () -> Unit) {
    val context = LocalContext.current
    val versionName = remember {
        try {
            context.packageManager.getPackageInfo(context.packageName, 0).versionName ?: ""
        } catch (e: Exception) {
            ""
        }
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("تنظیمات و درباره") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("اندازهٔ متن", style = MaterialTheme.typography.titleSmall)
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("عادی" to 1f, "بزرگ" to 1.2f, "خیلی بزرگ" to 1.4f).forEach { (label, scale) ->
                        FilterChip(
                            selected = vm.fontScale == scale,
                            onClick = { vm.updateFontScale(scale) },
                            label = { Text(label) },
                        )
                    }
                }
                Text("پشتیبان خودکار هفتگی", style = MaterialTheme.typography.titleSmall)
                if (vm.backupFolder == null) {
                    Text("غیرفعال است. یک پوشه انتخاب کنید تا هر هفته (هنگام باز کردن برنامه) یک فایل اکسل پشتیبان آنجا ذخیره شود.", style = MaterialTheme.typography.bodySmall)
                    TextButton(onClick = onPickFolder) { Text("انتخاب پوشه و فعال‌سازی") }
                } else {
                    val last = if (vm.lastBackup == 0L) "هنوز انجام نشده"
                    else java.text.SimpleDateFormat("yyyy/MM/dd HH:mm", java.util.Locale.US).format(java.util.Date(vm.lastBackup))
                    Text("فعال است. آخرین پشتیبان: $last", style = MaterialTheme.typography.bodySmall)
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        TextButton(onClick = { vm.runBackup(manual = true) }) { Text("پشتیبان‌گیری همین حالا") }
                        TextButton(onClick = onPickFolder) { Text("تغییر پوشه") }
                    }
                    TextButton(onClick = { vm.disableAutoBackup() }) { Text("غیرفعال کردن") }
                }
                Text(
                    "دفترچه تلفن مخصوص ارسال پیامک گروهی.\n" +
                        "اطلاعات فقط روی همین گوشی ذخیره می‌شود و به اینترنت ارسال نمی‌شود.\n" +
                        "برنامه‌نویس: عباس کریمی\n" +
                        "نسخهٔ $versionName",
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("بستن") } },
    )
}
