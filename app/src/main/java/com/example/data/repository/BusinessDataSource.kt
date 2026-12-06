package com.example.data.repository

import com.example.model.ActivityLog
import com.example.model.AppSettings
import com.example.model.Client
import com.example.model.FollowUp
import com.example.model.Member
import com.example.model.MemberInteraction
import com.example.model.MembershipPack
import com.example.model.MessageTemplate
import com.example.model.Product
import com.example.model.Sale
import com.example.model.UserProfileSummary
import com.example.model.Withdrawal
import com.example.util.CsvImportResult
import kotlinx.coroutines.flow.Flow

sealed interface AuthLoginResult {
  data class UserSignedIn(val user: UserProfileSummary) : AuthLoginResult
  data object AdminSignedIn : AuthLoginResult
  data object InvalidCredentials : AuthLoginResult
}

sealed interface PinLoginResult {
  data class Unlocked(val user: UserProfileSummary) : PinLoginResult
  data class Ambiguous(val candidates: List<UserProfileSummary>) : PinLoginResult
  data object InvalidPin : PinLoginResult
}

/**
 * Storage abstraction layer allowing the local Room/DataStore implementation
 * to be swapped or synced with a remote backend later.
 */
interface BusinessDataSource {
  val hasPassword: Flow<Boolean>
  val hasPin: Flow<Boolean>
  val savedUsers: Flow<List<UserProfileSummary>>
  val activeUser: Flow<UserProfileSummary?>
  val isSessionConnected: Flow<Boolean>

  val settings: Flow<AppSettings>
  val countries: Flow<List<String>>
  val packs: Flow<List<MembershipPack>>
  val categories: Flow<List<String>>
  val templates: Flow<List<MessageTemplate>>
  val members: Flow<List<Member>>
  val clients: Flow<List<Client>>
  val interactions: Flow<List<MemberInteraction>>
  val products: Flow<List<Product>>
  val sales: Flow<List<Sale>>
  val withdrawals: Flow<List<Withdrawal>>
  val followUps: Flow<List<FollowUp>>
  val activityLogs: Flow<List<ActivityLog>>

  suspend fun createAccount(
    country: String,
    lastName: String,
    firstName: String,
    password: String,
    pin: String,
  ): UserProfileSummary

  suspend fun setPin(pin: String)
  suspend fun loginWithPassword(password: String, preferredUserId: String? = null): AuthLoginResult
  suspend fun loginOrUnlockWithPin(
    pin: String,
    preferredUserId: String? = null,
    restrictToActiveSession: Boolean = false,
  ): PinLoginResult
  suspend fun disconnectSession()

  suspend fun verifyOwnerPassword(password: String): Boolean
  suspend fun verifyPin(pin: String): Boolean
  fun verifyAdminAccessCode(code: String): Boolean
  suspend fun changeOwnerPassword(currentPassword: String, newPassword: String): Boolean
  suspend fun resetForgottenPassword(
    lastName: String,
    firstName: String,
    country: String,
    pin: String,
    newPassword: String,
  ): Result<Unit>
  suspend fun changePin(currentPassword: String, newPin: String): Boolean

  suspend fun updateSettings(settings: AppSettings, logMessage: String? = null)
  suspend fun updateCountries(countries: List<String>)
  suspend fun updatePacks(packs: List<MembershipPack>)
  suspend fun updateCategories(categories: List<String>)
  suspend fun updateTemplates(templates: List<MessageTemplate>)

  suspend fun upsertMember(member: Member): Long
  suspend fun deleteMember(memberId: Long)
  suspend fun mergeDuplicateMembers(keepId: Long, duplicateId: Long): Result<Unit>

  suspend fun addInteraction(interaction: MemberInteraction): Long
  suspend fun deleteInteraction(interactionId: Long)

  suspend fun upsertClient(client: Client): Long
  suspend fun deleteClient(clientId: Long)

  suspend fun upsertProduct(product: Product): Long
  suspend fun deleteProduct(productId: Long)

  suspend fun saveSale(sale: Sale): Long
  suspend fun confirmSale(saleId: Long): Result<Sale>
  suspend fun markSaleDelivered(saleId: Long): Result<Sale>
  suspend fun cancelSale(saleId: Long): Result<Sale>
  suspend fun deleteSale(saleId: Long)

  suspend fun requestWithdrawal(amount: Long, note: String): Result<Withdrawal>

  suspend fun upsertFollowUp(followUp: FollowUp): Long
  suspend fun markFollowUpDone(followUpId: Long)
  suspend fun deleteFollowUp(followUpId: Long)

  suspend fun exportBackupJson(): String
  suspend fun importBackupJson(rawJson: String): Result<Unit>
  suspend fun exportMembersCsv(): String
  suspend fun importMembersCsv(rawCsv: String, skipDuplicates: Boolean = true): Result<CsvImportResult>
  suspend fun exportSalesCsv(): String
  suspend fun exportCommissionsCsv(): String
  suspend fun resetAllData()
}
