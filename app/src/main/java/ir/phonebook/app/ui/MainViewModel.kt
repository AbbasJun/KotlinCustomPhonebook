package ir.phonebook.app.ui

import android.app.Application
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.OpenableColumns
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.content.FileProvider
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import ir.phonebook.app.core.ContactDraft
import ir.phonebook.app.core.ContactField
import ir.phonebook.app.core.ExportFormat
import ir.phonebook.app.core.ExportFormatter
import ir.phonebook.app.core.Fa
import ir.phonebook.app.core.HeaderDetector
import ir.phonebook.app.core.ImportMapper
import ir.phonebook.app.core.Separator
import ir.phonebook.app.core.SheetData
import ir.phonebook.app.core.TableReader
import ir.phonebook.app.core.UnsupportedFileException
import ir.phonebook.app.data.AppDatabase
import ir.phonebook.app.data.Contact
import ir.phonebook.app.data.GroupRule
import ir.phonebook.app.data.ImportReport
import ir.phonebook.app.data.Membership
import ir.phonebook.app.data.PhoneBookRepository
import ir.phonebook.app.data.SaveResult
import androidx.documentfile.provider.DocumentFile
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.text.Collator
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

enum class Tab { Contacts, Groups, Export }

sealed interface Overlay {
    data class ContactEditor(val contactId: Long?) : Overlay
}

/** فایلی که باید ذخیره یا به اشتراک گذاشته شود. */
class OutFile(val name: String, val mime: String, val bytes: ByteArray, val share: Boolean)

/** وضعیت صفحهٔ «ورود از فایل». */
class ImportSession(
    val fileName: String,
    val sheets: List<SheetData>,
    val columns: Int,
    mapping: List<ContactField?>,
    hasHeader: Boolean,
    groupNames: List<String>,
) {
    var hasHeader by mutableStateOf(hasHeader)
    val mapping = mutableStateListOf<ContactField?>().apply { addAll(mapping) }
    val includes = mutableStateListOf<Boolean>().apply { addAll(sheets.map { it.rows.isNotEmpty() }) }
    val groupNames = mutableStateListOf<String>().apply { addAll(groupNames) }
    var assignGroups by mutableStateOf(true)
    var overwrite by mutableStateOf(true)

    fun setMapping(column: Int, field: ContactField?) {
        if (field != null) {
            for (i in mapping.indices) if (i != column && mapping[i] == field) mapping[i] = null
        }
        mapping[column] = field
    }
}

@OptIn(FlowPreview::class)
class MainViewModel(private val app: Application) : AndroidViewModel(app) {
    private val repo = PhoneBookRepository(AppDatabase.get(app))
    private val prefs = app.getSharedPreferences("phonebook", Context.MODE_PRIVATE)

    // ---------------------------------------------------------------- عمومی
    var tab by mutableStateOf(Tab.Contacts)
    var overlay by mutableStateOf<Overlay?>(null)
    var busy by mutableStateOf(false)
    var fontScale by mutableStateOf(prefs.getFloat("fontScale", 1f))
        private set

    val messages = MutableSharedFlow<String>(extraBufferCapacity = 16)
    fun say(text: String) {
        messages.tryEmit(text)
    }

    fun updateFontScale(value: Float) {
        fontScale = value
        prefs.edit().putFloat("fontScale", value).apply()
    }

    // ---------------------------------------------------------------- مخاطبین
    val query = MutableStateFlow("")
    val groupFilter = MutableStateFlow<Long?>(null)

    val groups = repo.observeGroups()
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    /** همهٔ مخاطبین بدون فیلتر (برای انتخابگر افراد در صفحهٔ خروجی). */
    val allContacts: StateFlow<List<Contact>> = repo.observeContacts()
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val memberships: StateFlow<List<Membership>> = repo.observeMemberships()
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val totalContacts: StateFlow<Int> = repo.observeContacts().map { it.size }
        .stateIn(viewModelScope, SharingStarted.Eagerly, 0)

