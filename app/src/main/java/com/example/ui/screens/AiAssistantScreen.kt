package com.example.ui.screens

import android.content.Intent
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Assessment
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SecondaryTabRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.ai.AiAssistantUiState
import com.example.data.ai.AiRequest
import com.example.model.AiTaskType
import com.example.model.FollowUp
import com.example.model.InterestType
import com.example.model.Member
import com.example.model.MembershipPack
import com.example.model.Product
import com.example.model.ReminderReason
import com.example.ui.MainUiState
import com.example.ui.components.DropdownSelectorField
import com.example.ui.components.StatusPill
import com.example.ui.components.openWhatsApp
import com.example.ui.theme.StatusInfo
import com.example.ui.theme.StatusSuccess
import com.example.ui.theme.WhatsAppGreen
import com.example.util.BusinessCalculations
import com.example.util.CommercialReport
import com.example.util.Formatters

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AiAssistantScreen(
  uiState: MainUiState,
  aiState: AiAssistantUiState,
  initialTab: Int = 0,
  openReportsSignal: Int = 0,
  onGenerateAi: (AiRequest) -> Unit,
  onCreateFollowUp: (FollowUp) -> Unit,
  onNotifyMessage: (String) -> Unit,
) {
  var selectedTab by rememberSaveable(initialTab) { mutableIntStateOf(initialTab.coerceIn(0, 1)) }

  LaunchedEffect(openReportsSignal) {
    if (openReportsSignal > 0) {
      selectedTab = 1
    }
  }

  Column(modifier = Modifier.fillMaxSize()) {
    Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp)) {
      Text(
        text = "Prospect Manager AI",
        style = MaterialTheme.typography.headlineMedium,
      )
      Text(
        text = "Assistant commercial intelligent & rapports automatisés",
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
    }

    SecondaryTabRow(selectedTabIndex = selectedTab) {
      Tab(
        selected = selectedTab == 0,
        onClick = { selectedTab = 0 },
        text = { Text("Assistant IA") },
        modifier = Modifier.testTag("ai_tab_assistant"),
      )
      Tab(
        selected = selectedTab == 1,
        onClick = { selectedTab = 1 },
        text = { Text("Rapports (Jour / Mois)") },
        modifier = Modifier.testTag("ai_tab_reports"),
      )
    }

    if (selectedTab == 0) {
      AiGeneratorTab(
        uiState = uiState,
        aiState = aiState,
        onGenerateAi = onGenerateAi,
        onCreateFollowUp = onCreateFollowUp,
        onNotifyMessage = onNotifyMessage,
      )
    } else {
      CommercialReportsTab(
        uiState = uiState,
        onNotifyMessage = onNotifyMessage,
      )
    }
  }
}

