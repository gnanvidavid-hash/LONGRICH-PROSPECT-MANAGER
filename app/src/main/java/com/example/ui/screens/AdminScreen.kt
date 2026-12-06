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
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DeleteForever
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Upload
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.InputChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SecondaryTabRow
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
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.model.AppSettings
import com.example.model.MembershipPack
import com.example.model.MessageTemplate
import com.example.model.ThemeMode
import com.example.ui.MainUiState
import com.example.ui.components.ConfirmDeleteDialog
import com.example.ui.components.DropdownSelectorField
import com.example.ui.components.PasswordField
import com.example.util.Formatters
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AdminScreen(
  uiState: MainUiState,
  adminAuthError: String?,
  onUnlockAdmin: (String) -> Unit,
  onLockAdmin: () -> Unit,
  onClearAdminAuthError: () -> Unit,
  onSaveSettings: (AppSettings) -> Unit,
  onSaveCountries: (List<String>) -> Unit,
  onSavePacks: (List<MembershipPack>) -> Unit,
  onSaveCategories: (List<String>) -> Unit,
  onSaveTemplates: (List<MessageTemplate>) -> Unit,
  onChangePassword: (String, String, String) -> Unit,
  onChangePin: (String, String, String) -> Unit,
  onExportBackupJson: suspend () -> String,
  onImportBackupJson: (String) -> Unit,
  onExportMembersCsv: suspend () -> String,
  onExportSalesCsv: suspend () -> String,
  onExportCommissionsCsv: suspend () -> String,
  onResetAllData: () -> Unit,
) {
  if (!uiState.isAdminUnlocked) {
    AdminPasswordGate(
      error = adminAuthError,
      onUnlock = onUnlockAdmin,
      onClearError = onClearAdminAuthError,
    )
    return
  }

  var selectedTab by rememberSaveable { mutableIntStateOf(0) }

  Column(modifier = Modifier.fillMaxSize()) {
    Row(
      modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
      horizontalArrangement = Arrangement.SpaceBetween,
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Text(text = "Administration", style = MaterialTheme.typography.headlineMedium)
      OutlinedButton(
        onClick = onLockAdmin,
        modifier = Modifier.minimumInteractiveComponentSize().testTag("admin_lock_button"),
      ) {
        Icon(Icons.Filled.Lock, contentDescription = null, modifier = Modifier.size(18.dp))
        Spacer(modifier = Modifier.width(6.dp))
        Text("Verrouiller")
      }
    }

    SecondaryTabRow(selectedTabIndex = selectedTab) {
      Tab(selected = selectedTab == 0, onClick = { selectedTab = 0 }, text = { Text("Paramètres") })
      Tab(selected = selectedTab == 1, onClick = { selectedTab = 1 }, text = { Text("Listes") })
      Tab(selected = selectedTab == 2, onClick = { selectedTab = 2 }, text = { Text("Données") })
      Tab(selected = selectedTab == 3, onClick = { selectedTab = 3 }, text = { Text("Journal") })
    }

    when (selectedTab) {
      0 -> AdminSettingsTab(settings = uiState.settings, onSaveSettings = onSaveSettings)
      1 ->
        AdminListsTab(
          uiState = uiState,
          onSaveCountries = onSaveCountries,
          onSavePacks = onSavePacks,
          onSaveCategories = onSaveCategories,
          onSaveTemplates = onSaveTemplates,
        )
      2 ->
        AdminDataTab(
          onExportBackupJson = onExportBackupJson,
          onImportBackupJson = onImportBackupJson,
          onExportMembersCsv = onExportMembersCsv,
          onExportSalesCsv = onExportSalesCsv,
          onExportCommissionsCsv = onExportCommissionsCsv,
          onResetAllData = onResetAllData,
        )
      else ->
        AdminJournalAndSecurityTab(
          uiState = uiState,
          onChangePassword = onChangePassword,
          onChangePin = onChangePin,
        )
    }
  }
}

