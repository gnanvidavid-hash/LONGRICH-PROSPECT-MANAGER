package com.example.ui.screens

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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.PersonSearch
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SecondaryTabRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.model.FollowUp
import com.example.model.Member
import com.example.model.MessageTemplate
import com.example.model.ReminderReason
import com.example.ui.MainUiState
import com.example.ui.components.ConfirmDeleteDialog
import com.example.ui.components.DatePickerField
import com.example.ui.components.DropdownSelectorField
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.StatusPill
import com.example.ui.components.openWhatsApp
import com.example.ui.theme.StatusDanger
import com.example.ui.theme.StatusInfo
import com.example.ui.theme.StatusSuccess
import com.example.ui.theme.StatusWarning
import com.example.ui.theme.WhatsAppGreen
import com.example.util.Formatters

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FollowUpsScreen(
  uiState: MainUiState,
  onSaveFollowUp: (FollowUp) -> Unit,
  onProposeInactiveFollowUp: (Member) -> Unit,
  onMarkDone: (Long) -> Unit,
  onDeleteFollowUp: (Long) -> Unit,
) {
  val context = LocalContext.current
  var selectedTab by rememberSaveable { mutableIntStateOf(0) }
  var showFormDialog by remember { mutableStateOf(false) }
  var editingFollowUp by remember { mutableStateOf<FollowUp?>(null) }
  var deleteTarget by remember { mutableStateOf<FollowUp?>(null) }

  val todayStart = Formatters.startOfDayMillis()
  val todayEnd = Formatters.endOfDayMillis()

  val todayList =
    remember(uiState.followUps, todayStart, todayEnd) {
      uiState.followUps.filter { !it.isDone && it.dueDate in todayStart..todayEnd }
    }
  val overdueList =
    remember(uiState.followUps, todayStart) {
      uiState.followUps.filter { !it.isDone && it.dueDate < todayStart }
    }
  val upcomingList =
    remember(uiState.followUps, todayEnd) {
      uiState.followUps.filter { !it.isDone && it.dueDate > todayEnd }
    }
  val doneList =
    remember(uiState.followUps) { uiState.followUps.filter { it.isDone } }

  val displayedList =
    when (selectedTab) {
      0 -> todayList
      1 -> overdueList
      2 -> upcomingList
      else -> doneList
    }

  val dueCount = todayList.size + overdueList.size

  Scaffold(
    floatingActionButton = {
      FloatingActionButton(
        onClick = {
          editingFollowUp = null
          showFormDialog = true
        },
        modifier = Modifier.testTag("add_followup_fab"),
      ) {
        Icon(Icons.Filled.Add, contentDescription = "Nouvelle relance")
      }
    }
  ) { innerPadding ->
    Column(modifier = Modifier.fillMaxSize().padding(innerPadding)) {
      Column(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        Text(text = "Relances clients", style = MaterialTheme.typography.headlineMedium)

        if (dueCount > 0) {
          Surface(
            shape = RoundedCornerShape(14.dp),
            color = MaterialTheme.colorScheme.secondaryContainer,
            modifier = Modifier.fillMaxWidth().testTag("followups_alert_banner"),
          ) {
            Row(
              modifier = Modifier.fillMaxWidth().padding(12.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
              Icon(
                imageVector = Icons.Filled.NotificationsActive,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.secondary,
              )
              Text(
                text =
                  "${todayList.size} relance(s) aujourd'hui • ${overdueList.size} en retard",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSecondaryContainer,
              )
            }
          }
        }

        if (uiState.inactiveProspects.isNotEmpty()) {
          val nextInactive = uiState.inactiveProspects.first()
          Surface(
            shape = RoundedCornerShape(14.dp),
            color = StatusWarning.copy(alpha = 0.14f),
            border = BorderStroke(1.dp, StatusWarning.copy(alpha = 0.4f)),
            modifier = Modifier.fillMaxWidth().testTag("followups_inactive_card"),
          ) {
            Row(
              modifier = Modifier.fillMaxWidth().padding(12.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
              Icon(
                imageVector = Icons.Filled.PersonSearch,
                contentDescription = null,
                tint = StatusWarning,
              )
              Column(modifier = Modifier.weight(1f)) {
                Text(
                  text = "${uiState.inactiveProspects.size} prospect(s) inactif(s) (7j+)",
                  style = MaterialTheme.typography.labelLarge,
                  fontWeight = FontWeight.SemiBold,
                )
                Text(
                  text = "Prochain : ${nextInactive.name} (${nextInactive.interestType.label})",
                  style = MaterialTheme.typography.bodySmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
              }
              OutlinedButton(
                onClick = { onProposeInactiveFollowUp(nextInactive) },
                modifier = Modifier.minimumInteractiveComponentSize().testTag("propose_inactive_followup_btn"),
              ) {
                Text("Relancer")
              }
            }
          }
        }
      }

      SecondaryTabRow(selectedTabIndex = selectedTab) {
        Tab(
          selected = selectedTab == 0,
          onClick = { selectedTab = 0 },
          text = { Text("Aujourd'hui (${todayList.size})", maxLines = 1) },
        )
        Tab(
          selected = selectedTab == 1,
          onClick = { selectedTab = 1 },
          text = { Text("En retard (${overdueList.size})", maxLines = 1) },
        )
        Tab(
          selected = selectedTab == 2,
          onClick = { selectedTab = 2 },
          text = { Text("À venir (${upcomingList.size})", maxLines = 1) },
        )
        Tab(
          selected = selectedTab == 3,
          onClick = { selectedTab = 3 },
          text = { Text("Faites (${doneList.size})", maxLines = 1) },
        )
      }

      if (displayedList.isEmpty()) {
        LazyColumn(modifier = Modifier.fillMaxSize(), contentPadding = PaddingValues(16.dp)) {
          item {
            EmptyStateCard(
              icon = Icons.Filled.NotificationsActive,
              title = "Aucune relance dans cette vue",
              description =
                "Planifiez des rappels de paiement, nouvelles commandes, suivis ou anniversaires avec vos modèles WhatsApp.",
              actionLabel = "Créer une relance",
              onAction = {
                editingFollowUp = null
                showFormDialog = true
              },
              actionTestTag = "followups_empty_add_btn",
            )
          }
        }
      } else {
        LazyColumn(
          modifier = Modifier.fillMaxSize(),
          contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 92.dp),
          verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
          items(displayedList, key = { it.id }) { item ->
            val formattedAmt =
              item.amount?.let { Formatters.formatCurrency(it, uiState.settings.currencySymbol) }
                ?: ""
            val resolvedMessage =
              Formatters.resolveMessageTemplate(
                item.message,
                item.clientName,
                item.productName,
                formattedAmt,
              )

            FollowUpCard(
              followUp = item,
              resolvedMessage = resolvedMessage,
              isOverdue = !item.isDone && item.dueDate < todayStart,
              isToday = !item.isDone && item.dueDate in todayStart..todayEnd,
              onSendWhatsApp = {
                openWhatsApp(context, item.whatsappPhone, resolvedMessage)
              },
              onMarkDone = { onMarkDone(item.id) },
              onEdit = {
                editingFollowUp = item
                showFormDialog = true
              },
              onDelete = { deleteTarget = item },
            )
          }
        }
      }
    }
  }

  if (showFormDialog) {
    FollowUpFormDialog(
      initial = editingFollowUp,
      members = uiState.members,
      templates = uiState.templates,
      currencySymbol = uiState.settings.currencySymbol,
      onDismiss = { showFormDialog = false },
      onSave = { saved ->
        onSaveFollowUp(saved)
        showFormDialog = false
      },
    )
  }

  deleteTarget?.let { target ->
    ConfirmDeleteDialog(
      title = "Supprimer cette relance ?",
      message = "Voulez-vous supprimer le rappel pour « ${target.clientName} » ?",
      onConfirm = {
        onDeleteFollowUp(target.id)
        deleteTarget = null
      },
      onDismiss = { deleteTarget = null },
    )
  }
}

@Composable
private fun FollowUpCard(
  followUp: FollowUp,
  resolvedMessage: String,
  isOverdue: Boolean,
  isToday: Boolean,
  onSendWhatsApp: () -> Unit,
  onMarkDone: () -> Unit,
  onEdit: () -> Unit,
  onDelete: () -> Unit,
) {
  val (pillBg, pillFg, pillText) =
    when {
      followUp.isDone -> Triple(StatusSuccess.copy(alpha = 0.16f), StatusSuccess, "Terminée")
      isOverdue -> Triple(StatusDanger.copy(alpha = 0.15f), StatusDanger, "En retard")
      isToday -> Triple(StatusWarning.copy(alpha = 0.16f), StatusWarning, "Aujourd'hui")
      else -> Triple(StatusInfo.copy(alpha = 0.15f), StatusInfo, "À venir")
    }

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
        verticalAlignment = Alignment.Top,
      ) {
        Column(modifier = Modifier.weight(1f)) {
          Text(
            text = followUp.clientName,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
          )
          Text(
            text =
              "${followUp.reason.label} • ${Formatters.formatDate(followUp.dueDate)} • ${followUp.whatsappPhone}",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
        StatusPill(text = pillText, containerColor = pillBg, contentColor = pillFg)
      }

      Surface(
        shape = RoundedCornerShape(10.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
      ) {
        Text(
          text = resolvedMessage,
          style = MaterialTheme.typography.bodySmall,
          modifier = Modifier.fillMaxWidth().padding(10.dp),
        )
      }

      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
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
          Text("Envoyer sur WhatsApp", maxLines = 1)
        }

        if (!followUp.isDone) {
          OutlinedButton(
            onClick = onMarkDone,
            modifier = Modifier.minimumInteractiveComponentSize(),
          ) {
            Icon(
              imageVector = Icons.Filled.CheckCircle,
              contentDescription = "Marquer comme fait",
              modifier = Modifier.size(18.dp),
            )
            Spacer(modifier = Modifier.width(4.dp))
            Text("Fait")
          }
        }
        IconButton(onClick = onEdit, modifier = Modifier.minimumInteractiveComponentSize()) {
          Icon(Icons.Filled.Edit, contentDescription = "Modifier")
        }
        IconButton(onClick = onDelete, modifier = Modifier.minimumInteractiveComponentSize()) {
          Icon(
            Icons.Filled.Delete,
            contentDescription = "Supprimer",
            tint = MaterialTheme.colorScheme.error,
          )
        }
      }
    }
  }
}

