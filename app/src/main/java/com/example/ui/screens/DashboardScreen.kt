package com.example.ui.screens

import android.Manifest
import android.content.Intent
import android.net.Uri
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.Assessment
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.BusinessCenter
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.CloudSync
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.EventAvailable
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.HowToReg
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material.icons.filled.LocalShipping
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockReset
import androidx.compose.material.icons.filled.MarkEmailUnread
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.NoteAdd
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.PersonSearch
import androidx.compose.material.icons.filled.PhoneInTalk
import androidx.compose.material.icons.filled.Pin
import androidx.compose.material.icons.filled.Savings
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.ShoppingBag
import androidx.compose.material.icons.filled.TaskAlt
import androidx.compose.material.icons.filled.ThumbUp
import androidx.compose.material.icons.filled.TrendingUp
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.model.FollowUp
import com.example.model.InteractionChannel
import com.example.model.Member
import com.example.model.ThemeMode
import com.example.ui.MainUiState
import com.example.ui.components.DropdownSelectorField
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.StatusPill
import com.example.ui.components.openWhatsApp
import com.example.ui.theme.StatusDanger
import com.example.ui.theme.StatusInfo
import com.example.ui.theme.StatusSuccess
import com.example.ui.theme.StatusWarning
import com.example.ui.theme.WhatsAppGreen
import com.example.util.BusinessSystemStats
import com.example.util.Formatters
import com.example.util.NotificationHelper

private enum class QuickPickerAction {
  CALL,
  WHATSAPP,
}

private data class QuickActionSpec(
  val title: String,
  val subtitle: String,
  val icon: ImageVector,
  val tint: Color,
  val testTag: String,
  val onClick: () -> Unit,
)

