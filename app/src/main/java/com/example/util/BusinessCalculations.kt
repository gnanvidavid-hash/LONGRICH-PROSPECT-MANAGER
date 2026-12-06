package com.example.util

import com.example.model.AppSettings
import com.example.model.FollowUp
import com.example.model.Member
import com.example.model.MemberStatus
import com.example.model.Sale
import com.example.model.SaleStatus
import com.example.model.Withdrawal
import kotlin.math.roundToLong

data class WalletSummary(
  val totalCommissions: Long,
  val totalCashback: Long,
  val totalWithdrawn: Long,
  val availableBalance: Long,
)

data class DashboardKpis(
  val monthlySalesAmount: Long,
  val monthlyCommissions: Long,
  val monthlyCashback: Long,
  val monthlyNewRecruits: Int,
  val activeMembersCount: Int,
  val dueTodayOrOverdueCount: Int,
)

object BusinessCalculations {

  fun defaultSellingPrice(partnerPrice: Long, coefficient: Double): Long {
    if (partnerPrice <= 0L) return 0L
    return (partnerPrice * coefficient).roundToLong().coerceAtLeast(0L)
  }

  fun saleTotalAmount(sale: Sale): Long = sale.sellingUnitPrice * sale.quantity.coerceAtLeast(1)

  fun salePartnerTotal(sale: Sale): Long = sale.partnerUnitPrice * sale.quantity.coerceAtLeast(1)

  fun saleMargin(sale: Sale): Long = saleTotalAmount(sale) - salePartnerTotal(sale)

  /**
   * Computes (commission, cashback) when a sale is explicitly confirmed.
   * - Cashback applies to partner purchase volume on every confirmed sale.
   * - Sponsor commission applies when the buyer is a registered partner/filleul.
   */
  fun computeConfirmationCredits(
    sale: Sale,
    settings: AppSettings,
  ): Pair<Long, Long> {
    val totalSelling = saleTotalAmount(sale)
    val totalPartner = salePartnerTotal(sale)
    val commission =
      if (sale.memberId != null && settings.commissionRate > 0.0) {
        (totalSelling * (settings.commissionRate / 100.0)).roundToLong().coerceAtLeast(0L)
      } else {
        0L
      }
    val cashback =
      if (settings.cashbackRate > 0.0) {
        (totalPartner * (settings.cashbackRate / 100.0)).roundToLong().coerceAtLeast(0L)
      } else {
        0L
      }
    return commission to cashback
  }

  fun computeWalletSummary(sales: List<Sale>, withdrawals: List<Withdrawal>): WalletSummary {
    val confirmedSales = sales.filter { it.status == SaleStatus.CONFIRMEE }
    val totalComm = confirmedSales.sumOf { it.creditedCommission }
    val totalCashback = confirmedSales.sumOf { it.creditedCashback }
    val totalWithdrawn = withdrawals.sumOf { it.amount }
    val available = (totalComm + totalCashback) - totalWithdrawn
    return WalletSummary(
      totalCommissions = totalComm,
      totalCashback = totalCashback,
      totalWithdrawn = totalWithdrawn,
      availableBalance = available.coerceAtLeast(0L),
    )
  }

  fun computeDashboardKpis(
    members: List<Member>,
    sales: List<Sale>,
    followUps: List<FollowUp>,
    nowMillis: Long = System.currentTimeMillis(),
  ): DashboardKpis {
    val monthStart = Formatters.startOfMonthMillis(nowMillis)
    val monthEnd = Formatters.endOfMonthMillis(nowMillis)
    val todayEnd = Formatters.endOfDayMillis(nowMillis)

    val monthlyConfirmed =
      sales.filter {
        it.status == SaleStatus.CONFIRMEE && it.saleDate in monthStart..monthEnd
      }
    val monthlySalesAmount = monthlyConfirmed.sumOf { saleTotalAmount(it) }
    val monthlyCommissions = monthlyConfirmed.sumOf { it.creditedCommission }
    val monthlyCashback = monthlyConfirmed.sumOf { it.creditedCashback }

    val monthlyNewRecruits =
      members.count {
        it.registrationDate in monthStart..monthEnd &&
          (it.status == MemberStatus.INSCRIT || it.status == MemberStatus.ACTIF)
      }
    val activeMembersCount = members.count { it.status == MemberStatus.ACTIF }
    val dueTodayOrOverdueCount = followUps.count { !it.isDone && it.dueDate <= todayEnd }

    return DashboardKpis(
      monthlySalesAmount = monthlySalesAmount,
      monthlyCommissions = monthlyCommissions,
      monthlyCashback = monthlyCashback,
      monthlyNewRecruits = monthlyNewRecruits,
      activeMembersCount = activeMembersCount,
      dueTodayOrOverdueCount = dueTodayOrOverdueCount,
    )
  }

  private fun csvCell(value: String): String {
    val escaped = value.replace("\"", "\"\"")
    return "\"$escaped\""
  }

  fun buildMembersCsv(members: List<Member>): String {
    val memberById = members.associateBy { it.id }
    val sb = StringBuilder("\uFEFF")
    sb.appendLine("ID;Nom;Téléphone WhatsApp;Pays;Statut;Pack Longrich;Date d'inscription;Parrain;Notes")
    members.forEach { m ->
      val sponsorName = m.sponsorId?.let { memberById[it]?.name } ?: ""
      sb.appendLine(
        listOf(
          m.id.toString(),
          m.name,
          m.whatsappPhone,
          m.country,
          m.status.label,
          m.packLevel,
          Formatters.formatDate(m.registrationDate),
          sponsorName,
          m.notes,
        ).joinToString(";") { csvCell(it) }
      )
    }
    return sb.toString()
  }

  fun buildSalesCsv(sales: List<Sale>): String {
    val sb = StringBuilder("\uFEFF")
    sb.appendLine(
      "ID;Date;Client;Produit;Quantité;Prix partenaire;Prix de vente;Total vente;Marge;Statut;Commission créditée;Cashback crédité"
    )
    sales.forEach { s ->
      sb.appendLine(
        listOf(
          s.id.toString(),
          Formatters.formatDate(s.saleDate),
          s.clientName,
          s.productName,
          s.quantity.toString(),
          s.partnerUnitPrice.toString(),
          s.sellingUnitPrice.toString(),
          saleTotalAmount(s).toString(),
          saleMargin(s).toString(),
          s.status.label,
          s.creditedCommission.toString(),
          s.creditedCashback.toString(),
        ).joinToString(";") { csvCell(it) }
      )
    }
    return sb.toString()
  }

  fun buildCommissionsCsv(sales: List<Sale>, withdrawals: List<Withdrawal>): String {
    val sb = StringBuilder("\uFEFF")
    sb.appendLine("Type;Date;Libellé;Commission;Cashback;Retrait;Note")
    sales
      .filter { it.status == SaleStatus.CONFIRMEE }
      .forEach { s ->
        sb.appendLine(
          listOf(
            "Gain",
            Formatters.formatDate(s.saleDate),
            "${s.clientName} - ${s.productName}",
            s.creditedCommission.toString(),
            s.creditedCashback.toString(),
            "0",
            "",
          ).joinToString(";") { csvCell(it) }
        )
      }
    withdrawals.forEach { w ->
      sb.appendLine(
        listOf(
          "Retrait",
          Formatters.formatDate(w.requestDate),
          "Retrait portefeuille",
          "0",
          "0",
          w.amount.toString(),
          w.note,
        ).joinToString(";") { csvCell(it) }
      )
    }
    return sb.toString()
  }
}
