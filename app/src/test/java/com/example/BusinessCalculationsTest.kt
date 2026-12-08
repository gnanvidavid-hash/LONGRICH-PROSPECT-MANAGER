package com.example

import com.example.data.firebase.FirestoreMappers
import com.example.data.firebase.UserProfileDoc
import com.example.data.firebase.toFrenchFirebaseMessage
import com.example.model.AppSettings
import com.example.model.FollowUp
import com.example.model.InterestType
import com.example.model.Member
import com.example.model.MemberStatus
import com.example.model.ReminderReason
import com.example.model.Sale
import com.example.model.SaleStatus
import com.example.model.UserProfile
import com.example.model.UserRole
import com.example.model.Withdrawal
import com.example.util.BusinessCalculations
import com.example.util.Formatters
import com.example.util.PasswordHasher
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BusinessCalculationsTest {

  @Test
  fun `defaultSellingPrice applies 1_2 coefficient`() {
    assertEquals(12_000L, BusinessCalculations.defaultSellingPrice(10_000L, 1.2))
  }

  @Test
  fun `sale margin and confirmation credits calculate accurately`() {
    val settings = AppSettings(commissionRate = 5.0, cashbackRate = 2.0)
    val sale =
      Sale(
        id = 1L,
        memberId = 10L,
        clientName = "Awa",
        productName = "Pâte dentifrice",
        quantity = 2,
        partnerUnitPrice = 2_500L,
        sellingUnitPrice = 3_000L,
        saleDate = System.currentTimeMillis(),
        status = SaleStatus.EN_ATTENTE,
      )
    assertEquals(6_000L, BusinessCalculations.saleTotalAmount(sale))
    assertEquals(1_000L, BusinessCalculations.saleMargin(sale))

    val (commission, cashback) = BusinessCalculations.computeConfirmationCredits(sale, settings)
    // 5% of 6000 = 300, 2% of 5000 = 100
    assertEquals(300L, commission)
    assertEquals(100L, cashback)
  }

  @Test
  fun `wallet balance ignores pending sales and subtracts withdrawals`() {
    val sales =
      listOf(
        Sale(
          id = 1L,
          memberId = 1L,
          clientName = "Koffi",
          productName = "Pack",
          quantity = 1,
          partnerUnitPrice = 100_000L,
          sellingUnitPrice = 120_000L,
          saleDate = 1000L,
          status = SaleStatus.CONFIRMEE,
          creditedCommission = 6_000L,
          creditedCashback = 2_000L,
        ),
        Sale(
          id = 2L,
          memberId = 1L,
          clientName = "Koffi",
          productName = "Savon",
          quantity = 1,
          partnerUnitPrice = 5_000L,
          sellingUnitPrice = 6_000L,
          saleDate = 2000L,
          status = SaleStatus.EN_ATTENTE,
          creditedCommission = 5_000L, // should be ignored since EN_ATTENTE
          creditedCashback = 1_000L,
        ),
      )
    val withdrawals = listOf(Withdrawal(id = 1L, amount = 3_000L, requestDate = 3000L))
    val summary = BusinessCalculations.computeWalletSummary(sales, withdrawals)
    assertEquals(6_000L, summary.totalCommissions)
    assertEquals(2_000L, summary.totalCashback)
    assertEquals(3_000L, summary.totalWithdrawn)
    assertEquals(5_000L, summary.availableBalance)
  }

  @Test
  fun `currency formatting outputs FCFA format`() {
    assertEquals("12 500 F", Formatters.formatCurrency(12_500L, "F"))
  }

  @Test
  fun `pin hashing verifies valid and rejects invalid`() {
    val salt = PasswordHasher.generateSalt()
    val hash = PasswordHasher.hashPassword("48291", salt)
    assertTrue(PasswordHasher.verifyPassword("48291", salt, hash))
    assertFalse(PasswordHasher.verifyPassword("00000", salt, hash))
  }

  @Test
  fun `user profile admin privilege requires both ADMIN role and active status`() {
    val activeAdmin =
      UserProfile(
        uid = "u_admin",
        displayName = "Admin",
        firstName = "Admin",
        lastName = "Pro",
        email = "admin@example.com",
        country = "Côte d'Ivoire",
        role = UserRole.ADMIN,
        active = true,
      )
    val disabledAdmin = activeAdmin.copy(active = false)
    val standardUser = activeAdmin.copy(role = UserRole.USER)

    assertTrue(activeAdmin.isAdmin)
    assertFalse(disabledAdmin.isAdmin)
    assertFalse(standardUser.isAdmin)
  }

  @Test
  fun `firestore mappers enforce security schema fields and exclude null or id keys`() {
    val profilePayload =
      UserProfileDoc.toCreateMap(
        uid = "uid_123",
        displayName = "Awa Diallo",
        firstName = "Awa",
        lastName = "Diallo",
        email = "awa@example.com",
        country = "Sénégal",
      )
    assertEquals("user", profilePayload["role"])
    assertEquals(true, profilePayload["active"])
    assertFalse(profilePayload.containsKey("id"))

    val verifiedAdminPayload =
      UserProfileDoc.toCreateMap(
        uid = "uid_admin",
        displayName = "Admin",
        firstName = "Admin",
        lastName = "Principal",
        email = "gnanvidavid@gmail.com",
        country = "Bénin",
        role = "admin",
      )
    assertEquals("admin", verifiedAdminPayload["role"])

    val invalidRolePayload =
      UserProfileDoc.toCreateMap(
        uid = "uid_invalid",
        displayName = "Test",
        firstName = "Test",
        lastName = "User",
        email = "user@example.com",
        country = "Bénin",
        role = "superadmin",
      )
    assertEquals("user", invalidRolePayload["role"])

    val followUpMap =
      FirestoreMappers.followUpToMap(
        userId = "uid_123",
        followUp =
          FollowUp(
            id = 7L,
            memberId = null,
            clientName = "Mariam",
            whatsappPhone = "22507000000",
            dueDate = 1_750_000_000_000L,
            reason = ReminderReason.SUIVI,
            message = "Bonjour Mariam",
            isDone = true,
            completedAt = null,
          ),
        isCreate = true,
      )
    assertEquals(true, followUpMap["done"])
    assertFalse(followUpMap.containsKey("isDone"))
    assertFalse(followUpMap.containsKey("memberId"))
    assertFalse(followUpMap.containsKey("completedAt"))
    assertFalse(followUpMap.containsKey("id"))
    assertTrue(followUpMap.containsKey("createdAt"))
    assertTrue(followUpMap.containsKey("updatedAt"))
  }

  @Test
  fun `french error mapper hides technical service names and translates errors cleanly`() {
    val forbiddenTerms =
      listOf(
        "Firebase",
        "Firestore",
        "App Check",
        "Play Integrity",
        "Google Cloud",
        "gen-lang",
        "ai-studio",
        "raw-debug",
      )

    val appCheckError =
      toFrenchFirebaseMessage(IllegalStateException("Firebase App Check token is invalid."))
    assertTrue(appCheckError.contains("sécurité", ignoreCase = true))
    forbiddenTerms.forEach { term ->
      assertFalse("Unexpected leak '$term' in: $appCheckError", appCheckError.contains(term, ignoreCase = true))
    }

    val genericError =
      toFrenchFirebaseMessage(
        RuntimeException("raw-debug Cloud Firestore gen-lang-client-0872058054 exception")
      )
    assertTrue(genericError.isNotBlank())
    forbiddenTerms.forEach { term ->
      assertFalse("Unexpected leak '$term' in: $genericError", genericError.contains(term, ignoreCase = true))
    }
  }

  @Test
  fun `csv export includes member fields`() {
    val members =
      listOf(
        Member(
          id = 1L,
          name = "Aminata",
          whatsappPhone = "22507010203",
          country = "Côte d'Ivoire",
          status = MemberStatus.PARTENAIRE,
          packLevel = "Gold",
          registrationDate = 1_700_000_000_000L,
        )
      )
    val csv = BusinessCalculations.buildMembersCsv(members)
    assertTrue(csv.contains("Aminata"))
    assertTrue(csv.contains("Gold"))
    assertTrue(csv.contains("Partenaire"))
  }

  @Test
  fun `findInactiveProspects detects prospects without recent activity or pending follow-ups`() {
    val now = 1_750_000_000_000L
    val tenDaysAgo = now - (10L * 86_400_000L)
    val twoDaysAgo = now - (2L * 86_400_000L)
    val members =
      listOf(
        Member(
          id = 1L,
          name = "Prospect Inactif",
          whatsappPhone = "22501010101",
          country = "Côte d'Ivoire",
          status = MemberStatus.NOUVEAU,
          packLevel = "Étudiant",
          registrationDate = tenDaysAgo,
          lastActivityAt = tenDaysAgo,
          interestType = InterestType.PRODUITS,
        ),
        Member(
          id = 2L,
          name = "Prospect Récent",
          whatsappPhone = "22502020202",
          country = "Côte d'Ivoire",
          status = MemberStatus.INTERESSE,
          packLevel = "Étudiant",
          registrationDate = twoDaysAgo,
          lastActivityAt = twoDaysAgo,
          interestType = InterestType.OPPORTUNITE,
        ),
      )

    val inactive = BusinessCalculations.findInactiveProspects(members, emptyList(), emptyList(), now)
    assertEquals(1, inactive.size)
    assertEquals("Prospect Inactif", inactive.first().name)
  }

  @Test
  fun `daily and monthly commercial reports aggregate revenue, deliveries and interests`() {
    val now = 1_750_000_000_000L
    val members =
      listOf(
        Member(
          id = 1L,
          name = "Mariam",
          whatsappPhone = "22507000001",
          country = "Côte d'Ivoire",
          status = MemberStatus.NOUVEAU,
          packLevel = "Étudiant",
          registrationDate = now,
          interestType = InterestType.PRODUITS,
        ),
        Member(
          id = 2L,
          name = "Issa",
          whatsappPhone = "22507000002",
          country = "Sénégal",
          status = MemberStatus.CLIENT,
          packLevel = "Silver",
          registrationDate = now,
          interestType = InterestType.OPPORTUNITE,
        ),
      )
    val clients =
      listOf(
        com.example.model.Client(
          id = 1L,
          memberId = 2L,
          name = "Issa",
          whatsappPhone = "22507000002",
          country = "Sénégal",
          interestType = InterestType.OPPORTUNITE,
          createdAt = now,
          totalOrders = 1,
          totalSpent = 24_000L,
        )
      )
    val sales =
      listOf(
        Sale(
          id = 1L,
          memberId = 2L,
          clientName = "Issa",
          productName = "Thé Vert",
          quantity = 2,
          partnerUnitPrice = 10_000L,
          sellingUnitPrice = 12_000L,
          saleDate = now,
          status = SaleStatus.CONFIRMEE,
          creditedCommission = 1_200L,
          creditedCashback = 400L,
          deliveryStatus = com.example.model.DeliveryStatus.LIVREE,
          deliveredAt = now,
        )
      )

    val daily = BusinessCalculations.computeDailyReport(members, clients, sales, emptyList(), now)
    assertEquals(2, daily.newProspectsCount)
    assertEquals(1, daily.productInterestCount)
    assertEquals(1, daily.opportunityInterestCount)
    assertEquals(1, daily.convertedClientsCount)
    assertEquals(1, daily.ordersDeliveredCount)
    assertEquals(24_000L, daily.confirmedRevenue)

    val formatted = BusinessCalculations.formatReportAsText(daily, "F")
    assertTrue(formatted.contains("24 000 F"))
    assertTrue(formatted.contains("Commandes livrées : 1"))
  }

  @Test
  fun `ai prompt distinguishes interest types and passes only validated catalog data`() {
    val state =
      com.example.ui.MainUiState(
        isLoading = false,
        products =
          listOf(
            com.example.model.Product(
              id = 1L,
              name = "Savon Bambou",
              category = "Hygiène",
              partnerPrice = 3_000L,
              sellingPrice = 3_600L,
            )
          ),
        packs =
          listOf(
            com.example.model.MembershipPack(id = "silver", name = "Silver", amount = 120_000L)
          ),
      )

    val oppPrompt =
      com.example.data.ai.AiPromptBuilder.buildPrompt(
        request =
          com.example.data.ai.AiRequest(
            taskType = com.example.model.AiTaskType.WHATSAPP_MESSAGE,
            interestType = InterestType.OPPORTUNITE,
          ),
        state = state,
      )
    assertTrue(oppPrompt.contains("Opportunité commerciale"))
    assertTrue(oppPrompt.contains("Savon Bambou"))
    assertTrue(oppPrompt.contains("3 600 F"))
    assertTrue(oppPrompt.contains("Silver"))
    assertTrue(oppPrompt.contains("120 000 F"))
    assertTrue(
      com.example.data.ai.AiPromptBuilder.SYSTEM_INSTRUCTION_TEXT.contains("NE JAMAIS inventer")
    )
  }

  @Test
  fun `member status maps all 8 statuses and legacy values`() {
    assertEquals(8, MemberStatus.entries.size)
    assertEquals(MemberStatus.NOUVEAU, MemberStatus.fromRaw("Nouveau"))
    assertEquals(MemberStatus.CONTACTE, MemberStatus.fromRaw("Contacté"))
    assertEquals(MemberStatus.INTERESSE, MemberStatus.fromRaw("Intéressé"))
    assertEquals(MemberStatus.EN_DISCUSSION, MemberStatus.fromRaw("En discussion"))
    assertEquals(MemberStatus.CLIENT, MemberStatus.fromRaw("Client"))
    assertEquals(MemberStatus.PARTENAIRE, MemberStatus.fromRaw("Partenaire"))
    assertEquals(MemberStatus.NON_INTERESSE, MemberStatus.fromRaw("Non intéressé"))
    assertEquals(MemberStatus.A_RELANCER, MemberStatus.fromRaw("À relancer"))
    assertEquals(MemberStatus.NOUVEAU, MemberStatus.fromRaw("PROSPECT"))
    assertEquals(MemberStatus.CLIENT, MemberStatus.fromRaw("INSCRIT"))
    assertEquals(MemberStatus.PARTENAIRE, MemberStatus.fromRaw("ACTIF"))
  }

  @Test
  fun `duplicate detection finds matching phone numbers and names`() {
    val members =
      listOf(
        Member(
          id = 1L,
          name = "Kouamé Jean",
          whatsappPhone = "+225 07 11 22 33 44",
          country = "Côte d'Ivoire",
          status = MemberStatus.NOUVEAU,
          packLevel = "Étudiant",
          registrationDate = 1000L,
        ),
        Member(
          id = 2L,
          name = "Jean K.",
          whatsappPhone = "0711223344",
          country = "Côte d'Ivoire",
          status = MemberStatus.CONTACTE,
          packLevel = "Étudiant",
          registrationDate = 2000L,
        ),
        Member(
          id = 3L,
          name = "Awa Diallo",
          whatsappPhone = "22177000001",
          country = "Sénégal",
          status = MemberStatus.INTERESSE,
          packLevel = "Silver",
          registrationDate = 3000L,
        ),
        Member(
          id = 4L,
          name = "awa  diallo",
          whatsappPhone = "22178000002",
          country = "Sénégal",
          status = MemberStatus.A_RELANCER,
          packLevel = "Silver",
          registrationDate = 4000L,
        ),
      )

    val groups = BusinessCalculations.findDuplicateMemberGroups(members)
    assertEquals(2, groups.size)
  }

  @Test
  fun `csv export and import preserve status, country and detect invalid rows`() {
    val sample =
      listOf(
        Member(
          id = 1L,
          name = "Fatou Ndiaye",
          whatsappPhone = "221771234567",
          country = "Sénégal",
          status = MemberStatus.A_RELANCER,
          packLevel = "Gold",
          registrationDate = 1_750_000_000_000L,
          interestType = InterestType.OPPORTUNITE,
          notes = "Demande rappel lundi",
        )
      )
    val csv = BusinessCalculations.buildMembersCsv(sample)
    val parsed = BusinessCalculations.parseMembersCsv(csv)
    assertEquals(1, parsed.parsedMembers.size)
    assertEquals(0, parsed.invalidRowsCount)
    val restored = parsed.parsedMembers.first()
    assertEquals("Fatou Ndiaye", restored.name)
    assertEquals("Sénégal", restored.country)
    assertEquals(MemberStatus.A_RELANCER, restored.status)
    assertEquals(InterestType.OPPORTUNITE, restored.interestType)
  }

  @Test
  fun `computeDashboardKpis aggregates pipeline and multi-system breakdown accurately`() {
    val now = 1_750_000_000_000L
    val members =
      listOf(
        Member(
          id = 1L,
          name = "Prospect Immo 1",
          whatsappPhone = "22507000001",
          country = "Côte d'Ivoire",
          status = MemberStatus.NOUVEAU,
          packLevel = "Standard",
          registrationDate = now,
          businessSystem = "Immobilier",
        ),
        Member(
          id = 2L,
          name = "Prospect Immo 2",
          whatsappPhone = "22507000002",
          country = "Côte d'Ivoire",
          status = MemberStatus.INTERESSE,
          packLevel = "Standard",
          registrationDate = now,
          businessSystem = "Immobilier",
        ),
        Member(
          id = 3L,
          name = "Client Services",
          whatsappPhone = "22507000003",
          country = "Sénégal",
          status = MemberStatus.CLIENT,
          packLevel = "Premium",
          registrationDate = now,
          businessSystem = "Services",
        ),
        Member(
          id = 4L,
          name = "Prospect Sans Système",
          whatsappPhone = "22507000004",
          country = "Togo",
          status = MemberStatus.CONTACTE,
          packLevel = "Découverte",
          registrationDate = now,
          businessSystem = "",
        ),
      )
    val followUps =
      listOf(
        FollowUp(
          id = 1L,
          memberId = 1L,
          clientName = "Prospect Immo 1",
          whatsappPhone = "22507000001",
          dueDate = now,
          reason = ReminderReason.SUIVI,
          message = "Suivi",
          isDone = false,
        ),
        FollowUp(
          id = 2L,
          memberId = 2L,
          clientName = "Prospect Immo 2",
          whatsappPhone = "22507000002",
          dueDate = now,
          reason = ReminderReason.SUIVI,
          message = "Suivi",
          isDone = false,
        ),
        FollowUp(
          id = 3L,
          memberId = 3L,
          clientName = "Client Services",
          whatsappPhone = "22507000003",
          dueDate = now,
          reason = ReminderReason.SUIVI,
          message = "Suivi",
          isDone = true,
        ),
      )

    val kpis = BusinessCalculations.computeDashboardKpis(members = members, sales = emptyList(), followUps = followUps, nowMillis = now)
    assertEquals(4, kpis.totalProspectsCount)
    assertEquals(1, kpis.newProspectsCount)
    assertEquals(1, kpis.contactedProspectsCount)
    assertEquals(1, kpis.interestedProspectsCount)
    assertEquals(1, kpis.convertedClientsTotalCount)
    assertEquals(3, kpis.systemBreakdown.size)

    val immo = kpis.systemBreakdown.first()
    assertEquals("Immobilier", immo.systemName)
    assertEquals(2, immo.totalProspects)
    assertEquals(1, immo.newCount)
    assertEquals(1, immo.interestedCount)
    assertEquals(2, immo.pendingFollowUpsCount)

    val uncategorized = kpis.systemBreakdown.find { it.systemName == "Général / Non classé" }
    assertTrue(uncategorized != null)
    assertEquals(1, uncategorized!!.contactedCount)
  }

  @Test
  fun `csv export and import preserve businessSystem and remain compatible with legacy csv`() {
    val sample =
      listOf(
        Member(
          id = 1L,
          name = "Moussa Koné",
          whatsappPhone = "2250701112233",
          country = "Côte d'Ivoire",
          status = MemberStatus.INTERESSE,
          packLevel = "VIP",
          registrationDate = 1_750_000_000_000L,
          interestType = InterestType.LES_DEUX,
          businessSystem = "Immobilier",
        )
      )
    val csv = BusinessCalculations.buildMembersCsv(sample)
    assertTrue(csv.contains("Système commercial"))
    assertTrue(csv.contains("Immobilier"))

    val parsedModern = BusinessCalculations.parseMembersCsv(csv)
    assertEquals(1, parsedModern.parsedMembers.size)
    assertEquals("Immobilier", parsedModern.parsedMembers.first().businessSystem)

    val legacyCsv =
      """
      ID;Nom;Téléphone WhatsApp;Pays;Statut;Intérêt;Pack;Notes
      1;Awa Touré;2250709998877;Côte d'Ivoire;Nouveau;Produits;Standard;Ancien format
      """.trimIndent()
    val parsedLegacy = BusinessCalculations.parseMembersCsv(legacyCsv)
    assertEquals(1, parsedLegacy.parsedMembers.size)
    assertEquals("Awa Touré", parsedLegacy.parsedMembers.first().name)
    assertEquals("", parsedLegacy.parsedMembers.first().businessSystem)
  }

  @Test
  fun `firestore mappers include multi-sector fields cleanly and ai prompt reflects active system`() {
    val profileWithSystem =
      UserProfileDoc.toCreateMap(
        uid = "uid_456",
        displayName = "Koffi",
        firstName = "Koffi",
        lastName = "Jean",
        email = "koffi@example.com",
        country = "Côte d'Ivoire",
        businessSystem = "Services B2B",
      )
    assertEquals("Services B2B", profileWithSystem["businessSystem"])
    assertEquals(listOf("Services B2B"), profileWithSystem["businessSystems"])

    val workspaceMap =
      FirestoreMappers.workspaceConfigToMap(
        userId = "uid_456",
        settings =
          AppSettings(
            activeBusinessSystem = "Services B2B",
            businessSystems = listOf("Services B2B", "Immobilier"),
          ),
        countries = listOf("Côte d'Ivoire"),
        categories = listOf("Conseil"),
        isCreate = true,
      )
    assertEquals("Services B2B", workspaceMap["activeBusinessSystem"])
    assertEquals(listOf("Services B2B", "Immobilier"), workspaceMap["businessSystems"])

    val memberMap =
      FirestoreMappers.memberToMap(
        userId = "uid_456",
        member =
          Member(
            id = 5L,
            name = "Salif",
            whatsappPhone = "22507010101",
            country = "Côte d'Ivoire",
            status = MemberStatus.NOUVEAU,
            packLevel = "Standard",
            registrationDate = 1000L,
            businessSystem = "Services B2B",
          ),
        isCreate = true,
      )
    assertEquals("Services B2B", memberMap["businessSystem"])

    val prompt =
      com.example.data.ai.AiPromptBuilder.buildPrompt(
        request =
          com.example.data.ai.AiRequest(
            taskType = com.example.model.AiTaskType.WHATSAPP_MESSAGE,
            interestType = InterestType.PRODUITS,
          ),
        state =
          com.example.ui.MainUiState(
            isLoading = false,
            settings = AppSettings(activeBusinessSystem = "Services B2B"),
          ),
      )
    assertTrue(prompt.contains("Services B2B"))
  }
}