@Composable
fun DashboardScreen(
  uiState: MainUiState,
  onToggleTheme: () -> Unit,
  onLock: () -> Unit,
  onSignOut: () -> Unit,
  onSyncCloudNow: () -> Unit,
  onRefreshEmailVerification: () -> Unit,
  onResendVerificationEmail: () -> Unit,
  onSendPasswordReset: () -> Unit,
  onSetupOrChangePin: (String, String) -> Unit,
  onDisablePin: () -> Unit,
  onOpenAdmin: () -> Unit,
  onOpenSettings: () -> Unit,
  onOpenFollowUps: () -> Unit,
  onOpenSales: () -> Unit,
  onOpenAiAssistant: () -> Unit,
  onOpenReports: () -> Unit,
  onMarkFollowUpDone: (Long) -> Unit,
  onSaveMember: (Member) -> Unit = {},
  onAddInteraction: (memberId: Long, channel: InteractionChannel, summary: String, silent: Boolean) -> Unit = { _, _, _, _ -> },
  onSaveFollowUp: (FollowUp) -> Unit = {},
  onOpenSearchProspects: () -> Unit = {},
  onSelectBusinessSystem: (String) -> Unit = {},
  onNotifyMessage: (String) -> Unit = {},
) {
  val context = LocalContext.current
  val settings = uiState.settings
  val kpis = uiState.dashboardKpis
  val todayEnd = remember(uiState.followUps) { Formatters.endOfDayMillis() }
  val todayStart = remember(uiState.followUps) { Formatters.startOfDayMillis() }
  val todayReminders =
    remember(uiState.followUps, todayEnd) {
      uiState.followUps.filter { !it.isDone && it.dueDate <= todayEnd }.sortedBy { it.dueDate }
    }

  var hasNotifPermission by remember {
    mutableStateOf(NotificationHelper.hasNotificationPermission(context))
  }
  val notificationPermissionLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
      hasNotifPermission = granted
      if (granted && todayReminders.isNotEmpty()) {
        NotificationHelper.notifyDueFollowUps(
          context = context,
          dueCount = todayReminders.size,
          firstClientName = todayReminders.firstOrNull()?.clientName,
        )
      }
    }

  var showOverflowMenu by remember { mutableStateOf(false) }
  var showPinConfigDialog by remember { mutableStateOf(false) }
  var newPinInput by remember { mutableStateOf("") }
  var confirmPinInput by remember { mutableStateOf("") }

  var showQuickNewProspectDialog by remember { mutableStateOf(false) }
  var showQuickFollowUpDialog by remember { mutableStateOf(false) }
  var showQuickNoteDialog by remember { mutableStateOf(false) }
  var quickPickerAction by remember { mutableStateOf<QuickPickerAction?>(null) }

  fun launchDialer(phone: String) {
    val clean = Formatters.cleanPhoneDigits(phone)
    if (clean.length < 4) {
      onNotifyMessage("Numéro de téléphone incomplet pour ce contact.")
      return
    }
    val dialUri = Uri.parse("tel:${phone.trim()}")
    runCatching {
      context.startActivity(Intent(Intent.ACTION_DIAL, dialUri))
    }.onFailure {
      onNotifyMessage("Aucune application d'appel disponible sur cet appareil.")
    }
  }

  LazyColumn(
    modifier = Modifier.fillMaxSize(),
    contentPadding = PaddingValues(16.dp),
    verticalArrangement = Arrangement.spacedBy(16.dp),
  ) {
    // Top Header
    item {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Column(modifier = Modifier.weight(1f)) {
          Text(
            text = "Bonjour, ${settings.displayName}",
            style = MaterialTheme.typography.headlineMedium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
          val countrySegment =
            uiState.userProfile?.country?.takeIf { it.isNotBlank() }?.let { " • $it" }.orEmpty()
          val systemSegment =
            settings.activeBusinessSystem.takeIf { it.isNotBlank() }?.let { " • $it" }.orEmpty()
          Text(
            text =
              "Tableau de bord$countrySegment$systemSegment • ${Formatters.formatDate(System.currentTimeMillis())}",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
          IconButton(
            onClick = onToggleTheme,
            modifier = Modifier.minimumInteractiveComponentSize().testTag("theme_toggle_button"),
          ) {
            Icon(
              imageVector =
                when (settings.themeMode) {
                  ThemeMode.DARK -> Icons.Filled.LightMode
                  else -> Icons.Filled.DarkMode
                },
              contentDescription = "Changer le thème (${settings.themeMode.label})",
            )
          }
          IconButton(
            onClick = onLock,
            modifier = Modifier.minimumInteractiveComponentSize().testTag("logout_button"),
          ) {
            Icon(
              imageVector = Icons.Filled.Lock,
              contentDescription = "Verrouiller l'application (PIN)",
            )
          }
          Box {
            IconButton(
              onClick = { showOverflowMenu = true },
              modifier = Modifier.minimumInteractiveComponentSize().testTag("dashboard_more_menu"),
            ) {
              Icon(
                imageVector = Icons.Filled.MoreVert,
                contentDescription = "Plus d'options",
              )
            }
            DropdownMenu(
              expanded = showOverflowMenu,
              onDismissRequest = { showOverflowMenu = false },
            ) {
              if (uiState.isAdminUser) {
                DropdownMenuItem(
                  text = { Text("Espace administrateur") },
                  leadingIcon = {
                    Icon(
                      imageVector = Icons.Filled.AdminPanelSettings,
                      contentDescription = null,
                    )
                  },
                  onClick = {
                    showOverflowMenu = false
                    onOpenAdmin()
                  },
                  modifier = Modifier.testTag("dashboard_open_admin_menu_item"),
                )
              }
              DropdownMenuItem(
                text = { Text("Paramètres") },
                leadingIcon = {
                  Icon(imageVector = Icons.Filled.Settings, contentDescription = null)
                },
                onClick = {
                  showOverflowMenu = false
                  onOpenSettings()
                },
                modifier = Modifier.testTag("dashboard_open_settings_menu_item"),
              )
              DropdownMenuItem(
                text = { Text(if (uiState.hasPin) "Modifier le code PIN" else "Configurer un code PIN") },
                leadingIcon = {
                  Icon(imageVector = Icons.Filled.Pin, contentDescription = null)
                },
                onClick = {
                  showOverflowMenu = false
                  newPinInput = ""
                  confirmPinInput = ""
                  showPinConfigDialog = true
                },
                modifier = Modifier.testTag("dashboard_pin_menu_item"),
              )
              DropdownMenuItem(
                text = { Text("Synchroniser les données") },
                leadingIcon = {
                  Icon(imageVector = Icons.Filled.CloudSync, contentDescription = null)
                },
                onClick = {
                  showOverflowMenu = false
                  onSyncCloudNow()
                },
                modifier = Modifier.testTag("dashboard_sync_cloud_menu_item"),
              )
              DropdownMenuItem(
                text = { Text("Verrouiller (PIN)") },
                leadingIcon = {
                  Icon(imageVector = Icons.Filled.Lock, contentDescription = null)
                },
                onClick = {
                  showOverflowMenu = false
                  onLock()
                },
                modifier = Modifier.testTag("dashboard_lock_menu_item"),
              )
              DropdownMenuItem(
                text = { Text("Réinitialiser le mot de passe") },
                leadingIcon = {
                  Icon(imageVector = Icons.Filled.LockReset, contentDescription = null)
                },
                onClick = {
                  showOverflowMenu = false
                  onSendPasswordReset()
                },
                  modifier = Modifier.testTag("dashboard_reset_password_menu_item"),
                )
                DropdownMenuItem(
                  text = { Text("Se déconnecter") },
                  leadingIcon = {
                    Icon(
                      imageVector = Icons.AutoMirrored.Filled.Logout,
                      contentDescription = null,
                    )
                  },
                  onClick = {
                    showOverflowMenu = false
                    onSignOut()
                  },
                  modifier = Modifier.testTag("dashboard_sign_out_menu_item"),
                )
              }
            }
        }
      }
    }

    // Email verification prompt banner when signed in with unverified email
    if (!uiState.isEmailVerified) {
      item {
        Surface(
          shape = RoundedCornerShape(16.dp),
          color = StatusWarning.copy(alpha = 0.14f),
          border = BorderStroke(1.dp, StatusWarning.copy(alpha = 0.45f)),
          modifier = Modifier.fillMaxWidth().testTag("dashboard_email_verification_banner"),
        ) {
          Column(
            modifier = Modifier.fillMaxWidth().padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            Row(
              modifier = Modifier.fillMaxWidth(),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
              Icon(
                imageVector = Icons.Filled.MarkEmailUnread,
                contentDescription = null,
                tint = StatusWarning,
              )
              Column(modifier = Modifier.weight(1f)) {
                Text(
                  text = "Adresse e-mail non vérifiée",
                  style = MaterialTheme.typography.titleSmall,
                )
                Text(
                  text =
                    "Cliquez sur le lien reçu à ${uiState.userProfile?.email.orEmpty().ifBlank { "votre adresse" }} puis appuyez sur Actualiser.",
                  style = MaterialTheme.typography.bodySmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
              }
            }
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
              Button(
                onClick = onRefreshEmailVerification,
                modifier = Modifier.weight(1f).minimumInteractiveComponentSize().testTag("verify_email_refresh_btn"),
              ) {
                Text("J'ai vérifié", maxLines = 1)
              }
              OutlinedButton(
                onClick = onResendVerificationEmail,
                modifier = Modifier.weight(1f).minimumInteractiveComponentSize().testTag("verify_email_resend_btn"),
              ) {
                Text("Renvoyer", maxLines = 1)
              }
            }
          }
        }
      }
    }

    // Offline connectivity awareness banner
    if (!uiState.isOnline) {
      item {
        Surface(
          shape = RoundedCornerShape(16.dp),
          color = StatusWarning.copy(alpha = 0.14f),
          border = BorderStroke(1.dp, StatusWarning.copy(alpha = 0.45f)),
          modifier = Modifier.fillMaxWidth().testTag("dashboard_offline_banner"),
        ) {
          Row(
            modifier = Modifier.fillMaxWidth().padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
          ) {
            Icon(
              imageVector = Icons.Filled.CloudOff,
              contentDescription = null,
              tint = StatusWarning,
            )
            Column(modifier = Modifier.weight(1f)) {
              Text(
                text = "Mode hors connexion",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
              )
              Text(
                text = "Vos prospects, notes et relances restent utilisables et seront synchronisés automatiquement dès le retour d'Internet.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
          }
        }
      }
    }

    // Active commercial system quick selector strip (multi-sector)
    if (settings.businessSystems.isNotEmpty()) {
      item {
        Row(
          modifier =
            Modifier.fillMaxWidth()
              .horizontalScroll(rememberScrollState())
              .testTag("dashboard_systems_strip"),
          horizontalArrangement = Arrangement.spacedBy(8.dp),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          settings.businessSystems.forEach { sysName ->
            val selected = sysName.equals(settings.activeBusinessSystem, ignoreCase = true)
            FilterChip(
              selected = selected,
              onClick = { onSelectBusinessSystem(sysName) },
              leadingIcon = {
                Icon(
                  imageVector = Icons.Filled.BusinessCenter,
                  contentDescription = null,
                  modifier = Modifier.size(16.dp),
                )
              },
              label = { Text(sysName, maxLines = 1) },
            )
          }
        }
      }
    }

    // Quick PIN setup prompt when connected without a 4-6 digit PIN yet
    if (!uiState.hasPin) {
      item {
        Surface(
          shape = RoundedCornerShape(16.dp),
          color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
          border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)),
          modifier = Modifier.fillMaxWidth().testTag("dashboard_pin_setup_banner"),
        ) {
          Row(
            modifier = Modifier.fillMaxWidth().padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
          ) {
            Icon(
              imageVector = Icons.Filled.Pin,
              contentDescription = null,
              tint = MaterialTheme.colorScheme.primary,
            )
            Column(modifier = Modifier.weight(1f)) {
              Text(
                text = "Déverrouillage rapide par code PIN",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
              )
              Text(
                text =
                  "Définissez un code PIN (4 à 6 chiffres) pour rouvrir l'application sans ressaisir votre mot de passe.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
            Button(
              onClick = {
                newPinInput = ""
                confirmPinInput = ""
                showPinConfigDialog = true
              },
              modifier = Modifier.minimumInteractiveComponentSize().testTag("dashboard_pin_setup_cta"),
            ) {
              Text("Configurer")
            }
          }
        }
      }
    }

    // Visual Notification Banner for Due Reminders + Optional Android Notification Opt-In
    if (kpis.dueTodayOrOverdueCount > 0) {
      item {
        Surface(
          shape = RoundedCornerShape(16.dp),
          color = MaterialTheme.colorScheme.secondaryContainer,
          border = BorderStroke(1.dp, MaterialTheme.colorScheme.secondary.copy(alpha = 0.4f)),
          modifier =
            Modifier.fillMaxWidth()
              .clip(RoundedCornerShape(16.dp))
              .clickable { onOpenFollowUps() }
              .testTag("dashboard_reminder_banner"),
        ) {
          Column(
            modifier = Modifier.fillMaxWidth().padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            Row(
              modifier = Modifier.fillMaxWidth(),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
              Icon(
                imageVector = Icons.Filled.NotificationsActive,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.secondary,
              )
              Column(modifier = Modifier.weight(1f)) {
                Text(
                  text =
                    "${kpis.dueTodayOrOverdueCount} relance(s) à traiter aujourd'hui",
                  style = MaterialTheme.typography.titleSmall,
                  color = MaterialTheme.colorScheme.onSecondaryContainer,
                )
                Text(
                  text = "Appuyez pour ouvrir vos rappels WhatsApp.",
                  style = MaterialTheme.typography.bodySmall,
                  color = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.85f),
                )
              }
            }
            if (!hasNotifPermission && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
              OutlinedButton(
                onClick = {
                  notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                },
                modifier = Modifier.fillMaxWidth().minimumInteractiveComponentSize(),
              ) {
                Text("Activer les notifications d'échéance")
              }
            }
          }
        }
      }
    }

    // Inactive prospects smart automation banner
    if (uiState.inactiveProspects.isNotEmpty()) {
      item {
        Surface(
          shape = RoundedCornerShape(16.dp),
          color = StatusWarning.copy(alpha = 0.14f),
          border = BorderStroke(1.dp, StatusWarning.copy(alpha = 0.45f)),
          modifier =
            Modifier.fillMaxWidth()
              .clip(RoundedCornerShape(16.dp))
              .clickable { onOpenFollowUps() }
              .testTag("dashboard_inactive_banner"),
        ) {
          Row(
            modifier = Modifier.fillMaxWidth().padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
          ) {
            Icon(
              imageVector = Icons.Filled.PersonSearch,
              contentDescription = null,
              tint = StatusWarning,
            )
            Column(modifier = Modifier.weight(1f)) {
              Text(
                text = "${uiState.inactiveProspects.size} prospect(s) inactif(s) détecté(s)",
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface,
              )
              Text(
                text = "Relance recommandée : appuyez pour planifier en 1 clic.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
          }
        }
      }
    }

    // Monthly Goals Hero Card
    item {
      val salesProgressTarget =
        if (settings.monthlySalesGoal > 0L)
          (kpis.monthlySalesAmount.toFloat() / settings.monthlySalesGoal.toFloat()).coerceIn(0f, 1f)
        else 0f
      val recruitsProgressTarget =
        if (settings.monthlyRecruitsGoal > 0)
          (kpis.monthlyNewRecruits.toFloat() / settings.monthlyRecruitsGoal.toFloat()).coerceIn(
            0f,
            1f,
          )
        else 0f
      val salesProgress by animateFloatAsState(targetValue = salesProgressTarget, label = "sales")
      val recruitsProgress by
        animateFloatAsState(targetValue = recruitsProgressTarget, label = "recruits")

      Box(
        modifier =
          Modifier.fillMaxWidth()
            .clip(RoundedCornerShape(22.dp))
            .background(
              Brush.linearGradient(
                colors =
                  listOf(
                    MaterialTheme.colorScheme.primary,
                    MaterialTheme.colorScheme.tertiary,
                  )
              )
            )
            .padding(20.dp)
      ) {
        Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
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
                imageVector = Icons.Filled.TrendingUp,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onPrimary,
              )
              Text(
                text = "Objectif du mois",
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onPrimary,
              )
            }
            StatusPill(
              text = "Solde : ${Formatters.formatCurrency(uiState.walletSummary.availableBalance, settings.currencySymbol)}",
              containerColor = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.2f),
              contentColor = MaterialTheme.colorScheme.onPrimary,
            )
          }

          // Sales Goal
          Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
            ) {
              Text(
                text = "Ventes confirmées",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.9f),
              )
              Text(
                text =
                  "${Formatters.formatCurrency(kpis.monthlySalesAmount, settings.currencySymbol)} / ${Formatters.formatCurrency(settings.monthlySalesGoal, settings.currencySymbol)}",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onPrimary,
              )
            }
            LinearProgressIndicator(
              progress = { salesProgress },
              modifier = Modifier.fillMaxWidth().height(9.dp).clip(RoundedCornerShape(999.dp)),
              color = MaterialTheme.colorScheme.secondaryContainer,
              trackColor = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.22f),
            )
          }

          // Recruits Goal
          Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
            ) {
              Text(
                text = "Conversions du mois",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.9f),
              )
              Text(
                text = "${kpis.monthlyNewRecruits} / ${settings.monthlyRecruitsGoal}",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onPrimary,
              )
            }
            LinearProgressIndicator(
              progress = { recruitsProgress },
              modifier = Modifier.fillMaxWidth().height(9.dp).clip(RoundedCornerShape(999.dp)),
              color = MaterialTheme.colorScheme.secondaryContainer,
              trackColor = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.22f),
            )
          }
        }
      }
    }

    // Quick Actions Section (One-handed commercial shortcuts)
    item {
      Column(
        modifier = Modifier.fillMaxWidth().testTag("dashboard_quick_actions_section"),
        verticalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        Text(
          text = "Actions rapides",
          style = MaterialTheme.typography.titleLarge,
        )
        val actions =
          listOf(
            QuickActionSpec(
              title = "Nouveau prospect",
              subtitle = "Ajouter fiche",
              icon = Icons.Filled.PersonAdd,
              tint = MaterialTheme.colorScheme.primary,
              testTag = "quick_action_new_prospect",
              onClick = { showQuickNewProspectDialog = true },
            ),
            QuickActionSpec(
              title = "Appeler",
              subtitle = "Appel direct",
              icon = Icons.Filled.Call,
              tint = StatusInfo,
              testTag = "quick_action_call",
              onClick = { quickPickerAction = QuickPickerAction.CALL },
            ),
            QuickActionSpec(
              title = "WhatsApp",
              subtitle = "Message rapide",
              icon = Icons.AutoMirrored.Filled.Chat,
              tint = WhatsAppGreen,
              testTag = "quick_action_whatsapp",
              onClick = { quickPickerAction = QuickPickerAction.WHATSAPP },
            ),
            QuickActionSpec(
              title = "Ajouter une note",
              subtitle = "Suivi contact",
              icon = Icons.Filled.NoteAdd,
              tint = MaterialTheme.colorScheme.secondary,
              testTag = "quick_action_add_note",
              onClick = {
                if (uiState.members.isEmpty()) {
                  onNotifyMessage("Ajoutez d'abord un prospect pour enregistrer une note.")
                  showQuickNewProspectDialog = true
                } else {
                  showQuickNoteDialog = true
                }
              },
            ),
            QuickActionSpec(
              title = "Programmer relance",
              subtitle = "Rappel daté",
              icon = Icons.Filled.EventAvailable,
              tint = StatusWarning,
              testTag = "quick_action_followup",
              onClick = { showQuickFollowUpDialog = true },
            ),
            QuickActionSpec(
              title = "Rechercher",
              subtitle = "Trouver prospect",
              icon = Icons.Filled.Search,
              tint = MaterialTheme.colorScheme.tertiary,
              testTag = "quick_action_search",
              onClick = onOpenSearchProspects,
            ),
            QuickActionSpec(
              title = "Statistiques",
              subtitle = "Rapports jour/mois",
              icon = Icons.Filled.BarChart,
              tint = StatusSuccess,
              testTag = "quick_action_stats",
              onClick = onOpenReports,
            ),
            QuickActionSpec(
              title = "Nouvelle vente",
              subtitle = "Enregistrer",
              icon = Icons.Filled.ShoppingBag,
              tint = MaterialTheme.colorScheme.primary,
              testTag = "quick_action_sale",
              onClick = onOpenSales,
            ),
          )
        BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
          val columns = if (maxWidth >= 600.dp) 4 else 2
          Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            actions.chunked(columns).forEach { rowActions ->
              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
              ) {
                rowActions.forEach { action ->
                  QuickActionTile(spec = action, modifier = Modifier.weight(1f))
                }
                if (rowActions.size < columns) {
                  repeat(columns - rowActions.size) { Spacer(modifier = Modifier.weight(1f)) }
                }
              }
            }
          }
        }
      }
    }

    // KPI Cards in Responsive Grid
    item {
      BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
        val columns = if (maxWidth >= 600.dp) 3 else 2
        val cards =
          listOf(
            KpiCardData(
              title = "Ventes du mois",
              value = Formatters.formatCurrency(kpis.monthlySalesAmount, settings.currencySymbol),
              icon = Icons.Filled.ShoppingBag,
              tint = MaterialTheme.colorScheme.primary,
            ),
            KpiCardData(
              title = "Commissions du mois",
              value = Formatters.formatCurrency(kpis.monthlyCommissions, settings.currencySymbol),
              icon = Icons.Filled.AccountBalanceWallet,
              tint = StatusSuccess,
            ),
            KpiCardData(
              title = "Cashback du mois",
              value = Formatters.formatCurrency(kpis.monthlyCashback, settings.currencySymbol),
              icon = Icons.Filled.Savings,
              tint = MaterialTheme.colorScheme.secondary,
            ),
            KpiCardData(
              title = "Clients & Partenaires",
              value = "${kpis.activeMembersCount}",
              icon = Icons.Filled.Groups,
              tint = StatusInfo,
            ),
            KpiCardData(
              title = "Relances du jour",
              value = "${kpis.dueTodayOrOverdueCount}",
              icon = Icons.Filled.NotificationsActive,
              tint = if (kpis.dueTodayOrOverdueCount > 0) StatusWarning else MaterialTheme.colorScheme.primary,
            ),
            KpiCardData(
              title = "Clients / Livrées",
              value = "${kpis.clientsCount} / ${kpis.deliveredOrdersCount}",
              icon = Icons.Filled.LocalShipping,
              tint = MaterialTheme.colorScheme.tertiary,
            ),
          )
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
          cards.chunked(columns).forEach { rowItems ->
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
              rowItems.forEach { item ->
                KpiCard(data = item, modifier = Modifier.weight(1f))
              }
              if (rowItems.size < columns) {
                repeat(columns - rowItems.size) { Spacer(modifier = Modifier.weight(1f)) }
              }
            }
          }
        }
      }
    }

    // Pipeline multi-secteurs KPI section
    item {
      Text(
        text = "Pipeline de prospection",
        style = MaterialTheme.typography.titleLarge,
        modifier = Modifier.testTag("dashboard_pipeline_header"),
      )
      Spacer(modifier = Modifier.height(10.dp))
      BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
        val columns = if (maxWidth >= 600.dp) 3 else 2
        val pipelineCards =
          listOf(
            KpiCardData(
              title = "Total prospects",
              value = "${kpis.totalProspectsCount}",
              icon = Icons.Filled.Groups,
              tint = MaterialTheme.colorScheme.primary,
            ),
            KpiCardData(
              title = "Nouveaux",
              value = "${kpis.newProspectsCount}",
              icon = Icons.Filled.PersonAdd,
              tint = StatusInfo,
            ),
            KpiCardData(
              title = "Contactés",
              value = "${kpis.contactedProspectsCount}",
              icon = Icons.Filled.PhoneInTalk,
              tint = MaterialTheme.colorScheme.secondary,
            ),
            KpiCardData(
              title = "Intéressés",
              value = "${kpis.interestedProspectsCount}",
              icon = Icons.Filled.ThumbUp,
              tint = StatusWarning,
            ),
            KpiCardData(
              title = "Clients convertis",
              value = "${kpis.convertedClientsTotalCount}",
              icon = Icons.Filled.HowToReg,
              tint = StatusSuccess,
            ),
            KpiCardData(
              title = "Relances à effectuer",
              value = "${kpis.dueTodayOrOverdueCount}",
              icon = Icons.Filled.NotificationsActive,
              tint = if (kpis.dueTodayOrOverdueCount > 0) StatusDanger else MaterialTheme.colorScheme.tertiary,
            ),
          )
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
          pipelineCards.chunked(columns).forEach { rowItems ->
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
              rowItems.forEach { item ->
                KpiCard(data = item, modifier = Modifier.weight(1f))
              }
              if (rowItems.size < columns) {
                repeat(columns - rowItems.size) { Spacer(modifier = Modifier.weight(1f)) }
              }
            }
          }
        }
      }
    }

    // Breakdown by commercial system
    if (kpis.systemBreakdown.isNotEmpty()) {
      item {
        Text(
          text = "Résultats par système commercial",
          style = MaterialTheme.typography.titleLarge,
          modifier = Modifier.testTag("dashboard_systems_header"),
        )
      }
      items(kpis.systemBreakdown, key = { "sys_${it.systemName}" }) { sysStats ->
        BusinessSystemBreakdownCard(stats = sysStats)
      }
    }

    // AI Assistant & Daily/Monthly Reports Quick Shortcuts
    item {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        Button(
          onClick = onOpenAiAssistant,
          modifier = Modifier.weight(1f).minimumInteractiveComponentSize().testTag("dashboard_ai_btn"),
        ) {
          Icon(Icons.Filled.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
          Spacer(modifier = Modifier.width(6.dp))
          Text("Assistant IA", maxLines = 1)
        }
        OutlinedButton(
          onClick = onOpenReports,
          modifier = Modifier.weight(1f).minimumInteractiveComponentSize().testTag("dashboard_reports_btn"),
        ) {
          Icon(Icons.Filled.Assessment, contentDescription = null, modifier = Modifier.size(18.dp))
          Spacer(modifier = Modifier.width(6.dp))
          Text("Rapports", maxLines = 1)
        }
      }
    }

    // "À faire aujourd'hui" Section Header
    item {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Text(text = "À faire aujourd'hui", style = MaterialTheme.typography.titleLarge)
        OutlinedButton(
          onClick = onOpenSales,
          modifier = Modifier.minimumInteractiveComponentSize().testTag("dashboard_quick_sale_btn"),
        ) {
          Text("+ Nouvelle vente")
        }
      }
    }

    if (todayReminders.isEmpty()) {
      item {
        EmptyStateCard(
          icon = Icons.Filled.TaskAlt,
          title = "Aucune relance prévue aujourd'hui",
          description =
            "Vous êtes à jour ! Planifiez un suivi client ou enregistrez une nouvelle commande.",
          actionLabel = "Voir les relances",
          onAction = onOpenFollowUps,
          actionTestTag = "dashboard_empty_followups_btn",
        )
      }
    } else {
      items(todayReminders.take(5), key = { it.id }) { item ->
        DashboardReminderCard(
          followUp = item,
          isOverdue = item.dueDate < todayStart,
          currencySymbol = settings.currencySymbol,
          onSendWhatsApp = {
            val formattedAmt =
              item.amount?.let { Formatters.formatCurrency(it, settings.currencySymbol) } ?: ""
            val resolved =
              Formatters.resolveMessageTemplate(
                item.message,
                item.clientName,
                item.productName,
                formattedAmt,
              )
            openWhatsApp(context, item.whatsappPhone, resolved)
          },
          onMarkDone = { onMarkFollowUpDone(item.id) },
        )
      }
    }
  }

  if (showPinConfigDialog) {
    AlertDialog(
      onDismissRequest = { showPinConfigDialog = false },
      title = { Text(if (uiState.hasPin) "Modifier le code PIN" else "Configurer un code PIN") },
      text = {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
          Text(
            text =
              "Définissez un code numérique de 4 à 6 chiffres pour déverrouiller rapidement l'application (usage local uniquement, différent d'un code reçu par e-mail).",
            style = MaterialTheme.typography.bodySmall,
          )
          OutlinedTextField(
            value = newPinInput,
            onValueChange = { newPinInput = it.filter { ch -> ch.isDigit() }.take(6) },
            label = { Text("Nouveau PIN (4 à 6 chiffres)") },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
            singleLine = true,
            modifier = Modifier.fillMaxWidth().testTag("dashboard_pin_new_input"),
          )
          OutlinedTextField(
            value = confirmPinInput,
            onValueChange = { confirmPinInput = it.filter { ch -> ch.isDigit() }.take(6) },
            label = { Text("Confirmer le PIN") },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
            singleLine = true,
            modifier = Modifier.fillMaxWidth().testTag("dashboard_pin_confirm_input"),
          )
          if (uiState.hasPin) {
            TextButton(
              onClick = {
                onDisablePin()
                showPinConfigDialog = false
              },
              modifier = Modifier.fillMaxWidth(),
            ) {
              Text("Désactiver le verrouillage par code PIN", color = MaterialTheme.colorScheme.error)
            }
          }
        }
      },
      confirmButton = {
        Button(
          onClick = {
            onSetupOrChangePin(newPinInput, confirmPinInput)
            showPinConfigDialog = false
          },
          enabled = newPinInput.length in 4..6 && newPinInput == confirmPinInput,
          modifier = Modifier.testTag("dashboard_pin_save_button"),
        ) {
          Text("Enregistrer")
        }
      },
      dismissButton = {
        TextButton(onClick = { showPinConfigDialog = false }) { Text("Annuler") }
      },
    )
  }

  if (showQuickNewProspectDialog) {
    MemberFormDialog(
      initial = null,
      countries = uiState.countries,
      packs = uiState.packs,
      allMembers = uiState.members,
      businessSystems = settings.businessSystems,
      defaultBusinessSystem = settings.activeBusinessSystem,
      onDismiss = { showQuickNewProspectDialog = false },
      onSave = { member ->
        onSaveMember(member)
        showQuickNewProspectDialog = false
      },
    )
  }

  if (showQuickFollowUpDialog) {
    FollowUpFormDialog(
      initial = null,
      members = uiState.members,
      templates = uiState.templates,
      currencySymbol = settings.currencySymbol,
      onDismiss = { showQuickFollowUpDialog = false },
      onSave = { followUp ->
        onSaveFollowUp(followUp)
        showQuickFollowUpDialog = false
      },
    )
  }

  if (showQuickNoteDialog && uiState.members.isNotEmpty()) {
    QuickNoteDialog(
      members = uiState.members,
      onDismiss = { showQuickNoteDialog = false },
      onSaveNote = { memberId, channel, summary ->
        onAddInteraction(memberId, channel, summary, false)
        showQuickNoteDialog = false
      },
    )
  }

  quickPickerAction?.let { actionType ->
    QuickProspectPickerDialog(
      actionType = actionType,
      members = uiState.members,
      onDismiss = { quickPickerAction = null },
      onCreateProspect = {
        quickPickerAction = null
        showQuickNewProspectDialog = true
      },
      onPickMember = { picked ->
        quickPickerAction = null
        when (actionType) {
          QuickPickerAction.CALL -> {
            launchDialer(picked.whatsappPhone)
            onAddInteraction(picked.id, InteractionChannel.APPEL, "Appel lancé depuis le raccourci Accueil.", true)
          }
          QuickPickerAction.WHATSAPP -> {
            openWhatsApp(context, picked.whatsappPhone, "Bonjour ${picked.name}, ")
            onAddInteraction(picked.id, InteractionChannel.WHATSAPP, "Message WhatsApp ouvert depuis Accueil.", true)
          }
        }
      },
    )
  }
}

