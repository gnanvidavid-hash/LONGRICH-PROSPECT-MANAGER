package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.CloudSync
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DeleteForever
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Upload
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.InputChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SecondaryScrollableTabRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.model.AppSettings
import com.example.model.MembershipPack
import com.example.model.MessageTemplate
import com.example.model.ThemeMode
import com.example.model.UserProfile
import com.example.model.UserRole
import com.example.ui.MainUiState
import com.example.ui.components.ConfirmDeleteDialog
import com.example.ui.components.DropdownSelectorField
import com.example.ui.components.StatusPill
import com.example.ui.theme.StatusDanger
import com.example.ui.theme.StatusInfo
import com.example.ui.theme.StatusSuccess
import com.example.ui.theme.StatusWarning
import com.example.util.Formatters
import com.example.util.getAppCheckDiagnosticInfo
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AdminScreen(
  uiState: MainUiState,
  appCheckTestStatus: String?,
  onSyncCloudNow: () -> Unit,
  onSaveSettings: (AppSettings) -> Unit,
  onSaveCountries: (List<String>) -> Unit,
  onSavePacks: (List<MembershipPack>) -> Unit,
  onSaveCategories: (List<String>) -> Unit,
  onSaveTemplates: (List<MessageTemplate>) -> Unit,
  onToggleUserActive: (UserProfile) -> Unit,
  onToggleUserRole: (UserProfile) -> Unit,
  onSetupOrChangePin: (String, String) -> Unit,
  onDisablePin: () -> Unit,
  onRefreshEmailVerification: () -> Unit,
  onResendVerificationEmail: () -> Unit,
  onSendPasswordReset: () -> Unit,
  onTestAppCheckToken: () -> Unit,
  onExportBackupJson: suspend () -> String,
  onImportBackupJson: (String) -> Unit,
  onExportMembersCsv: suspend () -> String,
  onExportSalesCsv: suspend () -> String,
  onExportCommissionsCsv: suspend () -> String,
  onResetAllData: () -> Unit,
) {
  if (!uiState.isAdminUser) {
    AdminUnauthorizedCard()
    return
  }

  var selectedTab by rememberSaveable { mutableIntStateOf(0) }

  Column(modifier = Modifier.fillMaxSize()) {
    Row(
      modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
      horizontalArrangement = Arrangement.SpaceBetween,
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Column(modifier = Modifier.weight(1f)) {
        Text(text = "Administration", style = MaterialTheme.typography.headlineMedium)
        Text(
          text = "Rôle vérifié côté serveur (Cloud Firestore)",
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }
      StatusPill(
        text = "Admin actif",
        containerColor = StatusSuccess.copy(alpha = 0.16f),
        contentColor = StatusSuccess,
      )
    }

    SecondaryScrollableTabRow(selectedTabIndex = selectedTab, edgePadding = 12.dp) {
      Tab(
        selected = selectedTab == 0,
        onClick = { selectedTab = 0 },
        text = { Text("Paramètres") },
        modifier = Modifier.testTag("admin_tab_settings"),
      )
      Tab(
        selected = selectedTab == 1,
        onClick = { selectedTab = 1 },
        text = { Text("Listes") },
        modifier = Modifier.testTag("admin_tab_lists"),
      )
      Tab(
        selected = selectedTab == 2,
        onClick = { selectedTab = 2 },
        text = { Text("Utilisateurs (${uiState.adminUsers.size})") },
        modifier = Modifier.testTag("admin_tab_users"),
      )
      Tab(
        selected = selectedTab == 3,
        onClick = { selectedTab = 3 },
        text = { Text("Données") },
        modifier = Modifier.testTag("admin_tab_data"),
      )
      Tab(
        selected = selectedTab == 4,
        onClick = { selectedTab = 4 },
        text = { Text("Sécurité") },
        modifier = Modifier.testTag("admin_tab_security"),
      )
    }

    when (selectedTab) {
      0 ->
        AdminSettingsTab(
          uiState = uiState,
          onSyncCloudNow = onSyncCloudNow,
          onSaveSettings = onSaveSettings,
        )
      1 ->
        AdminListsTab(
          uiState = uiState,
          onSaveCountries = onSaveCountries,
          onSavePacks = onSavePacks,
          onSaveCategories = onSaveCategories,
          onSaveTemplates = onSaveTemplates,
        )
      2 ->
        AdminUsersTab(
          uiState = uiState,
          onToggleUserActive = onToggleUserActive,
          onToggleUserRole = onToggleUserRole,
        )
      3 ->
        AdminDataTab(
          onExportBackupJson = onExportBackupJson,
          onImportBackupJson = onImportBackupJson,
          onExportMembersCsv = onExportMembersCsv,
          onExportSalesCsv = onExportSalesCsv,
          onExportCommissionsCsv = onExportCommissionsCsv,
          onResetAllData = onResetAllData,
        )
      else ->
        AdminSecurityAndJournalTab(
          uiState = uiState,
          appCheckTestStatus = appCheckTestStatus,
          onSetupOrChangePin = onSetupOrChangePin,
          onDisablePin = onDisablePin,
          onRefreshEmailVerification = onRefreshEmailVerification,
          onResendVerificationEmail = onResendVerificationEmail,
          onSendPasswordReset = onSendPasswordReset,
          onTestAppCheckToken = onTestAppCheckToken,
        )
    }
  }
}

@Composable
private fun AdminUnauthorizedCard() {
  Box(
    modifier = Modifier.fillMaxSize().padding(24.dp),
    contentAlignment = Alignment.Center,
  ) {
    Card(
      modifier = Modifier.widthIn(max = 440.dp).fillMaxWidth(),
      colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
      border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)),
    ) {
      Column(
        modifier = Modifier.fillMaxWidth().padding(20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp),
      ) {
        Surface(
          shape = RoundedCornerShape(16.dp),
          color = MaterialTheme.colorScheme.errorContainer,
        ) {
          Icon(
            imageVector = Icons.Filled.AdminPanelSettings,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onErrorContainer,
            modifier = Modifier.padding(12.dp).size(32.dp),
          )
        }
        Text(
          text = "Accès réservé aux administrateurs",
          style = MaterialTheme.typography.titleLarge,
          textAlign = TextAlign.Center,
        )
        Text(
          text =
            "Votre compte ne dispose pas du rôle « Administrateur » dans Cloud Firestore (/users/{uid}). Les autorisations sont vérifiées côté serveur.",
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
          textAlign = TextAlign.Center,
        )
      }
    }
  }
}