    val visibleContacts: StateFlow<List<Contact>> = combine(
        repo.observeContacts(),
        repo.observeMemberships(),
        query.debounce(150),
        groupFilter,
    ) { all, memberships, q, gf -> filterAndSort(all, memberships, q, gf) }
        .flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    private fun filterAndSort(all: List<Contact>, memberships: List<Membership>, q: String, gf: Long?): List<Contact> {
        var list = all
        if (gf != null) {
            val ids = HashSet<Long>()
            for (m in memberships) if (m.groupId == gf) ids.add(m.contactId)
            list = list.filter { it.id in ids }
        }
        val k = Fa.key(q)
        if (k.isNotEmpty()) {
            list = list.filter { c ->
                Fa.key("${c.firstName} ${c.lastName} ${c.nickName} ${c.companyName} ${c.email} ${c.mobile} ${c.phone}").contains(k)
            }
        }
        val collator = Collator.getInstance(Locale("fa"))
        return list
            .map { c ->
                val sortText = "${c.lastName} ${c.firstName}".trim()
                    .ifEmpty { c.nickName }.ifEmpty { c.companyName }.ifEmpty { c.mobile }
                c to collator.getCollationKey(sortText)
            }
            .sortedBy { it.second }
            .map { it.first }
    }

    // انتخاب چندتایی
    var selectMode by mutableStateOf(false)
    var selectedIds by mutableStateOf<Set<Long>>(emptySet())

    fun toggleSelect(id: Long) {
        selectedIds = if (id in selectedIds) selectedIds - id else selectedIds + id
    }

    fun selectAllVisible() {
        selectMode = true
        selectedIds = visibleContacts.value.map { it.id }.toSet()
    }

    fun clearSelection() {
        selectedIds = emptySet()
        selectMode = false
    }

    fun showGroup(id: Long?) {
        groupFilter.value = id
        clearSelection()
        tab = Tab.Contacts
    }

    fun deleteSelected() {
        val ids = selectedIds
        viewModelScope.launch {
            repo.deleteContacts(ids)
            say("${ids.size} مخاطب حذف شد.")
            clearSelection()
        }
    }

    fun addSelectedToGroup(groupId: Long) {
        val ids = selectedIds
        viewModelScope.launch {
            repo.addToGroup(ids, groupId)
            say("${ids.size} نفر به گروه اضافه شدند.")
            clearSelection()
        }
    }

    fun removeSelectedFromGroup() {
        val gid = groupFilter.value ?: return
        val ids = selectedIds
        viewModelScope.launch {
            repo.removeFromGroup(ids, gid)
            say("${ids.size} نفر از گروه خارج شدند.")
            clearSelection()
        }
    }

    fun sendSelectionToExport() {
        val n = selectedIds.size
        manualIds = manualIds + selectedIds
        exportNumbers = null
        clearSelection()
        tab = Tab.Export
        say("$n نفر به فهرست خروجی افزوده شد.")
    }

    // ---------------------------------------------------------------- ویرایشگر مخاطب
    suspend fun loadForEdit(id: Long): Pair<Contact, Set<Long>>? {
        val c = repo.contact(id) ?: return null
        return c to repo.groupIdsOf(id).toSet()
    }

    fun saveContact(contact: Contact, groupIds: Set<Long>) {
        viewModelScope.launch {
            when (repo.saveContact(contact, groupIds)) {
                is SaveResult.Saved -> {
                    overlay = null
                    say("ذخیره شد.")
                }
                SaveResult.DuplicateMobile -> say("این شماره موبایل قبلاً ثبت شده است.")
            }
        }
    }

    fun deleteContact(id: Long) {
        viewModelScope.launch {
            repo.deleteContacts(listOf(id))
            overlay = null
            say("مخاطب حذف شد.")
        }
    }

    // ---------------------------------------------------------------- گروه‌ها
    fun createGroup(name: String) {
        viewModelScope.launch {
            if (repo.createGroup(name) == null) say("نام گروه خالی یا تکراری است.") else say("گروه ساخته شد.")
        }
    }

    fun createGroupFromSelection(name: String, moveOut: Boolean) {
        val ids = selectedIds
        val from = if (moveOut) groupFilter.value else null
        viewModelScope.launch {
            if (repo.createGroupFrom(name, ids, from) == null) {
                say("نام گروه خالی یا تکراری است.")
            } else {
                say("گروه «${name.trim()}» با ${ids.size} نفر ساخته شد.")
                clearSelection()
            }
        }
    }

