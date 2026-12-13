package com.example.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.KasRepository
import com.example.model.CashPayment
import com.example.model.CashTransaction
import com.example.model.Employee
import com.example.model.JoinRequest
import com.example.model.JoinRequestStatus
import com.example.model.KasDashboardSummary
import com.example.model.KasSpace
import com.example.model.MonthlyEmployeeRecap
import com.example.model.PaymentMethod
import com.example.model.PendingAuthAction
import com.example.model.ProofCategory
import com.example.model.TransactionProof
import com.example.model.TransactionType
import com.example.model.UserAccount
import com.example.model.UserRole
import com.example.model.computeDashboardSummary
import com.example.model.computeMonthlyRecap
import com.example.model.currentDateIso
import com.example.model.currentMonthYear
import com.example.model.hashUserCredential
import com.example.model.isReservedAdminUsername
import com.example.model.isValidUsernameFormat
import com.example.model.normalizePhoneNumber
import com.example.model.normalizeUsername
import com.example.model.shiftMonthYear
import com.example.model.verifyAdminCredentials
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

data class KasDashboardData(
    val activeSpace: KasSpace?,
    val allSpaces: List<KasSpace>,
    val actualRole: UserRole,
    val effectiveRole: UserRole,
    val isPreviewingAsUser: Boolean,
    val isAdminUnlocked: Boolean,
    val selectedMonth: String,
    val searchQuery: String,
    val selectedFilterType: TransactionType?,
    val employees: List<Employee>,
    val filteredEmployees: List<Employee>,
    val transactions: List<CashTransaction>,
    val filteredTransactions: List<CashTransaction>,
    val monthlyRecaps: List<MonthlyEmployeeRecap>,
    val filteredRecaps: List<MonthlyEmployeeRecap>,
    val payments: List<CashPayment>,
    val proofs: List<TransactionProof>,
    val filteredProofs: List<TransactionProof>,
    val selectedProofCategory: ProofCategory?,
    val joinRequests: List<JoinRequest>,
    val userAccounts: List<UserAccount>,
    val activeUserAccount: UserAccount?,
    val summary: KasDashboardSummary
) {
    val isAdminMode: Boolean get() = effectiveRole == UserRole.ADMIN
    val canActuallyAdmin: Boolean get() = actualRole == UserRole.ADMIN
    val requiresAdminUnlock: Boolean get() = canActuallyAdmin && !isAdminUnlocked
    val pendingJoinRequests: List<JoinRequest>
        get() = joinRequests.filter { it.statusEnum == JoinRequestStatus.PENDING }
    val proofsByTransactionId: Map<String, TransactionProof>
        get() = proofs.filter { it.linkedTransactionId.isNotBlank() }.associateBy { it.linkedTransactionId }
}