@Composable
private fun AdminSettingsTab(
  uiState: MainUiState,
  onSyncCloudNow: () -> Unit,
  onSaveSettings: (AppSettings) -> Unit,
) {
  val settings = uiState.settings
  var displayName by remember { mutableStateOf(settings.displayName) }
  var currencySymbol by remember { mutableStateOf(settings.currencySymbol) }
  var themeMode by remember { mutableStateOf(settings.themeMode) }
  var commissionRateText by remember { mutableStateOf(settings.commissionRate.toString()) }
  var cashbackRateText by remember { mutableStateOf(settings.cashbackRate.toString()) }
  var coefficientText by remember { mutableStateOf(settings.priceCoefficient.toString()) }
  var thresholdText by remember { mutableStateOf(settings.withdrawalThreshold.toString()) }
  var salesGoalText by remember { mutableStateOf(settings.monthlySalesGoal.toString()) }
  var recruitsGoalText by remember { mutableStateOf(settings.monthlyRecruitsGoal.toString()) }

  LaunchedEffect(settings) {
    displayName = settings.displayName
    currencySymbol = settings.currencySymbol
    themeMode = settings.themeMode
    commissionRateText = settings.commissionRate.toString()
    cashbackRateText = settings.cashbackRate.toString()
    coefficientText = settings.priceCoefficient.toString()
    thresholdText = settings.withdrawalThreshold.toString()
    salesGoalText = settings.monthlySalesGoal.toString()
    recruitsGoalText = settings.monthlyRecruitsGoal.toString()
  }

  LazyColumn(
    modifier = Modifier.fillMaxSize(),
    contentPadding = PaddingValues(16.dp),
    verticalArrangement = Arrangement.spacedBy(12.dp),
  ) {
    item {
      Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f)),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.3f)),
      ) {
        Row(
          modifier = Modifier.fillMaxWidth().padding(14.dp),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Row(
            modifier = Modifier.weight(1f),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
          ) {
            Icon(
              imageVector = Icons.Filled.CloudDone,
              contentDescription = null,
              tint = MaterialTheme.colorScheme.primary,
            )
            Column {
              Text(
                text = "Cloud Firestore",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
              )
              Text(
                text = uiState.cloudSyncStatus ?: "Connecté au cloud Firebase",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
              )
            }
          }
          OutlinedButton(
            onClick = onSyncCloudNow,
            enabled = !uiState.isSyncingCloud,
            modifier = Modifier.minimumInteractiveComponentSize().testTag("admin_sync_cloud_btn"),
          ) {
            if (uiState.isSyncingCloud) {
              CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
            } else {
              Icon(Icons.Filled.CloudSync, contentDescription = null, modifier = Modifier.size(18.dp))
            }
            Spacer(modifier = Modifier.width(6.dp))
            Text("Synchroniser")
          }
        }
      }
    }

    item {
      OutlinedTextField(
        value = displayName,
        onValueChange = { displayName = it },
        label = { Text("Nom affiché") },
        singleLine = true,
        modifier = Modifier.fillMaxWidth(),
      )
    }
    item {
      Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        OutlinedTextField(
          value = currencySymbol,
          onValueChange = { currencySymbol = it },
          label = { Text("Symbole devise (ex: F)") },
          singleLine = true,
          modifier = Modifier.weight(1f),
        )
        DropdownSelectorField(
          label = "Thème",
          selectedLabel = themeMode.label,
          options = ThemeMode.entries,
          optionLabel = { it.label },
          onOptionSelected = { themeMode = it },
          modifier = Modifier.weight(1f),
        )
      }
    }
    item {
      Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        OutlinedTextField(
          value = commissionRateText,
          onValueChange = { commissionRateText = it },
          label = { Text("Commission parrain (%)") },
          keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
          singleLine = true,
          modifier = Modifier.weight(1f),
        )
        OutlinedTextField(
          value = cashbackRateText,
          onValueChange = { cashbackRateText = it },
          label = { Text("Cashback (%)") },
          keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
          singleLine = true,
          modifier = Modifier.weight(1f),
        )
      }
    }
    item {
      Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        OutlinedTextField(
          value = coefficientText,
          onValueChange = { coefficientText = it },
          label = { Text("Coeff. prix vente (1.2)") },
          keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
          singleLine = true,
          modifier = Modifier.weight(1f),
        )
        OutlinedTextField(
          value = thresholdText,
          onValueChange = { thresholdText = it.filter { ch -> ch.isDigit() } },
          label = { Text("Seuil retrait") },
          keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
          singleLine = true,
          modifier = Modifier.weight(1f),
        )
      }
    }
    item {
      Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        OutlinedTextField(
          value = salesGoalText,
          onValueChange = { salesGoalText = it.filter { ch -> ch.isDigit() } },
          label = { Text("Objectif ventes / mois") },
          keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
          singleLine = true,
          modifier = Modifier.weight(1f),
        )
        OutlinedTextField(
          value = recruitsGoalText,
          onValueChange = { recruitsGoalText = it.filter { ch -> ch.isDigit() } },
          label = { Text("Objectif filleuls / mois") },
          keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
          singleLine = true,
          modifier = Modifier.weight(1f),
        )
      }
    }
    item {
      Button(
        onClick = {
          onSaveSettings(
            AppSettings(
              displayName = displayName.trim().ifBlank { "Partenaire Longrich" },
              userCountry = settings.userCountry,
              currencySymbol = currencySymbol.trim().ifBlank { "F" },
              commissionRate = commissionRateText.replace(',', '.').toDoubleOrNull() ?: 5.0,
              cashbackRate = cashbackRateText.replace(',', '.').toDoubleOrNull() ?: 2.0,
              priceCoefficient = coefficientText.replace(',', '.').toDoubleOrNull() ?: 1.2,
              withdrawalThreshold = thresholdText.toLongOrNull() ?: 10_000L,
              monthlySalesGoal = salesGoalText.toLongOrNull() ?: 300_000L,
              monthlyRecruitsGoal = recruitsGoalText.toIntOrNull() ?: 5,
              themeMode = themeMode,
            )
          )
        },
        modifier =
          Modifier.fillMaxWidth()
            .height(50.dp)
            .minimumInteractiveComponentSize()
            .testTag("admin_save_settings_button"),
      ) {
        Text("Enregistrer les paramètres")
      }
    }
  }
}

