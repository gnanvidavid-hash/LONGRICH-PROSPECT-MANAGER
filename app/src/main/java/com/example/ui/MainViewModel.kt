package com.example.ui

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.data.ai.AiAssistantUiState
import com.example.data.ai.AiRepository
import com.example.data.ai.AiRequest
import com.example.data.ai.FirebaseAiRepository
import com.example.data.firebase.AuthRepository
import com.example.data.firebase.FirestoreCloudGateway
import com.example.data.firebase.toFrenchFirebaseMessage
import com.example.data.local.AppDatabase
import com.example.data.local.PreferencesStore
import com.example.data.repository.BusinessDataSource
import com.example.data.repository.LocalBusinessRepository
import com.example.data.repository.PinVerifyResult
import com.example.model.ActivityLog
import com.example.model.AppSettings
import com.example.model.Client
import com.example.model.FollowUp
import com.example.model.InteractionChannel
import com.example.model.InterestType
import com.example.model.Member
import com.example.model.MemberInteraction
import com.example.model.MemberStatus
import com.example.model.MembershipPack
import com.example.model.MessageTemplate
import com.example.model.Product
import com.example.model.ReminderReason
import com.example.model.Sale
import com.example.model.ThemeMode
import com.example.model.UserProfile
import com.example.model.UserRole
import com.example.model.Withdrawal
import com.example.util.BusinessCalculations
import com.example.util.CommercialReport
import com.example.util.DashboardKpis
import com.example.util.DuplicateGroup
import com.example.util.NetworkMonitor
import com.example.util.WalletSummary
import com.example.util.verifyAppCheckToken
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class MainUiState(
  val isLoading: Boolean = true,
  val isProfileLoaded: Boolean = false,
  val currentUid: String = "",
  val userProfile: UserProfile? = null,
  val profileError: String? = null,
  val isAdminUser: Boolean = false,
  val isAccountDisabled: Boolean = false,
  val isEmailVerified: Boolean = true,
  val needsCountryOnboarding: Boolean = false,
  val hasPin: Boolean = false,
  val isPinLocked: Boolean = false,
  val isOnline: Boolean = true,
  val isSyncingCloud: Boolean = false,
  val cloudSyncStatus: String? = null,
  val adminUsers: List<UserProfile> = emptyList(),
  val adminUsersError: String? = null,
  val settings: AppSettings = AppSettings(),
  val countries: List<String> = emptyList(),
  val packs: List<MembershipPack> = emptyList(),
  val categories: List<String> = emptyList(),
  val templates: List<MessageTemplate> = emptyList(),
  val members: List<Member> = emptyList(),
  val clients: List<Client> = emptyList(),
  val interactions: List<MemberInteraction> = emptyList(),
  val duplicateGroups: List<DuplicateGroup> = emptyList(),
  val inactiveProspects: List<Member> = emptyList(),
  val products: List<Product> = emptyList(),
  val sales: List<Sale> = emptyList(),
  val withdrawals: List<Withdrawal> = emptyList(),
  val followUps: List<FollowUp> = emptyList(),
  val activityLogs: List<ActivityLog> = emptyList(),
  val dashboardKpis: DashboardKpis = DashboardKpis(0L, 0L, 0L, 0, 0, 0),
  val dailyReport: CommercialReport =
    BusinessCalculations.computeDailyReport(emptyList(), emptyList(), emptyList(), emptyList()),
  val monthlyReport: CommercialReport =
    BusinessCalculations.computeMonthlyReport(emptyList(), emptyList(), emptyList(), emptyList()),
  val walletSummary: WalletSummary = WalletSummary(0L, 0L, 0L, 0L),
)

sealed interface UiEvent {
  data class ShowMessage(val message: String, val isError: Boolean = false) : UiEvent
}

