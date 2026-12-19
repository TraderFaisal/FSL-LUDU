package com.example.auth

import android.annotation.SuppressLint
import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.util.Log
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.GetCredentialException
import androidx.credentials.exceptions.NoCredentialException
import com.example.firebase.FirebaseConfigState
import com.example.firebase.FirebaseConfigStatus
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential.Companion.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
import com.google.firebase.Firebase
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseAuthException
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.auth.auth
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext

private const val TAG = "GoogleAuthManager"

tailrec fun Context?.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

fun FirebaseAuth.authStateFlow(): Flow<FirebaseUser?> = callbackFlow {
    val listener = FirebaseAuth.AuthStateListener { firebaseAuth ->
        trySend(firebaseAuth.currentUser)
    }
    addAuthStateListener(listener)
    trySend(currentUser)
    awaitClose { removeAuthStateListener(listener) }
}

object GoogleAuthManager {

    private fun safeFirebaseAuth(context: Context? = null): FirebaseAuth? {
        if (context != null) {
            val status = FirebaseConfigStatus.current(context)
            if (!status.isAvailable || !FirebaseConfigStatus.isInitialized(context)) {
                return null
            }
        }
        return runCatching { Firebase.auth }.getOrNull()
    }

    fun isGoogleSignInAvailable(context: Context): Boolean {
        val status = FirebaseConfigStatus.current(context)
        return status.isGoogleSignInReady && resolveDefaultWebClientId(context) != null
    }