@Composable
private fun AdminUsersTab(
  uiState: MainUiState,
  onToggleUserActive: (UserProfile) -> Unit,
  onToggleUserRole: (UserProfile) -> Unit,
) {
  var searchQuery by rememberSaveable { mutableStateOf("") }
  var pendingActiveToggleTarget by remember { mutableStateOf<UserProfile?>(null) }
  var pendingRoleToggleTarget by remember { mutableStateOf<UserProfile?>(null) }

  val filteredUsers =
    remember(uiState.adminUsers, searchQuery) {
      val q = searchQuery.trim().lowercase()
      if (q.isEmpty()) uiState.adminUsers
      else
        uiState.adminUsers.filter { user ->
          user.displayName.lowercase().contains(q) ||
            user.email.lowercase().contains(q) ||
            user.country.lowercase().contains(q)
        }
    }

  val activeCount = uiState.adminUsers.count { it.active }
  val adminCount = uiState.adminUsers.count { it.role == UserRole.ADMIN }

  LazyColumn(
    modifier = Modifier.fillMaxSize(),
    contentPadding = PaddingValues(16.dp),
    verticalArrangement = Arrangement.spacedBy(12.dp),
  ) {
    item {
      OutlinedTextField(
        value = searchQuery,
        onValueChange = { searchQuery = it },
        label = { Text("Rechercher un utilisateur (nom, e-mail, pays)") },
        leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
        singleLine = true,
        modifier = Modifier.fillMaxWidth().testTag("admin_users_search_input"),
      )
    }

    item {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        StatusPill(
          text = "${uiState.adminUsers.size} compte(s)",
          containerColor = MaterialTheme.colorScheme.primaryContainer,
          contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
        )
        StatusPill(
          text = "$activeCount actif(s)",
          containerColor = StatusSuccess.copy(alpha = 0.15f),
          contentColor = StatusSuccess,
        )
        StatusPill(
          text = "$adminCount admin(s)",
          containerColor = StatusInfo.copy(alpha = 0.15f),
          contentColor = StatusInfo,
        )
      }
    }

    uiState.adminUsersError?.let { err ->
      item {
        Surface(
          shape = RoundedCornerShape(12.dp),
          color = MaterialTheme.colorScheme.errorContainer,
          modifier = Modifier.fillMaxWidth(),
        ) {
          Text(
            text = err,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onErrorContainer,
            modifier = Modifier.padding(12.dp),
          )
        }
      }
    }

    if (filteredUsers.isEmpty()) {
      item {
        Card(
          modifier = Modifier.fillMaxWidth(),
          colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        ) {
          Text(
            text = "Aucun compte utilisateur trouvé dans Cloud Firestore.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(16.dp),
          )
        }
      }
    } else {
      items(filteredUsers, key = { it.uid }) { user ->
        val isCurrentSelf = user.uid == uiState.currentUid
        Card(
          modifier = Modifier.fillMaxWidth().testTag("admin_user_card_${user.uid}"),
          colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
          border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)),
        ) {
          Column(
            modifier = Modifier.fillMaxWidth().padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
          ) {
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Column(modifier = Modifier.weight(1f)) {
                Text(
                  text =
                    if (isCurrentSelf) "${user.displayName} (Vous)"
                    else user.displayName.ifBlank { "Utilisateur" },
                  style = MaterialTheme.typography.titleMedium,
                  fontWeight = FontWeight.Bold,
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis,
                )
                Text(
                  text = user.email.ifBlank { user.uid },
                  style = MaterialTheme.typography.bodySmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis,
                )
                if (user.country.isNotBlank()) {
                  Text(
                    text = "Pays : ${user.country}",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary,
                  )
                }
              }
              Column(
                horizontalAlignment = Alignment.End,
                verticalArrangement = Arrangement.spacedBy(4.dp),
              ) {
                StatusPill(
                  text = user.role.label,
                  containerColor =
                    if (user.role == UserRole.ADMIN) StatusInfo.copy(alpha = 0.16f)
                    else MaterialTheme.colorScheme.surfaceVariant,
                  contentColor =
                    if (user.role == UserRole.ADMIN) StatusInfo
                    else MaterialTheme.colorScheme.onSurfaceVariant,
                )
                StatusPill(
                  text = if (user.active) "Actif" else "Désactivé",
                  containerColor =
                    if (user.active) StatusSuccess.copy(alpha = 0.16f)
                    else StatusDanger.copy(alpha = 0.16f),
                  contentColor = if (user.active) StatusSuccess else StatusDanger,
                )
              }
            }

            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically,
            ) {
              StatusPill(
                text = if (user.isEmailVerified) "E-mail vérifié" else "E-mail non vérifié",
                containerColor =
                  if (user.isEmailVerified) StatusSuccess.copy(alpha = 0.12f)
                  else StatusWarning.copy(alpha = 0.16f),
                contentColor = if (user.isEmailVerified) StatusSuccess else StatusWarning,
              )
              Text(
                text = "UID : ${user.uid.take(8)}…",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }

            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
              OutlinedButton(
                onClick = { pendingActiveToggleTarget = user },
                enabled = !isCurrentSelf,
                colors =
                  if (user.active) {
                    ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error)
                  } else {
                    ButtonDefaults.outlinedButtonColors(contentColor = StatusSuccess)
                  },
                modifier =
                  Modifier.weight(1f)
                    .minimumInteractiveComponentSize()
                    .testTag("admin_user_toggle_active_${user.uid}"),
              ) {
                Icon(
                  imageVector = if (user.active) Icons.Filled.Block else Icons.Filled.CheckCircle,
                  contentDescription = null,
                  modifier = Modifier.size(16.dp),
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text(if (user.active) "Désactiver" else "Activer", maxLines = 1)
              }
              OutlinedButton(
                onClick = { pendingRoleToggleTarget = user },
                enabled = !(isCurrentSelf && user.role == UserRole.ADMIN),
                modifier =
                  Modifier.weight(1f)
                    .minimumInteractiveComponentSize()
                    .testTag("admin_user_toggle_role_${user.uid}"),
              ) {
                Icon(
                  imageVector = Icons.Filled.AdminPanelSettings,
                  contentDescription = null,
                  modifier = Modifier.size(16.dp),
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text(
                  if (user.role == UserRole.ADMIN) "Retirer Admin" else "Passer Admin",
                  maxLines = 1,
                )
              }
            }
          }
        }
      }
    }
  }

  pendingActiveToggleTarget?.let { target ->
    AlertDialog(
      onDismissRequest = { pendingActiveToggleTarget = null },
      title = {
        Text(
          if (target.active) "Désactiver ce compte ?" else "Réactiver ce compte ?"
        )
      },
      text = {
        Text(
          if (target.active) {
            "Le compte de ${target.displayName} (${target.email}) ne pourra plus accéder à ses données ni écrire dans Cloud Firestore tant qu'il reste désactivé."
          } else {
            "Réactiver le compte de ${target.displayName} (${target.email}) ?"
          }
        )
      },
      confirmButton = {
        Button(
          onClick = {
            onToggleUserActive(target)
            pendingActiveToggleTarget = null
          },
          colors =
            if (target.active) {
              ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
            } else {
              ButtonDefaults.buttonColors()
            },
        ) {
          Text(if (target.active) "Désactiver" else "Activer")
        }
      },
      dismissButton = {
        TextButton(onClick = { pendingActiveToggleTarget = null }) { Text("Annuler") }
      },
    )
  }

  pendingRoleToggleTarget?.let { target ->
    val willPromote = target.role != UserRole.ADMIN
    AlertDialog(
      onDismissRequest = { pendingRoleToggleTarget = null },
      title = {
        Text(
          if (willPromote) "Promouvoir administrateur ?" else "Retirer le rôle administrateur ?"
        )
      },
      text = {
        Text(
          if (willPromote) {
            "${target.displayName} (${target.email}) pourra gérer les utilisateurs et paramètres administrateur côté serveur."
          } else {
            "${target.displayName} (${target.email}) redeviendra utilisateur standard."
          }
        )
      },
      confirmButton = {
        Button(
          onClick = {
            onToggleUserRole(target)
            pendingRoleToggleTarget = null
          }
        ) {
          Text("Confirmer")
        }
      },
      dismissButton = {
        TextButton(onClick = { pendingRoleToggleTarget = null }) { Text("Annuler") }
      },
    )
  }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AdminListsTab(
  uiState: MainUiState,
  onSaveCountries: (List<String>) -> Unit,
  onSavePacks: (List<MembershipPack>) -> Unit,
  onSaveCategories: (List<String>) -> Unit,
  onSaveTemplates: (List<MessageTemplate>) -> Unit,
) {
  var showAddCountry by remember { mutableStateOf(false) }
  var showAddCategory by remember { mutableStateOf(false) }
  var showPackDialog by remember { mutableStateOf(false) }
  var editingPack by remember { mutableStateOf<MembershipPack?>(null) }
  var showTemplateDialog by remember { mutableStateOf(false) }
  var editingTemplate by remember { mutableStateOf<MessageTemplate?>(null) }

  var deleteCountryTarget by remember { mutableStateOf<String?>(null) }
  var deleteCategoryTarget by remember { mutableStateOf<String?>(null) }
  var deletePackTarget by remember { mutableStateOf<MembershipPack?>(null) }
  var deleteTemplateTarget by remember { mutableStateOf<MessageTemplate?>(null) }

  LazyColumn(
    modifier = Modifier.fillMaxSize(),
    contentPadding = PaddingValues(16.dp),
    verticalArrangement = Arrangement.spacedBy(18.dp),
  ) {
    // Countries
    item {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Text("Pays (${uiState.countries.size})", style = MaterialTheme.typography.titleMedium)
        OutlinedButton(onClick = { showAddCountry = true }) {
          Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp))
          Text("Ajouter")
        }
      }
      Spacer(modifier = Modifier.height(6.dp))
      FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        uiState.countries.forEach { country ->
          InputChip(
            selected = false,
            onClick = {},
            label = { Text(country) },
            trailingIcon = {
              IconButton(
                onClick = { deleteCountryTarget = country },
                modifier = Modifier.size(20.dp),
              ) {
                Icon(Icons.Filled.Close, contentDescription = "Supprimer", modifier = Modifier.size(14.dp))
              }
            },
          )
        }
      }
    }

    // Categories
    item {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Text(
          "Catégories de produits (${uiState.categories.size})",
          style = MaterialTheme.typography.titleMedium,
        )
        OutlinedButton(onClick = { showAddCategory = true }) {
          Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp))
          Text("Ajouter")
        }
      }
      Spacer(modifier = Modifier.height(6.dp))
      FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        uiState.categories.forEach { cat ->
          InputChip(
            selected = false,
            onClick = {},
            label = { Text(cat) },
            trailingIcon = {
              IconButton(
                onClick = { deleteCategoryTarget = cat },
                modifier = Modifier.size(20.dp),
              ) {
                Icon(Icons.Filled.Close, contentDescription = "Supprimer", modifier = Modifier.size(14.dp))
              }
            },
          )
        }
      }
    }

    // Membership Packs
    item {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Text("Packs d'adhésion (${uiState.packs.size})", style = MaterialTheme.typography.titleMedium)
        OutlinedButton(
          onClick = {
            editingPack = null
            showPackDialog = true
          }
        ) {
          Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp))
          Text("Ajouter")
        }
      }
    }
    items(uiState.packs, key = { it.id }) { pack ->
      Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)),
      ) {
        Row(
          modifier = Modifier.fillMaxWidth().padding(12.dp),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Column(modifier = Modifier.weight(1f)) {
            Text(pack.name, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
            Text(
              Formatters.formatCurrency(pack.amount, uiState.settings.currencySymbol),
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.primary,
            )
          }
          IconButton(
            onClick = {
              editingPack = pack
              showPackDialog = true
            }
          ) {
            Icon(Icons.Filled.Edit, contentDescription = "Modifier")
          }
          IconButton(onClick = { deletePackTarget = pack }) {
            Icon(Icons.Filled.Delete, contentDescription = "Supprimer", tint = MaterialTheme.colorScheme.error)
          }
        }
      }
    }

    // Message Templates
    item {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Text(
          "Modèles de messages (${uiState.templates.size})",
          style = MaterialTheme.typography.titleMedium,
        )
        OutlinedButton(
          onClick = {
            editingTemplate = null
            showTemplateDialog = true
          }
        ) {
          Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp))
          Text("Ajouter")
        }
      }
    }
    items(uiState.templates, key = { it.id }) { tpl ->
      Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)),
      ) {
        Column(modifier = Modifier.fillMaxWidth().padding(12.dp)) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Column(modifier = Modifier.weight(1f)) {
              Text(tpl.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
              Text(
                tpl.reason.label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.primary,
              )
            }
            IconButton(
              onClick = {
                editingTemplate = tpl
                showTemplateDialog = true
              }
            ) {
              Icon(Icons.Filled.Edit, contentDescription = "Modifier")
            }
            IconButton(onClick = { deleteTemplateTarget = tpl }) {
              Icon(Icons.Filled.Delete, contentDescription = "Supprimer", tint = MaterialTheme.colorScheme.error)
            }
          }
          Text(
            text = tpl.body,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
      }
    }
  }

  if (showAddCountry) {
    AddSimpleTextDialog(
      title = "Ajouter un pays",
      label = "Nom du pays",
      onDismiss = { showAddCountry = false },
      onAdd = { item ->
        if (!uiState.countries.contains(item)) onSaveCountries(uiState.countries + item)
        showAddCountry = false
      },
    )
  }

  if (showAddCategory) {
    AddSimpleTextDialog(
      title = "Ajouter une catégorie",
      label = "Nom de la catégorie",
      onDismiss = { showAddCategory = false },
      onAdd = { item ->
        if (!uiState.categories.contains(item)) onSaveCategories(uiState.categories + item)
        showAddCategory = false
      },
    )
  }

  if (showPackDialog) {
    PackFormDialog(
      initial = editingPack,
      currencySymbol = uiState.settings.currencySymbol,
      onDismiss = { showPackDialog = false },
      onSave = { saved ->
        val updated =
          if (uiState.packs.any { it.id == saved.id })
            uiState.packs.map { if (it.id == saved.id) saved else it }
          else uiState.packs + saved
        onSavePacks(updated)
        showPackDialog = false
      },
    )
  }

  if (showTemplateDialog) {
    TemplateFormDialog(
      initial = editingTemplate,
      onDismiss = { showTemplateDialog = false },
      onSave = { saved ->
        val updated =
          if (uiState.templates.any { it.id == saved.id })
            uiState.templates.map { if (it.id == saved.id) saved else it }
          else uiState.templates + saved
        onSaveTemplates(updated)
        showTemplateDialog = false
      },
    )
  }

  deleteCountryTarget?.let { target ->
    ConfirmDeleteDialog(
      title = "Supprimer ce pays ?",
      message = "Retirer « $target » de la liste ?",
      onConfirm = {
        onSaveCountries(uiState.countries.filterNot { it == target })
        deleteCountryTarget = null
      },
      onDismiss = { deleteCountryTarget = null },
    )
  }

  deleteCategoryTarget?.let { target ->
    ConfirmDeleteDialog(
      title = "Supprimer cette catégorie ?",
      message = "Retirer « $target » de la liste ?",
      onConfirm = {
        onSaveCategories(uiState.categories.filterNot { it == target })
        deleteCategoryTarget = null
      },
      onDismiss = { deleteCategoryTarget = null },
    )
  }

  deletePackTarget?.let { target ->
    ConfirmDeleteDialog(
      title = "Supprimer ce pack ?",
      message = "Retirer le pack « ${target.name} » ?",
      onConfirm = {
        onSavePacks(uiState.packs.filterNot { it.id == target.id })
        deletePackTarget = null
      },
      onDismiss = { deletePackTarget = null },
    )
  }

  deleteTemplateTarget?.let { target ->
    ConfirmDeleteDialog(
      title = "Supprimer ce modèle ?",
      message = "Retirer le modèle « ${target.title} » ?",
      onConfirm = {
        onSaveTemplates(uiState.templates.filterNot { it.id == target.id })
        deleteTemplateTarget = null
      },
      onDismiss = { deleteTemplateTarget = null },
    )
  }
}

