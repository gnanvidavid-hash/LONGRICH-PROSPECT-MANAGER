package com.example.util

import android.content.Context
import android.content.Intent
import android.util.Log
import com.example.BuildConfig
import com.google.firebase.FirebaseApp
import com.google.firebase.appcheck.FirebaseAppCheck
import com.google.firebase.appcheck.debug.DebugAppCheckProviderFactory
import com.google.firebase.appcheck.recaptcha.RecaptchaAppCheckProviderFactory

private const val TAG = "AppCheckInit"

private const val DEBUG_TOKEN_EXTRA = "FIREBASE_APPCHECK_DEBUG_TOKEN"
private const val DEBUG_STORE_PREFIX = "com.google.firebase.appcheck.debug.store."
private const val DEBUG_SECRET_KEY = "com.google.firebase.appcheck.debug.DEBUG_SECRET"
private const val RECAPTCHA_SITE_KEY_RES = "recaptcha_site_key"

private fun resolveRecaptchaSiteKey(context: Context): String? {
  val resId = context.resources.getIdentifier(RECAPTCHA_SITE_KEY_RES, "string", context.packageName)
  if (resId == 0) return null
  return context.getString(resId).takeIf { it.isNotBlank() }
}

fun configureAppCheck(context: Context, intent: Intent?) {
  try {
    if (FirebaseApp.getApps(context).isEmpty()) {
      FirebaseApp.initializeApp(context)
    }
    if (FirebaseApp.getApps(context).isEmpty()) {
      Log.e(TAG, "FirebaseApp could not be initialized. Check app/google-services.json.")
      return
    }

    val debugToken = intent?.getStringExtra(DEBUG_TOKEN_EXTRA)
    val recaptchaSiteKey = resolveRecaptchaSiteKey(context)

    if (BuildConfig.DEBUG && !debugToken.isNullOrEmpty()) {
      val persistenceKey = FirebaseApp.getInstance().persistenceKey
      val prefs =
        context.getSharedPreferences(
          "$DEBUG_STORE_PREFIX$persistenceKey",
          Context.MODE_PRIVATE,
        )
      // Synchronous commit() ensures the debug token is persisted before factory install.
      prefs.edit().putString(DEBUG_SECRET_KEY, debugToken).commit()
      Log.d(TAG, "App Check debug secret configured successfully.")
      FirebaseAppCheck.getInstance()
        .installAppCheckProviderFactory(DebugAppCheckProviderFactory.getInstance())
      Log.d(TAG, "DebugAppCheckProviderFactory installed.")
    } else if (!recaptchaSiteKey.isNullOrBlank()) {
      FirebaseAppCheck.getInstance()
        .installAppCheckProviderFactory(
          RecaptchaAppCheckProviderFactory.getInstance(recaptchaSiteKey)
        )
      Log.d(TAG, "RecaptchaAppCheckProviderFactory installed.")
    } else if (BuildConfig.DEBUG) {
      Log.w(TAG, "No debug token or recaptcha_site_key; falling back to DebugAppCheckProviderFactory.")
      FirebaseAppCheck.getInstance()
        .installAppCheckProviderFactory(DebugAppCheckProviderFactory.getInstance())
    } else {
      Log.e(TAG, "recaptcha_site_key string resource not found or blank in package.")
    }
  } catch (e: Exception) {
    Log.e(TAG, "Failed to initialize Firebase App Check", e)
  }
}
