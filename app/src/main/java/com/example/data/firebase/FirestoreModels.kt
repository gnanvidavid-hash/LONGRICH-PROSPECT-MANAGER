package com.example.data.firebase

import androidx.annotation.Keep
import com.example.model.ActivityLog
import com.example.model.AppSettings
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
import com.example.model.ThemeMode
import com.example.model.UserProfile
import com.example.model.UserRole
import com.example.model.Withdrawal
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

private inline fun <reified T : Enum<T>> safeEnum(raw: String?, default: T): T =
  enumValues<T>().firstOrNull { it.name.equals(raw?.trim(), ignoreCase = true) } ?: default

@Keep
@IgnoreExtraProperties
data class UserProfileDoc(
  @DocumentId val id: String = "",
  val uid: String = "",
  val displayName: String = "",
  val firstName: String = "",
  val lastName: String = "",
  val email: String = "",
  val country: String = "",
  val businessSystem: String = "",
  val businessSystems: List<String> = emptyList(),
  val role: String = "user",
  val active: Boolean = true,
  @ServerTimestamp val createdAt: Timestamp? = null,
  @ServerTimestamp val updatedAt: Timestamp? = null,
) {
  fun toDomain(isEmailVerified: Boolean = false): UserProfile =
    UserProfile(
      uid = uid.ifBlank { id },
      displayName = displayName.ifBlank { "Utilisateur" },
      firstName = firstName,
      lastName = lastName,
      email = email,
      country = country,
      businessSystem = businessSystem,
      businessSystems = businessSystems,
      role = if (role.equals("admin", ignoreCase = true)) UserRole.ADMIN else UserRole.USER,
      active = active,
      isEmailVerified = isEmailVerified,
      createdAtMillis = createdAt?.toDate()?.time ?: 0L,
      updatedAtMillis = updatedAt?.toDate()?.time ?: 0L,
    )

  companion object {
    fun fromDocument(doc: DocumentSnapshot, isEmailVerified: Boolean = false): UserProfile? {
      if (!doc.exists()) return null
      val uid = (doc.getString("uid") ?: doc.id).trim()
      if (uid.isEmpty()) return null
      val displayName = doc.getString("displayName").orEmpty().ifBlank { "Utilisateur" }
      val firstName = doc.getString("firstName").orEmpty()
      val lastName = doc.getString("lastName").orEmpty()
      val email = doc.getString("email").orEmpty()
      val country = doc.getString("country").orEmpty()
      val businessSystem = doc.getString("businessSystem").orEmpty().trim()
      val businessSystemsRaw =
        (doc.get("businessSystems") as? List<*>)
          ?.mapNotNull { (it as? String)?.trim()?.takeIf { s -> s.isNotEmpty() } }
          ?.distinct()
          ?: emptyList()
      val businessSystems =
        if (businessSystem.isNotEmpty() && businessSystemsRaw.none { it.equals(businessSystem, ignoreCase = true) }) {
          listOf(businessSystem) + businessSystemsRaw
        } else {
          businessSystemsRaw
        }
      val roleRaw = doc.getString("role").orEmpty()
      val active = doc.getBoolean("active") ?: true
      val created = doc.getTimestamp("createdAt", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
      val updated = doc.getTimestamp("updatedAt", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
      return UserProfile(
        uid = uid,
        displayName = displayName,
        firstName = firstName,
        lastName = lastName,
        email = email,
        country = country,
        businessSystem = businessSystem,
        businessSystems = businessSystems,
        role = if (roleRaw.equals("admin", ignoreCase = true)) UserRole.ADMIN else UserRole.USER,
        active = active,
        isEmailVerified = isEmailVerified,
        createdAtMillis = created?.toDate()?.time ?: 0L,
        updatedAtMillis = updated?.toDate()?.time ?: 0L,
      )
    }

    fun toCreateMap(
      uid: String,
      displayName: String,
      firstName: String,
      lastName: String,
      email: String,
      country: String,
      businessSystem: String = "",
      businessSystems: List<String> = emptyList(),
      role: String = "user",
    ): Map<String, Any> {
      val cleanSystem = businessSystem.trim().take(80)
      val cleanSystems =
        (listOfNotNull(cleanSystem.takeIf { it.isNotEmpty() }) + businessSystems)
          .map { it.trim().take(80) }
          .filter { it.isNotEmpty() }
          .distinct()
          .take(40)
      val safeRole = if (role.equals("admin", ignoreCase = true)) "admin" else "user"
      val map =
        mutableMapOf<String, Any>(
          "uid" to uid,
          "displayName" to displayName.trim().ifBlank { "Utilisateur" }.take(100),
          "firstName" to firstName.trim().take(60),
          "lastName" to lastName.trim().take(60),
          "email" to email.trim().take(150),
          "country" to country.trim().take(80),
          "role" to safeRole,
          "active" to true,
          "createdAt" to FieldValue.serverTimestamp(),
          "updatedAt" to FieldValue.serverTimestamp(),
        )
      if (cleanSystem.isNotEmpty()) {
        map["businessSystem"] = cleanSystem
      }
      if (cleanSystems.isNotEmpty()) {
        map["businessSystems"] = cleanSystems
      }
      return map
    }
  }
}

object FirestoreMappers {
  fun workspaceConfigToMap(
    userId: String,
    settings: AppSettings,
    countries: List<String>,
    categories: List<String>,
    isCreate: Boolean,
  ): Map<String, Any> {
    val safeCountries = countries.map { it.trim().take(80) }.filter { it.isNotEmpty() }.take(100)
    val safeCategories = categories.map { it.trim().take(80) }.filter { it.isNotEmpty() }.take(60)
    val safeSystems =
      settings.businessSystems.map { it.trim().take(80) }.filter { it.isNotEmpty() }.distinct().take(40)
    val base =
      mutableMapOf<String, Any>(
        "userId" to userId,
        "displayName" to settings.displayName.trim().ifBlank { "Conseiller" }.take(100),
        "userCountry" to settings.userCountry.trim().take(80),
        "activeBusinessSystem" to settings.activeBusinessSystem.trim().take(80),
        "businessSystems" to safeSystems,
        "currencySymbol" to settings.currencySymbol.trim().ifBlank { "F" }.take(10),
        "commissionRate" to settings.commissionRate.coerceIn(0.0, 100.0),
        "cashbackRate" to settings.cashbackRate.coerceIn(0.0, 100.0),
        "priceCoefficient" to settings.priceCoefficient.coerceIn(0.1, 20.0),
        "withdrawalThreshold" to settings.withdrawalThreshold.coerceAtLeast(0L),
        "monthlySalesGoal" to settings.monthlySalesGoal.coerceAtLeast(0L),
        "monthlyRecruitsGoal" to settings.monthlyRecruitsGoal.coerceAtLeast(0),
        "themeMode" to settings.themeMode.name,
        "countries" to safeCountries,
        "categories" to safeCategories,
        "updatedAt" to FieldValue.serverTimestamp(),
      )
    if (isCreate) {
      base["createdAt"] = FieldValue.serverTimestamp()
    }
    return base
  }

  fun docToWorkspaceConfig(doc: DocumentSnapshot): Triple<AppSettings, List<String>, List<String>>? {
    if (!doc.exists()) return null
    val data = doc.data ?: return null
    val activeSystem = (data["activeBusinessSystem"] as? String).orEmpty().trim()
    val remoteSystems =
      (data["businessSystems"] as? List<*>)
        ?.mapNotNull { (it as? String)?.trim()?.takeIf { s -> s.isNotEmpty() } }
        ?.distinct()
        ?: emptyList()
    val mergedSystems =
      if (activeSystem.isNotEmpty() && remoteSystems.none { it.equals(activeSystem, ignoreCase = true) }) {
        listOf(activeSystem) + remoteSystems
      } else {
        remoteSystems
      }
    val settings =
      AppSettings(
        displayName = (data["displayName"] as? String)?.ifBlank { "Conseiller" } ?: "Conseiller",
        userCountry = (data["userCountry"] as? String).orEmpty(),
        activeBusinessSystem = activeSystem,
        businessSystems = mergedSystems,
        currencySymbol = (data["currencySymbol"] as? String)?.ifBlank { "F" } ?: "F",
        commissionRate = (data["commissionRate"] as? Number)?.toDouble() ?: 5.0,
        cashbackRate = (data["cashbackRate"] as? Number)?.toDouble() ?: 2.0,
        priceCoefficient = (data["priceCoefficient"] as? Number)?.toDouble() ?: 1.2,
        withdrawalThreshold = (data["withdrawalThreshold"] as? Number)?.toLong() ?: 10_000L,
        monthlySalesGoal = (data["monthlySalesGoal"] as? Number)?.toLong() ?: 300_000L,
        monthlyRecruitsGoal = (data["monthlyRecruitsGoal"] as? Number)?.toInt() ?: 5,
        themeMode = safeEnum(data["themeMode"] as? String, ThemeMode.SYSTEM),
      )
    val countries = (data["countries"] as? List<*>)?.mapNotNull { it as? String } ?: emptyList()
    val categories = (data["categories"] as? List<*>)?.mapNotNull { it as? String } ?: emptyList()
    return Triple(settings, countries, categories)
  }

  fun packToMap(userId: String, pack: MembershipPack, isCreate: Boolean): Map<String, Any> {
    val map =
      mutableMapOf<String, Any>(
        "userId" to userId,
        "name" to pack.name.trim().ifBlank { "Pack" }.take(80),
        "amount" to pack.amount.coerceAtLeast(0L),
        "updatedAt" to FieldValue.serverTimestamp(),
      )
    if (isCreate) map["createdAt"] = FieldValue.serverTimestamp()
    return map
  }

  fun docToPack(doc: DocumentSnapshot): MembershipPack? {
    val data = doc.data ?: return null
    val name = (data["name"] as? String)?.takeIf { it.isNotBlank() } ?: return null
    val amount = (data["amount"] as? Number)?.toLong() ?: 0L
    return MembershipPack(id = doc.id, name = name, amount = amount)
  }

  fun templateToMap(userId: String, tpl: MessageTemplate, isCreate: Boolean): Map<String, Any> {
    val map =
      mutableMapOf<String, Any>(
        "userId" to userId,
        "title" to tpl.title.trim().ifBlank { "Modèle" }.take(100),
        "reason" to tpl.reason.name,
        "body" to tpl.body.trim().ifBlank { "Bonjour {nom}" }.take(1000),
        "updatedAt" to FieldValue.serverTimestamp(),
      )
    if (isCreate) map["createdAt"] = FieldValue.serverTimestamp()
    return map
  }

  fun docToTemplate(doc: DocumentSnapshot): MessageTemplate? {
    val data = doc.data ?: return null
    val title = (data["title"] as? String)?.takeIf { it.isNotBlank() } ?: return null
    val reason = safeEnum(data["reason"] as? String, ReminderReason.SUIVI)
    val body = (data["body"] as? String)?.takeIf { it.isNotBlank() } ?: return null
    return MessageTemplate(id = doc.id, title = title, reason = reason, body = body)
  }

  fun memberToMap(userId: String, member: Member, isCreate: Boolean): Map<String, Any> {
    val raw =
      mutableMapOf<String, Any?>(
        "userId" to userId,
        "localId" to member.id,
        "name" to member.name.trim().ifBlank { "Contact" }.take(120),
        "whatsappPhone" to member.whatsappPhone.trim().take(40),
        "country" to member.country.trim().take(80),
        "status" to member.status.name,
        "packLevel" to member.packLevel.trim().take(80),
        "registrationDate" to member.registrationDate.coerceAtLeast(0L),
        "sponsorId" to member.sponsorId?.takeIf { it >= 0L },
        "notes" to member.notes.trim().take(2000),
        "interestType" to member.interestType.name,
        "lastActivityAt" to member.lastActivityAt.coerceAtLeast(0L),
        "businessSystem" to member.businessSystem.trim().take(80),
        "updatedAt" to FieldValue.serverTimestamp(),
      )
    if (isCreate) raw["createdAt"] = FieldValue.serverTimestamp()
    return raw.filterValues { it != null }.mapValues { it.value!! }
  }

  fun docToMember(doc: DocumentSnapshot): Member? {
    val data = doc.data ?: return null
    val localId = (data["localId"] as? Number)?.toLong() ?: doc.id.removePrefix("m_").toLongOrNull() ?: return null
    val name = (data["name"] as? String)?.takeIf { it.isNotBlank() } ?: return null
    val regDate = (data["registrationDate"] as? Number)?.toLong() ?: 0L
    return Member(
      id = localId,
      name = name,
      whatsappPhone = (data["whatsappPhone"] as? String).orEmpty(),
      country = (data["country"] as? String).orEmpty(),
      status = safeEnum(data["status"] as? String, MemberStatus.NOUVEAU),
      packLevel = (data["packLevel"] as? String).orEmpty(),
      registrationDate = regDate,
      sponsorId = (data["sponsorId"] as? Number)?.toLong(),
      notes = (data["notes"] as? String).orEmpty(),
      interestType = safeEnum(data["interestType"] as? String, InterestType.PRODUITS),
      lastActivityAt = (data["lastActivityAt"] as? Number)?.toLong() ?: regDate,
      businessSystem = (data["businessSystem"] as? String).orEmpty().trim(),
    )
  }

  fun clientToMap(userId: String, client: Client, isCreate: Boolean): Map<String, Any> {
    val raw =
      mutableMapOf<String, Any?>(
        "userId" to userId,
        "localId" to client.id,
        "memberId" to client.memberId?.takeIf { it >= 0L },
        "name" to client.name.trim().ifBlank { "Client" }.take(120),
        "whatsappPhone" to client.whatsappPhone.trim().take(40),
        "country" to client.country.trim().take(80),
        "interestType" to client.interestType.name,
        "clientCreatedAt" to client.createdAt.coerceAtLeast(0L),
        "totalOrders" to client.totalOrders.coerceAtLeast(0),
        "totalSpent" to client.totalSpent.coerceAtLeast(0L),
        "notes" to client.notes.trim().take(2000),
        "updatedAt" to FieldValue.serverTimestamp(),
      )
    if (isCreate) raw["createdAt"] = FieldValue.serverTimestamp()
    return raw.filterValues { it != null }.mapValues { it.value!! }
  }

  fun docToClient(doc: DocumentSnapshot): Client? {
    val data = doc.data ?: return null
    val localId = (data["localId"] as? Number)?.toLong() ?: doc.id.removePrefix("c_").toLongOrNull() ?: return null
    val name = (data["name"] as? String)?.takeIf { it.isNotBlank() } ?: return null
    return Client(
      id = localId,
      memberId = (data["memberId"] as? Number)?.toLong(),
      name = name,
      whatsappPhone = (data["whatsappPhone"] as? String).orEmpty(),
      country = (data["country"] as? String).orEmpty(),
      interestType = safeEnum(data["interestType"] as? String, InterestType.PRODUITS),
      createdAt = (data["clientCreatedAt"] as? Number)?.toLong() ?: 0L,
      totalOrders = (data["totalOrders"] as? Number)?.toInt() ?: 0,
      totalSpent = (data["totalSpent"] as? Number)?.toLong() ?: 0L,
      notes = (data["notes"] as? String).orEmpty(),
    )
  }

  fun interactionToMap(userId: String, item: MemberInteraction, isCreate: Boolean): Map<String, Any> {
    val map =
      mutableMapOf<String, Any>(
        "userId" to userId,
        "localId" to item.id,
        "memberId" to item.memberId.coerceAtLeast(1L),
        "timestamp" to item.timestamp.coerceAtLeast(0L),
        "channel" to item.channel.name,
        "summary" to item.summary.trim().ifBlank { "Échange" }.take(1000),
        "updatedAt" to FieldValue.serverTimestamp(),
      )
    if (isCreate) map["createdAt"] = FieldValue.serverTimestamp()
    return map
  }

  fun docToInteraction(doc: DocumentSnapshot): MemberInteraction? {
    val data = doc.data ?: return null
    val localId = (data["localId"] as? Number)?.toLong() ?: doc.id.removePrefix("i_").toLongOrNull() ?: return null
    val memberId = (data["memberId"] as? Number)?.toLong() ?: return null
    val summary = (data["summary"] as? String)?.takeIf { it.isNotBlank() } ?: return null
    return MemberInteraction(
      id = localId,
      memberId = memberId,
      timestamp = (data["timestamp"] as? Number)?.toLong() ?: 0L,
      channel = safeEnum(data["channel"] as? String, InteractionChannel.NOTE),
      summary = summary,
    )
  }

  fun productToMap(userId: String, product: Product, isCreate: Boolean): Map<String, Any> {
    val raw =
      mutableMapOf<String, Any?>(
        "userId" to userId,
        "localId" to product.id,
        "name" to product.name.trim().ifBlank { "Produit" }.take(120),
        "category" to product.category.trim().take(80),
        "partnerPrice" to product.partnerPrice.coerceAtLeast(0L),
        "sellingPrice" to product.sellingPrice.coerceAtLeast(0L),
        "photoUri" to product.photoUri?.takeIf { it.isNotBlank() }?.take(500),
        "updatedAt" to FieldValue.serverTimestamp(),
      )
    if (isCreate) raw["createdAt"] = FieldValue.serverTimestamp()
    return raw.filterValues { it != null }.mapValues { it.value!! }
  }

  fun docToProduct(doc: DocumentSnapshot): Product? {
    val data = doc.data ?: return null
    val localId = (data["localId"] as? Number)?.toLong() ?: doc.id.removePrefix("pr_").toLongOrNull() ?: return null
    val name = (data["name"] as? String)?.takeIf { it.isNotBlank() } ?: return null
    return Product(
      id = localId,
      name = name,
      category = (data["category"] as? String).orEmpty(),
      partnerPrice = (data["partnerPrice"] as? Number)?.toLong() ?: 0L,
      sellingPrice = (data["sellingPrice"] as? Number)?.toLong() ?: 0L,
      photoUri = data["photoUri"] as? String,
    )
  }

  fun saleToMap(userId: String, sale: Sale, isCreate: Boolean): Map<String, Any> {
    val raw =
      mutableMapOf<String, Any?>(
        "userId" to userId,
        "localId" to sale.id,
        "memberId" to sale.memberId?.takeIf { it >= 0L },
        "clientName" to sale.clientName.trim().ifBlank { "Client" }.take(120),
        "productId" to sale.productId?.takeIf { it >= 0L },
        "productName" to sale.productName.trim().ifBlank { "Produit" }.take(120),
        "quantity" to sale.quantity.coerceAtLeast(1),
        "partnerUnitPrice" to sale.partnerUnitPrice.coerceAtLeast(0L),
        "sellingUnitPrice" to sale.sellingUnitPrice.coerceAtLeast(0L),
        "saleDate" to sale.saleDate.coerceAtLeast(0L),
        "status" to sale.status.name,
        "creditedCommission" to sale.creditedCommission.coerceAtLeast(0L),
        "creditedCashback" to sale.creditedCashback.coerceAtLeast(0L),
        "deliveryStatus" to sale.deliveryStatus.name,
        "deliveredAt" to sale.deliveredAt?.takeIf { it >= 0L },
        "updatedAt" to FieldValue.serverTimestamp(),
      )
    if (isCreate) raw["createdAt"] = FieldValue.serverTimestamp()
    return raw.filterValues { it != null }.mapValues { it.value!! }
  }

  fun docToSale(doc: DocumentSnapshot): Sale? {
    val data = doc.data ?: return null
    val localId = (data["localId"] as? Number)?.toLong() ?: doc.id.removePrefix("s_").toLongOrNull() ?: return null
    val clientName = (data["clientName"] as? String)?.takeIf { it.isNotBlank() } ?: return null
    val productName = (data["productName"] as? String)?.takeIf { it.isNotBlank() } ?: return null
    return Sale(
      id = localId,
      memberId = (data["memberId"] as? Number)?.toLong(),
      clientName = clientName,
      productId = (data["productId"] as? Number)?.toLong(),
      productName = productName,
      quantity = (data["quantity"] as? Number)?.toInt() ?: 1,
      partnerUnitPrice = (data["partnerUnitPrice"] as? Number)?.toLong() ?: 0L,
      sellingUnitPrice = (data["sellingUnitPrice"] as? Number)?.toLong() ?: 0L,
      saleDate = (data["saleDate"] as? Number)?.toLong() ?: 0L,
      status = safeEnum(data["status"] as? String, SaleStatus.EN_ATTENTE),
      creditedCommission = (data["creditedCommission"] as? Number)?.toLong() ?: 0L,
      creditedCashback = (data["creditedCashback"] as? Number)?.toLong() ?: 0L,
      deliveryStatus = safeEnum(data["deliveryStatus"] as? String, DeliveryStatus.EN_PREPARATION),
      deliveredAt = (data["deliveredAt"] as? Number)?.toLong(),
    )
  }

  fun withdrawalToMap(userId: String, withdrawal: Withdrawal): Map<String, Any> =
    mapOf(
      "userId" to userId,
      "localId" to withdrawal.id,
      "amount" to withdrawal.amount.coerceAtLeast(1L),
      "requestDate" to withdrawal.requestDate.coerceAtLeast(0L),
      "note" to withdrawal.note.trim().take(500),
      "createdAt" to FieldValue.serverTimestamp(),
      "updatedAt" to FieldValue.serverTimestamp(),
    )

  fun docToWithdrawal(doc: DocumentSnapshot): Withdrawal? {
    val data = doc.data ?: return null
    val localId = (data["localId"] as? Number)?.toLong() ?: doc.id.removePrefix("w_").toLongOrNull() ?: return null
    return Withdrawal(
      id = localId,
      amount = (data["amount"] as? Number)?.toLong() ?: return null,
      requestDate = (data["requestDate"] as? Number)?.toLong() ?: 0L,
      note = (data["note"] as? String).orEmpty(),
    )
  }

  fun followUpToMap(userId: String, followUp: FollowUp, isCreate: Boolean): Map<String, Any> {
    val raw =
      mutableMapOf<String, Any?>(
        "userId" to userId,
        "localId" to followUp.id,
        "memberId" to followUp.memberId?.takeIf { it >= 0L },
        "clientName" to followUp.clientName.trim().ifBlank { "Client" }.take(120),
        "whatsappPhone" to followUp.whatsappPhone.trim().take(40),
        "dueDate" to followUp.dueDate.coerceAtLeast(0L),
        "reason" to followUp.reason.name,
        "productName" to followUp.productName.trim().take(120),
        "amount" to followUp.amount?.takeIf { it >= 0L },
        "message" to followUp.message.trim().take(2000),
        "done" to followUp.isDone,
        "completedAt" to followUp.completedAt?.takeIf { it >= 0L },
        "updatedAt" to FieldValue.serverTimestamp(),
      )
    if (isCreate) raw["createdAt"] = FieldValue.serverTimestamp()
    return raw.filterValues { it != null }.mapValues { it.value!! }
  }

  fun docToFollowUp(doc: DocumentSnapshot): FollowUp? {
    val data = doc.data ?: return null
    val localId = (data["localId"] as? Number)?.toLong() ?: doc.id.removePrefix("f_").toLongOrNull() ?: return null
    val clientName = (data["clientName"] as? String)?.takeIf { it.isNotBlank() } ?: return null
    return FollowUp(
      id = localId,
      memberId = (data["memberId"] as? Number)?.toLong(),
      clientName = clientName,
      whatsappPhone = (data["whatsappPhone"] as? String).orEmpty(),
      dueDate = (data["dueDate"] as? Number)?.toLong() ?: 0L,
      reason = safeEnum(data["reason"] as? String, ReminderReason.SUIVI),
      productName = (data["productName"] as? String).orEmpty(),
      amount = (data["amount"] as? Number)?.toLong(),
      message = (data["message"] as? String).orEmpty(),
      isDone = (data["done"] as? Boolean) ?: false,
      completedAt = (data["completedAt"] as? Number)?.toLong(),
    )
  }

  fun activityLogToMap(userId: String, log: ActivityLog): Map<String, Any> =
    mapOf(
      "userId" to userId,
      "localId" to log.id,
      "timestamp" to log.timestamp.coerceAtLeast(0L),
      "title" to log.title.trim().ifBlank { "Action" }.take(120),
      "details" to log.details.trim().take(1000),
      "createdAt" to FieldValue.serverTimestamp(),
      "updatedAt" to FieldValue.serverTimestamp(),
    )

  fun docToActivityLog(doc: DocumentSnapshot): ActivityLog? {
    val data = doc.data ?: return null
    val localId = (data["localId"] as? Number)?.toLong() ?: doc.id.removePrefix("a_").toLongOrNull() ?: return null
    val title = (data["title"] as? String)?.takeIf { it.isNotBlank() } ?: return null
    return ActivityLog(
      id = localId,
      timestamp = (data["timestamp"] as? Number)?.toLong() ?: 0L,
      title = title,
      details = (data["details"] as? String).orEmpty(),
    )
  }
}