@Composable
private fun FollowUpFormDialog(
  initial: FollowUp?,
  members: List<Member>,
  templates: List<MessageTemplate>,
  currencySymbol: String,
  onDismiss: () -> Unit,
  onSave: (FollowUp) -> Unit,
) {
  var selectedMemberId by remember { mutableStateOf(initial?.memberId) }
  var clientName by remember { mutableStateOf(initial?.clientName ?: "") }
  var phone by remember { mutableStateOf(initial?.whatsappPhone ?: "") }
  var dueDate by remember { mutableStateOf(initial?.dueDate ?: System.currentTimeMillis()) }
  var reason by remember { mutableStateOf(initial?.reason ?: ReminderReason.SUIVI) }
  var productName by remember { mutableStateOf(initial?.productName ?: "") }
  var amountText by remember { mutableStateOf(initial?.amount?.toString() ?: "") }
  var message by remember {
    mutableStateOf(
      initial?.message
        ?: templates.firstOrNull { it.reason == ReminderReason.SUIVI }?.body
        ?: "Bonjour {nom}, je vous contacte pour votre suivi Longrich."
    )
  }
  var errorMsg by remember { mutableStateOf<String?>(null) }

  val memberOptions = remember(members) { listOf<Member?>(null) + members }

  AlertDialog(
    onDismissRequest = onDismiss,
    title = { Text(if (initial == null) "Nouvelle relance" else "Modifier la relance") },
    text = {
      Column(
        modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        if (members.isNotEmpty()) {
          DropdownSelectorField(
            label = "Client / Filleul (optionnel)",
            selectedLabel =
              selectedMemberId?.let { id -> members.find { it.id == id }?.name }
                ?: "Saisie manuelle",
            options = memberOptions,
            optionLabel = { it?.name ?: "Saisie manuelle" },
            onOptionSelected = { picked ->
              selectedMemberId = picked?.id
              if (picked != null) {
                clientName = picked.name
                phone = picked.whatsappPhone
              }
            },
          )
        }
        OutlinedTextField(
          value = clientName,
          onValueChange = {
            clientName = it
            errorMsg = null
          },
          label = { Text("Nom du client *") },
          singleLine = true,
          modifier = Modifier.fillMaxWidth().testTag("followup_client_input"),
        )
        OutlinedTextField(
          value = phone,
          onValueChange = {
            phone = it
            errorMsg = null
          },
          label = { Text("Téléphone WhatsApp *") },
          keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
          singleLine = true,
          modifier = Modifier.fillMaxWidth().testTag("followup_phone_input"),
        )
        DatePickerField(
          label = "Date de relance",
          dateMillis = dueDate,
          onDateSelected = { dueDate = it },
        )
        DropdownSelectorField(
          label = "Motif",
          selectedLabel = reason.label,
          options = ReminderReason.entries,
          optionLabel = { it.label },
          onOptionSelected = { picked ->
            reason = picked
            if (initial == null) {
              templates.firstOrNull { it.reason == picked }?.let { message = it.body }
            }
          },
        )
        if (templates.isNotEmpty()) {
          DropdownSelectorField(
            label = "Modèle de message",
            selectedLabel = "Choisir un modèle",
            options = templates,
            optionLabel = { it.title },
            onOptionSelected = { tpl -> message = tpl.body },
          )
        }
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          OutlinedTextField(
            value = productName,
            onValueChange = { productName = it },
            label = { Text("{produit}") },
            singleLine = true,
            modifier = Modifier.weight(1f),
          )
          OutlinedTextField(
            value = amountText,
            onValueChange = { amountText = it.filter { ch -> ch.isDigit() } },
            label = { Text("{montant}") },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            singleLine = true,
            modifier = Modifier.weight(1f),
          )
        }
        OutlinedTextField(
          value = message,
          onValueChange = { message = it },
          label = { Text("Message ({nom}, {produit}, {montant})") },
          minLines = 3,
          maxLines = 5,
          modifier = Modifier.fillMaxWidth().testTag("followup_message_input"),
        )

        val formattedAmt =
          amountText.toLongOrNull()?.let { Formatters.formatCurrency(it, currencySymbol) } ?: ""
        val preview =
          Formatters.resolveMessageTemplate(message, clientName, productName, formattedAmt)
        Text(
          text = "Aperçu : $preview",
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.primary,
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
          if (clientName.isBlank()) {
            errorMsg = "Le nom du client est obligatoire."
            return@Button
          }
          if (Formatters.cleanPhoneDigits(phone).length < 6) {
            errorMsg = "Saisissez un numéro WhatsApp valide."
            return@Button
          }
          onSave(
            FollowUp(
              id = initial?.id ?: 0L,
              memberId = selectedMemberId,
              clientName = clientName.trim(),
              whatsappPhone = phone.trim(),
              dueDate = dueDate,
              reason = reason,
              productName = productName.trim(),
              amount = amountText.toLongOrNull(),
              message = message.trim(),
              isDone = initial?.isDone ?: false,
              completedAt = initial?.completedAt,
            )
          )
        },
        modifier = Modifier.testTag("followup_save_button"),
      ) {
        Text("Enregistrer")
      }
    },
    dismissButton = { TextButton(onClick = onDismiss) { Text("Annuler") } },
  )
}