@Composable
private fun AiGeneratorTab(
  uiState: MainUiState,
  aiState: AiAssistantUiState,
  onGenerateAi: (AiRequest) -> Unit,
  onCreateFollowUp: (FollowUp) -> Unit,
  onNotifyMessage: (String) -> Unit,
) {
  val context = LocalContext.current
  val clipboardManager = LocalClipboardManager.current

  var selectedTask by rememberSaveable { mutableStateOf(AiTaskType.WHATSAPP_MESSAGE) }
  var selectedInterest by rememberSaveable { mutableStateOf(InterestType.PRODUITS) }
  var selectedMemberId by rememberSaveable { mutableStateOf<Long?>(null) }
  var selectedProductId by rememberSaveable { mutableStateOf<Long?>(null) }
  var selectedPackId by rememberSaveable { mutableStateOf<String?>(null) }
  var customPrompt by rememberSaveable { mutableStateOf("") }

  val selectedMember = remember(uiState.members, selectedMemberId) {
    uiState.members.find { it.id == selectedMemberId }
  }
  val selectedProduct = remember(uiState.products, selectedProductId) {
    uiState.products.find { it.id == selectedProductId }
  }
  val selectedPack = remember(uiState.packs, selectedPackId) {
    uiState.packs.find { it.id == selectedPackId }
  }

  LaunchedEffect(selectedMember?.id) {
    if (selectedMember != null) {
      selectedInterest = selectedMember.interestType
    }
  }

  val memberOptions = remember(uiState.members) { listOf<Member?>(null) + uiState.members }
  val productOptions = remember(uiState.products) { listOf<Product?>(null) + uiState.products }
  val packOptions = remember(uiState.packs) { listOf<MembershipPack?>(null) + uiState.packs }

  LazyColumn(
    modifier = Modifier.fillMaxSize(),
    contentPadding = PaddingValues(16.dp),
    verticalArrangement = Arrangement.spacedBy(12.dp),
  ) {
    item {
      Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.25f)),
      ) {
        Row(
          modifier = Modifier.fillMaxWidth().padding(12.dp),
          horizontalArrangement = Arrangement.spacedBy(10.dp),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Icon(
            imageVector = Icons.Filled.Verified,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
          )
          Text(
            text =
              "Sécurité commerciale : l'assistant distingue Produits vs Opportunité et s'appuie uniquement sur votre catalogue validé (aucun prix ni revenu inventé).",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onPrimaryContainer,
          )
        }
      }
    }

    item {
      Text(
        text = "1. Action souhaitée",
        style = MaterialTheme.typography.titleSmall,
        fontWeight = FontWeight.SemiBold,
      )
      Row(
        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(top = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        AiTaskType.entries.forEach { task ->
          FilterChip(
            selected = selectedTask == task,
            onClick = { selectedTask = task },
            label = { Text(task.label) },
          )
        }
      }
      Text(
        text = selectedTask.shortHint,
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(top = 4.dp),
      )
    }

    item {
      Text(
        text = "2. Intérêt du prospect",
        style = MaterialTheme.typography.titleSmall,
        fontWeight = FontWeight.SemiBold,
      )
      Row(
        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(top = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        InterestType.entries.forEach { interest ->
          FilterChip(
            selected = selectedInterest == interest,
            onClick = { selectedInterest = interest },
            label = { Text(interest.label) },
          )
        }
      }
    }

    item {
      Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        if (uiState.members.isNotEmpty()) {
          DropdownSelectorField(
            label = "Prospect / Contact ciblé (optionnel)",
            selectedLabel = selectedMember?.name ?: "Aucun (modèle adaptable)",
            options = memberOptions,
            optionLabel = { m ->
              m?.let { "${it.name} (${it.interestType.label})" } ?: "Aucun (modèle adaptable)"
            },
            onOptionSelected = { m -> selectedMemberId = m?.id },
            testTag = "ai_member_selector",
          )
        }

        if (selectedInterest != InterestType.OPPORTUNITE && uiState.products.isNotEmpty()) {
          DropdownSelectorField(
            label = "Produit validé du catalogue (optionnel)",
            selectedLabel = selectedProduct?.name ?: "Tout le catalogue validé",
            options = productOptions,
            optionLabel = { p ->
              p?.let {
                "${it.name} (${Formatters.formatCurrency(it.sellingPrice, uiState.settings.currencySymbol)})"
              } ?: "Tout le catalogue validé"
            },
            onOptionSelected = { p -> selectedProductId = p?.id },
            testTag = "ai_product_selector",
          )
        }

        if (selectedInterest != InterestType.PRODUITS && uiState.packs.isNotEmpty()) {
          DropdownSelectorField(
            label = "Pack d'adhésion validé (optionnel)",
            selectedLabel = selectedPack?.name ?: "Tous les packs validés",
            options = packOptions,
            optionLabel = { pk ->
              pk?.let {
                "${it.name} (${Formatters.formatCurrency(it.amount, uiState.settings.currencySymbol)})"
              } ?: "Tous les packs validés"
            },
            onOptionSelected = { pk -> selectedPackId = pk?.id },
            testTag = "ai_pack_selector",
          )
        }

        OutlinedTextField(
          value = customPrompt,
          onValueChange = { customPrompt = it },
          label = {
            Text(
              if (selectedTask == AiTaskType.OBJECTION_HANDLER)
                "Objection du prospect (ex : c'est cher, pas le temps...)"
              else "Précisions / contexte (optionnel)"
            )
          },
          minLines = 2,
          maxLines = 4,
          modifier = Modifier.fillMaxWidth().testTag("ai_custom_prompt_input"),
        )

        Button(
          onClick = {
            onGenerateAi(
              AiRequest(
                taskType = selectedTask,
                interestType = selectedInterest,
                targetMember = selectedMember,
                targetProduct = selectedProduct,
                targetPack = selectedPack,
                customPrompt = customPrompt,
              )
            )
          },
          enabled = aiState !is AiAssistantUiState.Loading,
          modifier = Modifier.fillMaxWidth().minimumInteractiveComponentSize().testTag("ai_generate_button"),
        ) {
          if (aiState is AiAssistantUiState.Loading) {
            CircularProgressIndicator(
              modifier = Modifier.size(18.dp),
              strokeWidth = 2.dp,
              color = MaterialTheme.colorScheme.onPrimary,
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text("Génération en cours...")
          } else {
            Icon(Icons.Filled.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(8.dp))
            Text("Générer avec Prospect Manager AI")
          }
        }
      }
    }

    when (aiState) {
      AiAssistantUiState.Idle -> Unit
      AiAssistantUiState.Loading -> {
        item {
          Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)),
          ) {
            Row(
              modifier = Modifier.fillMaxWidth().padding(16.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
              CircularProgressIndicator(modifier = Modifier.size(22.dp), strokeWidth = 2.5.dp)
              Text(
                text = "Rédaction en cours à partir de vos données validées...",
                style = MaterialTheme.typography.bodyMedium,
              )
            }
          }
        }
      }
      is AiAssistantUiState.Error -> {
        item {
          Card(
            modifier = Modifier.fillMaxWidth().testTag("ai_error_card"),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer),
          ) {
            Row(
              modifier = Modifier.fillMaxWidth().padding(14.dp),
              horizontalArrangement = Arrangement.spacedBy(10.dp),
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Icon(
                imageVector = Icons.Filled.ErrorOutline,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onErrorContainer,
              )
              Text(
                text = aiState.message,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onErrorContainer,
              )
            }
          }
        }
      }
      is AiAssistantUiState.Streaming,
      is AiAssistantUiState.Success -> {
        val textContent =
          when (aiState) {
            is AiAssistantUiState.Streaming -> aiState.text
            is AiAssistantUiState.Success -> aiState.text
            else -> ""
          }
        val taskUsed =
          when (aiState) {
            is AiAssistantUiState.Streaming -> aiState.taskType
            is AiAssistantUiState.Success -> aiState.taskType
            else -> selectedTask
          }
        val isComplete = aiState is AiAssistantUiState.Success

        item {
          Card(
            modifier = Modifier.fillMaxWidth().testTag("ai_result_card"),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)),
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
                StatusPill(
                  text = taskUsed.label,
                  containerColor = MaterialTheme.colorScheme.primaryContainer,
                  contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                )
                if (!isComplete) {
                  CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                }
              }

              Text(
                text = textContent,
                style = MaterialTheme.typography.bodyMedium,
              )

              if (isComplete) {
                Row(
                  modifier = Modifier.fillMaxWidth(),
                  horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                  OutlinedButton(
                    onClick = {
                      clipboardManager.setText(AnnotatedString(textContent))
                      onNotifyMessage("Réponse copiée dans le presse-papiers.")
                    },
                    modifier = Modifier.weight(1f).minimumInteractiveComponentSize().testTag("ai_copy_btn"),
                  ) {
                    Icon(Icons.Filled.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Copier", maxLines = 1)
                  }

                  Button(
                    onClick = {
                      val phone = selectedMember?.whatsappPhone.orEmpty()
                      if (phone.isNotBlank()) {
                        openWhatsApp(context, phone, textContent)
                      } else {
                        val shareIntent =
                          Intent(Intent.ACTION_SEND).apply {
                            type = "text/plain"
                            putExtra(Intent.EXTRA_TEXT, textContent)
                          }
                        context.startActivity(Intent.createChooser(shareIntent, "Partager le message"))
                      }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = WhatsAppGreen, contentColor = Color.White),
                    modifier = Modifier.weight(1f).minimumInteractiveComponentSize().testTag("ai_whatsapp_btn"),
                  ) {
                    Icon(Icons.AutoMirrored.Filled.Chat, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(if (selectedMember != null) "WhatsApp" else "Partager", maxLines = 1)
                  }
                }

                if (selectedMember != null) {
                  OutlinedButton(
                    onClick = {
                      onCreateFollowUp(
                        FollowUp(
                          memberId = selectedMember.id,
                          clientName = selectedMember.name,
                          whatsappPhone = selectedMember.whatsappPhone,
                          dueDate = System.currentTimeMillis() + (2L * 86_400_000L),
                          reason = ReminderReason.SUIVI,
                          productName = selectedProduct?.name ?: "",
                          amount = selectedProduct?.sellingPrice,
                          message = textContent,
                        )
                      )
                    },
                    modifier = Modifier.fillMaxWidth().minimumInteractiveComponentSize().testTag("ai_create_followup_btn"),
                  ) {
                    Icon(Icons.Filled.NotificationsActive, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Planifier cette relance à J+2 pour ${selectedMember.name}")
                  }
                }
              }
            }
          }
        }
      }
    }
  }
}

