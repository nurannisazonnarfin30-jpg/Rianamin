package com.example.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp
import java.nio.charset.StandardCharsets
import java.security.MessageDigest
import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

enum class UserRole(val label: String) {
    ADMIN("Admin / Bendahara"),
    USER("User (Cek Online)")
}

enum class TransactionType(val label: String, val shortLabel: String) {
    POTONGAN_KAS("Potongan Kas", "Potongan"),
    KAS_MASUK("Kas Masuk", "Masuk"),
    KAS_KELUAR("Kas Keluar", "Keluar");

    companion object {
        fun fromRaw(raw: String?): TransactionType =
            entries.firstOrNull { it.name == raw } ?: POTONGAN_KAS
    }
}

enum class PaymentMethod(val label: String, val schemeUriPrefix: String?) {
    QRIS("QRIS", null),
    DANA("DANA", "dana://"),
    OVO("OVO", "ovo://"),
    GOPAY("GoPay", "gojek://"),
    SHOPEEPAY("ShopeePay", "shopeeid://");

    companion object {
        fun fromRaw(raw: String?): PaymentMethod =
            entries.firstOrNull { it.name == raw } ?: QRIS
    }
}

enum class PaymentStatus(val label: String) {
    MENUNGGU_VERIFIKASI("Menunggu Verifikasi"),
    DISETUJUI("Disetujui"),
    DITOLAK("Ditolak");

    companion object {
        fun fromRaw(raw: String?): PaymentStatus =
            entries.firstOrNull { it.name == raw } ?: MENUNGGU_VERIFIKASI
    }
}

enum class JoinRequestStatus(val label: String) {
    PENDING("Menunggu"),
    APPROVED("Disetujui"),
    REJECTED("Ditolak");

    companion object {
        fun fromRaw(raw: String?): JoinRequestStatus =
            entries.firstOrNull { it.name == raw } ?: PENDING
    }
}

@Keep
@IgnoreExtraProperties
data class KasSpace(
    @DocumentId val id: String = "",
    val adminUid: String = "",
    val adminEmail: String = "",
    val spaceCode: String = "",
    val namaLine: String = "Line 82",
    val memberUids: List<String> = emptyList(),
    val qrisMerchantName: String = "KAS LINE 82",
    val qrisPayload: String = "00020101021126570011ID.CO.QRIS.WWW01189360091438200820820210LINE82KAS5204549953033605802ID5911KAS LINE 826007JAKARTA6304A1B2",
    val ewalletDana: String = DEFAULT_DANA_NUMBER,
    val ewalletDanaName: String = DEFAULT_DANA_NAME,
    val ewalletOvo: String = "",
    val ewalletGopay: String = "",
    val ewalletShopeePay: String = "",
    val adminPinHash: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun effectiveDanaNumber(): String = ewalletDana.ifBlank { DEFAULT_DANA_NUMBER }
    fun effectiveDanaName(): String = ewalletDanaName.ifBlank { DEFAULT_DANA_NAME }

    fun accountFor(method: PaymentMethod): String = when (method) {
        PaymentMethod.QRIS -> qrisPayload
        PaymentMethod.DANA -> effectiveDanaNumber()
        PaymentMethod.OVO -> ewalletOvo
        PaymentMethod.GOPAY -> ewalletGopay
        PaymentMethod.SHOPEEPAY -> ewalletShopeePay
    }

    companion object {
        const val DEFAULT_DANA_NUMBER = "085166437431"
        const val DEFAULT_DANA_NAME = "Rian Amin Arrozak"
    }
}

const val ADMIN_USERNAME_HASH = "0c22d09380abbbc4260299325d1780ca9b70b37b5e2855415137da569c42ae04"
const val ADMIN_CREDENTIAL_HASH = "db1dcc478d99091e84abfe67eb07c3e3f6c9a5bb69535832646173c0fc7e3cd9"

private val USERNAME_REGEX = Regex("^[a-zA-Z0-9._\\-]{3,40}$")

fun normalizeUsername(username: String): String =
    username.trim().lowercase(Locale.ROOT)

fun isValidUsernameFormat(username: String): Boolean =
    USERNAME_REGEX.matches(username.trim())

private fun sha256Hex(raw: String): String {
    val digest = MessageDigest.getInstance("SHA-256")
        .digest(raw.toByteArray(StandardCharsets.UTF_8))
    return digest.joinToString("") { "%02x".format(it) }
}

fun isReservedAdminUsername(username: String): Boolean {
    val clean = normalizeUsername(username)
    return clean.isNotEmpty() && sha256Hex(clean) == ADMIN_USERNAME_HASH
}

fun hashUserCredential(username: String, password: String): String {
    val cleanUser = normalizeUsername(username)
    if (cleanUser.isEmpty() || password.isEmpty()) return ""
    return sha256Hex("$cleanUser:$password")
}