    fun splitGroup(groupId: Long, groupName: String, parts: Int, random: Boolean, deleteOriginal: Boolean) {
        viewModelScope.launch {
            repo.splitGroup(groupId, parts, random, groupName, deleteOriginal)
            if (deleteOriginal) {
                if (groupFilter.value == groupId) groupFilter.value = null
                exportRules = exportRules - groupId
                exportNumbers = null
            }
            say("گروه به $parts گروه تقسیم شد.")
        }
    }

    fun renameGroup(id: Long, name: String) {
        viewModelScope.launch {
            if (!repo.renameGroup(id, name)) say("نام گروه خالی یا تکراری است.") else say("نام گروه تغییر کرد.")
        }
    }

    fun deleteGroup(id: Long) {
        viewModelScope.launch {
            repo.deleteGroup(id)
            if (groupFilter.value == id) groupFilter.value = null
            exportRules = exportRules - id
            exportNumbers = null
            say("گروه حذف شد (مخاطبین آن باقی می‌مانند).")
        }
    }

    fun deleteEverything() {
        viewModelScope.launch {
            repo.deleteEverything()
            groupFilter.value = null
            exportRules = emptyMap()
            manualIds = emptySet()
            exportNumbers = null
            clearSelection()
            say("همهٔ اطلاعات پاک شد.")
        }
    }

    // ---------------------------------------------------------------- خروجی پیامک
    var exportRules by mutableStateOf<Map<Long, GroupRule>>(emptyMap())
        private set
    var manualIds by mutableStateOf<Set<Long>>(emptySet())
        private set
    var exportFormat by mutableStateOf(ExportFormat.TXT)
    var separator by mutableStateOf(Separator.NEWLINE)
    var exportNumbers by mutableStateOf<List<String>?>(null)
        private set

    fun setRule(groupId: Long, rule: GroupRule?) {
        exportRules = if (rule == null) exportRules - groupId else exportRules + (groupId to rule)
        exportNumbers = null
    }

    fun updateManualIds(ids: Set<Long>) {
        manualIds = ids
        exportNumbers = null
    }

    fun clearExportSelection() {
        exportRules = emptyMap()
        manualIds = emptySet()
        exportNumbers = null
    }

    fun buildExport() {
        viewModelScope.launch {
            val list = repo.buildNumbers(exportRules, manualIds)
            exportNumbers = list
            if (list.isEmpty()) say("هیچ شماره‌ای انتخاب نشده است.")
        }
    }

    fun defaultNumbersName(): String = "numbers-${stamp()}"

    private fun cleanFileName(raw: String, fallback: String): String {
        var n = raw.trim().replace(Regex("[\\\\/:*?\"<>|\\u0000-\\u001f]"), "").trim().trim('.').trim()
        val ext = exportFormat.extension
        if (n.lowercase().endsWith(".$ext")) n = n.dropLast(ext.length + 1).trim()
        return n.ifEmpty { fallback }.take(80)
    }

    fun deliverNumbers(share: Boolean, fileName: String) {
        val numbers = exportNumbers ?: return
        val base = cleanFileName(fileName, defaultNumbersName())
        viewModelScope.launch {
            val bytes = withContext(Dispatchers.Default) { ExportFormatter.numbersFile(numbers, exportFormat, separator) }
            outFile = OutFile("$base.${exportFormat.extension}", exportFormat.mime, bytes, share)
        }
    }

    fun numbersAsText(): String =
        (exportNumbers ?: emptyList()).joinToString(separator.text)

    // ---------------------------------------------------------------- پشتیبان خودکار هفتگی
    var backupFolder by mutableStateOf<String?>(prefs.getString("backup_uri", null))
        private set
    var lastBackup by mutableStateOf(prefs.getLong("backup_last", 0L))
        private set
    var backupNagDismissed by mutableStateOf(prefs.getBoolean("backup_nag_off", false))
        private set

    fun dismissBackupNag() {
        backupNagDismissed = true
        prefs.edit().putBoolean("backup_nag_off", true).apply()
    }

    fun chooseBackupFolder(uri: Uri) {
        try {
            app.contentResolver.takePersistableUriPermission(
                uri,
                Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION,
            )
        } catch (e: Exception) {
            // برخی پوشه‌ها دسترسی دائمی نمی‌دهند؛ ادامه می‌دهیم
        }
        backupFolder = uri.toString()
        prefs.edit().putString("backup_uri", uri.toString()).apply()
        runBackup(manual = true)
    }

