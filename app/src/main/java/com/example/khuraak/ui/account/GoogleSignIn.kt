package com.example.khuraak.ui.account

import android.content.Context
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import com.example.khuraak.data.SupabaseConfig
import com.example.khuraak.domain.SyncMapping
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import java.util.UUID

/**
 * Shows Google's account picker and returns (ID token, raw nonce).
 * Google receives the SHA-256 of the nonce; Supabase checks the raw one.
 * [context] must be an Activity context.
 */
suspend fun requestGoogleIdToken(context: Context): Pair<String, String> {
    val rawNonce = UUID.randomUUID().toString()
    val option = GetSignInWithGoogleOption.Builder(SupabaseConfig.GOOGLE_WEB_CLIENT_ID)
        .setNonce(SyncMapping.sha256Hex(rawNonce))
        .build()
    val request = GetCredentialRequest.Builder().addCredentialOption(option).build()
    val credential = CredentialManager.create(context).getCredential(context, request).credential
    if (credential is CustomCredential &&
        credential.type == GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
    ) {
        return GoogleIdTokenCredential.createFrom(credential.data).idToken to rawNonce
    }
    throw IllegalStateException("Google didn't return a sign-in token")
}
