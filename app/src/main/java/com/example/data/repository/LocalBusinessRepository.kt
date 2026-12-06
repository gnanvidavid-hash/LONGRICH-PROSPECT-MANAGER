package com.example.data.repository

import androidx.room.withTransaction
import com.example.data.local.ActivityLogEntity
import com.example.data.local.AppDatabase
import com.example.data.local.FollowUpEntity
import com.example.data.local.MemberEntity
import com.example.data.local.PreferencesStore
import com.example.data.local.ProductEntity
import com.example.data.local.SaleEntity
import com.example.data.local.WithdrawalEntity
import com.example.model.ActivityLog
import com.example.model.AppSettings
import com.example.model.BackupSnapshot
import com.example.model.FollowUp
import com.example.model.Member
import com.example.model.MembershipPack
import com.example.model.MessageTemplate
import com.example.model.Product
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
  private val productDao = database.productDao()
  private val saleDao = database.saleDao()
  private val withdrawalDao = database.withdrawalDao()
  private val followUpDao = database.followUpDao()
  private val activityLogDao = database.activityLogDao()

  override val hasPassword: Flow<Boolean> = preferencesStore.hasPasswordFlow
  override val settings: Flow<AppSettings> = preferencesStore.settingsFlow
  override val countries: Flow<List<String>> = preferencesStore.countriesFlow
  override val packs: Flow<List<MembershipPack>> = preferencesStore.packsFlow
  override val categories: Flow<List<String>> = preferencesStore.categoriesFlow
  override val templates: Flow<List<MessageTemplate>> = preferencesStore.templatesFlow

  override val members: Flow<List<Member>> =
    memberDao.observeAll().map { list -> list.map { it.toDomain() } }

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

  override suspend fun createOwnerPassword(password: String) {
    val salt = PasswordHasher.generateSalt()
    val hash = PasswordHasher.hashPassword(password, salt)
    preferencesStore.savePasswordCredentials(hash, salt)
    logAction("Mot de passe configuré", "Protection du compte propriétaire activée.")
  }

  override suspend fun verifyOwnerPassword(password: String): Boolean {
    val credentials = preferencesStore.getPasswordCredentials() ?: return false
    return PasswordHasher.verifyPassword(
      password = password,
      saltBase64 = credentials.second,
      expectedHashBase64 = credentials.first,
    )
  }

  override suspend fun changeOwnerPassword(
    currentPassword: String,
    newPassword: String,
  ): Boolean {
    if (!verifyOwnerPassword(currentPassword)) return false
    val salt = PasswordHasher.generateSalt()
    val hash = PasswordHasher.hashPassword(newPassword, salt)
    preferencesStore.savePasswordCredentials(hash, salt)
    logAction("Mot de passe modifié", "Le mot de passe propriétaire a été mis à jour.")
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

  override suspend fun upsertMember(member: Member): Long {
    val id = memberDao.upsert(MemberEntity.fromDomain(member))
    val label = if (member.id == 0L) "Nouveau filleul/prospect" else "Fiche filleul modifiée"
    logAction(label, "${member.name} (${member.status.label})")
    return id
  }

  override suspend fun deleteMember(memberId: Long) {
    val existing = memberDao.getAllOnce().find { it.id == memberId }
    memberDao.deleteById(memberId)
    if (existing != null) {
      logAction("Filleul supprimé", existing.name)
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
   * Saves a sale. Note: commissions & cashback are NEVER credited automatically on creation
   * or edit. Credits only occur via explicit [confirmSale].
   */
  override suspend fun saveSale(sale: Sale): Long {
    val existing = if (sale.id != 0L) saleDao.getById(sale.id)?.toDomain() else null
    val sanitized =
      when {
        existing != null && existing.status == SaleStatus.CONFIRMEE && sale.status == SaleStatus.CONFIRMEE ->
          sale.copy(
            creditedCommission = existing.creditedCommission,
            creditedCashback = existing.creditedCashback,
          )
        sale.status == SaleStatus.CONFIRMEE ->
          // Force pending until explicit confirmation action if newly marked confirmed via form
          sale.copy(
            status = SaleStatus.EN_ATTENTE,
            creditedCommission = 0L,
            creditedCashback = 0L,
          )
        else -> sale.copy(creditedCommission = 0L, creditedCashback = 0L)
      }
    val id = saleDao.upsert(SaleEntity.fromDomain(sanitized))
    val actionTitle = if (sale.id == 0L) "Vente enregistrée" else "Vente modifiée"
    logAction(actionTitle, "${sanitized.clientName} • ${sanitized.productName}")
    return id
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
      logAction(
        "Vente confirmée",
        "${confirmed.clientName} (${confirmed.productName}) • Comm: ${Formatters.formatCurrency(commission, currentSettings.currencySymbol)}, Cashback: ${Formatters.formatCurrency(cashback, currentSettings.currencySymbol)}",
      )
      Result.success(confirmed)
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
    val label = if (followUp.id == 0L) "Relance planifiée" else "Relance modifiée"
    logAction(label, "${followUp.clientName} (${followUp.reason.label})")
    return id
  }

  override suspend fun markFollowUpDone(followUpId: Long) {
    val current = followUpDao.getAllOnce().find { it.id == followUpId } ?: return
    followUpDao.upsert(
      current.copy(isDone = true, completedAt = System.currentTimeMillis())
    )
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
        schemaVersion = 1,
        exportedAt = System.currentTimeMillis(),
        settings = settings.first(),
        countries = countries.first(),
        packs = packs.first(),
        categories = categories.first(),
        templates = templates.first(),
        members = memberDao.getAllOnce().map { it.toDomain() },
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
        productDao.deleteAll()
        saleDao.deleteAll()
        withdrawalDao.deleteAll()
        followUpDao.deleteAll()
        activityLogDao.deleteAll()

        memberDao.insertAll(snapshot.members.map { MemberEntity.fromDomain(it) })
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
