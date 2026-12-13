package com.example.util

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.core.content.FileProvider
import com.example.model.DeveloperInfo
import java.io.File
import java.io.OutputStream
import java.util.Locale

data class AppPackageMeta(
    val versionName: String,
    val fileName: String,
    val apkSizeBytes: Long,
    val isSplitApk: Boolean
)

object AppShareHelper {

    const val APK_MIME_TYPE = "application/vnd.android.package-archive"

    fun defaultApkFileName(versionName: String): String {
        val cleanVersion = versionName.trim()
            .ifBlank { "1.0" }
            .replace(Regex("[^A-Za-z0-9._-]"), "_")
        return "Kas_Line_82_v${cleanVersion}.apk"
    }

    fun formatFileSizeMb(bytes: Long): String {
        if (bytes <= 0L) return "Siap dibagikan"
        val mb = bytes.toDouble() / (1024.0 * 1024.0)
        return String.format(Locale.US, "%.1f MB", mb)
    }

    fun getAppPackageMeta(context: Context): AppPackageMeta {
        val versionName = runCatching {
            val info = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                context.packageManager.getPackageInfo(
                    context.packageName,
                    PackageManager.PackageInfoFlags.of(0)
                )
            } else {
                @Suppress("DEPRECATION")
                context.packageManager.getPackageInfo(context.packageName, 0)
            }
            info.versionName.orEmpty().ifBlank { "1.0" }
        }.getOrDefault("1.0")

        val sourceFile = runCatching { File(context.applicationInfo.sourceDir) }.getOrNull()
        val sizeBytes = if (sourceFile != null && sourceFile.exists()) sourceFile.length() else 0L
        val isSplit = !context.applicationInfo.splitPublicSourceDirs.isNullOrEmpty()

        return AppPackageMeta(
            versionName = versionName,
            fileName = defaultApkFileName(versionName),
            apkSizeBytes = sizeBytes,
            isSplitApk = isSplit
        )
    }

    fun buildInviteMessage(
        spaceCode: String? = null,
        lineName: String? = null,
        versionName: String = "1.0"
    ): String {
        val sb = StringBuilder()
        sb.appendLine("*Kas Line 82 — PT. Chutex Internasional Indonesia* (v$versionName)")
        sb.appendLine("Aplikasi rekap uang kas terkumpul, grafik kas masuk & keluar, galeri bukti foto transaksi, pembayaran QRIS & DANA, dan ekspor Excel/CSV.")
        sb.appendLine()
        if (!spaceCode.isNullOrBlank()) {
            val cleanLine = lineName?.trim().orEmpty().ifBlank { "Line 82" }
            sb.appendLine("Ruang Kas: $cleanLine")
            sb.appendLine("Kode Ruang: ${spaceCode.trim().uppercase()}")
            sb.appendLine()
            sb.appendLine("Cara bergabung:")
            sb.appendLine("1. Pasang aplikasi Kas Line 82 dari file APK atau tautan yang dibagikan.")
            sb.appendLine("2. Masuk dengan akun Google lalu pilih Daftar / Gabung Ruang menggunakan Kode Ruang di atas, Gmail, & No. HP.")
        } else {
            sb.appendLine("Cara mulai:")
            sb.appendLine("1. Pasang aplikasi Kas Line 82 dari file APK yang dibagikan.")
            sb.appendLine("2. Login atau Daftar menggunakan akun Google, Gmail, No. HP, serta Kode Ruang dari Admin Line 82.")
        }
        sb.appendLine()
        sb.append("Developer: ${DeveloperInfo.NAME} (WhatsApp: ${DeveloperInfo.WHATSAPP_DISPLAY})")
        return sb.toString()
    }

    fun copyApkToOutputStream(context: Context, output: OutputStream): Result<Unit> {
        return runCatching {
            val sourcePath = context.applicationInfo.sourceDir
            val sourceFile = File(sourcePath)
            require(sourceFile.exists() && sourceFile.canRead()) {
                "Berkas installer APK tidak dapat dibaca di perangkat ini."
            }
            sourceFile.inputStream().use { input ->
                input.copyTo(output, bufferSize = 64 * 1024)
            }
        }
    }

    fun copyApkToCacheUri(context: Context): Result<Pair<AppPackageMeta, Uri>> {
        return runCatching {
            val meta = getAppPackageMeta(context)
            val sourceFile = File(context.applicationInfo.sourceDir)
            require(sourceFile.exists() && sourceFile.canRead()) {
                "Berkas installer APK tidak tersedia di perangkat ini."
            }
            val dir = File(context.cacheDir, "exports")
            if (!dir.exists()) dir.mkdirs()
            val destFile = File(dir, meta.fileName)
            sourceFile.inputStream().use { input ->
                destFile.outputStream().use { output ->
                    input.copyTo(output, bufferSize = 64 * 1024)
                }
            }
            val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", destFile)
            meta to uri
        }
    }

    fun saveApkToDownloads(context: Context): Result<String> {
        return runCatching {
            val meta = getAppPackageMeta(context)
            val sourceFile = File(context.applicationInfo.sourceDir)
            require(sourceFile.exists() && sourceFile.canRead()) {
                "Berkas installer APK tidak tersedia di perangkat ini."
            }

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val values = ContentValues().apply {
                    put(MediaStore.Downloads.DISPLAY_NAME, meta.fileName)
                    put(MediaStore.Downloads.MIME_TYPE, APK_MIME_TYPE)
                    put(MediaStore.Downloads.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS + "/KasLine82")
                    put(MediaStore.Downloads.IS_PENDING, 1)
                }
                val resolver = context.contentResolver
                val uri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
                    ?: error("Gagal membuat berkas APK di folder Downloads.")
                resolver.openOutputStream(uri)?.use { out ->
                    sourceFile.inputStream().use { input ->
                        input.copyTo(out, bufferSize = 64 * 1024)
                    }
                } ?: error("Tidak dapat menulis berkas APK ke folder Downloads.")
                values.clear()
                values.put(MediaStore.Downloads.IS_PENDING, 0)
                resolver.update(uri, values, null, null)
                "Downloads/KasLine82/${meta.fileName}"
            } else {
                error("Gunakan pemilih berkas untuk menyimpan APK pada Android versi ini.")
            }
        }
    }

    fun createShareApkIntent(
        context: Context,
        spaceCode: String? = null,
        lineName: String? = null
    ): Result<Intent> {
        return copyApkToCacheUri(context).map { (meta, uri) ->
            Intent(Intent.ACTION_SEND).apply {
                type = APK_MIME_TYPE
                putExtra(Intent.EXTRA_STREAM, uri)
                putExtra(Intent.EXTRA_SUBJECT, "Aplikasi Kas Line 82 (${meta.fileName})")
                putExtra(
                    Intent.EXTRA_TEXT,
                    buildInviteMessage(
                        spaceCode = spaceCode,
                        lineName = lineName,
                        versionName = meta.versionName
                    )
                )
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
        }
    }

    fun createShareInviteIntent(
        context: Context,
        spaceCode: String? = null,
        lineName: String? = null
    ): Intent {
        val meta = getAppPackageMeta(context)
        return Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_SUBJECT, "Undangan Aplikasi Kas Line 82 — PT. Chutex Internasional Indonesia")
            putExtra(
                Intent.EXTRA_TEXT,
                buildInviteMessage(
                    spaceCode = spaceCode,
                    lineName = lineName,
                    versionName = meta.versionName
                )
            )
        }
    }
}
