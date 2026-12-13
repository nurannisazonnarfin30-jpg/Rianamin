package com.example

import com.example.export.KasExporter
import com.example.model.CashTransaction
import com.example.model.DeveloperInfo
import com.example.model.Employee
import com.example.model.KasSpace
import com.example.model.ProofCategory
import com.example.model.TransactionType
import com.example.model.computeDashboardSummary
import com.example.model.computeMonthlyCashFlowSeries
import com.example.model.computeMonthlyRecap
import com.example.model.hashAdminPin
import com.example.model.hashUserCredential
import com.example.model.isReservedAdminUsername
import com.example.model.isValidUsernameFormat
import com.example.model.normalizePhoneNumber
import com.example.model.verifyAdminCredentials
import com.example.util.AppShareHelper
import com.example.util.QrCodeGenerator
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayInputStream
import java.nio.charset.StandardCharsets
import java.util.zip.ZipInputStream

class KasRecapAndExportTest {

    private val employees = listOf(
        Employee(
            id = "emp_1",
            adminUid = "admin_1",
            memberUids = listOf("admin_1", "user_1"),
            nama = "Budi Santoso",
            npk = "820101",
            bagian = "Shift A",
            gajiKotor = 0L,
            aktif = true
        ),
        Employee(
            id = "emp_2",
            adminUid = "admin_1",
            memberUids = listOf("admin_1", "user_1"),
            nama = "Siti Aminah",
            npk = "820102",
            bagian = "Shift B",
            gajiKotor = 0L,
            aktif = true
        )
    )

    private val transactions = listOf(
        CashTransaction(
            id = "tx_1",
            adminUid = "admin_1",
            memberUids = listOf("admin_1", "user_1"),
            karyawanId = "emp_1",
            namaKaryawan = "Budi Santoso",
            npkKaryawan = "820101",
            jenis = TransactionType.POTONGAN_KAS.name,
            nominal = 50_000L,
            bulanTahun = "2026-12",
            tanggalIso = "2026-12-05",
            keterangan = "Kas mingguan 1"
        ),
        CashTransaction(
            id = "tx_2",
            adminUid = "admin_1",
            memberUids = listOf("admin_1", "user_1"),
            karyawanId = "emp_1",
            namaKaryawan = "Budi Santoso",
            npkKaryawan = "820101",
            jenis = TransactionType.KAS_MASUK.name,
            nominal = 75_000L,
            bulanTahun = "2026-12",
            tanggalIso = "2026-12-12",
            keterangan = "Setoran kas tambahan"
        ),
        CashTransaction(
            id = "tx_3",
            adminUid = "admin_1",
            memberUids = listOf("admin_1", "user_1"),
            karyawanId = "emp_2",
            namaKaryawan = "Siti Aminah",
            npkKaryawan = "820102",
            jenis = TransactionType.POTONGAN_KAS.name,
            nominal = 100_000L,
            bulanTahun = "2026-11",
            tanggalIso = "2026-11-20",
            keterangan = "Kas Nov"
        ),
        CashTransaction(
            id = "tx_4",
            adminUid = "admin_1",
            memberUids = listOf("admin_1", "user_1"),
            karyawanId = "",
            namaKaryawan = "",
            npkKaryawan = "",
            jenis = TransactionType.KAS_KELUAR.name,
            nominal = 30_000L,
            bulanTahun = "2026-12",
            tanggalIso = "2026-12-13",
            keterangan = "Konsumsi Line 82"
        )
    )