@OptIn(ExperimentalCoroutinesApi::class)
class MainViewModel(
  private val currentUserId: String,
  private val appContext: Context,
  private val repository: BusinessDataSource,
  private val cloudGateway: FirestoreCloudGateway,
  private val authRepository: AuthRepository,
  private val aiRepository: AiRepository,
  lockOnStartIfPinConfigured: Boolean = false,
) : ViewModel() {

  companion object {
    const val AUTO_LOCK_TIMEOUT_MS = 5 * 60 * 1000L

    fun factory(
      currentUserId: String,
      appContext: Context,
      firestoreDb: FirebaseFirestore,
      auth: FirebaseAuth,
      authRepository: AuthRepository,
      lockOnStartIfPinConfigured: Boolean = false,
    ): ViewModelProvider.Factory = viewModelFactory {
      initializer {
        val context = appContext.applicationContext
        val cloudGateway = FirestoreCloudGateway(db = firestoreDb, auth = auth)
        val repository =
          LocalBusinessRepository(
            database = AppDatabase.getInstance(context),
            preferencesStore = PreferencesStore(context),
            cloudGateway = cloudGateway,
          )
        MainViewModel(
          currentUserId = currentUserId,
          appContext = context,
          repository = repository,
          cloudGateway = cloudGateway,
          authRepository = authRepository,
          aiRepository = FirebaseAiRepository(context),
          lockOnStartIfPinConfigured = lockOnStartIfPinConfigured,
        )
      }
    }
  }

  private var aiJob: Job? = null
  private var lockoutCountdownJob: Job? = null
  private val _aiState = MutableStateFlow<AiAssistantUiState>(AiAssistantUiState.Idle)
  val aiState: StateFlow<AiAssistantUiState> = _aiState.asStateFlow()

  private val _pinError = MutableStateFlow<String?>(null)
  val pinError: StateFlow<String?> = _pinError.asStateFlow()

  private val _pinLockoutSeconds = MutableStateFlow(0L)
  val pinLockoutSeconds: StateFlow<Long> = _pinLockoutSeconds.asStateFlow()

  private val _focusProspectSearchSignal = MutableStateFlow(0)
  val focusProspectSearchSignal: StateFlow<Int> = _focusProspectSearchSignal.asStateFlow()

  private val _openAddFollowUpSignal = MutableStateFlow(0)
  val openAddFollowUpSignal: StateFlow<Int> = _openAddFollowUpSignal.asStateFlow()

  private val _openReportsSignal = MutableStateFlow(0)
  val openReportsSignal: StateFlow<Int> = _openReportsSignal.asStateFlow()

  private val _onboardingError = MutableStateFlow<String?>(null)
  val onboardingError: StateFlow<String?> = _onboardingError.asStateFlow()

  private val _isSavingOnboarding = MutableStateFlow(false)
  val isSavingOnboarding: StateFlow<Boolean> = _isSavingOnboarding.asStateFlow()

  private val _isSyncingCloud = MutableStateFlow(false)
  private val _cloudSyncStatus = MutableStateFlow<String?>(null)

  private val _appCheckTestStatus = MutableStateFlow<String?>(null)
  val appCheckTestStatus: StateFlow<String?> = _appCheckTestStatus.asStateFlow()

  private val _emailVerifiedOverride = MutableStateFlow<Boolean?>(null)
  private val _isInitializingPinLock = MutableStateFlow(lockOnStartIfPinConfigured)

  private val _events = MutableSharedFlow<UiEvent>()
  val events: SharedFlow<UiEvent> = _events.asSharedFlow()

  private val isOnlineFlow: StateFlow<Boolean> =
    NetworkMonitor.observeIsOnline(appContext)
      .stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = NetworkMonitor.isCurrentlyOnline(appContext),
      )

  @Volatile private var lastActivityMillis: Long = System.currentTimeMillis()
  @Volatile private var initialCloudSyncStarted = false
  @Volatile private var primaryAdminSyncAttempted = false

  init {
    if (lockOnStartIfPinConfigured) {
      viewModelScope.launch {
        try {
          if (repository.hasPinForUser(currentUserId).first()) {
            repository.setAppLocked(true)
            val remaining = repository.getPinLockoutRemainingSeconds(currentUserId)
            if (remaining > 0L) {
              startPinLockoutCountdown(remaining)
            }
          }
        } finally {
          _isInitializingPinLock.value = false
        }
      }
    }
    val currentEmail = authRepository.currentUser()?.email?.trim()
    if (currentEmail.equals(FirestoreCloudGateway.PRIMARY_ADMIN_EMAIL, ignoreCase = true)) {
      viewModelScope.launch {
        val verified = authRepository.reloadEmailVerificationStatus()
        _emailVerifiedOverride.value = verified
      }
    }
  }

  private val profileFlow: StateFlow<Result<UserProfile?>?> =
    cloudGateway
      .observeUserProfile(currentUserId)
      .stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = null,
      )

  private val adminUsersFlow: Flow<Result<List<UserProfile>>> =
    profileFlow.flatMapLatest { profileRes ->
      val profile = profileRes?.getOrNull()
      if (profile != null && profile.isAdmin) {
        cloudGateway.observeAllUsersForAdmin()
      } else {
        flowOf(Result.success(emptyList()))
      }
    }

  private data class AccountMeta(
    val profileRes: Result<UserProfile?>?,
    val hasPin: Boolean,
    val isPinLocked: Boolean,
    val isSyncing: Boolean,
    val syncStatus: String?,
    val adminUsersRes: Result<List<UserProfile>>,
    val emailVerifiedOverride: Boolean?,
    val isInitializingPinLock: Boolean = false,
    val isOnline: Boolean = true,
  )

  private val accountMetaFlow =
    combine(
      profileFlow,
      repository.hasPinForUser(currentUserId),
      repository.isPinLocked,
      _isSyncingCloud,
      _cloudSyncStatus,
    ) { profileRes, hasPin, isPinLocked, isSyncing, syncStatus ->
      AccountMeta(
        profileRes = profileRes,
        hasPin = hasPin,
        isPinLocked = isPinLocked,
        isSyncing = isSyncing,
        syncStatus = syncStatus,
        adminUsersRes = Result.success(emptyList()),
        emailVerifiedOverride = null,
      )
    }
      .combine(adminUsersFlow) { base, adminRes -> base.copy(adminUsersRes = adminRes) }
      .combine(_emailVerifiedOverride) { base, verifiedOverride ->
        base.copy(emailVerifiedOverride = verifiedOverride)
      }
      .combine(_isInitializingPinLock) { base, initializingPin ->
        base.copy(isInitializingPinLock = initializingPin)
      }
      .combine(isOnlineFlow) { base, online ->
        base.copy(isOnline = online)
      }

  private data class CoreConfig(
    val settings: AppSettings,
    val countries: List<String>,
    val packs: List<MembershipPack>,
    val categories: List<String>,
    val templates: List<MessageTemplate>,
  )

  private data class CoreData(
    val members: List<Member>,
    val clients: List<Client>,
    val interactions: List<MemberInteraction>,
    val products: List<Product>,
    val sales: List<Sale>,
    val withdrawals: List<Withdrawal>,
    val followUps: List<FollowUp>,
    val activityLogs: List<ActivityLog>,
  )

  private val configFlow =
    combine(
      repository.settings,
      repository.countries,
      repository.packs,
      repository.categories,
      repository.templates,
    ) { settings, countries, packs, categories, templates ->
      CoreConfig(
        settings = settings,
        countries = countries,
        packs = packs,
        categories = categories,
        templates = templates,
      )
    }

  private val dataFlow =
    combine(
      repository.members,
      repository.products,
      repository.sales,
      repository.withdrawals,
      repository.followUps,
    ) { members, products, sales, withdrawals, followUps ->
      CoreData(
        members = members,
        clients = emptyList(),
        interactions = emptyList(),
        products = products,
        sales = sales,
        withdrawals = withdrawals,
        followUps = followUps,
        activityLogs = emptyList(),
      )
    }
      .combine(repository.clients) { data, clients -> data.copy(clients = clients) }
      .combine(repository.interactions) { data, interactions ->
        data.copy(interactions = interactions)
      }
      .combine(repository.activityLogs) { data, logs -> data.copy(activityLogs = logs) }

  val uiState: StateFlow<MainUiState> =
    combine(accountMetaFlow, configFlow, dataFlow) { meta, cfg, data ->
      val profileLoaded = meta.profileRes != null
      val profile = meta.profileRes?.getOrNull()
      val profileErr = meta.profileRes?.exceptionOrNull()?.let { toFrenchFirebaseMessage(it) }

      if (profile != null && profile.active && profile.country.isNotBlank() && !initialCloudSyncStarted) {
        initialCloudSyncStarted = true
        launchInitialCloudSync(profile.country, profile.displayName, profile.businessSystem)
      }

      val now = System.currentTimeMillis()
      val duplicateGroups = BusinessCalculations.findDuplicateMemberGroups(data.members)
      val kpis =
        BusinessCalculations.computeDashboardKpis(
          members = data.members,
          clients = data.clients,
          sales = data.sales,
          followUps = data.followUps,
          nowMillis = now,
        )
      val inactiveProspects =
        BusinessCalculations.findInactiveProspects(
          members = data.members,
          sales = data.sales,
          followUps = data.followUps,
          nowMillis = now,
        )
      val dailyReport =
        BusinessCalculations.computeDailyReport(
          members = data.members,
          clients = data.clients,
          sales = data.sales,
          followUps = data.followUps,
          nowMillis = now,
        )
      val monthlyReport =
        BusinessCalculations.computeMonthlyReport(
          members = data.members,
          clients = data.clients,
          sales = data.sales,
          followUps = data.followUps,
          nowMillis = now,
        )
      val wallet =
        BusinessCalculations.computeWalletSummary(
          sales = data.sales,
          withdrawals = data.withdrawals,
        )
      val needsOnboarding =
        profileLoaded &&
          profileErr == null &&
          (profile == null || profile.country.isBlank())

      val resolvedEmailVerified =
        meta.emailVerifiedOverride
          ?: profile?.isEmailVerified
          ?: authRepository.currentUser()?.isEmailVerified
          ?: true

      val effectiveEmail =
        (profile?.email?.takeIf { it.isNotBlank() } ?: authRepository.currentUser()?.email.orEmpty())
          .trim()
      if (
        profile != null &&
          profile.active &&
          profile.role != UserRole.ADMIN &&
          resolvedEmailVerified &&
          !primaryAdminSyncAttempted &&
          effectiveEmail.equals(FirestoreCloudGateway.PRIMARY_ADMIN_EMAIL, ignoreCase = true)
      ) {
        primaryAdminSyncAttempted = true
        viewModelScope.launch { cloudGateway.syncPrimaryAdminRoleIfVerified() }
      }

      MainUiState(
        isLoading = !profileLoaded || meta.isInitializingPinLock,
        isProfileLoaded = profileLoaded && !meta.isInitializingPinLock,
        currentUid = currentUserId,
        userProfile = profile?.copy(isEmailVerified = resolvedEmailVerified),
        profileError = profileErr,
        isAdminUser = profile?.isAdmin == true,
        isAccountDisabled = profile != null && !profile.active,
        isEmailVerified = resolvedEmailVerified,
        needsCountryOnboarding = needsOnboarding,
        hasPin = meta.hasPin,
        isPinLocked = meta.isPinLocked && meta.hasPin,
        isOnline = meta.isOnline,
        isSyncingCloud = meta.isSyncing,
        cloudSyncStatus = meta.syncStatus,
        adminUsers = meta.adminUsersRes.getOrElse { emptyList() },
        adminUsersError =
          meta.adminUsersRes.exceptionOrNull()?.let { toFrenchFirebaseMessage(it) },
        settings = cfg.settings,
        countries = cfg.countries,
        packs = cfg.packs,
        categories = cfg.categories,
        templates = cfg.templates,
        members = data.members,
        clients = data.clients,
        interactions = data.interactions,
        duplicateGroups = duplicateGroups,
        inactiveProspects = inactiveProspects,
        products = data.products,
        sales = data.sales,
        withdrawals = data.withdrawals,
        followUps = data.followUps,
        activityLogs = data.activityLogs,
        dashboardKpis = kpis,
        dailyReport = dailyReport,
        monthlyReport = monthlyReport,
        walletSummary = wallet,
      )
    }.stateIn(
      scope = viewModelScope,
      started = SharingStarted.WhileSubscribed(5_000),
      initialValue = MainUiState(isLoading = true, currentUid = currentUserId),
    )

  private fun launchInitialCloudSync(
    country: String,
    displayName: String,
    businessSystem: String = "",
  ) {
    viewModelScope.launch {
      _isSyncingCloud.value = true
      val res = repository.syncWithCloudForUser(currentUserId, country, displayName, businessSystem)
      _isSyncingCloud.value = false
      _cloudSyncStatus.value =
        res.fold(
          onSuccess = { "Données synchronisées" },
          onFailure = { toFrenchFirebaseMessage(it) },
        )
    }
  }

  fun syncCloudNow() {
    val profile = uiState.value.userProfile ?: return
    viewModelScope.launch {
      _isSyncingCloud.value = true
      val res =
        repository.syncWithCloudForUser(
          currentUserId,
          profile.country,
          profile.displayName,
          profile.businessSystem,
        )
      _isSyncingCloud.value = false
      res.fold(
        onSuccess = {
          _cloudSyncStatus.value = "Données synchronisées"
          _events.emit(UiEvent.ShowMessage("Vos données ont été synchronisées avec succès."))
        },
        onFailure = { err ->
          val msg = toFrenchFirebaseMessage(err)
          _cloudSyncStatus.value = msg
          _events.emit(UiEvent.ShowMessage(msg, isError = true))
        },
      )
    }
  }

  fun updateAccountIdentity(
    country: String,
    firstName: String,
    lastName: String,
    businessSystem: String = uiState.value.settings.activeBusinessSystem,
  ) {
    val cleanCountry = country.trim()
    val cleanFirst = firstName.trim()
    val cleanLast = lastName.trim()
    val cleanSystem = businessSystem.trim().take(80)
    if (cleanCountry.isBlank()) {
      viewModelScope.launch {
        _events.emit(UiEvent.ShowMessage("Veuillez saisir votre pays d'activité.", isError = true))
      }
      return
    }
    if (cleanFirst.isBlank()) {
      viewModelScope.launch {
        _events.emit(UiEvent.ShowMessage("Veuillez saisir votre prénom.", isError = true))
      }
      return
    }
    viewModelScope.launch {
      val display = listOf(cleanFirst, cleanLast).filter { it.isNotEmpty() }.joinToString(" ")
      val res =
        cloudGateway.updateOwnCountryAndIdentity(
          country = cleanCountry,
          firstName = cleanFirst,
          lastName = cleanLast,
          displayName = display,
          businessSystem = cleanSystem,
        )
      res.fold(
        onSuccess = {
          val current = uiState.value.settings
          val nextSystems =
            if (cleanSystem.isNotEmpty() && current.businessSystems.none { it.equals(cleanSystem, ignoreCase = true) }) {
              (listOf(cleanSystem) + current.businessSystems).distinctBy { it.lowercase() }.take(40)
            } else {
              current.businessSystems
            }
          val updatedSettings =
            current.copy(
              displayName = display,
              userCountry = cleanCountry,
              activeBusinessSystem = cleanSystem,
              businessSystems = nextSystems,
            )
          repository.updateSettings(updatedSettings, "Informations du compte mises à jour")
          _events.emit(UiEvent.ShowMessage("Vos informations ont été mises à jour."))
        },
        onFailure = { err ->
          _events.emit(UiEvent.ShowMessage(toFrenchFirebaseMessage(err), isError = true))
        },
      )
    }
  }

  fun completeCountryOnboarding(
    country: String,
    firstName: String,
    lastName: String,
    businessSystem: String = "",
  ) {
    val cleanCountry = country.trim()
    val cleanFirst = firstName.trim()
    val cleanLast = lastName.trim()
    val cleanSystem = businessSystem.trim().take(80)
    if (cleanCountry.isBlank()) {
      _onboardingError.value = "Veuillez écrire le nom de votre pays pour continuer."
      return
    }
    if (cleanFirst.isBlank()) {
      _onboardingError.value = "Veuillez saisir votre prénom."
      return
    }
    viewModelScope.launch {
      _isSavingOnboarding.value = true
      _onboardingError.value = null
      val current = uiState.value.userProfile
      val res =
        if (current == null) {
          cloudGateway.createUserProfile(
            country = cleanCountry,
            firstName = cleanFirst,
            lastName = cleanLast,
            businessSystem = cleanSystem,
          ).map { Unit }
        } else {
          val display = listOf(cleanFirst, cleanLast).filter { it.isNotEmpty() }.joinToString(" ")
          cloudGateway.updateOwnCountryAndIdentity(
            country = cleanCountry,
            firstName = cleanFirst,
            lastName = cleanLast,
            displayName = display,
            businessSystem = cleanSystem.ifBlank { null },
          )
        }
      _isSavingOnboarding.value = false
      res.fold(
        onSuccess = {
          val display = listOf(cleanFirst, cleanLast).filter { it.isNotEmpty() }.joinToString(" ")
          initialCloudSyncStarted = true
          launchInitialCloudSync(cleanCountry, display, cleanSystem)
          _events.emit(UiEvent.ShowMessage("Profil enregistré. Bienvenue $cleanFirst !"))
        },
        onFailure = { err ->
          _onboardingError.value = toFrenchFirebaseMessage(err)
        },
      )
    }
  }

  fun clearOnboardingError() {
    _onboardingError.value = null
  }

  fun triggerProspectSearchFocus() {
    _focusProspectSearchSignal.value += 1
  }

  fun triggerOpenAddFollowUp() {
    _openAddFollowUpSignal.value += 1
  }

  fun triggerOpenReports() {
    _openReportsSignal.value += 1
  }

  fun clearPinError() {
    _pinError.value = null
  }

  fun recordUserActivity() {
    lastActivityMillis = System.currentTimeMillis()
  }

  fun checkAutoLockTimeout() {
    val state = uiState.value
    if (!state.hasPin || state.isPinLocked || state.needsCountryOnboarding || state.isAccountDisabled) {
      return
    }
    val elapsed = System.currentTimeMillis() - lastActivityMillis
    if (elapsed >= AUTO_LOCK_TIMEOUT_MS) {
      viewModelScope.launch {
        repository.setAppLocked(true)
        _events.emit(
          UiEvent.ShowMessage("Application verrouillée par code PIN après 5 minutes d'inactivité.")
        )
      }
    }
  }

  fun lockApp() {
    if (!uiState.value.hasPin) {
      viewModelScope.launch {
        _events.emit(
          UiEvent.ShowMessage(
            "Configurez un code PIN (4 à 6 chiffres) dans Paramètres > Sécurité du compte pour verrouiller l'application."
          )
        )
      }
      return
    }
    viewModelScope.launch {
      val remaining = repository.getPinLockoutRemainingSeconds(currentUserId)
      if (remaining > 0L) {
        startPinLockoutCountdown(remaining)
      }
      repository.setAppLocked(true)
    }
  }

  private fun startPinLockoutCountdown(initialSeconds: Long) {
    lockoutCountdownJob?.cancel()
    _pinLockoutSeconds.value = initialSeconds
    lockoutCountdownJob =
      viewModelScope.launch {
        var remaining = initialSeconds
        while (remaining > 0L) {
          _pinError.value = "Trop de tentatives incorrectes. Patientez ${remaining}s."
          delay(1_000L)
          remaining--
          _pinLockoutSeconds.value = remaining
        }
        _pinError.value = null
      }
  }

  fun unlockWithPin(pin: String) {
    if (_pinLockoutSeconds.value > 0L) {
      _pinError.value = "Patientez ${_pinLockoutSeconds.value}s avant de réessayer."
      return
    }
    if (pin.length !in 4..6 || !pin.all { it.isDigit() }) {
      _pinError.value = "Saisissez votre code PIN de 4 à 6 chiffres."
      return
    }
    viewModelScope.launch {
      when (val result = repository.verifyPinWithProtection(currentUserId, pin)) {
        is PinVerifyResult.Success -> {
          lockoutCountdownJob?.cancel()
          _pinLockoutSeconds.value = 0L
          lastActivityMillis = System.currentTimeMillis()
          _pinError.value = null
          repository.setAppLocked(false)
        }
        is PinVerifyResult.Invalid -> {
          _pinError.value = result.message
        }
        is PinVerifyResult.LockedOut -> {
          startPinLockoutCountdown(result.remainingSeconds)
        }
      }
    }
  }

  fun setupOrChangePin(newPin: String, confirmPin: String) {
    if (newPin.length !in 4..6 || !newPin.all { it.isDigit() }) {
      viewModelScope.launch {
        _events.emit(
          UiEvent.ShowMessage("Le code PIN doit contenir entre 4 et 6 chiffres.", isError = true)
        )
      }
      return
    }
    if (newPin != confirmPin) {
      viewModelScope.launch {
        _events.emit(
          UiEvent.ShowMessage("Les deux codes PIN ne correspondent pas.", isError = true)
        )
      }
      return
    }
    viewModelScope.launch {
      repository.setPinForUser(currentUserId, newPin)
      lockoutCountdownJob?.cancel()
      _pinLockoutSeconds.value = 0L
      _pinError.value = null
      _events.emit(UiEvent.ShowMessage("Code PIN (${newPin.length} chiffres) enregistré."))
    }
  }

  fun disablePin() {
    viewModelScope.launch {
      lockoutCountdownJob?.cancel()
      _pinLockoutSeconds.value = 0L
      _pinError.value = null
      repository.clearPinForUser(currentUserId)
      _events.emit(UiEvent.ShowMessage("Code PIN désactivé."))
    }
  }

  fun refreshEmailVerification() {
    viewModelScope.launch {
      val verified = authRepository.reloadEmailVerificationStatus()
      _emailVerifiedOverride.value = verified
      val isPrimaryEmail =
        authRepository
          .currentUser()
          ?.email
          ?.trim()
          .equals(FirestoreCloudGateway.PRIMARY_ADMIN_EMAIL, ignoreCase = true)
      val promotedAdmin =
        if (verified && isPrimaryEmail && uiState.value.userProfile?.role != UserRole.ADMIN) {
          cloudGateway.syncPrimaryAdminRoleIfVerified().getOrDefault(false)
        } else {
          false
        }
      _events.emit(
        UiEvent.ShowMessage(
          when {
            promotedAdmin ->
              "Adresse e-mail vérifiée et accès administrateur activé !"
            verified -> "Adresse e-mail vérifiée avec succès !"
            else ->
              "Adresse e-mail non encore vérifiée. Cliquez sur le lien reçu par e-mail puis actualisez."
          },
          isError = !verified,
        )
      )
    }
  }

  fun resendVerificationEmail() {
    viewModelScope.launch {
      val email = uiState.value.userProfile?.email ?: authRepository.currentUser()?.email.orEmpty()
      val res = authRepository.sendEmailVerification()
      res.fold(
        onSuccess = {
          _events.emit(
            UiEvent.ShowMessage(
              "E-mail de vérification envoyé à ${email.ifBlank { "votre adresse" }} (vérifiez aussi vos spams)."
            )
          )
        },
        onFailure = { err ->
          _events.emit(UiEvent.ShowMessage(toFrenchFirebaseMessage(err), isError = true))
        },
      )
    }
  }

  fun sendCurrentUserPasswordReset() {
    val email =
      (uiState.value.userProfile?.email ?: authRepository.currentUser()?.email.orEmpty()).trim()
    if (email.isBlank()) {
      viewModelScope.launch {
        _events.emit(UiEvent.ShowMessage("Aucune adresse e-mail associée à ce compte.", isError = true))
      }
      return
    }
    viewModelScope.launch {
      val res = authRepository.sendPasswordResetEmail(email)
      res.fold(
        onSuccess = {
          _events.emit(
            UiEvent.ShowMessage("E-mail de réinitialisation du mot de passe envoyé à $email.")
          )
        },
        onFailure = { err ->
          _events.emit(UiEvent.ShowMessage(toFrenchFirebaseMessage(err), isError = true))
        },
      )
    }
  }

  fun signOut(context: Context) {
    viewModelScope.launch {
      withContext(NonCancellable) {
        repository.clearWorkspaceOnSignOut()
        authRepository.signOut(context)
      }
    }
  }

  fun toggleUserAccountActive(target: UserProfile) {
    if (target.uid == currentUserId) {
      viewModelScope.launch {
        _events.emit(
          UiEvent.ShowMessage("Vous ne pouvez pas désactiver votre propre compte administrateur.", isError = true)
        )
      }
      return
    }
    viewModelScope.launch {
      val nextActive = !target.active
      val res = cloudGateway.setUserAccountActive(target.uid, nextActive)
      res.fold(
        onSuccess = {
          _events.emit(
            UiEvent.ShowMessage(
              if (nextActive) "Compte de ${target.displayName} activé."
              else "Compte de ${target.displayName} désactivé."
            )
          )
        },
        onFailure = { err ->
          _events.emit(UiEvent.ShowMessage(toFrenchFirebaseMessage(err), isError = true))
        },
      )
    }
  }

  fun testAppCheckToken() {
    viewModelScope.launch {
      _appCheckTestStatus.value = "Vérification de sécurité en cours..."
      val res = verifyAppCheckToken(appContext, forceRefresh = true)
      _appCheckTestStatus.value =
        res.fold(
          onSuccess = {
            "Sécurité du compte vérifiée et active."
          },
          onFailure = { err ->
            "Vérification de sécurité échouée : ${toFrenchFirebaseMessage(err)}"
          },
        )
    }
  }

  fun cycleThemeMode() {
    val current = uiState.value.settings
    val next =
      when (current.themeMode) {
        ThemeMode.SYSTEM -> ThemeMode.LIGHT
        ThemeMode.LIGHT -> ThemeMode.DARK
        ThemeMode.DARK -> ThemeMode.SYSTEM
      }
    viewModelScope.launch {
      repository.updateSettings(current.copy(themeMode = next))
    }
  }

  fun saveSettings(settings: AppSettings) {
    viewModelScope.launch {
      repository.updateSettings(settings, "Paramètres métier enregistrés")
      _events.emit(UiEvent.ShowMessage("Paramètres enregistrés."))
    }
  }

  fun saveCountries(countries: List<String>) {
    viewModelScope.launch {
      repository.updateCountries(countries)
      _events.emit(UiEvent.ShowMessage("Liste des pays mise à jour."))
    }
  }

  fun addBusinessSystem(name: String) {
    val clean = name.trim().take(80)
    if (clean.isBlank()) return
    viewModelScope.launch {
      repository.addBusinessSystem(clean)
      _events.emit(UiEvent.ShowMessage("Système commercial « $clean » ajouté."))
    }
  }

  fun renameBusinessSystem(oldName: String, newName: String) {
    val cleanNew = newName.trim().take(80)
    if (oldName.isBlank() || cleanNew.isBlank()) return
    viewModelScope.launch {
      repository.renameBusinessSystem(oldName, cleanNew)
      _events.emit(UiEvent.ShowMessage("Système renommé en « $cleanNew »."))
    }
  }

  fun deleteBusinessSystem(name: String) {
    if (name.isBlank()) return
    viewModelScope.launch {
      repository.deleteBusinessSystem(name)
      _events.emit(UiEvent.ShowMessage("Système « $name » retiré de la liste."))
    }
  }

  fun selectActiveBusinessSystem(name: String) {
    viewModelScope.launch {
      repository.setActiveBusinessSystem(name)
      if (name.isNotBlank()) {
        _events.emit(UiEvent.ShowMessage("Système actif : $name"))
      }
    }
  }

  fun savePacks(packs: List<MembershipPack>) {
    viewModelScope.launch {
      repository.updatePacks(packs)
      _events.emit(UiEvent.ShowMessage("Packs & offres mis à jour."))
    }
  }

  fun saveCategories(categories: List<String>) {
    viewModelScope.launch {
      repository.updateCategories(categories)
      _events.emit(UiEvent.ShowMessage("Catégories mises à jour."))
    }
  }

  fun saveTemplates(templates: List<MessageTemplate>) {
    viewModelScope.launch {
      repository.updateTemplates(templates)
      _events.emit(UiEvent.ShowMessage("Modèles de messages enregistrés."))
    }
  }

  fun upsertMember(member: Member) {
    viewModelScope.launch {
      repository.upsertMember(member)
      _events.emit(
        UiEvent.ShowMessage(
          if (member.id == 0L) "Prospect / contact ajouté et synchronisé." else "Fiche mise à jour."
        )
      )
    }
  }

  fun deleteMember(memberId: Long) {
    viewModelScope.launch {
      repository.deleteMember(memberId)
      _events.emit(UiEvent.ShowMessage("Fiche supprimée."))
    }
  }

  fun convertMemberToClient(member: Member) {
    viewModelScope.launch {
      val updated =
        member.copy(
          status = MemberStatus.CLIENT,
          lastActivityAt = System.currentTimeMillis(),
        )
      repository.upsertMember(updated)
      _events.emit(
        UiEvent.ShowMessage("Fiche client créée automatiquement pour ${member.name}.")
      )
    }
  }

  private fun safeBusinessError(err: Throwable, fallback: String): String =
    if (err is IllegalArgumentException && !err.message.isNullOrBlank()) {
      err.message!!
    } else {
      fallback
    }

  fun mergeDuplicateMembers(keepId: Long, duplicateId: Long) {
    viewModelScope.launch {
      val result = repository.mergeDuplicateMembers(keepId, duplicateId)
      result.fold(
        onSuccess = {
          _events.emit(UiEvent.ShowMessage("Doublon fusionné avec succès."))
        },
        onFailure = { err ->
          _events.emit(
            UiEvent.ShowMessage(
              safeBusinessError(err, "Impossible de fusionner les doublons."),
              isError = true,
            )
          )
        },
      )
    }
  }

  fun addMemberInteraction(
    memberId: Long,
    channel: InteractionChannel,
    summary: String,
    silent: Boolean = false,
  ) {
    val cleanSummary = summary.trim()
    if (cleanSummary.isBlank()) return
    viewModelScope.launch {
      repository.addInteraction(
        MemberInteraction(
          memberId = memberId,
          timestamp = System.currentTimeMillis(),
          channel = channel,
          summary = cleanSummary,
        )
      )
      if (!silent) {
        _events.emit(UiEvent.ShowMessage("Échange ajouté à l'historique."))
      }
    }
  }

  fun deleteMemberInteraction(interactionId: Long) {
    viewModelScope.launch {
      repository.deleteInteraction(interactionId)
      _events.emit(UiEvent.ShowMessage("Entrée supprimée de l'historique."))
    }
  }

  fun upsertClient(client: Client) {
    viewModelScope.launch {
      repository.upsertClient(client)
      _events.emit(
        UiEvent.ShowMessage(
          if (client.id == 0L) "Fiche client créée." else "Fiche client mise à jour."
        )
      )
    }
  }

  fun deleteClient(clientId: Long) {
    viewModelScope.launch {
      repository.deleteClient(clientId)
      _events.emit(UiEvent.ShowMessage("Fiche client supprimée."))
    }
  }

  fun upsertProduct(product: Product) {
    viewModelScope.launch {
      repository.upsertProduct(product)
      _events.emit(
        UiEvent.ShowMessage(
          if (product.id == 0L) "Produit ajouté au catalogue." else "Produit mis à jour."
        )
      )
    }
  }

  fun deleteProduct(productId: Long) {
    viewModelScope.launch {
      repository.deleteProduct(productId)
      _events.emit(UiEvent.ShowMessage("Produit supprimé."))
    }
  }

  fun saveSale(sale: Sale) {
    viewModelScope.launch {
      repository.saveSale(sale)
      _events.emit(
        UiEvent.ShowMessage(
          if (sale.id == 0L) "Commande enregistrée et statistiques mises à jour."
          else "Vente mise à jour."
        )
      )
    }
  }

  fun confirmSale(saleId: Long) {
    viewModelScope.launch {
      val result = repository.confirmSale(saleId)
      result.fold(
        onSuccess = {
          _events.emit(UiEvent.ShowMessage("Vente confirmée ! Gains crédités et fiche client vérifiée."))
        },
        onFailure = { err ->
          _events.emit(
            UiEvent.ShowMessage(
              safeBusinessError(err, "Erreur lors de la confirmation."),
              isError = true,
            )
          )
        },
      )
    }
  }

  fun markSaleDelivered(saleId: Long) {
    viewModelScope.launch {
      val result = repository.markSaleDelivered(saleId)
      result.fold(
        onSuccess = {
          _events.emit(UiEvent.ShowMessage("Statut de livraison mis à jour : Livrée."))
        },
        onFailure = { err ->
          _events.emit(
            UiEvent.ShowMessage(
              safeBusinessError(err, "Erreur lors de la mise à jour."),
              isError = true,
            )
          )
        },
      )
    }
  }

  fun cancelSale(saleId: Long) {
    viewModelScope.launch {
      val result = repository.cancelSale(saleId)
      result.fold(
        onSuccess = { _events.emit(UiEvent.ShowMessage("Vente annulée.")) },
        onFailure = { err ->
          _events.emit(
            UiEvent.ShowMessage(
              safeBusinessError(err, "Impossible d'annuler la vente."),
              isError = true,
            )
          )
        },
      )
    }
  }

  fun deleteSale(saleId: Long) {
    viewModelScope.launch {
      repository.deleteSale(saleId)
      _events.emit(UiEvent.ShowMessage("Vente supprimée."))
    }
  }

  fun requestWithdrawal(amount: Long, note: String) {
    viewModelScope.launch {
      val result = repository.requestWithdrawal(amount, note)
      result.fold(
        onSuccess = { _events.emit(UiEvent.ShowMessage("Demande de retrait enregistrée.")) },
        onFailure = { err ->
          _events.emit(
            UiEvent.ShowMessage(
              safeBusinessError(err, "Retrait impossible."),
              isError = true,
            )
          )
        },
      )
    }
  }

  fun upsertFollowUp(followUp: FollowUp) {
    viewModelScope.launch {
      repository.upsertFollowUp(followUp)
      _events.emit(
        UiEvent.ShowMessage(
          if (followUp.id == 0L) "Relance planifiée." else "Relance mise à jour."
        )
      )
    }
  }

  fun proposeFollowUpForInactiveProspect(member: Member) {
    viewModelScope.launch {
      val interestFocus =
        when (member.interestType) {
          InterestType.PRODUITS -> "vos produits préférés"
          InterestType.OPPORTUNITE -> "l'opportunité de partenariat"
          InterestType.LES_DEUX -> "nos produits et notre opportunité"
        }
      val followUp =
        FollowUp(
          memberId = member.id,
          clientName = member.name,
          whatsappPhone = member.whatsappPhone,
          dueDate = System.currentTimeMillis(),
          reason = ReminderReason.SUIVI,
          message =
            "Bonjour {nom}, cela fait quelque temps que nous n'avons pas échangé ! Souhaitez-vous faire le point au sujet de $interestFocus ?",
        )
      repository.upsertFollowUp(followUp)
      _events.emit(UiEvent.ShowMessage("Relance d'inactivité créée pour ${member.name}."))
    }
  }

  fun markFollowUpDone(followUpId: Long) {
    viewModelScope.launch {
      repository.markFollowUpDone(followUpId)
      _events.emit(UiEvent.ShowMessage("Relance marquée comme effectuée."))
    }
  }

  fun deleteFollowUp(followUpId: Long) {
    viewModelScope.launch {
      repository.deleteFollowUp(followUpId)
      _events.emit(UiEvent.ShowMessage("Relance supprimée."))
    }
  }

  fun generateAiResponse(request: AiRequest) {
    recordUserActivity()
    aiJob?.cancel()
    val snapshotState = uiState.value
    aiJob =
      viewModelScope.launch {
        aiRepository.generateStream(request, snapshotState).collect { nextState ->
          _aiState.value = nextState
        }
      }
  }

  fun resetAiState() {
    aiJob?.cancel()
    _aiState.value = AiAssistantUiState.Idle
  }

  suspend fun exportBackupJson(): String = repository.exportBackupJson()

  fun importBackupJson(rawJson: String) {
    viewModelScope.launch {
      val result = repository.importBackupJson(rawJson)
      result.fold(
        onSuccess = { _events.emit(UiEvent.ShowMessage("Sauvegarde restaurée et synchronisée.")) },
        onFailure = {
          _events.emit(
            UiEvent.ShowMessage("Fichier JSON invalide ou incompatible.", isError = true)
          )
        },
      )
    }
  }

  suspend fun exportMembersCsv(): String = repository.exportMembersCsv()

  fun importMembersCsv(rawCsv: String, skipDuplicates: Boolean = true) {
    viewModelScope.launch {
      val result = repository.importMembersCsv(rawCsv, skipDuplicates)
      result.fold(
        onSuccess = { summary ->
          val msg =
            buildString {
              append("${summary.importedCount} contact(s) importé(s)")
              if (summary.skippedDuplicatesCount > 0) {
                append(", ${summary.skippedDuplicatesCount} doublon(s) ignoré(s)")
              }
              if (summary.invalidRowsCount > 0) {
                append(", ${summary.invalidRowsCount} ligne(s) invalide(s)")
              }
              append(".")
            }
          _events.emit(UiEvent.ShowMessage(msg))
        },
        onFailure = { err ->
          val cleanMsg =
            if (err is IllegalArgumentException && !err.message.isNullOrBlank()) {
              err.message!!
            } else {
              "Impossible de lire le fichier CSV."
            }
          _events.emit(UiEvent.ShowMessage(cleanMsg, isError = true))
        },
      )
    }
  }

  suspend fun exportSalesCsv(): String = repository.exportSalesCsv()
  suspend fun exportCommissionsCsv(): String = repository.exportCommissionsCsv()

  fun resetAllData() {
    viewModelScope.launch {
      repository.resetAllData()
      _events.emit(UiEvent.ShowMessage("Toutes les données ont été réinitialisées."))
    }
  }
}