@Composable
private fun CommercialReportsTab(
  uiState: MainUiState,
  onNotifyMessage: (String) -> Unit,
) {
  val context = LocalContext.current
  val clipboardManager = LocalClipboardManager.current
  var isMonthly by rememberSaveable { mutableStateOf(false) }

  val report = if (isMonthly) uiState.monthlyReport else uiState.dailyReport
  val formattedText =
    remember(report, uiState.settings.currencySymbol) {
      BusinessCalculations.formatReportAsText(report, uiState.settings.currencySymbol)
    }

  LazyColumn(
    modifier = Modifier.fillMaxSize(),
    contentPadding = PaddingValues(16.dp),
    verticalArrangement = Arrangement.spacedBy(12.dp),
  ) {
    item {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        FilterChip(
          selected = !isMonthly,
          onClick = { isMonthly = false },
          label = { Text("Rapport quotidien") },
          modifier = Modifier.testTag("report_daily_chip"),
        )
        FilterChip(
          selected = isMonthly,
          onClick = { isMonthly = true },
          label = { Text("Rapport mensuel") },
          modifier = Modifier.testTag("report_monthly_chip"),
        )
      }
    }

    item {
      ReportSummaryCard(
        report = report,
        currencySymbol = uiState.settings.currencySymbol,
      )
    }

    item {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        OutlinedButton(
          onClick = {
            clipboardManager.setText(AnnotatedString(formattedText))
            onNotifyMessage("Rapport copié dans le presse-papiers.")
          },
          modifier = Modifier.weight(1f).minimumInteractiveComponentSize().testTag("report_copy_btn"),
        ) {
          Icon(Icons.Filled.ContentCopy, contentDescription = null, modifier = Modifier.size(18.dp))
          Spacer(modifier = Modifier.width(6.dp))
          Text("Copier")
        }
        Button(
          onClick = {
            val intent =
              Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(Intent.EXTRA_SUBJECT, report.periodLabel)
                putExtra(Intent.EXTRA_TEXT, formattedText)
              }
            context.startActivity(Intent.createChooser(intent, "Partager le rapport"))
          },
          modifier = Modifier.weight(1f).minimumInteractiveComponentSize().testTag("report_share_btn"),
        ) {
          Icon(Icons.Filled.Share, contentDescription = null, modifier = Modifier.size(18.dp))
          Spacer(modifier = Modifier.width(6.dp))
          Text("Partager")
        }
      }
    }
  }
}

