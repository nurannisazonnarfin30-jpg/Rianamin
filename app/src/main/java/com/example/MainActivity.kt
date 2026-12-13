package com.example

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Badge
import androidx.compose.material.icons.rounded.Calculate
import androidx.compose.material.icons.rounded.FileDownload
import androidx.compose.material.icons.rounded.Group
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.PhotoCamera
import androidx.compose.material.icons.rounded.QrCode2
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.data.KasRepository
import com.example.export.ExportFormat
import com.example.export.KasExporter
import com.example.model.CashTransaction
import com.example.model.Employee
import com.example.model.PendingAuthAction
import com.example.ui.auth.AuthScreen
import com.example.ui.auth.signOut
import com.example.ui.components.ChutexLogoBadge
import com.example.ui.components.ConfirmDeleteDialog
import com.example.ui.components.EmployeeFormDialog
import com.example.ui.components.ExportDialog
import com.example.ui.components.ShareAppDialog
import com.example.ui.components.TeamAccessDialog
import com.example.ui.components.TransactionFormDialog
import androidx.compose.ui.text.font.FontWeight
import com.example.ui.screens.BuktiTransaksiScreen
import com.example.ui.screens.KaryawanScreen
import com.example.ui.screens.KasDashboardScreen
import com.example.ui.screens.PembayaranScreen
import com.example.ui.screens.RekapBulananScreen
import com.example.ui.screens.SpaceSetupScreen
import com.example.ui.theme.KasLine82Theme
import com.example.viewmodel.KasDashboardData
import com.example.viewmodel.KasViewModel
import com.example.viewmodel.UiState
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore

private enum class AppTab(val labelRes: Int, val icon: ImageVector) {
    KAS(R.string.nav_kas, Icons.Rounded.AccountBalanceWallet),
    REKAP(R.string.nav_rekap, Icons.Rounded.Calculate),
    BUKTI(R.string.nav_bukti, Icons.Rounded.PhotoCamera),
    BAYAR(R.string.nav_bayar, Icons.Rounded.QrCode2),
    KARYAWAN(R.string.nav_karyawan, Icons.Rounded.Badge)
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            KasLine82Theme {
                AppContent()
            }
        }
    }
}

