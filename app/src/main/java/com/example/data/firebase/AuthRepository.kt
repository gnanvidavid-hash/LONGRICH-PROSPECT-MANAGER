package com.example.data.firebase

import android.app.Activity
import android.content.Context
import android.util.Log
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.NoCredentialException
import com.example.R
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential.Companion.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.auth.auth
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext

private const val AUTH_TAG = "Auth"

sealed interface GoogleSignInOutcome {
  data class Success(val user: FirebaseUser) : GoogleSignInOutcome
  data object Cancelled : GoogleSignInOutcome
  data class Error(val message: String) : GoogleSignInOutcome
}

class AuthRepository(
  private val auth: FirebaseAuth = Firebase.auth,
) {
  fun currentUser(): FirebaseUser? = auth.currentUser

  fun observeAuthState(): Flow<FirebaseUser?> =
    callbackFlow {
      trySend(auth.currentUser)
      val listener = FirebaseAuth.AuthStateListener { firebaseAuth ->
        trySend(firebaseAuth.currentUser)
      }
      auth.addAuthStateListener(listener)
      awaitClose { auth.removeAuthStateListener(listener) }
    }

  suspend fun attemptAutoSignIn(context: Context): FirebaseUser? {
    auth.currentUser?.let { return it }
    val clientId =
      runCatching { context.getString(R.string.default_web_client_id) }.getOrNull()
        ?.takeIf { it.isNotBlank() } ?: return null
    val credentialManager = CredentialManager.create(context)
    val googleIdOption =
      GetGoogleIdOption.Builder()
        .setFilterByAuthorizedAccounts(true)
        .setServerClientId(clientId)
        .setAutoSelectEnabled(true)
        .build()
    // Strictly one credential option per GetCredentialRequest (API 36 bottom sheet safety)
    val request = GetCredentialRequest.Builder().addCredentialOption(googleIdOption).build()
    return try {
      val cred = credentialManager.getCredential(context, request).credential
      if (cred is CustomCredential && cred.type == TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
        val token = GoogleIdTokenCredential.createFrom(cred.data).idToken
        val result = auth.signInWithCredential(GoogleAuthProvider.getCredential(token, null)).await()
        result.user
      } else {
        null
      }
    } catch (e: CancellationException) {
      throw e
    } catch (e: NoCredentialException) {
      Log.d(AUTH_TAG, "No authorized Google credential for silent sign-in: ${e.message}")
      null
    } catch (e: Exception) {
      Log.d(AUTH_TAG, "Silent auto sign-in skipped: ${e.message}")
      null
    }
  }

  suspend fun signInWithGoogle(context: Context): GoogleSignInOutcome {
    val clientId =
      try {
        context.getString(R.string.default_web_client_id)
      } catch (e: Exception) {
        return GoogleSignInOutcome.Error(
          "Configuration Google Sign-In manquante (default_web_client_id introuvable)."
        )
      }
    if (clientId.isBlank()) {
      return GoogleSignInOutcome.Error(
        "Client Web Google non configuré. Vérifiez google-services.json."
      )
    }

    val credentialManager = CredentialManager.create(context)
    val signInOption = GetSignInWithGoogleOption.Builder(serverClientId = clientId).build()
    // Strictly one credential option per GetCredentialRequest
    val request = GetCredentialRequest.Builder().addCredentialOption(signInOption).build()
    val uiContext = (context as? Activity) ?: context

    return try {
      val cred = credentialManager.getCredential(uiContext, request).credential
      if (cred is CustomCredential && cred.type == TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
        val token = GoogleIdTokenCredential.createFrom(cred.data).idToken
        val result = auth.signInWithCredential(GoogleAuthProvider.getCredential(token, null)).await()
        val user = result.user
        if (user != null) {
          GoogleSignInOutcome.Success(user)
        } else {
          GoogleSignInOutcome.Error("Connexion Google réussie, mais session Firebase vide.")
        }
      } else {
        GoogleSignInOutcome.Error("Type d'identifiant Google inattendu.")
      }
    } catch (e: GetCredentialCancellationException) {
      Log.w(AUTH_TAG, "Google Sign-In cancelled or dismissed: ${e.message}", e)
      GoogleSignInOutcome.Cancelled
    } catch (e: CancellationException) {
      throw e
    } catch (e: NoCredentialException) {
      Log.w(AUTH_TAG, "No Google credential available on device: ${e.message}", e)
      GoogleSignInOutcome.Error(
        "Aucun compte Google disponible sur cet appareil. Ajoutez un compte Google dans les paramètres Android ou vérifiez le SHA-1 dans Firebase Console."
      )
    } catch (e: Exception) {
      Log.e(AUTH_TAG, "Google Sign-In failed", e)
      GoogleSignInOutcome.Error(toFrenchFirebaseMessage(e))
    }
  }

  suspend fun reloadEmailVerificationStatus(): Boolean {
    val user = auth.currentUser ?: return false
    return try {
      user.reload().await()
      auth.currentUser?.isEmailVerified ?: false
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      Log.w(AUTH_TAG, "Failed to reload Firebase user: ${e.message}")
      user.isEmailVerified
    }
  }

  suspend fun signOut(context: Context) {
    withContext(NonCancellable) {
      val credentialManager = CredentialManager.create(context)
      try {
        credentialManager.clearCredentialState(ClearCredentialStateRequest())
      } catch (e: Exception) {
        Log.w(AUTH_TAG, "Failed to clear credential state: ${e.message}")
      } finally {
        auth.signOut()
      }
    }
  }
}
