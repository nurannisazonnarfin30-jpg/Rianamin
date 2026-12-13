package com.example.data

import android.content.Context
import com.example.R
import com.example.model.CashPayment
import com.example.model.CashTransaction
import com.example.model.Employee
import com.example.model.JoinRequest
import com.example.model.JoinRequestStatus
import com.example.model.KasSpace
import com.example.model.PaymentMethod
import com.example.model.PaymentStatus
import com.example.model.ProofCategory
import com.example.model.TransactionProof
import com.example.model.TransactionType
import com.example.model.UserAccount
import com.example.model.isReservedAdminUsername
import com.example.model.isValidUsernameFormat
import com.example.model.normalizeUsername
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import java.util.Locale

class KasRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUserId(): String {
        return auth.currentUser?.uid
            ?: throw IllegalStateException("Pengguna harus masuk dengan Google terlebih dahulu.")
    }

    fun observeMySpaces(userId: String): Flow<List<KasSpace>> = flow {
        require(userId.isNotBlank()) { "User ID wajib diisi." }
        emitAll(
            db.collection("spaces")
                .whereArrayContains("memberUids", userId)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        KasSpace::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error -> handleStreamError(error, userId, "spaces") }
        )
    }

    fun observeJoinRequests(spaceId: String, adminUid: String): Flow<List<JoinRequest>> = flow {
        require(spaceId.isNotBlank() && adminUid.isNotBlank())
        val path = "spaces/$spaceId/joinRequests"
        emitAll(
            db.collection("spaces").document(spaceId).collection("joinRequests")
                .whereEqualTo("adminUid", adminUid)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        JoinRequest::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error -> handleStreamError(error, adminUid, path) }
        )
    }

    fun observeEmployees(spaceId: String, userId: String): Flow<List<Employee>> = flow {
        require(spaceId.isNotBlank() && userId.isNotBlank())
        val path = "spaces/$spaceId/employees"
        emitAll(
            db.collection("spaces").document(spaceId).collection("employees")
                .whereArrayContains("memberUids", userId)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        Employee::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error -> handleStreamError(error, userId, path) }
        )
    }

    fun observeTransactions(spaceId: String, userId: String): Flow<List<CashTransaction>> = flow {
        require(spaceId.isNotBlank() && userId.isNotBlank())
        val path = "spaces/$spaceId/transactions"
        emitAll(
            db.collection("spaces").document(spaceId).collection("transactions")
                .whereArrayContains("memberUids", userId)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        CashTransaction::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error -> handleStreamError(error, userId, path) }
        )
    }

    fun observePayments(spaceId: String, userId: String): Flow<List<CashPayment>> = flow {
        require(spaceId.isNotBlank() && userId.isNotBlank())
        val path = "spaces/$spaceId/payments"
        emitAll(
            db.collection("spaces").document(spaceId).collection("payments")
                .whereArrayContains("memberUids", userId)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        CashPayment::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error -> handleStreamError(error, userId, path) }
        )
    }

    fun observeProofs(spaceId: String, userId: String): Flow<List<TransactionProof>> = flow {
        require(spaceId.isNotBlank() && userId.isNotBlank())
        val path = "spaces/$spaceId/proofs"
        emitAll(
            db.collection("spaces").document(spaceId).collection("proofs")
                .whereArrayContains("memberUids", userId)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        TransactionProof::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error -> handleStreamError(error, userId, path) }
        )
    }

    fun observeUserAccounts(spaceId: String, userId: String): Flow<List<UserAccount>> = flow {
        require(spaceId.isNotBlank() && userId.isNotBlank())
        val path = "spaces/$spaceId/userAccounts"
        emitAll(
            db.collection("spaces").document(spaceId).collection("userAccounts")
                .whereArrayContains("memberUids", userId)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        UserAccount::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error -> handleStreamError(error, userId, path) }
        )
    }

    private fun handleStreamError(error: Throwable, userId: String, path: String): Nothing {
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) throw error
        val exceptionToLog = firestoreError ?: (error as? Exception)
        if (exceptionToLog != null && auth.currentUser?.uid == userId) {
            handleFirestoreError(exceptionToLog, OperationType.LIST, path)
        }
        throw error
    }

    suspend fun createSpace(
        namaLine: String,
        spaceCode: String,
        adminPinHash: String = ""
    ): Result<String> {
        var docPath = "spaces"
        return try {
            val uid = requireUserId()
            val email = auth.currentUser?.email.orEmpty()
            val cleanLine = namaLine.trim().ifBlank { "Line 82" }
            val cleanCode = spaceCode.trim().uppercase(Locale.ROOT).replace(Regex("[^A-Z0-9_-]"), "")
            require(cleanCode.length in 4..32) { "Kode Ruang harus 4–32 huruf/angka (misal: LINE82A)." }

            val dirDoc = db.collection("spaceDirectory").document(cleanCode).get().await()
            require(!dirDoc.exists()) { "Kode Ruang $cleanCode sudah digunakan. Gunakan kode lain." }

            val spaceRef = db.collection("spaces").document()
            docPath = spaceRef.path
            val spaceId = spaceRef.id
            val defaultQris = "00020101021126570011ID.CO.QRIS.WWW01189360091438200820820210${cleanCode}5204549953033605802ID5911KAS LINE 826007JAKARTA6304A1B2"

            val batch = db.batch()
            batch.set(
                spaceRef,
                mapOf(
                    "adminUid" to uid,
                    "adminEmail" to email,
                    "spaceCode" to cleanCode,
                    "namaLine" to cleanLine,
                    "memberUids" to listOf(uid),
                    "qrisMerchantName" to "KAS ${cleanLine.uppercase(Locale.ROOT)}",
                    "qrisPayload" to defaultQris,
                    "ewalletDana" to KasSpace.DEFAULT_DANA_NUMBER,
                    "ewalletDanaName" to KasSpace.DEFAULT_DANA_NAME,
                    "ewalletOvo" to "",
                    "ewalletGopay" to "",
                    "ewalletShopeePay" to "",
                    "adminPinHash" to adminPinHash.trim().take(128),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.set(
                db.collection("spaceDirectory").document(cleanCode),
                mapOf(
                    "spaceId" to spaceId,
                    "spaceCode" to cleanCode,
                    "namaLine" to cleanLine,
                    "adminUid" to uid,
                    "createdAt" to FieldValue.serverTimestamp()
                )
            )
            batch.commit().await()
            Result.success(spaceId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun requestJoinSpace(
        spaceCode: String,
        nama: String,
        npk: String,
        username: String = "",
        passwordHash: String = "",
        gmail: String = "",
        phone: String = ""
    ): Result<String> {
        var docPath = "spaceDirectory/$spaceCode"
        return try {
            val uid = requireUserId()
            val resolvedEmail = gmail.trim().ifBlank { auth.currentUser?.email.orEmpty() }.take(120)
            val cleanPhone = phone.trim().take(30)
            val cleanCode = spaceCode.trim().uppercase(Locale.ROOT).replace(Regex("[^A-Z0-9_-]"), "")
            val cleanNama = nama.trim()
            val cleanNpk = npk.trim()
            val cleanUsername = normalizeUsername(username)
            require(cleanCode.length in 4..32) { "Kode Ruang harus 4–32 karakter." }
            require(cleanNama.length in 1..80) { "Nama Anda wajib diisi." }
            require(cleanNpk.length in 1..30) { "Nomor NPK wajib diisi." }
            if (cleanUsername.isNotEmpty() || passwordHash.isNotEmpty()) {
                require(isValidUsernameFormat(cleanUsername)) {
                    "Username User minimal 3 karakter (huruf, angka, titik, _ atau -)."
                }
                require(!isReservedAdminUsername(cleanUsername)) {
                    "Username tersebut tidak tersedia untuk akun User."
                }
                require(passwordHash.length == 64) { "Password User tidak valid." }
            }

            val dirSnap = db.collection("spaceDirectory").document(cleanCode).get().await()
            require(dirSnap.exists()) { "Kode Ruang '$cleanCode' tidak ditemukan. Minta kode ruang dari Admin Line 82." }

            val spaceId = dirSnap.getString("spaceId") ?: error("Data ruang tidak valid.")
            val adminUid = dirSnap.getString("adminUid") ?: error("Admin ruang tidak ditemukan.")
            val lineName = dirSnap.getString("namaLine") ?: "Line 82"

            docPath = "spaces/$spaceId/joinRequests/$uid"
            val payload = mutableMapOf<String, Any>(
                "spaceId" to spaceId,
                "adminUid" to adminUid,
                "requesterUid" to uid,
                "email" to resolvedEmail,
                "nama" to cleanNama,
                "npk" to cleanNpk,
                "status" to JoinRequestStatus.PENDING.name,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (cleanPhone.isNotEmpty()) {
                payload["phone"] = cleanPhone
            }
            if (cleanUsername.isNotEmpty() && passwordHash.length == 64) {
                payload["username"] = cleanUsername
                payload["passwordHash"] = passwordHash
            }

            db.collection("spaces").document(spaceId).collection("joinRequests").document(uid)
                .set(payload)
                .await()

            Result.success("Permintaan akses cek online ke $lineName dikirim. Menunggu persetujuan Admin.")
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun approveJoinRequest(
        space: KasSpace,
        request: JoinRequest
    ): Result<Unit> {
        val docPath = "spaces/${space.id}/joinRequests/${request.requesterUid}"
        return try {
            val uid = requireUserId()
            check(space.adminUid == uid) { "Hanya Admin yang dapat menyetujui anggota tim." }

            val updatedMembers = (space.memberUids + request.requesterUid).distinct()
            val spaceRef = db.collection("spaces").document(space.id)

            val emps = spaceRef.collection("employees").whereEqualTo("adminUid", uid).get().await()
            val txs = spaceRef.collection("transactions").whereEqualTo("adminUid", uid).get().await()
            val pays = spaceRef.collection("payments").whereEqualTo("adminUid", uid).get().await()
            val proofs = spaceRef.collection("proofs").whereEqualTo("adminUid", uid).get().await()
            val accounts = spaceRef.collection("userAccounts").whereEqualTo("adminUid", uid).get().await()

            val batch = db.batch()
            batch.update(
                spaceRef.collection("joinRequests").document(request.requesterUid),
                mapOf(
                    "status" to JoinRequestStatus.APPROVED.name,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.update(
                spaceRef,
                mapOf(
                    "memberUids" to updatedMembers,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            emps.documents.forEach { doc ->
                batch.update(doc.reference, mapOf("memberUids" to updatedMembers, "updatedAt" to FieldValue.serverTimestamp()))
            }
            txs.documents.forEach { doc ->
                batch.update(doc.reference, mapOf("memberUids" to updatedMembers, "updatedAt" to FieldValue.serverTimestamp()))
            }
            pays.documents.forEach { doc ->
                batch.update(doc.reference, mapOf("memberUids" to updatedMembers, "updatedAt" to FieldValue.serverTimestamp()))
            }
            proofs.documents.forEach { doc ->
                batch.update(doc.reference, mapOf("memberUids" to updatedMembers, "updatedAt" to FieldValue.serverTimestamp()))
            }
            accounts.documents.forEach { doc ->
                batch.update(doc.reference, mapOf("memberUids" to updatedMembers, "updatedAt" to FieldValue.serverTimestamp()))
            }

            val reqUsername = normalizeUsername(request.username)
            if (isValidUsernameFormat(reqUsername) &&
                !isReservedAdminUsername(reqUsername) &&
                request.passwordHash.length == 64
            ) {
                val usernameTaken = accounts.documents.any {
                    it.getString("username").orEmpty().equals(reqUsername, ignoreCase = true)
                }
                if (!usernameTaken) {
                    batch.set(
                        spaceRef.collection("userAccounts").document(request.requesterUid),
                        mapOf(
                            "adminUid" to uid,
                            "memberUids" to updatedMembers,
                            "ownerUid" to request.requesterUid,
                            "username" to reqUsername,
                            "passwordHash" to request.passwordHash,
                            "nama" to request.nama.trim().take(80),
                            "npk" to request.npk.trim().take(30),
                            "email" to request.email.trim().take(120),
                            "phone" to request.phone.trim().take(30),
                            "createdAt" to FieldValue.serverTimestamp(),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                }
            }

            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun createUserAccount(
        space: KasSpace,
        username: String,
        passwordHash: String,
        nama: String,
        npk: String,
        email: String = "",
        phone: String = ""
    ): Result<UserAccount> {
        var docPath = "spaces/${space.id}/userAccounts"
        return try {
            val uid = requireUserId()
            val cleanUsername = normalizeUsername(username)
            val cleanNama = nama.trim()
            val cleanNpk = npk.trim()
            val resolvedEmail = email.trim().ifBlank { auth.currentUser?.email.orEmpty() }.take(120)
            val cleanPhone = phone.trim().take(30)
            require(isValidUsernameFormat(cleanUsername)) {
                "Username minimal 3 karakter (huruf, angka, titik, _ atau -)."
            }
            require(!isReservedAdminUsername(cleanUsername)) {
                "Username tersebut tidak tersedia untuk akun User."
            }
            require(passwordHash.length == 64) { "Password minimal 4 karakter." }
            require(cleanNama.length in 1..80) { "Nama wajib diisi." }
            require(cleanNpk.length in 1..30) { "Nomor NPK wajib diisi." }

            val existingSnap = db.collection("spaces").document(space.id)
                .collection("userAccounts")
                .whereArrayContains("memberUids", uid)
                .get()
                .await()
            val duplicate = existingSnap.documents.any {
                it.getString("username").orEmpty().equals(cleanUsername, ignoreCase = true)
            }
            require(!duplicate) { "Username '$cleanUsername' sudah dipakai di ruang ini. Pilih username lain." }

            val docRef = db.collection("spaces").document(space.id)
                .collection("userAccounts")
                .document()
            docPath = docRef.path
            val members = (space.memberUids + space.adminUid + uid).distinct()
            docRef.set(
                mapOf(
                    "adminUid" to space.adminUid,
                    "memberUids" to members,
                    "ownerUid" to uid,
                    "username" to cleanUsername,
                    "passwordHash" to passwordHash,
                    "nama" to cleanNama,
                    "npk" to cleanNpk,
                    "email" to resolvedEmail,
                    "phone" to cleanPhone,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()

            Result.success(
                UserAccount(
                    id = docRef.id,
                    adminUid = space.adminUid,
                    memberUids = members,
                    ownerUid = uid,
                    username = cleanUsername,
                    passwordHash = passwordHash,
                    nama = cleanNama,
                    npk = cleanNpk,
                    email = resolvedEmail,
                    phone = cleanPhone
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteUserAccount(space: KasSpace, accountId: String): Result<Unit> {
        val docPath = "spaces/${space.id}/userAccounts/$accountId"
        return try {
            val uid = requireUserId()
            check(space.adminUid == uid) { "Hanya Admin Line 82 yang dapat menghapus akun User." }
            db.collection("spaces").document(space.id).collection("userAccounts").document(accountId)
                .delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    suspend fun rejectJoinRequest(spaceId: String, requesterUid: String): Result<Unit> {
        val docPath = "spaces/$spaceId/joinRequests/$requesterUid"
        return try {
            requireUserId()
            db.collection("spaces").document(spaceId).collection("joinRequests").document(requesterUid)
                .update(
                    mapOf(
                        "status" to JoinRequestStatus.REJECTED.name,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun updatePaymentSettings(
        spaceId: String,
        qrisMerchantName: String,
        qrisPayload: String,
        ewalletDana: String,
        ewalletDanaName: String,
        ewalletOvo: String,
        ewalletGopay: String,
        ewalletShopeePay: String
    ): Result<Unit> {
        val docPath = "spaces/$spaceId"
        return try {
            requireUserId()
            val cleanMerchant = qrisMerchantName.trim().take(80)
            val cleanPayload = qrisPayload.trim().take(512)
            db.collection("spaces").document(spaceId)
                .update(
                    mapOf(
                        "qrisMerchantName" to cleanMerchant,
                        "qrisPayload" to cleanPayload,
                        "ewalletDana" to ewalletDana.trim().take(50),
                        "ewalletDanaName" to ewalletDanaName.trim().take(80),
                        "ewalletOvo" to ewalletOvo.trim().take(50),
                        "ewalletGopay" to ewalletGopay.trim().take(50),
                        "ewalletShopeePay" to ewalletShopeePay.trim().take(50),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun updateAdminPinHash(
        spaceId: String,
        adminPinHash: String
    ): Result<Unit> {
        val docPath = "spaces/$spaceId"
        return try {
            requireUserId()
            db.collection("spaces").document(spaceId)
                .update(
                    mapOf(
                        "adminPinHash" to adminPinHash.trim().take(128),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun addEmployee(
        space: KasSpace,
        nama: String,
        npk: String,
        bagian: String,
        gajiKotor: Long,
        aktif: Boolean = true
    ): Result<Unit> {
        var docPath = "spaces/${space.id}/employees"
        return try {
            val uid = requireUserId()
            check(space.adminUid == uid) { "Hanya Admin Line 82 yang dapat menambah karyawan." }
            val cleanNama = nama.trim()
            val cleanNpk = npk.trim()
            val cleanBagian = bagian.trim()
            require(cleanNama.length in 1..80) { "Nama karyawan harus 1–80 karakter." }
            require(cleanNpk.length in 1..30) { "Nomor NPK harus 1–30 karakter." }
            require(cleanBagian.length <= 50) { "Bagian/shift maksimal 50 karakter." }
            require(gajiKotor in 0L..1_000_000_000L) { "Gaji kotor tidak valid." }

            val docRef = db.collection("spaces").document(space.id).collection("employees").document()
            docPath = docRef.path
            docRef.set(
                mapOf(
                    "adminUid" to uid,
                    "memberUids" to (space.memberUids + uid).distinct(),
                    "nama" to cleanNama,
                    "npk" to cleanNpk,
                    "bagian" to cleanBagian,
                    "gajiKotor" to gajiKotor,
                    "aktif" to aktif,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun updateEmployee(
        space: KasSpace,
        employeeId: String,
        nama: String,
        npk: String,
        bagian: String,
        gajiKotor: Long,
        aktif: Boolean
    ): Result<Unit> {
        val docPath = "spaces/${space.id}/employees/$employeeId"
        return try {
            val uid = requireUserId()
            check(space.adminUid == uid) { "Hanya Admin Line 82 yang dapat mengubah data karyawan." }
            require(employeeId.isNotBlank())
            val cleanNama = nama.trim()
            val cleanNpk = npk.trim()
            val cleanBagian = bagian.trim()
            require(cleanNama.length in 1..80) { "Nama karyawan harus 1–80 karakter." }
            require(cleanNpk.length in 1..30) { "Nomor NPK harus 1–30 karakter." }
            require(cleanBagian.length <= 50) { "Bagian/shift maksimal 50 karakter." }
            require(gajiKotor in 0L..1_000_000_000L) { "Gaji kotor tidak valid." }

            db.collection("spaces").document(space.id).collection("employees").document(employeeId)
                .update(
                    mapOf(
                        "nama" to cleanNama,
                        "npk" to cleanNpk,
                        "bagian" to cleanBagian,
                        "gajiKotor" to gajiKotor,
                        "aktif" to aktif,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteEmployee(space: KasSpace, employeeId: String): Result<Unit> {
        val docPath = "spaces/${space.id}/employees/$employeeId"
        return try {
            val uid = requireUserId()
            check(space.adminUid == uid) { "Hanya Admin Line 82 yang dapat menghapus karyawan." }
            db.collection("spaces").document(space.id).collection("employees").document(employeeId)
                .delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    suspend fun addTransaction(
        space: KasSpace,
        karyawanId: String,
        namaKaryawan: String,
        npkKaryawan: String,
        jenis: TransactionType,
        nominal: Long,
        bulanTahun: String,
        tanggalIso: String,
        keterangan: String
    ): Result<Unit> {
        var docPath = "spaces/${space.id}/transactions"
        return try {
            val uid = requireUserId()
            check(space.adminUid == uid) { "Hanya Admin Line 82 yang dapat mencatat transaksi." }
            val cleanKaryawanId = karyawanId.trim()
            val cleanNama = namaKaryawan.trim()
            val cleanNpk = npkKaryawan.trim()
            val cleanKet = keterangan.trim()
            require(nominal in 1L..1_000_000_000L) { "Nominal transaksi harus lebih dari Rp 0." }
            require(Regex("^[0-9]{4}-[0-9]{2}$").matches(bulanTahun)) { "Format bulan harus YYYY-MM." }
            require(Regex("^[0-9]{4}-[0-9]{2}-[0-9]{2}$").matches(tanggalIso)) { "Format tanggal harus YYYY-MM-DD." }
            if (jenis == TransactionType.POTONGAN_KAS) {
                require(cleanKaryawanId.isNotBlank()) { "Pilih karyawan untuk potongan kas." }
            }

            val docRef = db.collection("spaces").document(space.id).collection("transactions").document()
            docPath = docRef.path
            docRef.set(
                mapOf(
                    "adminUid" to uid,
                    "memberUids" to (space.memberUids + uid).distinct(),
                    "karyawanId" to cleanKaryawanId,
                    "namaKaryawan" to cleanNama,
                    "npkKaryawan" to cleanNpk,
                    "jenis" to jenis.name,
                    "nominal" to nominal,
                    "bulanTahun" to bulanTahun,
                    "tanggalIso" to tanggalIso,
                    "keterangan" to cleanKet,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun updateTransaction(
        space: KasSpace,
        transactionId: String,
        karyawanId: String,
        namaKaryawan: String,
        npkKaryawan: String,
        jenis: TransactionType,
        nominal: Long,
        bulanTahun: String,
        tanggalIso: String,
        keterangan: String
    ): Result<Unit> {
        val docPath = "spaces/${space.id}/transactions/$transactionId"
        return try {
            val uid = requireUserId()
            check(space.adminUid == uid) { "Hanya Admin Line 82 yang dapat mengubah transaksi." }
            val cleanKaryawanId = karyawanId.trim()
            require(nominal in 1L..1_000_000_000L) { "Nominal transaksi harus lebih dari Rp 0." }
            require(Regex("^[0-9]{4}-[0-9]{2}$").matches(bulanTahun)) { "Format bulan harus YYYY-MM." }
            require(Regex("^[0-9]{4}-[0-9]{2}-[0-9]{2}$").matches(tanggalIso)) { "Format tanggal harus YYYY-MM-DD." }
            if (jenis == TransactionType.POTONGAN_KAS) {
                require(cleanKaryawanId.isNotBlank()) { "Pilih karyawan untuk potongan kas." }
            }

            db.collection("spaces").document(space.id).collection("transactions").document(transactionId)
                .update(
                    mapOf(
                        "karyawanId" to cleanKaryawanId,
                        "namaKaryawan" to namaKaryawan.trim(),
                        "npkKaryawan" to npkKaryawan.trim(),
                        "jenis" to jenis.name,
                        "nominal" to nominal,
                        "bulanTahun" to bulanTahun,
                        "tanggalIso" to tanggalIso,
                        "keterangan" to keterangan.trim(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteTransaction(space: KasSpace, transactionId: String): Result<Unit> {
        val docPath = "spaces/${space.id}/transactions/$transactionId"
        return try {
            val uid = requireUserId()
            check(space.adminUid == uid) { "Hanya Admin Line 82 yang dapat menghapus transaksi." }
            db.collection("spaces").document(space.id).collection("transactions").document(transactionId)
                .delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    suspend fun submitPayment(
        space: KasSpace,
        karyawanId: String,
        namaKaryawan: String,
        npkKaryawan: String,
        metode: PaymentMethod,
        nominal: Long,
        bulanTahun: String,
        tanggalIso: String,
        referensi: String
    ): Result<Unit> {
        var docPath = "spaces/${space.id}/payments"
        return try {
            val uid = requireUserId()
            val cleanNama = namaKaryawan.trim()
            val cleanNpk = npkKaryawan.trim()
            require(cleanNama.length in 1..80) { "Nama karyawan wajib diisi." }
            require(cleanNpk.length in 1..30) { "Nomor NPK wajib diisi." }
            require(nominal in 1L..1_000_000_000L) { "Nominal pembayaran harus lebih dari Rp 0." }
            require(Regex("^[0-9]{4}-[0-9]{2}$").matches(bulanTahun)) { "Format bulan harus YYYY-MM." }
            require(Regex("^[0-9]{4}-[0-9]{2}-[0-9]{2}$").matches(tanggalIso)) { "Format tanggal harus YYYY-MM-DD." }

            val docRef = db.collection("spaces").document(space.id).collection("payments").document()
            docPath = docRef.path
            docRef.set(
                mapOf(
                    "adminUid" to space.adminUid,
                    "memberUids" to (space.memberUids + space.adminUid + uid).distinct(),
                    "payerUid" to uid,
                    "karyawanId" to karyawanId.trim(),
                    "namaKaryawan" to cleanNama,
                    "npkKaryawan" to cleanNpk,
                    "metode" to metode.name,
                    "nominal" to nominal,
                    "bulanTahun" to bulanTahun,
                    "tanggalIso" to tanggalIso,
                    "referensi" to referensi.trim().take(120),
                    "status" to PaymentStatus.MENUNGGU_VERIFIKASI.name,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun approvePaymentAndRecordKas(
        space: KasSpace,
        payment: CashPayment,
        recordAsTransactionType: TransactionType
    ): Result<Unit> {
        val docPath = "spaces/${space.id}/payments/${payment.id}"
        return try {
            val uid = requireUserId()
            check(space.adminUid == uid) { "Hanya Admin yang dapat memverifikasi pembayaran." }

            val spaceRef = db.collection("spaces").document(space.id)
            val paymentRef = spaceRef.collection("payments").document(payment.id)
            val txRef = spaceRef.collection("transactions").document()
            val txType = if (recordAsTransactionType == TransactionType.POTONGAN_KAS && payment.karyawanId.isBlank()) {
                TransactionType.KAS_MASUK
            } else {
                recordAsTransactionType
            }

            val batch = db.batch()
            batch.update(
                paymentRef,
                mapOf(
                    "status" to PaymentStatus.DISETUJUI.name,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.set(
                txRef,
                mapOf(
                    "adminUid" to uid,
                    "memberUids" to (space.memberUids + uid).distinct(),
                    "karyawanId" to payment.karyawanId,
                    "namaKaryawan" to payment.namaKaryawan,
                    "npkKaryawan" to payment.npkKaryawan,
                    "jenis" to txType.name,
                    "nominal" to payment.nominal,
                    "bulanTahun" to payment.bulanTahun,
                    "tanggalIso" to payment.tanggalIso,
                    "keterangan" to buildString {
                        append("Bayar via ${payment.methodEnum.label}")
                        if (payment.referensi.isNotBlank()) append(" (${payment.referensi})")
                    }.take(200),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun rejectPayment(space: KasSpace, paymentId: String): Result<Unit> {
        val docPath = "spaces/${space.id}/payments/$paymentId"
        return try {
            val uid = requireUserId()
            check(space.adminUid == uid) { "Hanya Admin yang dapat menolak pembayaran." }
            db.collection("spaces").document(space.id).collection("payments").document(paymentId)
                .update(
                    mapOf(
                        "status" to PaymentStatus.DITOLAK.name,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun addProof(
        space: KasSpace,
        uploaderName: String,
        karyawanId: String,
        namaKaryawan: String,
        npkKaryawan: String,
        kategori: ProofCategory,
        nominal: Long,
        bulanTahun: String,
        tanggalIso: String,
        catatan: String,
        linkedTransactionId: String,
        photoBase64: String
    ): Result<Unit> {
        var docPath = "spaces/${space.id}/proofs"
        return try {
            val uid = requireUserId()
            val isAdmin = space.adminUid == uid
            if (!isAdmin && kategori.adminOnly) {
                throw IllegalStateException("Hanya Admin yang dapat mengunggah kategori ${kategori.label}.")
            }
            require(nominal in 0L..1_000_000_000L) { "Nominal bukti transaksi tidak valid." }
            require(Regex("^[0-9]{4}-[0-9]{2}$").matches(bulanTahun)) { "Format bulan harus YYYY-MM." }
            require(Regex("^[0-9]{4}-[0-9]{2}-[0-9]{2}$").matches(tanggalIso)) { "Format tanggal harus YYYY-MM-DD." }
            require(photoBase64.length in 16..350_000) { "Foto bukti transaksi tidak valid atau terlalu besar." }

            val resolvedUploaderName = uploaderName.trim()
                .ifBlank { auth.currentUser?.displayName ?: auth.currentUser?.email ?: "Anggota Line 82" }
                .take(80)

            val docRef = db.collection("spaces").document(space.id).collection("proofs").document()
            docPath = docRef.path
            docRef.set(
                mapOf(
                    "adminUid" to space.adminUid,
                    "memberUids" to (space.memberUids + space.adminUid + uid).distinct(),
                    "uploaderUid" to uid,
                    "uploaderName" to resolvedUploaderName,
                    "karyawanId" to karyawanId.trim().take(128),
                    "namaKaryawan" to namaKaryawan.trim().take(80),
                    "npkKaryawan" to npkKaryawan.trim().take(30),
                    "kategori" to kategori.name,
                    "nominal" to nominal,
                    "bulanTahun" to bulanTahun,
                    "tanggalIso" to tanggalIso,
                    "catatan" to catatan.trim().take(200),
                    "linkedTransactionId" to linkedTransactionId.trim().take(128),
                    "photoBase64" to photoBase64,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteProof(space: KasSpace, proof: TransactionProof): Result<Unit> {
        val docPath = "spaces/${space.id}/proofs/${proof.id}"
        return try {
            val uid = requireUserId()
            check(space.adminUid == uid || proof.uploaderUid == uid) {
                "Anda hanya dapat menghapus bukti foto yang Anda unggah sendiri."
            }
            db.collection("spaces").document(space.id).collection("proofs").document(proof.id)
                .delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }
}
