package com.example.ui.screens

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AdminPanelSettings
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.model.isReservedAdminUsername
import com.example.model.isValidUsernameFormat
import com.example.model.verifyAdminCredentials
import com.example.ui.components.DeveloperContactCard
import com.example.ui.components.ShareAppBannerCard

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun SpaceSetupScreen(
    userEmail: String,
    isSaving: Boolean,
    onShowMessage: (String) -> Unit,
    onCreateAdminSpace: (
        namaLine: String,
        spaceCode: String,
        adminUsername: String,
        adminPassword: String
    ) -> Unit,
    onRequestJoinUser: (
        spaceCode: String,
        nama: String,
        npk: String,
        username: String,
        password: String,
        gmail: String,
        phone: String
    ) -> Unit,
    onOpenShareApp: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    var joinCode by remember { mutableStateOf("") }
    var joinNama by remember { mutableStateOf("") }
    var joinNpk by remember { mutableStateOf("") }
    var joinGmail by remember(userEmail) {
        mutableStateOf(if (userEmail.contains("@")) userEmail else "")
    }
    var joinPhone by remember { mutableStateOf("") }
    var joinUsername by remember { mutableStateOf("") }
    var joinPassword by remember { mutableStateOf("") }
    var joinError by remember { mutableStateOf<String?>(null) }
    var joinSentMessage by remember { mutableStateOf<String?>(null) }

    // Hidden Admin portal state — ordinary users never see Admin login UI on screen
    var secretTapCount by remember { mutableIntStateOf(0) }
    var showHiddenAdminDialog by remember { mutableStateOf(false) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 14.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Column(
            modifier = Modifier.widthIn(max = 600.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(148.dp)
                    .clip(RoundedCornerShape(20.dp))
                    .combinedClickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = {
                            val next = secretTapCount + 1
                            if (next >= 5) {
                                secretTapCount = 0
                                showHiddenAdminDialog = true
                            } else {
                                secretTapCount = next
                            }
                        },
                        onLongClick = {
                            secretTapCount = 0
                            showHiddenAdminDialog = true
                        }
                    )
                    .testTag("space_setup_banner")
            ) {
                Image(
                    painter = painterResource(id = R.drawable.img_line82_hero),
                    contentDescription = "Banner Kas Line 82",
                    modifier = Modifier.fillMaxSize(),
                    contentScale = ContentScale.Crop
                )
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                colors = listOf(Color(0x440F3D3E), Color(0xE00F3D3E))
                            )
                        )
                )
                Column(
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(16.dp)
                ) {
                    Text(
                        text = "PT. Chutex Internasional Indonesia",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFFD2EBE8)
                    )
                    Text(
                        text = "Kas Line 82 Online",
                        style = MaterialTheme.typography.titleLarge,
                        color = Color.White
                    )
                    Text(
                        text = "Masuk sebagai: $userEmail",
                        style = MaterialTheme.typography.bodySmall,
                        color = Color(0xFFD2EBE8)
                    )
                }
            }

            // Default User-only card (Read-Only Online access + Gmail & Phone registration)
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                shape = MaterialTheme.shapes.large,
                elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Surface(
                            color = MaterialTheme.colorScheme.secondaryContainer,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.size(42.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Rounded.Visibility,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSecondaryContainer
                                )
                            }
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Column {
                            Text("Gabung Ruang Kas Line 82", style = MaterialTheme.typography.titleMedium)
                            Text(
                                "Daftar dengan Gmail, Nomor HP, serta username & password Anda sendiri untuk cek uang kas terkumpul, bukti foto, dan bayar via QRIS atau DANA.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    OutlinedTextField(
                        value = joinCode,
                        onValueChange = {
                            joinCode = it.uppercase().filter { ch -> ch.isLetterOrDigit() || ch == '_' || ch == '-' }.take(32)
                            joinError = null
                        },
                        label = { Text("Kode Ruang *") },
                        placeholder = { Text("Minta kode ruang kepada bendahara") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("join_space_code_input")
                    )

                    OutlinedTextField(
                        value = joinNama,
                        onValueChange = {
                            if (it.length <= 80) joinNama = it
                            joinError = null
                        },
                        label = { Text("Nama Karyawan *") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("join_name_input")
                    )

                    OutlinedTextField(
                        value = joinNpk,
                        onValueChange = {
                            if (it.length <= 30) joinNpk = it
                            joinError = null
                        },
                        label = { Text("No. NPK *") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("join_npk_input")
                    )

                    OutlinedTextField(
                        value = joinGmail,
                        onValueChange = {
                            joinGmail = it.trim().take(120)
                            joinError = null
                        },
                        label = { Text("Alamat Gmail *") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("join_gmail_input")
                    )

                    OutlinedTextField(
                        value = joinPhone,
                        onValueChange = {
                            joinPhone = it.filter { ch -> ch.isDigit() || ch == '+' }.take(20)
                            joinError = null
                        },
                        label = { Text("Nomor HP / WhatsApp *") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("join_phone_input")
                    )

                    OutlinedTextField(
                        value = joinUsername,
                        onValueChange = {
                            joinUsername = it.filter { ch ->
                                ch.isLetterOrDigit() || ch == '.' || ch == '_' || ch == '-'
                            }.take(40)
                            joinError = null
                        },
                        label = { Text("Username User (Buat Sendiri) *") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("join_username_input")
                    )

                    OutlinedTextField(
                        value = joinPassword,
                        onValueChange = {
                            joinPassword = it.take(64)
                            joinError = null
                        },
                        label = { Text("Password User (Buat Sendiri) *") },
                        visualTransformation = PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("join_password_input")
                    )

                    if (joinError != null) {
                        Text(
                            text = joinError.orEmpty(),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error
                        )
                    }

                    if (joinSentMessage != null) {
                        Surface(
                            color = MaterialTheme.colorScheme.primaryContainer,
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = joinSentMessage.orEmpty(),
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.Medium,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.padding(10.dp)
                            )
                        }
                    }

                    Button(
                        enabled = !isSaving,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("request_join_space_button"),
                        onClick = {
                            val cleanCode = joinCode.trim()
                            val cleanUser = joinUsername.trim()
                            val cleanGmail = joinGmail.trim()
                            val cleanPhone = joinPhone.trim()
                            when {
                                cleanCode.length < 4 -> joinError = "Masukkan kode ruang minimal 4 karakter."
                                joinNama.trim().isEmpty() -> joinError = "Nama wajib diisi."
                                joinNpk.trim().isEmpty() -> joinError = "Nomor NPK wajib diisi."
                                !cleanGmail.contains("@") -> joinError = "Masukkan alamat Gmail yang valid."
                                cleanPhone.filter { it.isDigit() }.length < 9 ->
                                    joinError = "Masukkan nomor HP minimal 9 digit."
                                !isValidUsernameFormat(cleanUser) ->
                                    joinError = "Username minimal 3 karakter (huruf, angka, ., _, -)."
                                isReservedAdminUsername(cleanUser) ->
                                    joinError = "Username tersebut tidak tersedia untuk akun User."
                                joinPassword.length < 4 -> joinError = "Password User minimal 4 karakter."
                                else -> {
                                    onRequestJoinUser(
                                        cleanCode,
                                        joinNama.trim(),
                                        joinNpk.trim(),
                                        cleanUser,
                                        joinPassword,
                                        cleanGmail,
                                        cleanPhone
                                    )
                                    joinSentMessage = "Permintaan akun User @$cleanUser ke ruang $cleanCode telah dikirim. Tunggu persetujuan untuk mulai melihat data."
                                }
                            }
                        }
                    ) {
                        if (isSaving) {
                            CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                        } else {
                            Text("Buat Akun User & Gabung")
                        }
                    }
                }
            }

            ShareAppBannerCard(onOpenShareApp = onOpenShareApp)

            DeveloperContactCard(onActionMessage = onShowMessage)
        }
    }

    if (showHiddenAdminDialog) {
        AdminSpaceLoginDialog(
            isSaving = isSaving,
            onDismiss = { showHiddenAdminDialog = false },
            onCreateAdminSpace = { namaLine, code, adminUser, adminPass ->
                showHiddenAdminDialog = false
                onCreateAdminSpace(namaLine, code, adminUser, adminPass)
            }
        )
    }
}

@Composable
private fun AdminSpaceLoginDialog(
    isSaving: Boolean,
    onDismiss: () -> Unit,
    onCreateAdminSpace: (
        namaLine: String,
        spaceCode: String,
        adminUsername: String,
        adminPassword: String
    ) -> Unit
) {
    var adminLineName by remember { mutableStateOf("Line 82") }
    var adminCode by remember {
        val suffix = (100..999).random()
        mutableStateOf("LINE82$suffix")
    }
    var adminUsername by remember { mutableStateOf("") }
    var adminPassword by remember { mutableStateOf("") }
    var adminError by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = { if (!isSaving) onDismiss() },
        icon = {
            Icon(
                imageVector = Icons.Rounded.AdminPanelSettings,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary
            )
        },
        title = {
            Text("Portal Khusus Admin Line 82", style = MaterialTheme.typography.titleLarge)
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "Masukkan kredensial Admin untuk membuat dan mengaktifkan ruang pengelola Line 82.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                OutlinedTextField(
                    value = adminLineName,
                    onValueChange = {
                        if (it.length <= 60) adminLineName = it
                        adminError = null
                    },
                    label = { Text("Nama Line / Tim *") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedTextField(
                    value = adminCode,
                    onValueChange = {
                        val filtered = it.uppercase().filter { ch -> ch.isLetterOrDigit() || ch == '_' || ch == '-' }
                        if (filtered.length <= 32) adminCode = filtered
                        adminError = null
                    },
                    label = { Text("Kode Ruang (untuk tim) *") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("create_space_code_input")
                )

                OutlinedTextField(
                    value = adminUsername,
                    onValueChange = {
                        adminUsername = it.take(40)
                        adminError = null
                    },
                    label = { Text("Username Admin *") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("create_admin_username_input")
                )

                OutlinedTextField(
                    value = adminPassword,
                    onValueChange = {
                        adminPassword = it.take(64)
                        adminError = null
                    },
                    label = { Text("Password Admin *") },
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("create_admin_password_input")
                )

                if (adminError != null) {
                    Text(
                        text = adminError.orEmpty(),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }
            }
        },
        confirmButton = {
            Button(
                enabled = !isSaving,
                modifier = Modifier.testTag("create_admin_space_button"),
                onClick = {
                    val cleanCode = adminCode.trim()
                    when {
                        adminLineName.trim().isEmpty() -> adminError = "Nama line wajib diisi."
                        cleanCode.length < 4 -> adminError = "Kode ruang minimal 4 karakter."
                        !verifyAdminCredentials(adminUsername, adminPassword) ->
                            adminError = "Username atau Password Admin salah."
                        else -> onCreateAdminSpace(
                            adminLineName.trim(),
                            cleanCode,
                            adminUsername.trim(),
                            adminPassword
                        )
                    }
                }
            ) {
                if (isSaving) {
                    CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                } else {
                    Text("Aktifkan Admin")
                }
            }
        },
        dismissButton = {
            TextButton(enabled = !isSaving, onClick = onDismiss) {
                Text("Batal")
            }
        }
    )
}
