package com.example.pesatrack.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.automirrored.filled.Login
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import com.example.pesatrack.data.preferences.Currencies
import com.example.pesatrack.ui.components.PesaTrackLogoIcon
import com.example.pesatrack.ui.dialogs.CurrencyPickerDialog
import com.example.pesatrack.ui.theme.AlertRed
import com.example.pesatrack.ui.theme.EmeraldGreen
import com.example.pesatrack.util.OtpManager
import com.example.pesatrack.util.OtpPurpose
import com.example.pesatrack.util.SecurityUtil
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RegisterScreen(
    onRegisterSuccess: (fullName: String, phone: String, email: String, country: String, password: String) -> Unit,
    onNavigateToLogin: () -> Unit
) {
    var fullName by remember { mutableStateOf("") }
    var phoneNumber by remember { mutableStateOf("") }
    var email by remember { mutableStateOf("") }
    var selectedCountry by remember { mutableStateOf("Kenya") }
    var selectedCurrencyCode by remember { mutableStateOf("KES") }
    var password by remember { mutableStateOf("") }
    var confirmPassword by remember { mutableStateOf("") }
    var passwordVisible by remember { mutableStateOf(false) }
    var confirmPasswordVisible by remember { mutableStateOf(false) }
    var showCountryDialog by remember { mutableStateOf(false) }
    var generalError by remember { mutableStateOf<String?>(null) }

    val passwordValidation = remember(password) {
        SecurityUtil.validatePassword(password)
    }

    val passwordsMatch = password.isNotEmpty() && password == confirmPassword

    val isFormValid = fullName.isNotBlank() &&
            phoneNumber.isNotBlank() &&
            email.contains("@") &&
            passwordValidation.isValid &&
            passwordsMatch

    val selectedCurrencyInfo = remember(selectedCurrencyCode) {
        Currencies.getByCode(selectedCurrencyCode)
    }

    // Collect list of unmet password requirements only
    val unmetRequirements = remember(passwordValidation, password) {
        if (password.isEmpty()) {
            emptyList()
        } else {
            val list = mutableListOf<String>()
            if (!passwordValidation.hasMinLength) list.add("At least 8 characters")
            if (!passwordValidation.hasUppercase) list.add("At least one capital letter (A-Z)")
            if (!passwordValidation.hasDigit) list.add("At least one number (0-9)")
            if (!passwordValidation.hasSpecialChar) list.add("At least one special character (!@#\$%...)")
            list
        }
    }

    val context = androidx.compose.ui.platform.LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    var verificationMode by remember { mutableStateOf<String?>(null) }
    var isSubmitting by remember { mutableStateOf(false) }

    if (verificationMode == "FIREBASE") {
        FirebaseVerificationScreen(
            email = email.trim(),
            onVerifiedSuccess = {
                onRegisterSuccess(
                    fullName.trim(),
                    phoneNumber.trim(),
                    email.trim(),
                    selectedCountry,
                    password
                )
            },
            onUseOtp = {
                OtpManager.generateAndSendOtp(
                    context = context,
                    target = email.trim(),
                    purpose = OtpPurpose.SIGN_UP_VERIFICATION,
                    isEmail = true
                )
                verificationMode = "OTP"
            },
            onSkip = {
                onRegisterSuccess(
                    fullName.trim(),
                    phoneNumber.trim(),
                    email.trim(),
                    selectedCountry,
                    password
                )
            },
            onBack = {
                verificationMode = null
            }
        )
        return
    }

    if (verificationMode == "OTP") {
        OtpVerificationScreen(
            destination = email.trim(),
            isEmail = true,
            title = "Verify Email Address",
            onVerify = { enteredOtp ->
                val isValid = OtpManager.verifyOtp(
                    target = email.trim(),
                    purpose = OtpPurpose.SIGN_UP_VERIFICATION,
                    inputCode = enteredOtp
                )
                if (isValid) {
                    onRegisterSuccess(
                        fullName.trim(),
                        phoneNumber.trim(),
                        email.trim(),
                        selectedCountry,
                        password
                    )
                    true
                } else {
                    false
                }
            },
            onResendOtp = {
                OtpManager.generateAndSendOtp(
                    context = context,
                    target = email.trim(),
                    purpose = OtpPurpose.SIGN_UP_VERIFICATION,
                    isEmail = true
                )
            },
            onBack = {
                verificationMode = null
            }
        )
        return
    }

    Scaffold { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(horizontal = 24.dp)
                .verticalScroll(rememberScrollState()),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Spacer(modifier = Modifier.height(20.dp))

            // App Brand Logo
            PesaTrackLogoIcon(
                size = 72.dp,
                hasGlow = true
            )

            Spacer(modifier = Modifier.height(14.dp))

            Text(
                text = "Create PesaTrack Account",
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.ExtraBold,
                color = MaterialTheme.colorScheme.onBackground
            )

            Text(
                text = "Set up your secure offline profile to manage personal finances",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Spacer(modifier = Modifier.height(24.dp))

            // Full Name Input
            OutlinedTextField(
                value = fullName,
                onValueChange = { fullName = it },
                label = { Text("Full Names") },
                leadingIcon = { Icon(Icons.Default.Person, contentDescription = null) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            Spacer(modifier = Modifier.height(10.dp))

            // Mobile Number
            OutlinedTextField(
                value = phoneNumber,
                onValueChange = { phoneNumber = it },
                label = { Text("Mobile Phone Number") },
                leadingIcon = { Icon(Icons.Default.Phone, contentDescription = null) },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            Spacer(modifier = Modifier.height(10.dp))

            // Email Address
            OutlinedTextField(
                value = email,
                onValueChange = { email = it },
                label = { Text("Email Address") },
                leadingIcon = { Icon(Icons.Default.Email, contentDescription = null) },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            Spacer(modifier = Modifier.height(10.dp))

            // Country & Currency Selector
            OutlinedTextField(
                value = "${selectedCurrencyInfo.flag} ${selectedCurrencyInfo.country} (${selectedCurrencyInfo.symbol} ${selectedCurrencyInfo.code})",
                onValueChange = {},
                readOnly = true,
                label = { Text("Country & Default Currency") },
                leadingIcon = { Icon(Icons.Default.Public, contentDescription = null) },
                trailingIcon = {
                    Icon(
                        Icons.Default.ArrowDropDown,
                        contentDescription = "Select Country",
                        modifier = Modifier.clickable { showCountryDialog = true }
                    )
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { showCountryDialog = true }
            )

            Spacer(modifier = Modifier.height(10.dp))

            // Password Field
            OutlinedTextField(
                value = password,
                onValueChange = {
                    password = it
                    generalError = null
                },
                label = { Text("Create Password") },
                leadingIcon = { Icon(Icons.Default.Lock, contentDescription = null) },
                trailingIcon = {
                    IconButton(onClick = { passwordVisible = !passwordVisible }) {
                        Icon(
                            imageVector = if (passwordVisible) Icons.Default.Visibility else Icons.Default.VisibilityOff,
                            contentDescription = "Toggle password visibility"
                        )
                    }
                },
                visualTransformation = if (passwordVisible) VisualTransformation.None else PasswordVisualTransformation(),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            // Password Requirements Checklist - ONLY displays unmet requirements
            AnimatedVisibility(
                visible = unmetRequirements.isNotEmpty(),
                enter = fadeIn(),
                exit = fadeOut()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 8.dp)
                ) {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.3f)),
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Column(modifier = Modifier.padding(10.dp)) {
                            Text(
                                text = "Remaining Password Requirements:",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onErrorContainer
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            unmetRequirements.forEach { rule ->
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.padding(vertical = 2.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Cancel,
                                        contentDescription = null,
                                        tint = AlertRed,
                                        modifier = Modifier.size(14.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = rule,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Green badge when password is fully valid
            AnimatedVisibility(
                visible = password.isNotEmpty() && passwordValidation.isValid,
                enter = fadeIn(),
                exit = fadeOut()
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 6.dp, start = 4.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.CheckCircle,
                        contentDescription = null,
                        tint = EmeraldGreen,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "Strong password criteria satisfied",
                        style = MaterialTheme.typography.bodySmall,
                        color = EmeraldGreen,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Confirm Password Field
            OutlinedTextField(
                value = confirmPassword,
                onValueChange = {
                    confirmPassword = it
                    generalError = null
                },
                label = { Text("Confirm Password") },
                leadingIcon = { Icon(Icons.Default.LockReset, contentDescription = null) },
                trailingIcon = {
                    IconButton(onClick = { confirmPasswordVisible = !confirmPasswordVisible }) {
                        Icon(
                            imageVector = if (confirmPasswordVisible) Icons.Default.Visibility else Icons.Default.VisibilityOff,
                            contentDescription = "Toggle confirm password visibility"
                        )
                    }
                },
                visualTransformation = if (confirmPasswordVisible) VisualTransformation.None else PasswordVisualTransformation(),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                singleLine = true,
                isError = confirmPassword.isNotEmpty() && !passwordsMatch,
                modifier = Modifier.fillMaxWidth()
            )

            if (confirmPassword.isNotEmpty() && !passwordsMatch) {
                Text(
                    text = "Passwords do not match",
                    color = AlertRed,
                    style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier
                        .align(Alignment.Start)
                        .padding(start = 12.dp, top = 4.dp)
                )
            }

            // General error
            val err = generalError
            if (err != null) {
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = err,
                    color = AlertRed,
                    style = MaterialTheme.typography.bodySmall
                )
            }

            Spacer(modifier = Modifier.height(20.dp))

            // Submit Button -> Dispatches Firebase Verification Email or fallback OTP
            Button(
                onClick = {
                    if (isFormValid) {
                        generalError = null
                        coroutineScope.launch {
                            isSubmitting = true
                            val result = com.example.pesatrack.util.FirebaseAuthHelper.sendVerificationLink(
                                email = email.trim(),
                                password = password
                            )
                            isSubmitting = false
                            if (result.isSuccess) {
                                verificationMode = "FIREBASE"
                            } else {
                                // If Firebase link verification fails or is unavailable, fallback smoothly to OTP
                                OtpManager.generateAndSendOtp(
                                    context = context,
                                    target = email.trim(),
                                    purpose = OtpPurpose.SIGN_UP_VERIFICATION,
                                    isEmail = true
                                )
                                verificationMode = "OTP"
                            }
                        }
                    } else {
                        generalError = "Please satisfy all password rules and fill required fields."
                    }
                },
                enabled = isFormValid && !isSubmitting,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp),
                shape = RoundedCornerShape(14.dp)
            ) {
                if (isSubmitting) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(24.dp),
                        color = MaterialTheme.colorScheme.onPrimary
                    )
                } else {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        Text(
                            text = "Send Verification Email",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = null, modifier = Modifier.size(20.dp))
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            // Link to Login
            Row(
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Already have an account? ",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                TextButton(onClick = onNavigateToLogin) {
                    Icon(Icons.AutoMirrored.Filled.Login, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = "Sign In",
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }

            Spacer(modifier = Modifier.height(28.dp))
        }
    }

    if (showCountryDialog) {
        CurrencyPickerDialog(
            currentCode = selectedCurrencyCode,
            onDismiss = { showCountryDialog = false },
            onSelect = { code ->
                selectedCurrencyCode = code
                val curr = Currencies.getByCode(code)
                selectedCountry = curr.country
            }
        )
    }
}

