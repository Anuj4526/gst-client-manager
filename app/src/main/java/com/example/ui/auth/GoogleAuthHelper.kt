package com.example.ui.auth

import android.content.Context
import android.util.Log
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.GetCredentialException
import androidx.credentials.exceptions.NoCredentialException
import com.example.R
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.android.libraries.identity.googleid.GoogleIdTokenParsingException
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.auth.auth
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext

private const val AUTH_TAG = "Auth"

suspend fun attemptAutoSignIn(
    context: Context,
    onSuccess: (FirebaseUser) -> Unit,
    onDone: () -> Unit
) {
    val credentialManager = CredentialManager.create(context)
    try {
        val webClientId = context.getString(R.string.default_web_client_id)
        val googleIdOption = GetGoogleIdOption.Builder()
            .setFilterByAuthorizedAccounts(true)
            .setServerClientId(webClientId)
            .setAutoSelectEnabled(true)
            .build()

        val request = GetCredentialRequest.Builder()
            .addCredentialOption(googleIdOption)
            .build()

        val result = credentialManager.getCredential(context = context, request = request)
        val user = exchangeCredentialWithFirebase(result.credential)
        if (user != null) {
            onSuccess(user)
        }
    } catch (_: NoCredentialException) {
        // No previously authorized Google account available; let user tap Sign in with Google.
    } catch (e: GetCredentialCancellationException) {
        Log.w(AUTH_TAG, "Auto sign-in cancelled by user", e)
    } catch (e: GetCredentialException) {
        Log.w(AUTH_TAG, "Auto sign-in unavailable: ${e.message}")
    } catch (e: Exception) {
        Log.w(AUTH_TAG, "Auto sign-in skipped: ${e.message}")
    } finally {
        onDone()
    }
}

suspend fun onGoogleSignInClicked(
    context: Context,
    onSuccess: (FirebaseUser) -> Unit,
    onCancel: () -> Unit,
    onError: (String) -> Unit
) {
    val credentialManager = CredentialManager.create(context)
    try {
        val webClientId = context.getString(R.string.default_web_client_id)
        val signInWithGoogleOption = GetSignInWithGoogleOption.Builder(webClientId)
            .build()

        val request = GetCredentialRequest.Builder()
            .addCredentialOption(signInWithGoogleOption)
            .build()

        val result = credentialManager.getCredential(context = context, request = request)
        val user = exchangeCredentialWithFirebase(result.credential)
        if (user != null) {
            onSuccess(user)
        } else {
            onError("Could not verify your Google credentials. Please try again.")
        }
    } catch (e: GetCredentialCancellationException) {
        Log.w(AUTH_TAG, "Google sign-in cancelled by user", e)
        onCancel()
    } catch (e: GetCredentialException) {
        Log.e(AUTH_TAG, "Credential Manager error during Google sign-in", e)
        onError(e.errorMessage?.toString() ?: "Google Sign-In failed. Please check your Google account and try again.")
    } catch (e: Exception) {
        Log.e(AUTH_TAG, "Unexpected error during Google sign-in", e)
        onError(e.localizedMessage ?: "Sign-in failed. Please try again.")
    }
}

suspend fun signOutFromFirebase(context: Context) {
    withContext(NonCancellable) {
        try {
            val credentialManager = CredentialManager.create(context)
            credentialManager.clearCredentialState(ClearCredentialStateRequest())
        } catch (e: Exception) {
            Log.w(AUTH_TAG, "Failed to clear Credential Manager state during sign-out", e)
        }
        Firebase.auth.signOut()
    }
}

private suspend fun exchangeCredentialWithFirebase(
    credential: androidx.credentials.Credential
): FirebaseUser? {
    if (credential is CustomCredential &&
        credential.type == GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
    ) {
        return try {
            val googleIdTokenCredential = GoogleIdTokenCredential.createFrom(credential.data)
            val firebaseCredential = GoogleAuthProvider.getCredential(googleIdTokenCredential.idToken, null)
            val authResult = Firebase.auth.signInWithCredential(firebaseCredential).await()
            authResult.user
        } catch (e: GoogleIdTokenParsingException) {
            Log.e(AUTH_TAG, "Received invalid Google ID token response", e)
            null
        }
    }
    Log.w(AUTH_TAG, "Unexpected credential type: ${credential.type}")
    return null
}
