package com.example.util

import android.content.Context
import android.content.Intent
import android.util.Log
import com.example.BuildConfig
import com.google.firebase.FirebaseApp
import com.google.firebase.appcheck.FirebaseAppCheck
import com.google.firebase.appcheck.debug.DebugAppCheckProviderFactory
import com.google.firebase.appcheck.playintegrity.PlayIntegrityAppCheckProviderFactory
import kotlinx.coroutines.tasks.await

private const val TAG = "AppCheckInit"

// App Check contract keys defined by Firebase SDK and test harness. Do not rename.
private const val DEBUG_TOKEN_EXTRA = "FIREBASE_APPCHECK_DEBUG_TOKEN"
private const val DEBUG_STORE_PREFIX = "com.google.firebase.appcheck.debug.store."
private const val DEBUG_SECRET_KEY = "com.google.firebase.appcheck.debug.DEBUG_SECRET"

data class AppCheckDiagnosticInfo(
  val isInitialized: Boolean,
  val isDebugBuild: Boolean,
  val packageName: String,
  val projectId: String,
  val providerName: String,
)

object AppCheckCoordinator {
  private val lock = Any()
  @Volatile private var configured = false

  fun isConfigured(): Boolean = configured

  fun configureOnce(context: Context, intent: Intent?): Boolean {
    if (configured) {
      return true
    }
    synchronized(lock) {
      if (configured) {
        return true
      }
      val appContext = context.applicationContext ?: context
      try {
        if (FirebaseApp.getApps(appContext).isEmpty()) {
          FirebaseApp.initializeApp(appContext)
        }
        val app = FirebaseApp.getApps(appContext).firstOrNull()
        if (app == null) {
          Log.e(
            TAG,
            "FirebaseApp could not be initialized for ${appContext.packageName}. Check app/google-services.json.",
          )
          return false
        }

        val appCheck = FirebaseAppCheck.getInstance(app)
        if (BuildConfig.DEBUG) {
          // Only persist an explicit test-harness / CI token if supplied in the launch Intent.
          // Never generate fake tokens or expose debug secrets in user-facing screens.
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
        return true
      } catch (e: Exception) {
        Log.e(TAG, "Failed to initialize Firebase App Check", e)
        return false
      }
    }
  }

  /** Used strictly in unit/Robolectric tests to reset the single-initialization guard between tests. */
  internal fun resetForTesting() {
    synchronized(lock) {
      configured = false
    }
  }
}

fun configureAppCheck(context: Context, intent: Intent?) {
  AppCheckCoordinator.configureOnce(context, intent)
}

fun getAppCheckDiagnosticInfo(context: Context): AppCheckDiagnosticInfo {
  val appContext = context.applicationContext ?: context
  if (FirebaseApp.getApps(appContext).isEmpty()) {
    FirebaseApp.initializeApp(appContext)
  }
  val app = FirebaseApp.getApps(appContext).firstOrNull()
  val projectId = app?.options?.projectId ?: "gen-lang-client-0872058054"
  val providerName =
    if (BuildConfig.DEBUG) {
      "DebugAppCheckProviderFactory (Développement)"
    } else {
      "PlayIntegrityAppCheckProviderFactory (Production)"
    }
  return AppCheckDiagnosticInfo(
    isInitialized = AppCheckCoordinator.isConfigured() && app != null,
    isDebugBuild = BuildConfig.DEBUG,
    packageName = appContext.packageName,
    projectId = projectId,
    providerName = providerName,
  )
}

suspend fun verifyAppCheckToken(context: Context, forceRefresh: Boolean = false): Result<Unit> {
  return try {
    if (!AppCheckCoordinator.isConfigured()) {
      AppCheckCoordinator.configureOnce(context, null)
    }
    val app =
      FirebaseApp.getApps(context.applicationContext ?: context).firstOrNull()
        ?: return Result.failure(IllegalStateException("Service de sécurité indisponible."))
    val tokenResult = FirebaseAppCheck.getInstance(app).getAppCheckToken(forceRefresh).await()
    if (tokenResult.token.isBlank()) {
      Result.failure(IllegalStateException("Vérification de sécurité indisponible."))
    } else {
      Result.success(Unit)
    }
  } catch (e: Exception) {
    Log.e(TAG, "App Check token retrieval failed", e)
    Result.failure(e)
  }
}
