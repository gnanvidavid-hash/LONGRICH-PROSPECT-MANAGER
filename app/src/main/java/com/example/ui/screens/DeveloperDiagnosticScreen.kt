package com.example.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.BugReport
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Fingerprint
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.BuildConfig
import com.example.ui.components.StatusPill
import com.example.ui.theme.StatusDanger
import com.example.ui.theme.StatusInfo
import com.example.ui.theme.StatusSuccess
import com.example.ui.theme.StatusWarning
import com.example.util.AppCheckCoordinator
import com.example.util.AppCheckVerificationStatus
import com.example.util.Formatters
import com.example.util.getAppCheckDiagnosticInfo
import com.example.util.readSdkDebugSecret
import com.example.util.verifyAppCheckToken
import kotlinx.coroutines.launch

@Composable
fun DeveloperDiagnosticScreen(
  onBack: () -> Unit,
  onNotifyMessage: (String) -> Unit,
) {
  BackHandler(onBack = onBack)

  val context = LocalContext.current
  val scope = rememberCoroutineScope()
  val diagnostic by AppCheckCoordinator.diagnosticState.collectAsStateWithLifecycle()

  var isTesting by remember { mutableStateOf(false) }
  var localBanner by remember { mutableStateOf<String?>(null) }
  var sdkDebugSecret by remember { mutableStateOf<String?>(null) }

  fun refreshDiagnostic() {
    getAppCheckDiagnosticInfo(context)
    sdkDebugSecret = if (BuildConfig.DEBUG) readSdkDebugSecret(context) else null
  }

  fun copyToClipboard(label: String, value: String, confirmation: String) {
    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
    if (clipboard != null) {
      clipboard.setPrimaryClip(ClipData.newPlainText(label, value))
      localBanner = confirmation
      onNotifyMessage(confirmation)
    }
  }

  LaunchedEffect(Unit) {
    refreshDiagnostic()
  }

  Column(modifier = Modifier.fillMaxSize()) {
    Row(
      modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 10.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      IconButton(
        onClick = onBack,
        modifier = Modifier.minimumInteractiveComponentSize().testTag("diagnostic_back_btn"),
      ) {
        Icon(
          imageVector = Icons.AutoMirrored.Filled.ArrowBack,
          contentDescription = "Retour",
        )
      }
      Column(modifier = Modifier.weight(1f)) {
        Text(text = "Diagnostic développeur", style = MaterialTheme.typography.headlineSmall)
        Text(
          text = "PROSPECT MANAGER • Sécurité & App Check",
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }
      StatusPill(
        text = diagnostic.buildTypeLabel,
        containerColor =
          if (diagnostic.isDebugBuild) StatusWarning.copy(alpha = 0.18f)
          else StatusSuccess.copy(alpha = 0.16f),
        contentColor = if (diagnostic.isDebugBuild) StatusWarning else StatusSuccess,
      )
    }

    LazyColumn(
      modifier = Modifier.fillMaxSize(),
      contentPadding = PaddingValues(16.dp),
      verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
      localBanner?.let { banner ->
        item {
          Surface(
            shape = RoundedCornerShape(12.dp),
            color = MaterialTheme.colorScheme.primaryContainer,
            modifier = Modifier.fillMaxWidth(),
          ) {
            Row(
              modifier = Modifier.fillMaxWidth().padding(12.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
              Icon(
                imageVector = Icons.Filled.CheckCircle,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(18.dp),
              )
              Text(
                text = banner,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onPrimaryContainer,
              )
            }
          }
        }
      }

      // 1. Environnement & Configuration
      item {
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
                  imageVector = Icons.Filled.VerifiedUser,
                  contentDescription = null,
                  tint = MaterialTheme.colorScheme.primary,
                )
                Text(
                  text = "Environnement Firebase",
                  style = MaterialTheme.typography.titleMedium,
                  fontWeight = FontWeight.Bold,
                )
              }
              StatusPill(
                text = if (diagnostic.isInitialized) "Initialisé" else "Non initialisé",
                containerColor =
                  if (diagnostic.isInitialized) StatusSuccess.copy(alpha = 0.15f)
                  else StatusDanger.copy(alpha = 0.15f),
                contentColor = if (diagnostic.isInitialized) StatusSuccess else StatusDanger,
              )
            }

            DiagnosticKeyValueRow(label = "Type de build", value = diagnostic.buildTypeLabel)
            DiagnosticKeyValueRow(label = "Package Android", value = diagnostic.packageName)
            DiagnosticKeyValueRow(label = "Projet Firebase", value = diagnostic.projectId)
            DiagnosticKeyValueRow(label = "Fournisseur actif", value = diagnostic.providerName)
          }
        }
      }

      // 2. Statut de vérification & Cause exacte du refus
      item {
        val statusColor =
          when (diagnostic.verificationStatus) {
            AppCheckVerificationStatus.VERIFIED -> StatusSuccess
            AppCheckVerificationStatus.FAILED -> StatusDanger
            AppCheckVerificationStatus.PENDING -> StatusInfo
          }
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
                  imageVector = Icons.Filled.Security,
                  contentDescription = null,
                  tint = MaterialTheme.colorScheme.primary,
                )
                Text(
                  text = "Contrôle de sécurité App Check",
                  style = MaterialTheme.typography.titleMedium,
                  fontWeight = FontWeight.Bold,
                )
              }
              StatusPill(
                text = diagnostic.verificationStatus.label,
                containerColor = statusColor.copy(alpha = 0.16f),
                contentColor = statusColor,
              )
            }

            diagnostic.lastVerifiedAtMillis?.let { ts ->
              DiagnosticKeyValueRow(
                label = "Dernier jeton valide",
                value = Formatters.formatDateTime(ts),
              )
            }

            diagnostic.lastRefusalCause?.let { cause ->
              Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.errorContainer,
                modifier = Modifier.fillMaxWidth(),
              ) {
                Column(
                  modifier = Modifier.fillMaxWidth().padding(12.dp),
                  verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                  Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                  ) {
                    Icon(
                      imageVector = Icons.Filled.ErrorOutline,
                      contentDescription = null,
                      tint = MaterialTheme.colorScheme.error,
                      modifier = Modifier.size(18.dp),
                    )
                    Text(
                      text = "Cause du refus",
                      style = MaterialTheme.typography.labelLarge,
                      color = MaterialTheme.colorScheme.onErrorContainer,
                      fontWeight = FontWeight.Bold,
                    )
                  }
                  Text(
                    text = cause,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onErrorContainer,
                  )
                  diagnostic.lastRawException?.takeIf { it.isNotBlank() }?.let { raw ->
                    Text(
                      text = "Détail SDK : $raw",
                      style = MaterialTheme.typography.labelSmall,
                      fontFamily = FontFamily.Monospace,
                      color = MaterialTheme.colorScheme.onErrorContainer.copy(alpha = 0.85f),
                    )
                  }
                }
              }
            }

            Button(
              onClick = {
                if (isTesting) return@Button
                isTesting = true
                localBanner = null
                scope.launch {
                  val res = verifyAppCheckToken(context, forceRefresh = true)
                  refreshDiagnostic()
                  isTesting = false
                  localBanner =
                    res.fold(
                      onSuccess = { "Jeton App Check validé avec succès !" },
                      onFailure = {
                        "Vérification refusée. Consultez la cause ci-dessus et enregistrez cet appareil si besoin."
                      },
                    )
                }
              },
              enabled = !isTesting,
              modifier =
                Modifier.fillMaxWidth()
                  .minimumInteractiveComponentSize()
                  .testTag("diagnostic_test_appcheck_btn"),
            ) {
              if (isTesting) {
                CircularProgressIndicator(
                  modifier = Modifier.size(18.dp),
                  strokeWidth = 2.dp,
                  color = MaterialTheme.colorScheme.onPrimary,
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text("Test en cours...")
              } else {
                Icon(Icons.Filled.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text("Tester la vérification maintenant")
              }
            }
          }
        }
      }

      // 3. Empreinte de signature SHA-256
      item {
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
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
              Icon(
                imageVector = Icons.Filled.Fingerprint,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
              )
              Text(
                text = "Empreinte SHA-256 de l'APK installé",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
              )
            }
            Surface(
              shape = RoundedCornerShape(10.dp),
              color = MaterialTheme.colorScheme.surfaceVariant,
              modifier = Modifier.fillMaxWidth(),
            ) {
              SelectionContainer {
                Text(
                  text = diagnostic.signingSha256.ifBlank { "Indisponible" },
                  style = MaterialTheme.typography.bodySmall,
                  fontFamily = FontFamily.Monospace,
                  modifier = Modifier.padding(12.dp),
                )
              }
            }
            OutlinedButton(
              onClick = {
                if (diagnostic.signingSha256.isNotBlank()) {
                  copyToClipboard(
                    label = "SHA-256",
                    value = diagnostic.signingSha256,
                    confirmation = "Empreinte SHA-256 copiée.",
                  )
                }
              },
              modifier =
                Modifier.fillMaxWidth()
                  .minimumInteractiveComponentSize()
                  .testTag("diagnostic_copy_sha256_btn"),
            ) {
              Icon(Icons.Filled.ContentCopy, contentDescription = null, modifier = Modifier.size(18.dp))
              Spacer(modifier = Modifier.width(8.dp))
              Text("Copier l'empreinte SHA-256")
            }
          }
        }
      }

      // 4. DEBUG UNIQUEMENT : Debug Secret réel généré par le SDK (jamais inclus en Release)
      if (BuildConfig.DEBUG) {
        item {
          Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            border = BorderStroke(1.5.dp, StatusWarning.copy(alpha = 0.55f)),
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
                    imageVector = Icons.Filled.Key,
                    contentDescription = null,
                    tint = StatusWarning,
                  )
                  Text(
                    text = "Debug Token Firebase (SDK)",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                  )
                }
                TextButton(onClick = { refreshDiagnostic() }) {
                  Text("Actualiser")
                }
              }

              Text(
                text =
                  "Jeton réel généré par Firebase SDK et lu depuis les préférences internes (jamais inventé, absent en version Release).",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )

              Surface(
                shape = RoundedCornerShape(10.dp),
                color = MaterialTheme.colorScheme.surfaceVariant,
                modifier = Modifier.fillMaxWidth(),
              ) {
                SelectionContainer {
                  Text(
                    text =
                      sdkDebugSecret
                        ?: "Aucun Debug Token encore généré. Appuyez sur « Tester la vérification maintenant » ci-dessus pour déclencher la génération SDK.",
                    style = MaterialTheme.typography.bodySmall,
                    fontFamily = if (sdkDebugSecret != null) FontFamily.Monospace else FontFamily.Default,
                    fontWeight = if (sdkDebugSecret != null) FontWeight.Bold else FontWeight.Normal,
                    modifier = Modifier.padding(12.dp),
                  )
                }
              }

              Button(
                onClick = {
                  val token = sdkDebugSecret
                  if (!token.isNullOrBlank()) {
                    copyToClipboard(
                      label = "Firebase App Check Debug Token",
                      value = token,
                      confirmation = "Debug Token SDK copié ! Enregistrez-le dans Firebase Console.",
                    )
                  }
                },
                enabled = !sdkDebugSecret.isNullOrBlank(),
                modifier =
                  Modifier.fillMaxWidth()
                    .minimumInteractiveComponentSize()
                    .testTag("diagnostic_copy_debug_token_btn"),
              ) {
                Icon(Icons.Filled.ContentCopy, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text("COPIER LE DEBUG TOKEN")
              }

              Surface(
                shape = RoundedCornerShape(10.dp),
                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
                modifier = Modifier.fillMaxWidth(),
              ) {
                Column(
                  modifier = Modifier.fillMaxWidth().padding(12.dp),
                  verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                  Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                  ) {
                    Icon(
                      imageVector = Icons.Filled.BugReport,
                      contentDescription = null,
                      tint = MaterialTheme.colorScheme.primary,
                      modifier = Modifier.size(16.dp),
                    )
                    Text(
                      text = "Autoriser cet appareil de test",
                      style = MaterialTheme.typography.labelLarge,
                      fontWeight = FontWeight.Bold,
                    )
                  }
                  Text(
                    text =
                      "1. Ouvrez Firebase Console -> Projet ${diagnostic.projectId}\n" +
                        "2. App Check -> Applications -> ${diagnostic.packageName}\n" +
                        "3. Menu (⋮) -> Gérer les jetons de débogage -> Ajouter un jeton\n" +
                        "4. Collez le jeton copié ci-dessus et enregistrez\n" +
                        "5. Revenez ici et appuyez sur « Tester la vérification maintenant ».",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurface,
                  )
                }
              }
            }
          }
        }
      } else {
        item {
          Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)),
          ) {
            Column(
              modifier = Modifier.fillMaxWidth().padding(16.dp),
              verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
              Text(
                text = "Distribution Production (Play Store & APK WhatsApp)",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
              )
              Text(
                text =
                  "Cette version Release utilise exclusivement PlayIntegrityAppCheckProviderFactory. " +
                    "Assurez-vous que l'empreinte SHA-256 de votre certificat de signature est ajoutée dans Firebase (App Check & Paramètres du projet), avec PLAY_RECOGNIZED activé sans exiger LICENSED.",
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

@Composable
private fun DiagnosticKeyValueRow(
  label: String,
  value: String,
) {
  Row(
    modifier = Modifier.fillMaxWidth(),
    horizontalArrangement = Arrangement.SpaceBetween,
    verticalAlignment = Alignment.Top,
  ) {
    Text(
      text = label,
      style = MaterialTheme.typography.bodySmall,
      color = MaterialTheme.colorScheme.onSurfaceVariant,
      modifier = Modifier.weight(0.42f),
    )
    Text(
      text = value,
      style = MaterialTheme.typography.bodySmall,
      fontWeight = FontWeight.SemiBold,
      modifier = Modifier.weight(0.58f),
    )
  }
}