    @Test
    fun `monthly recap calculates collected kas bulanan and kumulatif per NPK`() {
        val recaps = computeMonthlyRecap(employees, transactions, "2026-12")
        assertEquals(2, recaps.size)

        val budi = recaps.first { it.npk == "820101" }
        assertEquals("Budi Santoso", budi.nama)
        assertEquals(50_000L, budi.totalPotonganKas)
        assertEquals(75_000L, budi.totalKasMasuk)
        assertEquals(125_000L, budi.totalKasTerkumpulBulanIni)
        assertEquals(125_000L, budi.totalKasTerkumpulKumulatif)
        assertEquals(2, budi.jumlahSetoran)

        val siti = recaps.first { it.npk == "820102" }
        assertEquals(0L, siti.totalPotonganKas)
        assertEquals(0L, siti.totalKasTerkumpulBulanIni)
        assertEquals(100_000L, siti.totalKasTerkumpulKumulatif)

        val summary = computeDashboardSummary(employees, transactions, recaps, "2026-12")
        assertEquals(195_000L, summary.saldoKasKeseluruhan)
        assertEquals(225_000L, summary.totalKasMasukKeseluruhan)
        assertEquals(125_000L, summary.totalKasTerkumpulBulanIni)
        assertEquals(50_000L, summary.totalPotonganBulanIni)
        assertEquals(75_000L, summary.totalKasMasukBulanIni)
        assertEquals(30_000L, summary.totalKasKeluarBulanIni)
    }

    @Test
    fun `csv and xlsx exports include employee names, NPKs, and collected kas totals`() {
        val recaps = computeMonthlyRecap(employees, transactions, "2026-12")
        val csv = String(
            KasExporter.buildCsvBytes("2026-12", recaps, transactions, includeAllMonths = false),
            StandardCharsets.UTF_8
        )
        assertTrue(csv.contains("Budi Santoso"))
        assertTrue(csv.contains("820101"))
        assertTrue(csv.contains("125000"))
        assertTrue(csv.contains("100000"))

        val xlsxBytes = KasExporter.buildXlsxBytes("2026-12", recaps, transactions, includeAllMonths = false)
        assertEquals('P'.code.toByte(), xlsxBytes[0])
        assertEquals('K'.code.toByte(), xlsxBytes[1])

        val entries = mutableMapOf<String, String>()
        ZipInputStream(ByteArrayInputStream(xlsxBytes)).use { zis ->
            var entry = zis.nextEntry
            while (entry != null) {
                entries[entry.name] = String(zis.readBytes(), StandardCharsets.UTF_8)
                entry = zis.nextEntry
            }
        }
        assertTrue(entries.containsKey("xl/workbook.xml"))
        assertTrue(entries.containsKey("xl/worksheets/sheet1.xml"))
        assertTrue(entries.containsKey("xl/worksheets/sheet2.xml"))
        val workbook = entries["xl/workbook.xml"].orEmpty()
        assertTrue(workbook.contains("Rekap Kas Terkumpul"))
        val sheet1 = entries["xl/worksheets/sheet1.xml"].orEmpty()
        assertTrue(sheet1.contains("Budi Santoso"))
        assertTrue(sheet1.contains("820101"))
        assertTrue(sheet1.contains("125000"))
    }

    @Test
    fun `qris payload encodes into valid QR matrix with finder patterns`() {
        val qrisPayload = "00020101021126570011ID.CO.QRIS.WWW01189360091438200820820210LINE82KAS5204549953033605802ID5911KAS LINE 826007JAKARTA6304A1B2"
        val matrix = QrCodeGenerator.encodeMatrix(qrisPayload)
        val n = matrix.size
        assertTrue(n >= 21 && (n - 21) % 4 == 0)
        assertEquals(n, matrix[0].size)

        assertTrue(matrix[0][0])
        assertTrue(matrix[0][6])
        assertTrue(matrix[6][0])
        assertTrue(matrix[3][3])
        assertTrue(!matrix[0][7])
        assertTrue(!matrix[7][0])
        assertTrue(matrix[0][n - 1])
        assertTrue(matrix[n - 1][0])
    }

