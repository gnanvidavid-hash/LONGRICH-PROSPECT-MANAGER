package com.example.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.model.AppSettings
import com.example.model.MembershipPack
import com.example.model.MessageTemplate
import com.example.model.ReminderReason
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

private val Context.dataStore: DataStore<Preferences> by
  preferencesDataStore(name = "longrich_pro_prefs")

class PreferencesStore(private val context: Context) {
  private val json = Json {
    ignoreUnknownKeys = true
    encodeDefaults = true
  }

  private object Keys {
    val PASSWORD_HASH = stringPreferencesKey("password_hash")
    val PASSWORD_SALT = stringPreferencesKey("password_salt")
    val PIN_HASH = stringPreferencesKey("pin_hash")
    val PIN_SALT = stringPreferencesKey("pin_salt")
    val FIRST_NAME = stringPreferencesKey("first_name")
    val LAST_NAME = stringPreferencesKey("last_name")
    val USER_COUNTRY = stringPreferencesKey("user_country")
    val SETTINGS_JSON = stringPreferencesKey("settings_json")
    val COUNTRIES_JSON = stringPreferencesKey("countries_json")
    val PACKS_JSON = stringPreferencesKey("packs_json")
    val CATEGORIES_JSON = stringPreferencesKey("categories_json")
    val TEMPLATES_JSON = stringPreferencesKey("templates_json")
  }

  val hasPasswordFlow: Flow<Boolean> =
    context.dataStore.data.map { prefs ->
      !prefs[Keys.PASSWORD_HASH].isNullOrBlank() && !prefs[Keys.PASSWORD_SALT].isNullOrBlank()
    }

  val hasPinFlow: Flow<Boolean> =
    context.dataStore.data.map { prefs ->
      !prefs[Keys.PIN_HASH].isNullOrBlank() && !prefs[Keys.PIN_SALT].isNullOrBlank()
    }

  val settingsFlow: Flow<AppSettings> =
    context.dataStore.data.map { prefs ->
      prefs[Keys.SETTINGS_JSON]?.let { raw ->
        runCatching { json.decodeFromString<AppSettings>(raw) }.getOrNull()
      } ?: AppSettings()
    }

  val countriesFlow: Flow<List<String>> =
    context.dataStore.data.map { prefs ->
      prefs[Keys.COUNTRIES_JSON]?.let { raw ->
        runCatching { json.decodeFromString<List<String>>(raw) }.getOrNull()
      } ?: defaultCountries()
    }

  val packsFlow: Flow<List<MembershipPack>> =
    context.dataStore.data.map { prefs ->
      prefs[Keys.PACKS_JSON]?.let { raw ->
        runCatching { json.decodeFromString<List<MembershipPack>>(raw) }.getOrNull()
      } ?: defaultPacks()
    }

  val categoriesFlow: Flow<List<String>> =
    context.dataStore.data.map { prefs ->
      prefs[Keys.CATEGORIES_JSON]?.let { raw ->
        runCatching { json.decodeFromString<List<String>>(raw) }.getOrNull()
      } ?: defaultCategories()
    }

  val templatesFlow: Flow<List<MessageTemplate>> =
    context.dataStore.data.map { prefs ->
      prefs[Keys.TEMPLATES_JSON]?.let { raw ->
        runCatching { json.decodeFromString<List<MessageTemplate>>(raw) }.getOrNull()
      } ?: defaultTemplates()
    }

  suspend fun getPasswordCredentials(): Pair<String, String>? {
    val prefs = context.dataStore.data.first()
    val hash = prefs[Keys.PASSWORD_HASH]
    val salt = prefs[Keys.PASSWORD_SALT]
    return if (!hash.isNullOrBlank() && !salt.isNullOrBlank()) hash to salt else null
  }

  suspend fun getPinCredentials(): Pair<String, String>? {
    val prefs = context.dataStore.data.first()
    val hash = prefs[Keys.PIN_HASH]
    val salt = prefs[Keys.PIN_SALT]
    return if (!hash.isNullOrBlank() && !salt.isNullOrBlank()) hash to salt else null
  }

  suspend fun getAccountIdentity(): Triple<String, String, String>? {
    val prefs = context.dataStore.data.first()
    val lastName = prefs[Keys.LAST_NAME] ?: ""
    val firstName = prefs[Keys.FIRST_NAME] ?: ""
    val country = prefs[Keys.USER_COUNTRY] ?: ""
    return if (lastName.isNotBlank() || firstName.isNotBlank() || country.isNotBlank()) {
      Triple(lastName, firstName, country)
    } else {
      null
    }
  }

  suspend fun saveAccountCredentials(
    country: String,
    lastName: String,
    firstName: String,
    passwordHash: String,
    passwordSalt: String,
    pinHash: String,
    pinSalt: String,
  ) {
    context.dataStore.edit { prefs ->
      prefs[Keys.USER_COUNTRY] = country
      prefs[Keys.LAST_NAME] = lastName
      prefs[Keys.FIRST_NAME] = firstName
      prefs[Keys.PASSWORD_HASH] = passwordHash
      prefs[Keys.PASSWORD_SALT] = passwordSalt
      prefs[Keys.PIN_HASH] = pinHash
      prefs[Keys.PIN_SALT] = pinSalt
      val currentSettings =
        prefs[Keys.SETTINGS_JSON]?.let {
          runCatching { json.decodeFromString<AppSettings>(it) }.getOrNull()
        } ?: AppSettings()
      val fullName = "$firstName $lastName".trim()
      prefs[Keys.SETTINGS_JSON] =
        json.encodeToString(currentSettings.copy(displayName = fullName, userCountry = country))

      val existingCountries =
        prefs[Keys.COUNTRIES_JSON]?.let {
          runCatching { json.decodeFromString<List<String>>(it) }.getOrNull()
        } ?: defaultCountries()
      if (country.isNotBlank() && existingCountries.none { it.equals(country, ignoreCase = true) }) {
        prefs[Keys.COUNTRIES_JSON] = json.encodeToString(listOf(country) + existingCountries)
      }
    }
  }

