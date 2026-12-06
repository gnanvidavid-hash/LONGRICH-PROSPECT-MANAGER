package com.example

import com.example.model.AppSettings
import com.example.model.Member
import com.example.model.MemberStatus
import com.example.model.Sale
import com.example.model.SaleStatus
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
  fun `password hashing verifies valid and rejects invalid`() {
    val salt = PasswordHasher.generateSalt()
    val hash = PasswordHasher.hashPassword("secret123", salt)
    assertTrue(PasswordHasher.verifyPassword("secret123", salt, hash))
    assertFalse(PasswordHasher.verifyPassword("wrong", salt, hash))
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
          status = MemberStatus.ACTIF,
          packLevel = "Gold",
          registrationDate = 1_700_000_000_000L,
        )
      )
    val csv = BusinessCalculations.buildMembersCsv(members)
    assertTrue(csv.contains("Aminata"))
    assertTrue(csv.contains("Gold"))
  }
}
