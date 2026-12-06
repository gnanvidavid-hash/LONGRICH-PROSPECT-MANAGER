package com.example.data.repository

import androidx.room.withTransaction
import com.example.data.local.ActivityLogEntity
import com.example.data.local.AppDatabase
import com.example.data.local.ClientEntity
import com.example.data.local.FollowUpEntity
import com.example.data.local.MemberEntity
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
import com.example.model.InterestType
import com.example.model.Member
import com.example.model.MemberStatus
import com.example.model.MembershipPack
import com.example.model.MessageTemplate
import com.example.model.Product
import com.example.model.ReminderReason
import com.example.model.Sale
import com.example.model.SaleStatus
import com.example.model.Withdrawal
import com.example.util.BusinessCalculations
import com.example.util.Formatters
import com.example.util.PasswordHasher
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
  private val productDao = database.productDao()
  private val saleDao = database.saleDao()
  private val withdrawalDao = database.withdrawalDao()
  private val followUpDao = database.followUpDao()
  private val activityLogDao = database.activityLogDao()

  override val hasPassword: Flow<Boolean> = preferencesStore.hasPasswordFlow
  override val hasPin: Flow<Boolean> = preferencesStore.hasPinFlow
  override val settings: Flow<AppSettings> = preferencesStore.settingsFlow
  override val countries: Flow<List<String>> = preferencesStore.countriesFlow
  override val packs: Flow<List<MembershipPack>> = preferencesStore.packsFlow
  override val categories: Flow<List<String>> = preferencesStore.categoriesFlow
  override val templates: Flow<List<MessageTemplate>> = preferencesStore.templatesFlow

  override val members: Flow<List<Member>> =
    memberDao.observeAll().map { list -> list.map { it.toDomain() } }

  override val clients: Flow<List<Client>> =
    clientDao.observeAll().map { list -> list.map { it.toDomain() } }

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
  ) {
    val cleanCountry = country.trim()
    val cleanLastName = lastName.trim()
    val cleanFirstName = firstName.trim()
    val passSalt = PasswordHasher.generateSalt()
    val passHash = PasswordHasher.hashPassword(password, passSalt)
    val pinSalt = PasswordHasher.generateSalt()
    val pinHash = PasswordHasher.hashPassword(pin, pinSalt)
    preferencesStore.saveAccountCredentials(
      country = cleanCountry,
      lastName = cleanLastName,
      firstName = cleanFirstName,
      passwordHash = passHash,
      passwordSalt = passSalt,
      pinHash = pinHash,
      pinSalt = pinSalt,
    )
    logAction("Compte créé", "$cleanFirstName $cleanLastName ($cleanCountry) — PIN à 5 chiffres activé.")
  }

  override suspend fun setPin(pin: String) {
    val pinSalt = PasswordHasher.generateSalt()
    val pinHash = PasswordHasher.hashPassword(pin, pinSalt)
    preferencesStore.savePinCredentials(pinHash, pinSalt)
    logAction("Code PIN configuré", "Déverrouillage par PIN à 5 chiffres activé.")
  }

  override suspend fun verifyOwnerPassword(password: String): Boolean {
    val credentials = preferencesStore.getPasswordCredentials() ?: return false
    return PasswordHasher.verifyPassword(
      password = password,
      saltBase64 = credentials.second,
      expectedHashBase64 = credentials.first,
    )
  }

  override suspend fun verifyPin(pin: String): Boolean {
    val credentials = preferencesStore.getPinCredentials() ?: return false
    return PasswordHasher.verifyPassword(
      password = pin,
      saltBase64 = credentials.second,
      expectedHashBase64 = credentials.first,
    )
  }

  override fun verifyAdminAccessCode(code: String): Boolean {
    return PasswordHasher.verifyAdminAccessCode(code)
  }

  override suspend fun changeOwnerPassword(
    currentPassword: String,
    newPassword: String,
  ): Boolean {
    if (!verifyOwnerPassword(currentPassword)) return false
    val salt = PasswordHasher.generateSalt()
    val hash = PasswordHasher.hashPassword(newPassword, salt)
    preferencesStore.savePasswordCredentials(hash, salt)
    logAction("Mot de passe modifié", "Le mot de passe du compte a été mis à jour.")
    return true
  }

  override suspend fun resetForgottenPassword(
    lastName: String,
    firstName: String,
    country: String,
    pin: String,
    newPassword: String,
  ): Result<Unit> {
    val hasPinConfigured = preferencesStore.getPinCredentials() != null
    if (hasPinConfigured && !verifyPin(pin)) {
      return Result.failure(IllegalArgumentException("Le code PIN à 5 chiffres est incorrect."))
    }
    val identity = preferencesStore.getAccountIdentity()
    if (identity != null) {
      val (storedLast, storedFirst, storedCountry) = identity
      val lastOk = storedLast.isBlank() || storedLast.equals(lastName.trim(), ignoreCase = true)
      val firstOk = storedFirst.isBlank() || storedFirst.equals(firstName.trim(), ignoreCase = true)
      val countryOk = storedCountry.isBlank() || storedCountry.equals(country.trim(), ignoreCase = true)
      if (!lastOk || !firstOk || !countryOk) {
        return Result.failure(
          IllegalArgumentException("Les informations (Nom, Prénom ou Pays) ne correspondent pas au compte.")
        )
      }
    } else if (!hasPinConfigured) {
      return Result.failure(IllegalStateException("Aucun compte local trouvé."))
    }

    val salt = PasswordHasher.generateSalt()
    val hash = PasswordHasher.hashPassword(newPassword, salt)
    preferencesStore.savePasswordCredentials(hash, salt)
    logAction("Mot de passe réinitialisé", "Réinitialisation effectuée après vérification d'identité.")
    return Result.success(Unit)
  }

  override suspend fun changePin(currentPassword: String, newPin: String): Boolean {
    if (!verifyOwnerPassword(currentPassword)) return false
    val salt = PasswordHasher.generateSalt()
    val hash = PasswordHasher.hashPassword(newPin, salt)
    preferencesStore.savePinCredentials(hash, salt)
    logAction("Code PIN modifié", "Le code PIN à 5 chiffres a été mis à jour.")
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
   * 1. When a NEW prospect is added (PROSPECT / CONTACTE), automatically creates a follow-up task.
   * 2. When a prospect becomes a client/partner (INSCRIT / ACTIF), automatically creates their Client card.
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

      // Automation 1: New prospect -> auto-create follow-up task in 2 days
      if (isNew && (member.status == MemberStatus.PROSPECT || member.status == MemberStatus.CONTACTE)) {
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

      // Automation 2: Prospect converted to INSCRIT or ACTIF -> auto-create Client card if missing
      val becameClientOrPartner =
        (member.status == MemberStatus.INSCRIT || member.status == MemberStatus.ACTIF) &&
          (previous == null ||
            (previous.status != MemberStatus.INSCRIT && previous.status != MemberStatus.ACTIF))
      if (becameClientOrPartner) {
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
    val existing = memberDao.getById(memberId)
    memberDao.deleteById(memberId)
    if (existing != null) {
      logAction("Filleul supprimé", existing.name)
    }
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

      // If linked member was a prospect/contacted, mark as ACTIF
      if (linkedMember != null &&
        (linkedMember.status == MemberStatus.PROSPECT || linkedMember.status == MemberStatus.CONTACTE)
      ) {
        memberDao.upsert(
          MemberEntity.fromDomain(
            linkedMember.copy(
              status = MemberStatus.ACTIF,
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
    val snapshot =
      BackupSnapshot(
        schemaVersion = 2,
        exportedAt = System.currentTimeMillis(),
        settings = settings.first(),
        countries = countries.first(),
        packs = packs.first(),
        categories = categories.first(),
        templates = templates.first(),
        members = memberDao.getAllOnce().map { it.toDomain() },
        clients = clientDao.getAllOnce().map { it.toDomain() },
        products = productDao.getAllOnce().map { it.toDomain() },
        sales = saleDao.getAllOnce().map { it.toDomain() },
        withdrawals = withdrawalDao.getAllOnce().map { it.toDomain() },
        followUps = followUpDao.getAllOnce().map { it.toDomain() },
        activityLogs = activityLogDao.getAllOnce().map { it.toDomain() },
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
        productDao.deleteAll()
        saleDao.deleteAll()
        withdrawalDao.deleteAll()
        followUpDao.deleteAll()
        activityLogDao.deleteAll()

        memberDao.insertAll(snapshot.members.map { MemberEntity.fromDomain(it) })
        clientDao.insertAll(snapshot.clients.map { ClientEntity.fromDomain(it) })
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
        "${snapshot.members.size} filleuls et ${snapshot.sales.size} ventes importés.",
      )
    }
  }

  override suspend fun exportMembersCsv(): String {
    val allMembers = memberDao.getAllOnce().map { it.toDomain() }
    logAction("Export CSV filleuls", "${allMembers.size} fiches exportées.")
    return BusinessCalculations.buildMembersCsv(allMembers)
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
