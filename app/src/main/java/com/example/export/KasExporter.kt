package com.example.export

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.core.content.FileProvider
import com.example.model.CashTransaction
import com.example.model.MonthlyEmployeeRecap
import com.example.model.TransactionType
import com.example.model.formatMonthLabel
import java.io.ByteArrayOutputStream
import java.io.File
import java.nio.charset.StandardCharsets
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

enum class ExportFormat(val extension: String, val mimeType: String, val label: String) {
    XLSX(
        extension = "xlsx",
        mimeType = "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
        label = "Excel (.xlsx)"
    ),
    CSV(
        extension = "csv",
        mimeType = "text/csv",
        label = "CSV (.csv)"
    )
}

object KasExporter {

    fun defaultFileName(bulanTahun: String, format: ExportFormat, includeAllMonths: Boolean): String {
        val suffix = if (includeAllMonths) "Semua_Periode" else bulanTahun
        return "Rekap_Kas_Line82_${suffix}.${format.extension}"
    }

    fun buildCsvBytes(
        bulanTahun: String,
        recaps: List<MonthlyEmployeeRecap>,
        transactions: List<CashTransaction>,
        includeAllMonths: Boolean
    ): ByteArray {
        val sb = StringBuilder()
        // UTF-8 BOM so Microsoft Excel opens Indonesian characters & columns cleanly
        sb.append('\uFEFF')

        val periodeLabel = if (includeAllMonths) "Semua Periode (Rekap Karyawan: ${formatMonthLabel(bulanTahun)})"
        else formatMonthLabel(bulanTahun)
        val exportedAt = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US).format(Date())

        sb.appendLine(csvRow(listOf("PT. CHUTEX INTERNASIONAL INDONESIA - LAPORAN REKAPITULASI KAS LINE 82")))
        sb.appendLine(csvRow(listOf("Periode", periodeLabel)))
        sb.appendLine(csvRow(listOf("Diekspor Pada", exportedAt)))
        sb.appendLine()

        // Section 1: Rekapitulasi Uang Kas Terkumpul Karyawan (Nama, NPK, Potongan Kas, Kas Masuk, Total Kas Terkumpul)
        sb.appendLine(csvRow(listOf("REKAPITULASI UANG KAS TERKUMPUL KARYAWAN LINE 82")))
        sb.appendLine(
            csvRow(
                listOf(
                    "No",
                    "Nama Karyawan",
                    "No. NPK",
                    "Bagian / Shift",
                    "Status",
                    "Potongan Kas Bln Ini (Rp)",
                    "Kas Masuk Bln Ini (Rp)",
                    "Jumlah Transaksi",
                    "Kas Terkumpul Bln Ini (Rp)",
                    "Kas Terkumpul Kumulatif (Rp)"
                )
            )
        )
        recaps.forEachIndexed { index, r ->
            sb.appendLine(
                csvRow(
                    listOf(
                        (index + 1).toString(),
                        r.nama,
                        r.npk,
                        r.bagian.ifBlank { "-" },
                        if (r.aktif) "Aktif" else "Nonaktif",
                        r.totalPotonganKas.toString(),
                        r.totalKasMasuk.toString(),
                        r.jumlahSetoran.toString(),
                        r.totalKasTerkumpulBulanIni.toString(),
                        r.totalKasTerkumpulKumulatif.toString()
                    )
                )
            )
        }
        sb.appendLine(
            csvRow(
                listOf(
                    "",
                    "TOTAL",
                    "",
                    "",
                    "",
                    recaps.sumOf { it.totalPotonganKas }.toString(),
                    recaps.sumOf { it.totalKasMasuk }.toString(),
                    recaps.sumOf { it.jumlahSetoran }.toString(),
                    recaps.sumOf { it.totalKasTerkumpulBulanIni }.toString(),
                    recaps.sumOf { it.totalKasTerkumpulKumulatif }.toString()
                )
            )
        )
        sb.appendLine()

