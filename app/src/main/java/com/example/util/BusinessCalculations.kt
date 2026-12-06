package com.example.util

import com.example.model.AppSettings
import com.example.model.Client
import com.example.model.DeliveryStatus
import com.example.model.FollowUp
import com.example.model.InterestType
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
  val todayOrdersCount: Int = 0,
  val pendingOrdersCount: Int = 0,
  val deliveredOrdersCount: Int = 0,
  val inactiveProspectsCount: Int = 0,
  val clientsCount: Int = 0,
)

data class CommercialReport(
  val periodLabel: String,
  val startMillis: Long,
  val endMillis: Long,
  val newProspectsCount: Int,
  val productInterestCount: Int,
  val opportunityInterestCount: Int,
  val convertedClientsCount: Int,
  val ordersCreatedCount: Int,
  val ordersConfirmedCount: Int,
  val ordersDeliveredCount: Int,
  val confirmedRevenue: Long,
  val estimatedMargin: Long,
  val commissionsEarned: Long,
  val cashbackEarned: Long,
  val followUpsDoneCount: Int,
  val followUpsPendingCount: Int,
)

object BusinessCalculations {
  private const val INACTIVE_PROSPECT_DAYS = 7L
  private const val DAY_MS = 86_400_000L

  fun defaultSellingPrice(partnerPrice: Long, coefficient: Double): Long {
    if (partnerPrice <= 0L) return 0L
    return (partnerPrice * coefficient).roundToLong().coerceAtLeast(0L)
  }

  fun saleTotalAmount(sale: Sale): Long = sale.sellingUnitPrice * sale.quantity.coerceAtLeast(1)

  fun salePartnerTotal(sale: Sale): Long = sale.partnerUnitPrice * sale.quantity.coerceAtLeast(1)

  fun saleMargin(sale: Sale): Long = saleTotalAmount(sale) - salePartnerTotal(sale)

