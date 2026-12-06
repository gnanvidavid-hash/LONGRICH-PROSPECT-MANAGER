package com.example.model

import kotlinx.serialization.Serializable

@Serializable
enum class MemberStatus(val label: String) {
  PROSPECT("Prospect"),
  CONTACTE("Contacté"),
  INSCRIT("Inscrit"),
  ACTIF("Actif"),
  INACTIF("Inactif"),
}

@Serializable
enum class SaleStatus(val label: String) {
  EN_ATTENTE("En attente"),
  CONFIRMEE("Confirmée"),
  ANNULEE("Annulée"),
}

@Serializable
enum class ReminderReason(val label: String) {
  RELANCE_PAIEMENT("Relance paiement"),
  NOUVELLE_COMMANDE("Nouvelle commande"),
  SUIVI("Suivi"),
  ANNIVERSAIRE("Anniversaire"),
}

@Serializable
enum class ThemeMode(val label: String) {
  SYSTEM("Système"),
  LIGHT("Clair"),
  DARK("Sombre"),
}

@Serializable
enum class MemberSortOrder(val label: String) {
  DATE_DESC("Plus récents"),
  DATE_ASC("Plus anciens"),
  NAME_ASC("Nom A-Z"),
}

@Serializable
data class MembershipPack(
  val id: String,
  val name: String,
  val amount: Long,
)

@Serializable
data class MessageTemplate(
  val id: String,
  val title: String,
  val reason: ReminderReason,
  val body: String,
)

@Serializable
data class AppSettings(
  val displayName: String = "Partenaire Longrich",
  val currencySymbol: String = "F",
  val commissionRate: Double = 5.0,
  val cashbackRate: Double = 2.0,
  val priceCoefficient: Double = 1.2,
  val withdrawalThreshold: Long = 10_000L,
  val monthlySalesGoal: Long = 300_000L,
  val monthlyRecruitsGoal: Int = 5,
  val themeMode: ThemeMode = ThemeMode.SYSTEM,
)

@Serializable
data class Member(
  val id: Long = 0,
  val name: String,
  val whatsappPhone: String,
  val country: String,
  val status: MemberStatus,
  val packLevel: String,
  val registrationDate: Long,
  val sponsorId: Long? = null,
  val notes: String = "",
)

@Serializable
data class Product(
  val id: Long = 0,
  val name: String,
  val category: String,
  val partnerPrice: Long,
  val sellingPrice: Long,
  val photoUri: String? = null,
)

@Serializable
data class Sale(
  val id: Long = 0,
  val memberId: Long? = null,
  val clientName: String,
  val productId: Long? = null,
  val productName: String,
  val quantity: Int,
  val partnerUnitPrice: Long,
  val sellingUnitPrice: Long,
  val saleDate: Long,
  val status: SaleStatus,
  val creditedCommission: Long = 0L,
  val creditedCashback: Long = 0L,
)

@Serializable
data class Withdrawal(
  val id: Long = 0,
  val amount: Long,
  val requestDate: Long,
  val note: String = "",
)

@Serializable
data class FollowUp(
  val id: Long = 0,
  val memberId: Long? = null,
  val clientName: String,
  val whatsappPhone: String,
  val dueDate: Long,
  val reason: ReminderReason,
  val productName: String = "",
  val amount: Long? = null,
  val message: String,
  val isDone: Boolean = false,
  val completedAt: Long? = null,
)

@Serializable
data class ActivityLog(
  val id: Long = 0,
  val timestamp: Long,
  val title: String,
  val details: String,
)

@Serializable
data class BackupSnapshot(
  val schemaVersion: Int = 1,
  val exportedAt: Long,
  val settings: AppSettings,
  val countries: List<String>,
  val packs: List<MembershipPack>,
  val categories: List<String>,
  val templates: List<MessageTemplate>,
  val members: List<Member>,
  val products: List<Product>,
  val sales: List<Sale>,
  val withdrawals: List<Withdrawal>,
  val followUps: List<FollowUp>,
  val activityLogs: List<ActivityLog>,
)