    fun attemptAutoSignIn(
        context: Context,
        credentialManager: CredentialManager,
        scope: CoroutineScope,
        onAuthSuccess: (FirebaseUser) -> Unit,
        onUnauthenticated: () -> Unit
    ) {
        val auth = safeFirebaseAuth(context) ?: run {
            Log.i(TAG, "Firebase unavailable; skipping silent auto-sign-in (Guest Mode supported)")
            onUnauthenticated()
            return
        }
        val current = auth.currentUser
        if (current != null) {
            onAuthSuccess(current)
            return
        }
        val activity = context.findActivity() ?: run {
            onUnauthenticated()
            return
        }
        val clientId = resolveDefaultWebClientId(context) ?: run {
            Log.w(TAG, "Missing default_web_client_id for silent auto-sign-in")
            onUnauthenticated()
            return
        }
        val googleIdOption = GetGoogleIdOption.Builder()
            .setFilterByAuthorizedAccounts(true)
            .setServerClientId(clientId)
            .setAutoSelectEnabled(true)
            .build()
        val request = GetCredentialRequest.Builder()
            .addCredentialOption(googleIdOption)
            .build()

        scope.launch {
            try {
                val cred = credentialManager.getCredential(activity, request).credential
                if (cred is CustomCredential && cred.type == TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
                    val token = GoogleIdTokenCredential.createFrom(cred.data).idToken
                    val result = auth.signInWithCredential(
                        GoogleAuthProvider.getCredential(token, null)
                    ).await()
                    val user = result.user
                    if (user != null) onAuthSuccess(user) else onUnauthenticated()
                } else {
                    onUnauthenticated()
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w(TAG, "Silent auto-sign-in skipped (${e.javaClass.simpleName}): ${e.message}")
                onUnauthenticated()
            }
        }
    }

    fun onGoogleSignInClicked(
        context: Context,
        credentialManager: CredentialManager,
        scope: CoroutineScope,
        onAuthSuccess: (FirebaseUser) -> Unit,
        onAuthError: (String) -> Unit,
        onAuthCancelled: () -> Unit = {}
    ) {
        val activity = context.findActivity() ?: run {
            onAuthError("Unable to launch Google Sign-In without an Activity context.")
            return
        }
        val configState = FirebaseConfigStatus.current(context)
        if (configState !is FirebaseConfigState.Available) {
            onAuthError(configState.userMessage)
            return
        }
        val auth = safeFirebaseAuth(context) ?: run {
            onAuthError("Google Sign-In is unavailable in this build. Please continue as Guest.")
            return
        }
        val clientId = resolveDefaultWebClientId(context) ?: run {
            onAuthError(
                "Google Sign-In is not configured for this build (missing client ID). Please continue as Guest."
            )
            return
        }
        val signInOption = GetSignInWithGoogleOption.Builder(serverClientId = clientId).build()
        val request = GetCredentialRequest.Builder()
            .addCredentialOption(signInOption)
            .build()

        scope.launch {
            try {
                val cred = credentialManager.getCredential(activity, request).credential
                if (cred is CustomCredential && cred.type == TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
                    val token = GoogleIdTokenCredential.createFrom(cred.data).idToken
                    val result = auth.signInWithCredential(
                        GoogleAuthProvider.getCredential(token, null)
                    ).await()
                    val user = result.user
                    if (user != null) {
                        onAuthSuccess(user)
                    } else {
                        onAuthError("Firebase Authentication did not return a user.")
                    }
                } else {
                    onAuthError("Unexpected credential type received from Google.")
                }
            } catch (e: GetCredentialCancellationException) {
                Log.w(TAG, "Google Sign-In cancelled or dismissed: ${e.message}", e)
                onAuthCancelled()
            } catch (e: NoCredentialException) {
                Log.e(TAG, "No Google credential available", e)
                onAuthError(
                    "No Google account is available on this device, or this APK's SHA-1 fingerprint is not registered in Firebase."
                )
            } catch (e: GetCredentialException) {
                Log.e(TAG, "CredentialManager error (${e.type})", e)
                val msg = e.errorMessage?.toString().orEmpty()
                val hint = if (msg.contains("DEVELOPER_ERROR", ignoreCase = true) ||
                    Regex("(?:code|error|status)[:\\s]*10\\b|\\[10\\]", RegexOption.IGNORE_CASE).containsMatchIn(msg) ||
                    msg.contains("sha-1", ignoreCase = true) ||
                    msg.contains("sha1", ignoreCase = true)
                ) {
                    "Google Sign-In rejected this APK signature (DEVELOPER_ERROR). Rebuild with the Firebase-registered debug keystore or add this APK's SHA-1 in Firebase Console."
                } else {
                    msg.ifBlank { "Google Sign-In failed (${e.type}). Please check Google Play Services and internet connection." }
                }
                onAuthError(hint)
            } catch (e: FirebaseAuthException) {
                Log.e(TAG, "FirebaseAuth error (${e.errorCode})", e)
                onAuthError(e.localizedMessage ?: "Firebase Sign-In failed (${e.errorCode}).")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Google Sign-In failed", e)
                onAuthError(e.localizedMessage ?: "Google Sign-In failed.")
            }
        }
    }

    fun signOut(
        credentialManager: CredentialManager,
        scope: CoroutineScope,
        onBeforeAuthSignOut: suspend () -> Unit = {},
        onSignOutComplete: () -> Unit = {}
    ) {
        scope.launch {
            withContext(NonCancellable) {
                try {
                    onBeforeAuthSignOut()
                } catch (e: Exception) {
                    Log.w(TAG, "Pre-signout cleanup warning: ${e.message}")
                }
                try {
                    credentialManager.clearCredentialState(ClearCredentialStateRequest())
                } catch (e: Exception) {
                    Log.w(TAG, "Failed to clear CredentialManager state: ${e.message}")
                } finally {
                    safeFirebaseAuth()?.signOut()
                    onSignOutComplete()
                }
            }
        }
    }

    suspend fun deleteAccountWithCleanup(
        credentialManager: CredentialManager,
        onDeleteCloudData: suspend (uid: String) -> Unit
    ): Result<Unit> {
        return try {
            val auth = safeFirebaseAuth()
                ?: return Result.failure(IllegalStateException("Firebase is not initialized."))
            val user = auth.currentUser
                ?: return Result.failure(IllegalStateException("No signed-in user."))
            val uid = user.uid
            withContext(NonCancellable) {
                onDeleteCloudData(uid)
                user.delete().await()
                runCatching { credentialManager.clearCredentialState(ClearCredentialStateRequest()) }
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Account deletion failed", e)
            Result.failure(e)
        }
    }

    @SuppressLint("DiscouragedApi")
    private fun resolveDefaultWebClientId(context: Context): String? {
        val resId = context.resources.getIdentifier(
            "default_web_client_id",
            "string",
            context.packageName
        )
        if (resId == 0) return null
        return runCatching { context.getString(resId) }
            .getOrNull()
            ?.trim()
            ?.takeIf { it.isNotEmpty() }
    }
}
