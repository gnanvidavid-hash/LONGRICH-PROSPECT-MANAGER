package com.example.data.repository

import android.util.Log
import androidx.room.withTransaction
import com.example.data.firebase.FirestoreCloudGateway
import com.example.data.local.ActivityLogEntity
import com.example.data.local.AppDatabase
import com.example.data.local.ClientEntity
import com.example.data.local.FollowUpEntity
import com.example.data.local.MemberEntity
import com.example.data.local.MemberInteractionEntity
import com.example.data.local.PreferencesStore
import com.example.data.local.ProductEntity
import com.example.data.local.SaleEntity
import com.example.data.local.WithdrawalEntity
import com.example.model.ActivityLog
import com.example.model.AppSettings
import com.example.model.BackupSnapshot
import com.example.model.Client
import com.example.model.DeliveryStatus
import com.example.model.FollowUp
import com.example.model.InteractionChannel
import com.example.model.InterestType
import com.example.model.Member
import com.example.model.MemberInteraction
import com.example.model.MemberStatus
import com.example.model.MembershipPack
import com.example.model.MessageTemplate
import com.example.model.Product
import com.example.model.ReminderReason
import com.example.model.Sale
import com.example.model.SaleStatus
import com.example.model.Withdrawal
import com.example.util.BusinessCalculations
import com.example.util.CsvImportResult
import com.example.util.Formatters
import com.example.util.PasswordHasher
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

private const val REPO_TAG = "LocalBusinessRepository"

