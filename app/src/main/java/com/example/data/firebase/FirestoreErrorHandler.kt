package com.example.data.firebase

import android.util.Log
import com.google.firebase.FirebaseException
import com.google.firebase.FirebaseNetworkException
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseAuthException
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import org.json.JSONArray
import org.json.JSONObject

enum class OperationType(val value: String) {
  CREATE("create"),
  UPDATE("update"),
  DELETE("delete"),
  LIST("list"),
  GET("get"),
  WRITE("write"),
}

fun handleFirestoreError(
  exception: Throwable,
  operationType: OperationType,
  path: String?,
): String {
  val causes = generateSequence(exception) { it.cause }
  val rootError =
    causes.firstOrNull { it is FirebaseFirestoreException }
      ?: causes.firstOrNull { it !is CancellationException }
      ?: exception

  val auth = runCatching { FirebaseAuth.getInstance() }.getOrNull()
  val currentUser = auth?.currentUser

  val providerInfoList =
    currentUser?.providerData?.map { provider ->
      JSONObject().apply {
        put("providerId", provider.providerId)
        put("email", provider.email)
      }
    } ?: emptyList()

  val authInfoJson =
    JSONObject().apply {
      put("userId", currentUser?.uid)
      put("email", currentUser?.email)
      put("emailVerified", currentUser?.isEmailVerified)
      put("tenantId", currentUser?.tenantId)
      put("providerInfo", JSONArray(providerInfoList))
    }

  val errorInfoJson =
    JSONObject().apply {
      put("error", rootError.message ?: rootError.toString())
      put("operationType", operationType.value)
      put("path", path)
      put("authInfo", authInfoJson)
    }

  val jsonString = errorInfoJson.toString()
  Log.e("FirestoreError", "Firestore Error: $jsonString")
  return jsonString
}

fun toFrenchFirebaseMessage(exception: Throwable): String {
  val causes = generateSequence(exception) { it.cause }.toList()
  val firestoreEx = causes.filterIsInstance<FirebaseFirestoreException>().firstOrNull()
  if (firestoreEx != null) {
    return when (firestoreEx.code) {
      FirebaseFirestoreException.Code.PERMISSION_DENIED ->
        "Accès non autorisé. Vérifiez que votre compte est actif."
      FirebaseFirestoreException.Code.UNAUTHENTICATED ->
        "Session expirée. Veuillez vous reconnecter."
      FirebaseFirestoreException.Code.UNAVAILABLE ->
        "Service momentanément indisponible. Vérifiez votre connexion Internet."
      FirebaseFirestoreException.Code.DEADLINE_EXCEEDED ->
        "Délai de connexion dépassé. Réessayez dans un instant."
      FirebaseFirestoreException.Code.NOT_FOUND ->
        "Informations introuvables. Veuillez réessayer."
      else ->
        "La synchronisation des données a échoué. Veuillez réessayer."
    }
  }

  val authEx = causes.filterIsInstance<FirebaseAuthException>().firstOrNull()
  if (authEx != null) {
    return when (authEx.errorCode) {
      "ERROR_INVALID_EMAIL" ->
        "Adresse e-mail invalide. Vérifiez le format (ex : nom@domaine.com)."
      "ERROR_WRONG_PASSWORD",
      "ERROR_INVALID_CREDENTIAL" ->
        "E-mail ou mot de passe incorrect. Si ce compte n'existe pas encore ou utilise Google, créez un compte ou utilisez « Mot de passe oublié ? »."
      "ERROR_USER_NOT_FOUND" ->
        "Aucun compte trouvé pour cette adresse e-mail."
      "ERROR_EMAIL_ALREADY_IN_USE" ->
        "Un compte existe déjà avec cette adresse e-mail. Connectez-vous ou réinitialisez votre mot de passe."
      "ERROR_WEAK_PASSWORD" ->
        "Mot de passe trop faible. Utilisez au moins 6 caractères."
      "ERROR_OPERATION_NOT_ALLOWED" ->
        "Cette méthode de connexion n'est pas disponible pour le moment."
      "ERROR_REQUIRES_RECENT_LOGIN" ->
        "Par sécurité, veuillez vous reconnecter avant d'effectuer cette opération."
      "ERROR_NETWORK_REQUEST_FAILED" ->
        "Erreur réseau. Vérifiez votre connexion Internet puis réessayez."
      "ERROR_USER_DISABLED" ->
        "Ce compte a été désactivé par l'administrateur."
      "ERROR_USER_TOKEN_EXPIRED",
      "ERROR_INVALID_USER_TOKEN" ->
        "Votre session a expiré. Veuillez vous reconnecter."
      "ERROR_ACCOUNT_EXISTS_WITH_DIFFERENT_CREDENTIAL" ->
        "Un compte existe déjà avec cette adresse e-mail via une autre méthode de connexion."
      "ERROR_TOO_MANY_REQUESTS" ->
        "Trop de tentatives. Veuillez patienter quelques instants avant de réessayer."
      else ->
        "Impossible de valider la connexion. Veuillez vérifier vos informations et réessayer."
    }
  }

  if (causes.any { it is FirebaseNetworkException }) {
    return "Aucune connexion Internet détectée. Vérifiez votre réseau."
  }

  val raw = causes.firstNotNullOfOrNull { it.message?.takeIf(String::isNotBlank) }.orEmpty()
  if (
    raw.contains("App Check", ignoreCase = true) ||
      raw.contains("AppCheck", ignoreCase = true) ||
      raw.contains("integrity", ignoreCase = true) ||
      raw.contains("attestation", ignoreCase = true)
  ) {
    return if (com.example.BuildConfig.DEBUG) {
      "Vérification de sécurité refusée sur cet appareil de test non autorisé. Ouvrez le diagnostic développeur pour copier et enregistrer le jeton de cet appareil."
    } else {
      "Impossible de vérifier la sécurité et l'authenticité de l'application. Assurez-vous d'utiliser une version officielle à jour et une connexion Internet active."
    }
  }

  val firebaseEx = causes.filterIsInstance<FirebaseException>().firstOrNull()
  if (firebaseEx != null) {
    runCatching { Log.w("FirestoreError", "Unhandled technical error: ${firebaseEx.message}") }
    return "Une erreur de connexion est survenue. Veuillez réessayer."
  }
  if (raw.isNotBlank()) {
    runCatching { Log.w("FirestoreError", "Unhandled error: $raw") }
  }
  return "Une erreur est survenue. Veuillez réessayer."
}
