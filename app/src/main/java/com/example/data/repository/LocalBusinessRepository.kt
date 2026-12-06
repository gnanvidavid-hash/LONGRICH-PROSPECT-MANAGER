package com.example.data.repository

import androidx.room.withTransaction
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
import com.example.model.UserAccount
import com.example.model.UserProfileSummary
import com.example.model.Withdrawal
import com.example.model.toProfileSummary
import com.example.util.BusinessCalculations
import com.example.util.CsvImportResult
import com.example.util.Formatters
import com.example.util.PasswordHasher
import com.example.util.PinMatchResult
import com.example.util.UserAccountMatcher
import java.util.UUID
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

class LocalBusinessRepository(
  private val database: AppDatabase,
  private val preferencesStore: PreferencesStore,
) : BusinessDataSource {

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

  override val hasPassword: Flow<Boolean> = preferencesStore.hasPasswordFlow
  override val hasPin: Flow<Boolean> = preferencesStore.hasPinFlow
  override val savedUsers: Flow<List<UserProfileSummary>> =
    preferencesStore.usersFlow.map { users -> users.map { it.toProfileSummary() } }
  override val activeUser: Flow<UserProfileSummary?> =
    preferencesStore.activeUserFlow.map { it?.toProfileSummary() }
  override val isSessionConnected: Flow<Boolean> = preferencesStore.isSessionConnectedFlow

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

  private suspend fun logAction(title: String, details: String) {
    activityLogDao.insert(
      ActivityLogEntity(
        timestamp = System.currentTimeMillis(),
        title = title,
        details = details,
      )
    )
  }

  override suspend fun createAccount(
    country: String,
    lastName: String,
    firstName: String,
    password: String,
    pin: String,
  ): UserProfileSummary {
    val cleanCountry = country.trim()
    val cleanLastName = lastName.trim()
    val cleanFirstName = firstName.trim()
    val now = System.currentTimeMillis()
    val passSalt = PasswordHasher.generateSalt()
    val passHash = PasswordHasher.hashPassword(password, passSalt)
    val pinSalt = PasswordHasher.generateSalt()
    val pinHash = PasswordHasher.hashPassword(pin, pinSalt)
    val account =
      UserAccount(
        id = UUID.randomUUID().toString(),
        firstName = cleanFirstName,
        lastName = cleanLastName,
        country = cleanCountry,
        passwordHash = passHash,
        passwordSalt = passSalt,
        pinHash = pinHash,
        pinSalt = pinSalt,
        createdAt = now,
        lastLoginAt = now,
      )
    preferencesStore.addUserAndConnect(account)
    logAction("Compte créé", "$cleanFirstName $cleanLastName ($cleanCountry) — PIN à 5 chiffres activé.")
    return account.toProfileSummary()
  }

  override suspend fun setPin(pin: String) {
    val active = preferencesStore.getActiveUserOnce() ?: return
    val pinSalt = PasswordHasher.generateSalt()
    val pinHash = PasswordHasher.hashPassword(pin, pinSalt)
    preferencesStore.updateUserPin(active.id, pinHash, pinSalt, markConnected = true)
    logAction("Code PIN configuré", "Déverrouillage par PIN à 5 chiffres activé pour ${active.fullName}.")
  }

  override suspend fun loginWithPassword(
    password: String,
    preferredUserId: String?,
  ): AuthLoginResult {
    if (verifyAdminAccessCode(password)) {
      logAction("Connexion administrateur", "Session administrateur ouverte.")
      return AuthLoginResult.AdminSignedIn
    }
    val users = preferencesStore.getUsersOnce()
    val active = preferencesStore.getActiveUserOnce()
    val matched =
      UserAccountMatcher.recognizeByPassword(
        users = users,
        password = password,
        preferredUserId = preferredUserId ?: active?.id,
      ) ?: return AuthLoginResult.InvalidCredentials
    preferencesStore.connectUserSession(matched.id)
    logAction("Connexion utilisateur", "${matched.fullName} (${matched.country}) connecté par mot de passe.")
    return AuthLoginResult.UserSignedIn(matched.toProfileSummary())
  }

  override suspend fun loginOrUnlockWithPin(
    pin: String,
    preferredUserId: String?,
    restrictToActiveSession: Boolean,
  ): PinLoginResult {
    val users = preferencesStore.getUsersOnce()
    val active = preferencesStore.getActiveUserOnce()
    val effectivePreferred =
      if (restrictToActiveSession) active?.id ?: preferredUserId else preferredUserId
    return when (
      val match =
        UserAccountMatcher.recognizeByPin(
          users = users,
          pin = pin,
          preferredUserId = effectivePreferred,
          restrictToPreferred = restrictToActiveSession,
        )
    ) {
      is PinMatchResult.Matched -> {
        preferencesStore.connectUserSession(match.user.id)
        PinLoginResult.Unlocked(match.user.toProfileSummary())
      }
      is PinMatchResult.Ambiguous -> {
        PinLoginResult.Ambiguous(match.candidates.map { it.toProfileSummary() })
      }
      PinMatchResult.NotFound -> PinLoginResult.InvalidPin
    }
  }

  override suspend fun disconnectSession() {
    val active = preferencesStore.getActiveUserOnce()
    preferencesStore.disconnectSession()
    if (active != null) {
      logAction("Déconnexion", "${active.fullName} s'est déconnecté(e).")
    }
  }

  override suspend fun verifyOwnerPassword(password: String): Boolean {
    val users = preferencesStore.getUsersOnce()
    val active = preferencesStore.getActiveUserOnce()
    return UserAccountMatcher.recognizeByPassword(users, password, active?.id) != null
  }

  override suspend fun verifyPin(pin: String): Boolean {
    val users = preferencesStore.getUsersOnce()
    val active = preferencesStore.getActiveUserOnce()
    return UserAccountMatcher.recognizeByPin(
      users = users,
      pin = pin,
      preferredUserId = active?.id,
      restrictToPreferred = active != null,
    ) is PinMatchResult.Matched
  }

  override fun verifyAdminAccessCode(code: String): Boolean {
    return PasswordHasher.verifyAdminAccessCode(code)
  }

  override suspend fun changeOwnerPassword(
    currentPassword: String,
    newPassword: String,
  ): Boolean {
    val users = preferencesStore.getUsersOnce()
    val active = preferencesStore.getActiveUserOnce()
    val target =
      active?.takeIf {
        PasswordHasher.verifyPassword(currentPassword, it.passwordSalt, it.passwordHash)
      } ?: UserAccountMatcher.recognizeByPassword(users, currentPassword, active?.id)
        ?: return false
    val salt = PasswordHasher.generateSalt()
    val hash = PasswordHasher.hashPassword(newPassword, salt)
    preferencesStore.updateUserPassword(target.id, hash, salt)
    logAction("Mot de passe modifié", "Le mot de passe de ${target.fullName} a été mis à jour.")
    return true
  }

  override suspend fun resetForgottenPassword(
    lastName: String,
    firstName: String,
    country: String,
    pin: String,
    newPassword: String,
  ): Result<Unit> {
    val users = preferencesStore.getUsersOnce()
    if (users.isEmpty()) {
      return Result.failure(IllegalStateException("Aucun compte local trouvé."))
    }
    val matchedUser =
      UserAccountMatcher.findForIdentityReset(users, lastName, firstName, country)
        ?: return Result.failure(
          IllegalArgumentException("Aucun compte ne correspond à ce Nom, Prénom et Pays.")
        )

    val hasPinConfigured = matchedUser.pinHash.isNotBlank() && matchedUser.pinSalt.isNotBlank()
    if (hasPinConfigured &&
      !PasswordHasher.verifyPassword(pin, matchedUser.pinSalt, matchedUser.pinHash)
    ) {
      return Result.failure(IllegalArgumentException("Le code PIN à 5 chiffres est incorrect pour ce compte."))
    }

    val salt = PasswordHasher.generateSalt()
    val hash = PasswordHasher.hashPassword(newPassword, salt)
    preferencesStore.updateUserPassword(matchedUser.id, hash, salt)
    logAction("Mot de passe réinitialisé", "Mot de passe réinitialisé pour ${matchedUser.fullName}.")
    return Result.success(Unit)
  }

  override suspend fun changePin(currentPassword: String, newPin: String): Boolean {
    val users = preferencesStore.getUsersOnce()
    val active = preferencesStore.getActiveUserOnce()
    val target =
      active?.takeIf {
        PasswordHasher.verifyPassword(currentPassword, it.passwordSalt, it.passwordHash)
      } ?: UserAccountMatcher.recognizeByPassword(users, currentPassword, active?.id)
        ?: return false
    val salt = PasswordHasher.generateSalt()
    val hash = PasswordHasher.hashPassword(newPin, salt)
    preferencesStore.updateUserPin(target.id, hash, salt)
    logAction("Code PIN modifié", "Le code PIN à 5 chiffres de ${target.fullName} a été mis à jour.")
    return true
  }

  override suspend fun updateSettings(settings: AppSettings, logMessage: String?) {
    preferencesStore.saveSettings(settings)
    if (!logMessage.isNullOrBlank()) {
      logAction("Paramètre modifié", logMessage)
    }
  }

  override suspend fun updateCountries(countries: List<String>) {
    preferencesStore.saveCountries(countries)
    logAction("Liste des pays mise à jour", "${countries.size} pays enregistrés.")
  }

  override suspend fun updatePacks(packs: List<MembershipPack>) {
    preferencesStore.savePacks(packs)
    logAction("Packs d'adhésion mis à jour", "${packs.size} packs configurés.")
  }

  override suspend fun updateCategories(categories: List<String>) {
    preferencesStore.saveCategories(categories)
    logAction("Catégories mises à jour", "${categories.size} catégories configurées.")
  }

  override suspend fun updateTemplates(templates: List<MessageTemplate>) {
    preferencesStore.saveTemplates(templates)
    logAction("Modèles WhatsApp mis à jour", "${templates.size} modèles disponibles.")
  }

  /**
   * Automations triggered on member save:
   * 1. When a NEW prospect is added in prospect pipeline stages, automatically creates a follow-up task.
   * 2. When a prospect becomes CLIENT or PARTENAIRE, automatically creates their Client card.
   * 3. Logs status changes and initial notes in member_interactions.
   */
  override suspend fun upsertMember(member: Member): Long {
    return database.withTransaction {
      val now = System.currentTimeMillis()
      val isNew = member.id == 0L
      val previous = if (!isNew) memberDao.getById(member.id)?.toDomain() else null
      val updatedMember = member.copy(lastActivityAt = now)
      val savedId = memberDao.upsert(MemberEntity.fromDomain(updatedMember))
      val effectiveId = if (isNew) savedId else member.id

      val label = if (isNew) "Nouveau filleul/prospect" else "Fiche filleul modifiée"
      logAction(label, "${member.name} (${member.status.label} • ${member.interestType.label})")

      if (isNew) {
        val initialSummary =
          if (member.notes.isNotBlank()) {
            "Fiche créée (${member.status.label}) : ${member.notes.trim()}"
          } else {
            "Contact ajouté avec le statut « ${member.status.label} »."
          }
        interactionDao.insert(
          MemberInteractionEntity(
            memberId = effectiveId,
            timestamp = now,
            channel = InteractionChannel.NOTE.name,
            summary = initialSummary,
          )
        )
      } else if (previous != null && previous.status != member.status) {
        interactionDao.insert(
          MemberInteractionEntity(
            memberId = effectiveId,
            timestamp = now,
            channel = InteractionChannel.NOTE.name,
            summary = "Statut modifié : ${previous.status.label} → ${member.status.label}.",
          )
        )
      }

      val isProspectStage =
        member.status == MemberStatus.NOUVEAU ||
          member.status == MemberStatus.CONTACTE ||
          member.status == MemberStatus.INTERESSE ||
          member.status == MemberStatus.EN_DISCUSSION ||
          member.status == MemberStatus.A_RELANCER

      // Automation 1: New prospect -> auto-create follow-up task in 2 days
      if (isNew && isProspectStage) {
        val followUpMsg =
          when (member.interestType) {
            InterestType.PRODUITS ->
              "Bonjour {nom}, suite à notre échange sur les produits Longrich, souhaitez-vous des conseils ou passer commande ?"
            InterestType.OPPORTUNITE ->
              "Bonjour {nom}, suite à notre discussion sur l'opportunité Longrich, êtes-vous disponible pour voir comment démarrer ?"
            InterestType.LES_DEUX ->
              "Bonjour {nom}, suite à notre échange, faisons le point sur les produits Longrich et les packs d'adhésion adaptés."
          }
        followUpDao.upsert(
          FollowUpEntity(
            memberId = effectiveId,
            clientName = member.name,
            whatsappPhone = member.whatsappPhone,
            dueDate = now + 2 * 86_400_000L,
            reason = ReminderReason.SUIVI.name,
            message = followUpMsg,
          )
        )
        logAction(
          "Automatisation : suivi créé",
          "Tâche de suivi automatique planifiée pour ${member.name} dans 2 jours.",
        )
      }

      // Automation 2: Prospect converted to CLIENT or PARTENAIRE -> auto-create Client card if missing
      val isConverted =
        member.status == MemberStatus.CLIENT || member.status == MemberStatus.PARTENAIRE
      val wasConverted =
        previous != null &&
          (previous.status == MemberStatus.CLIENT || previous.status == MemberStatus.PARTENAIRE)
      if (isConverted && !wasConverted) {
        ensureClientRecord(
          memberId = effectiveId,
          name = member.name,
          phone = member.whatsappPhone,
          country = member.country,
          interestType = member.interestType,
          notes = member.notes,
        )
      }

      effectiveId
    }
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
    database.withTransaction {
      val existing = memberDao.getById(memberId)
      interactionDao.deleteForMember(memberId)
      memberDao.deleteById(memberId)
      if (existing != null) {
        logAction("Filleul supprimé", existing.name)
      }
    }
  }

  override suspend fun mergeDuplicateMembers(keepId: Long, duplicateId: Long): Result<Unit> {
    if (keepId == duplicateId) {
      return Result.failure(IllegalArgumentException("Sélectionnez deux fiches distinctes."))
    }
    return database.withTransaction {
      val keep =
        memberDao.getById(keepId)?.toDomain()
          ?: return@withTransaction Result.failure(IllegalArgumentException("Fiche principale introuvable."))
      val dup =
        memberDao.getById(duplicateId)?.toDomain()
          ?: return@withTransaction Result.failure(IllegalArgumentException("Doublon introuvable."))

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

      // Re-link interactions, follow-ups, sales, and client records to the kept member ID
      interactionDao.reassignMember(oldMemberId = duplicateId, targetMemberId = keepId)
      interactionDao.insert(
        MemberInteractionEntity(
          memberId = keepId,
          timestamp = System.currentTimeMillis(),
          channel = InteractionChannel.NOTE.name,
          summary = "Doublon fusionné : fiche « ${dup.name} » (${dup.whatsappPhone}).",
        )
      )
      followUpDao.getAllOnce().filter { it.memberId == duplicateId }.forEach { f ->
        followUpDao.upsert(f.copy(memberId = keepId, clientName = mergedMember.name))
      }
      saleDao.getAllOnce().filter { it.memberId == duplicateId }.forEach { s ->
        saleDao.upsert(s.copy(memberId = keepId))
      }
      clientDao.getByMemberId(duplicateId)?.let { dupClient ->
        val keepClient = clientDao.getByMemberId(keepId)
        if (keepClient != null) {
          clientDao.upsert(
            keepClient.copy(
              totalOrders = keepClient.totalOrders + dupClient.totalOrders,
              totalSpent = keepClient.totalSpent + dupClient.totalSpent,
            )
          )
          clientDao.deleteById(dupClient.id)
        } else {
          clientDao.upsert(dupClient.copy(memberId = keepId))
        }
      }

      memberDao.deleteById(duplicateId)
      logAction("Doublon fusionné", "${dup.name} fusionné dans ${keep.name}.")
      Result.success(Unit)
    }
  }

  override suspend fun addInteraction(interaction: MemberInteraction): Long {
    return database.withTransaction {
      val now = interaction.timestamp
      val savedId = interactionDao.insert(MemberInteractionEntity.fromDomain(interaction))
      memberDao.getById(interaction.memberId)?.let { m ->
        memberDao.upsert(m.copy(lastActivityAt = maxOf(m.lastActivityAt, now)))
      }
      logAction("Échange enregistré", "${interaction.channel.label} • ${interaction.summary.take(60)}")
      savedId
    }
  }

  override suspend fun deleteInteraction(interactionId: Long) {
    interactionDao.deleteById(interactionId)
  }

  override suspend fun upsertClient(client: Client): Long {
    val id = clientDao.upsert(ClientEntity.fromDomain(client))
    val label = if (client.id == 0L) "Client ajouté" else "Fiche client modifiée"
    logAction(label, client.name)
    return id
  }

  override suspend fun deleteClient(clientId: Long) {
    val existing = clientDao.getAllOnce().find { it.id == clientId }
    clientDao.deleteById(clientId)
    if (existing != null) {
      logAction("Client supprimé", existing.name)
    }
  }

  override suspend fun upsertProduct(product: Product): Long {
    val id = productDao.upsert(ProductEntity.fromDomain(product))
    val label = if (product.id == 0L) "Produit ajouté" else "Produit modifié"
    logAction(label, product.name)
    return id
  }

  override suspend fun deleteProduct(productId: Long) {
    val existing = productDao.getAllOnce().find { it.id == productId }
    productDao.deleteById(productId)
    if (existing != null) {
      logAction("Produit supprimé", existing.name)
    }
  }

  /**
   * Saves an order/sale. Commissions & cashback are NEVER credited automatically on creation.
   * Also updates linked member's lastActivityAt for inactivity tracking.
   */
  override suspend fun saveSale(sale: Sale): Long {
    return database.withTransaction {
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
      val id = saleDao.upsert(SaleEntity.fromDomain(sanitized))
      if (sanitized.memberId != null) {
        memberDao.getById(sanitized.memberId)?.let { m ->
          memberDao.upsert(m.copy(lastActivityAt = System.currentTimeMillis()))
        }
      }
      val actionTitle = if (sale.id == 0L) "Commande enregistrée" else "Commande modifiée"
      logAction(actionTitle, "${sanitized.clientName} • ${sanitized.productName}")
      id
    }
  }

  override suspend fun confirmSale(saleId: Long): Result<Sale> {
    return database.withTransaction {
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

      // Automation 2: Confirming an order ensures Client card exists and updates order totals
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
      clientDao.upsert(
        clientRecord.copy(
          totalOrders = clientRecord.totalOrders + 1,
          totalSpent = clientRecord.totalSpent + BusinessCalculations.saleTotalAmount(confirmed),
        )
      )

      // If linked member wasn't yet CLIENT or PARTENAIRE, promote to CLIENT
      if (linkedMember != null &&
        linkedMember.status != MemberStatus.CLIENT &&
        linkedMember.status != MemberStatus.PARTENAIRE
      ) {
        memberDao.upsert(
          MemberEntity.fromDomain(
            linkedMember.copy(
              status = MemberStatus.CLIENT,
              lastActivityAt = System.currentTimeMillis(),
            )
          )
        )
      }

      logAction(
        "Vente confirmée",
        "${confirmed.clientName} (${confirmed.productName}) • Comm: ${Formatters.formatCurrency(commission, currentSettings.currencySymbol)}, Cashback: ${Formatters.formatCurrency(cashback, currentSettings.currencySymbol)}",
      )
      Result.success(confirmed)
    }
  }

  override suspend fun markSaleDelivered(saleId: Long): Result<Sale> {
    return database.withTransaction {
      val currentEntity =
        saleDao.getById(saleId)
          ?: return@withTransaction Result.failure(IllegalArgumentException("Commande introuvable"))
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
  }

  override suspend fun cancelSale(saleId: Long): Result<Sale> {
    return database.withTransaction {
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
  }

  override suspend fun deleteSale(saleId: Long) {
    val existing = saleDao.getById(saleId)
    saleDao.deleteById(saleId)
    if (existing != null) {
      logAction("Vente supprimée", "${existing.clientName} • ${existing.productName}")
    }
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
    return Result.success(saved)
  }

  override suspend fun upsertFollowUp(followUp: FollowUp): Long {
    val id = followUpDao.upsert(FollowUpEntity.fromDomain(followUp))
    if (followUp.memberId != null) {
      memberDao.getById(followUp.memberId)?.let { m ->
        memberDao.upsert(m.copy(lastActivityAt = System.currentTimeMillis()))
      }
    }
    val label = if (followUp.id == 0L) "Relance planifiée" else "Relance modifiée"
    logAction(label, "${followUp.clientName} (${followUp.reason.label})")
    return id
  }

  override suspend fun markFollowUpDone(followUpId: Long) {
    val current = followUpDao.getAllOnce().find { it.id == followUpId } ?: return
    val now = System.currentTimeMillis()
    followUpDao.upsert(current.copy(isDone = true, completedAt = now))
    if (current.memberId != null) {
      memberDao.getById(current.memberId)?.let { m ->
        memberDao.upsert(m.copy(lastActivityAt = now))
      }
      interactionDao.insert(
        MemberInteractionEntity(
          memberId = current.memberId,
          timestamp = now,
          channel = InteractionChannel.WHATSAPP.name,
          summary = "Relance effectuée : ${current.message.take(120)}",
        )
      )
    }
    logAction("Relance effectuée", current.clientName)
  }

  override suspend fun deleteFollowUp(followUpId: Long) {
    val current = followUpDao.getAllOnce().find { it.id == followUpId }
    followUpDao.deleteById(followUpId)
    if (current != null) {
      logAction("Relance supprimée", current.clientName)
    }
  }

  override suspend fun exportBackupJson(): String {
    val users = preferencesStore.getUsersOnce()
    val active = preferencesStore.getActiveUserOnce()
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
        users = users,
        activeUserId = active?.id,
      )
    logAction("Sauvegarde JSON exportée", "${snapshot.members.size} filleuls, ${snapshot.sales.size} ventes")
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
      preferencesStore.mergeUsersFromBackup(snapshot.users, snapshot.activeUserId)
      preferencesStore.saveSettings(snapshot.settings)
      preferencesStore.saveCountries(snapshot.countries)
      preferencesStore.savePacks(snapshot.packs)
      preferencesStore.saveCategories(snapshot.categories)
      preferencesStore.saveTemplates(snapshot.templates)
      logAction(
        "Sauvegarde JSON restaurée",
        "${snapshot.members.size} filleuls et ${snapshot.sales.size} ventes importés.",
      )
    }
  }

  override suspend fun exportMembersCsv(): String {
    val allMembers = memberDao.getAllOnce().map { it.toDomain() }
    logAction("Export CSV filleuls", "${allMembers.size} fiches exportées.")
    return BusinessCalculations.buildMembersCsv(allMembers)
  }

  override suspend fun importMembersCsv(
    rawCsv: String,
    skipDuplicates: Boolean,
  ): Result<CsvImportResult> {
    return runCatching {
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
            importedCount++

            if (candidate.country.isNotBlank() &&
              updatedCountries.none { it.equals(candidate.country, ignoreCase = true) }
            ) {
              updatedCountries.add(candidate.country)
            }

            if (candidate.status == MemberStatus.CLIENT || candidate.status == MemberStatus.PARTENAIRE) {
              ensureClientRecord(
                memberId = savedId,
                name = candidate.name,
                phone = candidate.whatsappPhone,
                country = candidate.country,
                interestType = candidate.interestType,
                notes = candidate.notes,
              )
            }
          }
        }

        if (updatedCountries.size > availableCountries.size) {
          preferencesStore.saveCountries(updatedCountries)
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
    preferencesStore.resetPreferencesKeepingPassword()
    logAction("Remise à zéro", "Toutes les données métier ont été effacées.")
  }
}
