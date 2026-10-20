package com.example.khuraak.ui.account

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.GetCredentialException
import androidx.credentials.exceptions.NoCredentialException
import kotlinx.coroutines.launch

/**
 * Email sign-in codes need a custom SMTP provider in Supabase (Authentication → Emails → SMTP)
 * and the Magic Link template edited to include {{ .Token }}. Turn on once that's done.
 */
private const val EMAIL_CODES_ENABLED = false

@Composable
fun AccountScreen(
    configured: Boolean,
    signedInEmail: String?,
    busy: Boolean,
    error: String?,
    syncError: String?,
    codeSentTo: String?,
    onGoogleToken: (idToken: String, rawNonce: String) -> Unit,
    onGoogleError: (String?) -> Unit,
    onSendCode: (String) -> Unit,
    onVerifyCode: (String) -> Unit,
    onChangeEmail: () -> Unit,
    onSyncNow: () -> Unit,
    onSignOut: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    BackHandler(onBack = onBack)
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val colors = MaterialTheme.colorScheme
    var email by remember { mutableStateOf("") }
    var code by remember { mutableStateOf("") }

    Column(
        modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 24.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        TextButton(onClick = onBack) { Text("‹ Back") }

        if (signedInEmail != null) {
            Text("Your account", style = MaterialTheme.typography.headlineSmall, color = colors.onBackground)
            Text("Signed in as $signedInEmail. Your profile and food log are backed up and sync across phones.",
                style = MaterialTheme.typography.bodyLarge, color = colors.onBackground.copy(alpha = 0.75f))
            if (syncError != null) {
                Text("Last sync didn't finish: $syncError", style = MaterialTheme.typography.bodyMedium,
                    color = colors.error)
            }
            OutlinedButton(onClick = onSyncNow, modifier = Modifier.fillMaxWidth().height(50.dp)) { Text("Sync now") }
            TextButton(onClick = onSignOut, modifier = Modifier.fillMaxWidth()) {
                Text("Sign out (your data stays on this phone)")
            }
            return@Column
        }

        Text("Back up your progress", style = MaterialTheme.typography.headlineSmall, color = colors.onBackground)
        Text(
            "Sign in to save your profile and food log, and keep them if you change phones. " +
                "Khuraak only stores what you log here and never sells your data.",
            style = MaterialTheme.typography.bodyLarge, color = colors.onBackground.copy(alpha = 0.75f),
        )

        if (!configured) {
            Text("Developer setup needed: add the Supabase publishable key and Google web client ID in SupabaseConfig.kt.",
                style = MaterialTheme.typography.bodyMedium, color = colors.error)
        }

        if (busy) {
            Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                CircularProgressIndicator()
            }
        }

        Button(
            enabled = configured && !busy,
            onClick = {
                scope.launch {
                    try {
                        val (token, nonce) = requestGoogleIdToken(context)
                        onGoogleToken(token, nonce)
                    } catch (e: GetCredentialCancellationException) {
                        onGoogleError(null)   // user closed the picker
                    } catch (e: NoCredentialException) {
                        onGoogleError("No Google account found on this phone. Add one in Settings → Accounts, then try again.")
                    } catch (e: GetCredentialException) {
                        onGoogleError("Google sign-in didn't work: ${e.message ?: e.type}")
                    } catch (e: Exception) {
                        onGoogleError(e.message ?: "Google sign-in didn't work")
                    }
                }
            },
            modifier = Modifier.fillMaxWidth().height(54.dp),
            shape = RoundedCornerShape(14.dp),
        ) { Text("Continue with Google") }

        if (!EMAIL_CODES_ENABLED) {
            if (error != null) Text(error, style = MaterialTheme.typography.bodyMedium, color = colors.error)
            return@Column
        }

        Spacer(Modifier.height(4.dp))
        Text("Or sign in with an email code", style = MaterialTheme.typography.titleMedium, color = colors.onBackground)

        if (codeSentTo == null) {
            OutlinedTextField(
                value = email, onValueChange = { email = it.trim() },
                label = { Text("Email") }, singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                modifier = Modifier.fillMaxWidth(),
            )
            OutlinedButton(
                enabled = configured && !busy && email.contains("@") && email.contains("."),
                onClick = { onSendCode(email) },
                modifier = Modifier.fillMaxWidth().height(50.dp),
            ) { Text("Send code") }
        } else {
            Text("We sent a 6-digit code to $codeSentTo. It can take a minute; check spam too.",
                style = MaterialTheme.typography.bodyMedium, color = colors.onBackground.copy(alpha = 0.75f))
            OutlinedTextField(
                value = code, onValueChange = { code = it.filter(Char::isDigit).take(6) },
                label = { Text("Code") }, singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                modifier = Modifier.fillMaxWidth(),
            )
            Button(
                enabled = !busy && code.length == 6,
                onClick = { onVerifyCode(code) },
                modifier = Modifier.fillMaxWidth().height(50.dp),
            ) { Text("Verify and sign in") }
            TextButton(onClick = { code = ""; onChangeEmail() }) { Text("Use a different email") }
        }

        if (error != null) {
            Text(error, style = MaterialTheme.typography.bodyMedium, color = colors.error)
        }
    }
}