@Composable
private fun QuickActionTile(
  spec: QuickActionSpec,
  modifier: Modifier = Modifier,
) {
  Surface(
    shape = RoundedCornerShape(16.dp),
    color = MaterialTheme.colorScheme.surface,
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)),
    tonalElevation = 1.dp,
    modifier =
      modifier
        .clip(RoundedCornerShape(16.dp))
        .clickable(onClick = spec.onClick)
        .minimumInteractiveComponentSize()
        .testTag(spec.testTag),
  ) {
    Row(
      modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 12.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      Surface(
        shape = RoundedCornerShape(12.dp),
        color = spec.tint.copy(alpha = 0.14f),
      ) {
        Icon(
          imageVector = spec.icon,
          contentDescription = spec.title,
          tint = spec.tint,
          modifier = Modifier.padding(8.dp).size(20.dp),
        )
      }
      Column(modifier = Modifier.weight(1f)) {
        Text(
          text = spec.title,
          style = MaterialTheme.typography.labelLarge,
          fontWeight = FontWeight.SemiBold,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
        Text(
          text = spec.subtitle,
          style = MaterialTheme.typography.labelSmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
      }
    }
  }
}

@Composable
private fun QuickNoteDialog(
  members: List<Member>,
  onDismiss: () -> Unit,
  onSaveNote: (memberId: Long, channel: InteractionChannel, summary: String) -> Unit,
) {
  var selectedMember by remember(members) { mutableStateOf(members.first()) }
  var selectedChannel by remember { mutableStateOf(InteractionChannel.NOTE) }
  var summary by remember { mutableStateOf("") }
  var errorMsg by remember { mutableStateOf<String?>(null) }

  AlertDialog(
    onDismissRequest = onDismiss,
    title = { Text("Ajouter une note rapide") },
    text = {
      Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        DropdownSelectorField(
          label = "Prospect / Contact",
          selectedLabel = selectedMember.name,
          options = members,
          optionLabel = { "${it.name} (${it.whatsappPhone})" },
          onOptionSelected = { selectedMember = it },
          testTag = "quick_note_member_select",
        )
        DropdownSelectorField(
          label = "Type d'échange",
          selectedLabel = selectedChannel.label,
          options = InteractionChannel.entries,
          optionLabel = { it.label },
          onOptionSelected = { selectedChannel = it },
          testTag = "quick_note_channel_select",
        )
        OutlinedTextField(
          value = summary,
          onValueChange = {
            summary = it
            errorMsg = null
          },
          label = { Text("Note ou compte-rendu *") },
          minLines = 3,
          maxLines = 5,
          modifier = Modifier.fillMaxWidth().testTag("quick_note_text_input"),
        )
        if (errorMsg != null) {
          Text(
            text = errorMsg!!,
            color = MaterialTheme.colorScheme.error,
            style = MaterialTheme.typography.bodySmall,
          )
        }
      }
    },
    confirmButton = {
      Button(
        onClick = {
          if (summary.isBlank()) {
            errorMsg = "Saisissez le contenu de votre note."
            return@Button
          }
          onSaveNote(selectedMember.id, selectedChannel, summary.trim())
        },
        modifier = Modifier.testTag("quick_note_save_btn"),
      ) {
        Text("Enregistrer")
      }
    },
    dismissButton = {
      TextButton(onClick = onDismiss) { Text("Annuler") }
    },
  )
}

