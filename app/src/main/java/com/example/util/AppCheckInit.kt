package com.example.util

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.util.Log
import com.example.BuildConfig
import com.google.firebase.FirebaseApp
import com.google.firebase.appcheck.FirebaseAppCheck
import com.google.firebase.appcheck.debug.DebugAppCheckProviderFactory
import com.google.firebase.appcheck.playintegrity.PlayIntegrityAppCheckProviderFactory
import java.security.MessageDigest
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.tasks.await

private const val TAG = "AppCheckInit"

// App Check contract keys defined by Firebase SDK and test harness. Do not rename.
private const val DEBUG_TOKEN_EXTRA = "FIREBASE_APPCHECK_DEBUG_TOKEN"
private const val DEBUG_STORE_PREFIX = "com.google.firebase.appcheck.debug.store."
private const val DEBUG_SECRET_KEY = "com.google.firebase.appcheck.debug.DEBUG_SECRET"

enum class AppCheckVerificationStatus(val label: String) {
  PENDING("En attente"),
  VERIFIED("Vérifié"),
  FAILED("Refusé"),
}

data class AppCheckDiagnosticInfo(
  val isInitialized: Boolean,
  val isDebugBuild: Boolean,
  val packageName: String,
  val projectId: String,
  val providerName: String,
  val buildTypeLabel: String = if (isDebugBuild) "DEBUG" else "RELEASE",
  val verificationStatus: AppCheckVerificationStatus = AppCheckVerificationStatus.PENDING,
  val lastVerifiedAtMillis: Long? = null,
  val lastRefusalCause: String? = null,
  val lastRawException: String? = null,
  val signingSha256: String = "",
)

object AppCheckCoordinator {
  private val lock = Any()
  @Volatile private var configured = false

  private val _diagnosticState =
    MutableStateFlow(
      AppCheckDiagnosticInfo(
        isInitialized = false,
        isDebugBuild = BuildConfig.DEBUG,
        packageName = "com.aistudio.longrichpro.krvmpq",
        projectId = "gen-lang-client-0872058054",
        providerName =
          if (BuildConfig.DEBUG) "DebugAppCheckProviderFactory (Développement)"
          else "PlayIntegrityAppCheckProviderFactory (Production)",
      )
    )
  val diagnosticState: StateFlow<AppCheckDiagnosticInfo> = _diagnosticState.asStateFlow()

  fun isConfigured(): Boolean = configured

  fun configureOnce(context: Context, intent: Intent?): Boolean {
    val appContext = context.applicationContext ?: context
    if (configured) {
      refreshSnapshot(appContext)
      return true
    }
    synchronized(lock) {
      if (configured) {
        refreshSnapshot(appContext)
        return true
      }
      try {
        if (FirebaseApp.getApps(appContext).isEmpty()) {
          FirebaseApp.initializeApp(appContext)
        }
        val app = FirebaseApp.getApps(appContext).firstOrNull()
        if (app == null) {
          val cause =
            "FirebaseApp n'a pas pu être initialisé pour ${appContext.packageName}. Vérifiez app/google-services.json."
          Log.e(TAG, cause)
          _diagnosticState.value =
            _diagnosticState.value.copy(
              isInitialized = false,
              packageName = appContext.packageName,
              signingSha256 = computeSigningSha256(appContext),
              verificationStatus = AppCheckVerificationStatus.FAILED,
              lastRefusalCause = cause,
            )
          return false
        }

        val appCheck = FirebaseAppCheck.getInstance(app)
        if (BuildConfig.DEBUG) {
          // Only persist an explicit test-harness / CI token if supplied in the launch Intent.
          // Never invent/fabricate UUID tokens manually.
          val intentToken = intent?.getStringExtra(DEBUG_TOKEN_EXTRA)?.trim()
          if (!intentToken.isNullOrEmpty()) {
            val prefs =
              appContext.getSharedPreferences(
                "$DEBUG_STORE_PREFIX${app.persistenceKey}",
                Context.MODE_PRIVATE,
              )
            // Synchronous commit() guarantees the secret is stored BEFORE provider factory install.
            prefs.edit().putString(DEBUG_SECRET_KEY, intentToken).commit()
          }
          appCheck.installAppCheckProviderFactory(DebugAppCheckProviderFactory.getInstance())
          Log.d(
            TAG,
            "DebugAppCheckProviderFactory installed once for project=${app.options.projectId}, package=${appContext.packageName}.",
          )
        } else {
          appCheck.installAppCheckProviderFactory(
            PlayIntegrityAppCheckProviderFactory.getInstance()
          )
          Log.d(
            TAG,
            "PlayIntegrityAppCheckProviderFactory installed once for project=${app.options.projectId}, package=${appContext.packageName}.",
          )
        }
        configured = true
        refreshSnapshot(appContext)
        return true
      } catch (e: Exception) {
        Log.e(TAG, "Failed to initialize Firebase App Check", e)
        _diagnosticState.value =
          _diagnosticState.value.copy(
            isInitialized = false,
            packageName = appContext.packageName,
            signingSha256 = computeSigningSha256(appContext),
            verificationStatus = AppCheckVerificationStatus.FAILED,
            lastRefusalCause = classifyAppCheckFailure(e, BuildConfig.DEBUG),
            lastRawException = e.message ?: e::class.java.simpleName,
          )
        return false
      }
    }
  }