  fun computeConfirmationCredits(sale: Sale, settings: AppSettings): Pair<Long, Long> {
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

  fun findInactiveProspects(
    members: List<Member>,
    sales: List<Sale>,
    followUps: List<FollowUp>,
    nowMillis: Long = System.currentTimeMillis(),
  ): List<Member> {
    val cutoff = nowMillis - (INACTIVE_PROSPECT_DAYS * DAY_MS)
    val membersWithPendingFollowUp =
      followUps.filter { !it.isDone && it.memberId != null }.mapNotNull { it.memberId }.toSet()
    val membersWithRecentSale =
      sales.filter { it.saleDate >= cutoff && it.memberId != null }.mapNotNull { it.memberId }.toSet()

    return members.filter { m ->
      val isProspectOrInactive =
        m.status == MemberStatus.PROSPECT ||
          m.status == MemberStatus.CONTACTE ||
          m.status == MemberStatus.INACTIF
      val hasPendingReminder = m.id in membersWithPendingFollowUp
      val hasRecentOrder = m.id in membersWithRecentSale
      val lastTouch = maxOf(m.registrationDate, m.lastActivityAt)
      isProspectOrInactive && !hasPendingReminder && !hasRecentOrder && lastTouch <= cutoff
    }
  }

  fun computeDashboardKpis(
    members: List<Member>,
    clients: List<Client> = emptyList(),
    sales: List<Sale>,
    followUps: List<FollowUp>,
    nowMillis: Long = System.currentTimeMillis(),
  ): DashboardKpis {
    val monthStart = Formatters.startOfMonthMillis(nowMillis)
    val monthEnd = Formatters.endOfMonthMillis(nowMillis)
    val todayStart = Formatters.startOfDayMillis(nowMillis)
    val todayEnd = Formatters.endOfDayMillis(nowMillis)

    val monthlyConfirmed =
      sales.filter { it.status == SaleStatus.CONFIRMEE && it.saleDate in monthStart..monthEnd }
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

    val todayOrdersCount = sales.count { it.saleDate in todayStart..todayEnd }
    val pendingOrdersCount = sales.count { it.status == SaleStatus.EN_ATTENTE }
    val deliveredOrdersCount = sales.count { it.deliveryStatus == DeliveryStatus.LIVREE }
    val inactiveProspectsCount = findInactiveProspects(members, sales, followUps, nowMillis).size

    return DashboardKpis(
      monthlySalesAmount = monthlySalesAmount,
      monthlyCommissions = monthlyCommissions,
      monthlyCashback = monthlyCashback,
      monthlyNewRecruits = monthlyNewRecruits,
      activeMembersCount = activeMembersCount,
      dueTodayOrOverdueCount = dueTodayOrOverdueCount,
      todayOrdersCount = todayOrdersCount,
      pendingOrdersCount = pendingOrdersCount,
      deliveredOrdersCount = deliveredOrdersCount,
      inactiveProspectsCount = inactiveProspectsCount,
      clientsCount = clients.size,
    )
  }

  fun computeDailyReport(
    members: List<Member>,
    clients: List<Client>,
    sales: List<Sale>,
    followUps: List<FollowUp>,
    nowMillis: Long = System.currentTimeMillis(),
  ): CommercialReport =
    computeCommercialReport(
      periodLabel = "Rapport quotidien (${Formatters.formatDate(nowMillis)})",
      startMillis = Formatters.startOfDayMillis(nowMillis),
      endMillis = Formatters.endOfDayMillis(nowMillis),
      members = members,
      clients = clients,
      sales = sales,
      followUps = followUps,
    )

  fun computeMonthlyReport(
    members: List<Member>,
    clients: List<Client>,
    sales: List<Sale>,
    followUps: List<FollowUp>,
    nowMillis: Long = System.currentTimeMillis(),
  ): CommercialReport =
    computeCommercialReport(
      periodLabel = "Rapport mensuel",
      startMillis = Formatters.startOfMonthMillis(nowMillis),
      endMillis = Formatters.endOfMonthMillis(nowMillis),
      members = members,
      clients = clients,
      sales = sales,
      followUps = followUps,
    )

  private fun computeCommercialReport(
    periodLabel: String,
    startMillis: Long,
    endMillis: Long,
    members: List<Member>,
    clients: List<Client>,
    sales: List<Sale>,
    followUps: List<FollowUp>,
  ): CommercialReport {
    val periodMembers = members.filter { it.registrationDate in startMillis..endMillis }
    val periodClients = clients.filter { it.createdAt in startMillis..endMillis }
    val periodSales = sales.filter { it.saleDate in startMillis..endMillis }
    val confirmedSales = periodSales.filter { it.status == SaleStatus.CONFIRMEE }
    val deliveredSales =
      sales.filter {
        it.deliveryStatus == DeliveryStatus.LIVREE &&
          (it.deliveredAt ?: it.saleDate) in startMillis..endMillis
      }

    return CommercialReport(
      periodLabel = periodLabel,
      startMillis = startMillis,
      endMillis = endMillis,
      newProspectsCount = periodMembers.size,
      productInterestCount =
        periodMembers.count {
          it.interestType == InterestType.PRODUITS || it.interestType == InterestType.LES_DEUX
        },
      opportunityInterestCount =
        periodMembers.count {
          it.interestType == InterestType.OPPORTUNITE || it.interestType == InterestType.LES_DEUX
        },
      convertedClientsCount = periodClients.size,
      ordersCreatedCount = periodSales.size,
      ordersConfirmedCount = confirmedSales.size,
      ordersDeliveredCount = deliveredSales.size,
      confirmedRevenue = confirmedSales.sumOf { saleTotalAmount(it) },
      estimatedMargin = confirmedSales.sumOf { saleMargin(it) },
      commissionsEarned = confirmedSales.sumOf { it.creditedCommission },
      cashbackEarned = confirmedSales.sumOf { it.creditedCashback },
      followUpsDoneCount =
        followUps.count { it.isDone && (it.completedAt ?: it.dueDate) in startMillis..endMillis },
      followUpsPendingCount = followUps.count { !it.isDone && it.dueDate <= endMillis },
    )
  }

  fun formatReportAsText(report: CommercialReport, currencySymbol: String): String {
    return buildString {
      appendLine("=== ${report.periodLabel} ===")
      appendLine("Période : ${Formatters.formatDate(report.startMillis)} au ${Formatters.formatDate(report.endMillis)}")
      appendLine("")
      appendLine("Prospection & Conversion :")
      appendLine("- Nouveaux contacts/prospects : ${report.newProspectsCount}")
      appendLine("  • Intéressés Produits : ${report.productInterestCount}")
      appendLine("  • Intéressés Opportunité : ${report.opportunityInterestCount}")
      appendLine("- Nouvelles fiches clients : ${report.convertedClientsCount}")
      appendLine("")
      appendLine("Ventes & Livraisons :")
      appendLine("- Commandes créées : ${report.ordersCreatedCount}")
      appendLine("- Commandes confirmées : ${report.ordersConfirmedCount}")
      appendLine("- Commandes livrées : ${report.ordersDeliveredCount}")
      appendLine("- Chiffre d'affaires confirmé : ${Formatters.formatCurrency(report.confirmedRevenue, currencySymbol)}")
      appendLine("- Marge réalisée : ${Formatters.formatCurrency(report.estimatedMargin, currencySymbol)}")
      appendLine("- Commissions : ${Formatters.formatCurrency(report.commissionsEarned, currencySymbol)}")
      appendLine("- Cashback : ${Formatters.formatCurrency(report.cashbackEarned, currencySymbol)}")
      appendLine("")
      appendLine("Suivi & Relances :")
      appendLine("- Relances effectuées : ${report.followUpsDoneCount}")
      appendLine("- Relances à traiter : ${report.followUpsPendingCount}")
    }
  }

  private fun csvCell(value: String): String {
    val escaped = value.replace("\"", "\"\"")
    return "\"$escaped\""
  }

  fun buildMembersCsv(members: List<Member>): String {
    val memberById = members.associateBy { it.id }
    val sb = StringBuilder("\uFEFF")
    sb.appendLine("ID;Nom;Téléphone WhatsApp;Pays;Statut;Intérêt;Pack Longrich;Date d'inscription;Parrain;Notes")
    members.forEach { m ->
      val sponsorName = m.sponsorId?.let { memberById[it]?.name } ?: ""
      sb.appendLine(
        listOf(
          m.id.toString(),
          m.name,
          m.whatsappPhone,
          m.country,
          m.status.label,
          m.interestType.label,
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
      "ID;Date;Client;Produit;Quantité;Prix partenaire;Prix de vente;Total vente;Marge;Statut;Livraison;Commission créditée;Cashback crédité"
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
          s.deliveryStatus.label,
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