@OptIn(ExperimentalCoroutinesApi::class)
class KasViewModel(
    private val repository: KasRepository,
    private val currentUserId: String
) : ViewModel() {

    private val _selectedSpaceId = MutableStateFlow<String?>(null)
    private val _previewAsUser = MutableStateFlow(false)
    private val _unlockedSpaceIds = MutableStateFlow<Set<String>>(emptySet())
    private val _activeUserAccountId = MutableStateFlow<String?>(null)
    private val _selectedMonth = MutableStateFlow(currentMonthYear())
    private val _searchQuery = MutableStateFlow("")
    private val _selectedFilterType = MutableStateFlow<TransactionType?>(null)
    private val _selectedProofCategory = MutableStateFlow<ProofCategory?>(null)

    private val _isSaving = MutableStateFlow(false)
    val isSaving: StateFlow<Boolean> = _isSaving.asStateFlow()

    private val _feedbackMessage = MutableStateFlow<String?>(null)
    val feedbackMessage: StateFlow<String?> = _feedbackMessage.asStateFlow()

    private fun <T> Flow<T>.toUiState(tagError: String): Flow<UiState<T>> =
        this.map<T, UiState<T>> { UiState.Success(it) }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val rootError = firestoreError ?: error
                Log.w(TAG, tagError, rootError)
                emit(UiState.Error(rootError.message ?: tagError))
            }

    private val spacesState: StateFlow<UiState<List<KasSpace>>> =
        repository.observeMySpaces(currentUserId)
            .toUiState("Gagal memuat ruang kas Line 82")
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
                initialValue = UiState.Loading
            )

    private val activeSpaceFlow: Flow<KasSpace?> =
        combine(spacesState, _selectedSpaceId) { state, selectedId ->
            val list = (state as? UiState.Success)?.data.orEmpty()
            list.firstOrNull { it.id == selectedId } ?: list.firstOrNull()
        }

    private val employeesState: StateFlow<UiState<List<Employee>>> =
        activeSpaceFlow.flatMapLatest { space ->
            if (space == null) flowOf(UiState.Success(emptyList()))
            else repository.observeEmployees(space.id, currentUserId)
                .toUiState("Gagal memuat karyawan Line 82")
        }.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = UiState.Loading
        )

    private val transactionsState: StateFlow<UiState<List<CashTransaction>>> =
        activeSpaceFlow.flatMapLatest { space ->
            if (space == null) flowOf(UiState.Success(emptyList()))
            else repository.observeTransactions(space.id, currentUserId)
                .toUiState("Gagal memuat transaksi kas Line 82")
        }.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = UiState.Loading
        )

    private val paymentsState: StateFlow<UiState<List<CashPayment>>> =
        activeSpaceFlow.flatMapLatest { space ->
            if (space == null) flowOf(UiState.Success(emptyList()))
            else repository.observePayments(space.id, currentUserId)
                .toUiState("Gagal memuat pembayaran QRIS/E-Wallet")
        }.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = UiState.Loading
        )

    private val proofsState: StateFlow<UiState<List<TransactionProof>>> =
        activeSpaceFlow.flatMapLatest { space ->
            if (space == null) flowOf(UiState.Success(emptyList()))
            else repository.observeProofs(space.id, currentUserId)
                .toUiState("Gagal memuat bukti foto transaksi")
        }.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = UiState.Loading
        )

    private val userAccountsState: StateFlow<UiState<List<UserAccount>>> =
        activeSpaceFlow.flatMapLatest { space ->
            if (space == null) flowOf(UiState.Success(emptyList()))
            else repository.observeUserAccounts(space.id, currentUserId)
                .toUiState("Gagal memuat akun user")
        }.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = UiState.Loading
        )

    private val joinRequestsState: StateFlow<UiState<List<JoinRequest>>> =
        activeSpaceFlow.flatMapLatest { space ->
            if (space == null || space.adminUid != currentUserId) flowOf(UiState.Success(emptyList()))
            else repository.observeJoinRequests(space.id, currentUserId)
                .toUiState("Gagal memuat permintaan anggota")
        }.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = UiState.Loading
        )

    private val financeStreamsFlow = combine(
        transactionsState,
        paymentsState,
        proofsState,
        userAccountsState
    ) { txs, pays, proofs, accounts ->
        FinanceBundle(txs, pays, proofs, accounts)
    }

    private val spaceStreamsFlow = combine(
        spacesState,
        employeesState,
        financeStreamsFlow,
        joinRequestsState
    ) { spaces, emps, finance, reqs ->
        SpaceBundle(
            spaces = spaces,
            employees = emps,
            transactions = finance.transactions,
            payments = finance.payments,
            proofs = finance.proofs,
            userAccounts = finance.userAccounts,
            joinRequests = reqs
        )
    }

    private val spaceParamsFlow = combine(
        _selectedSpaceId,
        _previewAsUser,
        _unlockedSpaceIds,
        _activeUserAccountId
    ) { spaceId, previewUser, unlocked, activeUserId ->
        SpaceParams(spaceId, previewUser, unlocked, activeUserId)
    }

    private val searchAndFilterFlow = combine(
        _selectedMonth,
        _searchQuery,
        _selectedFilterType,
        _selectedProofCategory
    ) { month, query, filterType, proofCategory ->
        QueryFilter(month, query, filterType, proofCategory)
    }

    private val filterParamsFlow = combine(
        spaceParamsFlow,
        searchAndFilterFlow
    ) { spaceParams, qf ->
        FilterParams(
            selectedSpaceId = spaceParams.selectedSpaceId,
            previewAsUser = spaceParams.previewAsUser,
            unlockedSpaceIds = spaceParams.unlockedSpaceIds,
            activeUserAccountId = spaceParams.activeUserAccountId,
            selectedMonth = qf.selectedMonth,
            searchQuery = qf.searchQuery,
            selectedFilterType = qf.selectedFilterType,
            selectedProofCategory = qf.selectedProofCategory
        )
    }

    val uiState: StateFlow<UiState<KasDashboardData>> =
        combine(spaceStreamsFlow, filterParamsFlow) { bundle, params ->
            val firstError = listOf(
                bundle.spaces,
                bundle.employees,
                bundle.transactions,
                bundle.payments,
                bundle.proofs,
                bundle.userAccounts,
                bundle.joinRequests
            ).filterIsInstance<UiState.Error>().firstOrNull()

            if (firstError != null) return@combine UiState.Error(firstError.message)

            if (bundle.spaces is UiState.Loading ||
                bundle.employees is UiState.Loading ||
                bundle.transactions is UiState.Loading ||
                bundle.payments is UiState.Loading ||
                bundle.proofs is UiState.Loading ||
                bundle.userAccounts is UiState.Loading
            ) {
                return@combine UiState.Loading
            }

            val allSpaces = (bundle.spaces as UiState.Success).data
            val activeSpace = allSpaces.firstOrNull { it.id == params.selectedSpaceId }
                ?: allSpaces.firstOrNull()

            val userAccounts = (bundle.userAccounts as UiState.Success).data.sortedBy { it.username.lowercase() }
            val activeUserAccount = userAccounts.firstOrNull { it.id == params.activeUserAccountId }

            val actualRole = if (activeSpace != null && activeSpace.adminUid == currentUserId) {
                UserRole.ADMIN
            } else {
                UserRole.USER
            }
            val isAdminUnlocked = actualRole == UserRole.ADMIN &&
                activeSpace != null &&
                params.unlockedSpaceIds.contains(activeSpace.id) &&
                activeUserAccount == null
            val effectiveRole = if (isAdminUnlocked && !params.previewAsUser) {
                UserRole.ADMIN
            } else {
                UserRole.USER
            }

            val employees = (bundle.employees as UiState.Success).data.sortedWith(
                compareByDescending<Employee> { it.aktif }.thenBy { it.nama.lowercase() }
            )
            val transactions = (bundle.transactions as UiState.Success).data.sortedWith(
                compareByDescending<CashTransaction> { it.tanggalIso }
                    .thenByDescending { it.createdAt?.seconds ?: 0L }
            )
            val payments = (bundle.payments as UiState.Success).data.sortedWith(
                compareByDescending<CashPayment> { it.tanggalIso }
                    .thenByDescending { it.createdAt?.seconds ?: 0L }
            )
            val proofs = (bundle.proofs as UiState.Success).data.sortedWith(
                compareByDescending<TransactionProof> { it.tanggalIso }
                    .thenByDescending { it.createdAt?.seconds ?: 0L }
            )
            val joinRequests = (bundle.joinRequests as? UiState.Success)?.data.orEmpty()

            val q = params.searchQuery.trim().lowercase()
            val filteredEmployees = if (q.isEmpty()) employees else {
                employees.filter {
                    it.nama.lowercase().contains(q) ||
                        it.npk.lowercase().contains(q) ||
                        it.bagian.lowercase().contains(q)
                }
            }

            val monthTransactions = transactions.filter { it.bulanTahun == params.selectedMonth }
            val filteredTransactions = monthTransactions.filter { tx ->
                val typeMatch = params.selectedFilterType == null || tx.typeEnum == params.selectedFilterType
                val queryMatch = q.isEmpty() ||
                    tx.namaKaryawan.lowercase().contains(q) ||
                    tx.npkKaryawan.lowercase().contains(q) ||
                    tx.keterangan.lowercase().contains(q)
                typeMatch && queryMatch
            }

            val monthProofs = proofs.filter { it.bulanTahun == params.selectedMonth }
            val filteredProofs = monthProofs.filter { proof ->
                val catMatch = params.selectedProofCategory == null || proof.categoryEnum == params.selectedProofCategory
                val queryMatch = q.isEmpty() ||
                    proof.namaKaryawan.lowercase().contains(q) ||
                    proof.npkKaryawan.lowercase().contains(q) ||
                    proof.catatan.lowercase().contains(q) ||
                    proof.uploaderName.lowercase().contains(q)
                catMatch && queryMatch
            }

            val monthlyRecaps = computeMonthlyRecap(employees, transactions, params.selectedMonth)
            val filteredRecaps = if (q.isEmpty()) monthlyRecaps else {
                monthlyRecaps.filter {
                    it.nama.lowercase().contains(q) ||
                        it.npk.lowercase().contains(q) ||
                        it.bagian.lowercase().contains(q)
                }
            }

            val summary = computeDashboardSummary(
                employees = employees,
                transactions = transactions,
                monthlyRecaps = monthlyRecaps,
                bulanTahun = params.selectedMonth,
                payments = payments
            )

            UiState.Success(
                KasDashboardData(
                    activeSpace = activeSpace,
                    allSpaces = allSpaces,
                    actualRole = actualRole,
                    effectiveRole = effectiveRole,
                    isPreviewingAsUser = params.previewAsUser && isAdminUnlocked,
                    isAdminUnlocked = isAdminUnlocked,
                    selectedMonth = params.selectedMonth,
                    searchQuery = params.searchQuery,
                    selectedFilterType = params.selectedFilterType,
                    employees = employees,
                    filteredEmployees = filteredEmployees,
                    transactions = transactions,
                    filteredTransactions = filteredTransactions,
                    monthlyRecaps = monthlyRecaps,
                    filteredRecaps = filteredRecaps,
                    payments = payments,
                    proofs = proofs,
                    filteredProofs = filteredProofs,
                    selectedProofCategory = params.selectedProofCategory,
                    joinRequests = joinRequests,
                    userAccounts = userAccounts,
                    activeUserAccount = activeUserAccount,
                    summary = summary
                )
            )
        }.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = UiState.Loading
        )

    private data class FinanceBundle(
        val transactions: UiState<List<CashTransaction>>,
        val payments: UiState<List<CashPayment>>,
        val proofs: UiState<List<TransactionProof>>,
        val userAccounts: UiState<List<UserAccount>>
    )

    private data class SpaceBundle(
        val spaces: UiState<List<KasSpace>>,
        val employees: UiState<List<Employee>>,
        val transactions: UiState<List<CashTransaction>>,
        val payments: UiState<List<CashPayment>>,
        val proofs: UiState<List<TransactionProof>>,
        val userAccounts: UiState<List<UserAccount>>,
        val joinRequests: UiState<List<JoinRequest>>
    )

    private data class SpaceParams(
        val selectedSpaceId: String?,
        val previewAsUser: Boolean,
        val unlockedSpaceIds: Set<String>,
        val activeUserAccountId: String?
    )

    private data class QueryFilter(
        val selectedMonth: String,
        val searchQuery: String,
        val selectedFilterType: TransactionType?,
        val selectedProofCategory: ProofCategory?
    )

    private data class FilterParams(
        val selectedSpaceId: String?,
        val previewAsUser: Boolean,
        val unlockedSpaceIds: Set<String>,
        val activeUserAccountId: String?,
        val selectedMonth: String,
        val searchQuery: String,
        val selectedFilterType: TransactionType?,
        val selectedProofCategory: ProofCategory?
    )

    fun selectSpace(spaceId: String) {
        _selectedSpaceId.value = spaceId
        _previewAsUser.value = false
        _activeUserAccountId.value = null
    }

    fun togglePreviewAsUser() {
        _previewAsUser.value = !_previewAsUser.value
    }

    fun stepMonth(delta: Int) {
        _selectedMonth.value = shiftMonthYear(_selectedMonth.value, delta)
    }

    fun setSearchQuery(query: String) {
        _searchQuery.value = query
    }

    fun setFilterType(type: TransactionType?) {
        _selectedFilterType.value = type
    }

    fun setProofCategory(category: ProofCategory?) {
        _selectedProofCategory.value = category
    }

    fun clearFeedback() {
        _feedbackMessage.value = null
    }

    fun showMessage(message: String) {
        _feedbackMessage.value = message
    }

    fun loginAsAdmin(space: KasSpace, username: String, password: String): Boolean {
        val ok = verifyAdminCredentials(username, password)
        if (ok) {
            _activeUserAccountId.value = null
            _unlockedSpaceIds.value = _unlockedSpaceIds.value + space.id
            _previewAsUser.value = false
            _feedbackMessage.value = "Login Admin berhasil"
        } else {
            _feedbackMessage.value = "Username atau Password Admin salah"
        }
        return ok
    }

    fun lockAdminMode(spaceId: String) {
        _unlockedSpaceIds.value = _unlockedSpaceIds.value - spaceId
        _previewAsUser.value = false
        _feedbackMessage.value = "Mode Admin dikunci"
    }

    fun registerUserAccount(
        space: KasSpace,
        username: String,
        password: String,
        nama: String,
        npk: String,
        gmail: String = "",
        phone: String = "",
        onSuccess: () -> Unit = {}
    ) {
        val cleanUsername = normalizeUsername(username)
        when {
            !isValidUsernameFormat(cleanUsername) -> {
                _feedbackMessage.value = "Username minimal 3 karakter (huruf, angka, titik, _ atau -)."
                return
            }
            isReservedAdminUsername(cleanUsername) -> {
                _feedbackMessage.value = "Username tersebut tidak tersedia untuk akun User."
                return
            }
            password.length < 4 -> {
                _feedbackMessage.value = "Password User minimal 4 karakter."
                return
            }
            nama.isBlank() || npk.isBlank() -> {
                _feedbackMessage.value = "Nama dan No. NPK wajib diisi."
                return
            }
        }
        viewModelScope.launch {
            _isSaving.value = true
            val passwordHash = hashUserCredential(cleanUsername, password)
            val result = repository.createUserAccount(
                space = space,
                username = cleanUsername,
                passwordHash = passwordHash,
                nama = nama,
                npk = npk,
                email = gmail,
                phone = phone
            )
            _isSaving.value = false
            result.fold(
                onSuccess = { account ->
                    _activeUserAccountId.value = account.id
                    _unlockedSpaceIds.value = _unlockedSpaceIds.value - space.id
                    _previewAsUser.value = false
                    _feedbackMessage.value = "Akun User @${account.username} berhasil dibuat & aktif"
                    onSuccess()
                },
                onFailure = { e ->
                    _feedbackMessage.value = e.localizedMessage ?: "Gagal membuat akun User"
                }
            )
        }
    }

    fun loginAsUserAccount(
        space: KasSpace,
        accounts: List<UserAccount>,
        identifier: String,
        password: String
    ): Boolean {
        val rawId = identifier.trim()
        val cleanUsername = normalizeUsername(rawId)
        val cleanPhone = normalizePhoneNumber(rawId)
        if (rawId.isEmpty() || isReservedAdminUsername(cleanUsername) || password.isEmpty()) {
            _feedbackMessage.value = "Username / Gmail / No. HP atau Password tidak valid"
            return false
        }
        val matched = accounts.firstOrNull { acc ->
            val idMatch = normalizeUsername(acc.username) == cleanUsername ||
                (acc.email.isNotBlank() && acc.email.equals(rawId, ignoreCase = true)) ||
                (cleanPhone.length >= 8 && normalizePhoneNumber(acc.phone) == cleanPhone)
            idMatch && acc.passwordHash == hashUserCredential(acc.username, password)
        }
        return if (matched != null) {
            _activeUserAccountId.value = matched.id
            _unlockedSpaceIds.value = _unlockedSpaceIds.value - space.id
            _previewAsUser.value = false
            _feedbackMessage.value = "Masuk sebagai User @${matched.username} (Cek Online)"
            true
        } else {
            _feedbackMessage.value = "Akun User atau Password tidak cocok"
            false
        }
    }

    fun deleteUserAccount(space: KasSpace, account: UserAccount) {
        viewModelScope.launch {
            _isSaving.value = true
            val result = repository.deleteUserAccount(space, account.id)
            _isSaving.value = false
            result.fold(
                onSuccess = {
                    if (_activeUserAccountId.value == account.id) {
                        _activeUserAccountId.value = null
                    }
                    _feedbackMessage.value = "Akun @${account.username} dihapus"
                },
                onFailure = { e ->
                    _feedbackMessage.value = e.localizedMessage ?: "Gagal menghapus akun User"
                }
            )
        }
    }

    fun logoutUserAccount() {
        _activeUserAccountId.value = null
        _feedbackMessage.value = "Keluar dari akun User"
    }

    fun applyPendingAuth(action: PendingAuthAction, data: KasDashboardData) {
        val space = data.activeSpace
        when (action) {
            is PendingAuthAction.Login -> {
                if (space == null) return
                if (data.canActuallyAdmin && verifyAdminCredentials(action.identifier, action.password)) {
                    loginAsAdmin(space, action.identifier, action.password)
                } else {
                    loginAsUserAccount(space, data.userAccounts, action.identifier, action.password)
                }
            }
            is PendingAuthAction.Register -> {
                if (space != null && space.spaceCode.equals(action.spaceCode.trim(), ignoreCase = true)) {
                    registerUserAccount(
                        space = space,
                        username = action.username,
                        password = action.password,
                        nama = action.nama,
                        npk = action.npk,
                        gmail = action.gmail,
                        phone = action.phone
                    )
                } else {
                    requestJoinSpace(
                        spaceCode = action.spaceCode,
                        nama = action.nama,
                        npk = action.npk,
                        username = action.username,
                        password = action.password,
                        gmail = action.gmail,
                        phone = action.phone
                    )
                }
            }
        }
    }

    fun createSpace(
        namaLine: String,
        spaceCode: String,
        adminUsername: String,
        adminPassword: String,
        onSuccess: () -> Unit = {}
    ) {
        if (!verifyAdminCredentials(adminUsername, adminPassword)) {
            _feedbackMessage.value = "Username atau Password Admin salah."
            return
        }
        viewModelScope.launch {
            _isSaving.value = true
            val cleanCode = spaceCode.trim().uppercase()
            val credHash = hashUserCredential(adminUsername, adminPassword)
            val result = repository.createSpace(namaLine, cleanCode, credHash)
            _isSaving.value = false
            result.fold(
                onSuccess = { newId ->
                    _activeUserAccountId.value = null
                    _unlockedSpaceIds.value = _unlockedSpaceIds.value + newId
                    _selectedSpaceId.value = newId
                    _previewAsUser.value = false
                    _feedbackMessage.value = "Ruang Admin $namaLine berhasil dibuat"
                    onSuccess()
                },
                onFailure = { e ->
                    _feedbackMessage.value = e.localizedMessage ?: "Gagal membuat ruang kas"
                }
            )
        }
    }

    fun requestJoinSpace(
        spaceCode: String,
        nama: String,
        npk: String,
        username: String = "",
        password: String = "",
        gmail: String = "",
        phone: String = "",
        onSuccess: () -> Unit = {}
    ) {
        val cleanUser = normalizeUsername(username)
        val passwordHash = if (cleanUser.isNotEmpty() || password.isNotEmpty()) {
            if (!isValidUsernameFormat(cleanUser)) {
                _feedbackMessage.value = "Username minimal 3 karakter (huruf, angka, titik, _ atau -)."
                return
            }
            if (isReservedAdminUsername(cleanUser)) {
                _feedbackMessage.value = "Username tersebut tidak tersedia untuk akun User."
                return
            }
            if (password.length < 4) {
                _feedbackMessage.value = "Password minimal 4 karakter."
                return
            }
            hashUserCredential(cleanUser, password)
        } else {
            ""
        }
        viewModelScope.launch {
            _isSaving.value = true
            val result = repository.requestJoinSpace(
                spaceCode = spaceCode,
                nama = nama,
                npk = npk,
                username = cleanUser,
                passwordHash = passwordHash,
                gmail = gmail,
                phone = phone
            )
            _isSaving.value = false
            result.fold(
                onSuccess = { msg ->
                    _feedbackMessage.value = msg
                    onSuccess()
                },
                onFailure = { e ->
                    _feedbackMessage.value = e.localizedMessage ?: "Gagal mengirim permintaan akses"
                }
            )
        }
    }

    fun approveJoinRequest(space: KasSpace, request: JoinRequest) {
        viewModelScope.launch {
            _isSaving.value = true
            val result = repository.approveJoinRequest(space, request)
            _isSaving.value = false
            result.fold(
                onSuccess = { _feedbackMessage.value = "${request.nama} disetujui sebagai User (cek online)" },
                onFailure = { e -> _feedbackMessage.value = e.localizedMessage ?: "Gagal menyetujui anggota" }
            )
        }
    }

    fun rejectJoinRequest(spaceId: String, request: JoinRequest) {
        viewModelScope.launch {
            _isSaving.value = true
            val result = repository.rejectJoinRequest(spaceId, request.requesterUid)
            _isSaving.value = false
            result.fold(
                onSuccess = { _feedbackMessage.value = "Permintaan ${request.nama} ditolak" },
                onFailure = { e -> _feedbackMessage.value = e.localizedMessage ?: "Gagal menolak permintaan" }
            )
        }
    }

    fun updatePaymentSettings(
        space: KasSpace,
        qrisMerchantName: String,
        qrisPayload: String,
        dana: String,
        danaName: String,
        ovo: String,
        gopay: String,
        shopeepay: String,
        onSuccess: () -> Unit
    ) {
        viewModelScope.launch {
            _isSaving.value = true
            val result = repository.updatePaymentSettings(
                spaceId = space.id,
                qrisMerchantName = qrisMerchantName,
                qrisPayload = qrisPayload,
                ewalletDana = dana,
                ewalletDanaName = danaName,
                ewalletOvo = ovo,
                ewalletGopay = gopay,
                ewalletShopeePay = shopeepay
            )
            _isSaving.value = false
            result.fold(
                onSuccess = {
                    _feedbackMessage.value = "Pengaturan QRIS & E-Wallet diperbarui"
                    onSuccess()
                },
                onFailure = { e ->
                    _feedbackMessage.value = e.localizedMessage ?: "Gagal menyimpan pengaturan pembayaran"
                }
            )
        }
    }

    fun saveEmployee(
        space: KasSpace,
        existingId: String?,
        nama: String,
        npk: String,
        bagian: String,
        gajiKotor: Long,
        aktif: Boolean,
        onSuccess: () -> Unit
    ) {
        viewModelScope.launch {
            _isSaving.value = true
            val result = if (existingId.isNullOrBlank()) {
                repository.addEmployee(space, nama, npk, bagian, gajiKotor, aktif)
            } else {
                repository.updateEmployee(space, existingId, nama, npk, bagian, gajiKotor, aktif)
            }
            _isSaving.value = false
            result.fold(
                onSuccess = {
                    _feedbackMessage.value = if (existingId.isNullOrBlank()) {
                        "Karyawan $nama (NPK $npk) ditambahkan"
                    } else {
                        "Data karyawan $nama diperbarui"
                    }
                    onSuccess()
                },
                onFailure = { e ->
                    _feedbackMessage.value = e.localizedMessage ?: "Gagal menyimpan data karyawan"
                }
            )
        }
    }

    fun deleteEmployee(space: KasSpace, employee: Employee) {
        viewModelScope.launch {
            _isSaving.value = true
            val result = repository.deleteEmployee(space, employee.id)
            _isSaving.value = false
            result.fold(
                onSuccess = { _feedbackMessage.value = "Karyawan ${employee.nama} dihapus" },
                onFailure = { e -> _feedbackMessage.value = e.localizedMessage ?: "Gagal menghapus karyawan" }
            )
        }
    }

    fun saveTransaction(
        space: KasSpace,
        existingId: String?,
        karyawan: Employee?,
        jenis: TransactionType,
        nominal: Long,
        tanggalIso: String,
        keterangan: String,
        onSuccess: () -> Unit
    ) {
        viewModelScope.launch {
            _isSaving.value = true
            val bulanTahun = if (tanggalIso.length >= 7) tanggalIso.substring(0, 7) else _selectedMonth.value
            val result = if (existingId.isNullOrBlank()) {
                repository.addTransaction(
                    space = space,
                    karyawanId = karyawan?.id.orEmpty(),
                    namaKaryawan = karyawan?.nama.orEmpty(),
                    npkKaryawan = karyawan?.npk.orEmpty(),
                    jenis = jenis,
                    nominal = nominal,
                    bulanTahun = bulanTahun,
                    tanggalIso = tanggalIso,
                    keterangan = keterangan
                )
            } else {
                repository.updateTransaction(
                    space = space,
                    transactionId = existingId,
                    karyawanId = karyawan?.id.orEmpty(),
                    namaKaryawan = karyawan?.nama.orEmpty(),
                    npkKaryawan = karyawan?.npk.orEmpty(),
                    jenis = jenis,
                    nominal = nominal,
                    bulanTahun = bulanTahun,
                    tanggalIso = tanggalIso,
                    keterangan = keterangan
                )
            }
            _isSaving.value = false
            result.fold(
                onSuccess = {
                    _selectedMonth.value = bulanTahun
                    _feedbackMessage.value = if (existingId.isNullOrBlank()) {
                        "${jenis.label} berhasil dicatat"
                    } else {
                        "Transaksi diperbarui"
                    }
                    onSuccess()
                },
                onFailure = { e ->
                    _feedbackMessage.value = e.localizedMessage ?: "Gagal menyimpan transaksi"
                }
            )
        }
    }

    fun deleteTransaction(space: KasSpace, tx: CashTransaction) {
        viewModelScope.launch {
            _isSaving.value = true
            val result = repository.deleteTransaction(space, tx.id)
            _isSaving.value = false
            result.fold(
                onSuccess = { _feedbackMessage.value = "Transaksi kas dihapus" },
                onFailure = { e -> _feedbackMessage.value = e.localizedMessage ?: "Gagal menghapus transaksi" }
            )
        }
    }

    fun submitPayment(
        space: KasSpace,
        karyawan: Employee?,
        manualNama: String,
        manualNpk: String,
        metode: PaymentMethod,
        nominal: Long,
        bulanTahun: String,
        referensi: String,
        photoBase64: String = "",
        onSuccess: () -> Unit
    ) {
        viewModelScope.launch {
            _isSaving.value = true
            val nama = karyawan?.nama ?: manualNama.trim()
            val npk = karyawan?.npk ?: manualNpk.trim()
            val today = currentDateIso()
            val result = repository.submitPayment(
                space = space,
                karyawanId = karyawan?.id.orEmpty(),
                namaKaryawan = nama,
                npkKaryawan = npk,
                metode = metode,
                nominal = nominal,
                bulanTahun = bulanTahun,
                tanggalIso = today,
                referensi = referensi
            )
            var proofSaved = false
            if (result.isSuccess && photoBase64.isNotBlank()) {
                val proofCategory = when (metode) {
                    PaymentMethod.DANA -> ProofCategory.PEMBAYARAN_DANA
                    else -> ProofCategory.PEMBAYARAN_QRIS
                }
                val proofRes = repository.addProof(
                    space = space,
                    uploaderName = nama,
                    karyawanId = karyawan?.id.orEmpty(),
                    namaKaryawan = nama,
                    npkKaryawan = npk,
                    kategori = proofCategory,
                    nominal = nominal,
                    bulanTahun = bulanTahun,
                    tanggalIso = today,
                    catatan = buildString {
                        append("Pembayaran ${metode.label}")
                        if (referensi.isNotBlank()) append(" • Ref: ${referensi.trim()}")
                    },
                    linkedTransactionId = "",
                    photoBase64 = photoBase64
                )
                proofSaved = proofRes.isSuccess
            }
            _isSaving.value = false
            result.fold(
                onSuccess = {
                    _feedbackMessage.value = if (proofSaved) {
                        "Konfirmasi bayar ${metode.label} & foto bukti terkirim ke Admin"
                    } else {
                        "Konfirmasi bayar ${metode.label} terkirim ke Admin"
                    }
                    onSuccess()
                },
                onFailure = { e ->
                    _feedbackMessage.value = e.localizedMessage ?: "Gagal mengirim pembayaran"
                }
            )
        }
    }

    fun addProof(
        space: KasSpace,
        karyawan: Employee?,
        manualNama: String,
        manualNpk: String,
        kategori: ProofCategory,
        nominal: Long,
        tanggalIso: String,
        catatan: String,
        linkedTransactionId: String = "",
        photoBase64: String,
        onSuccess: () -> Unit = {}
    ) {
        viewModelScope.launch {
            _isSaving.value = true
            val bulanTahun = if (tanggalIso.length >= 7) tanggalIso.substring(0, 7) else _selectedMonth.value
            val nama = karyawan?.nama ?: manualNama.trim()
            val npk = karyawan?.npk ?: manualNpk.trim()
            val result = repository.addProof(
                space = space,
                uploaderName = nama,
                karyawanId = karyawan?.id.orEmpty(),
                namaKaryawan = nama,
                npkKaryawan = npk,
                kategori = kategori,
                nominal = nominal,
                bulanTahun = bulanTahun,
                tanggalIso = tanggalIso,
                catatan = catatan,
                linkedTransactionId = linkedTransactionId,
                photoBase64 = photoBase64
            )
            _isSaving.value = false
            result.fold(
                onSuccess = {
                    _selectedMonth.value = bulanTahun
                    _feedbackMessage.value = "Foto bukti transaksi berhasil diunggah"
                    onSuccess()
                },
                onFailure = { e ->
                    _feedbackMessage.value = e.localizedMessage ?: "Gagal mengunggah bukti foto"
                }
            )
        }
    }

    fun deleteProof(space: KasSpace, proof: TransactionProof) {
        viewModelScope.launch {
            _isSaving.value = true
            val result = repository.deleteProof(space, proof)
            _isSaving.value = false
            result.fold(
                onSuccess = { _feedbackMessage.value = "Bukti foto transaksi dihapus" },
                onFailure = { e -> _feedbackMessage.value = e.localizedMessage ?: "Gagal menghapus bukti foto" }
            )
        }
    }

    fun approvePayment(space: KasSpace, payment: CashPayment, recordAs: TransactionType) {
        viewModelScope.launch {
            _isSaving.value = true
            val result = repository.approvePaymentAndRecordKas(space, payment, recordAs)
            _isSaving.value = false
            result.fold(
                onSuccess = {
                    _feedbackMessage.value = "Pembayaran ${payment.namaKaryawan} disetujui & masuk buku kas"
                },
                onFailure = { e ->
                    _feedbackMessage.value = e.localizedMessage ?: "Gagal memverifikasi pembayaran"
                }
            )
        }
    }

    fun rejectPayment(space: KasSpace, payment: CashPayment) {
        viewModelScope.launch {
            _isSaving.value = true
            val result = repository.rejectPayment(space, payment.id)
            _isSaving.value = false
            result.fold(
                onSuccess = { _feedbackMessage.value = "Pembayaran ${payment.namaKaryawan} ditolak" },
                onFailure = { e -> _feedbackMessage.value = e.localizedMessage ?: "Gagal menolak pembayaran" }
            )
        }
    }

    fun currentUid(): String = currentUserId

    private companion object {
        const val TAG = "KasViewModel"
        const val STOP_TIMEOUT_MILLIS = 5000L
    }
}