@Composable
private fun AdminDataTab(
  onExportBackupJson: suspend () -> String,
  onImportBackupJson: (String) -> Unit,
  onExportMembersCsv: suspend () -> String,
  onExportSalesCsv: suspend () -> String,
  onExportCommissionsCsv: suspend () -> String,
  onResetAllData: () -> Unit,
) {
  val context = LocalContext.current
  val scope = rememberCoroutineScope()
  var pendingContentToWrite by remember { mutableStateOf<String?>(null) }
  var pendingImportJson by remember { mutableStateOf<String?>(null) }
  var showResetDialog by remember { mutableStateOf(false) }

  fun writeToUri(uri: Uri, content: String) {
    runCatching {
      context.contentResolver.openOutputStream(uri)?.use { stream ->
        stream.write(content.toByteArray(Charsets.UTF_8))
      }
    }
  }

  val exportJsonLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
      val content = pendingContentToWrite
      if (uri != null && content != null) writeToUri(uri, content)
      pendingContentToWrite = null
    }

  val exportCsvLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/csv")) { uri ->
      val content = pendingContentToWrite
      if (uri != null && content != null) writeToUri(uri, content)
      pendingContentToWrite = null
    }

  val importJsonLauncher =
    rememberLauncherForActivityResult(
      ActivityResultContracts.OpenDocument()
    ) { uri ->
      if (uri != null) {
        val raw =
          runCatching {
            context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
          }.getOrNull()
        if (!raw.isNullOrBlank()) {
          pendingImportJson = raw
        }
      }
    }

  LazyColumn(
    modifier = Modifier.fillMaxSize(),
    contentPadding = PaddingValues(16.dp),
    verticalArrangement = Arrangement.spacedBy(12.dp),
  ) {
    item {
      Text("Sauvegarde complète (JSON)", style = MaterialTheme.typography.titleMedium)
    }
    item {
      Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Button(
          onClick = {
            scope.launch {
              pendingContentToWrite = onExportBackupJson()
              exportJsonLauncher.launch("longrich_pro_sauvegarde.json")
            }
          },
          modifier = Modifier.weight(1f).minimumInteractiveComponentSize().testTag("export_json_btn"),
        ) {
          Icon(Icons.Filled.Download, contentDescription = null)
          Spacer(modifier = Modifier.width(6.dp))
          Text("Exporter JSON")
        }
        OutlinedButton(
          onClick = {
            importJsonLauncher.launch(arrayOf("application/json", "text/plain", "*/*"))
          },
          modifier = Modifier.weight(1f).minimumInteractiveComponentSize().testTag("import_json_btn"),
        ) {
          Icon(Icons.Filled.Upload, contentDescription = null)
          Spacer(modifier = Modifier.width(6.dp))
          Text("Restaurer JSON")
        }
      }
    }

    item {
      Spacer(modifier = Modifier.height(6.dp))
      Text("Exports tableur (CSV)", style = MaterialTheme.typography.titleMedium)
    }
    item {
      OutlinedButton(
        onClick = {
          scope.launch {
            pendingContentToWrite = onExportMembersCsv()
            exportCsvLauncher.launch("filleuls_longrich.csv")
          }
        },
        modifier = Modifier.fillMaxWidth().minimumInteractiveComponentSize().testTag("export_members_csv_btn"),
      ) {
        Icon(Icons.Filled.Download, contentDescription = null)
        Spacer(modifier = Modifier.width(8.dp))
        Text("Exporter les filleuls (CSV)")
      }
    }
    item {
      OutlinedButton(
        onClick = {
          scope.launch {
            pendingContentToWrite = onExportSalesCsv()
            exportCsvLauncher.launch("ventes_longrich.csv")
          }
        },
        modifier = Modifier.fillMaxWidth().minimumInteractiveComponentSize().testTag("export_sales_csv_btn"),
      ) {
        Icon(Icons.Filled.Download, contentDescription = null)
        Spacer(modifier = Modifier.width(8.dp))
        Text("Exporter les ventes (CSV)")
      }
    }
    item {
      OutlinedButton(
        onClick = {
          scope.launch {
            pendingContentToWrite = onExportCommissionsCsv()
            exportCsvLauncher.launch("commissions_longrich.csv")
          }
        },
        modifier = Modifier.fillMaxWidth().minimumInteractiveComponentSize().testTag("export_commissions_csv_btn"),
      ) {
        Icon(Icons.Filled.Download, contentDescription = null)
        Spacer(modifier = Modifier.width(8.dp))
        Text("Exporter les commissions & retraits (CSV)")
      }
    }

    item {
      Spacer(modifier = Modifier.height(10.dp))
      Text("Zone sensible", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.error)
      Spacer(modifier = Modifier.height(6.dp))
      Button(
        onClick = { showResetDialog = true },
        colors =
          ButtonDefaults.buttonColors(
            containerColor = MaterialTheme.colorScheme.error,
            contentColor = MaterialTheme.colorScheme.onError,
          ),
        modifier = Modifier.fillMaxWidth().minimumInteractiveComponentSize().testTag("reset_all_data_btn"),
      ) {
        Icon(Icons.Filled.DeleteForever, contentDescription = null)
        Spacer(modifier = Modifier.width(8.dp))
        Text("Remise à zéro complète")
      }
    }
  }

  pendingImportJson?.let { raw ->
    AlertDialog(
      onDismissRequest = { pendingImportJson = null },
      title = { Text("Restaurer cette sauvegarde ?") },
      text = {
        Text(
          "L'importation remplacera vos données actuelles par le contenu du fichier JSON sélectionné et les synchronisera avec Cloud Firestore."
        )
      },
      confirmButton = {
        Button(
          onClick = {
            onImportBackupJson(raw)
            pendingImportJson = null
          }
        ) {
          Text("Restaurer")
        }
      },
      dismissButton = {
        TextButton(onClick = { pendingImportJson = null }) { Text("Annuler") }
      },
    )
  }

  if (showResetDialog) {
    DoubleResetConfirmationDialog(
      onDismiss = { showResetDialog = false },
      onFinalConfirm = {
        onResetAllData()
        showResetDialog = false
      },
    )
  }
}

