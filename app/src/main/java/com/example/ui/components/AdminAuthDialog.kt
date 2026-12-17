package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.model.AdminActionResult
import com.example.model.AdminAuthStatus
import com.example.ui.theme.*

private val AdminAccent = Color(0xFFE2136E)

@Composable
fun AdminAuthDialog(
    authStatus: AdminAuthStatus,
    onClaimPasscode: (String) -> AdminActionResult<String>,
    onAuthenticate: (String) -> AdminActionResult<String>,
    onAuthenticated: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val focusManager = LocalFocusManager.current
    val keyboardController = LocalSoftwareKeyboardController.current

    var passcodeInput by remember { mutableStateOf("") }
    var confirmInput by remember { mutableStateOf("") }
    var showPasscode by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    val isSetupMode = !authStatus.isPasscodeConfigured

    fun submit() {
        focusManager.clearFocus()
        keyboardController?.hide()
        if (isSetupMode) {
            if (passcodeInput.trim().length < 6) {
                errorMessage = "Passcode must be at least 6 characters."
                return
            }
            if (passcodeInput != confirmInput) {
                errorMessage = "Passcodes do not match."
                return
            }
            when (val res = onClaimPasscode(passcodeInput)) {
                is AdminActionResult.Success -> onAuthenticated(res.data)
                is AdminActionResult.Rejected -> errorMessage = res.reason
                is AdminActionResult.Unauthorized -> errorMessage = res.reason
                is AdminActionResult.RateLimited -> errorMessage = res.reason
            }
        } else {
            if (passcodeInput.isBlank()) {
                errorMessage = "Enter your admin passcode."
                return
            }
            when (val res = onAuthenticate(passcodeInput)) {
                is AdminActionResult.Success -> onAuthenticated(res.data)
                is AdminActionResult.Unauthorized -> errorMessage = res.reason
                is AdminActionResult.RateLimited -> errorMessage = res.reason
                is AdminActionResult.Rejected -> errorMessage = res.reason
            }
        }
    }

    Dialog(
        onDismissRequest = {
            focusManager.clearFocus()
            keyboardController?.hide()
            onDismiss()
        },
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth(0.9f)
                .widthIn(max = 420.dp)
                .clip(RoundedCornerShape(18.dp))
                .background(SurfaceCard)
                .border(1.2.dp, AdminAccent.copy(alpha = 0.55f), RoundedCornerShape(18.dp))
                .padding(20.dp)
                .testTag("admin_auth_dialog"),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(50.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(AdminAccent.copy(alpha = 0.2f))
                    .border(1.dp, AdminAccent.copy(alpha = 0.5f), RoundedCornerShape(14.dp))
            ) {
                Icon(
                    imageVector = if (isSetupMode) Icons.Rounded.Security else Icons.Rounded.Lock,
                    contentDescription = "Admin Security",
                    tint = AdminAccent,
                    modifier = Modifier.size(26.dp)
                )
            }

            Spacer(modifier = Modifier.height(12.dp))

            Text(
                text = if (isSetupMode) "Initialize Admin Credential" else "Admin Session Verification",
                color = TextWhite,
                fontFamily = DisplayFontFamily,
                fontSize = 17.sp,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center
            )

            Spacer(modifier = Modifier.height(4.dp))

            Text(
                text = if (isSetupMode) {
                    "First-time setup: create a strong admin passcode (min 6 characters). Stored only as a salted PBKDF2 hash."
                } else {
                    "Authenticate to manage live rooms, audit logs, and isolated testing."
                },
                color = TextMuted,
                fontSize = 11.sp,
                textAlign = TextAlign.Center
            )

            Spacer(modifier = Modifier.height(14.dp))

            OutlinedTextField(
                value = passcodeInput,
                onValueChange = {
                    passcodeInput = it
                    errorMessage = null
                },
                label = { Text(if (isSetupMode) "New Admin Passcode" else "Admin Passcode", fontSize = 12.sp) },
                singleLine = true,
                visualTransformation = if (showPasscode) VisualTransformation.None else PasswordVisualTransformation(),
                trailingIcon = {
                    IconButton(onClick = { showPasscode = !showPasscode }) {
                        Icon(
                            imageVector = if (showPasscode) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                            contentDescription = if (showPasscode) "Hide passcode" else "Show passcode",
                            tint = TextMuted
                        )
                    }
                },
                keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.Password,
                    imeAction = if (isSetupMode) ImeAction.Next else ImeAction.Done
                ),
                keyboardActions = KeyboardActions(
                    onDone = { if (!isSetupMode) submit() }
                ),
                isError = errorMessage != null,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("admin_passcode_input"),
                textStyle = LocalTextStyle.current.copy(color = Color.White, fontSize = 14.sp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = AdminAccent,
                    unfocusedBorderColor = Color.White.copy(alpha = 0.22f),
                    focusedLabelColor = AdminAccent,
                    unfocusedLabelColor = TextMuted
                )
            )

            if (isSetupMode) {
                Spacer(modifier = Modifier.height(10.dp))
                OutlinedTextField(
                    value = confirmInput,
                    onValueChange = {
                        confirmInput = it
                        errorMessage = null
                    },
                    label = { Text("Confirm Passcode", fontSize = 12.sp) },
                    singleLine = true,
                    visualTransformation = if (showPasscode) VisualTransformation.None else PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Password,
                        imeAction = ImeAction.Done
                    ),
                    keyboardActions = KeyboardActions(onDone = { submit() }),
                    isError = errorMessage != null,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("admin_confirm_passcode_input"),
                    textStyle = LocalTextStyle.current.copy(color = Color.White, fontSize = 14.sp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = AdminAccent,
                        unfocusedBorderColor = Color.White.copy(alpha = 0.22f),
                        focusedLabelColor = AdminAccent,
                        unfocusedLabelColor = TextMuted
                    )
                )
            }

            if (authStatus.lockoutRemainingSeconds > 0) {
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = "Security lockout active: wait ${authStatus.lockoutRemainingSeconds}s before retrying.",
                    color = Color(0xFFF59E0B),
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center
                )
            }

            val err = errorMessage
            if (err != null) {
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = err,
                    color = Color(0xFFEF4444),
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                    textAlign = TextAlign.Center
                )
            }

            Spacer(modifier = Modifier.height(16.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = {
                        focusManager.clearFocus()
                        keyboardController?.hide()
                        onDismiss()
                    },
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("admin_auth_cancel_btn"),
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Text(text = "Cancel", color = TextWhite, fontSize = 12.sp)
                }

                Button(
                    onClick = { submit() },
                    enabled = authStatus.lockoutRemainingSeconds == 0,
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("admin_auth_submit_btn"),
                    colors = ButtonDefaults.buttonColors(containerColor = AdminAccent),
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Text(
                        text = if (isSetupMode) "Set & Unlock" else "Unlock Panel",
                        color = Color.White,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
}
