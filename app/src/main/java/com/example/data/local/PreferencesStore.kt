package com.example.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.model.AppSettings
import com.example.model.MembershipPack
import com.example.model.MessageTemplate
import com.example.model.ReminderReason
import com.example.model.UserAccount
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

    val USERS_JSON = stringPreferencesKey("users_json")
    val ACTIVE_USER_ID = stringPreferencesKey("active_user_id")
    val IS_SESSION_CONNECTED = booleanPreferencesKey("is_session_connected")

    val SYNCED_OWNER_UID = stringPreferencesKey("synced_owner_uid")
    val IS_PIN_LOCKED = booleanPreferencesKey("is_pin_locked")
    val PIN_LOCKS_JSON = stringPreferencesKey("pin_locks_json")

    val SETTINGS_JSON = stringPreferencesKey("settings_json")
    val COUNTRIES_JSON = stringPreferencesKey("countries_json")
    val PACKS_JSON = stringPreferencesKey("packs_json")
    val CATEGORIES_JSON = stringPreferencesKey("categories_json")
    val TEMPLATES_JSON = stringPreferencesKey("templates_json")
  }

  @kotlinx.serialization.Serializable
  private data class PinLockEntry(
    val hash: String,
    val salt: String,
    val failedAttempts: Int = 0,
    val lockedUntilMillis: Long = 0L,
  )

  data class PinLockSnapshot(
    val hash: String,
    val salt: String,
    val failedAttempts: Int,
    val lockedUntilMillis: Long,
  )

  private fun decodeSettings(prefs: Preferences): AppSettings =
    prefs[Keys.SETTINGS_JSON]?.let { raw ->
      runCatching { json.decodeFromString<AppSettings>(raw) }.getOrNull()
    } ?: AppSettings()

  private fun readUsersInternal(prefs: Preferences): List<UserAccount> {
    val stored =
      prefs[Keys.USERS_JSON]?.let { raw ->
        runCatching { json.decodeFromString<List<UserAccount>>(raw) }.getOrNull()
      }
    if (!stored.isNullOrEmpty()) return stored

    val legacyPassHash = prefs[Keys.PASSWORD_HASH]
    val legacyPassSalt = prefs[Keys.PASSWORD_SALT]
    if (!legacyPassHash.isNullOrBlank() && !legacyPassSalt.isNullOrBlank()) {
      val settings = decodeSettings(prefs)
      val firstName = prefs[Keys.FIRST_NAME]?.takeIf { it.isNotBlank() } ?: settings.displayName
      val lastName = prefs[Keys.LAST_NAME].orEmpty()
      val country = prefs[Keys.USER_COUNTRY]?.takeIf { it.isNotBlank() } ?: settings.userCountry
      return listOf(
        UserAccount(
          id = LEGACY_USER_ID,
          firstName = firstName,
          lastName = lastName,
          country = country,
          passwordHash = legacyPassHash,
          passwordSalt = legacyPassSalt,
          pinHash = prefs[Keys.PIN_HASH].orEmpty(),
          pinSalt = prefs[Keys.PIN_SALT].orEmpty(),
        )
      )
    }
    return emptyList()
  }

  private fun readActiveUserInternal(prefs: Preferences, users: List<UserAccount>): UserAccount? {
    if (users.isEmpty()) return null
    val activeId = prefs[Keys.ACTIVE_USER_ID]
    return users.firstOrNull { it.id == activeId } ?: users.firstOrNull()
  }

  private fun readSessionConnectedInternal(
    prefs: Preferences,
    users: List<UserAccount>,
    activeUser: UserAccount?,
  ): Boolean {
    if (users.isEmpty()) return false
    val stored = prefs[Keys.IS_SESSION_CONNECTED]
    if (stored != null) return stored
    return activeUser != null &&
      activeUser.pinHash.isNotBlank() &&
      activeUser.pinSalt.isNotBlank()
  }

  val usersFlow: Flow<List<UserAccount>> =
    context.dataStore.data.map { prefs -> readUsersInternal(prefs) }

  val activeUserFlow: Flow<UserAccount?> =
    context.dataStore.data.map { prefs ->
      val users = readUsersInternal(prefs)
      readActiveUserInternal(prefs, users)
    }

  val isSessionConnectedFlow: Flow<Boolean> =
    context.dataStore.data.map { prefs ->
      val users = readUsersInternal(prefs)
      val active = readActiveUserInternal(prefs, users)
      readSessionConnectedInternal(prefs, users, active)
    }

  val hasPasswordFlow: Flow<Boolean> =
    usersFlow.map { users -> users.any { it.passwordHash.isNotBlank() && it.passwordSalt.isNotBlank() } }

  val hasPinFlow: Flow<Boolean> =
    context.dataStore.data.map { prefs ->
      val users = readUsersInternal(prefs)
      val active = readActiveUserInternal(prefs, users)
      if (active != null) {
        active.pinHash.isNotBlank() && active.pinSalt.isNotBlank()
      } else {
        users.any { it.pinHash.isNotBlank() && it.pinSalt.isNotBlank() }
      }
    }

  val settingsFlow: Flow<AppSettings> =
    context.dataStore.data.map { prefs -> decodeSettings(prefs) }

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

  suspend fun getUsersOnce(): List<UserAccount> {
    val prefs = context.dataStore.data.first()
    return readUsersInternal(prefs)
  }

  suspend fun getActiveUserOnce(): UserAccount? {
    val prefs = context.dataStore.data.first()
    val users = readUsersInternal(prefs)
    return readActiveUserInternal(prefs, users)
  }

  suspend fun isSessionConnectedOnce(): Boolean {
    val prefs = context.dataStore.data.first()
    val users = readUsersInternal(prefs)
    val active = readActiveUserInternal(prefs, users)
    return readSessionConnectedInternal(prefs, users, active)
  }

  suspend fun addUserAndConnect(account: UserAccount) {
    context.dataStore.edit { prefs ->
      val currentUsers = readUsersInternal(prefs).filterNot { it.id == account.id }
      val updatedUsers = currentUsers + account
      prefs[Keys.USERS_JSON] = json.encodeToString(updatedUsers)
      prefs[Keys.ACTIVE_USER_ID] = account.id
      prefs[Keys.IS_SESSION_CONNECTED] = true

      // Keep legacy keys in sync with the active account
      prefs[Keys.USER_COUNTRY] = account.country
      prefs[Keys.LAST_NAME] = account.lastName
      prefs[Keys.FIRST_NAME] = account.firstName
      prefs[Keys.PASSWORD_HASH] = account.passwordHash
      prefs[Keys.PASSWORD_SALT] = account.passwordSalt
      prefs[Keys.PIN_HASH] = account.pinHash
      prefs[Keys.PIN_SALT] = account.pinSalt

      val currentSettings = decodeSettings(prefs)
      prefs[Keys.SETTINGS_JSON] =
        json.encodeToString(
          currentSettings.copy(displayName = account.fullName, userCountry = account.country)
        )

      val existingCountries =
        prefs[Keys.COUNTRIES_JSON]?.let {
          runCatching { json.decodeFromString<List<String>>(it) }.getOrNull()
        } ?: defaultCountries()
      if (
        account.country.isNotBlank() &&
          existingCountries.none { it.equals(account.country, ignoreCase = true) }
      ) {
        prefs[Keys.COUNTRIES_JSON] = json.encodeToString(listOf(account.country) + existingCountries)
      }
    }
  }

  suspend fun connectUserSession(userId: String) {
    context.dataStore.edit { prefs ->
      val users = readUsersInternal(prefs)
      val now = System.currentTimeMillis()
      val updatedUsers =
        users.map { user ->
          if (user.id == userId) user.copy(lastLoginAt = now) else user
        }
      val target = updatedUsers.firstOrNull { it.id == userId } ?: return@edit

      prefs[Keys.USERS_JSON] = json.encodeToString(updatedUsers)
      prefs[Keys.ACTIVE_USER_ID] = target.id
      prefs[Keys.IS_SESSION_CONNECTED] = true

      prefs[Keys.USER_COUNTRY] = target.country
      prefs[Keys.LAST_NAME] = target.lastName
      prefs[Keys.FIRST_NAME] = target.firstName
      prefs[Keys.PASSWORD_HASH] = target.passwordHash
      prefs[Keys.PASSWORD_SALT] = target.passwordSalt
      prefs[Keys.PIN_HASH] = target.pinHash
      prefs[Keys.PIN_SALT] = target.pinSalt

      val currentSettings = decodeSettings(prefs)
      prefs[Keys.SETTINGS_JSON] =
        json.encodeToString(
          currentSettings.copy(displayName = target.fullName, userCountry = target.country)
        )
    }
  }

  suspend fun disconnectSession() {
    context.dataStore.edit { prefs ->
      prefs[Keys.IS_SESSION_CONNECTED] = false
    }
  }

  suspend fun updateUserPassword(userId: String, hash: String, salt: String) {
    context.dataStore.edit { prefs ->
      val users = readUsersInternal(prefs)
      val updatedUsers =
        users.map { user ->
          if (user.id == userId) user.copy(passwordHash = hash, passwordSalt = salt) else user
        }
      prefs[Keys.USERS_JSON] = json.encodeToString(updatedUsers)
      val activeId = prefs[Keys.ACTIVE_USER_ID] ?: updatedUsers.firstOrNull()?.id
      if (userId == activeId) {
        prefs[Keys.PASSWORD_HASH] = hash
        prefs[Keys.PASSWORD_SALT] = salt
      }
    }
  }

  suspend fun updateUserPin(userId: String, hash: String, salt: String, markConnected: Boolean = false) {
    context.dataStore.edit { prefs ->
      val users = readUsersInternal(prefs)
      val updatedUsers =
        users.map { user ->
          if (user.id == userId) user.copy(pinHash = hash, pinSalt = salt) else user
        }
      prefs[Keys.USERS_JSON] = json.encodeToString(updatedUsers)
      val activeId = prefs[Keys.ACTIVE_USER_ID] ?: updatedUsers.firstOrNull()?.id
      if (userId == activeId) {
        prefs[Keys.PIN_HASH] = hash
        prefs[Keys.PIN_SALT] = salt
      }
      if (markConnected) {
        prefs[Keys.ACTIVE_USER_ID] = userId
        prefs[Keys.IS_SESSION_CONNECTED] = true
      }
    }
  }

  suspend fun mergeUsersFromBackup(backupUsers: List<UserAccount>, backupActiveId: String?) {
    if (backupUsers.isEmpty()) return
    context.dataStore.edit { prefs ->
      val existing = readUsersInternal(prefs)
      val mergedMap = LinkedHashMap<String, UserAccount>()
      existing.forEach { mergedMap[it.id] = it }
      backupUsers.forEach { mergedMap[it.id] = it }
      val mergedList = mergedMap.values.toList()
      prefs[Keys.USERS_JSON] = json.encodeToString(mergedList)
      if (prefs[Keys.ACTIVE_USER_ID].isNullOrBlank()) {
        val nextActive =
          mergedList.firstOrNull { it.id == backupActiveId } ?: mergedList.firstOrNull()
        if (nextActive != null) {
          prefs[Keys.ACTIVE_USER_ID] = nextActive.id
        }
      }
    }
  }

  val isPinLockedFlow: Flow<Boolean> =
    context.dataStore.data.map { prefs -> prefs[Keys.IS_PIN_LOCKED] ?: false }

  fun hasPinForUidFlow(uid: String): Flow<Boolean> =
    context.dataStore.data.map { prefs ->
      if (uid.isBlank()) return@map false
      val map = readPinLocksInternal(prefs)
      val entry = map[uid]
      entry != null && entry.hash.isNotBlank() && entry.salt.isNotBlank()
    }

  private fun readPinLocksInternal(prefs: Preferences): Map<String, PinLockEntry> =
    prefs[Keys.PIN_LOCKS_JSON]?.let { raw ->
      runCatching { json.decodeFromString<Map<String, PinLockEntry>>(raw) }.getOrNull()
    } ?: emptyMap()

  suspend fun getSyncedOwnerUidOnce(): String? =
    context.dataStore.data.first()[Keys.SYNCED_OWNER_UID]?.takeIf { it.isNotBlank() }

  suspend fun setSyncedOwnerUid(uid: String?) {
    context.dataStore.edit { prefs ->
      if (uid.isNullOrBlank()) prefs.remove(Keys.SYNCED_OWNER_UID)
      else prefs[Keys.SYNCED_OWNER_UID] = uid
    }
  }

  suspend fun setAppLocked(locked: Boolean) {
    context.dataStore.edit { prefs -> prefs[Keys.IS_PIN_LOCKED] = locked }
  }

  suspend fun savePinForUid(uid: String, hash: String, salt: String) {
    if (uid.isBlank()) return
    context.dataStore.edit { prefs ->
      val updated = readPinLocksInternal(prefs).toMutableMap()
      updated[uid] = PinLockEntry(hash = hash, salt = salt, failedAttempts = 0, lockedUntilMillis = 0L)
      prefs[Keys.PIN_LOCKS_JSON] = json.encodeToString(updated)
    }
  }

  suspend fun getPinForUidOnce(uid: String): Pair<String, String>? {
    if (uid.isBlank()) return null
    val prefs = context.dataStore.data.first()
    val entry = readPinLocksInternal(prefs)[uid] ?: return null
    return entry.hash to entry.salt
  }

  suspend fun getPinLockSnapshotOnce(uid: String): PinLockSnapshot? {
    if (uid.isBlank()) return null
    val prefs = context.dataStore.data.first()
    val entry = readPinLocksInternal(prefs)[uid] ?: return null
    return PinLockSnapshot(
      hash = entry.hash,
      salt = entry.salt,
      failedAttempts = entry.failedAttempts,
      lockedUntilMillis = entry.lockedUntilMillis,
    )
  }

  suspend fun recordPinAttemptFailure(uid: String, nowMillis: Long): PinLockSnapshot? {
    if (uid.isBlank()) return null
    var result: PinLockSnapshot? = null
    context.dataStore.edit { prefs ->
      val updated = readPinLocksInternal(prefs).toMutableMap()
      val current = updated[uid] ?: return@edit
      val nextAttempts = current.failedAttempts + 1
      val lockDurationMs =
        when {
          nextAttempts >= 8 -> 60_000L
          nextAttempts >= MAX_PIN_ATTEMPTS_BEFORE_LOCKOUT -> 30_000L
          else -> 0L
        }
      val nextLockedUntil = if (lockDurationMs > 0L) nowMillis + lockDurationMs else 0L
      val nextEntry =
        current.copy(
          failedAttempts = nextAttempts,
          lockedUntilMillis = nextLockedUntil,
        )
      updated[uid] = nextEntry
      prefs[Keys.PIN_LOCKS_JSON] = json.encodeToString(updated)
      result =
        PinLockSnapshot(
          hash = nextEntry.hash,
          salt = nextEntry.salt,
          failedAttempts = nextEntry.failedAttempts,
          lockedUntilMillis = nextEntry.lockedUntilMillis,
        )
    }
    return result
  }

  suspend fun resetPinFailures(uid: String) {
    if (uid.isBlank()) return
    context.dataStore.edit { prefs ->
      val updated = readPinLocksInternal(prefs).toMutableMap()
      val current = updated[uid] ?: return@edit
      if (current.failedAttempts != 0 || current.lockedUntilMillis != 0L) {
        updated[uid] = current.copy(failedAttempts = 0, lockedUntilMillis = 0L)
        prefs[Keys.PIN_LOCKS_JSON] = json.encodeToString(updated)
      }
    }
  }

  suspend fun clearPinForUid(uid: String) {
    if (uid.isBlank()) return
    context.dataStore.edit { prefs ->
      val updated = readPinLocksInternal(prefs).toMutableMap()
      updated.remove(uid)
      prefs[Keys.PIN_LOCKS_JSON] = json.encodeToString(updated)
      prefs[Keys.IS_PIN_LOCKED] = false
    }
  }

  suspend fun ensureCountryIncluded(country: String) {
    val clean = country.trim()
    if (clean.isBlank()) return
    context.dataStore.edit { prefs ->
      val existing =
        prefs[Keys.COUNTRIES_JSON]?.let { raw ->
          runCatching { json.decodeFromString<List<String>>(raw) }.getOrNull()
        } ?: defaultCountries()
      if (existing.none { it.equals(clean, ignoreCase = true) }) {
        prefs[Keys.COUNTRIES_JSON] = json.encodeToString(listOf(clean) + existing)
      }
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

  suspend fun resetPreferencesForAccountSwitch(newUid: String?) {
    context.dataStore.edit { prefs ->
      val pinLocks = prefs[Keys.PIN_LOCKS_JSON]
      prefs.clear()
      if (!pinLocks.isNullOrBlank()) {
        prefs[Keys.PIN_LOCKS_JSON] = pinLocks
      }
      if (!newUid.isNullOrBlank()) {
        prefs[Keys.SYNCED_OWNER_UID] = newUid
      }
      prefs[Keys.IS_PIN_LOCKED] = false
    }
  }

  suspend fun resetPreferencesKeepingPassword() {
    context.dataStore.edit { prefs ->
      val pinLocks = prefs[Keys.PIN_LOCKS_JSON]
      val ownerUid = prefs[Keys.SYNCED_OWNER_UID]
      val currentSettings = decodeSettings(prefs)

      prefs.clear()

      if (!pinLocks.isNullOrBlank()) {
        prefs[Keys.PIN_LOCKS_JSON] = pinLocks
      }
      if (!ownerUid.isNullOrBlank()) {
        prefs[Keys.SYNCED_OWNER_UID] = ownerUid
      }
      prefs[Keys.SETTINGS_JSON] =
        json.encodeToString(
          AppSettings(
            displayName = currentSettings.displayName,
            userCountry = currentSettings.userCountry,
          )
        )
    }
  }

  companion object {
    const val LEGACY_USER_ID = "legacy_owner"
    const val MAX_PIN_ATTEMPTS_BEFORE_LOCKOUT = 5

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
            "Bonjour {nom} ! Vos produits ({produit}) arrivent sûrement à terme. Souhaitez-vous que je vous prépare une nouvelle commande ?",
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
            "Joyeux anniversaire {nom} ! Je vous souhaite une excellente santé, beaucoup de joie et plein de succès dans votre activité.",
        ),
      )
  }
}
