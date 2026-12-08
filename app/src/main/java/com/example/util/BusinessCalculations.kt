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

data class BusinessSystemStats(
  val systemName: String,
  val totalProspects: Int,
  val newCount: Int,
  val contactedCount: Int,
  val interestedCount: Int,
  val convertedClientsCount: Int,
  val pendingFollowUpsCount: Int,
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
  val totalProspectsCount: Int = 0,
  val newProspectsCount: Int = 0,
  val contactedProspectsCount: Int = 0,
  val interestedProspectsCount: Int = 0,
  val convertedClientsTotalCount: Int = 0,
  val systemBreakdown: List<BusinessSystemStats> = emptyList(),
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

data class DuplicateGroup(
  val key: String,
  val reason: String,
  val members: List<Member>,
)

data class ParsedMembersCsv(
  val parsedMembers: List<Member>,
  val invalidRowsCount: Int,
)

data class CsvImportResult(
  val importedCount: Int,
  val skippedDuplicatesCount: Int,
  val invalidRowsCount: Int,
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
      val isProspectPipeline =
        m.status == MemberStatus.NOUVEAU ||
          m.status == MemberStatus.CONTACTE ||
          m.status == MemberStatus.INTERESSE ||
          m.status == MemberStatus.EN_DISCUSSION ||
          m.status == MemberStatus.A_RELANCER
      val hasPendingReminder = m.id in membersWithPendingFollowUp
      val hasRecentOrder = m.id in membersWithRecentSale
      val lastTouch = maxOf(m.registrationDate, m.lastActivityAt)
      isProspectPipeline && !hasPendingReminder && !hasRecentOrder && lastTouch <= cutoff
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
          (it.status == MemberStatus.CLIENT || it.status == MemberStatus.PARTENAIRE)
      }
    val activeMembersCount =
      members.count { it.status == MemberStatus.CLIENT || it.status == MemberStatus.PARTENAIRE }
    val dueTodayOrOverdueCount = followUps.count { !it.isDone && it.dueDate <= todayEnd }

    val todayOrdersCount = sales.count { it.saleDate in todayStart..todayEnd }
    val pendingOrdersCount = sales.count { it.status == SaleStatus.EN_ATTENTE }
    val deliveredOrdersCount = sales.count { it.deliveryStatus == DeliveryStatus.LIVREE }
    val inactiveProspectsCount = findInactiveProspects(members, sales, followUps, nowMillis).size

    val newProspectsCount = members.count { it.status == MemberStatus.NOUVEAU }
    val contactedProspectsCount = members.count { it.status == MemberStatus.CONTACTE }
    val interestedProspectsCount =
      members.count {
        it.status == MemberStatus.INTERESSE || it.status == MemberStatus.EN_DISCUSSION
      }
    val convertedClientsTotalCount = maxOf(activeMembersCount, clients.size)

    val pendingFollowUpsByMemberId =
      followUps.filter { !it.isDone && it.memberId != null }.groupBy { it.memberId!! }
    val systemBreakdown =
      members
        .groupBy { m -> m.businessSystem.trim().ifBlank { "Général / Non classé" } }
        .entries
        .map { (sysName, groupMembers) ->
          val pendingForSystem =
            groupMembers.sumOf { m -> pendingFollowUpsByMemberId[m.id]?.size ?: 0 }
          BusinessSystemStats(
            systemName = sysName,
            totalProspects = groupMembers.size,
            newCount = groupMembers.count { it.status == MemberStatus.NOUVEAU },
            contactedCount = groupMembers.count { it.status == MemberStatus.CONTACTE },
            interestedCount =
              groupMembers.count {
                it.status == MemberStatus.INTERESSE || it.status == MemberStatus.EN_DISCUSSION
              },
            convertedClientsCount =
              groupMembers.count {
                it.status == MemberStatus.CLIENT || it.status == MemberStatus.PARTENAIRE
              },
            pendingFollowUpsCount = pendingForSystem,
          )
        }
        .sortedWith(
          compareByDescending<BusinessSystemStats> { it.totalProspects }
            .thenBy { it.systemName.lowercase() }
        )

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
      totalProspectsCount = members.size,
      newProspectsCount = newProspectsCount,
      contactedProspectsCount = contactedProspectsCount,
      interestedProspectsCount = interestedProspectsCount,
      convertedClientsTotalCount = convertedClientsTotalCount,
      systemBreakdown = systemBreakdown,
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
    sb.appendLine(
      "ID;Nom;Téléphone WhatsApp;Pays;Statut;Intérêt;Système commercial;Offre / Pack;Date d'inscription;Parrain;Notes"
    )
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
          m.businessSystem,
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

  fun normalizePhoneForMatch(phone: String): String {
    val digits = phone.filter { it.isDigit() }
    if (digits.length <= 8) return digits
    return digits.takeLast(8)
  }

  fun normalizeNameForMatch(name: String): String =
    name
      .trim()
      .lowercase()
      .replace('é', 'e')
      .replace('è', 'e')
      .replace('ê', 'e')
      .replace('ë', 'e')
      .replace('à', 'a')
      .replace('â', 'a')
      .replace('ä', 'a')
      .replace('î', 'i')
      .replace('ï', 'i')
      .replace('ô', 'o')
      .replace('ö', 'o')
      .replace('û', 'u')
      .replace('ü', 'u')
      .replace('ç', 'c')
      .replace(Regex("\\s+"), " ")

  fun isPotentialDuplicate(a: Member, b: Member): Boolean {
    val phoneA = normalizePhoneForMatch(a.whatsappPhone)
    val phoneB = normalizePhoneForMatch(b.whatsappPhone)
    if (phoneA.length >= 6 && phoneA == phoneB) return true
    val nameA = normalizeNameForMatch(a.name)
    val nameB = normalizeNameForMatch(b.name)
    return nameA.isNotBlank() && nameA == nameB
  }

  fun findMatchingDuplicates(candidate: Member, allMembers: List<Member>): List<Member> {
    return allMembers.filter { existing ->
      existing.id != candidate.id && isPotentialDuplicate(candidate, existing)
    }
  }

  fun findDuplicateMemberGroups(members: List<Member>): List<DuplicateGroup> {
    if (members.size < 2) return emptyList()
    val groups = mutableListOf<DuplicateGroup>()
    val groupedIds = mutableSetOf<Long>()

    val byPhone =
      members
        .filter { normalizePhoneForMatch(it.whatsappPhone).length >= 6 }
        .groupBy { normalizePhoneForMatch(it.whatsappPhone) }
        .filter { it.value.size > 1 }

    byPhone.forEach { (phoneKey, list) ->
      groups.add(
        DuplicateGroup(
          key = "phone:$phoneKey",
          reason = "Même numéro WhatsApp",
          members = list.sortedBy { it.registrationDate },
        )
      )
      list.forEach { groupedIds.add(it.id) }
    }

    val byName =
      members
        .filter { normalizeNameForMatch(it.name).isNotBlank() }
        .groupBy { normalizeNameForMatch(it.name) }
        .filter { (_, list) ->
          list.size > 1 && list.any { it.id !in groupedIds }
        }

    byName.forEach { (nameKey, list) ->
      groups.add(
        DuplicateGroup(
          key = "name:$nameKey",
          reason = "Même nom complet",
          members = list.sortedBy { it.registrationDate },
        )
      )
    }

    return groups
  }

  fun parseMembersCsv(
    rawCsv: String,
    defaultCountry: String = "Côte d'Ivoire",
    defaultPack: String = "Étudiant",
    nowMillis: Long = System.currentTimeMillis(),
  ): ParsedMembersCsv {
    val cleaned = rawCsv.removePrefix("\uFEFF").trim()
    if (cleaned.isBlank()) return ParsedMembersCsv(emptyList(), 0)

    val firstLine = cleaned.lineSequence().firstOrNull { it.isNotBlank() } ?: return ParsedMembersCsv(emptyList(), 0)
    val delimiter =
      when {
        firstLine.count { it == ';' } >= firstLine.count { it == ',' } && firstLine.contains(';') -> ';'
        firstLine.contains(',') -> ','
        firstLine.contains('\t') -> '\t'
        else -> ';'
      }

    val rows = parseCsvRows(cleaned, delimiter).filter { row -> row.any { it.isNotBlank() } }
    if (rows.isEmpty()) return ParsedMembersCsv(emptyList(), 0)

    val headerTokens = rows.first().map { normalizeNameForMatch(it) }
    val hasHeader =
      headerTokens.any {
        it in setOf("nom", "name", "nom complet", "telephone", "telephone whatsapp", "phone", "whatsapp", "statut", "status", "pays", "country")
      }

    val colMap = mutableMapOf<String, Int>()
    if (hasHeader) {
      headerTokens.forEachIndexed { idx, h ->
        when {
          h == "nom" || h == "name" || h == "nom complet" || h == "client" -> colMap["name"] = idx
          h.contains("tel") || h.contains("phone") || h.contains("whatsapp") -> colMap["phone"] = idx
          h == "pays" || h == "country" -> colMap["country"] = idx
          h == "statut" || h == "status" -> colMap["status"] = idx
          h.contains("interet") || h.contains("interest") -> colMap["interest"] = idx
          h.contains("system") || h.contains("entreprise") || h.contains("business") || h.contains("secteur") ->
            colMap["businessSystem"] = idx
          h.contains("pack") || h.contains("offre") -> colMap["pack"] = idx
          h.contains("note") -> colMap["notes"] = idx
        }
      }
    }

    val dataRows = if (hasHeader) rows.drop(1) else rows
    val result = mutableListOf<Member>()
    var invalidCount = 0

    dataRows.forEach { row ->
      fun cell(key: String, fallbackIdx: Int): String {
        val idx = colMap[key] ?: if (!hasHeader) fallbackIdx else -1
        return if (idx in row.indices) row[idx].trim() else ""
      }

      // Support exported CSV (with or without Système commercial) and simple 5-column CSV
      val name =
        if (hasHeader) cell("name", 0)
        else row.getOrNull(0)?.trim().orEmpty()
      val phone =
        if (hasHeader) cell("phone", 1)
        else row.getOrNull(1)?.trim().orEmpty()

      if (name.isBlank() || phone.filter { it.isDigit() }.length < 6) {
        invalidCount++
        return@forEach
      }

      val country = cell("country", 2).ifBlank { defaultCountry }
      val statusRaw = cell("status", 3)
      val interestRaw = normalizeNameForMatch(cell("interest", -1))
      val interest =
        when {
          interestRaw.contains("opportun") && interestRaw.contains("produit") -> InterestType.LES_DEUX
          interestRaw.contains("deux") -> InterestType.LES_DEUX
          interestRaw.contains("opportun") -> InterestType.OPPORTUNITE
          else -> InterestType.PRODUITS
        }
      val businessSystem = cell("businessSystem", -1).take(80)
      val pack = cell("pack", -1).ifBlank { defaultPack }
      val notes = cell("notes", 4)

      result.add(
        Member(
          name = name,
          whatsappPhone = phone,
          country = country,
          status = MemberStatus.fromRaw(statusRaw),
          packLevel = pack,
          registrationDate = nowMillis,
          notes = notes,
          interestType = interest,
          lastActivityAt = nowMillis,
          businessSystem = businessSystem,
        )
      )
    }

    return ParsedMembersCsv(parsedMembers = result, invalidRowsCount = invalidCount)
  }

  private fun parseCsvRows(input: String, delimiter: Char): List<List<String>> {
    val rows = mutableListOf<List<String>>()
    val currentRow = mutableListOf<String>()
    val currentCell = StringBuilder()
    var inQuotes = false
    var i = 0
    while (i < input.length) {
      val ch = input[i]
      if (inQuotes) {
        if (ch == '"') {
          if (i + 1 < input.length && input[i + 1] == '"') {
            currentCell.append('"')
            i++
          } else {
            inQuotes = false
          }
        } else {
          currentCell.append(ch)
        }
      } else {
        when (ch) {
          '"' -> inQuotes = true
          delimiter -> {
            currentRow.add(currentCell.toString())
            currentCell.clear()
          }
          '\r' -> {
            if (i + 1 < input.length && input[i + 1] == '\n') i++
            currentRow.add(currentCell.toString())
            currentCell.clear()
            rows.add(currentRow.toList())
            currentRow.clear()
          }
          '\n' -> {
            currentRow.add(currentCell.toString())
            currentCell.clear()
            rows.add(currentRow.toList())
            currentRow.clear()
          }
          else -> currentCell.append(ch)
        }
      }
      i++
    }
    if (currentCell.isNotEmpty() || currentRow.isNotEmpty()) {
      currentRow.add(currentCell.toString())
      rows.add(currentRow.toList())
    }
    return rows
  }
}