class LocalBusinessRepository(
  private val database: AppDatabase,
  private val preferencesStore: PreferencesStore,
  private val cloudGateway: FirestoreCloudGateway? = null,
) : BusinessDataSource {

  private val syncScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

  private val json = Json {
    prettyPrint = true
    ignoreUnknownKeys = true
    encodeDefaults = true
  }

  private val memberDao = database.memberDao()
  private val clientDao = database.clientDao()
  private val interactionDao = database.memberInteractionDao()
  private val productDao = database.productDao()
  private val saleDao = database.saleDao()
  private val withdrawalDao = database.withdrawalDao()
  private val followUpDao = database.followUpDao()
  private val activityLogDao = database.activityLogDao()

  override val isPinLocked: Flow<Boolean> = preferencesStore.isPinLockedFlow
  override val settings: Flow<AppSettings> = preferencesStore.settingsFlow
  override val countries: Flow<List<String>> = preferencesStore.countriesFlow
  override val packs: Flow<List<MembershipPack>> = preferencesStore.packsFlow
  override val categories: Flow<List<String>> = preferencesStore.categoriesFlow
  override val templates: Flow<List<MessageTemplate>> = preferencesStore.templatesFlow

  override val members: Flow<List<Member>> =
    memberDao.observeAll().map { list -> list.map { it.toDomain() } }

  override val clients: Flow<List<Client>> =
    clientDao.observeAll().map { list -> list.map { it.toDomain() } }

  override val interactions: Flow<List<MemberInteraction>> =
    interactionDao.observeAll().map { list -> list.map { it.toDomain() } }

  override val products: Flow<List<Product>> =
    productDao.observeAll().map { list -> list.map { it.toDomain() } }

  override val sales: Flow<List<Sale>> =
    saleDao.observeAll().map { list -> list.map { it.toDomain() } }

  override val withdrawals: Flow<List<Withdrawal>> =
    withdrawalDao.observeAll().map { list -> list.map { it.toDomain() } }

  override val followUps: Flow<List<FollowUp>> =
    followUpDao.observeAll().map { list -> list.map { it.toDomain() } }

  override val activityLogs: Flow<List<ActivityLog>> =
    activityLogDao.observeRecent().map { list -> list.map { it.toDomain() } }

  private fun mirrorCloud(block: suspend (FirestoreCloudGateway) -> Unit) {
    val gateway = cloudGateway ?: return
    syncScope.launch {
      try {
        block(gateway)
      } catch (e: CancellationException) {
        throw e
      } catch (e: Exception) {
        Log.w(REPO_TAG, "Background cloud mirror skipped: ${e.message}")
      }
    }
  }

  private suspend fun logAction(title: String, details: String) {
    val timestamp = System.currentTimeMillis()
    val id =
      activityLogDao.insert(
        ActivityLogEntity(
          timestamp = timestamp,
          title = title,
          details = details,
        )
      )
    val log = ActivityLog(id = id, timestamp = timestamp, title = title, details = details)
    mirrorCloud { it.createActivityLog(log) }
  }

  private suspend fun clearAllRoomTables() {
    database.withTransaction {
      memberDao.deleteAll()
      clientDao.deleteAll()
      interactionDao.deleteAll()
      productDao.deleteAll()
      saleDao.deleteAll()
      withdrawalDao.deleteAll()
      followUpDao.deleteAll()
      activityLogDao.deleteAll()
    }
  }

  override suspend fun syncWithCloudForUser(
    uid: String,
    countryHint: String,
    displayNameHint: String,
    businessSystemHint: String,
  ): Result<Unit> {
    if (uid.isBlank()) return Result.failure(IllegalArgumentException("UID invalide."))
    val previousUid = preferencesStore.getSyncedOwnerUidOnce()
    if (previousUid != null && previousUid != uid) {
      clearAllRoomTables()
      preferencesStore.resetPreferencesForAccountSwitch(uid)
    } else if (previousUid == null) {
      preferencesStore.setSyncedOwnerUid(uid)
    }

    val cleanSystemHint = businessSystemHint.trim().take(80)
    val currentSettings = settings.first()
    val mergedLocalSystems =
      mergeSystemLists(currentSettings.businessSystems, cleanSystemHint)
    val updatedSettings =
      currentSettings.copy(
        displayName =
          displayNameHint.trim().ifBlank { currentSettings.displayName },
        userCountry = countryHint.trim().ifBlank { currentSettings.userCountry },
        activeBusinessSystem =
          cleanSystemHint.ifBlank { currentSettings.activeBusinessSystem }
            .ifBlank { mergedLocalSystems.firstOrNull().orEmpty() },
        businessSystems = mergedLocalSystems,
      )
    preferencesStore.saveSettings(updatedSettings)
    if (updatedSettings.userCountry.isNotBlank()) {
      preferencesStore.ensureCountryIncluded(updatedSettings.userCountry)
    }

    val gateway = cloudGateway ?: return Result.success(Unit)
    val pull = gateway.pullWorkspaceSnapshot(uid).getOrElse { return Result.failure(it) }

    if (pull.hasAnyRemoteBusinessData) {
      database.withTransaction {
        memberDao.deleteAll()
        clientDao.deleteAll()
        interactionDao.deleteAll()
        productDao.deleteAll()
        saleDao.deleteAll()
        withdrawalDao.deleteAll()
        followUpDao.deleteAll()
        activityLogDao.deleteAll()

        memberDao.insertAll(pull.members.map { MemberEntity.fromDomain(it) })
        clientDao.insertAll(pull.clients.map { ClientEntity.fromDomain(it) })
        interactionDao.insertAll(pull.interactions.map { MemberInteractionEntity.fromDomain(it) })
        productDao.insertAll(pull.products.map { ProductEntity.fromDomain(it) })
        saleDao.insertAll(pull.sales.map { SaleEntity.fromDomain(it) })
        withdrawalDao.insertAll(pull.withdrawals.map { WithdrawalEntity.fromDomain(it) })
        followUpDao.insertAll(pull.followUps.map { FollowUpEntity.fromDomain(it) })
        activityLogDao.insertAll(pull.activityLogs.map { ActivityLogEntity.fromDomain(it) })
      }
      pull.settings?.let { remoteSettings ->
        val remotePlusHint =
          mergeSystemLists(remoteSettings.businessSystems, cleanSystemHint)
        val mergedActive =
          remoteSettings.activeBusinessSystem.trim().ifBlank {
            cleanSystemHint.ifBlank { remotePlusHint.firstOrNull().orEmpty() }
          }
        val mergedSettings =
          remoteSettings.copy(
            displayName = displayNameHint.trim().ifBlank { remoteSettings.displayName },
            userCountry = countryHint.trim().ifBlank { remoteSettings.userCountry },
            activeBusinessSystem = mergedActive,
            businessSystems = mergeSystemLists(remotePlusHint, mergedActive),
          )
        preferencesStore.saveSettings(mergedSettings)
      }
      pull.countries?.let { preferencesStore.saveCountries(it) }
      pull.categories?.let { preferencesStore.saveCategories(it) }
      pull.packs?.let { preferencesStore.savePacks(it) }
      pull.templates?.let { preferencesStore.saveTemplates(it) }
      return Result.success(Unit)
    } else {
      val localSettings = settings.first()
      val localCountries = countries.first()
      val localCategories = categories.first()
      val localPacks = packs.first()
      val localTemplates = templates.first()
      return gateway.pushFullWorkspace(
        settings = localSettings,
        countries = localCountries,
        categories = localCategories,
        packs = localPacks,
        templates = localTemplates,
        members = memberDao.getAllOnce().map { it.toDomain() },
        clients = clientDao.getAllOnce().map { it.toDomain() },
        interactions = interactionDao.getAllOnce().map { it.toDomain() },
        products = productDao.getAllOnce().map { it.toDomain() },
        sales = saleDao.getAllOnce().map { it.toDomain() },
        withdrawals = withdrawalDao.getAllOnce().map { it.toDomain() },
        followUps = followUpDao.getAllOnce().map { it.toDomain() },
        activityLogs = activityLogDao.getAllOnce().map { it.toDomain() },
      )
    }
  }

  private fun mergeSystemLists(existing: List<String>, extra: String): List<String> {
    val cleanExtra = extra.trim().take(80)
    val base = existing.map { it.trim().take(80) }.filter { it.isNotEmpty() }
    val combined =
      if (cleanExtra.isNotEmpty() && base.none { it.equals(cleanExtra, ignoreCase = true) }) {
        listOf(cleanExtra) + base
      } else {
        base
      }
    return combined.distinctBy { it.lowercase() }.take(40)
  }

  override suspend fun clearWorkspaceOnSignOut() {
    clearAllRoomTables()
    preferencesStore.resetPreferencesForAccountSwitch(null)
  }

  override fun hasPinForUser(uid: String): Flow<Boolean> = preferencesStore.hasPinForUidFlow(uid)

  override suspend fun setPinForUser(uid: String, pin: String) {
    require(pin.length in 4..6 && pin.all { it.isDigit() }) {
      "Le code PIN doit contenir entre 4 et 6 chiffres."
    }
    val salt = PasswordHasher.generateSalt()
    val hash = PasswordHasher.hashPassword(pin, salt)
    preferencesStore.savePinForUid(uid, hash, salt)
    preferencesStore.setAppLocked(false)
    logAction(
      "Code PIN configuré",
      "Verrouillage rapide par code PIN (${pin.length} chiffres) activé.",
    )
  }

  override suspend fun verifyPinForUser(uid: String, pin: String): Boolean =
    verifyPinWithProtection(uid, pin) is PinVerifyResult.Success

  override suspend fun getPinLockoutRemainingSeconds(uid: String, nowMillis: Long): Long {
    val snapshot = preferencesStore.getPinLockSnapshotOnce(uid) ?: return 0L
    if (snapshot.lockedUntilMillis <= nowMillis) return 0L
    return ((snapshot.lockedUntilMillis - nowMillis + 999L) / 1000L).coerceAtLeast(1L)
  }

  override suspend fun verifyPinWithProtection(
    uid: String,
    pin: String,
    nowMillis: Long,
  ): PinVerifyResult {
    val snapshot =
      preferencesStore.getPinLockSnapshotOnce(uid)
        ?: return PinVerifyResult.Invalid(
          attemptsRemaining = 0,
          message = "Aucun code PIN configuré pour ce compte.",
        )

    if (snapshot.lockedUntilMillis > nowMillis) {
      val remainingSec =
        ((snapshot.lockedUntilMillis - nowMillis + 999L) / 1000L).coerceAtLeast(1L)
      return PinVerifyResult.LockedOut(
        remainingSeconds = remainingSec,
        message = "Trop de tentatives. Patientez $remainingSec s avant de réessayer.",
      )
    }

    if (pin.length !in 4..6 || !pin.all { it.isDigit() }) {
      val remaining =
        (PreferencesStore.MAX_PIN_ATTEMPTS_BEFORE_LOCKOUT - snapshot.failedAttempts).coerceAtLeast(1)
      return PinVerifyResult.Invalid(
        attemptsRemaining = remaining,
        message = "Saisissez un code PIN de 4 à 6 chiffres.",
      )
    }

    if (PasswordHasher.verifyPassword(pin, snapshot.salt, snapshot.hash)) {
      preferencesStore.resetPinFailures(uid)
      return PinVerifyResult.Success
    }

    val updated = preferencesStore.recordPinAttemptFailure(uid, nowMillis)
    if (updated != null && updated.lockedUntilMillis > nowMillis) {
      val remainingSec =
        ((updated.lockedUntilMillis - nowMillis + 999L) / 1000L).coerceAtLeast(1L)
      return PinVerifyResult.LockedOut(
        remainingSeconds = remainingSec,
        message = "Trop de tentatives incorrectes. Patientez $remainingSec s.",
      )
    }

    val attemptsUsed = (updated?.failedAttempts ?: (snapshot.failedAttempts + 1)) %
      PreferencesStore.MAX_PIN_ATTEMPTS_BEFORE_LOCKOUT
    val remaining =
      (PreferencesStore.MAX_PIN_ATTEMPTS_BEFORE_LOCKOUT - attemptsUsed).coerceAtLeast(1)
    return PinVerifyResult.Invalid(
      attemptsRemaining = remaining,
      message = "Code PIN incorrect ($remaining essai(s) restant(s)).",
    )
  }

  override suspend fun clearPinForUser(uid: String) {
    preferencesStore.clearPinForUid(uid)
    logAction("Code PIN désactivé", "Le verrouillage rapide par code PIN a été désactivé.")
  }

  override suspend fun setAppLocked(locked: Boolean) {
    preferencesStore.setAppLocked(locked)
  }

  override suspend fun updateSettings(settings: AppSettings, logMessage: String?) {
    preferencesStore.saveSettings(settings)
    if (!logMessage.isNullOrBlank()) {
      logAction("Paramètre modifié", logMessage)
    }
    val allCountries = countries.first()
    val allCategories = categories.first()
    mirrorCloud {
      it.saveWorkspaceConfig(settings, allCountries, allCategories)
      it.updateOwnBusinessSystems(settings.activeBusinessSystem, settings.businessSystems)
    }
  }

  override suspend fun addBusinessSystem(name: String) {
    val clean = name.trim().take(80)
    if (clean.isBlank()) return
    val current = settings.first()
    if (current.businessSystems.any { it.equals(clean, ignoreCase = true) }) {
      setActiveBusinessSystem(
        current.businessSystems.first { it.equals(clean, ignoreCase = true) }
      )
      return
    }
    val updatedList = (listOf(clean) + current.businessSystems).distinctBy { it.lowercase() }.take(40)
    val nextActive = current.activeBusinessSystem.ifBlank { clean }
    val updated = current.copy(activeBusinessSystem = nextActive, businessSystems = updatedList)
    preferencesStore.saveSettings(updated)
    logAction("Système commercial ajouté", clean)
    val allCountries = countries.first()
    val allCategories = categories.first()
    mirrorCloud { gw ->
      gw.saveWorkspaceConfig(updated, allCountries, allCategories)
      gw.updateOwnBusinessSystems(updated.activeBusinessSystem, updated.businessSystems)
    }
  }

  override suspend fun renameBusinessSystem(oldName: String, newName: String) {
    val cleanOld = oldName.trim()
    val cleanNew = newName.trim().take(80)
    if (cleanOld.isBlank() || cleanNew.isBlank()) return
    val current = settings.first()
    val updatedList =
      current.businessSystems
        .map { if (it.equals(cleanOld, ignoreCase = true)) cleanNew else it }
        .distinctBy { it.lowercase() }
        .take(40)
    val nextActive =
      if (current.activeBusinessSystem.equals(cleanOld, ignoreCase = true)) cleanNew
      else current.activeBusinessSystem
    val updatedSettings = current.copy(activeBusinessSystem = nextActive, businessSystems = updatedList)

    val affectedMembers = mutableListOf<Member>()
    database.withTransaction {
      val allMembers = memberDao.getAllOnce()
      allMembers.forEach { entity ->
        if (entity.businessSystem.equals(cleanOld, ignoreCase = true)) {
          val updatedEntity = entity.copy(businessSystem = cleanNew)
          memberDao.upsert(updatedEntity)
          affectedMembers.add(updatedEntity.toDomain())
        }
      }
    }
    preferencesStore.saveSettings(updatedSettings)
    logAction("Système commercial renommé", "$cleanOld → $cleanNew")
    val allCountries = countries.first()
    val allCategories = categories.first()
    mirrorCloud { gw ->
      gw.saveWorkspaceConfig(updatedSettings, allCountries, allCategories)
      gw.updateOwnBusinessSystems(updatedSettings.activeBusinessSystem, updatedSettings.businessSystems)
      affectedMembers.forEach { gw.upsertMember(it) }
    }
  }

  override suspend fun deleteBusinessSystem(name: String) {
    val clean = name.trim()
    if (clean.isBlank()) return
    val current = settings.first()
    val updatedList = current.businessSystems.filterNot { it.equals(clean, ignoreCase = true) }
    val nextActive =
      if (current.activeBusinessSystem.equals(clean, ignoreCase = true)) {
        updatedList.firstOrNull().orEmpty()
      } else {
        current.activeBusinessSystem
      }
    val updated = current.copy(activeBusinessSystem = nextActive, businessSystems = updatedList)
    preferencesStore.saveSettings(updated)
    logAction("Système commercial retiré", clean)
    val allCountries = countries.first()
    val allCategories = categories.first()
    mirrorCloud { gw ->
      gw.saveWorkspaceConfig(updated, allCountries, allCategories)
      gw.updateOwnBusinessSystems(updated.activeBusinessSystem, updated.businessSystems)
    }
  }

  override suspend fun setActiveBusinessSystem(name: String) {
    val clean = name.trim().take(80)
    val current = settings.first()
    val updatedList =
      if (clean.isNotEmpty()) mergeSystemLists(current.businessSystems, clean)
      else current.businessSystems
    val updated = current.copy(activeBusinessSystem = clean, businessSystems = updatedList)
    preferencesStore.saveSettings(updated)
    val allCountries = countries.first()
    val allCategories = categories.first()
    mirrorCloud { gw ->
      gw.saveWorkspaceConfig(updated, allCountries, allCategories)
      gw.updateOwnBusinessSystems(updated.activeBusinessSystem, updated.businessSystems)
    }
  }

  override suspend fun updateCountries(countries: List<String>) {
    preferencesStore.saveCountries(countries)
    logAction("Liste des pays mise à jour", "${countries.size} pays enregistrés.")
    val currentSettings = settings.first()
    val allCategories = categories.first()
    mirrorCloud { it.saveWorkspaceConfig(currentSettings, countries, allCategories) }
  }

  override suspend fun updatePacks(packs: List<MembershipPack>) {
    preferencesStore.savePacks(packs)
    logAction("Packs d'adhésion mis à jour", "${packs.size} packs configurés.")
    mirrorCloud { it.syncPacks(packs) }
  }

  override suspend fun updateCategories(categories: List<String>) {
    preferencesStore.saveCategories(categories)
    logAction("Catégories mises à jour", "${categories.size} catégories configurées.")
    val currentSettings = settings.first()
    val allCountries = countries.first()
    mirrorCloud { it.saveWorkspaceConfig(currentSettings, allCountries, categories) }
  }

  override suspend fun updateTemplates(templates: List<MessageTemplate>) {
    preferencesStore.saveTemplates(templates)
    logAction("Modèles WhatsApp mis à jour", "${templates.size} modèles disponibles.")
    mirrorCloud { it.syncTemplates(templates) }
  }

  override suspend fun upsertMember(member: Member): Long {
    val cloudMembers = mutableListOf<Member>()
    val cloudInteractions = mutableListOf<MemberInteraction>()
    val cloudFollowUps = mutableListOf<FollowUp>()
    val cloudClients = mutableListOf<Client>()

    val effectiveId =
      database.withTransaction {
        val now = System.currentTimeMillis()
        val isNew = member.id == 0L
        val previous = if (!isNew) memberDao.getById(member.id)?.toDomain() else null
        val updatedMember = member.copy(lastActivityAt = now)
        val savedId = memberDao.upsert(MemberEntity.fromDomain(updatedMember))
        val id = if (isNew) savedId else member.id
        cloudMembers.add(updatedMember.copy(id = id))

        val label = if (isNew) "Nouveau prospect / contact" else "Fiche contact modifiée"
        logAction(label, "${member.name} (${member.status.label} • ${member.interestType.label})")

        if (isNew) {
          val initialSummary =
            if (member.notes.isNotBlank()) {
              "Fiche créée (${member.status.label}) : ${member.notes.trim()}"
            } else {
              "Contact ajouté avec le statut « ${member.status.label} »."
            }
          val interaction =
            MemberInteraction(
              memberId = id,
              timestamp = now,
              channel = InteractionChannel.NOTE,
              summary = initialSummary,
            )
          val iId = interactionDao.insert(MemberInteractionEntity.fromDomain(interaction))
          cloudInteractions.add(interaction.copy(id = iId))
        } else if (previous != null && previous.status != member.status) {
          val interaction =
            MemberInteraction(
              memberId = id,
              timestamp = now,
              channel = InteractionChannel.NOTE,
              summary = "Statut modifié : ${previous.status.label} → ${member.status.label}.",
            )
          val iId = interactionDao.insert(MemberInteractionEntity.fromDomain(interaction))
          cloudInteractions.add(interaction.copy(id = iId))
        }

        val isProspectStage =
          member.status == MemberStatus.NOUVEAU ||
            member.status == MemberStatus.CONTACTE ||
            member.status == MemberStatus.INTERESSE ||
            member.status == MemberStatus.EN_DISCUSSION ||
            member.status == MemberStatus.A_RELANCER

        if (isNew && isProspectStage) {
          val systemLabel = member.businessSystem.trim().takeIf { it.isNotEmpty() }
          val productPhrase =
            if (systemLabel != null) "nos produits & solutions ($systemLabel)" else "nos produits & solutions"
          val opportunityPhrase =
            if (systemLabel != null) "l'opportunité $systemLabel" else "notre opportunité commerciale"
          val followUpMsg =
            when (member.interestType) {
              InterestType.PRODUITS ->
                "Bonjour {nom}, suite à notre échange sur $productPhrase, souhaitez-vous des conseils ou passer commande ?"
              InterestType.OPPORTUNITE ->
                "Bonjour {nom}, suite à notre discussion sur $opportunityPhrase, êtes-vous disponible pour voir comment démarrer ?"
              InterestType.LES_DEUX ->
                "Bonjour {nom}, suite à notre échange, faisons le point sur $productPhrase et les offres adaptées."
            }
          val fu =
            FollowUp(
              memberId = id,
              clientName = member.name,
              whatsappPhone = member.whatsappPhone,
              dueDate = now + 2 * 86_400_000L,
              reason = ReminderReason.SUIVI,
              message = followUpMsg,
            )
          val fuId = followUpDao.upsert(FollowUpEntity.fromDomain(fu))
          cloudFollowUps.add(fu.copy(id = fuId))
          logAction(
            "Automatisation : suivi créé",
            "Tâche de suivi automatique planifiée pour ${member.name} dans 2 jours.",
          )
        }

        val isConverted =
          member.status == MemberStatus.CLIENT || member.status == MemberStatus.PARTENAIRE
        val wasConverted =
          previous != null &&
            (previous.status == MemberStatus.CLIENT || previous.status == MemberStatus.PARTENAIRE)
        if (isConverted && !wasConverted) {
          val clientEntity =
            ensureClientRecord(
              memberId = id,
              name = member.name,
              phone = member.whatsappPhone,
              country = member.country,
              interestType = member.interestType,
              notes = member.notes,
            )
          cloudClients.add(clientEntity.toDomain())
        }
        id
      }

    mirrorCloud { gw ->
      cloudMembers.forEach { gw.upsertMember(it) }
      cloudInteractions.forEach { gw.upsertInteraction(it) }
      cloudFollowUps.forEach { gw.upsertFollowUp(it) }
      cloudClients.forEach { gw.upsertClient(it) }
    }
    return effectiveId
  }

  private suspend fun ensureClientRecord(
    memberId: Long?,
    name: String,
    phone: String,
    country: String,
    interestType: InterestType,
    notes: String,
  ): ClientEntity {
    val existing =
      (memberId?.let { clientDao.getByMemberId(it) }) ?: clientDao.getByName(name.trim())
    if (existing != null) return existing
    val created =
      ClientEntity(
        memberId = memberId,
        name = name.trim(),
        whatsappPhone = phone.trim(),
        country = country,
        interestType = interestType.name,
        createdAt = System.currentTimeMillis(),
        notes = notes.trim(),
      )
    val id = clientDao.upsert(created)
    logAction("Automatisation : fiche client créée", "$name ajouté aux clients.")
    return created.copy(id = id)
  }

  override suspend fun deleteMember(memberId: Long) {
    val interactionIdsToDelete =
      database.withTransaction {
        val existing = memberDao.getById(memberId)
        val related = interactionDao.getForMemberOnce(memberId).map { it.id }
        interactionDao.deleteForMember(memberId)
        memberDao.deleteById(memberId)
        if (existing != null) {
          logAction("Contact supprimé", existing.name)
        }
        related
      }
    mirrorCloud { gw ->
      interactionIdsToDelete.forEach { gw.deleteInteraction(it) }
      gw.deleteMember(memberId)
    }
  }

  override suspend fun mergeDuplicateMembers(keepId: Long, duplicateId: Long): Result<Unit> {
    if (keepId == duplicateId) {
      return Result.failure(IllegalArgumentException("Sélectionnez deux fiches distinctes."))
    }
    var updatedMemberToSync: Member? = null
    val interactionsToSync = mutableListOf<MemberInteraction>()
    val followUpsToSync = mutableListOf<FollowUp>()
    val salesToSync = mutableListOf<Sale>()
    var clientToUpsert: Client? = null
    var clientToDeleteId: Long? = null

    val result =
      database.withTransaction {
        val keep =
          memberDao.getById(keepId)?.toDomain()
            ?: return@withTransaction Result.failure(
              IllegalArgumentException("Fiche principale introuvable.")
            )
        val dup =
          memberDao.getById(duplicateId)?.toDomain()
            ?: return@withTransaction Result.failure(
              IllegalArgumentException("Doublon introuvable.")
            )

        val mergedNotes =
          listOf(keep.notes.trim(), dup.notes.trim())
            .filter { it.isNotBlank() }
            .distinct()
            .joinToString("\n")
        val mergedStatus =
          when {
            keep.status == MemberStatus.PARTENAIRE || dup.status == MemberStatus.PARTENAIRE ->
              MemberStatus.PARTENAIRE
            keep.status == MemberStatus.CLIENT || dup.status == MemberStatus.CLIENT ->
              MemberStatus.CLIENT
            else -> keep.status
          }
        val mergedMember =
          keep.copy(
            whatsappPhone = keep.whatsappPhone.ifBlank { dup.whatsappPhone },
            country = keep.country.ifBlank { dup.country },
            status = mergedStatus,
            notes = mergedNotes,
            lastActivityAt = maxOf(keep.lastActivityAt, dup.lastActivityAt, System.currentTimeMillis()),
          )
        memberDao.upsert(MemberEntity.fromDomain(mergedMember))
        updatedMemberToSync = mergedMember

        interactionDao.reassignMember(oldMemberId = duplicateId, targetMemberId = keepId)
        val mergeNote =
          MemberInteraction(
            memberId = keepId,
            timestamp = System.currentTimeMillis(),
            channel = InteractionChannel.NOTE,
            summary = "Doublon fusionné : fiche « ${dup.name} » (${dup.whatsappPhone}).",
          )
        val noteId = interactionDao.insert(MemberInteractionEntity.fromDomain(mergeNote))
        interactionsToSync.addAll(interactionDao.getForMemberOnce(keepId).map { it.toDomain() })
        if (interactionsToSync.none { it.id == noteId }) {
          interactionsToSync.add(mergeNote.copy(id = noteId))
        }

        followUpDao.getAllOnce().filter { it.memberId == duplicateId }.forEach { f ->
          val updated = f.copy(memberId = keepId, clientName = mergedMember.name)
          followUpDao.upsert(updated)
          followUpsToSync.add(updated.toDomain())
        }
        saleDao.getAllOnce().filter { it.memberId == duplicateId }.forEach { s ->
          val updated = s.copy(memberId = keepId)
          saleDao.upsert(updated)
          salesToSync.add(updated.toDomain())
        }
        clientDao.getByMemberId(duplicateId)?.let { dupClient ->
          val keepClient = clientDao.getByMemberId(keepId)
          if (keepClient != null) {
            val mergedClient =
              keepClient.copy(
                totalOrders = keepClient.totalOrders + dupClient.totalOrders,
                totalSpent = keepClient.totalSpent + dupClient.totalSpent,
              )
            clientDao.upsert(mergedClient)
            clientDao.deleteById(dupClient.id)
            clientToUpsert = mergedClient.toDomain()
            clientToDeleteId = dupClient.id
          } else {
            val reassigned = dupClient.copy(memberId = keepId)
            clientDao.upsert(reassigned)
            clientToUpsert = reassigned.toDomain()
          }
        }

        memberDao.deleteById(duplicateId)
        logAction("Doublon fusionné", "${dup.name} fusionné dans ${keep.name}.")
        Result.success(Unit)
      }

    if (result.isSuccess) {
      mirrorCloud { gw ->
        updatedMemberToSync?.let { gw.upsertMember(it) }
        interactionsToSync.forEach { gw.upsertInteraction(it) }
        followUpsToSync.forEach { gw.upsertFollowUp(it) }
        salesToSync.forEach { gw.upsertSale(it) }
        clientToUpsert?.let { gw.upsertClient(it) }
        clientToDeleteId?.let { gw.deleteClient(it) }
        gw.deleteMember(duplicateId)
      }
    }
    return result
  }

  override suspend fun addInteraction(interaction: MemberInteraction): Long {
    var updatedMember: Member? = null
    val savedId =
      database.withTransaction {
        val now = interaction.timestamp
        val id = interactionDao.insert(MemberInteractionEntity.fromDomain(interaction))
        memberDao.getById(interaction.memberId)?.let { m ->
          val updated = m.copy(lastActivityAt = maxOf(m.lastActivityAt, now))
          memberDao.upsert(updated)
          updatedMember = updated.toDomain()
        }
        logAction("Échange enregistré", "${interaction.channel.label} • ${interaction.summary.take(60)}")
        id
      }
    mirrorCloud { gw ->
      gw.upsertInteraction(interaction.copy(id = savedId))
      updatedMember?.let { gw.upsertMember(it) }
    }
    return savedId
  }

  override suspend fun deleteInteraction(interactionId: Long) {
    interactionDao.deleteById(interactionId)
    mirrorCloud { it.deleteInteraction(interactionId) }
  }

  override suspend fun upsertClient(client: Client): Long {
    val id = clientDao.upsert(ClientEntity.fromDomain(client))
    val savedId = if (client.id == 0L) id else client.id
    val label = if (client.id == 0L) "Client ajouté" else "Fiche client modifiée"
    logAction(label, client.name)
    mirrorCloud { it.upsertClient(client.copy(id = savedId)) }
    return savedId
  }

  override suspend fun deleteClient(clientId: Long) {
    val existing = clientDao.getAllOnce().find { it.id == clientId }
    clientDao.deleteById(clientId)
    if (existing != null) {
      logAction("Client supprimé", existing.name)
    }
    mirrorCloud { it.deleteClient(clientId) }
  }

  override suspend fun upsertProduct(product: Product): Long {
    val id = productDao.upsert(ProductEntity.fromDomain(product))
    val savedId = if (product.id == 0L) id else product.id
    val label = if (product.id == 0L) "Produit ajouté" else "Produit modifié"
    logAction(label, product.name)
    mirrorCloud { it.upsertProduct(product.copy(id = savedId)) }
    return savedId
  }

  override suspend fun deleteProduct(productId: Long) {
    val existing = productDao.getAllOnce().find { it.id == productId }
    productDao.deleteById(productId)
    if (existing != null) {
      logAction("Produit supprimé", existing.name)
    }
    mirrorCloud { it.deleteProduct(productId) }
  }

  override suspend fun saveSale(sale: Sale): Long {
    var savedSale: Sale? = null
    var updatedMember: Member? = null
    val id =
      database.withTransaction {
        val existing = if (sale.id != 0L) saleDao.getById(sale.id)?.toDomain() else null
        val sanitized =
          when {
            existing != null && existing.status == SaleStatus.CONFIRMEE && sale.status == SaleStatus.CONFIRMEE ->
              sale.copy(
                creditedCommission = existing.creditedCommission,
                creditedCashback = existing.creditedCashback,
              )
            sale.status == SaleStatus.CONFIRMEE ->
              sale.copy(
                status = SaleStatus.EN_ATTENTE,
                creditedCommission = 0L,
                creditedCashback = 0L,
              )
            else -> sale.copy(creditedCommission = 0L, creditedCashback = 0L)
          }
        val rowId = saleDao.upsert(SaleEntity.fromDomain(sanitized))
        val effectiveId = if (sale.id == 0L) rowId else sale.id
        savedSale = sanitized.copy(id = effectiveId)
        if (sanitized.memberId != null) {
          memberDao.getById(sanitized.memberId)?.let { m ->
            val updated = m.copy(lastActivityAt = System.currentTimeMillis())
            memberDao.upsert(updated)
            updatedMember = updated.toDomain()
          }
        }
        val actionTitle = if (sale.id == 0L) "Commande enregistrée" else "Commande modifiée"
        logAction(actionTitle, "${sanitized.clientName} • ${sanitized.productName}")
        effectiveId
      }
    mirrorCloud { gw ->
      savedSale?.let { gw.upsertSale(it) }
      updatedMember?.let { gw.upsertMember(it) }
    }
    return id
  }

  override suspend fun confirmSale(saleId: Long): Result<Sale> {
    var updatedClient: Client? = null
    var updatedMember: Member? = null
    val result =
      database.withTransaction {
        val currentEntity =
          saleDao.getById(saleId)
            ?: return@withTransaction Result.failure(IllegalArgumentException("Vente introuvable"))
        val current = currentEntity.toDomain()
        if (current.status == SaleStatus.CONFIRMEE) {
          return@withTransaction Result.success(current)
        }
        val currentSettings = settings.first()
        val (commission, cashback) =
          BusinessCalculations.computeConfirmationCredits(current, currentSettings)
        val confirmed =
          current.copy(
            status = SaleStatus.CONFIRMEE,
            creditedCommission = commission,
            creditedCashback = cashback,
          )
        saleDao.upsert(SaleEntity.fromDomain(confirmed))

        val linkedMember = current.memberId?.let { memberDao.getById(it)?.toDomain() }
        val clientRecord =
          ensureClientRecord(
            memberId = current.memberId,
            name = current.clientName,
            phone = linkedMember?.whatsappPhone ?: "",
            country = linkedMember?.country ?: "",
            interestType = linkedMember?.interestType ?: InterestType.PRODUITS,
            notes = "",
          )
        val nextClient =
          clientRecord.copy(
            totalOrders = clientRecord.totalOrders + 1,
            totalSpent = clientRecord.totalSpent + BusinessCalculations.saleTotalAmount(confirmed),
          )
        clientDao.upsert(nextClient)
        updatedClient = nextClient.toDomain()

        if (linkedMember != null &&
          linkedMember.status != MemberStatus.CLIENT &&
          linkedMember.status != MemberStatus.PARTENAIRE
        ) {
          val promoted =
            linkedMember.copy(
              status = MemberStatus.CLIENT,
              lastActivityAt = System.currentTimeMillis(),
            )
          memberDao.upsert(MemberEntity.fromDomain(promoted))
          updatedMember = promoted
        }

        logAction(
          "Vente confirmée",
          "${confirmed.clientName} (${confirmed.productName}) • Comm: ${Formatters.formatCurrency(commission, currentSettings.currencySymbol)}, Cashback: ${Formatters.formatCurrency(cashback, currentSettings.currencySymbol)}",
        )
        Result.success(confirmed)
      }
    result.getOrNull()?.let { confirmed ->
      mirrorCloud { gw ->
        gw.upsertSale(confirmed)
        updatedClient?.let { gw.upsertClient(it) }
        updatedMember?.let { gw.upsertMember(it) }
      }
    }
    return result
  }

  override suspend fun markSaleDelivered(saleId: Long): Result<Sale> {
    val result =
      database.withTransaction {
        val currentEntity =
          saleDao.getById(saleId)
            ?: return@withTransaction Result.failure(
              IllegalArgumentException("Commande introuvable")
            )
        val current = currentEntity.toDomain()
        val now = System.currentTimeMillis()
        val updated =
          current.copy(
            deliveryStatus = DeliveryStatus.LIVREE,
            deliveredAt = now,
          )
        saleDao.upsert(SaleEntity.fromDomain(updated))
        logAction(
          "Automatisation : commande livrée",
          "${updated.clientName} • ${updated.productName} marquée comme livrée.",
        )
        Result.success(updated)
      }
    result.getOrNull()?.let { updated ->
      mirrorCloud { it.upsertSale(updated) }
    }
    return result
  }

  override suspend fun cancelSale(saleId: Long): Result<Sale> {
    val result =
      database.withTransaction {
        val currentEntity =
          saleDao.getById(saleId)
            ?: return@withTransaction Result.failure(IllegalArgumentException("Vente introuvable"))
        val current = currentEntity.toDomain()
        val cancelled =
          current.copy(
            status = SaleStatus.ANNULEE,
            creditedCommission = 0L,
            creditedCashback = 0L,
          )
        saleDao.upsert(SaleEntity.fromDomain(cancelled))
        logAction("Vente annulée", "${cancelled.clientName} • ${cancelled.productName}")
        Result.success(cancelled)
      }
    result.getOrNull()?.let { cancelled ->
      mirrorCloud { it.upsertSale(cancelled) }
    }
    return result
  }

  override suspend fun deleteSale(saleId: Long) {
    val existing = saleDao.getById(saleId)
    saleDao.deleteById(saleId)
    if (existing != null) {
      logAction("Vente supprimée", "${existing.clientName} • ${existing.productName}")
    }
    mirrorCloud { it.deleteSale(saleId) }
  }

  override suspend fun requestWithdrawal(amount: Long, note: String): Result<Withdrawal> {
    if (amount <= 0L) {
      return Result.failure(IllegalArgumentException("Le montant doit être supérieur à zéro."))
    }
    val currentSettings = settings.first()
    if (amount < currentSettings.withdrawalThreshold) {
      val thresholdText =
        Formatters.formatCurrency(
          currentSettings.withdrawalThreshold,
          currentSettings.currencySymbol,
        )
      return Result.failure(
        IllegalArgumentException("Le seuil minimum de retrait est de $thresholdText.")
      )
    }
    val currentSales = saleDao.getAllOnce().map { it.toDomain() }
    val currentWithdrawals = withdrawalDao.getAllOnce().map { it.toDomain() }
    val summary = BusinessCalculations.computeWalletSummary(currentSales, currentWithdrawals)
    if (amount > summary.availableBalance) {
      return Result.failure(IllegalArgumentException("Solde disponible insuffisant."))
    }
    val withdrawal =
      Withdrawal(
        amount = amount,
        requestDate = System.currentTimeMillis(),
        note = note.trim(),
      )
    val id = withdrawalDao.upsert(WithdrawalEntity.fromDomain(withdrawal))
    val saved = withdrawal.copy(id = id)
    logAction(
      "Retrait enregistré",
      "${Formatters.formatCurrency(amount, currentSettings.currencySymbol)} ${if (note.isNotBlank()) "($note)" else ""}".trim(),
    )
    mirrorCloud { it.createWithdrawal(saved) }
    return Result.success(saved)
  }

  override suspend fun upsertFollowUp(followUp: FollowUp): Long {
    val id = followUpDao.upsert(FollowUpEntity.fromDomain(followUp))
    val savedId = if (followUp.id == 0L) id else followUp.id
    var updatedMember: Member? = null
    if (followUp.memberId != null) {
      memberDao.getById(followUp.memberId)?.let { m ->
        val updated = m.copy(lastActivityAt = System.currentTimeMillis())
        memberDao.upsert(updated)
        updatedMember = updated.toDomain()
      }
    }
    val label = if (followUp.id == 0L) "Relance planifiée" else "Relance modifiée"
    logAction(label, "${followUp.clientName} (${followUp.reason.label})")
    mirrorCloud { gw ->
      gw.upsertFollowUp(followUp.copy(id = savedId))
      updatedMember?.let { gw.upsertMember(it) }
    }
    return savedId
  }

  override suspend fun markFollowUpDone(followUpId: Long) {
    val current = followUpDao.getAllOnce().find { it.id == followUpId } ?: return
    val now = System.currentTimeMillis()
    val updatedFollowUp = current.copy(isDone = true, completedAt = now)
    followUpDao.upsert(updatedFollowUp)
    var updatedMember: Member? = null
    var savedInteraction: MemberInteraction? = null
    if (current.memberId != null) {
      memberDao.getById(current.memberId)?.let { m ->
        val updated = m.copy(lastActivityAt = now)
        memberDao.upsert(updated)
        updatedMember = updated.toDomain()
      }
      val interaction =
        MemberInteraction(
          memberId = current.memberId,
          timestamp = now,
          channel = InteractionChannel.WHATSAPP,
          summary = "Relance effectuée : ${current.message.take(120)}",
        )
      val iId = interactionDao.insert(MemberInteractionEntity.fromDomain(interaction))
      savedInteraction = interaction.copy(id = iId)
    }
    logAction("Relance effectuée", current.clientName)
    mirrorCloud { gw ->
      gw.upsertFollowUp(updatedFollowUp.toDomain())
      updatedMember?.let { gw.upsertMember(it) }
      savedInteraction?.let { gw.upsertInteraction(it) }
    }
  }

  override suspend fun deleteFollowUp(followUpId: Long) {
    val current = followUpDao.getAllOnce().find { it.id == followUpId }
    followUpDao.deleteById(followUpId)
    if (current != null) {
      logAction("Relance supprimée", current.clientName)
    }
    mirrorCloud { it.deleteFollowUp(followUpId) }
  }

  override suspend fun exportBackupJson(): String {
    val snapshot =
      BackupSnapshot(
        schemaVersion = 4,
        exportedAt = System.currentTimeMillis(),
        settings = settings.first(),
        countries = countries.first(),
        packs = packs.first(),
        categories = categories.first(),
        templates = templates.first(),
        members = memberDao.getAllOnce().map { it.toDomain() },
        clients = clientDao.getAllOnce().map { it.toDomain() },
        interactions = interactionDao.getAllOnce().map { it.toDomain() },
        products = productDao.getAllOnce().map { it.toDomain() },
        sales = saleDao.getAllOnce().map { it.toDomain() },
        withdrawals = withdrawalDao.getAllOnce().map { it.toDomain() },
        followUps = followUpDao.getAllOnce().map { it.toDomain() },
        activityLogs = activityLogDao.getAllOnce().map { it.toDomain() },
      )
    logAction("Sauvegarde JSON exportée", "${snapshot.members.size} contacts, ${snapshot.sales.size} ventes")
    return json.encodeToString(snapshot)
  }

  override suspend fun importBackupJson(rawJson: String): Result<Unit> {
    return runCatching {
      val snapshot = json.decodeFromString<BackupSnapshot>(rawJson)
      database.withTransaction {
        memberDao.deleteAll()
        clientDao.deleteAll()
        interactionDao.deleteAll()
        productDao.deleteAll()
        saleDao.deleteAll()
        withdrawalDao.deleteAll()
        followUpDao.deleteAll()
        activityLogDao.deleteAll()

        memberDao.insertAll(snapshot.members.map { MemberEntity.fromDomain(it) })
        clientDao.insertAll(snapshot.clients.map { ClientEntity.fromDomain(it) })
        interactionDao.insertAll(snapshot.interactions.map { MemberInteractionEntity.fromDomain(it) })
        productDao.insertAll(snapshot.products.map { ProductEntity.fromDomain(it) })
        saleDao.insertAll(snapshot.sales.map { SaleEntity.fromDomain(it) })
        withdrawalDao.insertAll(snapshot.withdrawals.map { WithdrawalEntity.fromDomain(it) })
        followUpDao.insertAll(snapshot.followUps.map { FollowUpEntity.fromDomain(it) })
        activityLogDao.insertAll(snapshot.activityLogs.map { ActivityLogEntity.fromDomain(it) })
      }
      preferencesStore.saveSettings(snapshot.settings)
      preferencesStore.saveCountries(snapshot.countries)
      preferencesStore.savePacks(snapshot.packs)
      preferencesStore.saveCategories(snapshot.categories)
      preferencesStore.saveTemplates(snapshot.templates)
      logAction(
        "Sauvegarde JSON restaurée",
        "${snapshot.members.size} contacts et ${snapshot.sales.size} ventes importés.",
      )
      mirrorCloud { gw ->
        gw.clearAllUserSubcollections()
        gw.pushFullWorkspace(
          settings = snapshot.settings,
          countries = snapshot.countries,
          categories = snapshot.categories,
          packs = snapshot.packs,
          templates = snapshot.templates,
          members = snapshot.members,
          clients = snapshot.clients,
          interactions = snapshot.interactions,
          products = snapshot.products,
          sales = snapshot.sales,
          withdrawals = snapshot.withdrawals,
          followUps = snapshot.followUps,
          activityLogs = snapshot.activityLogs,
        )
      }
    }
  }

  override suspend fun exportMembersCsv(): String {
    val allMembers = memberDao.getAllOnce().map { it.toDomain() }
    logAction("Export CSV prospects", "${allMembers.size} fiches exportées.")
    return BusinessCalculations.buildMembersCsv(allMembers)
  }

  override suspend fun importMembersCsv(
    rawCsv: String,
    skipDuplicates: Boolean,
  ): Result<CsvImportResult> {
    val importedMembersForCloud = mutableListOf<Member>()
    val createdClientsForCloud = mutableListOf<Client>()
    var countriesUpdated = false

    val result =
      runCatching {
        val currentSettings = settings.first()
        val availableCountries = countries.first()
        val availablePacks = packs.first()
        val defaultCountry =
          currentSettings.userCountry.ifBlank { availableCountries.firstOrNull() ?: "Côte d'Ivoire" }
        val defaultPack = availablePacks.firstOrNull()?.name ?: "Étudiant"

        val parsed =
          BusinessCalculations.parseMembersCsv(
            rawCsv = rawCsv,
            defaultCountry = defaultCountry,
            defaultPack = defaultPack,
          )
        if (parsed.parsedMembers.isEmpty() && parsed.invalidRowsCount == 0) {
          throw IllegalArgumentException("Le fichier CSV ne contient aucun contact exploitable.")
        }

        database.withTransaction {
          val existingList = memberDao.getAllOnce().map { it.toDomain() }.toMutableList()
          val updatedCountries = availableCountries.toMutableList()
          var importedCount = 0
          var skippedDuplicatesCount = 0

          parsed.parsedMembers.forEach { candidate ->
            val isDup = existingList.any { BusinessCalculations.isPotentialDuplicate(candidate, it) }
            if (skipDuplicates && isDup) {
              skippedDuplicatesCount++
            } else {
              val savedId = memberDao.upsert(MemberEntity.fromDomain(candidate))
              val saved = candidate.copy(id = savedId)
              existingList.add(saved)
              importedMembersForCloud.add(saved)
              importedCount++

              if (candidate.country.isNotBlank() &&
                updatedCountries.none { it.equals(candidate.country, ignoreCase = true) }
              ) {
                updatedCountries.add(candidate.country)
              }

              if (candidate.status == MemberStatus.CLIENT || candidate.status == MemberStatus.PARTENAIRE) {
                val c =
                  ensureClientRecord(
                    memberId = savedId,
                    name = candidate.name,
                    phone = candidate.whatsappPhone,
                    country = candidate.country,
                    interestType = candidate.interestType,
                    notes = candidate.notes,
                  )
                createdClientsForCloud.add(c.toDomain())
              }
            }
          }

          if (updatedCountries.size > availableCountries.size) {
            preferencesStore.saveCountries(updatedCountries)
            countriesUpdated = true
          }

          logAction(
            "Import CSV contacts",
            "$importedCount importé(s), $skippedDuplicatesCount doublon(s) ignoré(s), ${parsed.invalidRowsCount} ligne(s) invalide(s).",
          )

          CsvImportResult(
            importedCount = importedCount,
            skippedDuplicatesCount = skippedDuplicatesCount,
            invalidRowsCount = parsed.invalidRowsCount,
          )
        }
      }

    if (result.isSuccess) {
      val s = settings.first()
      val c = countries.first()
      val cat = categories.first()
      mirrorCloud { gw ->
        if (countriesUpdated) gw.saveWorkspaceConfig(s, c, cat)
        importedMembersForCloud.forEach { gw.upsertMember(it) }
        createdClientsForCloud.forEach { gw.upsertClient(it) }
      }
    }
    return result
  }

  override suspend fun exportSalesCsv(): String {
    val allSales = saleDao.getAllOnce().map { it.toDomain() }
    logAction("Export CSV ventes", "${allSales.size} ventes exportées.")
    return BusinessCalculations.buildSalesCsv(allSales)
  }

  override suspend fun exportCommissionsCsv(): String {
    val allSales = saleDao.getAllOnce().map { it.toDomain() }
    val allWithdrawals = withdrawalDao.getAllOnce().map { it.toDomain() }
    logAction("Export CSV commissions", "Historique des gains et retraits exporté.")
    return BusinessCalculations.buildCommissionsCsv(allSales, allWithdrawals)
  }

  override suspend fun resetAllData() {
    clearAllRoomTables()
    preferencesStore.resetPreferencesKeepingPassword()
    logAction("Remise à zéro", "Toutes les données métier ont été effacées.")
    mirrorCloud { it.clearAllUserSubcollections() }
  }
}