@Composable
private fun QuickProspectPickerDialog(
  actionType: QuickPickerAction,
  members: List<Member>,
  onDismiss: () -> Unit,
  onCreateProspect: () -> Unit,
  onPickMember: (Member) -> Unit,
) {
  var searchQuery by remember { mutableStateOf("") }
  val filtered =
    remember(members, searchQuery) {
      val q = searchQuery.trim()
      if (q.isBlank()) members
      else members.filter {
        it.name.contains(q, ignoreCase = true) || it.whatsappPhone.contains(q, ignoreCase = true)
      }
    }

  AlertDialog(
    onDismissRequest = onDismiss,
    title = {
      Text(
        when (actionType) {
          QuickPickerAction.CALL -> "Appeler un prospect"
          QuickPickerAction.WHATSAPP -> "Contacter sur WhatsApp"
        }
      )
    },
    text = {
      Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        if (members.isEmpty()) {
          Text(
            text = "Aucun prospect enregistré pour le moment. Créez d'abord une fiche prospect.",
            style = MaterialTheme.typography.bodyMedium,
          )
        } else {
          OutlinedTextField(
            value = searchQuery,
            onValueChange = { searchQuery = it },
            placeholder = { Text("Filtrer par nom ou numéro...") },
            leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
            singleLine = true,
            modifier = Modifier.fillMaxWidth().testTag("quick_picker_search"),
          )
          LazyColumn(
            modifier = Modifier.fillMaxWidth().heightIn(max = 280.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            items(filtered, key = { it.id }) { member ->
              Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                modifier =
                  Modifier.fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .clickable { onPickMember(member) }
                    .minimumInteractiveComponentSize(),
              ) {
                Row(
                  modifier = Modifier.fillMaxWidth().padding(12.dp),
                  horizontalArrangement = Arrangement.SpaceBetween,
                  verticalAlignment = Alignment.CenterVertically,
                ) {
                  Column(modifier = Modifier.weight(1f)) {
                    Text(
                      text = member.name,
                      style = MaterialTheme.typography.titleSmall,
                      fontWeight = FontWeight.SemiBold,
                    )
                    Text(
                      text = "${member.whatsappPhone} • ${member.status.label}",
                      style = MaterialTheme.typography.bodySmall,
                      color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                  }
                  Icon(
                    imageVector =
                      if (actionType == QuickPickerAction.CALL) Icons.Filled.Call
                      else Icons.AutoMirrored.Filled.Chat,
                    contentDescription = null,
                    tint =
                      if (actionType == QuickPickerAction.CALL) StatusInfo else WhatsAppGreen,
                  )
                }
              }
            }
          }
        }
      }
    },
    confirmButton = {
      if (members.isEmpty()) {
        Button(onClick = onCreateProspect) { Text("Nouveau prospect") }
      }
    },
    dismissButton = {
      TextButton(onClick = onDismiss) { Text("Fermer") }
    },
  )
}