  suspend fun savePasswordCredentials(hash: String, salt: String) {
    context.dataStore.edit { prefs ->
      prefs[Keys.PASSWORD_HASH] = hash
      prefs[Keys.PASSWORD_SALT] = salt
    }
  }

  suspend fun savePinCredentials(hash: String, salt: String) {
    context.dataStore.edit { prefs ->
      prefs[Keys.PIN_HASH] = hash
      prefs[Keys.PIN_SALT] = salt
    }
  }

  suspend fun saveSettings(settings: AppSettings) {
    context.dataStore.edit { prefs -> prefs[Keys.SETTINGS_JSON] = json.encodeToString(settings) }
  }

  suspend fun saveCountries(countries: List<String>) {
    context.dataStore.edit { prefs -> prefs[Keys.COUNTRIES_JSON] = json.encodeToString(countries) }
  }

  suspend fun savePacks(packs: List<MembershipPack>) {
    context.dataStore.edit { prefs -> prefs[Keys.PACKS_JSON] = json.encodeToString(packs) }
  }

  suspend fun saveCategories(categories: List<String>) {
    context.dataStore.edit { prefs ->
      prefs[Keys.CATEGORIES_JSON] = json.encodeToString(categories)
    }
  }

  suspend fun saveTemplates(templates: List<MessageTemplate>) {
    context.dataStore.edit { prefs -> prefs[Keys.TEMPLATES_JSON] = json.encodeToString(templates) }
  }

  suspend fun resetPreferencesKeepingPassword() {
    context.dataStore.edit { prefs ->
      val hash = prefs[Keys.PASSWORD_HASH]
      val salt = prefs[Keys.PASSWORD_SALT]
      val pinHash = prefs[Keys.PIN_HASH]
      val pinSalt = prefs[Keys.PIN_SALT]
      val firstName = prefs[Keys.FIRST_NAME]
      val lastName = prefs[Keys.LAST_NAME]
      val userCountry = prefs[Keys.USER_COUNTRY]
      prefs.clear()
      if (!hash.isNullOrBlank() && !salt.isNullOrBlank()) {
        prefs[Keys.PASSWORD_HASH] = hash
        prefs[Keys.PASSWORD_SALT] = salt
      }
      if (!pinHash.isNullOrBlank() && !pinSalt.isNullOrBlank()) {
        prefs[Keys.PIN_HASH] = pinHash
        prefs[Keys.PIN_SALT] = pinSalt
      }
      if (!firstName.isNullOrBlank()) prefs[Keys.FIRST_NAME] = firstName
      if (!lastName.isNullOrBlank()) prefs[Keys.LAST_NAME] = lastName
      if (!userCountry.isNullOrBlank()) prefs[Keys.USER_COUNTRY] = userCountry
    }
  }

  companion object {
    fun defaultCountries(): List<String> =
      listOf(
        "Côte d'Ivoire",
        "Bénin",
        "Togo",
        "Sénégal",
        "Cameroun",
        "Burkina Faso",
        "Mali",
        "Niger",
        "Gabon",
        "Congo",
      )

    fun defaultPacks(): List<MembershipPack> =
      listOf(
        MembershipPack("etudiant", "Étudiant", 25_000L),
        MembershipPack("q_silver", "Q-Silver", 65_000L),
        MembershipPack("silver", "Silver", 135_000L),
        MembershipPack("gold", "Gold", 320_000L),
        MembershipPack("platine", "Platine", 650_000L),
        MembershipPack("vip", "VIP", 1_100_000L),
      )

    fun defaultCategories(): List<String> =
      listOf(
        "Compléments alimentaires",
        "Soins corporels",
        "Hygiène bucco-dentaire",
        "Cosmétiques",
        "Maison & Eau",
        "Packs d'adhésion",
      )

    fun defaultTemplates(): List<MessageTemplate> =
      listOf(
        MessageTemplate(
          id = "tpl_paiement",
          title = "Relance paiement",
          reason = ReminderReason.RELANCE_PAIEMENT,
          body =
            "Bonjour {nom}, j'espère que vous allez bien. Je vous contacte au sujet du règlement de {produit} ({montant}). Dites-moi dès que vous êtes prêt(e) !",
        ),
        MessageTemplate(
          id = "tpl_commande",
          title = "Nouvelle commande",
          reason = ReminderReason.NOUVELLE_COMMANDE,
          body =
            "Bonjour {nom} ! Vos produits Longrich ({produit}) arrivent sûrement à terme. Souhaitez-vous que je vous prépare une nouvelle commande ?",
        ),
        MessageTemplate(
          id = "tpl_suivi",
          title = "Suivi satisfaction",
          reason = ReminderReason.SUIVI,
          body =
            "Bonjour {nom}, comment appréciez-vous {produit} jusqu'ici ? Je reste disponible pour tous vos conseils d'utilisation.",
        ),
        MessageTemplate(
          id = "tpl_anniversaire",
          title = "Vœux d'anniversaire",
          reason = ReminderReason.ANNIVERSAIRE,
          body =
            "Joyeux anniversaire {nom} ! Je vous souhaite une excellente santé, beaucoup de joie et plein de succès avec Longrich.",
        ),
      )
  }
}
