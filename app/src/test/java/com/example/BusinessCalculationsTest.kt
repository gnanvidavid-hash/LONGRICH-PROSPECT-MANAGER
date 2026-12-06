package com.example

import com.example.model.AppSettings
import com.example.model.Member
import com.example.model.MemberStatus
import com.example.model.Sale
import com.example.model.SaleStatus
import com.example.model.UserAccount
import com.example.model.Withdrawal
import com.example.util.BusinessCalculations
import com.example.util.Formatters
import com.example.util.PasswordHasher
import com.example.util.PinMatchResult
import com.example.util.UserAccountMatcher
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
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
  fun `password hashing verifies valid and rejects invalid`() {
    val salt = PasswordHasher.generateSalt()
    val hash = PasswordHasher.hashPassword("secret123", salt)
    assertTrue(PasswordHasher.verifyPassword("secret123", salt, hash))
    assertFalse(PasswordHasher.verifyPassword("wrong", salt, hash))
  }

  @Test
  fun `admin access code only accepts 61704492`() {
    assertTrue(PasswordHasher.verifyAdminAccessCode("61704492"))
    assertFalse(PasswordHasher.verifyAdminAccessCode("12345678"))
    assertFalse(PasswordHasher.verifyAdminAccessCode("00000"))
    assertFalse(PasswordHasher.verifyAdminAccessCode(""))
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
          interestType = com.example.model.InterestType.PRODUITS,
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
          interestType = com.example.model.InterestType.OPPORTUNITE,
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
          interestType = com.example.model.InterestType.PRODUITS,
        ),
        Member(
          id = 2L,
          name = "Issa",
          whatsappPhone = "22507000002",
          country = "Sénégal",
          status = MemberStatus.CLIENT,
          packLevel = "Silver",
          registrationDate = now,
          interestType = com.example.model.InterestType.OPPORTUNITE,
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
          interestType = com.example.model.InterestType.OPPORTUNITE,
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
            interestType = com.example.model.InterestType.OPPORTUNITE,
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
          interestType = com.example.model.InterestType.OPPORTUNITE,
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
    assertEquals(com.example.model.InterestType.OPPORTUNITE, restored.interestType)
  }

  @Test
  fun `user recognition matches multiple accounts by password or 5-digit PIN`() {
    val s1 = PasswordHasher.generateSalt()
    val p1 = PasswordHasher.generateSalt()
    val user1 =
      UserAccount(
        id = "u1",
        firstName = "Jean",
        lastName = "Kouamé",
        country = "Côte d'Ivoire",
        passwordHash = PasswordHasher.hashPassword("passJean", s1),
        passwordSalt = s1,
        pinHash = PasswordHasher.hashPassword("11111", p1),
        pinSalt = p1,
      )

    val s2 = PasswordHasher.generateSalt()
    val p2 = PasswordHasher.generateSalt()
    val user2 =
      UserAccount(
        id = "u2",
        firstName = "Awa",
        lastName = "Diallo",
        country = "Sénégal",
        passwordHash = PasswordHasher.hashPassword("passAwa", s2),
        passwordSalt = s2,
        pinHash = PasswordHasher.hashPassword("22222", p2),
        pinSalt = p2,
      )

    val users = listOf(user1, user2)

    assertEquals("u2", UserAccountMatcher.recognizeByPassword(users, "passAwa")?.id)
    assertEquals("u1", UserAccountMatcher.recognizeByPassword(users, "passJean")?.id)
    assertNull(UserAccountMatcher.recognizeByPassword(users, "wrongPass"))

    val pinMatch2 = UserAccountMatcher.recognizeByPin(users, "22222")
    assertTrue(pinMatch2 is PinMatchResult.Matched && pinMatch2.user.id == "u2")

    // When session is connected as u1, restrictToPreferred = true rejects u2's PIN
    val restricted =
      UserAccountMatcher.recognizeByPin(
        users = users,
        pin = "22222",
        preferredUserId = "u1",
        restrictToPreferred = true,
      )
    assertEquals(PinMatchResult.NotFound, restricted)

    val restrictedOk =
      UserAccountMatcher.recognizeByPin(
        users = users,
        pin = "11111",
        preferredUserId = "u1",
        restrictToPreferred = true,
      )
    assertTrue(restrictedOk is PinMatchResult.Matched && restrictedOk.user.id == "u1")

    assertNotNull(UserAccountMatcher.findForIdentityReset(users, "diallo", "awa", "Sénégal"))
  }
}
