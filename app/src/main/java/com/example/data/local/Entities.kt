package com.example.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey
import com.example.model.ActivityLog
import com.example.model.FollowUp
import com.example.model.Member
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
) {
  fun toDomain(): Member =
    Member(
      id = id,
      name = name,
      whatsappPhone = whatsappPhone,
      country = country,
      status = runCatching { MemberStatus.valueOf(status) }.getOrDefault(MemberStatus.PROSPECT),
      packLevel = packLevel,
      registrationDate = registrationDate,
      sponsorId = sponsorId,
      notes = notes,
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