private data class KpiCardData(
  val title: String,
  val value: String,
  val icon: ImageVector,
  val tint: Color,
)

@Composable
private fun KpiCard(data: KpiCardData, modifier: Modifier = Modifier) {
  Card(
    modifier = modifier,
    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)),
  ) {
    Column(
      modifier = Modifier.fillMaxWidth().padding(14.dp),
      verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      Surface(
        shape = RoundedCornerShape(10.dp),
        color = data.tint.copy(alpha = 0.14f),
      ) {
        Icon(
          imageVector = data.icon,
          contentDescription = null,
          tint = data.tint,
          modifier = Modifier.padding(8.dp).size(20.dp),
        )
      }
      Text(
        text = data.value,
        style = MaterialTheme.typography.titleLarge,
        fontWeight = FontWeight.Bold,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )
      Text(
        text = data.title,
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )
    }
  }
}

@Composable
private fun DashboardReminderCard(
  followUp: FollowUp,
  isOverdue: Boolean,
  currencySymbol: String,
  onSendWhatsApp: () -> Unit,
  onMarkDone: () -> Unit,
) {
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
        Column(modifier = Modifier.weight(1f)) {
          Text(text = followUp.clientName, style = MaterialTheme.typography.titleMedium)
          Text(
            text = "${followUp.reason.label} • ${Formatters.formatDate(followUp.dueDate)}",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
        StatusPill(
          text = if (isOverdue) "En retard" else "Aujourd'hui",
          containerColor =
            if (isOverdue) StatusDanger.copy(alpha = 0.15f) else StatusWarning.copy(alpha = 0.16f),
          contentColor = if (isOverdue) StatusDanger else StatusWarning,
        )
      }

      if (followUp.productName.isNotBlank() || followUp.amount != null) {
        val amt = followUp.amount?.let { Formatters.formatCurrency(it, currencySymbol) } ?: ""
        Text(
          text = listOf(followUp.productName, amt).filter { it.isNotBlank() }.joinToString(" • "),
          style = MaterialTheme.typography.labelMedium,
          color = MaterialTheme.colorScheme.primary,
        )
      }

      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        Button(
          onClick = onSendWhatsApp,
          colors = ButtonDefaults.buttonColors(containerColor = WhatsAppGreen, contentColor = Color.White),
          modifier = Modifier.weight(1f).minimumInteractiveComponentSize(),
        ) {
          Icon(
            imageVector = Icons.AutoMirrored.Filled.Chat,
            contentDescription = null,
            modifier = Modifier.size(18.dp),
          )
          Spacer(modifier = Modifier.width(6.dp))
          Text("WhatsApp", maxLines = 1)
        }
        OutlinedButton(
          onClick = onMarkDone,
          modifier = Modifier.weight(1f).minimumInteractiveComponentSize(),
        ) {
          Icon(
            imageVector = Icons.Filled.CheckCircle,
            contentDescription = null,
            modifier = Modifier.size(18.dp),
          )
          Spacer(modifier = Modifier.width(6.dp))
          Text("Fait", maxLines = 1)
        }
      }
    }
  }
}

