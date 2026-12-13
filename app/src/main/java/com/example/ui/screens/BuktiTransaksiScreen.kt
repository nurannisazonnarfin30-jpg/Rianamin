package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTransformGestures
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AddAPhoto
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.Receipt
import androidx.compose.material.icons.rounded.ZoomIn
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.FilterChip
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
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.model.CashTransaction
import com.example.model.Employee
import com.example.model.ProofCategory
import com.example.model.TransactionProof
import com.example.model.currentDateIso
import com.example.model.formatMonthLabel
import com.example.model.formatRupiah
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.MonthSelectorBar
import com.example.ui.components.NpkBadge
import com.example.ui.components.SearchInputBar
import com.example.ui.theme.DeductionAmber
import com.example.ui.theme.DeductionAmberContainer
import com.example.ui.theme.ExpenseRed
import com.example.ui.theme.ExpenseRedContainer
import com.example.ui.theme.IncomeGreen
import com.example.ui.theme.IncomeGreenContainer
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.util.PhotoProofEncoder
import com.example.viewmodel.KasDashboardData
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun BuktiTransaksiScreen(
    data: KasDashboardData,
    currentUid: String,
    isSaving: Boolean,
    onPreviousMonth: () -> Unit,
    onNextMonth: () -> Unit,
    onSearchChange: (String) -> Unit,
    onCategoryFilterChange: (ProofCategory?) -> Unit,
    onShowMessage: (String) -> Unit,
    onUploadProof: (
        karyawan: Employee?,
        manualNama: String,
        manualNpk: String,
        kategori: ProofCategory,
        nominal: Long,
        tanggalIso: String,
        catatan: String,
        linkedTransactionId: String,
        photoBase64: String,
        onDone: () -> Unit
    ) -> Unit,
    onDeleteProof: (TransactionProof) -> Unit,
    modifier: Modifier = Modifier
) {
    var showAddDialog by remember { mutableStateOf(false) }
    var inspectingProof by remember { mutableStateOf<TransactionProof?>(null) }

    val monthProofs = remember(data.proofs, data.selectedMonth) {
        data.proofs.filter { it.bulanTahun == data.selectedMonth }
    }
    val monthTotalNominal = remember(monthProofs) {
        monthProofs.sumOf { it.nominal }
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 96.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            BuktiSummaryCard(
                bulanTahun = data.selectedMonth,
                monthCount = monthProofs.size,
                totalAllCount = data.proofs.size,
                monthNominal = monthTotalNominal,
                isAdminMode = data.isAdminMode,
                onAddClick = { showAddDialog = true }
            )
        }

        item {
            MonthSelectorBar(
                selectedMonth = data.selectedMonth,
                onPreviousMonth = onPreviousMonth,
                onNextMonth = onNextMonth
            )
        }

        item {
            SearchInputBar(
                query = data.searchQuery,
                onQueryChange = onSearchChange,
                placeholder = "Cari nama karyawan, NPK, pengunggah, atau catatan..."
            )
        }

        item {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                item {
                    FilterChip(
                        selected = data.selectedProofCategory == null,
                        onClick = { onCategoryFilterChange(null) },
                        label = { Text("Semua") }
                    )
                }
                items(ProofCategory.entries) { category ->
                    FilterChip(
                        selected = data.selectedProofCategory == category,
                        onClick = {
                            onCategoryFilterChange(
                                if (data.selectedProofCategory == category) null else category
                            )
                        },
                        label = { Text(category.label) }
                    )
                }
            }
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Galeri Bukti Transaksi",
                    style = MaterialTheme.typography.titleMedium
                )
                Text(
                    text = "${data.filteredProofs.size} foto",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        if (data.filteredProofs.isEmpty()) {
            item {
                EmptyStateCard(
                    icon = Icons.Rounded.Receipt,
                    title = "Belum ada bukti foto di bulan ini",
                    description = if (data.isAdminMode) {
                        "Unggah foto struk transaksi kas, nota pengeluaran, atau bukti transfer DANA / QRIS dengan tombol di atas."
                    } else {
                        "Anda bisa mengunggah foto bukti transfer DANA atau QRIS Anda, dan melihat semua bukti transaksi Line 82 secara online."
                    }
                )
            }
        } else {
            items(data.filteredProofs, key = { it.id }) { proof ->
                val canDelete = data.isAdminMode || proof.uploaderUid == currentUid
                ProofCard(
                    proof = proof,
                    canDelete = canDelete,
                    onClick = { inspectingProof = proof },
                    onDelete = { onDeleteProof(proof) }
                )
            }
        }
    }

    if (showAddDialog) {
        AddProofDialog(
            data = data,
            isSaving = isSaving,
            onShowMessage = onShowMessage,
            onDismiss = { showAddDialog = false },
            onSubmit = { karyawan, manualNama, manualNpk, kategori, nominal, tanggalIso, catatan, linkedTxId, base64 ->
                onUploadProof(
                    karyawan,
                    manualNama,
                    manualNpk,
                    kategori,
                    nominal,
                    tanggalIso,
                    catatan,
                    linkedTxId,
                    base64
                ) {
                    showAddDialog = false
                }
            }
        )
    }

    inspectingProof?.let { target ->
        val canDelete = data.isAdminMode || target.uploaderUid == currentUid
        ProofDetailDialog(
            proof = target,
            canDelete = canDelete,
            onDelete = {
                onDeleteProof(target)
                inspectingProof = null
            },
            onDismiss = { inspectingProof = null }
        )
    }
}

