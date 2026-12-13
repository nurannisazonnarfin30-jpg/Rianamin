package com.example.ui.auth

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Email
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PersonAdd
import androidx.compose.material.icons.rounded.PhoneAndroid
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import com.example.R
import com.example.model.PendingAuthAction
import com.example.model.isReservedAdminUsername
import com.example.model.isValidUsernameFormat
import com.example.ui.components.CompanyBrandHeaderBar
import com.example.ui.components.DeveloperContactCard
import com.example.ui.components.ShareAppBannerCard
import com.example.ui.components.ShareAppDialog

@Composable
fun AuthScreen(
    onAuthSuccess: (PendingAuthAction?) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    var errorMessage by remember { mutableStateOf<String?>(null) }
    var infoMessage by remember { mutableStateOf<String?>(null) }
    var isProcessingSignIn by remember { mutableStateOf(false) }
    var showShareAppDialog by remember { mutableStateOf(false) }

    // Center Login & Password state
    var loginIdentifier by remember { mutableStateOf("") }
    var loginPassword by remember { mutableStateOf("") }

    // Bottom Registration (Gmail & Phone Number) state
    var showRegisterSection by remember { mutableStateOf(false) }
    var regGmail by remember { mutableStateOf("") }
    var regPhone by remember { mutableStateOf("") }
    var regSpaceCode by remember { mutableStateOf("") }
    var regNama by remember { mutableStateOf("") }
    var regNpk by remember { mutableStateOf("") }
    var regUsername by remember { mutableStateOf("") }
    var regPassword by remember { mutableStateOf("") }

    LaunchedEffect(Unit) {
        attemptAutoSignIn(
            context = context,
            credentialManager = credentialManager,
            onAuthSuccess = { onAuthSuccess(null) },
            onUnauthenticated = {},
            scope = scope
        )
    }

    fun launchGoogleAuthWith(pending: PendingAuthAction?) {
        errorMessage = null
        isProcessingSignIn = true
        onGoogleSignInClicked(
            context = context,
            credentialManager = credentialManager,
            onAuthSuccess = {
                isProcessingSignIn = false
                onAuthSuccess(pending)
            },
            onAuthError = { msg ->
                isProcessingSignIn = false
                errorMessage = msg
            },
            scope = scope,
            onAuthCancelled = {
                isProcessingSignIn = false
            }
        )
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .safeDrawingPadding()
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Column(
                modifier = Modifier.widthIn(max = 560.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                CompanyBrandHeaderBar(
                    subtitle = "Sistem Rekapan Kas & NPK Line 82"
                )

                // Compact Hero Banner
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(156.dp)
                        .clip(RoundedCornerShape(22.dp))
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.img_line82_hero),
                        contentDescription = "Ilustrasi Rekap Kas Line 82",
                        modifier = Modifier.fillMaxSize(),
                        contentScale = ContentScale.Crop
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.verticalGradient(
                                    colors = listOf(Color(0x330F3D3E), Color(0xE00F3D3E))
                                )
                            )
                    )
                    Column(
                        modifier = Modifier
                            .align(Alignment.BottomStart)
                            .padding(16.dp)
                    ) {
                        Surface(
                            color = MaterialTheme.colorScheme.secondary,
                            shape = RoundedCornerShape(8.dp)
                        ) {
                            Text(
                                text = "LINE 82 • PT. CHUTEX INTERNASIONAL INDONESIA",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSecondary,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                            )
                        }
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = stringResource(R.string.sign_in_title),
                            style = MaterialTheme.typography.titleLarge,
                            color = Color.White
                        )
                    }
                }

                // CENTER: Login & Password Card
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    shape = MaterialTheme.shapes.large,
                    elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(18.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text(
                            text = "Login Akun Kas Line 82",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            textAlign = TextAlign.Center
                        )
                        Text(
                            text = "Masuk menggunakan Username, Gmail, atau No. HP dan Password Anda.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center
                        )

                        OutlinedTextField(
                            value = loginIdentifier,
                            onValueChange = {
                                loginIdentifier = it.take(120)
                                errorMessage = null
                            },
                            label = { Text("Username / Gmail / No. HP") },
                            leadingIcon = {
                                Icon(Icons.Rounded.Person, contentDescription = null)
                            },
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("auth_login_identifier_input")
                        )

                        OutlinedTextField(
                            value = loginPassword,
                            onValueChange = {
                                loginPassword = it.take(64)
                                errorMessage = null
                            },
                            label = { Text("Password") },
                            leadingIcon = {
                                Icon(Icons.Rounded.Lock, contentDescription = null)
                            },
                            visualTransformation = PasswordVisualTransformation(),
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("auth_login_password_input")
                        )

                        if (errorMessage != null) {
                            Surface(
                                color = MaterialTheme.colorScheme.errorContainer,
                                shape = MaterialTheme.shapes.medium,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = errorMessage.orEmpty(),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onErrorContainer,
                                    modifier = Modifier.padding(12.dp)
                                )
                            }
                        }

                        if (infoMessage != null) {
                            Surface(
                                color = MaterialTheme.colorScheme.primaryContainer,
                                shape = MaterialTheme.shapes.medium,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = infoMessage.orEmpty(),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                                    modifier = Modifier.padding(12.dp)
                                )
                            }
                        }

                        Button(
                            enabled = !isProcessingSignIn,
                            onClick = {
                                val id = loginIdentifier.trim()
                                when {
                                    id.isEmpty() -> errorMessage = "Masukkan Username, Gmail, atau Nomor HP."
                                    loginPassword.isEmpty() -> errorMessage = "Masukkan Password Anda."
                                    else -> launchGoogleAuthWith(
                                        PendingAuthAction.Login(
                                            identifier = id,
                                            password = loginPassword
                                        )
                                    )
                                }
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(50.dp)
                                .testTag("auth_login_submit_button")
                        ) {
                            if (isProcessingSignIn) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(20.dp),
                                    color = MaterialTheme.colorScheme.onPrimary,
                                    strokeWidth = 2.dp
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Menghubungkan...")
                            } else {
                                Text("Login")
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            HorizontalDivider(modifier = Modifier.weight(1f))
                            Text(
                                text = "atau",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            HorizontalDivider(modifier = Modifier.weight(1f))
                        }

                        GoogleSignInButton(
                            onAuthSuccess = {
                                errorMessage = null
                                onAuthSuccess(null)
                            },
                            onAuthError = { msg -> errorMessage = msg }
                        )
                    }
                }

                // BELOW: Register with Gmail & Phone Number Card
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    shape = MaterialTheme.shapes.large,
                    elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedButton(
                            onClick = {
                                showRegisterSection = !showRegisterSection
                                errorMessage = null
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("toggle_register_gmail_phone_button")
                        ) {
                            Icon(Icons.Rounded.PersonAdd, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "Daftar dengan Gmail & Nomor HP",
                                modifier = Modifier.weight(1f)
                            )
                            Icon(
                                imageVector = if (showRegisterSection) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                                contentDescription = null
                            )
                        }

                        AnimatedVisibility(visible = showRegisterSection) {
                            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                Text(
                                    text = "Lengkapi Gmail, Nomor HP, dan identitas Line 82 untuk mendaftar akun User baru.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )

                                OutlinedTextField(
                                    value = regGmail,
                                    onValueChange = {
                                        regGmail = it.trim().take(120)
                                        errorMessage = null
                                    },
                                    label = { Text("Alamat Gmail *") },
                                    placeholder = { Text("nama@gmail.com") },
                                    leadingIcon = { Icon(Icons.Rounded.Email, contentDescription = null) },
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                                    singleLine = true,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("auth_reg_gmail_input")
                                )

                                OutlinedTextField(
                                    value = regPhone,
                                    onValueChange = {
                                        regPhone = it.filter { ch -> ch.isDigit() || ch == '+' }.take(20)
                                        errorMessage = null
                                    },
                                    label = { Text("Nomor HP / WhatsApp *") },
                                    placeholder = { Text("08xxxxxxxxxx") },
                                    leadingIcon = { Icon(Icons.Rounded.PhoneAndroid, contentDescription = null) },
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                                    singleLine = true,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("auth_reg_phone_input")
                                )

                                OutlinedTextField(
                                    value = regSpaceCode,
                                    onValueChange = {
                                        regSpaceCode = it.uppercase().filter { ch ->
                                            ch.isLetterOrDigit() || ch == '_' || ch == '-'
                                        }.take(32)
                                        errorMessage = null
                                    },
                                    label = { Text("Kode Ruang Line 82 *") },
                                    singleLine = true,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("auth_reg_code_input")
                                )

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    OutlinedTextField(
                                        value = regNama,
                                        onValueChange = {
                                            regNama = it.take(80)
                                            errorMessage = null
                                        },
                                        label = { Text("Nama *") },
                                        singleLine = true,
                                        modifier = Modifier
                                            .weight(1f)
                                            .testTag("auth_reg_nama_input")
                                    )
                                    OutlinedTextField(
                                        value = regNpk,
                                        onValueChange = {
                                            regNpk = it.take(30)
                                            errorMessage = null
                                        },
                                        label = { Text("No. NPK *") },
                                        singleLine = true,
                                        modifier = Modifier
                                            .weight(0.8f)
                                            .testTag("auth_reg_npk_input")
                                    )
                                }

                                OutlinedTextField(
                                    value = regUsername,
                                    onValueChange = {
                                        regUsername = it.filter { ch ->
                                            ch.isLetterOrDigit() || ch == '.' || ch == '_' || ch == '-'
                                        }.take(40)
                                        errorMessage = null
                                    },
                                    label = { Text("Username User (Buat Sendiri) *") },
                                    singleLine = true,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("auth_reg_username_input")
                                )

                                OutlinedTextField(
                                    value = regPassword,
                                    onValueChange = {
                                        regPassword = it.take(64)
                                        errorMessage = null
                                    },
                                    label = { Text("Password User (Buat Sendiri) *") },
                                    visualTransformation = PasswordVisualTransformation(),
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                                    singleLine = true,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("auth_reg_password_input")
                                )

                                Button(
                                    enabled = !isProcessingSignIn,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(48.dp)
                                        .testTag("auth_reg_submit_button"),
                                    onClick = {
                                        val cleanGmail = regGmail.trim()
                                        val cleanPhone = regPhone.trim()
                                        val cleanCode = regSpaceCode.trim()
                                        val cleanUser = regUsername.trim()
                                        when {
                                            !cleanGmail.contains("@") || !cleanGmail.contains(".") ->
                                                errorMessage = "Masukkan alamat Gmail yang valid."
                                            cleanPhone.filter { it.isDigit() }.length < 9 ->
                                                errorMessage = "Masukkan nomor HP yang valid (minimal 9 digit)."
                                            cleanCode.length < 4 ->
                                                errorMessage = "Masukkan Kode Ruang minimal 4 karakter."
                                            regNama.isBlank() || regNpk.isBlank() ->
                                                errorMessage = "Nama dan No. NPK wajib diisi."
                                            !isValidUsernameFormat(cleanUser) ->
                                                errorMessage = "Username minimal 3 karakter (huruf, angka, ., _, -)."
                                            isReservedAdminUsername(cleanUser) ->
                                                errorMessage = "Username tersebut tidak tersedia untuk User."
                                            regPassword.length < 4 ->
                                                errorMessage = "Password minimal 4 karakter."
                                            else -> launchGoogleAuthWith(
                                                PendingAuthAction.Register(
                                                    spaceCode = cleanCode,
                                                    nama = regNama.trim(),
                                                    npk = regNpk.trim(),
                                                    username = cleanUser,
                                                    password = regPassword,
                                                    gmail = cleanGmail,
                                                    phone = cleanPhone
                                                )
                                            )
                                        }
                                    }
                                ) {
                                    Text("Daftar & Hubungkan Akun Google")
                                }
                            }
                        }
                    }
                }

                ShareAppBannerCard(
                    onOpenShareApp = { showShareAppDialog = true }
                )

                // Developer Credit: Rian Amin Arrozak • WhatsApp 085166437431
                DeveloperContactCard(
                    onActionMessage = { msg -> infoMessage = msg }
                )
            }
        }
    }

    if (showShareAppDialog) {
        ShareAppDialog(
            onShowMessage = { msg -> infoMessage = msg },
            onDismiss = { showShareAppDialog = false }
        )
    }
}
