package com.example.pesatrack.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.pesatrack.data.preferences.Currencies
import com.example.pesatrack.ui.dialogs.CurrencyPickerDialog
import com.example.pesatrack.ui.viewmodel.MainViewModel
import kotlinx.coroutines.launch

/**
 * My Profile page.
 * READ: avatar, name, phone, email, country and currency.
 * UPDATE: tap the pencil to edit name, phone and country/currency.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProfileScreen(
    viewModel: MainViewModel,
    onBack: () -> Unit,
    onOpenSettings: () -> Unit,
) {
    val profile by viewModel.userProfile.collectAsState()
    val currencyInfo by viewModel.currentCurrencyInfo.collectAsState()

    // Edit mode: the inputs start as a copy of the saved profile
    var isEditing by remember { mutableStateOf(false) }
    var nameInput by remember { mutableStateOf("") }
    var phoneInput by remember { mutableStateOf("") }
    var currencyInput by remember { mutableStateOf("") }
    var nameError by remember { mutableStateOf<String?>(null) }
    var phoneError by remember { mutableStateOf<String?>(null) }

    var showCurrencyPicker by remember { mutableStateOf(false) }
    var showLogoutConfirm by remember { mutableStateOf(false) }

    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    fun startEditing() {
        nameInput = profile.fullName
        phoneInput = profile.phoneNumber
        currencyInput = currencyInfo.code
        nameError = null
        phoneError = null
        isEditing = true
    }

    fun save() {
        nameError = validateName(nameInput)
        phoneError = validatePhone(phoneInput)
        if (nameError != null || phoneError != null) return

        viewModel.updateProfile(nameInput, phoneInput, currencyInput)
        isEditing = false
        scope.launch { snackbarHostState.showSnackbar("Profile updated") }
    }

    // Phone's Back button while editing = cancel editing (not leave the page)
    BackHandler(enabled = isEditing) { isEditing = false }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(if (isEditing) "Edit Profile" else "My Profile", fontWeight = FontWeight.Bold) },
                navigationIcon = {
                    IconButton(onClick = { if (isEditing) isEditing = false else onBack() }) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    if (!isEditing) {
                        IconButton(onClick = { startEditing() }) {
                            Icon(
                                Icons.Default.Edit,
                                contentDescription = "Edit profile",
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }
            )
        },
        snackbarHost = { SnackbarHost(snackbarHostState) }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // ---------- Header: avatar + name + email ----------
            ProfileHeader(name = profile.fullName, email = profile.email)

            // ---------- Personal details (READ or UPDATE) ----------
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(
                        "Personal details",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(modifier = Modifier.height(8.dp))

                    if (!isEditing) {
                        // READ
                        ProfileInfoRow(Icons.Default.Person, "Name", profile.fullName.ifBlank { "Not set" })
                        ProfileInfoRow(Icons.Default.Phone, "Phone", profile.phoneNumber.ifBlank { "Not set" })
                        ProfileInfoRow(Icons.Default.Email, "Email (used to sign in)", profile.email.ifBlank { "Not set" })
                        ProfileInfoRow(Icons.Default.Public, "Country", profile.country.ifBlank { "Not set" })
                        ProfileInfoRow(
                            Icons.Default.Payments,
                            "Currency",
                            "${currencyInfo.flag} ${currencyInfo.name} (${currencyInfo.symbol} ${currencyInfo.code})"
                        )
                    } else {
                        // UPDATE
                        OutlinedTextField(
                            value = nameInput,
                            onValueChange = { nameInput = it; nameError = null },
                            label = { Text("Full name") },
                            leadingIcon = { Icon(Icons.Default.Person, contentDescription = null) },
                            singleLine = true,
                            isError = nameError != null,
                            supportingText = nameError?.let { msg -> { Text(msg) } },
                            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
                            modifier = Modifier.fillMaxWidth()
                        )

                        OutlinedTextField(
                            value = phoneInput,
                            onValueChange = { phoneInput = it; phoneError = null },
                            label = { Text("Phone number") },
                            leadingIcon = { Icon(Icons.Default.Phone, contentDescription = null) },
                            singleLine = true,
                            isError = phoneError != null,
                            supportingText = phoneError?.let { msg -> { Text(msg) } },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                            modifier = Modifier.fillMaxWidth()
                        )

                        // Email is the sign-in identity: read-only here
                        OutlinedTextField(
                            value = profile.email,
                            onValueChange = {},
                            label = { Text("Email (used to sign in)") },
                            leadingIcon = { Icon(Icons.Default.Email, contentDescription = null) },
                            singleLine = true,
                            enabled = false,
                            modifier = Modifier.fillMaxWidth()
                        )

                        Spacer(modifier = Modifier.height(8.dp))

                        // Country & currency picker (same list as registration)
                        val picked = Currencies.getByCode(currencyInput)
                        OutlinedCard(
                            onClick = { showCurrencyPicker = true },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(16.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(picked.flag, style = MaterialTheme.typography.titleMedium)
                                Spacer(modifier = Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        "Country & currency",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Text(
                                        "${picked.country} (${picked.symbol} ${picked.code})",
                                        style = MaterialTheme.typography.bodyLarge
                                    )
                                }
                                Icon(Icons.Default.ArrowDropDown, contentDescription = "Change country")
                            }
                        }
                        if (currencyInput != currencyInfo.code) {
                            Text(
                                "Amounts you have already saved will not be converted.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(top = 6.dp, start = 4.dp)
                            )
                        }

                        Spacer(modifier = Modifier.height(16.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            OutlinedButton(
                                onClick = { isEditing = false },
                                modifier = Modifier.weight(1f)
                            ) { Text("Cancel") }
                            Button(
                                onClick = { save() },
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Save")
                            }
                        }
                    }
                }
            }

            // ---------- Account ----------
            if (!isEditing) {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text(
                            "Account",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        TextButton(
                            onClick = onOpenSettings,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Icon(Icons.Default.Settings, contentDescription = null)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Settings", modifier = Modifier.weight(1f))
                            Icon(Icons.Default.ChevronRight, contentDescription = null)
                        }
                        HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
                        TextButton(
                            onClick = { showLogoutConfirm = true },
                            colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = null)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Log out", modifier = Modifier.weight(1f))
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))
        }
    }

    if (showCurrencyPicker) {
        CurrencyPickerDialog(
            currentCode = currencyInput,
            onDismiss = { showCurrencyPicker = false },
            onSelect = { code -> currencyInput = code }
        )
    }

    if (showLogoutConfirm) {
        AlertDialog(
            onDismissRequest = { showLogoutConfirm = false },
            icon = { Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = null) },
            title = { Text("Log out?") },
            text = { Text("You will need your password to open PesaTrack again. Your data stays on this phone.") },
            confirmButton = {
                TextButton(onClick = {
                    showLogoutConfirm = false
                    viewModel.logout()
                }) { Text("Log out", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = {
                TextButton(onClick = { showLogoutConfirm = false }) { Text("Cancel") }
            }
        )
    }
}

/** Big round avatar with the user's initials, then name and email. */
@Composable
private fun ProfileHeader(name: String, email: String) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier
                .size(88.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.primary),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = initialsOf(name),
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onPrimary
            )
        }
        Spacer(modifier = Modifier.height(12.dp))
        Text(
            text = name.ifBlank { "PesaTrack user" },
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold
        )
        if (email.isNotBlank()) {
            Text(
                text = email,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

/** One read-only line: icon, small label, value. */
@Composable
private fun ProfileInfoRow(icon: ImageVector, label: String, value: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(22.dp)
        )
        Spacer(modifier = Modifier.width(14.dp))
        Column {
            Text(
                label,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                value,
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

/** "Emmanuel Igathe" -> "EI", "Mary" -> "M", "" -> "?" */
private fun initialsOf(name: String): String =
    name.trim()
        .split(Regex("\\s+"))
        .filter { it.isNotEmpty() }
        .take(2)
        .joinToString("") { it.first().uppercase() }
        .ifEmpty { "?" }

/** Returns an error message, or null when the name is fine. */
private fun validateName(name: String): String? {
    val n = name.trim()
    return when {
        n.length < 2 -> "Enter your name (at least 2 letters)"
        n.length > 50 -> "Name is too long (50 characters max)"
        else -> null
    }
}

/** Accepts 0712 345 678, +254712345678, (0712) 345-678 … : 9 to 15 digits. */
private fun validatePhone(phone: String): String? {
    val p = phone.trim()
    if (p.isEmpty()) return "Enter your phone number"
    if (!p.all { it.isDigit() || it in "+ -()" }) return "Use digits only, e.g. 0712 345 678 or +254712345678"
    val digits = p.count { it.isDigit() }
    return if (digits in 9..15) null else "Phone number should have 9 to 15 digits"
}
