package com.example.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.ai.AiAssistantUiState
import com.example.data.ai.AiRepository
import com.example.data.ai.AiRequest
import com.example.data.ai.FirebaseAiRepository
import com.example.data.local.AppDatabase
import com.example.data.local.PreferencesStore
import com.example.data.repository.AuthLoginResult
import com.example.data.repository.BusinessDataSource
import com.example.data.repository.LocalBusinessRepository
import com.example.data.repository.PinLoginResult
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
import com.example.model.UserProfileSummary
import com.example.model.Withdrawal
import com.example.util.BusinessCalculations
import com.example.util.CommercialReport
import com.example.util.DashboardKpis
import com.example.util.DuplicateGroup
import com.example.util.WalletSummary
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class MainUiState(
  val isLoading: Boolean = true,
  val hasPassword: Boolean = false,
  val hasPin: Boolean = false,
  val savedUsers: List<UserProfileSummary> = emptyList(),
  val activeUser: UserProfileSummary? = null,
  val isSessionConnected: Boolean = false,
  val isAuthenticated: Boolean = false,
  val isAdminTabVisible: Boolean = false,
  val isAdminUnlocked: Boolean = false,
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

class MainViewModel(application: Application) : AndroidViewModel(application) {
  companion object {
    const val AUTO_LOCK_TIMEOUT_MS = 5 * 60 * 1000L
  }

  private val repository: BusinessDataSource =
    LocalBusinessRepository(
      database = AppDatabase.getInstance(application),
      preferencesStore = PreferencesStore(application),
    )

  private val aiRepository: AiRepository = FirebaseAiRepository(application)
  private var aiJob: Job? = null

  private val _aiState = MutableStateFlow<AiAssistantUiState>(AiAssistantUiState.Idle)
  val aiState: StateFlow<AiAssistantUiState> = _aiState.asStateFlow()

  private val _isAuthenticated = MutableStateFlow(false)
  private val _isAdminTabVisible = MutableStateFlow(false)
  private val _isAdminUnlocked = MutableStateFlow(false)
  private val _authError = MutableStateFlow<String?>(null)
  val authError: StateFlow<String?> = _authError.asStateFlow()

  private val _forgotPasswordError = MutableStateFlow<String?>(null)
  val forgotPasswordError: StateFlow<String?> = _forgotPasswordError.asStateFlow()

  private val _adminAuthError = MutableStateFlow<String?>(null)
  val adminAuthError: StateFlow<String?> = _adminAuthError.asStateFlow()

  private val _events = MutableSharedFlow<UiEvent>()
  val events: SharedFlow<UiEvent> = _events.asSharedFlow()

  @Volatile private var lastActivityMillis: Long = System.currentTimeMillis()

  private data class AuthFlags(
    val hasPassword: Boolean,
    val hasPin: Boolean,
    val savedUsers: List<UserProfileSummary>,
    val activeUser: UserProfileSummary?,
    val isSessionConnected: Boolean,
    val isAuthenticated: Boolean,
    val isAdminTabVisible: Boolean,
    val isAdminUnlocked: Boolean,
  )

  private val userSessionFlow =
    combine(
      repository.savedUsers,
      repository.activeUser,
      repository.isSessionConnected,
    ) { users, active, connected ->
      Triple(users, active, connected)
    }

  private val authFlagsFlow =
    combine(
      repository.hasPassword,
      repository.hasPin,
      _isAuthenticated,
      _isAdminTabVisible,
      _isAdminUnlocked,
    ) { hasPass, hasPin, isAuth, adminTab, adminUnlocked ->
      AuthFlags(
        hasPassword = hasPass,
        hasPin = hasPin,
        savedUsers = emptyList(),
        activeUser = null,
        isSessionConnected = false,
        isAuthenticated = isAuth,
        isAdminTabVisible = adminTab,
        isAdminUnlocked = adminUnlocked,
      )
    }.combine(userSessionFlow) { base, (users, active, connected) ->
      base.copy(
        savedUsers = users,
        activeUser = active,
        isSessionConnected = connected,
      )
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
    combine(authFlagsFlow, configFlow, dataFlow) { auth, cfg, data ->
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
      MainUiState(
        isLoading = false,
        hasPassword = auth.hasPassword,
        hasPin = auth.hasPin,
        savedUsers = auth.savedUsers,
        activeUser = auth.activeUser,
        isSessionConnected = auth.isSessionConnected,
        isAuthenticated = auth.isAuthenticated,
        isAdminTabVisible = auth.isAdminTabVisible,
        isAdminUnlocked = auth.isAdminUnlocked,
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
      initialValue = MainUiState(isLoading = true),
    )

  fun recordUserActivity() {
    lastActivityMillis = System.currentTimeMillis()
  }

  fun checkAutoLockTimeout() {
    if (!_isAuthenticated.value) return
    val elapsed = System.currentTimeMillis() - lastActivityMillis
    if (elapsed >= AUTO_LOCK_TIMEOUT_MS) {
      _isAuthenticated.value = false
      _isAdminUnlocked.value = false
      _isAdminTabVisible.value = false
      viewModelScope.launch {
        _events.emit(
          UiEvent.ShowMessage("Session verrouillée automatiquement après 5 minutes.")
        )
      }
    }
  }

  fun clearAuthError() {
    _authError.value = null
  }

  fun clearForgotPasswordError() {
    _forgotPasswordError.value = null
  }

  fun clearAdminAuthError() {
    _adminAuthError.value = null
  }

  fun createAccount(
    country: String,
    lastName: String,
    firstName: String,
    password: String,
    confirmPassword: String,
    pin: String,
    confirmPin: String,
  ) {
    if (country.isBlank()) {
      _authError.value = "Veuillez écrire votre pays avant de créer le compte."
      return
    }
    if (lastName.isBlank() || firstName.isBlank()) {
      _authError.value = "Le nom et le prénom sont obligatoires."
      return
    }
    if (password.length < 4) {
      _authError.value = "Le mot de passe doit contenir au moins 4 caractères."
      return
    }
    if (password != confirmPassword) {
      _authError.value = "Les deux mots de passe ne correspondent pas."
      return
    }
    if (pin.length != 5 || !pin.all { it.isDigit() }) {
      _authError.value = "Le code PIN doit contenir exactement 5 chiffres."
      return
    }
    if (pin != confirmPin) {
      _authError.value = "Les deux codes PIN ne correspondent pas."
      return
    }
    viewModelScope.launch {
      repository.createAccount(country, lastName, firstName, password, pin)
      lastActivityMillis = System.currentTimeMillis()
      _authError.value = null
      _isAdminTabVisible.value = false
      _isAdminUnlocked.value = false
      _isAuthenticated.value = true
      _events.emit(UiEvent.ShowMessage("Compte créé avec succès. Bienvenue $firstName !"))
    }
  }

  fun setupMissingPin(pin: String, confirmPin: String) {
    if (pin.length != 5 || !pin.all { it.isDigit() }) {
      _authError.value = "Le code PIN doit contenir exactement 5 chiffres."
      return
    }
    if (pin != confirmPin) {
      _authError.value = "Les deux codes PIN ne correspondent pas."
      return
    }
    viewModelScope.launch {
      repository.setPin(pin)
      lastActivityMillis = System.currentTimeMillis()
      _authError.value = null
      _isAuthenticated.value = true
      _events.emit(UiEvent.ShowMessage("Code PIN à 5 chiffres enregistré."))
    }
  }

  fun unlockWithPin(pin: String, preferredUserId: String? = null) {
    if (pin.length != 5 || !pin.all { it.isDigit() }) {
      _authError.value = "Saisissez votre code PIN à 5 chiffres."
      return
    }
    viewModelScope.launch {
      val restrictToActive = uiState.value.isSessionConnected && uiState.value.activeUser != null
      when (
        val result =
          repository.loginOrUnlockWithPin(
            pin = pin,
            preferredUserId = preferredUserId,
            restrictToActiveSession = restrictToActive,
          )
      ) {
        is PinLoginResult.Unlocked -> {
          lastActivityMillis = System.currentTimeMillis()
          _authError.value = null
          _isAdminTabVisible.value = false
          _isAdminUnlocked.value = false
          _isAuthenticated.value = true
        }
        is PinLoginResult.Ambiguous -> {
          _authError.value =
            "Plusieurs comptes utilisent ce code PIN. Sélectionnez votre profil ci-dessus puis réessayez."
        }
        PinLoginResult.InvalidPin -> {
          _authError.value = "Code PIN incorrect."
        }
      }
    }
  }

  fun loginWithPassword(password: String, preferredUserId: String? = null) {
    if (password.isBlank()) {
      _authError.value = "Veuillez saisir votre mot de passe."
      return
    }
    viewModelScope.launch {
      when (val result = repository.loginWithPassword(password, preferredUserId)) {
        is AuthLoginResult.AdminSignedIn -> {
          lastActivityMillis = System.currentTimeMillis()
          _authError.value = null
          _isAdminTabVisible.value = true
          _isAdminUnlocked.value = true
          _isAuthenticated.value = true
        }
        is AuthLoginResult.UserSignedIn -> {
          lastActivityMillis = System.currentTimeMillis()
          _authError.value = null
          _isAdminTabVisible.value = false
          _isAdminUnlocked.value = false
          _isAuthenticated.value = true
        }
        AuthLoginResult.InvalidCredentials -> {
          _authError.value =
            if (uiState.value.hasPassword) "Mot de passe incorrect."
            else "Aucun compte local créé. Créez votre compte ou utilisez le code administrateur."
        }
      }
    }
  }

  fun resetForgottenPassword(
    lastName: String,
    firstName: String,
    country: String,
    pin: String,
    newPassword: String,
    confirmNewPassword: String,
    onSuccess: () -> Unit,
  ) {
    if (lastName.isBlank() || firstName.isBlank() || country.isBlank()) {
      _forgotPasswordError.value = "Saisissez votre nom, prénom et pays."
      return
    }
    if (uiState.value.hasPin && (pin.length != 5 || !pin.all { it.isDigit() })) {
      _forgotPasswordError.value = "Saisissez votre code PIN à 5 chiffres."
      return
    }
    if (newPassword.length < 4) {
      _forgotPasswordError.value = "Le nouveau mot de passe doit contenir au moins 4 caractères."
      return
    }
    if (newPassword != confirmNewPassword) {
      _forgotPasswordError.value = "Les deux nouveaux mots de passe ne correspondent pas."
      return
    }
    viewModelScope.launch {
      val result = repository.resetForgottenPassword(lastName, firstName, country, pin, newPassword)
      result.fold(
        onSuccess = {
          _forgotPasswordError.value = null
          _authError.value = null
          onSuccess()
          _events.emit(
            UiEvent.ShowMessage("Mot de passe réinitialisé. Vous pouvez maintenant vous connecter.")
          )
        },
        onFailure = { err ->
          _forgotPasswordError.value = err.message ?: "Impossible de vérifier l'identité."
        },
      )
    }
  }

  /** Verrouille l'application tout en gardant l'utilisateur connecté (déverrouillage par PIN uniquement). */
  fun lockApp() {
    _isAuthenticated.value = false
    _isAdminUnlocked.value = false
    _isAdminTabVisible.value = false
  }

  /** Déconnecte explicitement l'utilisateur (la prochaine connexion reconnaîtra le compte par mot de passe ou PIN). */
  fun signOut() {
    viewModelScope.launch {
      repository.disconnectSession()
      _authError.value = null
      _isAuthenticated.value = false
      _isAdminUnlocked.value = false
      _isAdminTabVisible.value = false
    }
  }

  fun unlockAdmin(code: String): Boolean {
    if (code.isBlank()) {
      _adminAuthError.value = "Veuillez saisir le mot de passe administrateur."
      return false
    }
    return if (repository.verifyAdminAccessCode(code)) {
      lastActivityMillis = System.currentTimeMillis()
      _adminAuthError.value = null
      _isAdminTabVisible.value = true
      _isAdminUnlocked.value = true
      viewModelScope.launch {
        _events.emit(UiEvent.ShowMessage("Icône administrateur activée."))
      }
      true
    } else {
      _adminAuthError.value = "Mot de passe administrateur invalide."
      false
    }
  }

  fun lockAdmin() {
    _isAdminUnlocked.value = false
    _isAdminTabVisible.value = false
  }

  fun changePassword(current: String, next: String, confirm: String) {
    if (next.length < 4) {
      viewModelScope.launch {
        _events.emit(UiEvent.ShowMessage("Minimum 4 caractères requis.", isError = true))
      }
      return
    }
    if (next != confirm) {
      viewModelScope.launch {
        _events.emit(UiEvent.ShowMessage("La confirmation ne correspond pas.", isError = true))
      }
      return
    }
    viewModelScope.launch {
      val ok = repository.changeOwnerPassword(current, next)
      if (ok) {
        _events.emit(UiEvent.ShowMessage("Mot de passe mis à jour avec succès."))
      } else {
        _events.emit(UiEvent.ShowMessage("Mot de passe actuel incorrect.", isError = true))
      }
    }
  }

  fun changePin(currentPassword: String, newPin: String, confirmPin: String) {
    if (newPin.length != 5 || !newPin.all { it.isDigit() }) {
      viewModelScope.launch {
        _events.emit(
          UiEvent.ShowMessage("Le code PIN doit contenir exactement 5 chiffres.", isError = true)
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
      val ok = repository.changePin(currentPassword, newPin)
      if (ok) {
        _events.emit(UiEvent.ShowMessage("Code PIN à 5 chiffres mis à jour."))
      } else {
        _events.emit(UiEvent.ShowMessage("Mot de passe actuel incorrect.", isError = true))
      }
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

  fun savePacks(packs: List<MembershipPack>) {
    viewModelScope.launch {
      repository.updatePacks(packs)
      _events.emit(UiEvent.ShowMessage("Packs Longrich mis à jour."))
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
          if (member.id == 0L) "Filleul/prospect ajouté." else "Fiche mise à jour."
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

  fun mergeDuplicateMembers(keepId: Long, duplicateId: Long) {
    viewModelScope.launch {
      val result = repository.mergeDuplicateMembers(keepId, duplicateId)
      result.fold(
        onSuccess = {
          _events.emit(UiEvent.ShowMessage("Doublon fusionné avec succès."))
        },
        onFailure = { err ->
          _events.emit(
            UiEvent.ShowMessage(err.message ?: "Impossible de fusionner les doublons.", isError = true)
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
            UiEvent.ShowMessage(err.message ?: "Erreur lors de la confirmation.", isError = true)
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
            UiEvent.ShowMessage(err.message ?: "Erreur lors de la mise à jour.", isError = true)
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
          _events.emit(UiEvent.ShowMessage(err.message ?: "Erreur.", isError = true))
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
            UiEvent.ShowMessage(err.message ?: "Retrait impossible.", isError = true)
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
        onSuccess = { _events.emit(UiEvent.ShowMessage("Sauvegarde restaurée avec succès.")) },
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
          _events.emit(
            UiEvent.ShowMessage(
              err.message ?: "Impossible de lire le fichier CSV.",
              isError = true,
            )
          )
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