    fun disableAutoBackup() {
        backupFolder = null
        prefs.edit().remove("backup_uri").apply()
    }

    fun runBackup(manual: Boolean) {
        val folder = backupFolder ?: return
        viewModelScope.launch {
            try {
                val data = repo.backupData()
                val bytes = withContext(Dispatchers.Default) { ExportFormatter.backupXlsx(data) }
                withContext(Dispatchers.IO) {
                    val dir = DocumentFile.fromTreeUri(app, Uri.parse(folder)) ?: throw java.io.IOException("no dir")
                    val file = dir.createFile(ExportFormat.XLSX.mime, "phonebook-backup-${stamp()}.xlsx")
                        ?: throw java.io.IOException("no file")
                    app.contentResolver.openOutputStream(file.uri)?.use { it.write(bytes) }
                        ?: throw java.io.IOException("no stream")
                    // فقط ۸ پشتیبان آخر نگه داشته می‌شود
                    dir.listFiles()
                        .filter { it.name?.startsWith("phonebook-backup-") == true }
                        .sortedByDescending { it.name }
                        .drop(8)
                        .forEach { it.delete() }
                }
                val now = System.currentTimeMillis()
                lastBackup = now
                prefs.edit().putLong("backup_last", now).apply()
                if (manual) say("پشتیبان ذخیره شد.")
            } catch (e: Exception) {
                say("پشتیبان‌گیری ناموفق بود. از تنظیمات، پوشه را دوباره انتخاب کنید.")
            }
        }
    }

    init {
        // هنگام باز شدن برنامه: اگر بیش از ۷ روز از آخرین پشتیبان گذشته باشد، خودکار پشتیبان می‌گیرد
        viewModelScope.launch {
            delay(4000)
            val weekMs = 7L * 24 * 60 * 60 * 1000
            if (backupFolder != null && totalContacts.value > 0 && System.currentTimeMillis() - lastBackup > weekMs) {
                runBackup(manual = false)
            }
        }
    }

    // ---------------------------------------------------------------- پشتیبان و فایل نمونه
    fun exportBackup() {
        viewModelScope.launch {
            busy = true
            try {
                val data = repo.backupData()
                val bytes = withContext(Dispatchers.Default) { ExportFormatter.backupXlsx(data) }
                outFile = OutFile("phonebook-backup-${stamp()}.xlsx", ExportFormat.XLSX.mime, bytes, false)
            } finally {
                busy = false
            }
        }
    }

    fun exportSample() {
        viewModelScope.launch {
            val bytes = withContext(Dispatchers.Default) { ExportFormatter.sampleXlsx() }
            outFile = OutFile("phonebook-sample.xlsx", ExportFormat.XLSX.mime, bytes, false)
        }
    }

    // ---------------------------------------------------------------- ذخیره / اشتراک فایل
    var outFile by mutableStateOf<OutFile?>(null)
    var pendingShare by mutableStateOf<Intent?>(null)

    private fun stamp(): String = SimpleDateFormat("yyyyMMdd-HHmm", Locale.US).format(Date())

    fun finishSave(uri: Uri?) {
        val f = outFile
        outFile = null
        if (uri == null || f == null) return
        viewModelScope.launch {
            try {
                withContext(Dispatchers.IO) {
                    app.contentResolver.openOutputStream(uri)?.use { it.write(f.bytes) }
                        ?: throw java.io.IOException("no stream")
                }
                say("فایل ذخیره شد.")
            } catch (e: Exception) {
                say("ذخیرهٔ فایل ناموفق بود.")
            }
        }
    }

    fun prepareShare() {
        val f = outFile ?: return
        outFile = null
        viewModelScope.launch {
            try {
                val intent = withContext(Dispatchers.IO) {
                    val dir = File(app.cacheDir, "exports").apply { mkdirs() }
                    val file = File(dir, f.name)
                    file.writeBytes(f.bytes)
                    val uri = FileProvider.getUriForFile(app, "${app.packageName}.fileprovider", file)
                    Intent(Intent.ACTION_SEND).apply {
                        type = f.mime
                        putExtra(Intent.EXTRA_STREAM, uri)
                        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                    }
                }
                pendingShare = intent
            } catch (e: Exception) {
                say("آماده‌سازی فایل برای اشتراک ناموفق بود.")
            }
        }
    }