    @Test
    fun `cashflow series aggregates monthly masuk and keluar for chart`() {
        val series = computeMonthlyCashFlowSeries(transactions, endMonth = "2026-12", monthCount = 6)
        assertEquals(6, series.size)

        val nov = series.first { it.bulanTahun == "2026-11" }
        assertEquals(100_000L, nov.kasMasukTotal)
        assertEquals(0L, nov.kasKeluar)
        assertEquals(100_000L, nov.selisih)

        val dec = series.first { it.bulanTahun == "2026-12" }
        assertEquals(125_000L, dec.kasMasukTotal)
        assertEquals(30_000L, dec.kasKeluar)
        assertEquals(95_000L, dec.selisih)
    }

    @Test
    fun `admin credentials, user hashing, and proof categories validate properly`() {
        val space = KasSpace(spaceCode = "LINE82")
        assertEquals("085166437431", space.effectiveDanaNumber())
        assertEquals("Rian Amin Arrozak", space.effectiveDanaName())

        assertTrue(verifyAdminCredentials("Rianamin", "Pasmada23"))
        assertTrue(verifyAdminCredentials(" rianamin ", "Pasmada23"))
        assertFalse(verifyAdminCredentials("Rianamin", "pasmada23"))
        assertFalse(verifyAdminCredentials("userbiasa", "Pasmada23"))

        assertTrue(isReservedAdminUsername("Rianamin"))
        assertFalse(isReservedAdminUsername("budi_82"))
        assertTrue(isValidUsernameFormat("budi.line82"))
        assertFalse(isValidUsernameFormat("ab"))

        val u1 = hashUserCredential("Budi_82", "rahasia123")
        val u2 = hashUserCredential("budi_82", "rahasia123")
        val u3 = hashUserCredential("budi_82", "beda456")
        assertEquals(64, u1.length)
        assertEquals(u1, u2)
        assertNotEquals(u1, u3)

        assertTrue(ProofCategory.TRANSAKSI_KAS.adminOnly)
        assertTrue(ProofCategory.NOTA_PENGELUARAN.adminOnly)
        assertFalse(ProofCategory.PEMBAYARAN_DANA.adminOnly)
        assertFalse(ProofCategory.PEMBAYARAN_QRIS.adminOnly)

        val h1 = hashAdminPin("LINE82", "123456")
        assertEquals(64, h1.length)
    }

    @Test
    fun `phone normalization and developer info match expected values`() {
        assertEquals("085166437431", normalizePhoneNumber("085166437431"))
        assertEquals("085166437431", normalizePhoneNumber("+6285166437431"))
        assertEquals("085166437431", normalizePhoneNumber("62 851-6643-7431"))
        assertEquals("Rian Amin Arrozak", DeveloperInfo.NAME)
        assertEquals("085166437431", DeveloperInfo.WHATSAPP_DISPLAY)
        assertEquals("6285166437431", DeveloperInfo.WHATSAPP_E164)
    }

    @Test
    fun `app share helper formats apk filename, size, and invite message`() {
        assertEquals("Kas_Line_82_v1.0.apk", AppShareHelper.defaultApkFileName("1.0"))
        assertEquals("Kas_Line_82_v2.1_beta.apk", AppShareHelper.defaultApkFileName("2.1 beta"))
        assertEquals("Siap dibagikan", AppShareHelper.formatFileSizeMb(0L))
        assertEquals("12.5 MB", AppShareHelper.formatFileSizeMb((12.5 * 1024 * 1024).toLong()))

        val inviteWithCode = AppShareHelper.buildInviteMessage(
            spaceCode = "line82",
            lineName = "Line 82 Jahit",
            versionName = "1.0"
        )
        assertTrue(inviteWithCode.contains("PT. Chutex Internasional Indonesia"))
        assertTrue(inviteWithCode.contains("LINE82"))
        assertTrue(inviteWithCode.contains("Line 82 Jahit"))
        assertTrue(inviteWithCode.contains("085166437431"))
        assertFalse(inviteWithCode.contains("Pasmada23"))
        assertFalse(inviteWithCode.contains("Rianamin"))
    }
}
