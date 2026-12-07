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

// App Check contract keys. Do not rename.
private const val DEBUG_TOKEN_EXTRA = "FIREBASE_APPCHECK_DEBUG_TOKEN"
private const val DEBUG_STORE_PREFIX = "com.google.firebase.appcheck.debug.store."
private const val DEBUG_SECRET_KEY = "com.google.firebase.appcheck.debug.DEBUG_SECRET"

data class AppCheckDiagnosticInfo(
  val isInitialized: Boolean,
  val isDebugBuild: Boolean,
  val packageName: String,
  val projectId: String,
  val providerName: String,
  val consoleInstructions: String,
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
          val debugToken = intent?.getStringExtra(DEBUG_TOKEN_EXTRA)
          if (!debugToken.isNullOrEmpty()) {
            val persistenceKey = app.persistenceKey
            val prefs =
              appContext.getSharedPreferences(
                "$DEBUG_STORE_PREFIX$persistenceKey",
                Context.MODE_PRIVATE,
              )
            // Synchronous commit() ensures the debug secret is persisted before provider factory install.
            prefs.edit().putString(DEBUG_SECRET_KEY, debugToken).commit()
            Log.d(TAG, "App Check debug secret configured from launch intent.")
          } else {
            Log.i(
              TAG,
              "Mode DEBUG : aucun jeton intent fourni. Recherchez 'DebugAppCheckProvider' dans Logcat " +
                "pour copier le Debug Token et l'enregistrer dans Firebase Console > App Check > Apps > " +
                "${appContext.packageName} > Manage debug tokens.",
            )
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
  val app = FirebaseApp.getApps(appContext).firstOrNull()
  val projectId = app?.options?.projectId ?: "gen-lang-client-0872058054"
  val providerName =
    if (BuildConfig.DEBUG) {
      "DebugAppCheckProviderFactory (Développement)"
    } else {
      "PlayIntegrityAppCheckProviderFactory (Production)"
    }
  val instructions =
    if (BuildConfig.DEBUG) {
      """
      1. Lancez l'application en mode Debug et ouvrez Logcat avec le filtre « DebugAppCheckProvider ».
      2. Copiez le jeton UUID affiché (ex : Enter this debug secret into the allow list...).
      3. Ouvrez Firebase Console > Projet $projectId > App Check > Applications > ${appContext.packageName}.
      4. Cliquez sur le menu (⋮) > Manage debug tokens > Ajouter un jeton de débogage et collez l'UUID.
      5. Redémarrez l'application : le jeton App Check sera automatiquement transmis à Firebase AI et Firestore.
      """.trimIndent()
    } else {
      """
      1. En production (!BuildConfig.DEBUG), App Check utilise Play Integrity pour ${appContext.packageName}.
      2. Dans Firebase Console > App Check > Applications > ${appContext.packageName}, sélectionnez Play Integrity.
      3. Vérifiez que l'empreinte SHA-256 de signature Play App Signing est enregistrée dans Paramètres du projet et liée à Google Play Console.
      4. Remarque : un APK release installé directement (sideload) hors Play Store échouera à Play Integrity tant qu'il n'est pas distribué via Play Console (utilisez la build Debug + Debug Token pour vos tests locaux).
      """.trimIndent()
    }
  return AppCheckDiagnosticInfo(
    isInitialized = AppCheckCoordinator.isConfigured() && app != null,
    isDebugBuild = BuildConfig.DEBUG,
    packageName = appContext.packageName,
    projectId = projectId,
    providerName = providerName,
    consoleInstructions = instructions,
  )
}

suspend fun verifyAppCheckToken(context: Context, forceRefresh: Boolean = false): Result<String> {
  return try {
    if (!AppCheckCoordinator.isConfigured()) {
      AppCheckCoordinator.configureOnce(context, null)
    }
    val app =
      FirebaseApp.getApps(context.applicationContext ?: context).firstOrNull()
        ?: return Result.failure(IllegalStateException("FirebaseApp non initialisé."))
    val tokenResult = FirebaseAppCheck.getInstance(app).getAppCheckToken(forceRefresh).await()
    val token = tokenResult.token
    if (token.isBlank()) {
      Result.failure(IllegalStateException("Jeton App Check vide."))
    } else {
      Result.success(token)
    }
  } catch (e: Exception) {
    Log.e(TAG, "App Check token retrieval failed", e)
    Result.failure(e)
  }
}
