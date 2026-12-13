package com.example.ui.screens

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Payments
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.QrCode2
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.model.CashPayment
import com.example.model.Employee
import com.example.model.KasSpace
import com.example.model.PaymentMethod
import com.example.model.PaymentStatus
import com.example.model.TransactionType
import com.example.model.formatMonthLabel
import com.example.model.formatRupiah
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.NpkBadge
import com.example.ui.theme.DeductionAmber
import com.example.ui.theme.DeductionAmberContainer
import com.example.ui.theme.ExpenseRed
import com.example.ui.theme.ExpenseRedContainer
import com.example.ui.theme.IncomeGreen
import com.example.ui.theme.IncomeGreenContainer
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.util.PhotoProofEncoder
import com.example.util.QrCodeGenerator
import com.example.viewmodel.KasDashboardData
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)
@Composable
fun PembayaranScreen(
    data: KasDashboardData,
    isSaving: Boolean,
    onShowMessage: (String) -> Unit,
    onSubmitPayment: (
        karyawan: Employee?,
        manualNama: String,
        manualNpk: String,
        metode: PaymentMethod,
        nominal: Long,
        referensi: String,
        photoBase64: String
    ) -> Unit,
    onApprovePayment: (CashPayment, TransactionType) -> Unit,
    onRejectPayment: (CashPayment) -> Unit,
    onSavePaymentSettings: (
        merchantName: String,
        qrisPayload: String,
        dana: String,
        danaName: String,
        ovo: String,
        gopay: String,
        shopeepay: String,
        onDone: () -> Unit
    ) -> Unit,
    modifier: Modifier = Modifier
) {
    val space = data.activeSpace ?: return
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val scope = rememberCoroutineScope()

    var selectedMethod by remember { mutableStateOf(PaymentMethod.QRIS) }
    var selectedEmployee by remember(data.employees) {
        mutableStateOf(data.employees.firstOrNull { it.aktif } ?: data.employees.firstOrNull())
    }
    var employeeDropdownExpanded by remember { mutableStateOf(false) }
    var manualNama by remember { mutableStateOf(data.activeUserAccount?.nama.orEmpty()) }
    var manualNpk by remember { mutableStateOf(data.activeUserAccount?.npk.orEmpty()) }
    var nominalText by remember { mutableStateOf("50000") }
    var referensi by remember { mutableStateOf("") }
    var photoBase64 by remember { mutableStateOf("") }
    var photoInfo by remember { mutableStateOf<String?>(null) }
    var isEncodingPhoto by remember { mutableStateOf(false) }
    var pendingCameraUri by remember { mutableStateOf<Uri?>(null) }
    var validationError by remember { mutableStateOf<String?>(null) }
    var showSettingsDialog by remember { mutableStateOf(false) }

    val previewBitmap = remember(photoBase64) {
        PhotoProofEncoder.decodeBase64ToImageBitmap(photoBase64)
    }

    fun processProofUri(uri: Uri) {
        isEncodingPhoto = true
        validationError = null
        scope.launch {
            val encoded = withContext(Dispatchers.IO) {
                PhotoProofEncoder.encodeUriToBase64Jpeg(context, uri)
            }
            isEncodingPhoto = false
            encoded.fold(
                onSuccess = { res ->
                    photoBase64 = res.base64
                    photoInfo = "Bukti foto siap dikirim (${res.byteSize / 1024} KB)"
                },
                onFailure = { e ->
                    onShowMessage(e.localizedMessage ?: "Gagal memproses foto bukti")
                }
            )
        }
    }

    val cameraLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicture()
    ) { success ->
        val uri = pendingCameraUri
        pendingCameraUri = null
        if (success && uri != null) {
            processProofUri(uri)
        }
    }

    val cameraPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            val uri = PhotoProofEncoder.createTempCameraUri(context)
            pendingCameraUri = uri
            cameraLauncher.launch(uri)
        } else {
            onShowMessage("Izin kamera ditolak. Anda dapat memilih screenshot transfer dari galeri.")
        }
    }

    val galleryLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            processProofUri(uri)
        }
    }

    val qrBitmap = remember(space.qrisPayload) {
        QrCodeGenerator.renderQrBitmap(
            content = space.qrisPayload.ifBlank { "QRIS-${space.spaceCode}-${space.qrisMerchantName}" },
            pixelSize = 480
        )
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 96.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        if (data.isAdminMode) {
            item {
                OutlinedButton(
                    onClick = { showSettingsDialog = true },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("payment_settings_button")
                ) {
                    Icon(Icons.Rounded.Settings, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Atur Kode QRIS & Nomor E-Wallet Line 82")
                }
            }
        }

        // Method Picker + QRIS / E-Wallet Display Card
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                shape = MaterialTheme.shapes.large,
                elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = if (selectedMethod == PaymentMethod.QRIS) Icons.Rounded.QrCode2
                            else Icons.Rounded.AccountBalanceWallet,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Pembayaran Kas via QRIS & E-Wallet", style = MaterialTheme.typography.titleMedium)
                    }

                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        PaymentMethod.entries.forEach { method ->
                            FilterChip(
                                selected = selectedMethod == method,
                                onClick = { selectedMethod = method },
                                label = { Text(method.label) },
                                modifier = Modifier.testTag("payment_method_${method.name.lowercase()}")
                            )
                        }
                    }

                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                    if (selectedMethod == PaymentMethod.QRIS) {
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = space.qrisMerchantName.ifBlank { "KAS LINE 82" },
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold
                            )
                            Surface(
                                color = Color.White,
                                shape = RoundedCornerShape(16.dp),
                                tonalElevation = 2.dp,
                                shadowElevation = 2.dp
                            ) {
                                Image(
                                    bitmap = qrBitmap,
                                    contentDescription = "Kode QRIS ${space.qrisMerchantName}",
                                    modifier = Modifier
                                        .size(210.dp)
                                        .padding(12.dp)
                                )
                            }
                            Text(
                                text = "Pindai kode QRIS di atas dengan BCA, BRI, Mandiri, DANA, OVO, GoPay, atau ShopeePay.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Surface(
                                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f),
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = "Atau transfer DANA: ${space.effectiveDanaNumber()} (a.n. ${space.effectiveDanaName()})",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                                )
                            }
                            OutlinedButton(
                                onClick = {
                                    clipboard.setText(AnnotatedString(space.qrisPayload))
                                    onShowMessage("Payload QRIS disalin ke clipboard")
                                },
                                modifier = Modifier.height(44.dp)
                            ) {
                                Icon(Icons.Rounded.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Salin String QRIS")
                            }
                        }
                    } else {
                        val destNumber = space.accountFor(selectedMethod)
                        val destName = if (selectedMethod == PaymentMethod.DANA) space.effectiveDanaName() else ""
                        Surface(
                            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = "Tujuan Transfer ${selectedMethod.label}",
                                    style = MaterialTheme.typography.labelLarge
                                )
                                if (destName.isNotBlank()) {
                                    Text(
                                        text = "a.n. $destName",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }
                                if (destNumber.isBlank()) {
                                    Text(
                                        text = "Nomor ${selectedMethod.label} belum diatur oleh Admin Line 82.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                } else {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = destNumber,
                                            style = MaterialTheme.typography.headlineSmall.copy(
                                                fontFamily = JetBrainsMonoFontFamily,
                                                fontWeight = FontWeight.Bold
                                            )
                                        )
                                        IconButton(
                                            onClick = {
                                                clipboard.setText(AnnotatedString(destNumber))
                                                onShowMessage("Nomor ${selectedMethod.label} disalin")
                                            },
                                            modifier = Modifier.minimumInteractiveComponentSize()
                                        ) {
                                            Icon(Icons.Rounded.ContentCopy, contentDescription = "Salin nomor")
                                        }
                                    }

                                    OutlinedButton(
                                        onClick = {
                                            val scheme = selectedMethod.schemeUriPrefix
                                            if (scheme != null) {
                                                val intent = Intent(Intent.ACTION_VIEW, Uri.parse(scheme))
                                                runCatching { context.startActivity(intent) }
                                                    .onFailure {
                                                        clipboard.setText(AnnotatedString(destNumber))
                                                        onShowMessage("Aplikasi ${selectedMethod.label} tidak terpasang; nomor tujuan sudah disalin.")
                                                    }
                                            }
                                        },
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(44.dp)
                                    ) {
                                        Icon(Icons.AutoMirrored.Rounded.OpenInNew, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text("Buka Aplikasi ${selectedMethod.label}")
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // Confirmation Form
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                shape = MaterialTheme.shapes.large,
                elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = "Kirim Konfirmasi Pembayaran (${formatMonthLabel(data.selectedMonth)})",
                        style = MaterialTheme.typography.titleMedium
                    )

                    if (data.employees.isNotEmpty()) {
                        ExposedDropdownMenuBox(
                            expanded = employeeDropdownExpanded,
                            onExpandedChange = { employeeDropdownExpanded = !employeeDropdownExpanded }
                        ) {
                            OutlinedTextField(
                                value = selectedEmployee?.let { "${it.nama} • NPK ${it.npk}" } ?: "Isi Manual",
                                onValueChange = {},
                                readOnly = true,
                                label = { Text("Nama & No. NPK Karyawan *") },
                                modifier = Modifier
                                    .menuAnchor(MenuAnchorType.PrimaryNotEditable)
                                    .fillMaxWidth()
                            )
                            ExposedDropdownMenu(
                                expanded = employeeDropdownExpanded,
                                onDismissRequest = { employeeDropdownExpanded = false }
                            ) {
                                data.employees.forEach { emp ->
                                    DropdownMenuItem(
                                        text = { Text("${emp.nama} (NPK ${emp.npk})") },
                                        onClick = {
                                            selectedEmployee = emp
                                            employeeDropdownExpanded = false
                                        }
                                    )
                                }
                                DropdownMenuItem(
                                    text = { Text("Isi Nama & NPK Manual") },
                                    onClick = {
                                        selectedEmployee = null
                                        employeeDropdownExpanded = false
                                    }
                                )
                            }
                        }
                    }

                    if (selectedEmployee == null) {
                        OutlinedTextField(
                            value = manualNama,
                            onValueChange = { manualNama = it.take(80); validationError = null },
                            label = { Text("Nama Karyawan *") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        OutlinedTextField(
                            value = manualNpk,
                            onValueChange = { manualNpk = it.take(30); validationError = null },
                            label = { Text("No. NPK *") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }

                    OutlinedTextField(
                        value = nominalText,
                        onValueChange = {
                            nominalText = it.filter { c -> c.isDigit() }.take(10)
                            validationError = null
                        },
                        label = { Text("Nominal Dibayar (Rp) *") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        supportingText = { Text(formatRupiah(nominalText.toLongOrNull() ?: 0L)) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("payment_amount_input")
                    )

                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(25_000L, 50_000L, 100_000L).forEach { preset ->
                            FilterChip(
                                selected = nominalText == preset.toString(),
                                onClick = { nominalText = preset.toString() },
                                label = { Text(formatRupiah(preset)) }
                            )
                        }
                    }

                    OutlinedTextField(
                        value = referensi,
                        onValueChange = { referensi = it.take(120) },
                        label = { Text("No. Referensi / Catatan Transfer") },
                        placeholder = { Text("Contoh: QRIS-20261213-01 / DANA") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )

                    Text(
                        text = "Lampiran Foto Bukti Transfer (Opsional)",
                        style = MaterialTheme.typography.labelLarge
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            enabled = !isEncodingPhoto && !isSaving,
                            onClick = {
                                val granted = ContextCompat.checkSelfPermission(
                                    context,
                                    Manifest.permission.CAMERA
                                ) == PackageManager.PERMISSION_GRANTED
                                if (granted) {
                                    val uri = PhotoProofEncoder.createTempCameraUri(context)
                                    pendingCameraUri = uri
                                    cameraLauncher.launch(uri)
                                } else {
                                    cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
                                }
                            },
                            modifier = Modifier
                                .weight(1f)
                                .height(46.dp)
                                .testTag("payment_proof_camera_button")
                        ) {
                            Icon(Icons.Rounded.CameraAlt, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Kamera")
                        }
                        OutlinedButton(
                            enabled = !isEncodingPhoto && !isSaving,
                            onClick = {
                                galleryLauncher.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                )
                            },
                            modifier = Modifier
                                .weight(1f)
                                .height(46.dp)
                                .testTag("payment_proof_gallery_button")
                        ) {
                            Icon(Icons.Rounded.PhotoLibrary, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Galeri")
                        }
                    }

                    if (isEncodingPhoto) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Memproses foto bukti...", style = MaterialTheme.typography.bodySmall)
                        }
                    } else if (previewBitmap != null) {
                        Box(modifier = Modifier.fillMaxWidth()) {
                            Image(
                                bitmap = previewBitmap,
                                contentDescription = "Pratinjau foto bukti pembayaran",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(140.dp)
                                    .clip(RoundedCornerShape(12.dp))
                            )
                            IconButton(
                                onClick = {
                                    photoBase64 = ""
                                    photoInfo = null
                                },
                                modifier = Modifier
                                    .align(Alignment.TopEnd)
                                    .padding(4.dp)
                                    .minimumInteractiveComponentSize()
                            ) {
                                Surface(color = Color(0xAA000000), shape = RoundedCornerShape(10.dp)) {
                                    Icon(
                                        imageVector = Icons.Rounded.DeleteOutline,
                                        contentDescription = "Hapus lampiran foto",
                                        tint = Color.White,
                                        modifier = Modifier.padding(6.dp)
                                    )
                                }
                            }
                        }
                        if (photoInfo != null) {
                            Text(
                                text = photoInfo.orEmpty(),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }

                    if (validationError != null) {
                        Text(
                            text = validationError.orEmpty(),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error
                        )
                    }

                    Button(
                        enabled = !isSaving && !isEncodingPhoto,
                        onClick = {
                            val nominal = nominalText.toLongOrNull() ?: 0L
                            val nama = selectedEmployee?.nama ?: manualNama.trim()
                            val npk = selectedEmployee?.npk ?: manualNpk.trim()
                            when {
                                nama.isBlank() -> validationError = "Nama karyawan wajib diisi."
                                npk.isBlank() -> validationError = "Nomor NPK wajib diisi."
                                nominal <= 0L -> validationError = "Nominal harus lebih dari Rp 0."
                                else -> {
                                    onSubmitPayment(
                                        selectedEmployee,
                                        nama,
                                        npk,
                                        selectedMethod,
                                        nominal,
                                        referensi,
                                        photoBase64
                                    )
                                    referensi = ""
                                    photoBase64 = ""
                                    photoInfo = null
                                }
                            }
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("submit_payment_button")
                    ) {
                        if (isSaving) {
                            CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                        } else {
                            Icon(Icons.Rounded.CheckCircle, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Kirim Konfirmasi ${selectedMethod.label}")
                        }
                    }
                }
            }
        }

        // Payment history & verification queue
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Riwayat & Verifikasi Pembayaran", style = MaterialTheme.typography.titleMedium)
                Text(
                    text = "${data.payments.size} total",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        if (data.payments.isEmpty()) {
            item {
                EmptyStateCard(
                    icon = Icons.Rounded.Payments,
                    title = "Belum ada pembayaran QRIS / E-Wallet",
                    description = "Kirim konfirmasi pembayaran melalui QRIS atau E-Wallet di atas. Admin dapat memverifikasi dan langsung mencatatnya ke buku kas."
                )
            }
        } else {
            items(data.payments, key = { it.id }) { payment ->
                PaymentHistoryCard(
                    payment = payment,
                    isAdminMode = data.isAdminMode,
                    isSaving = isSaving,
                    onApprovePotongan = { onApprovePayment(payment, TransactionType.POTONGAN_KAS) },
                    onApproveMasuk = { onApprovePayment(payment, TransactionType.KAS_MASUK) },
                    onReject = { onRejectPayment(payment) }
                )
            }
        }
    }

    if (showSettingsDialog) {
        PaymentSettingsDialog(
            space = space,
            isSaving = isSaving,
            onDismiss = { showSettingsDialog = false },
            onSave = { merchant, payload, dana, danaName, ovo, gopay, shopeepay ->
                onSavePaymentSettings(merchant, payload, dana, danaName, ovo, gopay, shopeepay) {
                    showSettingsDialog = false
                }
            }
        )
    }
}

@Composable
private fun PaymentHistoryCard(
    payment: CashPayment,
    isAdminMode: Boolean,
    isSaving: Boolean,
    onApprovePotongan: () -> Unit,
    onApproveMasuk: () -> Unit,
    onReject: () -> Unit
) {
    val (statusBg, statusFg) = when (payment.statusEnum) {
        PaymentStatus.MENUNGGU_VERIFIKASI -> DeductionAmberContainer to DeductionAmber
        PaymentStatus.DISETUJUI -> IncomeGreenContainer to IncomeGreen
        PaymentStatus.DITOLAK -> ExpenseRedContainer to ExpenseRed
    }

    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        shape = MaterialTheme.shapes.medium,
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(payment.namaKaryawan, style = MaterialTheme.typography.titleSmall)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                        NpkBadge(npk = payment.npkKaryawan)
                        Surface(
                            color = MaterialTheme.colorScheme.secondaryContainer,
                            shape = RoundedCornerShape(6.dp)
                        ) {
                            Text(
                                text = payment.methodEnum.label,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                    }
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        text = formatRupiah(payment.nominal),
                        style = MaterialTheme.typography.titleSmall.copy(
                            fontFamily = JetBrainsMonoFontFamily,
                            fontWeight = FontWeight.Bold
                        )
                    )
                    Surface(color = statusBg, shape = RoundedCornerShape(6.dp)) {
                        Text(
                            text = payment.statusEnum.label,
                            style = MaterialTheme.typography.labelSmall,
                            color = statusFg,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }
                }
            }

            val meta = listOfNotNull(
                payment.tanggalIso.takeIf { it.isNotBlank() },
                payment.referensi.takeIf { it.isNotBlank() }?.let { "Ref: $it" }
            ).joinToString(" • ")
            if (meta.isNotBlank()) {
                Text(
                    text = meta,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            if (isAdminMode && payment.statusEnum == PaymentStatus.MENUNGGU_VERIFIKASI) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        enabled = !isSaving,
                        onClick = onApprovePotongan,
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(42.dp)
                    ) {
                        Text("Setujui (Potongan)", style = MaterialTheme.typography.labelMedium)
                    }
                    OutlinedButton(
                        enabled = !isSaving,
                        onClick = onApproveMasuk,
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(42.dp)
                    ) {
                        Text("Setujui (Masuk)", style = MaterialTheme.typography.labelMedium)
                    }
                    TextButton(
                        enabled = !isSaving,
                        onClick = onReject,
                        modifier = Modifier.height(42.dp)
                    ) {
                        Text("Tolak", color = MaterialTheme.colorScheme.error)
                    }
                }
            }
        }
    }
}

@Composable
private fun PaymentSettingsDialog(
    space: KasSpace,
    isSaving: Boolean,
    onDismiss: () -> Unit,
    onSave: (
        merchantName: String,
        qrisPayload: String,
        dana: String,
        danaName: String,
        ovo: String,
        gopay: String,
        shopeepay: String
    ) -> Unit
) {
    var merchant by remember(space) { mutableStateOf(space.qrisMerchantName) }
    var payload by remember(space) { mutableStateOf(space.qrisPayload) }
    var dana by remember(space) { mutableStateOf(space.effectiveDanaNumber()) }
    var danaName by remember(space) { mutableStateOf(space.effectiveDanaName()) }
    var ovo by remember(space) { mutableStateOf(space.ewalletOvo) }
    var gopay by remember(space) { mutableStateOf(space.ewalletGopay) }
    var shopeepay by remember(space) { mutableStateOf(space.ewalletShopeePay) }

    AlertDialog(
        onDismissRequest = { if (!isSaving) onDismiss() },
        title = { Text("Pengaturan QRIS & E-Wallet", style = MaterialTheme.typography.titleLarge) },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = merchant,
                    onValueChange = { merchant = it.take(80) },
                    label = { Text("Nama Merchant QRIS") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = payload,
                    onValueChange = { payload = it.take(512) },
                    label = { Text("String / Kode QRIS Statis") },
                    maxLines = 3,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = dana,
                    onValueChange = { dana = it.take(50) },
                    label = { Text("Nomor DANA") },
                    placeholder = { Text("085166437431") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = danaName,
                    onValueChange = { danaName = it.take(80) },
                    label = { Text("Atas Nama DANA") },
                    placeholder = { Text("Rian Amin Arrozak") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = ovo,
                    onValueChange = { ovo = it.take(50) },
                    label = { Text("Nomor OVO") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = gopay,
                    onValueChange = { gopay = it.take(50) },
                    label = { Text("Nomor GoPay") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = shopeepay,
                    onValueChange = { shopeepay = it.take(50) },
                    label = { Text("Nomor / Akun ShopeePay") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                enabled = !isSaving,
                onClick = { onSave(merchant, payload, dana, danaName, ovo, gopay, shopeepay) }
            ) {
                Text("Simpan")
            }
        },
        dismissButton = {
            TextButton(enabled = !isSaving, onClick = onDismiss) {
                Text("Batal")
            }
        }
    )
}
