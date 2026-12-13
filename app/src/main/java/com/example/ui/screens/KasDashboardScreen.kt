package com.example.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AdminPanelSettings
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.FileDownload
import androidx.compose.material.icons.rounded.Group
import androidx.compose.material.icons.rounded.PhotoCamera
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.QrCode2
import androidx.compose.material.icons.rounded.Savings
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.model.CashTransaction
import com.example.model.TransactionProof
import com.example.model.TransactionType
import com.example.model.computeMonthlyCashFlowSeries
import com.example.model.formatMonthLabel
import com.example.model.formatRupiah
import com.example.ui.components.DeveloperContactCard
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.MonthSelectorBar
import com.example.ui.components.NpkBadge
import com.example.ui.components.ReadOnlyOnlineBanner
import com.example.ui.components.SearchInputBar
import com.example.ui.components.ShareAppBannerCard
import com.example.ui.theme.DeductionAmber
import com.example.ui.theme.DeductionAmberContainer
import com.example.ui.theme.ExpenseRed
import com.example.ui.theme.ExpenseRedContainer
import com.example.ui.theme.IncomeGreen
import com.example.ui.theme.IncomeGreenContainer
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.viewmodel.KasDashboardData

@Composable
fun KasDashboardScreen(
    data: KasDashboardData,
    currentUid: String,
    onPreviousMonth: () -> Unit,
    onNextMonth: () -> Unit,
    onSearchChange: (String) -> Unit,
    onFilterTypeChange: (TransactionType?) -> Unit,
    onAddTransactionClick: () -> Unit,
    onExportClick: () -> Unit,
    onEditTransaction: (CashTransaction) -> Unit,
    onDeleteTransaction: (CashTransaction) -> Unit,
    onDeleteProof: (TransactionProof) -> Unit,
    onShowMessage: (String) -> Unit = {},
    onOpenBayarTab: () -> Unit = {},
    onOpenBuktiTab: () -> Unit = {},
    onOpenTeamDialog: () -> Unit = {},
    onOpenShareApp: () -> Unit = {},
    onExitPreview: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    var inspectingProof by remember { mutableStateOf<TransactionProof?>(null) }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 96.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            HeroBalanceCard(data = data)
        }

        if (data.isAdminMode) {
            item {
                AdminCommandCenterCard(
                    data = data,
                    onOpenBuktiTab = onOpenBuktiTab,
                    onOpenBayarTab = onOpenBayarTab,
                    onOpenTeamDialog = onOpenTeamDialog
                )
            }
        }

        item {
            MonthSelectorBar(
                selectedMonth = data.selectedMonth,
                onPreviousMonth = onPreviousMonth,
                onNextMonth = onNextMonth
            )
        }

        item {
            KasCashFlowChartCard(data = data)
        }

        if (!data.isAdminMode) {
            item {
                ReadOnlyOnlineBanner(
                    isPreviewingAsUser = data.isPreviewingAsUser,
                    onExitPreview = onExitPreview
                )
            }
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (data.isAdminMode) {
                    Button(
                        onClick = onAddTransactionClick,
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("add_transaction_button")
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Catat Kas")
                    }
                }

                OutlinedButton(
                    onClick = onExportClick,
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("dashboard_export_button")
                ) {
                    Icon(Icons.Rounded.FileDownload, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Ekspor Excel/CSV")
                }
            }
        }

        item {
            SearchInputBar(
                query = data.searchQuery,
                onQueryChange = onSearchChange,
                placeholder = "Cari nama karyawan, No. NPK, atau catatan..."
            )
        }

        item {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                item {
                    FilterChip(
                        selected = data.selectedFilterType == null,
                        onClick = { onFilterTypeChange(null) },
                        label = { Text("Semua") }
                    )
                }
                items(TransactionType.entries) { type ->
                    FilterChip(
                        selected = data.selectedFilterType == type,
                        onClick = {
                            onFilterTypeChange(if (data.selectedFilterType == type) null else type)
                        },
                        label = { Text(type.label) }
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
                    text = "Riwayat Kas Line 82",
                    style = MaterialTheme.typography.titleMedium
                )
                Text(
                    text = "${data.filteredTransactions.size} catatan",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        if (data.filteredTransactions.isEmpty()) {
            item {
                EmptyStateCard(
                    icon = Icons.AutoMirrored.Rounded.ReceiptLong,
                    title = "Belum ada transaksi di periode ini",
                    description = if (data.isAdminMode) {
                        "Tekan tombol \"Catat Kas\" untuk mencatat potongan kas karyawan Line 82, kas masuk, atau pengeluaran."
                    } else {
                        "Belum ada transaksi yang dicatat Admin Line 82 untuk periode ini."
                    }
                )
            }
        } else {
            items(data.filteredTransactions, key = { it.id }) { tx ->
                val linkedProof = data.proofsByTransactionId[tx.id]
                TransactionCard(
                    tx = tx,
                    hasProof = linkedProof != null,
                    isAdminMode = data.isAdminMode,
                    onViewProof = { linkedProof?.let { inspectingProof = it } },
                    onEdit = { onEditTransaction(tx) },
                    onDelete = { onDeleteTransaction(tx) }
                )
            }
        }

        item {
            ShareAppBannerCard(onOpenShareApp = onOpenShareApp)
        }

        item {
            DeveloperContactCard(onActionMessage = onShowMessage)
        }
    }

    inspectingProof?.let { proof ->
        val canDelete = data.isAdminMode || proof.uploaderUid == currentUid
        ProofDetailDialog(
            proof = proof,
            canDelete = canDelete,
            onDelete = {
                onDeleteProof(proof)
                inspectingProof = null
            },
            onDismiss = { inspectingProof = null }
        )
    }
}

@Composable
private fun HeroBalanceCard(data: KasDashboardData) {
    val summary = data.summary
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(24.dp))
            .background(
                Brush.linearGradient(
                    colors = listOf(
                        Color(0xFF0F3D3E),
                        Color(0xFF155B5D),
                        Color(0xFF1C6B66)
                    )
                )
            )
            .padding(20.dp)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "SALDO KAS LINE 82",
                        style = MaterialTheme.typography.labelSmall,
                        color = Color(0xFFA7F3E9)
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = formatRupiah(summary.saldoKasKeseluruhan),
                        style = MaterialTheme.typography.displaySmall.copy(
                            fontFamily = JetBrainsMonoFontFamily,
                            fontWeight = FontWeight.Bold
                        ),
                        color = Color.White
                    )
                }
                Surface(
                    color = Color(0x33E2A93B),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Text(
                        text = "${summary.jumlahKaryawanAktif} Karyawan",
                        style = MaterialTheme.typography.labelMedium,
                        color = Color(0xFFFFDFAA),
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                HeroStatChip(
                    label = "Potongan Bln Ini",
                    amount = formatRupiah(summary.totalPotonganBulanIni),
                    modifier = Modifier.weight(1f)
                )
                HeroStatChip(
                    label = "Kas Masuk",
                    amount = formatRupiah(summary.totalKasMasukBulanIni),
                    modifier = Modifier.weight(1f)
                )
                HeroStatChip(
                    label = "Kas Keluar",
                    amount = formatRupiah(summary.totalKasKeluarBulanIni),
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

@Composable
private fun HeroStatChip(
    label: String,
    amount: String,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        color = Color(0x24FFFFFF),
        shape = RoundedCornerShape(14.dp)
    ) {
        Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)) {
            Text(
                text = label,
                style = MaterialTheme.typography.bodySmall,
                color = Color(0xFFD2EBE8),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = amount,
                style = MaterialTheme.typography.labelMedium.copy(
                    fontFamily = JetBrainsMonoFontFamily,
                    fontWeight = FontWeight.Bold
                ),
                color = Color.White,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun AdminCommandCenterCard(
    data: KasDashboardData,
    onOpenBuktiTab: () -> Unit,
    onOpenBayarTab: () -> Unit,
    onOpenTeamDialog: () -> Unit
) {
    val summary = data.summary
    val activeSpace = data.activeSpace

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("admin_command_center_card"),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surface
        ),
        shape = MaterialTheme.shapes.large,
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    Surface(
                        color = MaterialTheme.colorScheme.primaryContainer,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.size(40.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Rounded.AdminPanelSettings,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                    }
                    Spacer(modifier = Modifier.width(10.dp))
                    Column {
                        Text(
                            text = "Panel Kendali Lengkap Admin",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Ruang ${activeSpace?.namaLine.orEmpty()} • Kode ${activeSpace?.spaceCode.orEmpty()}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                if (data.pendingJoinRequests.isNotEmpty()) {
                    Surface(
                        color = DeductionAmberContainer,
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Text(
                            text = "${data.pendingJoinRequests.size} Antrean",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = DeductionAmber,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                AdminMetricTile(
                    label = "Total Kas Masuk",
                    value = formatRupiah(summary.totalKasMasukKeseluruhan),
                    modifier = Modifier.weight(1f)
                )
                AdminMetricTile(
                    label = "Terkumpul Bln Ini",
                    value = formatRupiah(summary.totalKasTerkumpulBulanIni),
                    modifier = Modifier.weight(1f)
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                AdminMetricTile(
                    label = "Karyawan Aktif",
                    value = "${summary.jumlahKaryawanAktif}/${data.employees.size}",
                    modifier = Modifier.weight(1f)
                )
                AdminMetricTile(
                    label = "QRIS / DANA",
                    value = "${data.payments.size} (${summary.pendingPaymentCount} tunggu)",
                    modifier = Modifier.weight(1f)
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                AdminMetricTile(
                    label = "Galeri Bukti Foto",
                    value = "${data.proofs.size} foto",
                    modifier = Modifier.weight(1f)
                )
                AdminMetricTile(
                    label = "Akun User Terdaftar",
                    value = "${data.userAccounts.size} akun",
                    modifier = Modifier.weight(1f)
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = onOpenBuktiTab,
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("admin_open_bukti_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.PhotoLibrary,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = "Galeri Bukti (${data.proofs.size})",
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                OutlinedButton(
                    onClick = onOpenBayarTab,
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("admin_open_bayar_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.QrCode2,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = "Bayar (${summary.pendingPaymentCount})",
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            OutlinedButton(
                onClick = onOpenTeamDialog,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("admin_open_team_button")
            ) {
                Icon(
                    imageVector = Icons.Rounded.Group,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text("Kelola Tim, Permintaan Gabung & Daftar Akun User (${data.userAccounts.size})")
            }

            if (data.userAccounts.isNotEmpty()) {
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Akun User Terdaftar",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold
                    )
                    if (data.userAccounts.size > 3) {
                        TextButton(onClick = onOpenTeamDialog) {
                            Text("Lihat Semua (${data.userAccounts.size})")
                        }
                    }
                }
                data.userAccounts.take(3).forEach { acc ->
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Text(
                                text = "${acc.nama} • NPK ${acc.npk} (@${acc.username})",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            val contactLine = listOfNotNull(
                                acc.email.takeIf { it.isNotBlank() }?.let { "Gmail: $it" },
                                acc.phone.takeIf { it.isNotBlank() }?.let { "HP: $it" }
                            ).joinToString(" • ")
                            if (contactLine.isNotBlank()) {
                                Text(
                                    text = contactLine,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }

            Text(
                text = "Catatan: Galeri Bukti menampilkan foto struk & bukti transfer yang diunggah anggota di dalam aplikasi.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun AdminMetricTile(
    label: String,
    value: String,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
        shape = RoundedCornerShape(12.dp)
    ) {
        Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)) {
            Text(
                text = label,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = value,
                style = MaterialTheme.typography.labelLarge.copy(
                    fontFamily = JetBrainsMonoFontFamily,
                    fontWeight = FontWeight.Bold
                ),
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun TransactionCard(
    tx: CashTransaction,
    hasProof: Boolean,
    isAdminMode: Boolean,
    onViewProof: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    val (badgeBg, badgeFg, icon) = when (tx.typeEnum) {
        TransactionType.POTONGAN_KAS -> Triple(DeductionAmberContainer, DeductionAmber, Icons.Rounded.Savings)
        TransactionType.KAS_MASUK -> Triple(IncomeGreenContainer, IncomeGreen, Icons.Rounded.ArrowDownward)
        TransactionType.KAS_KELUAR -> Triple(ExpenseRedContainer, ExpenseRed, Icons.Rounded.ArrowUpward)
    }

    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        shape = MaterialTheme.shapes.medium,
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(
                color = badgeBg,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.size(44.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = icon,
                        contentDescription = tx.typeEnum.label,
                        tint = badgeFg,
                        modifier = Modifier.size(22.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.width(12.dp))

            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = tx.namaKaryawan.ifBlank { "Kas Umum Line 82" },
                    style = MaterialTheme.typography.titleSmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    if (tx.npkKaryawan.isNotBlank()) {
                        NpkBadge(npk = tx.npkKaryawan)
                    }
                    Surface(
                        color = badgeBg,
                        shape = RoundedCornerShape(6.dp)
                    ) {
                        Text(
                            text = tx.typeEnum.shortLabel,
                            style = MaterialTheme.typography.labelSmall,
                            color = badgeFg,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                }

                val subtitleParts = listOfNotNull(
                    tx.tanggalIso.takeIf { it.isNotBlank() },
                    tx.keterangan.takeIf { it.isNotBlank() }
                ).joinToString(" • ")
                if (subtitleParts.isNotBlank()) {
                    Text(
                        text = subtitleParts,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                if (hasProof) {
                    AssistChip(
                        onClick = onViewProof,
                        label = { Text("Lihat Bukti Foto") },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Rounded.PhotoCamera,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    )
                }
            }

            Spacer(modifier = Modifier.width(8.dp))

            Column(horizontalAlignment = Alignment.End) {
                val signPrefix = if (tx.typeEnum == TransactionType.KAS_KELUAR) "-" else "+"
                Text(
                    text = "$signPrefix${formatRupiah(tx.nominal)}",
                    style = MaterialTheme.typography.titleSmall.copy(
                        fontFamily = JetBrainsMonoFontFamily,
                        fontWeight = FontWeight.Bold
                    ),
                    color = badgeFg
                )
                if (isAdminMode) {
                    Row {
                        IconButton(
                            onClick = onEdit,
                            modifier = Modifier.minimumInteractiveComponentSize()
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Edit,
                                contentDescription = "Edit transaksi",
                                modifier = Modifier.size(18.dp),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        IconButton(
                            onClick = onDelete,
                            modifier = Modifier.minimumInteractiveComponentSize()
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.DeleteOutline,
                                contentDescription = "Hapus transaksi",
                                modifier = Modifier.size(18.dp),
                                tint = MaterialTheme.colorScheme.error
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun KasCashFlowChartCard(data: KasDashboardData) {
    val series = remember(data.transactions, data.selectedMonth) {
        computeMonthlyCashFlowSeries(
            transactions = data.transactions,
            endMonth = data.selectedMonth,
            monthCount = 6
        )
    }
    val currentPoint = series.lastOrNull()
    val maxBarValue = remember(series) {
        series.maxOfOrNull { maxOf(it.kasMasukTotal, it.kasKeluar) }?.coerceAtLeast(1L) ?: 1L
    }
    val gridColor = MaterialTheme.colorScheme.outlineVariant

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("kas_cashflow_chart_card"),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        shape = MaterialTheme.shapes.large,
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Rounded.BarChart,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Column {
                        Text(
                            text = "Grafik Kas Masuk & Keluar",
                            style = MaterialTheme.typography.titleMedium
                        )
                        Text(
                            text = "Tren 6 bulan hingga ${formatMonthLabel(data.selectedMonth)}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            Row(
                horizontalArrangement = Arrangement.spacedBy(16.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(10.dp)
                            .clip(CircleShape)
                            .background(IncomeGreen)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "Kas Masuk (incl. Potongan)",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(10.dp)
                            .clip(CircleShape)
                            .background(ExpenseRed)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "Kas Keluar",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(144.dp)
                    .padding(top = 6.dp)
            ) {
                val dashEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 8f), 0f)
                val chartHeight = size.height
                val slotWidth = size.width / series.size.coerceAtLeast(1)

                listOf(0.08f, 0.54f, 0.99f).forEach { yFraction ->
                    val y = chartHeight * yFraction
                    drawLine(
                        color = gridColor.copy(alpha = 0.65f),
                        start = Offset(0f, y),
                        end = Offset(size.width, y),
                        strokeWidth = 1.dp.toPx(),
                        pathEffect = if (yFraction < 0.95f) dashEffect else null
                    )
                }

                val usableHeight = chartHeight * 0.88f
                val baselineY = chartHeight * 0.98f
                val barWidth = (slotWidth * 0.27f).coerceIn(10.dp.toPx(), 24.dp.toPx())
                val barGap = (slotWidth * 0.08f).coerceAtLeast(3.dp.toPx())
                val corner = CornerRadius(5.dp.toPx(), 5.dp.toPx())

                series.forEachIndexed { idx, point ->
                    val centerX = slotWidth * idx + slotWidth / 2f
                    val isSelected = idx == series.lastIndex

                    if (isSelected) {
                        drawRoundRect(
                            color = gridColor.copy(alpha = 0.18f),
                            topLeft = Offset(slotWidth * idx + 4.dp.toPx(), 0f),
                            size = Size(slotWidth - 8.dp.toPx(), baselineY),
                            cornerRadius = CornerRadius(8.dp.toPx(), 8.dp.toPx())
                        )
                    }

                    val inRatio = (point.kasMasukTotal.toFloat() / maxBarValue.toFloat()).coerceIn(0f, 1f)
                    val outRatio = (point.kasKeluar.toFloat() / maxBarValue.toFloat()).coerceIn(0f, 1f)

                    val inHeight = if (point.kasMasukTotal > 0L) (usableHeight * inRatio).coerceAtLeast(6.dp.toPx()) else 3.dp.toPx()
                    val outHeight = if (point.kasKeluar > 0L) (usableHeight * outRatio).coerceAtLeast(6.dp.toPx()) else 3.dp.toPx()

                    val inLeft = centerX - barGap / 2f - barWidth
                    val outLeft = centerX + barGap / 2f

                    drawRoundRect(
                        color = if (point.kasMasukTotal > 0L) IncomeGreen else IncomeGreen.copy(alpha = 0.25f),
                        topLeft = Offset(inLeft, baselineY - inHeight),
                        size = Size(barWidth, inHeight),
                        cornerRadius = corner
                    )
                    drawRoundRect(
                        color = if (point.kasKeluar > 0L) ExpenseRed else ExpenseRed.copy(alpha = 0.25f),
                        topLeft = Offset(outLeft, baselineY - outHeight),
                        size = Size(barWidth, outHeight),
                        cornerRadius = corner
                    )
                }
            }

            Row(modifier = Modifier.fillMaxWidth()) {
                series.forEachIndexed { idx, point ->
                    val isSelected = idx == series.lastIndex
                    Text(
                        text = point.shortLabel,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                        color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            if (currentPoint != null) {
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Masuk Bln Ini",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = formatRupiah(currentPoint.kasMasukTotal),
                            style = MaterialTheme.typography.labelLarge.copy(
                                fontFamily = JetBrainsMonoFontFamily,
                                fontWeight = FontWeight.Bold
                            ),
                            color = IncomeGreen
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Keluar Bln Ini",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = formatRupiah(currentPoint.kasKeluar),
                            style = MaterialTheme.typography.labelLarge.copy(
                                fontFamily = JetBrainsMonoFontFamily,
                                fontWeight = FontWeight.Bold
                            ),
                            color = ExpenseRed
                        )
                    }
                    Column(
                        modifier = Modifier.weight(1f),
                        horizontalAlignment = Alignment.End
                    ) {
                        Text(
                            text = "Selisih Bersih",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = formatRupiah(currentPoint.selisih),
                            style = MaterialTheme.typography.labelLarge.copy(
                                fontFamily = JetBrainsMonoFontFamily,
                                fontWeight = FontWeight.Bold
                            ),
                            color = if (currentPoint.selisih >= 0L) MaterialTheme.colorScheme.primary else ExpenseRed
                        )
                    }
                }
            }
        }
    }
}