@Composable
private fun AdminPasswordGate(
  error: String?,
  onUnlock: (String) -> Unit,
  onClearError: () -> Unit,
) {
  var password by rememberSaveable { mutableStateOf("") }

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
        verticalArrangement = Arrangement.spacedBy(14.dp),
      ) {
        Surface(
          shape = RoundedCornerShape(16.dp),
          color = MaterialTheme.colorScheme.primaryContainer,
        ) {
          Icon(
            imageVector = Icons.Filled.AdminPanelSettings,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onPrimaryContainer,
            modifier = Modifier.padding(12.dp).size(32.dp),
          )
        }
        Text(
          text = "Espace administratif protégé",
          style = MaterialTheme.typography.titleLarge,
        )
        Text(
          text = "Saisissez votre mot de passe propriétaire pour accéder aux réglages et exports.",
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        PasswordField(
          value = password,
          onValueChange = {
            password = it
            if (error != null) onClearError()
          },
          label = "Mot de passe propriétaire",
          fieldTestTag = "admin_gate_password_input",
          toggleTestTag = "admin_gate_password_toggle",
          isError = error != null,
          errorText = error,
          imeAction = ImeAction.Done,
          onDone = { onUnlock(password) },
        )
        Button(
          onClick = { onUnlock(password) },
          modifier =
            Modifier.fillMaxWidth()
              .height(48.dp)
              .minimumInteractiveComponentSize()
              .testTag("admin_gate_unlock_button"),
        ) {
          Text("Accéder à l'administration")
        }
      }
    }
  }
}

@Composable
private fun AdminSettingsTab(
  settings: AppSettings,
  onSaveSettings: (AppSettings) -> Unit,
) {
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
          "L'importation remplacera vos données actuelles par le contenu du fichier JSON sélectionné."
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
private fun AdminJournalAndSecurityTab(
  uiState: MainUiState,
  onChangePassword: (String, String, String) -> Unit,
  onChangePin: (String, String, String) -> Unit,
) {
  var currentPass by remember { mutableStateOf("") }
  var newPass by remember { mutableStateOf("") }
  var confirmPass by remember { mutableStateOf("") }

  var pinCurrentPass by remember { mutableStateOf("") }
  var newPin by remember { mutableStateOf("") }
  var confirmNewPin by remember { mutableStateOf("") }

  LazyColumn(
    modifier = Modifier.fillMaxSize(),
    contentPadding = PaddingValues(16.dp),
    verticalArrangement = Arrangement.spacedBy(12.dp),
  ) {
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
          Text("Changer le code PIN (5 chiffres)", style = MaterialTheme.typography.titleMedium)
          PasswordField(
            value = pinCurrentPass,
            onValueChange = { pinCurrentPass = it },
            label = "Mot de passe du compte",
            fieldTestTag = "change_pin_current_pass",
            toggleTestTag = "change_pin_current_pass_toggle",
            imeAction = ImeAction.Next,
          )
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
          Button(
            onClick = {
              onChangePin(pinCurrentPass, newPin, confirmNewPin)
              pinCurrentPass = ""
              newPin = ""
              confirmNewPin = ""
            },
            modifier = Modifier.fillMaxWidth().minimumInteractiveComponentSize(),
          ) {
            Text("Mettre à jour le code PIN")
          }
        }
      }
    }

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
          Text("Changer le mot de passe du compte", style = MaterialTheme.typography.titleMedium)
          PasswordField(
            value = currentPass,
            onValueChange = { currentPass = it },
            label = "Mot de passe actuel",
            fieldTestTag = "change_pass_current",
            toggleTestTag = "change_pass_current_toggle",
            imeAction = ImeAction.Next,
          )
          PasswordField(
            value = newPass,
            onValueChange = { newPass = it },
            label = "Nouveau mot de passe",
            fieldTestTag = "change_pass_new",
            toggleTestTag = "change_pass_new_toggle",
            imeAction = ImeAction.Next,
          )
          PasswordField(
            value = confirmPass,
            onValueChange = { confirmPass = it },
            label = "Confirmer le nouveau mot de passe",
            fieldTestTag = "change_pass_confirm",
            toggleTestTag = "change_pass_confirm_toggle",
            imeAction = ImeAction.Done,
            onDone = {
              onChangePassword(currentPass, newPass, confirmPass)
              currentPass = ""
              newPass = ""
              confirmPass = ""
            },
          )
          Button(
            onClick = {
              onChangePassword(currentPass, newPass, confirmPass)
              currentPass = ""
              newPass = ""
              confirmPass = ""
            },
            modifier =
              Modifier.fillMaxWidth()
                .minimumInteractiveComponentSize()
                .testTag("change_pass_submit_button"),
          ) {
            Text("Mettre à jour le mot de passe")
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
