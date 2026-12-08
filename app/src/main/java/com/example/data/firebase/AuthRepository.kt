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
import com.example.util.isAppCheckOrIntegrityError
import com.example.util.verifyAppCheckToken
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential.Companion.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.auth.UserProfileChangeRequest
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
  data class Error(val message: String, val isSecurityCheckFailure: Boolean = false) : GoogleSignInOutcome
}

sealed interface EmailAuthOutcome {
  data class Success(val user: FirebaseUser, val verificationEmailSent: Boolean = false) : EmailAuthOutcome
  data class Error(val message: String, val isSecurityCheckFailure: Boolean = false) : EmailAuthOutcome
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

  suspend fun signInWithEmail(
    email: String,
    password: String,
    context: Context? = null,
  ): EmailAuthOutcome {
    val cleanEmail = email.trim()
    if (cleanEmail.isBlank() || !cleanEmail.contains("@")) {
      return EmailAuthOutcome.Error("Veuillez saisir une adresse e-mail valide.")
    }
    if (password.isBlank()) {
      return EmailAuthOutcome.Error("Veuillez saisir votre mot de passe.")
    }
    if (context != null) {
      val securityCheck = verifyAppCheckToken(context, forceRefresh = false)
      securityCheck.exceptionOrNull()?.let { secErr ->
        return EmailAuthOutcome.Error(
          message = toFrenchFirebaseMessage(secErr),
          isSecurityCheckFailure = true,
        )
      }
    }
    return try {
      val result = auth.signInWithEmailAndPassword(cleanEmail, password).await()
      val user = result.user
      if (user != null) {
        EmailAuthOutcome.Success(user)
      } else {
        EmailAuthOutcome.Error("Connexion impossible pour le moment. Veuillez réessayer.")
      }
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      Log.e(AUTH_TAG, "Email sign-in failed", e)
      EmailAuthOutcome.Error(
        message = toFrenchFirebaseMessage(e),
        isSecurityCheckFailure = isAppCheckOrIntegrityError(e),
      )
    }
  }

  suspend fun createAccountWithEmail(
    email: String,
    password: String,
    firstName: String,
    lastName: String,
    context: Context? = null,
  ): EmailAuthOutcome {
    val cleanEmail = email.trim()
    val cleanFirst = firstName.trim()
    val cleanLast = lastName.trim()
    if (cleanFirst.isBlank()) {
      return EmailAuthOutcome.Error("Veuillez saisir votre prénom.")
    }
    if (cleanEmail.isBlank() || !cleanEmail.contains("@")) {
      return EmailAuthOutcome.Error("Veuillez saisir une adresse e-mail valide.")
    }
    if (password.length < 6) {
      return EmailAuthOutcome.Error("Le mot de passe doit contenir au moins 6 caractères.")
    }
    if (context != null) {
      val securityCheck = verifyAppCheckToken(context, forceRefresh = false)
      securityCheck.exceptionOrNull()?.let { secErr ->
        return EmailAuthOutcome.Error(
          message = toFrenchFirebaseMessage(secErr),
          isSecurityCheckFailure = true,
        )
      }
    }
    return try {
      val result = auth.createUserWithEmailAndPassword(cleanEmail, password).await()
      val user = result.user
        ?: return EmailAuthOutcome.Error("Compte créé, mais ouverture de session impossible. Veuillez vous reconnecter.")

      val fullName = listOf(cleanFirst, cleanLast).filter { it.isNotEmpty() }.joinToString(" ")
      if (fullName.isNotBlank()) {
        runCatching {
          val profileUpdates =
            UserProfileChangeRequest.Builder().setDisplayName(fullName).build()
          user.updateProfile(profileUpdates).await()
        }.onFailure { err ->
          Log.w(AUTH_TAG, "Failed to update Firebase displayName: ${err.message}")
        }
      }

      val verificationSent =
        runCatching {
          user.sendEmailVerification().await()
          true
        }.getOrElse { err ->
          Log.w(AUTH_TAG, "Failed to send verification email: ${err.message}")
          false
        }

      EmailAuthOutcome.Success(user = user, verificationEmailSent = verificationSent)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      Log.e(AUTH_TAG, "Email sign-up failed", e)
      EmailAuthOutcome.Error(
        message = toFrenchFirebaseMessage(e),
        isSecurityCheckFailure = isAppCheckOrIntegrityError(e),
      )
    }
  }

  suspend fun sendEmailVerification(): Result<Unit> {
    val user =
      auth.currentUser
        ?: return Result.failure(IllegalStateException("Aucun utilisateur connecté."))
    return try {
      user.sendEmailVerification().await()
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      Log.w(AUTH_TAG, "Resend verification email failed: ${e.message}")
      Result.failure(e)
    }
  }

  suspend fun sendPasswordResetEmail(email: String): Result<Unit> {
    val cleanEmail = email.trim()
    if (cleanEmail.isBlank() || !cleanEmail.contains("@")) {
      return Result.failure(IllegalArgumentException("Veuillez saisir une adresse e-mail valide."))
    }
    return try {
      auth.sendPasswordResetEmail(cleanEmail).await()
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      Log.w(AUTH_TAG, "Password reset email failed: ${e.message}")
      Result.failure(e)
    }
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
          "Connexion Google temporairement indisponible. Utilisez votre adresse e-mail et mot de passe."
        )
      }
    if (clientId.isBlank()) {
      return GoogleSignInOutcome.Error(
        "Connexion Google temporairement indisponible. Utilisez votre adresse e-mail et mot de passe."
      )
    }

    val securityCheck = verifyAppCheckToken(context, forceRefresh = false)
    securityCheck.exceptionOrNull()?.let { secErr ->
      return GoogleSignInOutcome.Error(
        message = toFrenchFirebaseMessage(secErr),
        isSecurityCheckFailure = true,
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
          GoogleSignInOutcome.Error("Connexion Google incomplète. Veuillez réessayer.")
        }
      } else {
        GoogleSignInOutcome.Error("Impossible de finaliser la connexion Google. Veuillez réessayer.")
      }
    } catch (e: GetCredentialCancellationException) {
      Log.w(AUTH_TAG, "Google Sign-In cancelled or dismissed: ${e.message}", e)
      GoogleSignInOutcome.Cancelled
    } catch (e: CancellationException) {
      throw e
    } catch (e: NoCredentialException) {
      Log.w(AUTH_TAG, "No Google credential available on device: ${e.message}", e)
      GoogleSignInOutcome.Error(
        "Aucun compte Google disponible sur cet appareil. Utilisez la connexion par e-mail/mot de passe ou ajoutez un compte Google."
      )
    } catch (e: Exception) {
      Log.e(AUTH_TAG, "Google Sign-In failed", e)
      GoogleSignInOutcome.Error(
        message = toFrenchFirebaseMessage(e),
        isSecurityCheckFailure = isAppCheckOrIntegrityError(e),
      )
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