@Composable
private fun AdminSecurityAndJournalTab(
  uiState: MainUiState,
  appCheckTestStatus: String?,
  onSetupOrChangePin: (String, String) -> Unit,
  onDisablePin: () -> Unit,
  onRefreshEmailVerification: () -> Unit,
  onResendVerificationEmail: () -> Unit,
  onSendPasswordReset: () -> Unit,
  onTestAppCheckToken: () -> Unit,
) {
  val context = LocalContext.current
  val appCheckInfo = remember(context) { getAppCheckDiagnosticInfo(context) }

  var newPin by remember { mutableStateOf("") }
  var confirmNewPin by remember { mutableStateOf("") }

  LazyColumn(
    modifier = Modifier.fillMaxSize(),
    contentPadding = PaddingValues(16.dp),
    verticalArrangement = Arrangement.spacedBy(12.dp),
  ) {
    // App Check Diagnostics Card
    item {
      Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)),
      ) {
        Column(
          modifier = Modifier.fillMaxWidth().padding(14.dp),
          verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Row(
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
              Icon(
                imageVector = Icons.Filled.VerifiedUser,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
              )
              Text("Firebase App Check", style = MaterialTheme.typography.titleMedium)
            }
            StatusPill(
              text = if (appCheckInfo.isInitialized) "Initialisé" else "Non initialisé",
              containerColor =
                if (appCheckInfo.isInitialized) StatusSuccess.copy(alpha = 0.16f)
                else StatusDanger.copy(alpha = 0.16f),
              contentColor = if (appCheckInfo.isInitialized) StatusSuccess else StatusDanger,
            )
          }

          Text(
            text = "Projet : ${appCheckInfo.projectId}\nPackage : ${appCheckInfo.packageName}\nFournisseur : ${appCheckInfo.providerName}",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )

          Surface(
            shape = RoundedCornerShape(10.dp),
            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
            modifier = Modifier.fillMaxWidth(),
          ) {
            Text(
              text = appCheckInfo.consoleInstructions,
              style = MaterialTheme.typography.labelSmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
              modifier = Modifier.padding(10.dp),
            )
          }

          appCheckTestStatus?.let { status ->
            Text(
              text = status,
              style = MaterialTheme.typography.bodySmall,
              fontWeight = FontWeight.Medium,
              color =
                if (status.startsWith("Jeton App Check valide")) StatusSuccess
                else MaterialTheme.colorScheme.error,
            )
          }

          Button(
            onClick = onTestAppCheckToken,
            modifier = Modifier.fillMaxWidth().minimumInteractiveComponentSize().testTag("test_app_check_btn"),
          ) {
            Icon(Icons.Filled.Security, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(6.dp))
            Text("Tester le jeton App Check")
          }
        }
      }
    }

    // Firebase Account Status Card
    item {
      val profile = uiState.userProfile
      Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)),
      ) {
        Column(
          modifier = Modifier.fillMaxWidth().padding(14.dp),
          verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          Text("Session Firebase & vérification", style = MaterialTheme.typography.titleMedium)
          Text(
            text =
              "Compte : ${profile?.email.orEmpty()} (${profile?.country.orEmpty()})\nUID : ${uiState.currentUid}",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            OutlinedButton(
              onClick = onRefreshEmailVerification,
              modifier = Modifier.weight(1f).minimumInteractiveComponentSize(),
            ) {
              Icon(Icons.Filled.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
              Spacer(modifier = Modifier.width(4.dp))
              Text("Actualiser e-mail", maxLines = 1)
            }
            if (!uiState.isEmailVerified) {
              OutlinedButton(
                onClick = onResendVerificationEmail,
                modifier = Modifier.weight(1f).minimumInteractiveComponentSize(),
              ) {
                Text("Renvoyer lien", maxLines = 1)
              }
            }
          }
          OutlinedButton(
            onClick = onSendPasswordReset,
            modifier = Modifier.fillMaxWidth().minimumInteractiveComponentSize(),
          ) {
            Text("Réinitialiser mon mot de passe par e-mail")
          }
        }
      }
    }

    // PIN Lock Setup Card (per-UID)
    item {
      Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)),
      ) {
        Column(
          modifier = Modifier.fillMaxWidth().padding(14.dp),
          verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Row(
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
              Icon(Icons.Filled.Lock, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
              Text("Verrouillage PIN (5 chiffres)", style = MaterialTheme.typography.titleMedium)
            }
            StatusPill(
              text = if (uiState.hasPin) "PIN actif" else "Non configuré",
              containerColor =
                if (uiState.hasPin) StatusSuccess.copy(alpha = 0.16f)
                else MaterialTheme.colorScheme.surfaceVariant,
              contentColor =
                if (uiState.hasPin) StatusSuccess else MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
          ) {
            OutlinedTextField(
              value = newPin,
              onValueChange = { newPin = it.filter { ch -> ch.isDigit() }.take(5) },
              label = { Text("Nouveau PIN (5 chiffres)") },
              keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
              singleLine = true,
              modifier = Modifier.weight(1f).testTag("change_pin_new"),
            )
            OutlinedTextField(
              value = confirmNewPin,
              onValueChange = { confirmNewPin = it.filter { ch -> ch.isDigit() }.take(5) },
              label = { Text("Confirmer PIN") },
              keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
              singleLine = true,
              modifier = Modifier.weight(1f).testTag("change_pin_confirm"),
            )
          }
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            Button(
              onClick = {
                onSetupOrChangePin(newPin, confirmNewPin)
                newPin = ""
                confirmNewPin = ""
              },
              modifier = Modifier.weight(1f).minimumInteractiveComponentSize().testTag("save_pin_btn"),
            ) {
              Text("Enregistrer le PIN")
            }
            if (uiState.hasPin) {
              OutlinedButton(
                onClick = onDisablePin,
                modifier = Modifier.weight(1f).minimumInteractiveComponentSize().testTag("disable_pin_btn"),
              ) {
                Text("Désactiver PIN")
              }
            }
          }
        }
      }
    }

    item {
      Text(
        text = "Journal d'activité (${uiState.activityLogs.size})",
        style = MaterialTheme.typography.titleMedium,
      )
    }

    if (uiState.activityLogs.isEmpty()) {
      item {
        Text(
          text = "Aucune action enregistrée pour le moment.",
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }
    } else {
      items(uiState.activityLogs, key = { it.id }) { log ->
        Card(
          modifier = Modifier.fillMaxWidth(),
          colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
          border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.4f)),
        ) {
          Column(modifier = Modifier.fillMaxWidth().padding(12.dp)) {
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
            ) {
              Text(
                text = log.title,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
              )
              Text(
                text = Formatters.formatDateTime(log.timestamp),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
            if (log.details.isNotBlank()) {
              Text(
                text = log.details,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
          }
        }
      }
    }
  }
}
