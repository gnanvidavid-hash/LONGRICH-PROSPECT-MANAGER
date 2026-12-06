package com.example.ui.screens

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.Assessment
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material.icons.filled.LocalShipping
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.PersonSearch
import androidx.compose.material.icons.filled.Savings
import androidx.compose.material.icons.filled.ShoppingBag
import androidx.compose.material.icons.filled.TaskAlt
import androidx.compose.material.icons.filled.TrendingUp
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.model.FollowUp
import com.example.model.ThemeMode
import com.example.ui.MainUiState
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.PasswordField
import com.example.ui.components.StatusPill
import com.example.ui.components.openWhatsApp
import com.example.ui.theme.StatusDanger
import com.example.ui.theme.StatusInfo
import com.example.ui.theme.StatusSuccess
import com.example.ui.theme.StatusWarning
import com.example.ui.theme.WhatsAppGreen
import com.example.util.Formatters
import com.example.util.NotificationHelper

@Composable
fun DashboardScreen(
  uiState: MainUiState,
  adminAuthError: String?,
  onToggleTheme: () -> Unit,
  onLock: () -> Unit,
  onSignOut: () -> Unit,
  onUnlockAdmin: (String) -> Boolean,
  onClearAdminAuthError: () -> Unit,
  onOpenAdmin: () -> Unit,
  onOpenFollowUps: () -> Unit,
  onOpenSales: () -> Unit,
  onOpenAiAssistant: () -> Unit,
  onOpenReports: () -> Unit,
  onMarkFollowUpDone: (Long) -> Unit,
) {
  val context = LocalContext.current
  val settings = uiState.settings
  val kpis = uiState.dashboardKpis
  val todayEnd = Formatters.endOfDayMillis()
  val todayStart = Formatters.startOfDayMillis()
  val todayReminders =
    uiState.followUps.filter { !it.isDone && it.dueDate <= todayEnd }.sortedBy { it.dueDate }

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
  var showAdminPrompt by remember { mutableStateOf(false) }
  var adminCodeInput by remember { mutableStateOf("") }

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
          Text(
            text = "Tableau de bord • ${Formatters.formatDate(System.currentTimeMillis())}",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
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
              contentDescription = "Verrouiller l'application",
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
              DropdownMenuItem(
                text = { Text("Accès administrateur") },
                onClick = {
                  showOverflowMenu = false
                  if (uiState.isAdminTabVisible) {
                    onOpenAdmin()
                  } else {
                    onClearAdminAuthError()
                    adminCodeInput = ""
                    showAdminPrompt = true
                  }
                },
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
                text = "Nouveaux filleuls",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.9f),
              )
              Text(
                text = "${kpis.monthlyNewRecruits} / ${settings.monthlyRecruitsGoal} filleuls",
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

    // 5 KPI Cards in Responsive Grid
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
              title = "Filleuls actifs",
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

  if (showAdminPrompt) {
    AlertDialog(
      onDismissRequest = { showAdminPrompt = false },
      title = { Text("Accès administrateur") },
      text = {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
          Text(
            text = "Saisissez le mot de passe administrateur pour afficher l'icône d'administration.",
            style = MaterialTheme.typography.bodySmall,
          )
          PasswordField(
            value = adminCodeInput,
            onValueChange = {
              adminCodeInput = it
              if (adminAuthError != null) onClearAdminAuthError()
            },
            label = "Mot de passe administrateur",
            fieldTestTag = "dashboard_admin_code_input",
            toggleTestTag = "dashboard_admin_code_toggle",
            isError = adminAuthError != null,
            errorText = adminAuthError,
            imeAction = ImeAction.Done,
            onDone = {
              if (onUnlockAdmin(adminCodeInput)) {
                showAdminPrompt = false
                onOpenAdmin()
              }
            },
          )
        }
      },
      confirmButton = {
        Button(
          onClick = {
            if (onUnlockAdmin(adminCodeInput)) {
              showAdminPrompt = false
              onOpenAdmin()
            }
          },
          modifier = Modifier.testTag("dashboard_admin_unlock_btn"),
        ) {
          Text("Déverrouiller")
        }
      },
      dismissButton = {
        TextButton(onClick = { showAdminPrompt = false }) { Text("Annuler") }
      },
    )
  }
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