    // ---------------------------------------------------------------- ورود از فایل
    var importSession by mutableStateOf<ImportSession?>(null)
    var importReport by mutableStateOf<ImportReport?>(null)

    fun openFile(uri: Uri) {
        viewModelScope.launch {
            busy = true
            try {
                val (name, bytes) = withContext(Dispatchers.IO) {
                    var display: String? = null
                    app.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
                        if (c.moveToFirst()) display = c.getString(0)
                    }
                    val data = app.contentResolver.openInputStream(uri)?.use { it.readBytes() }
                        ?: throw java.io.IOException("no stream")
                    (display ?: uri.lastPathSegment ?: "file") to data
                }
                val sheets = withContext(Dispatchers.Default) { TableReader.read(name, bytes) }
                importSession = createSession(name, sheets)
            } catch (e: UnsupportedFileException) {
                say(e.message ?: "این فایل قابل‌خواندن نیست.")
            } catch (e: Exception) {
                say("خواندن فایل ممکن نشد.")
            } finally {
                busy = false
            }
        }
    }

    private val genericSheetName = Regex("^(sheet|page|csv|txt|برگه|صفحه)\\s*\\d*$", RegexOption.IGNORE_CASE)

    private fun createSession(fileName: String, sheets: List<SheetData>): ImportSession {
        val base = fileName.substringBeforeLast('.').ifBlank { "گروه جدید" }
        val columns = sheets.maxOf { it.columnCount }.coerceIn(1, 40)
        val firstRow = sheets.firstOrNull { it.rows.isNotEmpty() }?.rows?.first().orEmpty()
        val detected = HeaderDetector.detect(firstRow)
        val header = HeaderDetector.looksLikeHeader(detected)
        val mapping: List<ContactField?> = when {
            header -> List(columns) { detected.getOrNull(it) }
            else -> savedMapping(columns) ?: ImportMapper.defaultMapping(columns)
        }
        val multi = sheets.size > 1
        val names = sheets.mapIndexed { i, s ->
            if (genericSheetName.matches(s.name.trim())) (if (multi) "$base ${i + 1}" else base) else s.name
        }
        return ImportSession(fileName, sheets, columns, mapping, header, names)
    }

    private fun savedMapping(columns: Int): List<ContactField?>? {
        val saved = prefs.getString("last_mapping", null) ?: return null
        val parts = saved.split(",")
        if (parts.size != columns) return null
        val result = parts.map { p -> ContactField.values().firstOrNull { it.key == p } }
        return if (ContactField.Mobile in result) result else null
    }

    fun cancelImport() {
        importSession = null
    }

    fun runImport() {
        val s = importSession ?: return
        if (ContactField.Mobile !in s.mapping) {
            say("ستون «موبایل» را مشخص کنید.")
            return
        }
        if (s.includes.none { it }) {
            say("حداقل یک برگه را انتخاب کنید.")
            return
        }
        viewModelScope.launch {
            busy = true
            try {
                val mapping = s.mapping.toList()
                val report = withContext(Dispatchers.Default) {
                    val items = ArrayList<Pair<String?, List<ContactDraft>>>()
                    var invalid = 0
                    var duplicates = 0
                    val samples = ArrayList<String>()
                    for ((i, sheet) in s.sheets.withIndex()) {
                        if (!s.includes[i]) continue
                        val r = ImportMapper.parse(sheet, mapping, s.hasHeader)
                        items.add((if (s.assignGroups) s.groupNames[i] else null) to r.contacts)
                        invalid += r.invalid.size
                        duplicates += r.duplicatesMerged
                        for (row in r.invalid) {
                            if (samples.size >= 5) break
                            samples.add("ردیف ${row.rowNumber}: «${row.rawValue.ifEmpty { "خالی" }}»")
                        }
                    }
                    repo.importDrafts(items, s.overwrite, invalid, samples, duplicates)
                }
                prefs.edit().putString("last_mapping", mapping.joinToString(",") { it?.key ?: "-" }).apply()
                importReport = report
                importSession = null
            } catch (e: Exception) {
                say("ورود اطلاعات ناموفق بود: ${e.message ?: ""}")
            } finally {
                busy = false
            }
        }
    }
}