fun verifyAdminCredentials(username: String, password: String): Boolean {
    if (username.isBlank() || password.isEmpty()) return false
    return hashUserCredential(username, password) == ADMIN_CREDENTIAL_HASH
}

fun hashAdminPin(spaceCode: String, pin: String): String {
    val cleanPin = pin.trim()
    if (cleanPin.isEmpty()) return ""
    val cleanCode = spaceCode.trim().uppercase(Locale.ROOT)
    return sha256Hex("$cleanCode:$cleanPin")
}

fun normalizePhoneNumber(raw: String): String {
    val digits = raw.filter { it.isDigit() }
    return when {
        digits.startsWith("62") -> "0" + digits.drop(2)
        else -> digits
    }
}

sealed interface PendingAuthAction {
    data class Login(
        val identifier: String,
        val password: String
    ) : PendingAuthAction

    data class Register(
        val spaceCode: String,
        val nama: String,
        val npk: String,
        val username: String,
        val password: String,
        val gmail: String,
        val phone: String
    ) : PendingAuthAction
}

object DeveloperInfo {
    const val NAME = "Rian Amin Arrozak"
    const val WHATSAPP_DISPLAY = "085166437431"
    const val WHATSAPP_E164 = "6285166437431"
}

@Keep
@IgnoreExtraProperties
data class JoinRequest(
    @DocumentId val id: String = "",
    val spaceId: String = "",
    val adminUid: String = "",
    val requesterUid: String = "",
    val email: String = "",
    val phone: String = "",
    val nama: String = "",
    val npk: String = "",
    val username: String = "",
    val passwordHash: String = "",
    val status: String = JoinRequestStatus.PENDING.name,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val statusEnum: JoinRequestStatus
        get() = JoinRequestStatus.fromRaw(status)
}

