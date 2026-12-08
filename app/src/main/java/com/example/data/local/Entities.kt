package com.example.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey
import com.example.model.ActivityLog
import com.example.model.Client
import com.example.model.DeliveryStatus
import com.example.model.FollowUp
import com.example.model.InteractionChannel
import com.example.model.InterestType
import com.example.model.Member
import com.example.model.MemberInteraction
import com.example.model.MemberStatus
import com.example.model.Product
import com.example.model.ReminderReason
import com.example.model.Sale
import com.example.model.SaleStatus
import com.example.model.Withdrawal

@Entity(tableName = "members")
data class MemberEntity(
  @PrimaryKey(autoGenerate = true) val id: Long = 0,
  val name: String,
  val whatsappPhone: String,
  val country: String,
  val status: String,
  val packLevel: String,
  val registrationDate: Long,
  val sponsorId: Long? = null,
  val notes: String = "",
  val interestType: String = InterestType.PRODUITS.name,
  val lastActivityAt: Long = registrationDate,
  val businessSystem: String = "",
) {
  fun toDomain(): Member =
    Member(
      id = id,
      name = name,
      whatsappPhone = whatsappPhone,
      country = country,
      status = MemberStatus.fromRaw(status),
      packLevel = packLevel,
      registrationDate = registrationDate,
      sponsorId = sponsorId,
      notes = notes,
      interestType =
        runCatching { InterestType.valueOf(interestType) }.getOrDefault(InterestType.PRODUITS),
      lastActivityAt = lastActivityAt,
      businessSystem = businessSystem,
    )

  companion object {
    fun fromDomain(m: Member): MemberEntity =
      MemberEntity(
        id = m.id,
        name = m.name,
        whatsappPhone = m.whatsappPhone,
        country = m.country,
        status = m.status.name,
        packLevel = m.packLevel,
        registrationDate = m.registrationDate,
        sponsorId = m.sponsorId,
        notes = m.notes,
        interestType = m.interestType.name,
        lastActivityAt = m.lastActivityAt,
        businessSystem = m.businessSystem,
      )
  }
}

@Entity(tableName = "clients")
data class ClientEntity(
  @PrimaryKey(autoGenerate = true) val id: Long = 0,
  val memberId: Long? = null,
  val name: String,
  val whatsappPhone: String,
  val country: String,
  val interestType: String = InterestType.PRODUITS.name,
  val createdAt: Long = System.currentTimeMillis(),
  val totalOrders: Int = 0,
  val totalSpent: Long = 0L,
  val notes: String = "",
) {
  fun toDomain(): Client =
    Client(
      id = id,
      memberId = memberId,
      name = name,
      whatsappPhone = whatsappPhone,
      country = country,
      interestType =
        runCatching { InterestType.valueOf(interestType) }.getOrDefault(InterestType.PRODUITS),
      createdAt = createdAt,
      totalOrders = totalOrders,
      totalSpent = totalSpent,
      notes = notes,
    )

  companion object {
    fun fromDomain(c: Client): ClientEntity =
      ClientEntity(
        id = c.id,
        memberId = c.memberId,
        name = c.name,
        whatsappPhone = c.whatsappPhone,
        country = c.country,
        interestType = c.interestType.name,
        createdAt = c.createdAt,
        totalOrders = c.totalOrders,
        totalSpent = c.totalSpent,
        notes = c.notes,
      )
  }
}

@Entity(tableName = "products")
data class ProductEntity(
  @PrimaryKey(autoGenerate = true) val id: Long = 0,
  val name: String,
  val category: String,
  val partnerPrice: Long,
  val sellingPrice: Long,
  val photoUri: String? = null,
) {
  fun toDomain(): Product =
    Product(
      id = id,
      name = name,
      category = category,
      partnerPrice = partnerPrice,
      sellingPrice = sellingPrice,
      photoUri = photoUri,
    )

  companion object {
    fun fromDomain(p: Product): ProductEntity =
      ProductEntity(
        id = p.id,
        name = p.name,
        category = p.category,
        partnerPrice = p.partnerPrice,
        sellingPrice = p.sellingPrice,
        photoUri = p.photoUri,
      )
  }
}