  internal fun refreshSnapshot(context: Context) {
    val appContext = context.applicationContext ?: context
    val app = FirebaseApp.getApps(appContext).firstOrNull()
    val projectId = app?.options?.projectId ?: "gen-lang-client-0872058054"
    val sha256 = computeSigningSha256(appContext)
    val current = _diagnosticState.value
    _diagnosticState.value =
      current.copy(
        isInitialized = configured && app != null,
        isDebugBuild = BuildConfig.DEBUG,
        packageName = appContext.packageName,
        projectId = projectId,
        providerName =
          if (BuildConfig.DEBUG) "DebugAppCheckProviderFactory (Développement)"
          else "PlayIntegrityAppCheckProviderFactory (Production)",
        buildTypeLabel = if (BuildConfig.DEBUG) "DEBUG" else "RELEASE",
        signingSha256 = sha256.ifBlank { current.signingSha256 },
      )
  }

  internal fun recordVerificationSuccess(context: Context) {
    refreshSnapshot(context)
    _diagnosticState.value =
      _diagnosticState.value.copy(
        verificationStatus = AppCheckVerificationStatus.VERIFIED,
        lastVerifiedAtMillis = System.currentTimeMillis(),
        lastRefusalCause = null,
        lastRawException = null,
      )
  }

  internal fun recordVerificationFailure(context: Context, error: Throwable) {
    refreshSnapshot(context)
    _diagnosticState.value =
      _diagnosticState.value.copy(
        verificationStatus = AppCheckVerificationStatus.FAILED,
        lastRefusalCause = classifyAppCheckFailure(error, BuildConfig.DEBUG),
        lastRawException = error.message ?: error::class.java.simpleName,
      )
  }

  /** Used strictly in unit/Robolectric tests to reset the single-initialization guard between tests. */
  internal fun resetForTesting() {
    synchronized(lock) {
      configured = false
      _diagnosticState.value =
        AppCheckDiagnosticInfo(
          isInitialized = false,
          isDebugBuild = BuildConfig.DEBUG,
          packageName = "com.aistudio.longrichpro.krvmpq",
          projectId = "gen-lang-client-0872058054",
          providerName =
            if (BuildConfig.DEBUG) "DebugAppCheckProviderFactory (Développement)"
            else "PlayIntegrityAppCheckProviderFactory (Production)",
        )
    }
  }
}

fun configureAppCheck(context: Context, intent: Intent?) {
  AppCheckCoordinator.configureOnce(context, intent)
}

fun getAppCheckDiagnosticInfo(context: Context): AppCheckDiagnosticInfo {
  val appContext = context.applicationContext ?: context
  if (FirebaseApp.getApps(appContext).isEmpty()) {
    runCatching { FirebaseApp.initializeApp(appContext) }
  }
  AppCheckCoordinator.refreshSnapshot(appContext)
  return AppCheckCoordinator.diagnosticState.value
}

/**
 * Reads the real Firebase App Check Debug Secret stored by the Firebase SDK in SharedPreferences.
 * Strictly returns null in RELEASE builds or if the SDK has not yet generated/received a secret.
 * NEVER fabricates or invents a fallback UUID token.
 */
fun readSdkDebugSecret(context: Context): String? {
  if (!BuildConfig.DEBUG) return null
  val appContext = context.applicationContext ?: context
  if (FirebaseApp.getApps(appContext).isEmpty()) {
    runCatching { FirebaseApp.initializeApp(appContext) }
  }
  val app = FirebaseApp.getApps(appContext).firstOrNull() ?: return null
  val prefs =
    appContext.getSharedPreferences(
      "$DEBUG_STORE_PREFIX${app.persistenceKey}",
      Context.MODE_PRIVATE,
    )
  return prefs.getString(DEBUG_SECRET_KEY, null)?.trim()?.takeIf { it.isNotEmpty() }
}

