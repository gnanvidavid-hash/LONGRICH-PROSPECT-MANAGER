package com.example.model

import kotlinx.serialization.Serializable

@Serializable
enum class MemberStatus(val label: String) {
  NOUVEAU("Nouveau"),
  CONTACTE("Contacté"),
  INTERESSE("Intéressé"),
  EN_DISCUSSION("En discussion"),
  CLIENT("Client"),
  PARTENAIRE("Partenaire"),
  NON_INTERESSE("Non intéressé"),
  A_RELANCER("À relancer");

  companion object {
    fun fromRaw(raw: String?): MemberStatus {
      val cleaned = raw?.trim().orEmpty()
      if (cleaned.isEmpty()) return NOUVEAU
      entries.firstOrNull { it.name.equals(cleaned, ignoreCase = true) }?.let { return it }
      val normalized = normalizeStatusToken(cleaned)
      return when (normalized) {
        "nouveau", "prospect" -> NOUVEAU
        "contacte" -> CONTACTE
        "interesse" -> INTERESSE
        "en discussion", "endiscussion", "discussion" -> EN_DISCUSSION
        "client", "inscrit" -> CLIENT
        "partenaire", "actif" -> PARTENAIRE
        "non interesse", "noninteresse", "pas interesse" -> NON_INTERESSE
        "a relancer", "arelancer", "relancer", "inactif" -> A_RELANCER
        else -> NOUVEAU
      }
    }

    private fun normalizeStatusToken(value: String): String =
      value
        .lowercase()
        .replace('é', 'e')
        .replace('è', 'e')
        .replace('ê', 'e')
        .replace('à', 'a')
        .replace('â', 'a')
        .replace('î', 'i')
        .replace('ô', 'o')
        .replace('û', 'u')
        .replace('_', ' ')
        .replace('-', ' ')
        .replace(Regex("\\s+"), " ")
        .trim()
  }
}

@Serializable
enum class InteractionChannel(val label: String) {
  WHATSAPP("WhatsApp"),
  APPEL("Appel"),
  FACEBOOK("Facebook"),
  TIKTOK("TikTok"),
  RENCONTRE("En personne"),
  NOTE("Note / Autre"),
}

@Serializable
enum class InterestType(val label: String) {
  PRODUITS("Produits"),
  OPPORTUNITE("Opportunité commerciale"),
  LES_DEUX("Produits & Opportunité"),
}

@Serializable
enum class SaleStatus(val label: String) {
  EN_ATTENTE("En attente"),
  CONFIRMEE("Confirmée"),
  ANNULEE("Annulée"),
}

@Serializable
enum class DeliveryStatus(val label: String) {
  EN_PREPARATION("En préparation"),
  EN_COURS("En cours de livraison"),
  LIVREE("Livrée"),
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
enum class AiTaskType(val label: String, val shortHint: String) {
  WHATSAPP_MESSAGE("Message WhatsApp", "Rédiger un message professionnel WhatsApp"),
  SOCIAL_POST("Prospection Facebook & TikTok", "Publication ou accroche sociale"),
  COMMERCIAL_PITCH("Présentation commerciale", "Argumentaire structuré validé"),
  OBJECTION_HANDLER("Réponse aux objections", "Répondre avec tact et faits validés"),
  WELCOME_MESSAGE("Message de bienvenue", "Accueil nouveau client ou partenaire"),
  FOLLOW_UP_MESSAGE("Message de relance", "Relance personnalisée selon le profil"),
  CONVERSION_PLAN("Plan de conversion", "Transformer un prospect en client/partenaire"),
  PROSPECTION_STRATEGY("Stratégie de prospection", "Plan d'action adapté à votre réseau"),
  VIDEO_SCRIPT("Script vidéo commercial", "Script court pour TikTok, Reels ou statut"),
  PERFORMANCE_ANALYSIS("Analyse des performances", "Diagnostic de vos chiffres actuels"),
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
data class UserAccount(
  val id: String,
  val firstName: String,
  val lastName: String,
  val country: String,
  val passwordHash: String,
  val passwordSalt: String,
  val pinHash: String,
  val pinSalt: String,
  val createdAt: Long = System.currentTimeMillis(),
  val lastLoginAt: Long = System.currentTimeMillis(),
) {
  val fullName: String
    get() = "$firstName $lastName".trim().ifBlank { "Utilisateur" }
}

data class UserProfileSummary(
  val id: String,
  val firstName: String,
  val lastName: String,
  val country: String,
  val lastLoginAt: Long = 0L,
  val hasPin: Boolean = true,
) {
  val fullName: String
    get() = "$firstName $lastName".trim().ifBlank { "Utilisateur" }
}

@Serializable
enum class UserRole(val label: String) {
  USER("Utilisateur"),
  ADMIN("Administrateur"),
}

data class UserProfile(
  val uid: String,
  val displayName: String,
  val firstName: String,
  val lastName: String,
  val email: String,
  val country: String,
  val businessSystem: String = "",
  val businessSystems: List<String> = emptyList(),
  val role: UserRole = UserRole.USER,
  val active: Boolean = true,
  val isEmailVerified: Boolean = false,
  val createdAtMillis: Long = 0L,
  val updatedAtMillis: Long = 0L,
) {
  val isAdmin: Boolean
    get() = role == UserRole.ADMIN && active
}

fun UserAccount.toProfileSummary(): UserProfileSummary =
  UserProfileSummary(
    id = id,
    firstName = firstName,
    lastName = lastName,
    country = country,
    lastLoginAt = lastLoginAt,
    hasPin = pinHash.isNotBlank() && pinSalt.isNotBlank(),
  )

@Serializable
data class AppSettings(
  val displayName: String = "Conseiller",
  val userCountry: String = "",
  val activeBusinessSystem: String = "",
  val businessSystems: List<String> = emptyList(),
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
  val interestType: InterestType = InterestType.PRODUITS,
  val lastActivityAt: Long = registrationDate,
  val businessSystem: String = "",
)

@Serializable
data class Client(
  val id: Long = 0,
  val memberId: Long? = null,
  val name: String,
  val whatsappPhone: String,
  val country: String,
  val interestType: InterestType = InterestType.PRODUITS,
  val createdAt: Long = System.currentTimeMillis(),
  val totalOrders: Int = 0,
  val totalSpent: Long = 0L,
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
  val deliveryStatus: DeliveryStatus = DeliveryStatus.EN_PREPARATION,
  val deliveredAt: Long? = null,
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
data class MemberInteraction(
  val id: Long = 0,
  val memberId: Long,
  val timestamp: Long = System.currentTimeMillis(),
  val channel: InteractionChannel = InteractionChannel.WHATSAPP,
  val summary: String,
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
  val schemaVersion: Int = 4,
  val exportedAt: Long,
  val settings: AppSettings,
  val countries: List<String>,
  val packs: List<MembershipPack>,
  val categories: List<String>,
  val templates: List<MessageTemplate>,
  val members: List<Member>,
  val clients: List<Client> = emptyList(),
  val interactions: List<MemberInteraction> = emptyList(),
  val products: List<Product>,
  val sales: List<Sale>,
  val withdrawals: List<Withdrawal>,
  val followUps: List<FollowUp>,
  val activityLogs: List<ActivityLog>,
  val users: List<UserAccount> = emptyList(),
  val activeUserId: String? = null,
)