@Entity(tableName = "sales")
data class SaleEntity(
  @PrimaryKey(autoGenerate = true) val id: Long = 0,
  val memberId: Long? = null,
  val clientName: String,
  val productId: Long? = null,
  val productName: String,
  val quantity: Int,
  val partnerUnitPrice: Long,
  val sellingUnitPrice: Long,
  val saleDate: Long,
  val status: String,
  val creditedCommission: Long = 0L,
  val creditedCashback: Long = 0L,
  val deliveryStatus: String = DeliveryStatus.EN_PREPARATION.name,
  val deliveredAt: Long? = null,
) {
  fun toDomain(): Sale =
    Sale(
      id = id,
      memberId = memberId,
      clientName = clientName,
      productId = productId,
      productName = productName,
      quantity = quantity,
      partnerUnitPrice = partnerUnitPrice,
      sellingUnitPrice = sellingUnitPrice,
      saleDate = saleDate,
      status = runCatching { SaleStatus.valueOf(status) }.getOrDefault(SaleStatus.EN_ATTENTE),
      creditedCommission = creditedCommission,
      creditedCashback = creditedCashback,
      deliveryStatus =
        runCatching { DeliveryStatus.valueOf(deliveryStatus) }
          .getOrDefault(DeliveryStatus.EN_PREPARATION),
      deliveredAt = deliveredAt,
    )

  companion object {
    fun fromDomain(s: Sale): SaleEntity =
      SaleEntity(
        id = s.id,
        memberId = s.memberId,
        clientName = s.clientName,
        productId = s.productId,
        productName = s.productName,
        quantity = s.quantity,
        partnerUnitPrice = s.partnerUnitPrice,
        sellingUnitPrice = s.sellingUnitPrice,
        saleDate = s.saleDate,
        status = s.status.name,
        creditedCommission = s.creditedCommission,
        creditedCashback = s.creditedCashback,
        deliveryStatus = s.deliveryStatus.name,
        deliveredAt = s.deliveredAt,
      )
  }
}

@Entity(tableName = "withdrawals")
data class WithdrawalEntity(
  @PrimaryKey(autoGenerate = true) val id: Long = 0,
  val amount: Long,
  val requestDate: Long,
  val note: String = "",
) {
  fun toDomain(): Withdrawal =
    Withdrawal(id = id, amount = amount, requestDate = requestDate, note = note)

  companion object {
    fun fromDomain(w: Withdrawal): WithdrawalEntity =
      WithdrawalEntity(
        id = w.id,
        amount = w.amount,
        requestDate = w.requestDate,
        note = w.note,
      )
  }
}

@Entity(tableName = "follow_ups")
data class FollowUpEntity(
  @PrimaryKey(autoGenerate = true) val id: Long = 0,
  val memberId: Long? = null,
  val clientName: String,
  val whatsappPhone: String,
  val dueDate: Long,
  val reason: String,
  val productName: String = "",
  val amount: Long? = null,
  val message: String,
  val isDone: Boolean = false,
  val completedAt: Long? = null,
) {
  fun toDomain(): FollowUp =
    FollowUp(
      id = id,
      memberId = memberId,
      clientName = clientName,
      whatsappPhone = whatsappPhone,
      dueDate = dueDate,
      reason =
        runCatching { ReminderReason.valueOf(reason) }.getOrDefault(ReminderReason.SUIVI),
      productName = productName,
      amount = amount,
      message = message,
      isDone = isDone,
      completedAt = completedAt,
    )

  companion object {
    fun fromDomain(f: FollowUp): FollowUpEntity =
      FollowUpEntity(
        id = f.id,
        memberId = f.memberId,
        clientName = f.clientName,
        whatsappPhone = f.whatsappPhone,
        dueDate = f.dueDate,
        reason = f.reason.name,
        productName = f.productName,
        amount = f.amount,
        message = f.message,
        isDone = f.isDone,
        completedAt = f.completedAt,
      )
  }
}

@Entity(tableName = "member_interactions")
data class MemberInteractionEntity(
  @PrimaryKey(autoGenerate = true) val id: Long = 0,
  val memberId: Long,
  val timestamp: Long,
  val channel: String,
  val summary: String,
) {
  fun toDomain(): MemberInteraction =
    MemberInteraction(
      id = id,
      memberId = memberId,
      timestamp = timestamp,
      channel =
        runCatching { InteractionChannel.valueOf(channel) }.getOrDefault(InteractionChannel.NOTE),
      summary = summary,
    )

  companion object {
    fun fromDomain(item: MemberInteraction): MemberInteractionEntity =
      MemberInteractionEntity(
        id = item.id,
        memberId = item.memberId,
        timestamp = item.timestamp,
        channel = item.channel.name,
        summary = item.summary,
      )
  }
}

@Entity(tableName = "activity_logs")
data class ActivityLogEntity(
  @PrimaryKey(autoGenerate = true) val id: Long = 0,
  val timestamp: Long,
  val title: String,
  val details: String,
) {
  fun toDomain(): ActivityLog =
    ActivityLog(id = id, timestamp = timestamp, title = title, details = details)

  companion object {
    fun fromDomain(a: ActivityLog): ActivityLogEntity =
      ActivityLogEntity(
        id = a.id,
        timestamp = a.timestamp,
        title = a.title,
        details = a.details,
      )
  }
}
