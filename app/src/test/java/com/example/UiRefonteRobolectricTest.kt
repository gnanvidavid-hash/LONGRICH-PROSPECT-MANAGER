package com.example

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasScrollToNodeAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextInput
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.AppDatabase
import com.example.data.local.PreferencesStore
import com.example.data.repository.LocalBusinessRepository
import com.example.data.repository.PinVerifyResult
import com.example.model.AppSettings
import com.example.model.InterestType
import com.example.model.Member
import com.example.model.MemberStatus
import com.example.model.ThemeMode
import com.example.ui.MainUiState
import com.example.ui.components.SplashScreenContent
import com.example.ui.screens.DashboardScreen
import com.example.ui.screens.PinKeypadSection
import com.example.ui.theme.ProspectManagerTheme
import com.example.util.BusinessSystemStats
import com.example.util.DashboardKpis
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class UiRefonteRobolectricTest {

  @get:Rule val composeTestRule = createComposeRule()

  private lateinit var context: Context
  private lateinit var db: AppDatabase

  @Before
  fun setUp() {
    context = ApplicationProvider.getApplicationContext()
    db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java).allowMainThreadQueries().build()
  }

  @After
  fun tearDown() {
    db.close()
  }

  @Test
  fun `pin supports 4 to 6 digits and enforces brute force lockout throttling`() = runBlocking {
    val prefs = PreferencesStore(context)
    val repo = LocalBusinessRepository(database = db, preferencesStore = prefs, cloudGateway = null)
    val uid = "uid_security_test"

    // 4-digit PIN
    repo.setPinForUser(uid, "2468")
    assertTrue(repo.hasPinForUser(uid).first())
    assertTrue(repo.verifyPinForUser(uid, "2468"))

    // 6-digit PIN
    repo.setPinForUser(uid, "199410")
    assertTrue(repo.verifyPinForUser(uid, "199410"))

    // 5-digit PIN backward compatibility + brute-force lockout after 5 failed attempts
    repo.setPinForUser(uid, "19941")
    val t0 = 1_750_000_000_000L

    repeat(4) { attempt ->
      val res = repo.verifyPinWithProtection(uid, "00000", nowMillis = t0 + attempt * 100L)
      assertTrue("Attempt ${attempt + 1} should return Invalid", res is PinVerifyResult.Invalid)
      assertEquals(4 - attempt, (res as PinVerifyResult.Invalid).attemptsRemaining)
    }

    // 5th failed attempt triggers 30s lockout
    val fifthRes = repo.verifyPinWithProtection(uid, "00000", nowMillis = t0 + 500L)
    assertTrue(fifthRes is PinVerifyResult.LockedOut)
    assertEquals(30L, (fifthRes as PinVerifyResult.LockedOut).remainingSeconds)

    // Even the RIGHT PIN must be blocked during lockout window
    val duringLockout = repo.verifyPinWithProtection(uid, "19941", nowMillis = t0 + 10_000L)
    assertTrue(duringLockout is PinVerifyResult.LockedOut)
    assertTrue((duringLockout as PinVerifyResult.LockedOut).remainingSeconds in 19L..21L)

    // Once 30s passes, valid PIN succeeds and resets failure counter
    val afterCooldown = repo.verifyPinWithProtection(uid, "19941", nowMillis = t0 + 31_000L)
    assertTrue(afterCooldown is PinVerifyResult.Success)
    assertEquals(0L, repo.getPinLockoutRemainingSeconds(uid, nowMillis = t0 + 31_000L))
  }

  @Test(expected = IllegalArgumentException::class)
  fun `pin rejects fewer than 4 digits`() = runBlocking {
    val prefs = PreferencesStore(context)
    val repo = LocalBusinessRepository(database = db, preferencesStore = prefs, cloudGateway = null)
    repo.setPinForUser("uid_short", "123")
  }

  @Test
  fun `pin keypad supports 4 to 6 digits, backspace, submit, and lockout state`() {
    var pinState by mutableStateOf("")
    var submittedPin by mutableStateOf<String?>(null)
    var lockoutSec by mutableStateOf(0L)

    composeTestRule.setContent {
      ProspectManagerTheme(themeMode = ThemeMode.LIGHT) {
        androidx.compose.foundation.layout.Column {
          PinKeypadSection(
            pin = pinState,
            pinVisible = false,
            authError = null,
            lockoutSeconds = lockoutSec,
            onTogglePinVisibility = {},
            onPinChange = { pinState = it },
            onSubmitPin = { submittedPin = it },
          )
        }
      }
    }

    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("pin_key_submit").assertIsNotEnabled()

    // Enter 3 digits -> still disabled
    composeTestRule.onNodeWithTag("pin_key_1").performClick()
    composeTestRule.onNodeWithTag("pin_key_9").performClick()
    composeTestRule.onNodeWithTag("pin_key_9").performClick()
    composeTestRule.waitForIdle()
    assertEquals("199", pinState)
    composeTestRule.onNodeWithTag("pin_key_submit").assertIsNotEnabled()

    // Enter 4th digit -> enabled, then backspace -> disabled, re-enter 4th -> submit works
    composeTestRule.onNodeWithTag("pin_key_4").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("pin_key_submit").assertIsEnabled()

    composeTestRule.onNodeWithTag("pin_key_backspace").performClick()
    composeTestRule.waitForIdle()
    assertEquals("199", pinState)
    composeTestRule.onNodeWithTag("pin_key_submit").assertIsNotEnabled()

    composeTestRule.onNodeWithTag("pin_key_4").performClick()
    composeTestRule.onNodeWithTag("pin_key_submit").performClick()
    composeTestRule.waitForIdle()
    assertEquals("1994", submittedPin)

    // Activate lockout -> banner displayed & keypad disabled
    lockoutSec = 25L
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("pin_lockout_banner").assertIsDisplayed()
    composeTestRule.onNodeWithTag("pin_key_1").assertIsNotEnabled()
    composeTestRule.onNodeWithTag("pin_key_submit").assertIsNotEnabled()
  }

  @Test
  fun `splash screen renders logo container and prospect manager branding`() {
    composeTestRule.setContent {
      ProspectManagerTheme(themeMode = ThemeMode.DARK) {
        SplashScreenContent()
      }
    }

    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("splash_screen_overlay").assertIsDisplayed()
    composeTestRule.onNodeWithTag("splash_logo_container").assertIsDisplayed()
    composeTestRule.onNodeWithTag("splash_brand_title").assertIsDisplayed()
    composeTestRule.onNodeWithText("PROSPECT MANAGER").assertIsDisplayed()
  }

  @Test
  fun `dashboard renders offline banner, systems switcher, quick actions, and opens dialogs`() {
    val sampleMember =
      Member(
        id = 1L,
        name = "Awa Diallo",
        whatsappPhone = "+2250701020304",
        country = "Côte d'Ivoire",
        status = MemberStatus.INTERESSE,
        packLevel = "Standard",
        registrationDate = System.currentTimeMillis(),
        interestType = InterestType.PRODUITS,
        businessSystem = "Immobilier",
      )
    val state =
      MainUiState(
        isLoading = false,
        isProfileLoaded = true,
        isOnline = false,
        hasPin = true,
        settings =
          AppSettings(
            displayName = "David",
            activeBusinessSystem = "Immobilier",
            businessSystems = listOf("Immobilier", "Longrich", "Commerce"),
          ),
        members = listOf(sampleMember),
        dashboardKpis =
          DashboardKpis(
            monthlySalesAmount = 250_000L,
            monthlyCommissions = 40_000L,
            monthlyCashback = 12_000L,
            monthlyNewRecruits = 3,
            activeMembersCount = 12,
            dueTodayOrOverdueCount = 2,
            totalProspectsCount = 18,
            newProspectsCount = 5,
            contactedProspectsCount = 6,
            interestedProspectsCount = 4,
            convertedClientsTotalCount = 3,
            systemBreakdown =
              listOf(
                BusinessSystemStats(
                  systemName = "Immobilier",
                  totalProspects = 10,
                  newCount = 3,
                  contactedCount = 3,
                  interestedCount = 2,
                  convertedClientsCount = 2,
                  pendingFollowUpsCount = 1,
                ),
                BusinessSystemStats(
                  systemName = "Longrich",
                  totalProspects = 8,
                  newCount = 2,
                  contactedCount = 3,
                  interestedCount = 2,
                  convertedClientsCount = 1,
                  pendingFollowUpsCount = 1,
                ),
              ),
          ),
      )

    var savedNoteSummary = ""
    var searchTriggered = false
    var reportsTriggered = false

    composeTestRule.setContent {
      ProspectManagerTheme(themeMode = ThemeMode.LIGHT) {
        DashboardScreen(
          uiState = state,
          onToggleTheme = {},
          onLock = {},
          onSignOut = {},
          onSyncCloudNow = {},
          onRefreshEmailVerification = {},
          onResendVerificationEmail = {},
          onSendPasswordReset = {},
          onSetupOrChangePin = { _, _ -> },
          onDisablePin = {},
          onOpenAdmin = {},
          onOpenSettings = {},
          onOpenFollowUps = {},
          onOpenSales = {},
          onOpenAiAssistant = {},
          onOpenReports = { reportsTriggered = true },
          onMarkFollowUpDone = {},
          onAddInteraction = { _, _, summary, _ -> savedNoteSummary = summary },
          onOpenSearchProspects = { searchTriggered = true },
        )
      }
    }

    composeTestRule.waitForIdle()

    // Offline banner & multi-system quick selector strip visible at top
    composeTestRule.onNodeWithTag("dashboard_offline_banner").assertIsDisplayed()
    composeTestRule.onNodeWithTag("dashboard_systems_strip").assertIsDisplayed()

    // Scroll to Quick Actions & test shortcuts
    composeTestRule.onNode(hasScrollToNodeAction()).performScrollToNode(hasTestTag("dashboard_quick_actions_section"))
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("quick_action_new_prospect").assertIsDisplayed()
    composeTestRule.onNodeWithTag("quick_action_call").assertIsDisplayed()
    composeTestRule.onNodeWithTag("quick_action_whatsapp").assertIsDisplayed()
    composeTestRule.onNodeWithTag("quick_action_add_note").assertIsDisplayed()
    composeTestRule.onNodeWithTag("quick_action_followup").assertIsDisplayed()
    composeTestRule.onNodeWithTag("quick_action_search").assertIsDisplayed()
    composeTestRule.onNodeWithTag("quick_action_stats").assertIsDisplayed()
    composeTestRule.onNodeWithTag("quick_action_sale").assertIsDisplayed()

    // Search & Stats triggers
    composeTestRule.onNodeWithTag("quick_action_search").performClick()
    composeTestRule.onNodeWithTag("quick_action_stats").performClick()
    composeTestRule.waitForIdle()
    assertTrue(searchTriggered)
    assertTrue(reportsTriggered)

    // Quick Note dialog workflow
    composeTestRule.onNodeWithTag("quick_action_add_note").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("quick_note_text_input").performTextInput("Rappel confirmé pour demain 10h")
    composeTestRule.onNodeWithTag("quick_note_save_btn").performClick()
    composeTestRule.waitForIdle()
    assertEquals("Rappel confirmé pour demain 10h", savedNoteSummary)

    // Scroll to Pipeline & System Breakdown
    composeTestRule.onNode(hasScrollToNodeAction()).performScrollToNode(hasTestTag("dashboard_systems_header"))
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("dashboard_systems_header").assertIsDisplayed()
  }
}