        // Section 2: Rincian Transaksi Kas
        val filteredTx = if (includeAllMonths) transactions else transactions.filter { it.bulanTahun == bulanTahun }
        val sortedTx = filteredTx.sortedByDescending { it.tanggalIso }
        sb.appendLine(csvRow(listOf("RINCIAN TRANSAKSI KAS LINE 82")))
        sb.appendLine(
            csvRow(
                listOf(
                    "No",
                    "Tanggal",
                    "Periode",
                    "Nama Karyawan",
                    "No. NPK",
                    "Jenis Transaksi",
                    "Nominal (Rp)",
                    "Keterangan"
                )
            )
        )
        sortedTx.forEachIndexed { index, tx ->
            sb.appendLine(
                csvRow(
                    listOf(
                        (index + 1).toString(),
                        tx.tanggalIso,
                        tx.bulanTahun,
                        tx.namaKaryawan.ifBlank { "Kas Umum Line 82" },
                        tx.npkKaryawan.ifBlank { "-" },
                        tx.typeEnum.label,
                        tx.nominal.toString(),
                        tx.keterangan.ifBlank { "-" }
                    )
                )
            )
        }

        val totalPotonganTx = sortedTx.filter { it.typeEnum == TransactionType.POTONGAN_KAS }.sumOf { it.nominal }
        val totalMasukTx = sortedTx.filter { it.typeEnum == TransactionType.KAS_MASUK }.sumOf { it.nominal }
        val totalKeluarTx = sortedTx.filter { it.typeEnum == TransactionType.KAS_KELUAR }.sumOf { it.nominal }
        val saldo = totalPotonganTx + totalMasukTx - totalKeluarTx

        sb.appendLine()
        sb.appendLine(csvRow(listOf("Total Potongan Kas", totalPotonganTx.toString())))
        sb.appendLine(csvRow(listOf("Total Kas Masuk Lainnya", totalMasukTx.toString())))
        sb.appendLine(csvRow(listOf("Total Kas Keluar", totalKeluarTx.toString())))
        sb.appendLine(csvRow(listOf("Saldo Kas Periode", saldo.toString())))

