package com.example.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Group
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PersonAdd
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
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
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.example.model.JoinRequest
import com.example.model.KasSpace
import com.example.model.UserAccount
import com.example.model.formatRupiah
import com.example.model.isReservedAdminUsername
import com.example.model.isValidUsernameFormat
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.viewmodel.KasDashboardData

@Composable
fun TeamAccessDialog(
    data: KasDashboardData,
    isSaving: Boolean,
    onCopyCode: (String) -> Unit,
    onShowMessage: (String) -> Unit,
    onOpenProofGallery: () -> Unit,
    onOpenShareApp: () -> Unit = {},
    onTogglePreviewAsUser: () -> Unit,
    onLoginAdmin: (KasSpace, username: String, password: String) -> Boolean,
    onLockAdmin: (String) -> Unit,
    onRegisterUserAccount: (
        space: KasSpace,
        username: String,
        password: String,
        nama: String,
        npk: String,
        gmail: String,
        phone: String,
        onDone: () -> Unit
    ) -> Unit,
    onLoginUserAccount: (
        space: KasSpace,
        accounts: List<UserAccount>,
        identifier: String,
        password: String
    ) -> Boolean,
    onDeleteUserAccount: (KasSpace, UserAccount) -> Unit,
    onLogoutUserAccount: () -> Unit,
    onApproveRequest: (KasSpace, JoinRequest) -> Unit,
    onRejectRequest: (String, JoinRequest) -> Unit,
    onSelectSpace: (String) -> Unit,
    onRequestJoinAnother: (
        spaceCode: String,
        nama: String,
        npk: String,
        username: String,
        password: String,
        gmail: String,
        phone: String
    ) -> Unit,
    onDismiss: () -> Unit
) {
    val space = data.activeSpace ?: return
    val clipboard = LocalClipboardManager.current

    var isRegisterMode by remember(data.userAccounts.isEmpty()) {
        mutableStateOf(data.userAccounts.isEmpty())
    }
    var userIdentifierInput by remember { mutableStateOf("") }
    var userPasswordInput by remember { mutableStateOf("") }
    var userNamaInput by remember { mutableStateOf("") }
    var userNpkInput by remember { mutableStateOf("") }
    var userGmailInput by remember { mutableStateOf("") }
    var userPhoneInput by remember { mutableStateOf("") }
    var userAuthError by remember { mutableStateOf<String?>(null) }

    var adminUsernameInput by remember { mutableStateOf("") }
    var adminPasswordInput by remember { mutableStateOf("") }
    var adminLoginError by remember { mutableStateOf<String?>(null) }

    var showJoinBox by remember { mutableStateOf(false) }
    var joinCode by remember { mutableStateOf("") }
    var joinNama by remember { mutableStateOf("") }
    var joinNpk by remember { mutableStateOf("") }
    var joinGmail by remember { mutableStateOf("") }
    var joinPhone by remember { mutableStateOf("") }
    var joinUsername by remember { mutableStateOf("") }
    var joinPassword by remember { mutableStateOf("") }
    var joinError by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        icon = {
            Icon(Icons.Rounded.Group, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
        },
        title = {
            val titleText = if (data.isAdminUnlocked) {
                "Pusat Admin & Tim (${space.namaLine})"
            } else {
                "Akun & Info Ruang (${space.namaLine})"
            }
            Text(titleText, style = MaterialTheme.typography.titleLarge)
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 520.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Surface(
                    color = MaterialTheme.colorScheme.primaryContainer,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "KODE RUANG LINE 82",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                            Text(
                                text = space.spaceCode,
                                style = MaterialTheme.typography.titleLarge.copy(
                                    fontFamily = JetBrainsMonoFontFamily,
                                    fontWeight = FontWeight.Bold
                                ),
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                            val roleLabel = when {
                                data.activeUserAccount != null ->
                                    "User @${data.activeUserAccount.username} (${data.activeUserAccount.nama})"
                                data.isAdminUnlocked -> data.effectiveRole.label
                                else -> "Cek Online"
                            }
                            Text(
                                text = "Status: $roleLabel • ${space.memberUids.size} anggota",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f)
                            )
                        }
                        if (data.isAdminUnlocked) {
                            IconButton(
                                onClick = {
                                    clipboard.setText(AnnotatedString(space.spaceCode))
                                    onCopyCode(space.spaceCode)
                                },
                                modifier = Modifier.minimumInteractiveComponentSize()
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.ContentCopy,
                                    contentDescription = "Salin kode ruang",
                                    tint = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                            }
                        }
                    }
                }

                // Self-service User username/password/Gmail/phone section
                Surface(
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Rounded.Person,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Akun User (Cek Online)", style = MaterialTheme.typography.titleSmall)
                        }

                        if (data.activeUserAccount != null) {
                            val acc = data.activeUserAccount
                            Text(
                                text = "Masuk sebagai @${acc.username} (${acc.nama} • NPK ${acc.npk})",
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.SemiBold
                            )
                            val contactMeta = listOfNotNull(
                                acc.email.takeIf { it.isNotBlank() },
                                acc.phone.takeIf { it.isNotBlank() }
                            ).joinToString(" • ")
                            if (contactMeta.isNotBlank()) {
                                Text(
                                    text = contactMeta,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            OutlinedButton(
                                onClick = onLogoutUserAccount,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("logout_user_account_button")
                            ) {
                                Text("Keluar Akun User")
                            }
                        } else {
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                FilterChip(
                                    selected = !isRegisterMode,
                                    onClick = {
                                        isRegisterMode = false
                                        userAuthError = null
                                    },
                                    label = { Text("Login User") },
                                    modifier = Modifier.testTag("tab_login_user")
                                )
                                FilterChip(
                                    selected = isRegisterMode,
                                    onClick = {
                                        isRegisterMode = true
                                        userAuthError = null
                                    },
                                    label = { Text("Daftar Gmail / No. HP") },
                                    modifier = Modifier.testTag("tab_register_user")
                                )
                            }

                            OutlinedTextField(
                                value = userIdentifierInput,
                                onValueChange = {
                                    userIdentifierInput = it.take(120)
                                    userAuthError = null
                                },
                                label = {
                                    Text(if (isRegisterMode) "Username User (Buat Sendiri)" else "Username / Gmail / No. HP")
                                },
                                singleLine = true,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("user_username_input")
                            )

                            OutlinedTextField(
                                value = userPasswordInput,
                                onValueChange = {
                                    userPasswordInput = it.take(64)
                                    userAuthError = null
                                },
                                label = { Text("Password User") },
                                visualTransformation = PasswordVisualTransformation(),
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                                singleLine = true,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("user_password_input")
                            )

                            if (isRegisterMode) {
                                OutlinedTextField(
                                    value = userNamaInput,
                                    onValueChange = {
                                        userNamaInput = it.take(80)
                                        userAuthError = null
                                    },
                                    label = { Text("Nama Karyawan *") },
                                    singleLine = true,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("user_nama_input")
                                )
                                OutlinedTextField(
                                    value = userNpkInput,
                                    onValueChange = {
                                        userNpkInput = it.take(30)
                                        userAuthError = null
                                    },
                                    label = { Text("No. NPK *") },
                                    singleLine = true,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("user_npk_input")
                                )
                                OutlinedTextField(
                                    value = userGmailInput,
                                    onValueChange = {
                                        userGmailInput = it.trim().take(120)
                                        userAuthError = null
                                    },
                                    label = { Text("Alamat Gmail *") },
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                                    singleLine = true,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("user_gmail_input")
                                )
                                OutlinedTextField(
                                    value = userPhoneInput,
                                    onValueChange = {
                                        userPhoneInput = it.filter { ch -> ch.isDigit() || ch == '+' }.take(20)
                                        userAuthError = null
                                    },
                                    label = { Text("Nomor HP / WhatsApp *") },
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                                    singleLine = true,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("user_phone_input")
                                )
                            }

                            if (userAuthError != null) {
                                Text(
                                    text = userAuthError.orEmpty(),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.error
                                )
                            }

                            Button(
                                enabled = !isSaving,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("user_auth_submit_button"),
                                onClick = {
                                    val cleanId = userIdentifierInput.trim()
                                    if (isRegisterMode) {
                                        when {
                                            !isValidUsernameFormat(cleanId) ->
                                                userAuthError = "Username minimal 3 karakter (huruf, angka, ., _, -)."
                                            isReservedAdminUsername(cleanId) ->
                                                userAuthError = "Username tersebut tidak tersedia untuk User."
                                            userPasswordInput.length < 4 ->
                                                userAuthError = "Password User minimal 4 karakter."
                                            userNamaInput.isBlank() || userNpkInput.isBlank() ->
                                                userAuthError = "Nama dan No. NPK wajib diisi."
                                            !userGmailInput.contains("@") ->
                                                userAuthError = "Masukkan alamat Gmail yang valid."
                                            userPhoneInput.filter { it.isDigit() }.length < 9 ->
                                                userAuthError = "Masukkan nomor HP minimal 9 digit."
                                            else -> {
                                                onRegisterUserAccount(
                                                    space,
                                                    cleanId,
                                                    userPasswordInput,
                                                    userNamaInput.trim(),
                                                    userNpkInput.trim(),
                                                    userGmailInput.trim(),
                                                    userPhoneInput.trim()
                                                ) {
                                                    userIdentifierInput = ""
                                                    userPasswordInput = ""
                                                    userNamaInput = ""
                                                    userNpkInput = ""
                                                    userGmailInput = ""
                                                    userPhoneInput = ""
                                                }
                                            }
                                        }
                                    } else {
                                        if (cleanId.isBlank() || userPasswordInput.isEmpty()) {
                                            userAuthError = "Masukkan username/Gmail/No. HP dan password User."
                                        } else {
                                            val ok = onLoginUserAccount(
                                                space,
                                                data.userAccounts,
                                                cleanId,
                                                userPasswordInput
                                            )
                                            if (ok) {
                                                userIdentifierInput = ""
                                                userPasswordInput = ""
                                                userAuthError = null
                                                onDismiss()
                                            } else {
                                                userAuthError = "Akun User atau password tidak cocok."
                                            }
                                        }
                                    }
                                }
                            ) {
                                Icon(
                                    imageVector = if (isRegisterMode) Icons.Rounded.PersonAdd else Icons.Rounded.Person,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(if (isRegisterMode) "Buat User & Masuk" else "Masuk sebagai User")
                            }
                        }
                    }
                }

                // Admin-only control center — completely hidden from regular User UIDs
                if (data.canActuallyAdmin) {
                    HorizontalDivider()
                    if (data.requiresAdminUnlock) {
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(
                                        imageVector = Icons.Rounded.Lock,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Login Admin Line 82", style = MaterialTheme.typography.titleSmall)
                                }
                                OutlinedTextField(
                                    value = adminUsernameInput,
                                    onValueChange = {
                                        adminUsernameInput = it.take(40)
                                        adminLoginError = null
                                    },
                                    label = { Text("Username Admin") },
                                    singleLine = true,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("unlock_admin_username_input")
                                )
                                OutlinedTextField(
                                    value = adminPasswordInput,
                                    onValueChange = {
                                        adminPasswordInput = it.take(64)
                                        adminLoginError = null
                                    },
                                    label = { Text("Password Admin") },
                                    visualTransformation = PasswordVisualTransformation(),
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                                    singleLine = true,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("unlock_admin_password_input")
                                )
                                if (adminLoginError != null) {
                                    Text(
                                        text = adminLoginError.orEmpty(),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.error
                                    )
                                }
                                Button(
                                    onClick = {
                                        val ok = onLoginAdmin(space, adminUsernameInput, adminPasswordInput)
                                        if (ok) {
                                            adminUsernameInput = ""
                                            adminPasswordInput = ""
                                            adminLoginError = null
                                        } else {
                                            adminLoginError = "Username atau Password Admin salah."
                                        }
                                    },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("unlock_admin_submit_button")
                                ) {
                                    Icon(Icons.Rounded.LockOpen, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Buka Mode Admin")
                                }
                            }
                        }
                    } else {
                        // Rich Admin Space Data Overview
                        Surface(
                            color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.45f),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text("Ringkasan Lengkap Data Admin", style = MaterialTheme.typography.titleSmall)
                                Text(
                                    text = "• Saldo Kas Keseluruhan: ${formatRupiah(data.summary.saldoKasKeseluruhan)}\n" +
                                        "• Terkumpul Bulan Ini: ${formatRupiah(data.summary.totalKasTerkumpulBulanIni)}\n" +
                                        "• Karyawan: ${data.summary.jumlahKaryawanAktif} aktif / ${data.employees.size} total\n" +
                                        "• Transaksi Kas: ${data.transactions.size} catatan\n" +
                                        "• Pembayaran QRIS/DANA: ${data.payments.size} (${data.summary.pendingPaymentCount} tunggu)\n" +
                                        "• Galeri Bukti Foto: ${data.proofs.size} foto diunggah\n" +
                                        "• Akun User Terdaftar: ${data.userAccounts.size} akun",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                OutlinedButton(
                                    onClick = {
                                        onOpenProofGallery()
                                        onDismiss()
                                    },
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Icon(Icons.Rounded.PhotoLibrary, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Buka Galeri Bukti Transaksi (${data.proofs.size})")
                                }
                            }
                        }

                        Surface(
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("Pratinjau Mode User", style = MaterialTheme.typography.titleSmall)
                                    Text(
                                        "Simulasikan tampilan baca-saja (tim tidak bisa ubah data).",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Switch(
                                    checked = data.isPreviewingAsUser,
                                    onCheckedChange = { onTogglePreviewAsUser() },
                                    modifier = Modifier.testTag("preview_user_mode_switch")
                                )
                            }
                        }

                        OutlinedButton(
                            onClick = {
                                onLockAdmin(space.id)
                                onDismiss()
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Icon(Icons.Rounded.Lock, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Kunci Mode Admin")
                        }

                        HorizontalDivider()

                        Text(
                            text = "Daftar Akun User Terdaftar (${data.userAccounts.size})",
                            style = MaterialTheme.typography.titleSmall
                        )
                        if (data.userAccounts.isEmpty()) {
                            Text(
                                text = "Belum ada akun User yang dibuat di ruang ini.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        } else {
                            data.userAccounts.forEach { acc ->
                                Surface(
                                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(10.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                "${acc.nama} (@${acc.username})",
                                                style = MaterialTheme.typography.titleSmall
                                            )
                                            Text(
                                                text = listOfNotNull(
                                                    "NPK ${acc.npk}",
                                                    acc.email.takeIf { it.isNotBlank() },
                                                    acc.phone.takeIf { it.isNotBlank() }
                                                ).joinToString(" • "),
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                        IconButton(
                                            enabled = !isSaving,
                                            onClick = { onDeleteUserAccount(space, acc) },
                                            modifier = Modifier.minimumInteractiveComponentSize()
                                        ) {
                                            Icon(
                                                Icons.Rounded.DeleteOutline,
                                                contentDescription = "Hapus akun ${acc.username}",
                                                tint = MaterialTheme.colorScheme.error
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        HorizontalDivider()

                        Text(
                            text = "Permintaan Cek Online (${data.pendingJoinRequests.size})",
                            style = MaterialTheme.typography.titleSmall
                        )

                        if (data.pendingJoinRequests.isEmpty()) {
                            Text(
                                text = "Belum ada permintaan anggota baru. Bagikan Kode Ruang ${space.spaceCode} ke tim Line 82 agar mereka bisa mendaftar dan cek data secara online.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        } else {
                            data.pendingJoinRequests.forEach { req ->
                                Surface(
                                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(10.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(req.nama, style = MaterialTheme.typography.titleSmall)
                                            val meta = listOfNotNull(
                                                "NPK: ${req.npk}",
                                                req.username.takeIf { it.isNotBlank() }?.let { "@$it" },
                                                req.email.takeIf { it.isNotBlank() },
                                                req.phone.takeIf { it.isNotBlank() }
                                            ).joinToString(" • ")
                                            Text(
                                                text = meta,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                        IconButton(
                                            enabled = !isSaving,
                                            onClick = { onApproveRequest(space, req) },
                                            modifier = Modifier.minimumInteractiveComponentSize()
                                        ) {
                                            Icon(
                                                Icons.Rounded.Check,
                                                contentDescription = "Setujui ${req.nama}",
                                                tint = MaterialTheme.colorScheme.primary
                                            )
                                        }
                                        IconButton(
                                            enabled = !isSaving,
                                            onClick = { onRejectRequest(space.id, req) },
                                            modifier = Modifier.minimumInteractiveComponentSize()
                                        ) {
                                            Icon(
                                                Icons.Rounded.Close,
                                                contentDescription = "Tolak ${req.nama}",
                                                tint = MaterialTheme.colorScheme.error
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                } else {
                    Text(
                        text = "Anda tergabung dalam mode Cek Online. Anda dapat melihat uang kas terkumpul, bukti foto transaksi, mengunduh Excel/CSV, serta mengirim konfirmasi bayar via QRIS & DANA.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                if (data.allSpaces.size > 1) {
                    HorizontalDivider()
                    Text("Pindah Ruang Kas", style = MaterialTheme.typography.titleSmall)
                    data.allSpaces.forEach { sp ->
                        OutlinedButton(
                            onClick = {
                                onSelectSpace(sp.id)
                                onDismiss()
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("${sp.namaLine} (${sp.spaceCode})")
                        }
                    }
                }

                HorizontalDivider()
                TextButton(
                    onClick = { showJoinBox = !showJoinBox },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(if (showJoinBox) "Tutup Gabung Ruang Lain" else "Gabung Ruang Kas Lain (Kode)")
                }

                if (showJoinBox) {
                    OutlinedTextField(
                        value = joinCode,
                        onValueChange = { joinCode = it.uppercase().take(32); joinError = null },
                        label = { Text("Kode Ruang") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = joinNama,
                        onValueChange = { joinNama = it.take(80); joinError = null },
                        label = { Text("Nama Anda") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = joinNpk,
                        onValueChange = { joinNpk = it.take(30); joinError = null },
                        label = { Text("No. NPK") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = joinGmail,
                        onValueChange = { joinGmail = it.trim().take(120); joinError = null },
                        label = { Text("Alamat Gmail") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = joinPhone,
                        onValueChange = {
                            joinPhone = it.filter { ch -> ch.isDigit() || ch == '+' }.take(20)
                            joinError = null
                        },
                        label = { Text("Nomor HP / WhatsApp") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = joinUsername,
                        onValueChange = {
                            joinUsername = it.filter { ch ->
                                ch.isLetterOrDigit() || ch == '.' || ch == '_' || ch == '-'
                            }.take(40)
                            joinError = null
                        },
                        label = { Text("Username User (Buat Sendiri)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = joinPassword,
                        onValueChange = { joinPassword = it.take(64); joinError = null },
                        label = { Text("Password User (Buat Sendiri)") },
                        visualTransformation = PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    if (joinError != null) {
                        Text(
                            text = joinError.orEmpty(),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                    Button(
                        enabled = !isSaving,
                        onClick = {
                            val cleanCode = joinCode.trim()
                            val cleanUser = joinUsername.trim()
                            when {
                                cleanCode.length < 4 -> joinError = "Kode ruang minimal 4 karakter."
                                joinNama.isBlank() || joinNpk.isBlank() -> joinError = "Nama dan No. NPK wajib diisi."
                                !joinGmail.contains("@") -> joinError = "Masukkan alamat Gmail yang valid."
                                joinPhone.filter { it.isDigit() }.length < 9 ->
                                    joinError = "Masukkan nomor HP minimal 9 digit."
                                !isValidUsernameFormat(cleanUser) ->
                                    joinError = "Username minimal 3 karakter (huruf, angka, ., _, -)."
                                isReservedAdminUsername(cleanUser) ->
                                    joinError = "Username tersebut tidak tersedia untuk User."
                                joinPassword.length < 4 -> joinError = "Password User minimal 4 karakter."
                                else -> {
                                    onRequestJoinAnother(
                                        cleanCode,
                                        joinNama.trim(),
                                        joinNpk.trim(),
                                        cleanUser,
                                        joinPassword,
                                        joinGmail.trim(),
                                        joinPhone.trim()
                                    )
                                    showJoinBox = false
                                }
                            }
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Kirim Permintaan Gabung")
                    }
                }

                HorizontalDivider()
                OutlinedButton(
                    onClick = onOpenShareApp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("team_dialog_share_app_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Share,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Unduh / Bagikan Aplikasi (APK & Undangan)")
                }
                DeveloperContactCard(onActionMessage = onShowMessage)
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Tutup")
            }
        }
    )
}
