package com.example.network

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.util.Log
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.ClearCredentialException
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.GetCredentialException
import androidx.credentials.exceptions.NoCredentialException
import com.example.R
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.firebase.Firebase
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.auth.auth
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext

private const val TAG = "AuthHelper"

tailrec fun Context?.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

/**
 * Attempts silent Google sign-in at app startup using authorized accounts only.
 * Never throws or blocks the user with a popup if no credential is cached.
 */
suspend fun attemptAutoSignIn(context: Context): Boolean {
    if (Firebase.auth.currentUser != null) return true
    val activity = context.findActivity() ?: return false
    val webClientId = runCatching {
        context.getString(R.string.default_web_client_id)
    }.getOrNull().orEmpty()
    if (webClientId.isBlank()) {
        Log.w(TAG, "default_web_client_id missing; skipping auto sign-in")
        return false
    }

    return try {
        val credentialManager = CredentialManager.create(activity)
        val googleIdOption = GetGoogleIdOption.Builder()
            .setServerClientId(webClientId)
            .setFilterByAuthorizedAccounts(true)
            .setAutoSelectEnabled(true)
            .build()
        val request = GetCredentialRequest.Builder()
            .addCredentialOption(googleIdOption)
            .build()
        val response = credentialManager.getCredential(activity, request)
        val credential = response.credential
        if (credential is CustomCredential &&
            credential.type == GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
        ) {
            val idToken = GoogleIdTokenCredential.createFrom(credential.data).idToken
            Firebase.auth.signInWithCredential(
                GoogleAuthProvider.getCredential(idToken, null)
            ).await()
            true
        } else {
            false
        }
    } catch (e: CancellationException) {
        throw e
    } catch (e: NoCredentialException) {
        Log.d(TAG, "No authorized Google account cached for silent sign-in")
        false
    } catch (e: GetCredentialCancellationException) {
        Log.w(TAG, "Silent Google sign-in cancelled", e)
        false
    } catch (e: GetCredentialException) {
        Log.w(TAG, "Silent Google sign-in failed", e)
        false
    } catch (e: Exception) {
        Log.w(TAG, "Firebase credential exchange failed during auto sign-in", e)
        false
    }
}

/**
 * Interactive Google Sign-In flow launched from the visible "Sign in with Google" button.
 */
suspend fun signInWithGoogle(context: Context): Result<String> {
    val activity = context.findActivity()
        ?: return Result.failure(IllegalStateException("Activity context unavailable"))
    val webClientId = runCatching {
        context.getString(R.string.default_web_client_id)
    }.getOrNull().orEmpty()
    if (webClientId.isBlank()) {
        return Result.failure(IllegalStateException("Google Sign-In is not configured"))
    }

    return try {
        val credentialManager = CredentialManager.create(activity)
        val signInOption = GetSignInWithGoogleOption.Builder(webClientId).build()
        val request = GetCredentialRequest.Builder()
            .addCredentialOption(signInOption)
            .build()
        val response = credentialManager.getCredential(activity, request)
        val credential = response.credential
        if (credential is CustomCredential &&
            credential.type == GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
        ) {
            val googleCred = GoogleIdTokenCredential.createFrom(credential.data)
            val result = Firebase.auth.signInWithCredential(
                GoogleAuthProvider.getCredential(googleCred.idToken, null)
            ).await()
            val uid = result.user?.uid
                ?: return Result.failure(IllegalStateException("Sign-in succeeded without user"))
            Result.success(uid)
        } else {
            Result.failure(IllegalStateException("Unexpected credential type returned"))
        }
    } catch (e: CancellationException) {
        throw e
    } catch (e: GetCredentialCancellationException) {
        Log.w(TAG, "User cancelled Google Sign-In")
        Result.failure(IllegalStateException("Sign-in cancelled"))
    } catch (e: NoCredentialException) {
        Log.w(TAG, "No Google account available on device", e)
        Result.failure(IllegalStateException("No Google account found on this device"))
    } catch (e: GetCredentialException) {
        Log.e(TAG, "CredentialManager sign-in failed", e)
        Result.failure(IllegalStateException("Google Sign-In failed: ${e.message ?: "try again"}"))
    } catch (e: Exception) {
        Log.e(TAG, "Firebase sign-in failed", e)
        Result.failure(IllegalStateException("Authentication error: ${e.message ?: "try again"}"))
    }
}

/**
 * Signs out of Firebase Auth and clears Credential Manager state cleanly.
 */
suspend fun signOutGoogle(context: Context) {
    withContext(NonCancellable) {
        Firebase.auth.signOut()
        try {
            CredentialManager.create(context.applicationContext)
                .clearCredentialState(ClearCredentialStateRequest())
        } catch (e: ClearCredentialException) {
            Log.w(TAG, "Failed to clear credential state", e)
        }
    }
}

fun sanitizeDisplayName(raw: String?): String {
    val cleaned = raw?.trim()?.replace(Regex("\\s+"), " ").orEmpty()
    val fallback = if (cleaned.isBlank()) "RACER" else cleaned
    return fallback.take(24)
}