@Composable
private fun BusinessSystemBreakdownCard(stats: BusinessSystemStats) {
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
          modifier = Modifier.weight(1f),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          Icon(
            imageVector = Icons.Filled.BusinessCenter,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(20.dp),
          )
          Text(
            text = stats.systemName,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
        }
        StatusPill(
          text = "${stats.totalProspects} prospect(s)",
          containerColor = MaterialTheme.colorScheme.primaryContainer,
          contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
        )
      }
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
      ) {
        SystemMiniStat("Nouveaux", stats.newCount)
        SystemMiniStat("Contactés", stats.contactedCount)
        SystemMiniStat("Intéressés", stats.interestedCount)
        SystemMiniStat("Convertis", stats.convertedClientsCount, highlight = true)
        SystemMiniStat("Relances", stats.pendingFollowUpsCount)
      }
    }
  }
}

@Composable
private fun SystemMiniStat(label: String, count: Int, highlight: Boolean = false) {
  Column(horizontalAlignment = Alignment.CenterHorizontally) {
    Text(
      text = count.toString(),
      style = MaterialTheme.typography.titleSmall,
      fontWeight = FontWeight.Bold,
      color = if (highlight) StatusSuccess else MaterialTheme.colorScheme.onSurface,
    )
    Text(
      text = label,
      style = MaterialTheme.typography.labelSmall,
      color = MaterialTheme.colorScheme.onSurfaceVariant,
      maxLines = 1,
    )
  }
}