@Composable
private fun BuktiSummaryCard(
    bulanTahun: String,
    monthCount: Int,
    totalAllCount: Int,
    monthNominal: Long,
    isAdminMode: Boolean,
    onAddClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(22.dp))
            .background(
                Brush.linearGradient(
                    colors = listOf(Color(0xFF0F3D3E), Color(0xFF196764))
                )
            )
            .padding(18.dp)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "BUKTI TRANSAKSI FOTO • ${formatMonthLabel(bulanTahun).uppercase()}",
                        style = MaterialTheme.typography.labelSmall,
                        color = Color(0xFFA7F3E9)
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "$monthCount Foto Bukti",
                        style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                        color = Color.White
                    )
                    Text(
                        text = "Nominal tercatat: ${formatRupiah(monthNominal)} • Total arsip: $totalAllCount foto",
                        style = MaterialTheme.typography.bodySmall,
                        color = Color(0xFFD2EBE8)
                    )
                }
            }

            Button(
                onClick = onAddClick,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("add_proof_button")
            ) {
                Icon(Icons.Rounded.AddAPhoto, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = if (isAdminMode) "Tambah Foto Bukti / Nota" else "Unggah Bukti Bayar (Foto)"
                )
            }
        }
    }
}

@Composable
private fun ProofCard(
    proof: TransactionProof,
    canDelete: Boolean,
    onClick: () -> Unit,
    onDelete: () -> Unit
) {
    val thumbBitmap = remember(proof.id, proof.photoBase64) {
        PhotoProofEncoder.decodeBase64ToImageBitmap(proof.photoBase64)
    }
    val (catBg, catFg) = categoryColors(proof.categoryEnum)

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .testTag("proof_card_${proof.id}"),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        shape = MaterialTheme.shapes.medium,
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(84.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant),
                contentAlignment = Alignment.Center
            ) {
                if (thumbBitmap != null) {
                    Image(
                        bitmap = thumbBitmap,
                        contentDescription = "Foto bukti ${proof.categoryEnum.label}",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                    Surface(
                        color = Color(0x99000000),
                        shape = RoundedCornerShape(6.dp),
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .padding(4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.ZoomIn,
                            contentDescription = "Perbesar foto",
                            tint = Color.White,
                            modifier = Modifier
                                .padding(3.dp)
                                .size(14.dp)
                        )
                    }
                } else {
                    Icon(
                        imageVector = Icons.Rounded.Receipt,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Spacer(modifier = Modifier.width(12.dp))

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(color = catBg, shape = RoundedCornerShape(6.dp)) {
                        Text(
                            text = proof.categoryEnum.label,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = catFg,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                    if (proof.npkKaryawan.isNotBlank()) {
                        NpkBadge(npk = proof.npkKaryawan)
                    }
                }

                Text(
                    text = proof.namaKaryawan.ifBlank { "Kas Umum Line 82" },
                    style = MaterialTheme.typography.titleSmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )

                if (proof.nominal > 0L) {
                    Text(
                        text = formatRupiah(proof.nominal),
                        style = MaterialTheme.typography.titleSmall.copy(
                            fontFamily = JetBrainsMonoFontFamily,
                            fontWeight = FontWeight.Bold
                        ),
                        color = MaterialTheme.colorScheme.primary
                    )
                }

                val meta = listOfNotNull(
                    proof.tanggalIso.takeIf { it.isNotBlank() },
                    proof.uploaderName.takeIf { it.isNotBlank() }?.let { "Oleh: $it" }
                ).joinToString(" • ")
                if (meta.isNotBlank()) {
                    Text(
                        text = meta,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                if (proof.catatan.isNotBlank()) {
                    Text(
                        text = proof.catatan,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            if (canDelete) {
                IconButton(
                    onClick = onDelete,
                    modifier = Modifier.minimumInteractiveComponentSize()
                ) {
                    Icon(
                        imageVector = Icons.Rounded.DeleteOutline,
                        contentDescription = "Hapus bukti foto",
                        tint = MaterialTheme.colorScheme.error
                    )
                }
            }
        }
    }
}

@Composable
fun ProofDetailDialog(
    proof: TransactionProof,
    canDelete: Boolean,
    onDelete: () -> Unit,
    onDismiss: () -> Unit
) {
    val bitmap = remember(proof.id, proof.photoBase64) {
        PhotoProofEncoder.decodeBase64ToImageBitmap(proof.photoBase64)
    }
    var scale by remember { mutableFloatStateOf(1f) }
    var offset by remember { mutableStateOf(Offset.Zero) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = proof.categoryEnum.label,
                style = MaterialTheme.typography.titleLarge
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 220.dp, max = 340.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(Color.Black)
                        .pointerInput(Unit) {
                            detectTransformGestures { _, pan, zoom, _ ->
                                val nextScale = (scale * zoom).coerceIn(1f, 4f)
                                scale = nextScale
                                offset = if (nextScale > 1f) offset + pan else Offset.Zero
                            }
                        },
                    contentAlignment = Alignment.Center
                ) {
                    if (bitmap != null) {
                        Image(
                            bitmap = bitmap,
                            contentDescription = "Foto bukti transaksi ${proof.namaKaryawan}",
                            contentScale = ContentScale.Fit,
                            modifier = Modifier
                                .fillMaxSize()
                                .graphicsLayer(
                                    scaleX = scale,
                                    scaleY = scale,
                                    translationX = offset.x,
                                    translationY = offset.y
                                )
                        )
                    } else {
                        Text("Gambar tidak dapat dimuat", color = Color.White)
                    }
                }
                Text(
                    text = "Cubit foto untuk memperbesar (zoom).",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Surface(
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        if (proof.namaKaryawan.isNotBlank()) {
                            Text(
                                text = "${proof.namaKaryawan}${if (proof.npkKaryawan.isNotBlank()) " • NPK ${proof.npkKaryawan}" else ""}",
                                style = MaterialTheme.typography.titleSmall
                            )
                        }
                        if (proof.nominal > 0L) {
                            Text(
                                text = "Nominal: ${formatRupiah(proof.nominal)}",
                                style = MaterialTheme.typography.bodyMedium.copy(
                                    fontFamily = JetBrainsMonoFontFamily,
                                    fontWeight = FontWeight.Bold
                                ),
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                        Text(
                            text = "Tanggal: ${proof.tanggalIso} • Diunggah: ${proof.uploaderName.ifBlank { "-" }}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        if (proof.catatan.isNotBlank()) {
                            Text(
                                text = "Catatan: ${proof.catatan}",
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Tutup")
            }
        },
        dismissButton = if (canDelete) {
            {
                TextButton(onClick = onDelete) {
                    Text("Hapus Foto", color = MaterialTheme.colorScheme.error)
                }
            }
        } else null
    )
}

@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)
@Composable
private fun AddProofDialog(
    data: KasDashboardData,
    isSaving: Boolean,
    onShowMessage: (String) -> Unit,
    onDismiss: () -> Unit,
    onSubmit: (
        karyawan: Employee?,
        manualNama: String,
        manualNpk: String,
        kategori: ProofCategory,
        nominal: Long,
        tanggalIso: String,
        catatan: String,
        linkedTransactionId: String,
        photoBase64: String
    ) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    val allowedCategories = remember(data.isAdminMode) {
        if (data.isAdminMode) ProofCategory.entries.toList()
        else ProofCategory.entries.filter { !it.adminOnly }
    }
    var selectedCategory by remember(allowedCategories) {
        mutableStateOf(allowedCategories.first())
    }
    var selectedEmployee by remember(data.employees) {
        mutableStateOf(data.employees.firstOrNull { it.aktif } ?: data.employees.firstOrNull())
    }
    var employeeExpanded by remember { mutableStateOf(false) }
    var manualNama by remember { mutableStateOf(data.activeUserAccount?.nama.orEmpty()) }
    var manualNpk by remember { mutableStateOf(data.activeUserAccount?.npk.orEmpty()) }
    var nominalText by remember { mutableStateOf("50000") }
    var tanggalIso by remember { mutableStateOf(currentDateIso()) }
    var catatan by remember { mutableStateOf("") }

    var linkedTx by remember { mutableStateOf<CashTransaction?>(null) }
    var txExpanded by remember { mutableStateOf(false) }

    var photoBase64 by remember { mutableStateOf("") }
    var photoInfo by remember { mutableStateOf<String?>(null) }
    var isEncodingPhoto by remember { mutableStateOf(false) }
    var pendingCameraUri by remember { mutableStateOf<Uri?>(null) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    val previewBitmap = remember(photoBase64) {
        PhotoProofEncoder.decodeBase64ToImageBitmap(photoBase64)
    }

    fun processSelectedUri(uri: Uri) {
        isEncodingPhoto = true
        errorMessage = null
        scope.launch {
            val encoded = withContext(Dispatchers.IO) {
                PhotoProofEncoder.encodeUriToBase64Jpeg(context, uri)
            }
            isEncodingPhoto = false
            encoded.fold(
                onSuccess = { res ->
                    photoBase64 = res.base64
                    photoInfo = "Siap diunggah (${res.byteSize / 1024} KB • ${res.width}x${res.height})"
                },
                onFailure = { e ->
                    errorMessage = e.localizedMessage ?: "Gagal memproses foto"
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
            processSelectedUri(uri)
        }
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            val uri = PhotoProofEncoder.createTempCameraUri(context)
            pendingCameraUri = uri
            cameraLauncher.launch(uri)
        } else {
            onShowMessage("Izin kamera ditolak. Anda masih bisa memilih foto dari galeri.")
        }
    }

    val galleryLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            processSelectedUri(uri)
        }
    }

    AlertDialog(
        onDismissRequest = { if (!isSaving && !isEncodingPhoto) onDismiss() },
        title = {
            Text(
                text = if (data.isAdminMode) "Tambah Bukti Foto Transaksi" else "Unggah Bukti Pembayaran",
                style = MaterialTheme.typography.titleLarge
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 500.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text("Pilih Foto Bukti *", style = MaterialTheme.typography.labelLarge)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        enabled = !isEncodingPhoto && !isSaving,
                        onClick = {
                            val hasCamera = ContextCompat.checkSelfPermission(
                                context,
                                Manifest.permission.CAMERA
                            ) == PackageManager.PERMISSION_GRANTED
                            if (hasCamera) {
                                val uri = PhotoProofEncoder.createTempCameraUri(context)
                                pendingCameraUri = uri
                                cameraLauncher.launch(uri)
                            } else {
                                permissionLauncher.launch(Manifest.permission.CAMERA)
                            }
                        },
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("proof_camera_button")
                    ) {
                        Icon(Icons.Rounded.CameraAlt, contentDescription = null, modifier = Modifier.size(18.dp))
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
                            .height(48.dp)
                            .testTag("proof_gallery_button")
                    ) {
                        Icon(Icons.Rounded.PhotoLibrary, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Galeri")
                    }
                }

                if (isEncodingPhoto) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Mengompresi foto bukti...", style = MaterialTheme.typography.bodySmall)
                    }
                } else if (previewBitmap != null) {
                    Image(
                        bitmap = previewBitmap,
                        contentDescription = "Pratinjau foto bukti",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(150.dp)
                            .clip(RoundedCornerShape(12.dp))
                    )
                    if (photoInfo != null) {
                        Text(
                            text = photoInfo.orEmpty(),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }

                Text("Kategori Bukti", style = MaterialTheme.typography.labelLarge)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    allowedCategories.forEach { cat ->
                        FilterChip(
                            selected = selectedCategory == cat,
                            onClick = { selectedCategory = cat },
                            label = { Text(cat.label) }
                        )
                    }
                }

                if (data.employees.isNotEmpty()) {
                    ExposedDropdownMenuBox(
                        expanded = employeeExpanded,
                        onExpandedChange = { employeeExpanded = !employeeExpanded }
                    ) {
                        OutlinedTextField(
                            value = selectedEmployee?.let { "${it.nama} • NPK ${it.npk}" } ?: "Kas Umum / Isi Manual",
                            onValueChange = {},
                            readOnly = true,
                            label = { Text("Karyawan Terkait") },
                            modifier = Modifier
                                .menuAnchor(MenuAnchorType.PrimaryNotEditable)
                                .fillMaxWidth()
                        )
                        ExposedDropdownMenu(
                            expanded = employeeExpanded,
                            onDismissRequest = { employeeExpanded = false }
                        ) {
                            DropdownMenuItem(
                                text = { Text("Kas Umum / Isi Manual") },
                                onClick = {
                                    selectedEmployee = null
                                    employeeExpanded = false
                                }
                            )
                            data.employees.forEach { emp ->
                                DropdownMenuItem(
                                    text = { Text("${emp.nama} (NPK ${emp.npk})") },
                                    onClick = {
                                        selectedEmployee = emp
                                        employeeExpanded = false
                                    }
                                )
                            }
                        }
                    }
                }

                if (selectedEmployee == null) {
                    OutlinedTextField(
                        value = manualNama,
                        onValueChange = { manualNama = it.take(80) },
                        label = { Text("Nama / Pihak Terkait") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = manualNpk,
                        onValueChange = { manualNpk = it.take(30) },
                        label = { Text("No. NPK (opsional)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                if (data.isAdminMode && data.filteredTransactions.isNotEmpty()) {
                    ExposedDropdownMenuBox(
                        expanded = txExpanded,
                        onExpandedChange = { txExpanded = !txExpanded }
                    ) {
                        OutlinedTextField(
                            value = linkedTx?.let {
                                "${it.namaKaryawan.ifBlank { it.typeEnum.label }} • ${formatRupiah(it.nominal)}"
                            } ?: "Tidak ditautkan ke transaksi",
                            onValueChange = {},
                            readOnly = true,
                            label = { Text("Tautkan Transaksi Kas (Opsional)") },
                            modifier = Modifier
                                .menuAnchor(MenuAnchorType.PrimaryNotEditable)
                                .fillMaxWidth()
                        )
                        ExposedDropdownMenu(
                            expanded = txExpanded,
                            onDismissRequest = { txExpanded = false }
                        ) {
                            DropdownMenuItem(
                                text = { Text("Tidak ditautkan") },
                                onClick = {
                                    linkedTx = null
                                    txExpanded = false
                                }
                            )
                            data.filteredTransactions.take(15).forEach { tx ->
                                DropdownMenuItem(
                                    text = {
                                        Text("${tx.tanggalIso} • ${tx.namaKaryawan.ifBlank { tx.typeEnum.label }} • ${formatRupiah(tx.nominal)}")
                                    },
                                    onClick = {
                                        linkedTx = tx
                                        nominalText = tx.nominal.toString()
                                        tanggalIso = tx.tanggalIso
                                        txExpanded = false
                                    }
                                )
                            }
                        }
                    }
                }

                OutlinedTextField(
                    value = nominalText,
                    onValueChange = {
                        nominalText = it.filter { ch -> ch.isDigit() }.take(10)
                        errorMessage = null
                    },
                    label = { Text("Nominal (Rp)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    supportingText = { Text(formatRupiah(nominalText.toLongOrNull() ?: 0L)) },
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedTextField(
                    value = tanggalIso,
                    onValueChange = {
                        tanggalIso = it.take(10)
                        errorMessage = null
                    },
                    label = { Text("Tanggal (YYYY-MM-DD) *") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedTextField(
                    value = catatan,
                    onValueChange = { catatan = it.take(200) },
                    label = { Text("Catatan / Keterangan") },
                    maxLines = 2,
                    modifier = Modifier.fillMaxWidth()
                )

                if (errorMessage != null) {
                    Text(
                        text = errorMessage.orEmpty(),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }
            }
        },
        confirmButton = {
            Button(
                enabled = !isSaving && !isEncodingPhoto,
                modifier = Modifier.testTag("submit_proof_button"),
                onClick = {
                    val nominal = nominalText.toLongOrNull() ?: 0L
                    when {
                        photoBase64.isBlank() -> errorMessage = "Ambil foto atau pilih dari galeri terlebih dahulu."
                        !Regex("^[0-9]{4}-[0-9]{2}-[0-9]{2}$").matches(tanggalIso.trim()) ->
                            errorMessage = "Format tanggal harus YYYY-MM-DD."
                        else -> onSubmit(
                            selectedEmployee,
                            manualNama.trim(),
                            manualNpk.trim(),
                            selectedCategory,
                            nominal,
                            tanggalIso.trim(),
                            catatan.trim(),
                            linkedTx?.id.orEmpty(),
                            photoBase64
                        )
                    }
                }
            ) {
                if (isSaving) {
                    CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                } else {
                    Text("Simpan Bukti")
                }
            }
        },
        dismissButton = {
            TextButton(enabled = !isSaving && !isEncodingPhoto, onClick = onDismiss) {
                Text("Batal")
            }
        }
    )
}

private fun categoryColors(category: ProofCategory): Pair<Color, Color> = when (category) {
    ProofCategory.TRANSAKSI_KAS -> DeductionAmberContainer to DeductionAmber
    ProofCategory.PEMBAYARAN_DANA -> IncomeGreenContainer to IncomeGreen
    ProofCategory.PEMBAYARAN_QRIS -> IncomeGreenContainer to IncomeGreen
    ProofCategory.NOTA_PENGELUARAN -> ExpenseRedContainer to ExpenseRed
}