        return sb.toString().toByteArray(StandardCharsets.UTF_8)
    }

    fun buildXlsxBytes(
        bulanTahun: String,
        recaps: List<MonthlyEmployeeRecap>,
        transactions: List<CashTransaction>,
        includeAllMonths: Boolean
    ): ByteArray {
        val baos = ByteArrayOutputStream()
        ZipOutputStream(baos).use { zip ->
            writeZipEntry(zip, "[Content_Types].xml", contentTypesXml())
            writeZipEntry(zip, "_rels/.rels", rootRelsXml())
            writeZipEntry(zip, "xl/workbook.xml", workbookXml())
            writeZipEntry(zip, "xl/_rels/workbook.xml.rels", workbookRelsXml())
            writeZipEntry(zip, "xl/styles.xml", stylesXml())
            writeZipEntry(
                zip,
                "xl/worksheets/sheet1.xml",
                buildRecapSheetXml(bulanTahun, recaps)
            )
            val filteredTx = if (includeAllMonths) transactions else transactions.filter { it.bulanTahun == bulanTahun }
            writeZipEntry(
                zip,
                "xl/worksheets/sheet2.xml",
                buildTransactionSheetXml(bulanTahun, filteredTx.sortedByDescending { it.tanggalIso }, includeAllMonths)
            )
        }
        return baos.toByteArray()
    }

    fun saveToDownloads(
        context: Context,
        fileName: String,
        mimeType: String,
        bytes: ByteArray
    ): Result<Uri> {
        return try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val values = ContentValues().apply {
                    put(MediaStore.Downloads.DISPLAY_NAME, fileName)
                    put(MediaStore.Downloads.MIME_TYPE, mimeType)
                    put(MediaStore.Downloads.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS + "/KasLine82")
                    put(MediaStore.Downloads.IS_PENDING, 1)
                }
                val resolver = context.contentResolver
                val uri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
                    ?: return Result.failure(IllegalStateException("Gagal membuat berkas di folder Downloads."))
                resolver.openOutputStream(uri)?.use { out ->
                    out.write(bytes)
                } ?: return Result.failure(IllegalStateException("Tidak dapat menulis ke folder Downloads."))
                values.clear()
                values.put(MediaStore.Downloads.IS_PENDING, 0)
                resolver.update(uri, values, null, null)
                Result.success(uri)
            } else {
                val uri = writeTempExportFile(context, fileName, bytes)
                Result.success(uri)
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    fun writeTempExportFile(context: Context, fileName: String, bytes: ByteArray): Uri {
        val dir = File(context.cacheDir, "exports")
        if (!dir.exists()) dir.mkdirs()
        val file = File(dir, fileName)
        file.writeBytes(bytes)
        return FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
    }

    fun createShareIntent(
        context: Context,
        fileName: String,
        mimeType: String,
        bytes: ByteArray
    ): Intent {
        val uri = writeTempExportFile(context, fileName, bytes)
        return Intent(Intent.ACTION_SEND).apply {
            type = mimeType
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, "Rekap Kas Line 82 - $fileName")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
    }

    private fun csvRow(cells: List<String>): String =
        cells.joinToString(",") { cell ->
            val escaped = cell.replace("\"", "\"\"")
            "\"$escaped\""
        }

    private fun writeZipEntry(zip: ZipOutputStream, name: String, content: String) {
        zip.putNextEntry(ZipEntry(name))
        zip.write(content.toByteArray(StandardCharsets.UTF_8))
        zip.closeEntry()
    }

    private fun buildRecapSheetXml(bulanTahun: String, recaps: List<MonthlyEmployeeRecap>): String {
        val rows = StringBuilder()
        var rowIdx = 1
        rows.append(xmlRow(rowIdx++, listOf(Cell.str("PT. CHUTEX INTERNASIONAL INDONESIA - REKAPITULASI UANG KAS TERKUMPUL LINE 82", style = 1))))
        rows.append(xmlRow(rowIdx++, listOf(Cell.str("Periode Rekap", style = 2), Cell.str(formatMonthLabel(bulanTahun)))))
        rows.append(xmlRow(rowIdx++, emptyList()))

        rows.append(
            xmlRow(
                rowIdx++,
                listOf(
                    Cell.str("No", style = 1),
                    Cell.str("Nama Karyawan", style = 1),
                    Cell.str("No. NPK", style = 1),
                    Cell.str("Bagian / Shift", style = 1),
                    Cell.str("Status", style = 1),
                    Cell.str("Potongan Kas Bln Ini (Rp)", style = 1),
                    Cell.str("Kas Masuk Bln Ini (Rp)", style = 1),
                    Cell.str("Jml Transaksi", style = 1),
                    Cell.str("Kas Terkumpul Bln Ini (Rp)", style = 1),
                    Cell.str("Kas Terkumpul Kumulatif (Rp)", style = 1)
                )
            )
        )

        recaps.forEachIndexed { idx, r ->
            rows.append(
                xmlRow(
                    rowIdx++,
                    listOf(
                        Cell.num((idx + 1).toLong()),
                        Cell.str(r.nama),
                        Cell.str(r.npk),
                        Cell.str(r.bagian.ifBlank { "-" }),
                        Cell.str(if (r.aktif) "Aktif" else "Nonaktif"),
                        Cell.num(r.totalPotonganKas),
                        Cell.num(r.totalKasMasuk),
                        Cell.num(r.jumlahSetoran.toLong()),
                        Cell.num(r.totalKasTerkumpulBulanIni),
                        Cell.num(r.totalKasTerkumpulKumulatif)
                    )
                )
            )
        }

        rows.append(
            xmlRow(
                rowIdx,
                listOf(
                    Cell.str(""),
                    Cell.str("TOTAL", style = 2),
                    Cell.str(""),
                    Cell.str(""),
                    Cell.str(""),
                    Cell.num(recaps.sumOf { it.totalPotonganKas }, style = 2),
                    Cell.num(recaps.sumOf { it.totalKasMasuk }, style = 2),
                    Cell.num(recaps.sumOf { it.jumlahSetoran.toLong() }, style = 2),
                    Cell.num(recaps.sumOf { it.totalKasTerkumpulBulanIni }, style = 2),
                    Cell.num(recaps.sumOf { it.totalKasTerkumpulKumulatif }, style = 2)
                )
            )
        )

        return worksheetWrap(
            colsXml = """
                <cols>
                  <col min="1" max="1" width="6" customWidth="1"/>
                  <col min="2" max="2" width="26" customWidth="1"/>
                  <col min="3" max="3" width="16" customWidth="1"/>
                  <col min="4" max="4" width="18" customWidth="1"/>
                  <col min="5" max="5" width="12" customWidth="1"/>
                  <col min="6" max="6" width="22" customWidth="1"/>
                  <col min="7" max="7" width="22" customWidth="1"/>
                  <col min="8" max="8" width="14" customWidth="1"/>
                  <col min="9" max="9" width="24" customWidth="1"/>
                  <col min="10" max="10" width="26" customWidth="1"/>
                </cols>
            """.trimIndent(),
            rowsXml = rows.toString()
        )
    }

    private fun buildTransactionSheetXml(
        bulanTahun: String,
        transactions: List<CashTransaction>,
        includeAllMonths: Boolean
    ): String {
        val rows = StringBuilder()
        var rowIdx = 1
        val periode = if (includeAllMonths) "Semua Periode" else formatMonthLabel(bulanTahun)
        rows.append(xmlRow(rowIdx++, listOf(Cell.str("PT. CHUTEX INTERNASIONAL INDONESIA - RINCIAN TRANSAKSI KAS LINE 82", style = 1))))
        rows.append(xmlRow(rowIdx++, listOf(Cell.str("Periode", style = 2), Cell.str(periode))))
        rows.append(xmlRow(rowIdx++, emptyList()))

        rows.append(
            xmlRow(
                rowIdx++,
                listOf(
                    Cell.str("No", style = 1),
                    Cell.str("Tanggal", style = 1),
                    Cell.str("Periode", style = 1),
                    Cell.str("Nama Karyawan", style = 1),
                    Cell.str("No. NPK", style = 1),
                    Cell.str("Jenis Transaksi", style = 1),
                    Cell.str("Nominal (Rp)", style = 1),
                    Cell.str("Keterangan", style = 1)
                )
            )
        )

        transactions.forEachIndexed { idx, tx ->
            rows.append(
                xmlRow(
                    rowIdx++,
                    listOf(
                        Cell.num((idx + 1).toLong()),
                        Cell.str(tx.tanggalIso),
                        Cell.str(tx.bulanTahun),
                        Cell.str(tx.namaKaryawan.ifBlank { "Kas Umum Line 82" }),
                        Cell.str(tx.npkKaryawan.ifBlank { "-" }),
                        Cell.str(tx.typeEnum.label),
                        Cell.num(tx.nominal),
                        Cell.str(tx.keterangan.ifBlank { "-" })
                    )
                )
            )
        }

        val totalPotongan = transactions.filter { it.typeEnum == TransactionType.POTONGAN_KAS }.sumOf { it.nominal }
        val totalMasuk = transactions.filter { it.typeEnum == TransactionType.KAS_MASUK }.sumOf { it.nominal }
        val totalKeluar = transactions.filter { it.typeEnum == TransactionType.KAS_KELUAR }.sumOf { it.nominal }
        rows.append(xmlRow(rowIdx++, emptyList()))
        rows.append(xmlRow(rowIdx++, listOf(Cell.str("Total Potongan Kas", style = 2), Cell.num(totalPotongan, style = 2))))
        rows.append(xmlRow(rowIdx++, listOf(Cell.str("Total Kas Masuk", style = 2), Cell.num(totalMasuk, style = 2))))
        rows.append(xmlRow(rowIdx++, listOf(Cell.str("Total Kas Keluar", style = 2), Cell.num(totalKeluar, style = 2))))
        rows.append(xmlRow(rowIdx, listOf(Cell.str("Saldo Kas Periode", style = 2), Cell.num(totalPotongan + totalMasuk - totalKeluar, style = 2))))

        return worksheetWrap(
            colsXml = """
                <cols>
                  <col min="1" max="1" width="6" customWidth="1"/>
                  <col min="2" max="2" width="14" customWidth="1"/>
                  <col min="3" max="3" width="12" customWidth="1"/>
                  <col min="4" max="4" width="26" customWidth="1"/>
                  <col min="5" max="5" width="16" customWidth="1"/>
                  <col min="6" max="6" width="18" customWidth="1"/>
                  <col min="7" max="7" width="18" customWidth="1"/>
                  <col min="8" max="8" width="32" customWidth="1"/>
                </cols>
            """.trimIndent(),
            rowsXml = rows.toString()
        )
    }

    private data class Cell(val isNumeric: Boolean, val text: String, val style: Int = 0) {
        companion object {
            fun str(value: String, style: Int = 0) = Cell(false, value, style)
            fun num(value: Long, style: Int = 0) = Cell(true, value.toString(), style)
        }
    }

    private fun xmlRow(rowNum: Int, cells: List<Cell>): String {
        if (cells.isEmpty()) return "<row r=\"$rowNum\"/>"
        val sb = StringBuilder("<row r=\"$rowNum\">")
        cells.forEachIndexed { idx, cell ->
            val colRef = colLetter(idx) + rowNum
            val styleAttr = if (cell.style > 0) " s=\"${cell.style}\"" else ""
            if (cell.isNumeric) {
                sb.append("<c r=\"$colRef\"$styleAttr><v>${cell.text}</v></c>")
            } else {
                sb.append("<c r=\"$colRef\"$styleAttr t=\"inlineStr\"><is><t>${escapeXml(cell.text)}</t></is></c>")
            }
        }
        sb.append("</row>")
        return sb.toString()
    }

    private fun colLetter(index: Int): String {
        var n = index
        val sb = StringBuilder()
        while (n >= 0) {
            sb.insert(0, ('A' + (n % 26)))
            n = (n / 26) - 1
        }
        return sb.toString()
    }

    private fun escapeXml(input: String): String =
        input
            .replace("&", "&amp;")
            .replace("<", "&lt;")
            .replace(">", "&gt;")
            .replace("\"", "&quot;")
            .replace("'", "&apos;")

    private fun worksheetWrap(colsXml: String, rowsXml: String): String = """
        <?xml version="1.0" encoding="UTF-8" standalone="yes"?>
        <worksheet xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main">
          $colsXml
          <sheetData>
            $rowsXml
          </sheetData>
        </worksheet>
    """.trimIndent()

    private fun contentTypesXml(): String = """
        <?xml version="1.0" encoding="UTF-8" standalone="yes"?>
        <Types xmlns="http://schemas.openxmlformats.org/package/2006/content-types">
          <Default Extension="rels" ContentType="application/vnd.openxmlformats-package.relationships+xml"/>
          <Default Extension="xml" ContentType="application/xml"/>
          <Override PartName="/xl/workbook.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.sheet.main+xml"/>
          <Override PartName="/xl/styles.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.styles+xml"/>
          <Override PartName="/xl/worksheets/sheet1.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.worksheet+xml"/>
          <Override PartName="/xl/worksheets/sheet2.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.worksheet+xml"/>
        </Types>
    """.trimIndent()

    private fun rootRelsXml(): String = """
        <?xml version="1.0" encoding="UTF-8" standalone="yes"?>
        <Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
          <Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/officeDocument" Target="xl/workbook.xml"/>
        </Relationships>
    """.trimIndent()

    private fun workbookXml(): String = """
        <?xml version="1.0" encoding="UTF-8" standalone="yes"?>
        <workbook xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main" xmlns:r="http://schemas.openxmlformats.org/officeDocument/2006/relationships">
          <sheets>
            <sheet name="Rekap Kas Terkumpul" sheetId="1" r:id="rId1"/>
            <sheet name="Rincian Kas" sheetId="2" r:id="rId2"/>
          </sheets>
        </workbook>
    """.trimIndent()

    private fun workbookRelsXml(): String = """
        <?xml version="1.0" encoding="UTF-8" standalone="yes"?>
        <Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
          <Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/worksheet" Target="worksheets/sheet1.xml"/>
          <Relationship Id="rId2" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/worksheet" Target="worksheets/sheet2.xml"/>
          <Relationship Id="rId3" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/styles" Target="styles.xml"/>
        </Relationships>
    """.trimIndent()

    private fun stylesXml(): String = """
        <?xml version="1.0" encoding="UTF-8" standalone="yes"?>
        <styleSheet xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main">
          <fonts count="3">
            <font><sz val="11"/><name val="Calibri"/></font>
            <font><b/><sz val="11"/><color rgb="FFFFFFFF"/><name val="Calibri"/></font>
            <font><b/><sz val="11"/><color rgb="FF121C1B"/><name val="Calibri"/></font>
          </fonts>
          <fills count="3">
            <fill><patternFill patternType="none"/></fill>
            <fill><patternFill patternType="gray125"/></fill>
            <fill><patternFill patternType="solid"><fgColor rgb="FF0F3D3E"/></patternFill></fill>
          </fills>
          <borders count="1">
            <border><left/><right/><top/><bottom/><diagonal/></border>
          </borders>
          <cellStyleXfs count="1">
            <xf numFmtId="0" fontId="0" fillId="0" borderId="0"/>
          </cellStyleXfs>
          <cellXfs count="3">
            <xf numFmtId="0" fontId="0" fillId="0" borderId="0" xfId="0"/>
            <xf numFmtId="0" fontId="1" fillId="2" borderId="0" xfId="0" applyFont="1" applyFill="1"/>
            <xf numFmtId="0" fontId="2" fillId="0" borderId="0" xfId="0" applyFont="1"/>
          </cellXfs>
        </styleSheet>
    """.trimIndent()
}
