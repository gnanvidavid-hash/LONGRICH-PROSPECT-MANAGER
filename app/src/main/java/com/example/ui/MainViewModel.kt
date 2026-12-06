package com.example.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.local.AppDatabase
import com.example.data.local.PreferencesStore
import com.example.data.repository.BusinessDataSource
import com.example.data.repository.LocalBusinessRepository
import com.example.model.ActivityLog
import com.example.model.AppSettings
import com.example.model.FollowUp
import com.example.model.Member
import com.example.model.MembershipPack
import com.example.model.MessageTemplate
import com.example.model.Product
import com.example.model.Sale
import com.example.model.ThemeMode
import com.example.model.Withdrawal
import com.example.util.BusinessCalculations
import com.example.util.DashboardKpis
import com.example.util.WalletSummary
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
  val isAuthenticated: Boolean = false,
  val isAdminUnlocked: Boolean = false,
  val settings: AppSettings = AppSettings(),
  val countries: List<String> = emptyList(),
  val packs: List<MembershipPack> = emptyList(),
  val categories: List<String> = emptyList(),
  val templates: List<MessageTemplate> = emptyList(),
  val members: List<Member> = emptyList(),
  val products: List<Product> = emptyList(),
  val sales: List<Sale> = emptyList(),
  val withdrawals: List<Withdrawal> = emptyList(),
  val followUps: List<FollowUp> = emptyList(),
  val activityLogs: List<ActivityLog> = emptyList(),
  val dashboardKpis: DashboardKpis = DashboardKpis(0L, 0L, 0L, 0, 0, 0),
  val walletSummary: WalletSummary = WalletSummary(0L, 0L, 0L, 0L),
)

sealed interface UiEvent {
  data class ShowMessage(val message: String, val isError: Boolean = false) : UiEvent
}

class MainViewModel(application: Application) : AndroidViewModel(application) {
  private val repository: BusinessDataSource =
    LocalBusinessRepository(
      database = AppDatabase.getInstance(application),
      preferencesStore = PreferencesStore(application),
    )

  private val _isAuthenticated = MutableStateFlow(false)
  private val _isAdminUnlocked = MutableStateFlow(false)
  private val _authError = MutableStateFlow<String?>(null)
  val authError: StateFlow<String?> = _authError.asStateFlow()

  private val _adminAuthError = MutableStateFlow<String?>(null)
  val adminAuthError: StateFlow<String?> = _adminAuthError.asStateFlow()

  private val _events = MutableSharedFlow<UiEvent>()
  val events: SharedFlow<UiEvent> = _events.asSharedFlow()

  private data class CoreConfig(
    val hasPassword: Boolean,
    val settings: AppSettings,
    val countries: List<String>,
    val packs: List<MembershipPack>,
    val categories: List<String>,
    val templates: List<MessageTemplate>,
  )

  private data class CoreData(
    val members: List<Member>,
    val products: List<Product>,
    val sales: List<Sale>,
    val withdrawals: List<Withdrawal>,
    val followUps: List<FollowUp>,
    val activityLogs: List<ActivityLog>,
  )

  private val configFlow =
    combine(
      repository.hasPassword,
      repository.settings,
      repository.countries,
      repository.packs,
      repository.categories,
    ) { hasPass, settings, countries, packs, categories ->
      CoreConfig(
        hasPassword = hasPass,
        settings = settings,
        countries = countries,
        packs = packs,
        categories = categories,
        templates = emptyList(),
      )
    }.combine(repository.templates) { cfg, templates -> cfg.copy(templates = templates) }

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
        products = products,
        sales = sales,
        withdrawals = withdrawals,
        followUps = followUps,
        activityLogs = emptyList(),
      )
    }.combine(repository.activityLogs) { data, logs -> data.copy(activityLogs = logs) }

  val uiState: StateFlow<MainUiState> =
    combine(configFlow, dataFlow, _isAuthenticated, _isAdminUnlocked) {
      cfg,
      data,
      isAuth,
      isAdmin ->
      val kpis =
        BusinessCalculations.computeDashboardKpis(
          members = data.members,
          sales = data.sales,
          followUps = data.followUps,
        )
      val wallet =
        BusinessCalculations.computeWalletSummary(
          sales = data.sales,
          withdrawals = data.withdrawals,
        )
      MainUiState(
        isLoading = false,
        hasPassword = cfg.hasPassword,
        isAuthenticated = isAuth,
        isAdminUnlocked = isAdmin,
        settings = cfg.settings,
        countries = cfg.countries,
        packs = cfg.packs,
        categories = cfg.categories,
        templates = cfg.templates,
        members = data.members,
        products = data.products,
        sales = data.sales,
        withdrawals = data.withdrawals,
        followUps = data.followUps,
        activityLogs = data.activityLogs,
        dashboardKpis = kpis,
        walletSummary = wallet,
      )
    }.stateIn(
      scope = viewModelScope,
      started = SharingStarted.WhileSubscribed(5_000),
      initialValue = MainUiState(isLoading = true),
    )

  fun clearAuthError() {
    _authError.value = null
  }

  fun clearAdminAuthError() {
    _adminAuthError.value = null
  }

  fun createPassword(password: String, confirm: String) {
    if (password.length < 4) {
      _authError.value = "Le mot de passe doit contenir au moins 4 caractères."
      return
    }
    if (password != confirm) {
      _authError.value = "Les deux mots de passe ne correspondent pas."
      return
    }
    viewModelScope.launch {
      repository.createOwnerPassword(password)
      _authError.value = null
      _isAuthenticated.value = true
      _events.emit(UiEvent.ShowMessage("Compte propriétaire configuré."))
    }
  }

  fun login(password: String) {
    if (password.isBlank()) {
      _authError.value = "Veuillez saisir votre mot de passe."
      return
    }
    viewModelScope.launch {
      val ok = repository.verifyOwnerPassword(password)
      if (ok) {
        _authError.value = null
        _isAuthenticated.value = true
      } else {
        _authError.value = "Mot de passe incorrect."
      }
    }
  }

  fun logout() {
    _isAuthenticated.value = false
    _isAdminUnlocked.value = false
  }

  fun unlockAdmin(password: String) {
    if (password.isBlank()) {
      _adminAuthError.value = "Veuillez saisir le mot de passe."
      return
    }
    viewModelScope.launch {
      val ok = repository.verifyOwnerPassword(password)
      if (ok) {
        _adminAuthError.value = null
        _isAdminUnlocked.value = true
      } else {
        _adminAuthError.value = "Mot de passe incorrect."
      }
    }
  }

  fun lockAdmin() {
    _isAdminUnlocked.value = false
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
          if (sale.id == 0L) "Vente enregistrée (en attente de confirmation)."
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
          _events.emit(UiEvent.ShowMessage("Vente confirmée ! Gains crédités au portefeuille."))
        },
        onFailure = { err ->
          _events.emit(
            UiEvent.ShowMessage(err.message ?: "Erreur lors de la confirmation.", isError = true)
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
  suspend fun exportSalesCsv(): String = repository.exportSalesCsv()
  suspend fun exportCommissionsCsv(): String = repository.exportCommissionsCsv()

  fun resetAllData() {
    viewModelScope.launch {
      repository.resetAllData()
      _events.emit(UiEvent.ShowMessage("Toutes les données ont été réinitialisées."))
    }
  }
}