@Suppress("DEPRECATION")
fun computeSigningSha256(context: Context): String {
  val appContext = context.applicationContext ?: context
  return runCatching {
    val pm = appContext.packageManager
    val pkg = appContext.packageName
    val signatures =
      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
        val info = pm.getPackageInfo(pkg, PackageManager.GET_SIGNING_CERTIFICATES)
        val signingInfo = info.signingInfo
        if (signingInfo == null) emptyArray()
        else if (signingInfo.hasMultipleSigners()) signingInfo.apkContentsSigners
        else signingInfo.signingCertificateHistory
      } else {
        pm.getPackageInfo(pkg, PackageManager.GET_SIGNATURES).signatures ?: emptyArray()
      }
    val certBytes = signatures.firstOrNull()?.toByteArray() ?: return "Indisponible (test/émulateur)"
    val digest = MessageDigest.getInstance("SHA-256").digest(certBytes)
    digest.joinToString(":") { byte -> "%02X".format(byte) }
  }.getOrElse {
    "Indisponible (test/émulateur)"
  }
}

fun classifyAppCheckFailure(error: Throwable, isDebugBuild: Boolean = BuildConfig.DEBUG): String {
  val msg =
    generateSequence(error) { it.cause }
      .mapNotNull { it.message }
      .joinToString(" | ")
  return when {
    msg.contains("UnknownHost", ignoreCase = true) ||
      msg.contains("network", ignoreCase = true) ||
      msg.contains("Unable to resolve host", ignoreCase = true) ||
      msg.contains("timeout", ignoreCase = true) ->
      "Connexion Internet requise pour valider le contrôle de sécurité auprès du serveur."
    isDebugBuild &&
      (msg.contains("403", ignoreCase = true) ||
        msg.contains("App attestation failed", ignoreCase = true) ||
        msg.contains("App Check token is invalid", ignoreCase = true) ||
        msg.contains("PERMISSION_DENIED", ignoreCase = true) ||
        msg.contains("unregistered", ignoreCase = true)) ->
      "Cet appareil de test DEBUG n'est pas encore autorisé : copiez le Debug Token SDK ci-dessous et ajoutez-le dans Firebase Console > App Check > com.aistudio.longrichpro.krvmpq > Gérer les jetons de débogage."
    !isDebugBuild &&
      (msg.contains("403", ignoreCase = true) ||
        msg.contains("integrity", ignoreCase = true) ||
        msg.contains("attestation", ignoreCase = true) ||
        msg.contains("App Check", ignoreCase = true)) ->
      "Vérification Play Integrity refusée : vérifiez que l'empreinte SHA-256 du certificat de signature est déclarée dans Firebase Console et que le réglage Play Integrity exige PLAY_RECOGNIZED sans imposer LICENSED."
    else ->
      msg.ifBlank { "Échec de vérification de sécurité." }
  }
}

fun isAppCheckOrIntegrityError(error: Throwable): Boolean {
  val combined =
    generateSequence(error) { it.cause }
      .mapNotNull { it.message }
      .joinToString(" ")
  return combined.contains("App Check", ignoreCase = true) ||
    combined.contains("AppCheck", ignoreCase = true) ||
    combined.contains("integrity", ignoreCase = true) ||
    combined.contains("attestation", ignoreCase = true)
}

suspend fun verifyAppCheckToken(context: Context, forceRefresh: Boolean = false): Result<Unit> {
  val appContext = context.applicationContext ?: context
  return try {
    if (!AppCheckCoordinator.isConfigured()) {
      AppCheckCoordinator.configureOnce(appContext, null)
    }
    val app = FirebaseApp.getApps(appContext).firstOrNull()
    if (app == null) {
      AppCheckCoordinator.recordVerificationFailure(
        appContext,
        IllegalStateException("FirebaseApp non initialisé"),
      )
      return Result.failure(IllegalStateException("Service de sécurité indisponible."))
    }
    val tokenResult = FirebaseAppCheck.getInstance(app).getAppCheckToken(forceRefresh).await()
    if (tokenResult.token.isBlank()) {
      val err = IllegalStateException("Vérification de sécurité indisponible.")
      AppCheckCoordinator.recordVerificationFailure(appContext, err)
      Result.failure(err)
    } else {
      AppCheckCoordinator.recordVerificationSuccess(appContext)
      Result.success(Unit)
    }
  } catch (e: CancellationException) {
    throw e
  } catch (e: Exception) {
    Log.e(TAG, "App Check token retrieval failed", e)
    AppCheckCoordinator.recordVerificationFailure(appContext, e)
    Result.failure(e)
  }
}