@Composable
fun AppContent() {
    var currentUser by remember { mutableStateOf(Firebase.auth.currentUser) }
    var pendingAuthAction by remember { mutableStateOf<PendingAuthAction?>(null) }

    DisposableEffect(Unit) {
        val listener = FirebaseAuth.AuthStateListener { auth ->
            currentUser = auth.currentUser
            if (auth.currentUser == null) {
                pendingAuthAction = null
            }
        }
        Firebase.auth.addAuthStateListener(listener)
        onDispose { Firebase.auth.removeAuthStateListener(listener) }
    }

    if (currentUser == null) {
        AuthScreen(
            onAuthSuccess = { pending ->
                pendingAuthAction = pending
                currentUser = Firebase.auth.currentUser
            }
        )
    } else {
        val uid = currentUser!!.uid
        val displayEmail = currentUser?.email ?: currentUser?.displayName ?: "Line 82"
        key(uid) {
            MainFeatureScreen(
                currentUserId = uid,
                userSubtitle = displayEmail,
                pendingAuthAction = pendingAuthAction,
                onConsumePendingAuth = { pendingAuthAction = null }
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MainFeatureScreen(
    currentUserId: String,
    userSubtitle: String,
    pendingAuthAction: PendingAuthAction? = null,
    onConsumePendingAuth: () -> Unit = {}
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    val viewModel: KasViewModel = viewModel(
        key = currentUserId,
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY]) {
                    "APPLICATION_KEY missing from CreationExtras"
                }
                val databaseId = app.getString(R.string.firestore_database_id)
                val db = FirebaseFirestore.getInstance(databaseId)
                KasViewModel(KasRepository(db), currentUserId)
            }
        }
    )

    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val isSaving by viewModel.isSaving.collectAsStateWithLifecycle()
    val feedbackMessage by viewModel.feedbackMessage.collectAsStateWithLifecycle()

    val snackbarHostState = remember { SnackbarHostState() }
    LaunchedEffect(feedbackMessage) {
        val msg = feedbackMessage
        if (!msg.isNullOrBlank()) {
            snackbarHostState.showSnackbar(msg)
            viewModel.clearFeedback()
        }
    }

    var activeTab by remember { mutableStateOf(AppTab.KAS) }
    var showEmployeeDialog by remember { mutableStateOf(false) }
    var editingEmployee by remember { mutableStateOf<Employee?>(null) }
    var deletingEmployee by remember { mutableStateOf<Employee?>(null) }

    var showTransactionDialog by remember { mutableStateOf(false) }
    var editingTransaction by remember { mutableStateOf<CashTransaction?>(null) }
    var preselectedEmployeeForTx by remember { mutableStateOf<Employee?>(null) }
    var deletingTransaction by remember { mutableStateOf<CashTransaction?>(null) }

    var showExportDialog by remember { mutableStateOf(false) }
    var showTeamDialog by remember { mutableStateOf(false) }
    var showShareAppDialog by remember { mutableStateOf(false) }
    var pendingExportBytes by remember { mutableStateOf<ByteArray?>(null) }

    val createDocumentLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("*/*")
    ) { uri ->
        val bytes = pendingExportBytes
        pendingExportBytes = null
        if (uri != null && bytes != null) {
            runCatching {
                context.contentResolver.openOutputStream(uri)?.use { it.write(bytes) }
            }.onSuccess {
                viewModel.showMessage("Berkas rekap berhasil disimpan.")
            }.onFailure {
                viewModel.showMessage("Gagal menyimpan berkas: ${it.localizedMessage}")
            }
        }
    }

    fun triggerDownload(
        data: KasDashboardData,
        format: ExportFormat,
        includeAllMonths: Boolean
    ) {
        val fileName = KasExporter.defaultFileName(data.selectedMonth, format, includeAllMonths)
        val bytes = when (format) {
            ExportFormat.XLSX -> KasExporter.buildXlsxBytes(
                bulanTahun = data.selectedMonth,
                recaps = data.monthlyRecaps,
                transactions = data.transactions,
                includeAllMonths = includeAllMonths
            )
            ExportFormat.CSV -> KasExporter.buildCsvBytes(
                bulanTahun = data.selectedMonth,
                recaps = data.monthlyRecaps,
                transactions = data.transactions,
                includeAllMonths = includeAllMonths
            )
        }

        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.Q) {
            KasExporter.saveToDownloads(context, fileName, format.mimeType, bytes).fold(
                onSuccess = {
                    viewModel.showMessage("Berhasil diunduh ke Downloads/KasLine82/$fileName")
                },
                onFailure = {
                    pendingExportBytes = bytes
                    createDocumentLauncher.launch(fileName)
                }
            )
        } else {
            pendingExportBytes = bytes
            createDocumentLauncher.launch(fileName)
        }
    }

    fun triggerShare(
        data: KasDashboardData,
        format: ExportFormat,
        includeAllMonths: Boolean
    ) {
        val fileName = KasExporter.defaultFileName(data.selectedMonth, format, includeAllMonths)
        val bytes = when (format) {
            ExportFormat.XLSX -> KasExporter.buildXlsxBytes(
                bulanTahun = data.selectedMonth,
                recaps = data.monthlyRecaps,
                transactions = data.transactions,
                includeAllMonths = includeAllMonths
            )
            ExportFormat.CSV -> KasExporter.buildCsvBytes(
                bulanTahun = data.selectedMonth,
                recaps = data.monthlyRecaps,
                transactions = data.transactions,
                includeAllMonths = includeAllMonths
            )
        }
        runCatching {
            val intent = KasExporter.createShareIntent(context, fileName, format.mimeType, bytes)
            context.startActivity(Intent.createChooser(intent, "Bagikan Rekap Kas Line 82"))
        }.onFailure {
            viewModel.showMessage("Gagal membagikan berkas: ${it.localizedMessage}")
        }
    }

    val successData = (uiState as? UiState.Success)?.data
    val activeSpace = successData?.activeSpace

    LaunchedEffect(pendingAuthAction, successData) {
        val pending = pendingAuthAction
        val data = successData
        if (pending != null && data != null) {
            viewModel.applyPendingAuth(pending, data)
            onConsumePendingAuth()
        }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useNavigationRail = maxWidth >= 700.dp

        Scaffold(
            contentWindowInsets = WindowInsets.safeDrawing,
            snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
            topBar = {
                TopAppBar(
                    navigationIcon = {
                        Box(
                            modifier = Modifier.padding(start = 12.dp, end = 6.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            ChutexLogoBadge(
                                badgeSize = 42.dp,
                                showWordmark = true,
                                modifier = Modifier.testTag("topbar_chutex_logo")
                            )
                        }
                    },
                    title = {
                        Column {
                            Text(
                                text = stringResource(R.string.company_name),
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            val subtitleText = when {
                                successData != null && activeSpace != null -> {
                                    val roleTag = when {
                                        successData.activeUserAccount != null ->
                                            "@${successData.activeUserAccount.username} • User"
                                        successData.isPreviewingAsUser -> "Pratinjau User"
                                        successData.isAdminMode -> "Admin"
                                        else -> "Cek Online"
                                    }
                                    "Kas ${activeSpace.namaLine} • $roleTag • ${activeSpace.spaceCode}"
                                }
                                else -> "Kas Line 82 • $userSubtitle"
                            }
                            Text(
                                text = subtitleText,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    },
                    actions = {
                        if (successData != null && activeSpace != null) {
                            if (successData.requiresAdminUnlock) {
                                IconButton(
                                    onClick = { showTeamDialog = true },
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .testTag("unlock_admin_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Lock,
                                        contentDescription = "Buka Akses"
                                    )
                                }
                            }
                            val pendingRequests = successData.pendingJoinRequests.size
                            IconButton(
                                onClick = { showTeamDialog = true },
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("team_access_button")
                            ) {
                                BadgedBox(
                                    badge = {
                                        if (pendingRequests > 0 && successData.isAdminUnlocked) {
                                            Badge { Text("$pendingRequests") }
                                        }
                                    }
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Group,
                                        contentDescription = "Info Ruang & Tim"
                                    )
                                }
                            }
                            IconButton(
                                onClick = { showExportDialog = true },
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("topbar_export_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.FileDownload,
                                    contentDescription = "Ekspor Excel atau CSV"
                                )
                            }
                        }
                        IconButton(
                            onClick = { showShareAppDialog = true },
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("topbar_share_app_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Share,
                                contentDescription = "Unduh atau bagikan aplikasi"
                            )
                        }
                        IconButton(
                            onClick = { signOut(credentialManager, scope) },
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("sign_out_button")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.Logout,
                                contentDescription = "Keluar akun"
                            )
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.background
                    )
                )
            },
            bottomBar = {
                if (!useNavigationRail && activeSpace != null) {
                    val pendingPay = successData.summary.pendingPaymentCount
                    val isAdmin = successData.isAdminMode
                    NavigationBar {
                        AppTab.entries.forEach { tab ->
                            NavigationBarItem(
                                selected = activeTab == tab,
                                onClick = { activeTab = tab },
                                icon = {
                                    BadgedBox(
                                        badge = {
                                            if (tab == AppTab.BAYAR && isAdmin && pendingPay > 0) {
                                                Badge { Text("$pendingPay") }
                                            }
                                        }
                                    ) {
                                        Icon(
                                            imageVector = tab.icon,
                                            contentDescription = stringResource(tab.labelRes)
                                        )
                                    }
                                },
                                label = { Text(stringResource(tab.labelRes)) },
                                modifier = Modifier.testTag("nav_${tab.name.lowercase()}")
                            )
                        }
                    }
                }
            },
            floatingActionButton = {
                if (successData != null &&
                    activeSpace != null &&
                    successData.isAdminMode &&
                    activeTab != AppTab.BAYAR &&
                    activeTab != AppTab.BUKTI
                ) {
                    FloatingActionButton(
                        onClick = {
                            if (activeTab == AppTab.KARYAWAN) {
                                editingEmployee = null
                                showEmployeeDialog = true
                            } else {
                                editingTransaction = null
                                preselectedEmployeeForTx = null
                                showTransactionDialog = true
                            }
                        },
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary,
                        modifier = Modifier.testTag("main_fab")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Add,
                            contentDescription = if (activeTab == AppTab.KARYAWAN) "Tambah Karyawan" else "Catat Kas"
                        )
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (useNavigationRail && activeSpace != null) {
                    val pendingPay = successData.summary.pendingPaymentCount
                    val isAdmin = successData.isAdminMode
                    NavigationRail(modifier = Modifier.fillMaxHeight()) {
                        Spacer(modifier = Modifier.height(12.dp))
                        AppTab.entries.forEach { tab ->
                            NavigationRailItem(
                                selected = activeTab == tab,
                                onClick = { activeTab = tab },
                                icon = {
                                    BadgedBox(
                                        badge = {
                                            if (tab == AppTab.BAYAR && isAdmin && pendingPay > 0) {
                                                Badge { Text("$pendingPay") }
                                            }
                                        }
                                    ) {
                                        Icon(
                                            imageVector = tab.icon,
                                            contentDescription = stringResource(tab.labelRes)
                                        )
                                    }
                                },
                                label = { Text(stringResource(tab.labelRes)) }
                            )
                        }
                    }
                }

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxSize(),
                    contentAlignment = Alignment.TopCenter
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .widthIn(max = 760.dp)
                    ) {
                        when (val state = uiState) {
                            is UiState.Loading -> {
                                Box(
                                    modifier = Modifier.fillMaxSize(),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                        CircularProgressIndicator(modifier = Modifier.size(40.dp))
                                        Spacer(modifier = Modifier.height(12.dp))
                                        Text(
                                            text = "Memuat data Kas Line 82...",
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }

                            is UiState.Error -> {
                                Box(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .padding(24.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                        Text(
                                            text = "Terjadi kendala memuat data",
                                            style = MaterialTheme.typography.titleMedium
                                        )
                                        Spacer(modifier = Modifier.height(8.dp))
                                        Text(
                                            text = state.message,
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = MaterialTheme.colorScheme.error
                                        )
                                        Spacer(modifier = Modifier.height(16.dp))
                                        Button(onClick = { signOut(credentialManager, scope) }) {
                                            Text("Masuk Ulang")
                                        }
                                    }
                                }
                            }

                            is UiState.Success -> {
                                val data = state.data
                                val space = data.activeSpace
                                if (space == null) {
                                    SpaceSetupScreen(
                                        userEmail = userSubtitle,
                                        isSaving = isSaving,
                                        onShowMessage = { viewModel.showMessage(it) },
                                        onCreateAdminSpace = { namaLine, spaceCode, adminUsername, adminPassword ->
                                            viewModel.createSpace(namaLine, spaceCode, adminUsername, adminPassword)
                                        },
                                        onRequestJoinUser = { spaceCode, nama, npk, username, password, gmail, phone ->
                                            viewModel.requestJoinSpace(
                                                spaceCode = spaceCode,
                                                nama = nama,
                                                npk = npk,
                                                username = username,
                                                password = password,
                                                gmail = gmail,
                                                phone = phone
                                            )
                                        },
                                        onOpenShareApp = { showShareAppDialog = true }
                                    )
                                } else {
                                    when (activeTab) {
                                        AppTab.KAS -> KasDashboardScreen(
                                            data = data,
                                            currentUid = currentUserId,
                                            onPreviousMonth = { viewModel.stepMonth(-1) },
                                            onNextMonth = { viewModel.stepMonth(1) },
                                            onSearchChange = { viewModel.setSearchQuery(it) },
                                            onFilterTypeChange = { viewModel.setFilterType(it) },
                                            onAddTransactionClick = {
                                                editingTransaction = null
                                                preselectedEmployeeForTx = null
                                                showTransactionDialog = true
                                            },
                                            onExportClick = { showExportDialog = true },
                                            onEditTransaction = { tx ->
                                                editingTransaction = tx
                                                preselectedEmployeeForTx = null
                                                showTransactionDialog = true
                                            },
                                            onDeleteTransaction = { tx -> deletingTransaction = tx },
                                            onDeleteProof = { proof -> viewModel.deleteProof(space, proof) },
                                            onShowMessage = { viewModel.showMessage(it) },
                                            onOpenBayarTab = { activeTab = AppTab.BAYAR },
                                            onOpenBuktiTab = { activeTab = AppTab.BUKTI },
                                            onOpenTeamDialog = { showTeamDialog = true },
                                            onOpenShareApp = { showShareAppDialog = true },
                                            onExitPreview = { viewModel.togglePreviewAsUser() }
                                        )

                                        AppTab.REKAP -> RekapBulananScreen(
                                            data = data,
                                            onPreviousMonth = { viewModel.stepMonth(-1) },
                                            onNextMonth = { viewModel.stepMonth(1) },
                                            onSearchChange = { viewModel.setSearchQuery(it) },
                                            onQuickDownload = { fmt ->
                                                triggerDownload(data, fmt, includeAllMonths = false)
                                            },
                                            onOpenExportDialog = { showExportDialog = true },
                                            onQuickPotonganClick = { recap ->
                                                editingTransaction = null
                                                preselectedEmployeeForTx = data.employees.firstOrNull { it.id == recap.employeeId }
                                                showTransactionDialog = true
                                            },
                                            onExitPreview = { viewModel.togglePreviewAsUser() }
                                        )

                                        AppTab.BUKTI -> BuktiTransaksiScreen(
                                            data = data,
                                            currentUid = currentUserId,
                                            isSaving = isSaving,
                                            onPreviousMonth = { viewModel.stepMonth(-1) },
                                            onNextMonth = { viewModel.stepMonth(1) },
                                            onSearchChange = { viewModel.setSearchQuery(it) },
                                            onCategoryFilterChange = { viewModel.setProofCategory(it) },
                                            onShowMessage = { viewModel.showMessage(it) },
                                            onUploadProof = { karyawan, manualNama, manualNpk, kategori, nominal, tanggalIso, catatan, linkedTxId, base64, onDone ->
                                                viewModel.addProof(
                                                    space = space,
                                                    karyawan = karyawan,
                                                    manualNama = manualNama,
                                                    manualNpk = manualNpk,
                                                    kategori = kategori,
                                                    nominal = nominal,
                                                    tanggalIso = tanggalIso,
                                                    catatan = catatan,
                                                    linkedTransactionId = linkedTxId,
                                                    photoBase64 = base64,
                                                    onSuccess = onDone
                                                )
                                            },
                                            onDeleteProof = { proof -> viewModel.deleteProof(space, proof) }
                                        )

                                        AppTab.BAYAR -> PembayaranScreen(
                                            data = data,
                                            isSaving = isSaving,
                                            onShowMessage = { viewModel.showMessage(it) },
                                            onSubmitPayment = { karyawan, manualNama, manualNpk, metode, nominal, referensi, photoBase64 ->
                                                viewModel.submitPayment(
                                                    space = space,
                                                    karyawan = karyawan,
                                                    manualNama = manualNama,
                                                    manualNpk = manualNpk,
                                                    metode = metode,
                                                    nominal = nominal,
                                                    bulanTahun = data.selectedMonth,
                                                    referensi = referensi,
                                                    photoBase64 = photoBase64,
                                                    onSuccess = {}
                                                )
                                            },
                                            onApprovePayment = { payment, recordAs ->
                                                viewModel.approvePayment(space, payment, recordAs)
                                            },
                                            onRejectPayment = { payment ->
                                                viewModel.rejectPayment(space, payment)
                                            },
                                            onSavePaymentSettings = { merchant, payload, dana, danaName, ovo, gopay, shopeepay, onDone ->
                                                viewModel.updatePaymentSettings(
                                                    space = space,
                                                    qrisMerchantName = merchant,
                                                    qrisPayload = payload,
                                                    dana = dana,
                                                    danaName = danaName,
                                                    ovo = ovo,
                                                    gopay = gopay,
                                                    shopeepay = shopeepay,
                                                    onSuccess = onDone
                                                )
                                            }
                                        )

                                        AppTab.KARYAWAN -> KaryawanScreen(
                                            data = data,
                                            onSearchChange = { viewModel.setSearchQuery(it) },
                                            onAddEmployeeClick = {
                                                editingEmployee = null
                                                showEmployeeDialog = true
                                            },
                                            onEditEmployee = { emp ->
                                                editingEmployee = emp
                                                showEmployeeDialog = true
                                            },
                                            onDeleteEmployee = { emp -> deletingEmployee = emp },
                                            onExitPreview = { viewModel.togglePreviewAsUser() }
                                        )
                                    }

                                    if (showEmployeeDialog && data.isAdminMode) {
                                        EmployeeFormDialog(
                                            initialEmployee = editingEmployee,
                                            isSaving = isSaving,
                                            onDismiss = { showEmployeeDialog = false },
                                            onSave = { nama, npk, bagian, gajiKotor, aktif ->
                                                viewModel.saveEmployee(
                                                    space = space,
                                                    existingId = editingEmployee?.id,
                                                    nama = nama,
                                                    npk = npk,
                                                    bagian = bagian,
                                                    gajiKotor = gajiKotor,
                                                    aktif = aktif,
                                                    onSuccess = { showEmployeeDialog = false }
                                                )
                                            }
                                        )
                                    }

                                    if (showTransactionDialog && data.isAdminMode) {
                                        TransactionFormDialog(
                                            employees = data.employees,
                                            initialTransaction = editingTransaction,
                                            preselectedEmployee = preselectedEmployeeForTx,
                                            defaultMonth = data.selectedMonth,
                                            isSaving = isSaving,
                                            onDismiss = { showTransactionDialog = false },
                                            onSave = { karyawan, jenis, nominal, tanggalIso, keterangan ->
                                                viewModel.saveTransaction(
                                                    space = space,
                                                    existingId = editingTransaction?.id,
                                                    karyawan = karyawan,
                                                    jenis = jenis,
                                                    nominal = nominal,
                                                    tanggalIso = tanggalIso,
                                                    keterangan = keterangan,
                                                    onSuccess = { showTransactionDialog = false }
                                                )
                                            }
                                        )
                                    }

                                    if (showExportDialog) {
                                        ExportDialog(
                                            selectedMonth = data.selectedMonth,
                                            employeeCount = data.monthlyRecaps.size,
                                            onDismiss = { showExportDialog = false },
                                            onDownloadToDevice = { format, includeAll ->
                                                showExportDialog = false
                                                triggerDownload(data, format, includeAll)
                                            },
                                            onShareFile = { format, includeAll ->
                                                showExportDialog = false
                                                triggerShare(data, format, includeAll)
                                            }
                                        )
                                    }

                                    if (showTeamDialog) {
                                        TeamAccessDialog(
                                            data = data,
                                            isSaving = isSaving,
                                            onCopyCode = { code ->
                                                viewModel.showMessage("Kode ruang $code disalin")
                                            },
                                            onShowMessage = { viewModel.showMessage(it) },
                                            onOpenProofGallery = {
                                                showTeamDialog = false
                                                activeTab = AppTab.BUKTI
                                            },
                                            onOpenShareApp = {
                                                showTeamDialog = false
                                                showShareAppDialog = true
                                            },
                                            onTogglePreviewAsUser = { viewModel.togglePreviewAsUser() },
                                            onLoginAdmin = { sp, username, password ->
                                                viewModel.loginAsAdmin(sp, username, password)
                                            },
                                            onLockAdmin = { spId ->
                                                viewModel.lockAdminMode(spId)
                                            },
                                            onRegisterUserAccount = { sp, username, password, nama, npk, gmail, phone, onDone ->
                                                viewModel.registerUserAccount(
                                                    space = sp,
                                                    username = username,
                                                    password = password,
                                                    nama = nama,
                                                    npk = npk,
                                                    gmail = gmail,
                                                    phone = phone,
                                                    onSuccess = onDone
                                                )
                                            },
                                            onLoginUserAccount = { sp, accounts, identifier, password ->
                                                viewModel.loginAsUserAccount(sp, accounts, identifier, password)
                                            },
                                            onDeleteUserAccount = { sp, acc ->
                                                viewModel.deleteUserAccount(sp, acc)
                                            },
                                            onLogoutUserAccount = {
                                                viewModel.logoutUserAccount()
                                            },
                                            onApproveRequest = { sp, req ->
                                                viewModel.approveJoinRequest(sp, req)
                                            },
                                            onRejectRequest = { spId, req ->
                                                viewModel.rejectJoinRequest(spId, req)
                                            },
                                            onSelectSpace = { spId -> viewModel.selectSpace(spId) },
                                            onRequestJoinAnother = { code, nama, npk, username, password, gmail, phone ->
                                                viewModel.requestJoinSpace(
                                                    spaceCode = code,
                                                    nama = nama,
                                                    npk = npk,
                                                    username = username,
                                                    password = password,
                                                    gmail = gmail,
                                                    phone = phone
                                                )
                                            },
                                            onDismiss = { showTeamDialog = false }
                                        )
                                    }

                                    deletingEmployee?.takeIf { data.isAdminMode }?.let { target ->
                                        ConfirmDeleteDialog(
                                            title = "Hapus Karyawan",
                                            message = "Hapus ${target.nama} (NPK ${target.npk}) dari daftar Line 82? Riwayat transaksi lama tetap tersimpan.",
                                            onConfirm = {
                                                viewModel.deleteEmployee(space, target)
                                                deletingEmployee = null
                                            },
                                            onDismiss = { deletingEmployee = null }
                                        )
                                    }

                                    deletingTransaction?.takeIf { data.isAdminMode }?.let { target ->
                                        ConfirmDeleteDialog(
                                            title = "Hapus Transaksi Kas",
                                            message = "Hapus catatan ${target.typeEnum.label} untuk ${target.namaKaryawan.ifBlank { "Kas Umum" }}?",
                                            onConfirm = {
                                                viewModel.deleteTransaction(space, target)
                                                deletingTransaction = null
                                            },
                                            onDismiss = { deletingTransaction = null }
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            if (showShareAppDialog) {
                ShareAppDialog(
                    spaceCode = activeSpace?.spaceCode,
                    lineName = activeSpace?.namaLine,
                    onShowMessage = { viewModel.showMessage(it) },
                    onDismiss = { showShareAppDialog = false }
                )
            }
        }
    }
}
