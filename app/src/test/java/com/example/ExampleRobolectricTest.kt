package com.example

import android.content.Context
import android.content.Intent
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.AppDatabase
import com.example.data.local.PreferencesStore
import com.example.data.repository.LocalBusinessRepository
import com.example.model.InterestType
import com.example.model.Member
import com.example.model.MemberStatus
import com.example.util.AppCheckCoordinator
import com.example.util.getAppCheckDiagnosticInfo
import com.google.firebase.FirebaseApp
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {

  private lateinit var context: Context
  private lateinit var db: AppDatabase

  @Before
  fun setUp() {
    context = ApplicationProvider.getApplicationContext()
    db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java).allowMainThreadQueries().build()
    AppCheckCoordinator.resetForTesting()
  }

  @After
  fun tearDown() {
    db.close()
    AppCheckCoordinator.resetForTesting()
  }

  @Test
  fun `read string and firebase resources from context`() {
    assertEquals("Prospect Manager", context.getString(R.string.app_name))
    assertEquals(
      "ai-studio-android-prospect-3d44993e-e4a6-49ef-ae7c-5b914118cf86",
      context.getString(R.string.firestore_database_id),
    )
    assertEquals("com.aistudio.longrichpro.krvmpq", context.packageName)
  }

  @Test
  fun `app check does not fabricate local debug secrets or expose tokens when no intent token is supplied`() {
    if (FirebaseApp.getApps(context).isEmpty()) {
      FirebaseApp.initializeApp(context)
    }
    val app = FirebaseApp.getApps(context).first()
    val prefs =
      context.getSharedPreferences(
        "com.google.firebase.appcheck.debug.store.${app.persistenceKey}",
        Context.MODE_PRIVATE,
      )
    prefs.edit().clear().commit()

    val initialized = AppCheckCoordinator.configureOnce(context, null)
    assertTrue(initialized)
    assertTrue(AppCheckCoordinator.isConfigured())

    // Must never generate or persist a fake local UUID secret.
    val persisted = prefs.getString("com.google.firebase.appcheck.debug.DEBUG_SECRET", null)
    assertEquals(null, persisted)

    val diagnostic = getAppCheckDiagnosticInfo(context)
    assertTrue(diagnostic.isInitialized)
    assertTrue(diagnostic.isDebugBuild)
    assertEquals("com.aistudio.longrichpro.krvmpq", diagnostic.packageName)
    assertEquals("gen-lang-client-0872058054", diagnostic.projectId)
    assertTrue(diagnostic.providerName.contains("DebugAppCheckProviderFactory"))
  }

  @Test
  fun `app check configures once in debug mode and stores explicit ci intent token synchronously`() {
    val intent =
      Intent().apply {
        putExtra("FIREBASE_APPCHECK_DEBUG_TOKEN", "00000000-1111-2222-3333-444444444444")
      }

    val firstInit = AppCheckCoordinator.configureOnce(context, intent)
    assertTrue(firstInit)
    assertTrue(AppCheckCoordinator.isConfigured())

    // Second invocation must be a safe no-op without duplicate initialization errors.
    val secondInit = AppCheckCoordinator.configureOnce(context, null)
    assertTrue(secondInit)

    val app = FirebaseApp.getApps(context).first()
    val prefs =
      context.getSharedPreferences(
        "com.google.firebase.appcheck.debug.store.${app.persistenceKey}",
        Context.MODE_PRIVATE,
      )
    assertEquals(
      "00000000-1111-2222-3333-444444444444",
      prefs.getString("com.google.firebase.appcheck.debug.DEBUG_SECRET", null),
    )

    val diagnostic = getAppCheckDiagnosticInfo(context)
    assertTrue(diagnostic.isInitialized)
    assertEquals("com.aistudio.longrichpro.krvmpq", diagnostic.packageName)
    assertEquals("gen-lang-client-0872058054", diagnostic.projectId)
    assertTrue(diagnostic.providerName.contains("DebugAppCheckProviderFactory"))
  }

  @Test
  fun `prospect persistence and uid scoped pin lock work end to end`() = runBlocking {
    val prefs = PreferencesStore(context)
    val repo = LocalBusinessRepository(database = db, preferencesStore = prefs, cloudGateway = null)

    // Save a new prospect and verify Room persistence + auto follow-up + interaction log
    repo.upsertMember(
      Member(
        name = "Aïcha Koné",
        whatsappPhone = "+2250701020304",
        country = "Côte d'Ivoire",
        status = MemberStatus.NOUVEAU,
        packLevel = "Étudiant",
        registrationDate = System.currentTimeMillis(),
        interestType = InterestType.PRODUITS,
        notes = "Intéressée par la gamme hygiène",
      )
    )

    val savedMembers = repo.members.first()
    assertEquals(1, savedMembers.size)
    assertEquals("Aïcha Koné", savedMembers.first().name)
    assertEquals(1, repo.followUps.first().size)
    assertEquals(1, repo.interactions.first().size)

    // Configure per-UID PIN lock & verify isolation between UIDs
    repo.setPinForUser("uid_alpha", "54321")
    assertTrue(repo.hasPinForUser("uid_alpha").first())
    assertFalse(repo.hasPinForUser("uid_beta").first())
    assertTrue(repo.verifyPinForUser("uid_alpha", "54321"))
    assertFalse(repo.verifyPinForUser("uid_alpha", "99999"))
  }

  @Test
  fun `auth repository validates email password inputs cleanly in french`() = runBlocking {
    if (FirebaseApp.getApps(context).isEmpty()) {
      FirebaseApp.initializeApp(context)
    }
    val authRepo = com.example.data.firebase.AuthRepository(com.google.firebase.auth.FirebaseAuth.getInstance())

    val invalidEmailSignIn = authRepo.signInWithEmail("invalide", "123456")
    assertTrue(invalidEmailSignIn is com.example.data.firebase.EmailAuthOutcome.Error)
    assertTrue(
      (invalidEmailSignIn as com.example.data.firebase.EmailAuthOutcome.Error)
        .message
        .contains("valide", ignoreCase = true)
    )

    val blankPasswordSignIn = authRepo.signInWithEmail("test@example.com", "")
    assertTrue(blankPasswordSignIn is com.example.data.firebase.EmailAuthOutcome.Error)

    val shortPasswordSignUp = authRepo.createAccountWithEmail("test@example.com", "123", "Awa", "Diallo")
    assertTrue(shortPasswordSignUp is com.example.data.firebase.EmailAuthOutcome.Error)
    assertTrue(
      (shortPasswordSignUp as com.example.data.firebase.EmailAuthOutcome.Error)
        .message
        .contains("6 caractères")
    )

    val blankFirstNameSignUp = authRepo.createAccountWithEmail("test@example.com", "123456", "", "Diallo")
    assertTrue(blankFirstNameSignUp is com.example.data.firebase.EmailAuthOutcome.Error)

    val invalidReset = authRepo.sendPasswordResetEmail("bad-email")
    assertTrue(invalidReset.isFailure)
  }

  @Test
  fun `french error mapper translates email password auth error codes`() {
    val cases =
      listOf(
        "ERROR_WRONG_PASSWORD" to "incorrect",
        "ERROR_INVALID_CREDENTIAL" to "incorrect",
        "ERROR_EMAIL_ALREADY_IN_USE" to "existe déjà",
        "ERROR_WEAK_PASSWORD" to "au moins 6",
        "ERROR_USER_NOT_FOUND" to "Aucun compte",
        "ERROR_OPERATION_NOT_ALLOWED" to "disponible",
        "ERROR_INVALID_EMAIL" to "invalide",
      )
    cases.forEach { (code, expectedFragment) ->
      val mapped =
        com.example.data.firebase.toFrenchFirebaseMessage(
          com.google.firebase.auth.FirebaseAuthException(code, "raw")
        )
      assertTrue("Code $code mapped to '$mapped'", mapped.contains(expectedFragment, ignoreCase = true))
    }
  }
}
