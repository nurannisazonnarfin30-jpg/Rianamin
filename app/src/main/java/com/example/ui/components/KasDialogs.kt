package com.example.ui.components

import android.content.Intent
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.ArrowDropDown
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.TableChart
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.export.ExportFormat
import com.example.model.CashTransaction
import com.example.model.Employee
import com.example.model.TransactionType
import com.example.model.currentDateIso
import com.example.model.formatMonthLabel
import com.example.model.formatRupiah
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.util.AppShareHelper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun EmployeeFormDialog(
    initialEmployee: Employee?,
    isSaving: Boolean,
    onDismiss: () -> Unit,
    onSave: (nama: String, npk: String, bagian: String, gajiKotor: Long, aktif: Boolean) -> Unit
) {
    var nama by remember(initialEmployee) { mutableStateOf(initialEmployee?.nama ?: "") }
    var npk by remember(initialEmployee) { mutableStateOf(initialEmployee?.npk ?: "") }
    var bagian by remember(initialEmployee) { mutableStateOf(initialEmployee?.bagian ?: "Line 82") }
    var gajiKotorText by remember(initialEmployee) {
        mutableStateOf(
            if (initialEmployee != null && initialEmployee.gajiKotor > 0L) initialEmployee.gajiKotor.toString()
            else ""
        )
    }
    var aktif by remember(initialEmployee) { mutableStateOf(initialEmployee?.aktif ?: true) }
    var validationError by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = { if (!isSaving) onDismiss() },
        title = {
            Text(
                text = if (initialEmployee == null) "Tambah Karyawan Line 82" else "Edit Karyawan Line 82",
                style = MaterialTheme.typography.titleLarge
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                OutlinedTextField(
                    value = nama,
                    onValueChange = {
                        if (it.length <= 80) nama = it
                        validationError = null
                    },
                    label = { Text("Nama Karyawan *") },
                    placeholder = { Text("Contoh: Budi Santoso") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("employee_name_input")
                )
                OutlinedTextField(
                    value = npk,
                    onValueChange = {
                        if (it.length <= 30) npk = it
                        validationError = null
                    },
                    label = { Text("No. NPK Karyawan *") },
                    placeholder = { Text("Contoh: 820145") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("employee_npk_input")
                )
                OutlinedTextField(
                    value = bagian,
                    onValueChange = { if (it.length <= 50) bagian = it },
                    label = { Text("Bagian / Shift") },
                    placeholder = { Text("Line 82 - Shift A") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("employee_bagian_input")
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { aktif = !aktif }
                        .padding(vertical = 4.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Status Karyawan Aktif", style = MaterialTheme.typography.titleSmall)
                        Text(
                            "Karyawan aktif tampil otomatis di rekap uang kas terkumpul.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(checked = aktif, onCheckedChange = { aktif = it })
                }

                if (validationError != null) {
                    Text(
                        text = validationError.orEmpty(),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }
            }
        },
        confirmButton = {
            Button(
                enabled = !isSaving,
                modifier = Modifier.testTag("save_employee_button"),
                onClick = {
                    val cleanNama = nama.trim()
                    val cleanNpk = npk.trim()
                    val preservedGaji = initialEmployee?.gajiKotor ?: 0L
                    when {
                        cleanNama.isEmpty() -> validationError = "Nama karyawan wajib diisi."
                        cleanNpk.isEmpty() -> validationError = "Nomor NPK karyawan wajib diisi."
                        else -> onSave(cleanNama, cleanNpk, bagian.trim(), preservedGaji, aktif)
                    }
                }
            ) {
                if (isSaving) {
                    CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                } else {
                    Text("Simpan")
                }
            }
        },
        dismissButton = {
            TextButton(enabled = !isSaving, onClick = onDismiss) {
                Text("Batal")
            }
        }
    )
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun TransactionFormDialog(
    employees: List<Employee>,
    initialTransaction: CashTransaction?,
    preselectedEmployee: Employee?,
    defaultMonth: String,
    isSaving: Boolean,
    onDismiss: () -> Unit,
    onSave: (
        karyawan: Employee?,
        jenis: TransactionType,
        nominal: Long,
        tanggalIso: String,
        keterangan: String
    ) -> Unit
) {
    val initialEmp = remember(initialTransaction, preselectedEmployee, employees) {
        when {
            initialTransaction != null && initialTransaction.karyawanId.isNotBlank() ->
                employees.firstOrNull { it.id == initialTransaction.karyawanId }
            preselectedEmployee != null -> preselectedEmployee
            else -> employees.firstOrNull { it.aktif } ?: employees.firstOrNull()
        }
    }

    var selectedEmployee by remember(initialEmp) { mutableStateOf(initialEmp) }
    var jenis by remember(initialTransaction) {
        mutableStateOf(
            initialTransaction?.typeEnum ?: TransactionType.POTONGAN_KAS
        )
    }
    var nominalText by remember(initialTransaction) {
        mutableStateOf(initialTransaction?.nominal?.toString() ?: "")
    }
    var tanggalIso by remember(initialTransaction, defaultMonth) {
        val today = currentDateIso()
        val initialDate = initialTransaction?.tanggalIso
            ?: if (today.startsWith(defaultMonth)) today else "$defaultMonth-01"
        mutableStateOf(initialDate)
    }
    var keterangan by remember(initialTransaction) {
        mutableStateOf(initialTransaction?.keterangan ?: "")
    }
    var dropdownExpanded by remember { mutableStateOf(false) }
    var validationError by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = { if (!isSaving) onDismiss() },
        title = {
            Text(
                text = if (initialTransaction == null) "Catat Transaksi Kas Line 82" else "Edit Transaksi Kas",
                style = MaterialTheme.typography.titleLarge
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 460.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text("Jenis Transaksi", style = MaterialTheme.typography.titleSmall)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    TransactionType.entries.forEach { option ->
                        FilterChip(
                            selected = jenis == option,
                            onClick = {
                                jenis = option
                                if (option == TransactionType.POTONGAN_KAS && selectedEmployee == null) {
                                    selectedEmployee = employees.firstOrNull { it.aktif } ?: employees.firstOrNull()
                                }
                                validationError = null
                            },
                            label = { Text(option.label) }
                        )
                    }
                }

                ExposedDropdownMenuBox(
                    expanded = dropdownExpanded,
                    onExpandedChange = { dropdownExpanded = !dropdownExpanded }
                ) {
                    val empLabel = selectedEmployee?.let { "${it.nama} • NPK ${it.npk}" }
                        ?: if (jenis == TransactionType.POTONGAN_KAS) "Pilih Karyawan Line 82 *" else "Kas Umum Line 82 (Tanpa Karyawan)"

                    OutlinedTextField(
                        value = empLabel,
                        onValueChange = {},
                        readOnly = true,
                        label = {
                            Text(
                                if (jenis == TransactionType.POTONGAN_KAS) "Karyawan & No. NPK *"
                                else "Karyawan Terkait (Opsional)"
                            )
                        },
                        trailingIcon = {
                            Icon(Icons.Rounded.ArrowDropDown, contentDescription = "Pilih karyawan")
                        },
                        modifier = Modifier
                            .menuAnchor(MenuAnchorType.PrimaryNotEditable)
                            .fillMaxWidth()
                            .testTag("transaction_employee_dropdown")
                    )

                    ExposedDropdownMenu(
                        expanded = dropdownExpanded,
                        onDismissRequest = { dropdownExpanded = false }
                    ) {
                        if (jenis != TransactionType.POTONGAN_KAS) {
                            DropdownMenuItem(
                                text = { Text("Kas Umum Line 82 (Umum)") },
                                onClick = {
                                    selectedEmployee = null
                                    dropdownExpanded = false
                                }
                            )
                        }
                        if (employees.isEmpty()) {
                            DropdownMenuItem(
                                text = { Text("Belum ada karyawan. Tambah di tab Karyawan dulu.") },
                                onClick = { dropdownExpanded = false }
                            )
                        } else {
                            employees.forEach { emp ->
                                DropdownMenuItem(
                                    text = {
                                        Column {
                                            Text(emp.nama, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                                            Text(
                                                "NPK: ${emp.npk} • ${emp.bagian.ifBlank { "Line 82" }}",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    },
                                    onClick = {
                                        selectedEmployee = emp
                                        dropdownExpanded = false
                                        validationError = null
                                    }
                                )
                            }
                        }
                    }
                }

                OutlinedTextField(
                    value = nominalText,
                    onValueChange = { input ->
                        val digits = input.filter { it.isDigit() }
                        if (digits.length <= 10) nominalText = digits
                        validationError = null
                    },
                    label = { Text("Nominal (Rp) *") },
                    placeholder = { Text("Contoh: 50000") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    supportingText = {
                        val parsed = nominalText.toLongOrNull() ?: 0L
                        Text("Jumlah: ${formatRupiah(parsed)}")
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("transaction_amount_input")
                )

                // Quick amount chips for convenience
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    listOf(25_000L, 50_000L, 100_000L).forEach { preset ->
                        FilterChip(
                            selected = nominalText == preset.toString(),
                            onClick = {
                                nominalText = preset.toString()
                                validationError = null
                            },
                            label = { Text(formatRupiah(preset)) }
                        )
                    }
                }

                OutlinedTextField(
                    value = tanggalIso,
                    onValueChange = {
                        if (it.length <= 10) tanggalIso = it
                        validationError = null
                    },
                    label = { Text("Tanggal (YYYY-MM-DD) *") },
                    placeholder = { Text("2026-12-13") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("transaction_date_input")
                )

                OutlinedTextField(
                    value = keterangan,
                    onValueChange = { if (it.length <= 200) keterangan = it },
                    label = { Text("Keterangan") },
                    placeholder = { Text("Iuran kas bulanan / Konsumsi lembur") },
                    maxLines = 2,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("transaction_note_input")
                )

                if (validationError != null) {
                    Text(
                        text = validationError.orEmpty(),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }
            }
        },
        confirmButton = {
            Button(
                enabled = !isSaving,
                modifier = Modifier.testTag("save_transaction_button"),
                onClick = {
                    val nominal = nominalText.toLongOrNull() ?: 0L
                    val cleanDate = tanggalIso.trim()
                    when {
                        jenis == TransactionType.POTONGAN_KAS && selectedEmployee == null ->
                            validationError = "Pilih karyawan Line 82 terlebih dahulu (atau tambah karyawan di tab Karyawan)."
                        nominal !in 1L..1_000_000_000L ->
                            validationError = "Nominal harus lebih dari Rp 0."
                        !Regex("^[0-9]{4}-[0-9]{2}-[0-9]{2}$").matches(cleanDate) ->
                            validationError = "Format tanggal harus YYYY-MM-DD (misal: 2026-12-13)."
                        else -> onSave(selectedEmployee, jenis, nominal, cleanDate, keterangan.trim())
                    }
                }
            ) {
                if (isSaving) {
                    CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                } else {
                    Text("Simpan")
                }
            }
        },
        dismissButton = {
            TextButton(enabled = !isSaving, onClick = onDismiss) {
                Text("Batal")
            }
        }
    )
}

@Composable
fun ExportDialog(
    selectedMonth: String,
    employeeCount: Int,
    onDismiss: () -> Unit,
    onDownloadToDevice: (format: ExportFormat, includeAllMonths: Boolean) -> Unit,
    onShareFile: (format: ExportFormat, includeAllMonths: Boolean) -> Unit
) {
    var selectedFormat by remember { mutableStateOf(ExportFormat.XLSX) }
    var includeAllMonths by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        icon = {
            Icon(
                imageVector = Icons.Rounded.TableChart,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary
            )
        },
        title = {
            Text("Ekspor Rekap Kas Line 82", style = MaterialTheme.typography.titleLarge)
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    text = "File berisi data Nama & No. NPK karyawan ($employeeCount karyawan), rekap uang kas terkumpul bulanan & kumulatif, dan rincian transaksi.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Text("Pilih Format Berkas", style = MaterialTheme.typography.titleSmall)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    ExportFormat.entries.forEach { fmt ->
                        FilterChip(
                            selected = selectedFormat == fmt,
                            onClick = { selectedFormat = fmt },
                            label = { Text(fmt.label) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                Text("Cakupan Transaksi", style = MaterialTheme.typography.titleSmall)
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = if (!includeAllMonths) MaterialTheme.colorScheme.primaryContainer
                        else MaterialTheme.colorScheme.surfaceVariant,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { includeAllMonths = false }
                    ) {
                        Text(
                            text = "Bulan Terpilih (${formatMonthLabel(selectedMonth)})",
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Medium,
                            modifier = Modifier.padding(12.dp)
                        )
                    }
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = if (includeAllMonths) MaterialTheme.colorScheme.primaryContainer
                        else MaterialTheme.colorScheme.surfaceVariant,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { includeAllMonths = true }
                    ) {
                        Text(
                            text = "Semua Periode Transaksi (Rekap kas tetap ${formatMonthLabel(selectedMonth)})",
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Medium,
                            modifier = Modifier.padding(12.dp)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(4.dp))
                Button(
                    onClick = { onDownloadToDevice(selectedFormat, includeAllMonths) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("export_download_button")
                ) {
                    Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Unduh Langsung (${selectedFormat.extension.uppercase()})")
                }
                OutlinedButton(
                    onClick = { onShareFile(selectedFormat, includeAllMonths) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("export_share_button")
                ) {
                    Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Bagikan / Buka di Aplikasi Lain")
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Tutup")
            }
        }
    )
}

@Composable
fun ConfirmDeleteDialog(
    title: String,
    message: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title, style = MaterialTheme.typography.titleLarge) },
        text = { Text(message, style = MaterialTheme.typography.bodyMedium) },
        confirmButton = {
            Button(
                onClick = onConfirm,
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.error,
                    contentColor = MaterialTheme.colorScheme.onError
                )
            ) {
                Text("Hapus")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Batal")
            }
        }
    )
}

@Composable
fun ShareAppDialog(
    spaceCode: String? = null,
    lineName: String? = null,
    onShowMessage: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val scope = rememberCoroutineScope()
    val meta = remember { AppShareHelper.getAppPackageMeta(context) }

    var isWorking by remember { mutableStateOf(false) }
    var statusText by remember { mutableStateOf<String?>(null) }

    val createApkDocLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument(AppShareHelper.APK_MIME_TYPE)
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            isWorking = true
            val res = withContext(Dispatchers.IO) {
                runCatching {
                    context.contentResolver.openOutputStream(uri)?.use { out ->
                        AppShareHelper.copyApkToOutputStream(context, out).getOrThrow()
                    } ?: error("Tidak dapat menulis ke lokasi berkas pilihan.")
                }
            }
            isWorking = false
            res.fold(
                onSuccess = {
                    val msg = "Berkas ${meta.fileName} berhasil disimpan."
                    statusText = msg
                    onShowMessage(msg)
                },
                onFailure = { err ->
                    val msg = "Gagal menyimpan APK: ${err.localizedMessage}"
                    statusText = msg
                    onShowMessage(msg)
                }
            )
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        icon = {
            Icon(
                imageVector = Icons.Rounded.Share,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary
            )
        },
        title = {
            Text(
                text = "Unduh & Bagikan Aplikasi",
                style = MaterialTheme.typography.titleLarge
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 520.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Surface(
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        ChutexLogoBadge(badgeSize = 46.dp, showWordmark = true)
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Kas Line 82 • v${meta.versionName}",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "${meta.fileName} (${AppShareHelper.formatFileSizeMb(meta.apkSizeBytes)})",
                                style = MaterialTheme.typography.bodySmall.copy(fontFamily = JetBrainsMonoFontFamily),
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

                if (!spaceCode.isNullOrBlank()) {
                    Surface(
                        color = MaterialTheme.colorScheme.primaryContainer,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 8.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "KODE RUANG LINE 82",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                                Text(
                                    text = spaceCode.trim().uppercase(),
                                    style = MaterialTheme.typography.titleMedium.copy(
                                        fontFamily = JetBrainsMonoFontFamily,
                                        fontWeight = FontWeight.Bold
                                    ),
                                    color = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                            }
                            IconButton(
                                onClick = {
                                    clipboard.setText(AnnotatedString(spaceCode.trim().uppercase()))
                                    onShowMessage("Kode ruang ${spaceCode.trim().uppercase()} disalin")
                                },
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("share_app_copy_code_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.ContentCopy,
                                    contentDescription = "Salin kode ruang",
                                    tint = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                            }
                        }
                    }
                }

                if (isWorking) {
                    LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                }

                if (statusText != null) {
                    Surface(
                        color = MaterialTheme.colorScheme.secondaryContainer,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = statusText.orEmpty(),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                            modifier = Modifier.padding(10.dp)
                        )
                    }
                }

                Button(
                    enabled = !isWorking,
                    onClick = {
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                            scope.launch {
                                isWorking = true
                                val res = withContext(Dispatchers.IO) {
                                    AppShareHelper.saveApkToDownloads(context)
                                }
                                isWorking = false
                                res.fold(
                                    onSuccess = { savedPath ->
                                        val msg = "APK tersimpan di $savedPath"
                                        statusText = msg
                                        onShowMessage(msg)
                                    },
                                    onFailure = {
                                        createApkDocLauncher.launch(meta.fileName)
                                    }
                                )
                            }
                        } else {
                            createApkDocLauncher.launch(meta.fileName)
                        }
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("share_app_download_apk_button")
                ) {
                    Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Unduh / Simpan File APK")
                }

                FilledTonalButton(
                    enabled = !isWorking,
                    onClick = {
                        scope.launch {
                            isWorking = true
                            val res = withContext(Dispatchers.IO) {
                                AppShareHelper.createShareApkIntent(context, spaceCode, lineName)
                            }
                            isWorking = false
                            res.fold(
                                onSuccess = { intent ->
                                    runCatching {
                                        context.startActivity(
                                            Intent.createChooser(intent, "Bagikan APK Kas Line 82")
                                        )
                                    }.onFailure { err ->
                                        val msg = "Gagal membuka menu bagikan: ${err.localizedMessage}"
                                        statusText = msg
                                        onShowMessage(msg)
                                    }
                                },
                                onFailure = { err ->
                                    val msg = err.localizedMessage ?: "Gagal menyiapkan berkas APK."
                                    statusText = msg
                                    onShowMessage(msg)
                                }
                            )
                        }
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("share_app_send_apk_button")
                ) {
                    Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Bagikan File APK (WhatsApp / Lainnya)")
                }

                OutlinedButton(
                    enabled = !isWorking,
                    onClick = {
                        val intent = AppShareHelper.createShareInviteIntent(context, spaceCode, lineName)
                        runCatching {
                            context.startActivity(
                                Intent.createChooser(intent, "Bagikan Undangan Kas Line 82")
                            )
                        }.onFailure { err ->
                            onShowMessage("Gagal membagikan undangan: ${err.localizedMessage}")
                        }
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("share_app_send_invite_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.Send,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Bagikan Teks Undangan & Kode Ruang")
                }

                TextButton(
                    enabled = !isWorking,
                    onClick = {
                        val text = AppShareHelper.buildInviteMessage(spaceCode, lineName, meta.versionName)
                        clipboard.setText(AnnotatedString(text))
                        val msg = "Teks undangan Kas Line 82 disalin ke clipboard"
                        statusText = msg
                        onShowMessage(msg)
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("share_app_copy_invite_button")
                ) {
                    Icon(Icons.Rounded.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Salin Teks Undangan")
                }

                Text(
                    text = if (meta.isSplitApk) {
                        "Catatan: Perangkat ini menggunakan split APK; jika penerima gagal memasang file tunggal, bagikan installer lengkap dari perangkat utama atau proyek."
                    } else {
                        "Penerima file .apk cukup membuka berkas dari WhatsApp atau File Manager lalu mengizinkan pemasangan aplikasi."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Tutup")
            }
        }
    )
}