@Keep
@IgnoreExtraProperties
data class UserAccount(
    @DocumentId val id: String = "",
    val adminUid: String = "",
    val memberUids: List<String> = emptyList(),
    val ownerUid: String = "",
    val username: String = "",
    val passwordHash: String = "",
    val nama: String = "",
    val npk: String = "",
    val email: String = "",
    val phone: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class Employee(
    @DocumentId val id: String = "",
    val adminUid: String = "",
    val memberUids: List<String> = emptyList(),
    val nama: String = "",
    val npk: String = "",
    val bagian: String = "",
    val gajiKotor: Long = 0L,
    val aktif: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class CashTransaction(
    @DocumentId val id: String = "",
    val adminUid: String = "",
    val memberUids: List<String> = emptyList(),
    val karyawanId: String = "",
    val namaKaryawan: String = "",
    val npkKaryawan: String = "",
    val jenis: String = TransactionType.POTONGAN_KAS.name,
    val nominal: Long = 0L,
    val bulanTahun: String = "",
    val tanggalIso: String = "",
    val keterangan: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val typeEnum: TransactionType
        get() = TransactionType.fromRaw(jenis)
}

@Keep
@IgnoreExtraProperties
data class CashPayment(
    @DocumentId val id: String = "",
    val adminUid: String = "",
    val memberUids: List<String> = emptyList(),
    val payerUid: String = "",
    val karyawanId: String = "",
    val namaKaryawan: String = "",
    val npkKaryawan: String = "",
    val metode: String = PaymentMethod.QRIS.name,
    val nominal: Long = 0L,
    val bulanTahun: String = "",
    val tanggalIso: String = "",
    val referensi: String = "",
    val status: String = PaymentStatus.MENUNGGU_VERIFIKASI.name,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val methodEnum: PaymentMethod
        get() = PaymentMethod.fromRaw(metode)
    val statusEnum: PaymentStatus
        get() = PaymentStatus.fromRaw(status)
}

enum class ProofCategory(val label: String, val adminOnly: Boolean) {
    TRANSAKSI_KAS("Transaksi Kas", true),
    PEMBAYARAN_DANA("Bukti DANA", false),
    PEMBAYARAN_QRIS("Bukti QRIS", false),
    NOTA_PENGELUARAN("Nota Pengeluaran", true);

    companion object {
        fun fromRaw(raw: String?): ProofCategory =
            entries.firstOrNull { it.name == raw } ?: TRANSAKSI_KAS
    }
}

@Keep
@IgnoreExtraProperties
data class TransactionProof(
    @DocumentId val id: String = "",
    val adminUid: String = "",
    val memberUids: List<String> = emptyList(),
    val uploaderUid: String = "",
    val uploaderName: String = "",
    val karyawanId: String = "",
    val namaKaryawan: String = "",
    val npkKaryawan: String = "",
    val kategori: String = ProofCategory.TRANSAKSI_KAS.name,
    val nominal: Long = 0L,
    val bulanTahun: String = "",
    val tanggalIso: String = "",
    val catatan: String = "",
    val linkedTransactionId: String = "",
    val photoBase64: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val categoryEnum: ProofCategory
        get() = ProofCategory.fromRaw(kategori)
}

data class MonthlyEmployeeRecap(
    val employeeId: String,
    val nama: String,
    val npk: String,
    val bagian: String,
    val aktif: Boolean,
    val gajiKotor: Long,
    val totalPotonganKas: Long,
    val totalKasMasuk: Long,
    val totalKasTerkumpulBulanIni: Long,
    val totalKasTerkumpulKumulatif: Long,
    val jumlahPotongan: Int,
    val jumlahSetoran: Int,
    val sisaGajiBersih: Long
)

data class KasDashboardSummary(
    val saldoKasKeseluruhan: Long,
    val totalKasMasukKeseluruhan: Long,
    val totalKasTerkumpulBulanIni: Long,
    val totalPotonganBulanIni: Long,
    val totalKasMasukBulanIni: Long,
    val totalKasKeluarBulanIni: Long,
    val jumlahKaryawanAktif: Int,
    val totalGajiKotorBulanIni: Long,
    val totalSisaGajiBersihBulanIni: Long,
    val pendingPaymentCount: Int = 0
)

fun computeMonthlyRecap(
    employees: List<Employee>,
    transactions: List<CashTransaction>,
    bulanTahun: String
): List<MonthlyEmployeeRecap> {
    val monthTransactions = transactions.filter { it.bulanTahun == bulanTahun }
    val txByEmployeeId = monthTransactions.filter { it.karyawanId.isNotBlank() }.groupBy { it.karyawanId }
    val txByNpkFallback = monthTransactions.filter { it.karyawanId.isBlank() && it.npkKaryawan.isNotBlank() }
        .groupBy { it.npkKaryawan.trim().uppercase(Locale.ROOT) }

    val allByEmployeeId = transactions.filter { it.karyawanId.isNotBlank() }.groupBy { it.karyawanId }
    val allByNpkFallback = transactions.filter { it.karyawanId.isBlank() && it.npkKaryawan.isNotBlank() }
        .groupBy { it.npkKaryawan.trim().uppercase(Locale.ROOT) }

    return employees
        .sortedWith(compareByDescending<Employee> { it.aktif }.thenBy { it.nama.lowercase(Locale.ROOT) })
        .map { emp ->
            val npkKey = emp.npk.trim().uppercase(Locale.ROOT)
            val linkedTx = (txByEmployeeId[emp.id].orEmpty() +
                txByNpkFallback[npkKey].orEmpty())
                .distinctBy { it.id }

            val allLinkedTx = (allByEmployeeId[emp.id].orEmpty() +
                allByNpkFallback[npkKey].orEmpty())
                .distinctBy { it.id }

            val potonganList = linkedTx.filter { it.typeEnum == TransactionType.POTONGAN_KAS }
            val masukList = linkedTx.filter { it.typeEnum == TransactionType.KAS_MASUK }

            val totalPotongan = potonganList.sumOf { it.nominal }
            val totalMasuk = masukList.sumOf { it.nominal }
            val terkumpulBulanIni = totalPotongan + totalMasuk
            val terkumpulKumulatif = allLinkedTx
                .filter { it.typeEnum == TransactionType.POTONGAN_KAS || it.typeEnum == TransactionType.KAS_MASUK }
                .sumOf { it.nominal }
            val sisaGaji = emp.gajiKotor - totalPotongan

            MonthlyEmployeeRecap(
                employeeId = emp.id,
                nama = emp.nama,
                npk = emp.npk,
                bagian = emp.bagian,
                aktif = emp.aktif,
                gajiKotor = emp.gajiKotor,
                totalPotonganKas = totalPotongan,
                totalKasMasuk = totalMasuk,
                totalKasTerkumpulBulanIni = terkumpulBulanIni,
                totalKasTerkumpulKumulatif = terkumpulKumulatif,
                jumlahPotongan = potonganList.size,
                jumlahSetoran = potonganList.size + masukList.size,
                sisaGajiBersih = sisaGaji
            )
        }
}

fun computeDashboardSummary(
    employees: List<Employee>,
    transactions: List<CashTransaction>,
    monthlyRecaps: List<MonthlyEmployeeRecap>,
    bulanTahun: String,
    payments: List<CashPayment> = emptyList()
): KasDashboardSummary {
    var totalInflow = 0L
    var totalOutflow = 0L
    transactions.forEach { tx ->
        when (tx.typeEnum) {
            TransactionType.POTONGAN_KAS, TransactionType.KAS_MASUK -> totalInflow += tx.nominal
            TransactionType.KAS_KELUAR -> totalOutflow += tx.nominal
        }
    }

    val monthTx = transactions.filter { it.bulanTahun == bulanTahun }
    val monthPotongan = monthTx.filter { it.typeEnum == TransactionType.POTONGAN_KAS }.sumOf { it.nominal }
    val monthMasuk = monthTx.filter { it.typeEnum == TransactionType.KAS_MASUK }.sumOf { it.nominal }
    val monthKeluar = monthTx.filter { it.typeEnum == TransactionType.KAS_KELUAR }.sumOf { it.nominal }
    val activeRecaps = monthlyRecaps.filter { it.aktif || it.totalKasTerkumpulBulanIni > 0L }

    return KasDashboardSummary(
        saldoKasKeseluruhan = totalInflow - totalOutflow,
        totalKasMasukKeseluruhan = totalInflow,
        totalKasTerkumpulBulanIni = monthPotongan + monthMasuk,
        totalPotonganBulanIni = monthPotongan,
        totalKasMasukBulanIni = monthMasuk,
        totalKasKeluarBulanIni = monthKeluar,
        jumlahKaryawanAktif = employees.count { it.aktif },
        totalGajiKotorBulanIni = activeRecaps.sumOf { it.gajiKotor },
        totalSisaGajiBersihBulanIni = activeRecaps.sumOf { it.sisaGajiBersih },
        pendingPaymentCount = payments.count { it.statusEnum == PaymentStatus.MENUNGGU_VERIFIKASI }
    )
}

private val rupiahLocale = Locale.forLanguageTag("id-ID")

fun formatRupiah(amount: Long): String {
    val formatter = NumberFormat.getNumberInstance(rupiahLocale)
    val prefix = if (amount < 0) "-Rp " else "Rp "
    return prefix + formatter.format(kotlin.math.abs(amount))
}

fun currentMonthYear(): String = SimpleDateFormat("yyyy-MM", Locale.US).format(Date())

fun currentDateIso(): String = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())

fun shiftMonthYear(bulanTahun: String, deltaMonths: Int): String {
    val sdf = SimpleDateFormat("yyyy-MM", Locale.US)
    val cal = Calendar.getInstance()
    cal.time = runCatching { sdf.parse(bulanTahun) }.getOrNull() ?: Date()
    cal.add(Calendar.MONTH, deltaMonths)
    return sdf.format(cal.time)
}

fun formatMonthLabel(bulanTahun: String): String {
    val input = SimpleDateFormat("yyyy-MM", Locale.US)
    val date = runCatching { input.parse(bulanTahun) }.getOrNull() ?: return bulanTahun
    val output = SimpleDateFormat("MMMM yyyy", Locale.forLanguageTag("id-ID"))
    return output.format(date).replaceFirstChar {
        if (it.isLowerCase()) it.titlecase(Locale.forLanguageTag("id-ID")) else it.toString()
    }
}

fun formatShortMonthLabel(bulanTahun: String): String {
    val input = SimpleDateFormat("yyyy-MM", Locale.US)
    val date = runCatching { input.parse(bulanTahun) }.getOrNull() ?: return bulanTahun
    val output = SimpleDateFormat("MMM", Locale.forLanguageTag("id-ID"))
    return output.format(date).replaceFirstChar {
        if (it.isLowerCase()) it.titlecase(Locale.forLanguageTag("id-ID")) else it.toString()
    }
}

data class MonthlyCashFlowPoint(
    val bulanTahun: String,
    val shortLabel: String,
    val kasMasukTotal: Long,
    val potonganKas: Long,
    val kasMasukLain: Long,
    val kasKeluar: Long
) {
    val selisih: Long get() = kasMasukTotal - kasKeluar
}

fun computeMonthlyCashFlowSeries(
    transactions: List<CashTransaction>,
    endMonth: String,
    monthCount: Int = 6
): List<MonthlyCashFlowPoint> {
    val count = monthCount.coerceIn(1, 12)
    val grouped = transactions.groupBy { it.bulanTahun }
    return (-(count - 1)..0).map { offset ->
        val monthKey = shiftMonthYear(endMonth, offset)
        val monthTxs = grouped[monthKey].orEmpty()
        val potongan = monthTxs.filter { it.typeEnum == TransactionType.POTONGAN_KAS }.sumOf { it.nominal }
        val masukLain = monthTxs.filter { it.typeEnum == TransactionType.KAS_MASUK }.sumOf { it.nominal }
        val keluar = monthTxs.filter { it.typeEnum == TransactionType.KAS_KELUAR }.sumOf { it.nominal }
        MonthlyCashFlowPoint(
            bulanTahun = monthKey,
            shortLabel = formatShortMonthLabel(monthKey),
            kasMasukTotal = potongan + masukLain,
            potonganKas = potongan,
            kasMasukLain = masukLain,
            kasKeluar = keluar
        )
    }
}
