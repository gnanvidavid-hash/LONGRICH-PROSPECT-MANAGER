package com.example.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.BugReport
import androidx.compose.material.icons.filled.BusinessCenter
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CloudSync
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.HelpOutline
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockReset
import androidx.compose.material.icons.filled.ManageAccounts
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Upload
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.BuildConfig
import com.example.R
import com.example.ui.MainUiState
import com.example.ui.components.ConfirmDeleteDialog
import com.example.ui.components.StatusPill
import com.example.ui.theme.StatusDanger
import com.example.ui.theme.StatusSuccess
import com.example.ui.theme.StatusWarning
import com.example.util.AppCheckCoordinator
import kotlinx.coroutines.launch

@Composable
fun SettingsScreen(
  uiState: MainUiState,
  securityCheckStatus: String?,
  onBack: () -> Unit,
  onSyncNow: () -> Unit,
  onUpdateIdentity: (country: String, firstName: String, lastName: String, businessSystem: String) -> Unit,
  onAddBusinessSystem: (String) -> Unit = {},
  onRenameBusinessSystem: (String, String) -> Unit = { _, _ -> },
  onDeleteBusinessSystem: (String) -> Unit = {},
  onSelectBusinessSystem: (String) -> Unit = {},
  onSetupOrChangePin: (String, String) -> Unit,
  onDisablePin: () -> Unit,
  onLockApp: () -> Unit,
  onRefreshEmailVerification: () -> Unit,
  onResendVerificationEmail: () -> Unit,
  onSendPasswordReset: () -> Unit,
  onCheckAccountSecurity: () -> Unit,
  onOpenDeveloperDiagnostic: () -> Unit = {},
  onExportBackupJson: suspend () -> String,
  onImportBackupJson: (String) -> Unit,
  onExportMembersCsv: suspend () -> String,
  onExportSalesCsv: suspend () -> String,
  onOpenAdmin: () -> Unit,
  onSignOut: () -> Unit,
  onNotifyMessage: (String) -> Unit,
) {
  val context = LocalContext.current
  val scope = rememberCoroutineScope()
  val profile = uiState.userProfile
  val isProtectionReady = remember { AppCheckCoordinator.isConfigured() }

  var firstName by rememberSaveable { mutableStateOf(profile?.firstName.orEmpty()) }
  var lastName by rememberSaveable { mutableStateOf(profile?.lastName.orEmpty()) }
  var country by rememberSaveable { mutableStateOf(profile?.country.orEmpty()) }
  var businessSystem by rememberSaveable {
    mutableStateOf(
      profile?.businessSystem.orEmpty().ifBlank { uiState.settings.activeBusinessSystem }
    )
  }

  var showAddSystemDialog by remember { mutableStateOf(false) }
  var newSystemInput by remember { mutableStateOf("") }
  var renameTargetSystem by remember { mutableStateOf<String?>(null) }
  var renameSystemInput by remember { mutableStateOf("") }
  var deleteTargetSystem by remember { mutableStateOf<String?>(null) }

  LaunchedEffect(profile?.firstName, profile?.lastName, profile?.country, profile?.businessSystem, uiState.settings.activeBusinessSystem) {
    if (profile != null) {
      if (firstName.isBlank()) firstName = profile.firstName
      if (lastName.isBlank()) lastName = profile.lastName
      if (country.isBlank()) country = profile.country
      if (businessSystem.isBlank()) {
        businessSystem = profile.businessSystem.ifBlank { uiState.settings.activeBusinessSystem }
      }
    }
  }

  var newPin by rememberSaveable { mutableStateOf("") }
  var confirmPin by rememberSaveable { mutableStateOf("") }

  var pendingContentToWrite by remember { mutableStateOf<String?>(null) }
  var pendingImportJson by remember { mutableStateOf<String?>(null) }

  fun writeToUri(uri: Uri, content: String) {
    runCatching {
      context.contentResolver.openOutputStream(uri)?.use { stream ->
        stream.write(content.toByteArray(Charsets.UTF_8))
      }
      onNotifyMessage("Fichier enregistré avec succès.")
    }.onFailure {
      onNotifyMessage("Impossible d'enregistrer le fichier.")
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
    rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
      if (uri != null) {
        val raw =
          runCatching {
            context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
          }.getOrNull()
        if (!raw.isNullOrBlank()) {
          pendingImportJson = raw
        } else {
          onNotifyMessage("Fichier illisible ou vide.")
        }
      }
    }

  Column(modifier = Modifier.fillMaxSize()) {
    Row(
      modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 10.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      IconButton(
        onClick = onBack,
        modifier = Modifier.minimumInteractiveComponentSize().testTag("settings_back_btn"),
      ) {
        Icon(
          imageVector = Icons.AutoMirrored.Filled.ArrowBack,
          contentDescription = "Retour",
        )
      }
      Column(modifier = Modifier.weight(1f)) {
        Text(text = "Paramètres", style = MaterialTheme.typography.headlineSmall)
        Text(
          text = "PROSPECT MANAGER",
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }
    }

    LazyColumn(
      modifier = Modifier.fillMaxSize(),
      contentPadding = PaddingValues(16.dp),
      verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
      // 1. Mon compte
      item {
        SettingsSectionCard(
          title = "Mon compte",
          icon = Icons.Filled.Person,
        ) {
          Text(
            text = profile?.displayName?.ifBlank { uiState.settings.displayName }
              ?: uiState.settings.displayName,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
          )
          Text(
            text =
              listOf(
                profile?.email?.takeIf { it.isNotBlank() },
                profile?.country?.takeIf { it.isNotBlank() },
                uiState.settings.activeBusinessSystem.takeIf { it.isNotBlank() },
              ).filterNotNull().joinToString(" • ").ifBlank { "Compte actif" },
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )

          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            StatusPill(
              text = if (uiState.isEmailVerified) "E-mail vérifié" else "E-mail à vérifier",
              containerColor =
                if (uiState.isEmailVerified) StatusSuccess.copy(alpha = 0.14f)
                else StatusWarning.copy(alpha = 0.16f),
              contentColor = if (uiState.isEmailVerified) StatusSuccess else StatusWarning,
            )
            if (!uiState.isEmailVerified) {
              Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                TextButton(onClick = onRefreshEmailVerification) { Text("Actualiser") }
                TextButton(onClick = onResendVerificationEmail) { Text("Renvoyer") }
              }
            } else {
              TextButton(onClick = onRefreshEmailVerification) {
                Icon(Icons.Filled.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(4.dp))
                Text("Actualiser")
              }
            }
          }

          OutlinedButton(
            onClick = onSignOut,
            colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
            modifier = Modifier.fillMaxWidth().minimumInteractiveComponentSize().testTag("settings_sign_out_btn"),
          ) {
            Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(8.dp))
            Text("Se déconnecter")
          }
        }
      }

      // 2. Sécurité du compte
      item {
        SettingsSectionCard(
          title = "Sécurité du compte",
          icon = Icons.Filled.Security,
          trailing = {
            StatusPill(
              text = if (isProtectionReady) "Protégé" else "En attente",
              containerColor =
                if (isProtectionReady) StatusSuccess.copy(alpha = 0.15f)
                else StatusDanger.copy(alpha = 0.15f),
              contentColor = if (isProtectionReady) StatusSuccess else StatusDanger,
            )
          },
        ) {
          Text(
            text = "Protection du compte, vérification d'accès et verrouillage rapide par code PIN.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )

          securityCheckStatus?.let { status ->
            Text(
              text = status,
              style = MaterialTheme.typography.bodySmall,
              fontWeight = FontWeight.Medium,
              color =
                if (status.startsWith("Sécurité du compte vérifiée")) StatusSuccess
                else MaterialTheme.colorScheme.error,
            )
          }

          OutlinedButton(
            onClick = onCheckAccountSecurity,
            modifier = Modifier.fillMaxWidth().minimumInteractiveComponentSize().testTag("settings_security_check_btn"),
          ) {
            Icon(Icons.Filled.Security, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(8.dp))
            Text("Vérifier la sécurité du compte")
          }

          if (BuildConfig.DEBUG || uiState.isAdminUser) {
            OutlinedButton(
              onClick = onOpenDeveloperDiagnostic,
              modifier = Modifier.fillMaxWidth().minimumInteractiveComponentSize().testTag("settings_diagnostic_btn"),
            ) {
              Icon(Icons.Filled.BugReport, contentDescription = null, modifier = Modifier.size(18.dp))
              Spacer(modifier = Modifier.width(8.dp))
              Text("Diagnostic App Check & SHA-256")
            }
          }

          OutlinedButton(
            onClick = onSendPasswordReset,
            modifier = Modifier.fillMaxWidth().minimumInteractiveComponentSize().testTag("settings_reset_password_btn"),
          ) {
            Icon(Icons.Filled.LockReset, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(8.dp))
            Text("Modifier ou réinitialiser mon mot de passe")
          }

          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Text("Code PIN (4 à 6 chiffres)", style = MaterialTheme.typography.titleSmall)
            StatusPill(
              text = if (uiState.hasPin) "PIN actif" else "Non configuré",
              containerColor =
                if (uiState.hasPin) StatusSuccess.copy(alpha = 0.14f)
                else MaterialTheme.colorScheme.surfaceVariant,
              contentColor =
                if (uiState.hasPin) StatusSuccess else MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
          Text(
            text = "Saisie numérique locale de 4 à 6 chiffres (distinct d'un code de vérification e-mail).",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )

          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            OutlinedTextField(
              value = newPin,
              onValueChange = { newPin = it.filter { ch -> ch.isDigit() }.take(6) },
              label = { Text("Nouveau PIN (4-6)") },
              keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
              singleLine = true,
              modifier = Modifier.weight(1f).testTag("settings_pin_new_input"),
            )
            OutlinedTextField(
              value = confirmPin,
              onValueChange = { confirmPin = it.filter { ch -> ch.isDigit() }.take(6) },
              label = { Text("Confirmer") },
              keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
              singleLine = true,
              modifier = Modifier.weight(1f).testTag("settings_pin_confirm_input"),
            )
          }

          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            Button(
              onClick = {
                onSetupOrChangePin(newPin, confirmPin)
                newPin = ""
                confirmPin = ""
              },
              enabled = newPin.length in 4..6 && newPin == confirmPin,
              modifier = Modifier.weight(1f).minimumInteractiveComponentSize().testTag("settings_save_pin_btn"),
            ) {
              Text("Enregistrer PIN", maxLines = 1)
            }
            if (uiState.hasPin) {
              OutlinedButton(
                onClick = onLockApp,
                modifier = Modifier.weight(1f).minimumInteractiveComponentSize(),
              ) {
                Icon(Icons.Filled.Lock, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(4.dp))
                Text("Verrouiller", maxLines = 1)
              }
            }
          }

          if (uiState.hasPin) {
            TextButton(
              onClick = onDisablePin,
              modifier = Modifier.fillMaxWidth(),
            ) {
              Text("Désactiver le code PIN", color = MaterialTheme.colorScheme.error)
            }
          }
        }
      }

      // 3. Synchronisation des données
      item {
        SettingsSectionCard(
          title = "Synchronisation des données",
          icon = Icons.Filled.CloudSync,
          trailing = {
            StatusPill(
              text = if (uiState.isOnline) "En ligne" else "Hors connexion",
              containerColor =
                if (uiState.isOnline) StatusSuccess.copy(alpha = 0.14f)
                else StatusWarning.copy(alpha = 0.16f),
              contentColor = if (uiState.isOnline) StatusSuccess else StatusWarning,
            )
          },
        ) {
          Text(
            text =
              if (!uiState.isOnline) {
                "Mode hors ligne actif : vos prospects, ventes et relances restent disponibles et seront synchronisés dès le retour du réseau."
              } else {
                uiState.cloudSyncStatus ?: "Synchronisation automatique active"
              },
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
          Button(
            onClick = onSyncNow,
            enabled = !uiState.isSyncingCloud && uiState.isOnline,
            modifier = Modifier.fillMaxWidth().minimumInteractiveComponentSize().testTag("settings_sync_now_btn"),
          ) {
            if (uiState.isSyncingCloud) {
              CircularProgressIndicator(
                modifier = Modifier.size(18.dp),
                strokeWidth = 2.dp,
                color = MaterialTheme.colorScheme.onPrimary,
              )
              Spacer(modifier = Modifier.width(8.dp))
              Text("Synchronisation en cours...")
            } else {
              Icon(Icons.Filled.CloudSync, contentDescription = null, modifier = Modifier.size(18.dp))
              Spacer(modifier = Modifier.width(8.dp))
              Text(if (uiState.isOnline) "Synchroniser maintenant" else "En attente de réseau")
            }
          }
        }
      }

      // 4. Gestion de mes informations
      item {
        SettingsSectionCard(
          title = "Gestion de mes informations",
          icon = Icons.Filled.ManageAccounts,
        ) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            OutlinedTextField(
              value = firstName,
              onValueChange = { firstName = it },
              label = { Text("Prénom") },
              singleLine = true,
              modifier = Modifier.weight(1f).testTag("settings_firstname_input"),
            )
            OutlinedTextField(
              value = lastName,
              onValueChange = { lastName = it },
              label = { Text("Nom") },
              singleLine = true,
              modifier = Modifier.weight(1f).testTag("settings_lastname_input"),
            )
          }

          OutlinedTextField(
            value = country,
            onValueChange = { country = it },
            label = { Text("Pays d'activité") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth().testTag("settings_country_input"),
          )

          OutlinedTextField(
            value = businessSystem,
            onValueChange = { businessSystem = it },
            label = { Text("Entreprise ou système commercial (optionnel)") },
            placeholder = { Text("Ex : Longrich, Tasly, NOE, Immobilier, Services...") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth().testTag("settings_business_system_input"),
          )

          Button(
            onClick = { onUpdateIdentity(country, firstName, lastName, businessSystem) },
            modifier = Modifier.fillMaxWidth().minimumInteractiveComponentSize().testTag("settings_save_identity_btn"),
          ) {
            Text("Enregistrer mes informations")
          }

          HorizontalDivider()

          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Row(
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
              Icon(
                imageVector = Icons.Filled.BusinessCenter,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(18.dp),
              )
              Text(
                text = "Mes systèmes commerciaux (${uiState.settings.businessSystems.size})",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
              )
            }
            TextButton(
              onClick = {
                newSystemInput = ""
                showAddSystemDialog = true
              },
              modifier = Modifier.testTag("settings_add_system_btn"),
            ) {
              Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(16.dp))
              Spacer(modifier = Modifier.width(4.dp))
              Text("Ajouter")
            }
          }

          if (uiState.settings.businessSystems.isEmpty()) {
            Text(
              text = "Aucun système enregistré. Ajoutez vos entreprises, réseaux ou secteurs d'activité pour classer vos prospects.",
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          } else {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
              uiState.settings.businessSystems.forEach { sysName ->
                val isActive = sysName.equals(uiState.settings.activeBusinessSystem, ignoreCase = true)
                Surface(
                  shape = RoundedCornerShape(12.dp),
                  color =
                    if (isActive) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f)
                    else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                  border =
                    if (isActive) BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.5f))
                    else null,
                  modifier = Modifier.fillMaxWidth(),
                ) {
                  Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                  ) {
                    Column(modifier = Modifier.weight(1f)) {
                      Text(
                        text = sysName,
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = if (isActive) FontWeight.Bold else FontWeight.Medium,
                      )
                      if (isActive) {
                        Text(
                          text = "Système actif par défaut",
                          style = MaterialTheme.typography.labelSmall,
                          color = MaterialTheme.colorScheme.primary,
                        )
                      }
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                      if (!isActive) {
                        IconButton(onClick = { onSelectBusinessSystem(sysName) }) {
                          Icon(
                            imageVector = Icons.Filled.Check,
                            contentDescription = "Définir comme système actif",
                            tint = MaterialTheme.colorScheme.primary,
                          )
                        }
                      }
                      IconButton(
                        onClick = {
                          renameTargetSystem = sysName
                          renameSystemInput = sysName
                        }
                      ) {
                        Icon(imageVector = Icons.Filled.Edit, contentDescription = "Renommer")
                      }
                      IconButton(onClick = { deleteTargetSystem = sysName }) {
                        Icon(
                          imageVector = Icons.Filled.Delete,
                          contentDescription = "Retirer",
                          tint = MaterialTheme.colorScheme.error,
                        )
                      }
                    }
                  }
                }
              }
            }
          }

          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            OutlinedButton(
              onClick = {
                scope.launch {
                  pendingContentToWrite = onExportMembersCsv()
                  exportCsvLauncher.launch("prospects_export.csv")
                }
              },
              modifier = Modifier.weight(1f).minimumInteractiveComponentSize(),
            ) {
              Icon(Icons.Filled.Download, contentDescription = null, modifier = Modifier.size(16.dp))
              Spacer(modifier = Modifier.width(4.dp))
              Text("Contacts CSV", maxLines = 1)
            }
            OutlinedButton(
              onClick = {
                scope.launch {
                  pendingContentToWrite = onExportSalesCsv()
                  exportCsvLauncher.launch("ventes_export.csv")
                }
              },
              modifier = Modifier.weight(1f).minimumInteractiveComponentSize(),
            ) {
              Icon(Icons.Filled.Download, contentDescription = null, modifier = Modifier.size(16.dp))
              Spacer(modifier = Modifier.width(4.dp))
              Text("Ventes CSV", maxLines = 1)
            }
          }

          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            OutlinedButton(
              onClick = {
                scope.launch {
                  pendingContentToWrite = onExportBackupJson()
                  exportJsonLauncher.launch("prospect_manager_sauvegarde.json")
                }
              },
              modifier = Modifier.weight(1f).minimumInteractiveComponentSize(),
            ) {
              Icon(Icons.Filled.Download, contentDescription = null, modifier = Modifier.size(16.dp))
              Spacer(modifier = Modifier.width(4.dp))
              Text("Sauvegarde", maxLines = 1)
            }
            OutlinedButton(
              onClick = { importJsonLauncher.launch(arrayOf("application/json", "text/plain", "*/*")) },
              modifier = Modifier.weight(1f).minimumInteractiveComponentSize(),
            ) {
              Icon(Icons.Filled.Upload, contentDescription = null, modifier = Modifier.size(16.dp))
              Spacer(modifier = Modifier.width(4.dp))
              Text("Restaurer", maxLines = 1)
            }
          }

          if (uiState.isAdminUser) {
            OutlinedButton(
              onClick = onOpenAdmin,
              modifier = Modifier.fillMaxWidth().minimumInteractiveComponentSize(),
            ) {
              Icon(Icons.Filled.AdminPanelSettings, contentDescription = null, modifier = Modifier.size(18.dp))
              Spacer(modifier = Modifier.width(8.dp))
              Text("Ouvrir l'espace administrateur")
            }
          }
        }
      }

      // 5. Assistance
      item {
        SettingsSectionCard(
          title = "Assistance",
          icon = Icons.Filled.HelpOutline,
        ) {
          Text(
            text =
              "Besoin d'aide sur l'utilisation de PROSPECT MANAGER, la gestion de vos prospects ou la récupération de votre accès ?",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
          OutlinedButton(
            onClick = {
              val intent =
                Intent(Intent.ACTION_SEND).apply {
                  type = "text/plain"
                  putExtra(Intent.EXTRA_SUBJECT, "Assistance PROSPECT MANAGER")
                  putExtra(
                    Intent.EXTRA_TEXT,
                    "Bonjour, j'ai besoin d'assistance concernant mon compte PROSPECT MANAGER.",
                  )
                }
              runCatching {
                context.startActivity(Intent.createChooser(intent, "Contacter l'assistance"))
              }.onFailure {
                onNotifyMessage("Aucune application de messagerie disponible sur cet appareil.")
              }
            },
            modifier = Modifier.fillMaxWidth().minimumInteractiveComponentSize().testTag("settings_support_btn"),
          ) {
            Icon(Icons.Filled.HelpOutline, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(8.dp))
            Text("Contacter l'assistance")
          }
        }
      }

      // 6. À propos de PROSPECT MANAGER
      item {
        SettingsSectionCard(
          title = "À propos de PROSPECT MANAGER",
          icon = Icons.Filled.Info,
        ) {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
          ) {
            Image(
              painter = painterResource(id = R.drawable.img_prospect_manager_logo),
              contentDescription = "Logo Prospect Manager",
              contentScale = ContentScale.Crop,
              modifier = Modifier.size(48.dp).clip(RoundedCornerShape(12.dp)),
            )
            Column(modifier = Modifier.weight(1f)) {
              Text(
                text = "PROSPECT MANAGER • Version ${BuildConfig.VERSION_NAME}",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
              )
              Text(
                text = "Votre espace professionnel multi-secteurs de gestion des prospects, clients, systèmes commerciaux, ventes, relances et rapports.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
          }
        }
      }
    }
  }

  if (showAddSystemDialog) {
    val sectorPresets =
      listOf("Longrich", "Tasly", "NOE", "Commerce", "Immobilier", "Assurance", "Services", "Formation")
    AlertDialog(
      onDismissRequest = { showAddSystemDialog = false },
      title = { Text("Nouveau système commercial") },
      text = {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
          OutlinedTextField(
            value = newSystemInput,
            onValueChange = { newSystemInput = it },
            label = { Text("Nom de l'entreprise ou du secteur") },
            placeholder = { Text("Ex : Longrich, Tasly, Immobilier...") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth().testTag("settings_system_input"),
          )
          Text(
            text = "Suggestions multi-secteurs :",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
          Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
          ) {
            sectorPresets.forEach { preset ->
              FilterChip(
                selected = newSystemInput.equals(preset, ignoreCase = true),
                onClick = { newSystemInput = preset },
                label = { Text(preset, style = MaterialTheme.typography.labelSmall) },
              )
            }
          }
        }
      },
      confirmButton = {
        Button(
          onClick = {
            if (newSystemInput.isNotBlank()) {
              onAddBusinessSystem(newSystemInput.trim())
              showAddSystemDialog = false
            }
          },
          enabled = newSystemInput.isNotBlank(),
        ) {
          Text("Ajouter")
        }
      },
      dismissButton = {
        TextButton(onClick = { showAddSystemDialog = false }) { Text("Annuler") }
      },
    )
  }

  renameTargetSystem?.let { oldName ->
    AlertDialog(
      onDismissRequest = { renameTargetSystem = null },
      title = { Text("Renommer le système") },
      text = {
        OutlinedTextField(
          value = renameSystemInput,
          onValueChange = { renameSystemInput = it },
          label = { Text("Nouveau nom") },
          singleLine = true,
          modifier = Modifier.fillMaxWidth(),
        )
      },
      confirmButton = {
        Button(
          onClick = {
            if (renameSystemInput.isNotBlank()) {
              onRenameBusinessSystem(oldName, renameSystemInput.trim())
              renameTargetSystem = null
            }
          },
          enabled = renameSystemInput.isNotBlank(),
        ) {
          Text("Enregistrer")
        }
      },
      dismissButton = {
        TextButton(onClick = { renameTargetSystem = null }) { Text("Annuler") }
      },
    )
  }

  deleteTargetSystem?.let { targetSys ->
    ConfirmDeleteDialog(
      title = "Retirer ce système ?",
      message = "Retirer « $targetSys » de votre liste ? Vos prospects existants seront conservés.",
      onConfirm = {
        onDeleteBusinessSystem(targetSys)
        deleteTargetSystem = null
      },
      onDismiss = { deleteTargetSystem = null },
    )
  }

  pendingImportJson?.let { raw ->
    AlertDialog(
      onDismissRequest = { pendingImportJson = null },
      title = { Text("Restaurer cette sauvegarde ?") },
      text = {
        Text(
          "L'importation remplacera vos données actuelles par le contenu du fichier sélectionné et mettra à jour votre espace."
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
}

@Composable
private fun SettingsSectionCard(
  title: String,
  icon: ImageVector,
  trailing: (@Composable () -> Unit)? = null,
  content: @Composable () -> Unit,
) {
  Card(
    modifier = Modifier.fillMaxWidth(),
    shape = RoundedCornerShape(16.dp),
    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)),
  ) {
    Column(
      modifier = Modifier.fillMaxWidth().padding(16.dp),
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
          Icon(
            imageVector = icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
          )
          Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
          )
        }
        trailing?.invoke()
      }
      content()
    }
  }
}