@Composable
private fun ReportSummaryCard(
  report: CommercialReport,
  currencySymbol: String,
) {
  Card(
    modifier = Modifier.fillMaxWidth(),
    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)),
  ) {
    Column(
      modifier = Modifier.fillMaxWidth().padding(16.dp),
      verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Column(modifier = Modifier.weight(1f)) {
          Text(
            text = report.periodLabel,
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold,
          )
          Text(
            text = "Du ${Formatters.formatDate(report.startMillis)} au ${Formatters.formatDate(report.endMillis)}",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
        Icon(
          imageVector = Icons.Filled.Assessment,
          contentDescription = null,
          tint = MaterialTheme.colorScheme.primary,
        )
      }

      ReportSection(title = "Prospection & Conversion") {
        ReportRow("Nouveaux prospects / contacts", "${report.newProspectsCount}")
        ReportRow("Intérêt Produits", "${report.productInterestCount}")
        ReportRow("Intérêt Opportunité", "${report.opportunityInterestCount}")
        ReportRow("Fiches clients créées", "${report.convertedClientsCount}", highlight = StatusSuccess)
      }

      ReportSection(title = "Commandes & Chiffres") {
        ReportRow("Commandes créées", "${report.ordersCreatedCount}")
        ReportRow("Commandes confirmées", "${report.ordersConfirmedCount}")
        ReportRow("Commandes livrées", "${report.ordersDeliveredCount}", highlight = StatusInfo)
        ReportRow(
          "Chiffre d'affaires confirmé",
          Formatters.formatCurrency(report.confirmedRevenue, currencySymbol),
          highlight = MaterialTheme.colorScheme.primary,
        )
        ReportRow(
          "Marge réalisée",
          Formatters.formatCurrency(report.estimatedMargin, currencySymbol),
        )
        ReportRow(
          "Commissions + Cashback",
          Formatters.formatCurrency(report.commissionsEarned + report.cashbackEarned, currencySymbol),
        )
      }

      ReportSection(title = "Suivi & Relances") {
        ReportRow("Relances effectuées", "${report.followUpsDoneCount}", highlight = StatusSuccess)
        ReportRow("Relances en attente", "${report.followUpsPendingCount}")
      }
    }
  }
}

@Composable
private fun ReportSection(title: String, content: @Composable () -> Unit) {
  Surface(
    shape = RoundedCornerShape(12.dp),
    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
  ) {
    Column(
      modifier = Modifier.fillMaxWidth().padding(12.dp),
      verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
      Text(
        text = title,
        style = MaterialTheme.typography.labelLarge,
        color = MaterialTheme.colorScheme.primary,
      )
      content()
    }
  }
}

@Composable
private fun ReportRow(label: String, value: String, highlight: Color? = null) {
  Row(
    modifier = Modifier.fillMaxWidth(),
    horizontalArrangement = Arrangement.SpaceBetween,
    verticalAlignment = Alignment.CenterVertically,
  ) {
    Text(
      text = label,
      style = MaterialTheme.typography.bodySmall,
      color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    Text(
      text = value,
      style = MaterialTheme.typography.labelLarge,
      fontWeight = FontWeight.SemiBold,
      color = highlight ?: MaterialTheme.colorScheme.onSurface,
    )
  }
}
