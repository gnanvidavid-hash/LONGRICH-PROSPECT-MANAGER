package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.GroupAdd
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.HowToReg
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Upload
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.model.Client
import com.example.model.InteractionChannel
import com.example.model.Member
import com.example.model.MemberSortOrder
import com.example.model.MemberStatus
import com.example.ui.MainUiState
import com.example.ui.components.ConfirmDeleteDialog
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
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MembersScreen(
  uiState: MainUiState,
  focusSearchSignal: Int = 0,
  onSaveMember: (Member) -> Unit,
  onDeleteMember: (Long) -> Unit,
  onConvertMemberToClient: (Member) -> Unit,
  onDeleteClient: (Long) -> Unit,
  onMergeDuplicateMembers: (keepId: Long, duplicateId: Long) -> Unit,
  onAddInteraction: (memberId: Long, channel: InteractionChannel, summary: String, silent: Boolean) -> Unit,
  onDeleteInteraction: (Long) -> Unit,
  onExportMembersCsv: suspend () -> String,
  onImportMembersCsv: (rawCsv: String, skipDuplicates: Boolean) -> Unit,
  onNotifyMessage: (String) -> Unit,
) {
  val context = LocalContext.current
  val scope = rememberCoroutineScope()
  val searchFocusRequester = remember { FocusRequester() }

  var selectedSection by rememberSaveable { mutableIntStateOf(0) }
  var query by rememberSaveable { mutableStateOf("") }
  var selectedStatus by rememberSaveable { mutableStateOf<MemberStatus?>(null) }
  var selectedCountry by rememberSaveable { mutableStateOf("Tous") }
  var selectedBusinessSystem by rememberSaveable { mutableStateOf("Tous") }
  var sortOrder by rememberSaveable { mutableStateOf(MemberSortOrder.DATE_DESC) }

  LaunchedEffect(focusSearchSignal) {
    if (focusSearchSignal > 0) {
      selectedSection = 0
      runCatching { searchFocusRequester.requestFocus() }
    }
  }

  var editingMember by remember { mutableStateOf<Member?>(null) }
  var showFormDialog by remember { mutableStateOf(false) }
  var memberToDelete by remember { mutableStateOf<Member?>(null) }
  var clientToDelete by remember { mutableStateOf<Client?>(null) }
  var showDuplicatesDialog by remember { mutableStateOf(false) }
  var historyMemberId by remember { mutableStateOf<Long?>(null) }
  var pendingCsvExport by remember { mutableStateOf<String?>(null) }
  var pendingCsvImport by remember { mutableStateOf<String?>(null) }

  fun writeTextToUri(uri: Uri, content: String) {
    runCatching {
      context.contentResolver.openOutputStream(uri)?.use { stream ->
        stream.write(content.toByteArray(Charsets.UTF_8))
      }
      onNotifyMessage("Fichier CSV enregistré.")
    }.onFailure {
      onNotifyMessage("Erreur lors de l'enregistrement du fichier CSV.")
    }
  }

  val exportCsvLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/csv")) { uri ->
      val content = pendingCsvExport
      if (uri != null && content != null) {
        writeTextToUri(uri, content)
      }
      pendingCsvExport = null
    }

  val importCsvLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
      if (uri != null) {
        val raw =
          runCatching {
            context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
          }.getOrNull()
        if (!raw.isNullOrBlank()) {
          pendingCsvImport = raw
        } else {
          onNotifyMessage("Fichier CSV vide ou illisible.")
        }
      }
    }

  val countryOptions =
    remember(uiState.countries, uiState.members) {
      val merged = (uiState.countries + uiState.members.map { it.country }).filter { it.isNotBlank() }.distinct()
      listOf("Tous") + merged
    }
  val systemOptions =
    remember(uiState.settings.businessSystems, uiState.members) {
      val merged =
        (uiState.settings.businessSystems + uiState.members.map { it.businessSystem })
          .map { it.trim() }
          .filter { it.isNotBlank() }
          .distinctBy { it.lowercase() }
      listOf("Tous") + merged
    }
  val memberById = remember(uiState.members) { uiState.members.associateBy { it.id } }
  val interactionsByMember =
    remember(uiState.interactions) { uiState.interactions.groupBy { it.memberId } }
  val duplicateMemberIds =
    remember(uiState.duplicateGroups) {
      uiState.duplicateGroups.flatMap { it.members }.map { it.id }.toSet()
    }

  val filteredMembers =
    remember(
      uiState.members,
      query,
      selectedStatus,
      selectedCountry,
      selectedBusinessSystem,
      sortOrder,
    ) {
      uiState.members
        .filter { member ->
          val matchesQuery =
            query.isBlank() ||
              member.name.contains(query, ignoreCase = true) ||
              member.whatsappPhone.contains(query, ignoreCase = true) ||
              member.country.contains(query, ignoreCase = true) ||
              member.businessSystem.contains(query, ignoreCase = true) ||
              member.status.label.contains(query, ignoreCase = true) ||
              member.packLevel.contains(query, ignoreCase = true) ||
              member.notes.contains(query, ignoreCase = true)
          val matchesStatus = selectedStatus == null || member.status == selectedStatus
          val matchesCountry = selectedCountry == "Tous" || member.country == selectedCountry
          val matchesSystem =
            selectedBusinessSystem == "Tous" ||
              member.businessSystem.equals(selectedBusinessSystem, ignoreCase = true)
          matchesQuery && matchesStatus && matchesCountry && matchesSystem
        }
        .let { list ->
          when (sortOrder) {
            MemberSortOrder.DATE_DESC -> list.sortedByDescending { it.registrationDate }
            MemberSortOrder.DATE_ASC -> list.sortedBy { it.registrationDate }
            MemberSortOrder.NAME_ASC -> list.sortedBy { it.name.lowercase() }
          }
        }
    }

  val filteredClients =
    remember(uiState.clients, query, selectedCountry) {
      uiState.clients.filter { client ->
        val matchesQuery =
          query.isBlank() ||
            client.name.contains(query, ignoreCase = true) ||
            client.whatsappPhone.contains(query, ignoreCase = true) ||
            client.country.contains(query, ignoreCase = true) ||
            client.notes.contains(query, ignoreCase = true)
        val matchesCountry = selectedCountry == "Tous" || client.country == selectedCountry
        matchesQuery && matchesCountry
      }
    }

  val hasActiveFilters =
    query.isNotBlank() ||
      selectedStatus != null ||
      selectedCountry != "Tous" ||
      selectedBusinessSystem != "Tous"

  Scaffold(
    floatingActionButton = {
      if (selectedSection == 0) {
        FloatingActionButton(
          onClick = {
            editingMember = null
            showFormDialog = true
          },
          modifier = Modifier.testTag("add_member_fab"),
        ) {
          Icon(imageVector = Icons.Filled.Add, contentDescription = "Ajouter un contact")
        }
      }
    }
  ) { innerPadding ->
    Column(modifier = Modifier.fillMaxSize().padding(innerPadding)) {
      Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Text(
          text = "Contacts & Clients",
          style = MaterialTheme.typography.headlineMedium,
          modifier = Modifier.weight(1f),
        )
        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
          IconButton(
            onClick = {
              importCsvLauncher.launch(
                arrayOf("text/csv", "text/comma-separated-values", "text/plain", "*/*")
              )
            },
            modifier = Modifier.minimumInteractiveComponentSize().testTag("members_import_csv_btn"),
          ) {
            Icon(Icons.Filled.Upload, contentDescription = "Importer CSV")
          }
          IconButton(
            onClick = {
              scope.launch {
                pendingCsvExport = onExportMembersCsv()
                exportCsvLauncher.launch("contacts_prospect_manager.csv")
              }
            },
            modifier = Modifier.minimumInteractiveComponentSize().testTag("members_export_csv_btn"),
          ) {
            Icon(Icons.Filled.Download, contentDescription = "Exporter CSV")
          }
        }
      }

      SecondaryTabRow(selectedTabIndex = selectedSection) {
        Tab(
          selected = selectedSection == 0,
          onClick = { selectedSection = 0 },
          text = { Text("Prospects (${uiState.members.size})", maxLines = 1) },
        )
        Tab(
          selected = selectedSection == 1,
          onClick = { selectedSection = 1 },
          text = { Text("Clients (${uiState.clients.size})", maxLines = 1) },
        )
      }

      // Quick search bar shared across tabs
      Column(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        OutlinedTextField(
          value = query,
          onValueChange = { query = it },
          placeholder = { Text("Recherche : nom, téléphone, pays, système, note...") },
          leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
          trailingIcon = {
            if (query.isNotEmpty()) {
              IconButton(onClick = { query = "" }) {
                Icon(Icons.Filled.Close, contentDescription = "Effacer")
              }
            }
          },
          singleLine = true,
          modifier =
            Modifier.fillMaxWidth()
              .focusRequester(searchFocusRequester)
              .testTag("members_search_input"),
        )

        if (selectedSection == 0) {
          Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            FilterChip(
              selected = selectedStatus == null,
              onClick = { selectedStatus = null },
              label = { Text("Tous (${uiState.members.size})") },
            )
            MemberStatus.entries.forEach { status ->
              val count = uiState.members.count { it.status == status }
              FilterChip(
                selected = selectedStatus == status,
                onClick = {
                  selectedStatus = if (selectedStatus == status) null else status
                },
                label = { Text("${status.label} ($count)") },
                modifier = Modifier.testTag("status_filter_${status.name.lowercase()}"),
              )
            }
          }

          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
          ) {
            DropdownSelectorField(
              label = "Pays",
              selectedLabel = selectedCountry,
              options = countryOptions,
              optionLabel = { it },
              onOptionSelected = { selectedCountry = it },
              modifier = Modifier.weight(1f),
              testTag = "members_country_filter",
            )
            DropdownSelectorField(
              label = "Tri",
              selectedLabel = sortOrder.label,
              options = MemberSortOrder.entries,
              optionLabel = { it.label },
              onOptionSelected = { sortOrder = it },
              modifier = Modifier.weight(1f),
              testTag = "members_sort_filter",
            )
          }

          if (systemOptions.size > 1) {
            DropdownSelectorField(
              label = "Système commercial",
              selectedLabel = selectedBusinessSystem,
              options = systemOptions,
              optionLabel = { it },
              onOptionSelected = { selectedBusinessSystem = it },
              modifier = Modifier.fillMaxWidth(),
              testTag = "members_system_filter",
            )
          }

          if (hasActiveFilters) {
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Text(
                text = "${filteredMembers.size} résultat(s)",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
              TextButton(
                onClick = {
                  query = ""
                  selectedStatus = null
                  selectedCountry = "Tous"
                  selectedBusinessSystem = "Tous"
                }
              ) {
                Text("Réinitialiser les filtres")
              }
            }
          }

          if (uiState.duplicateGroups.isNotEmpty()) {
            Surface(
              shape = RoundedCornerShape(14.dp),
              color = StatusWarning.copy(alpha = 0.14f),
              border = BorderStroke(1.dp, StatusWarning.copy(alpha = 0.45f)),
              modifier =
                Modifier.fillMaxWidth()
                  .clip(RoundedCornerShape(14.dp))
                  .clickable { showDuplicatesDialog = true }
                  .testTag("duplicates_banner"),
            ) {
              Row(
                modifier = Modifier.fillMaxWidth().padding(12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
              ) {
                Icon(Icons.Filled.Warning, contentDescription = null, tint = StatusWarning)
                Column(modifier = Modifier.weight(1f)) {
                  Text(
                    text = "${uiState.duplicateGroups.size} groupe(s) de doublons détecté(s)",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                  )
                  Text(
                    text = "Appuyez pour vérifier et fusionner les fiches en double.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                  )
                }
              }
            }
          }
        } else {
          DropdownSelectorField(
            label = "Filtrer par pays",
            selectedLabel = selectedCountry,
            options = countryOptions,
            optionLabel = { it },
            onOptionSelected = { selectedCountry = it },
            modifier = Modifier.fillMaxWidth(),
            testTag = "clients_country_filter",
          )
        }
      }

      if (selectedSection == 1) {
        if (filteredClients.isEmpty()) {
          LazyColumn(modifier = Modifier.fillMaxSize(), contentPadding = PaddingValues(16.dp)) {
            item {
              EmptyStateCard(
                icon = Icons.Filled.HowToReg,
                title =
                  if (uiState.clients.isEmpty()) "Aucune fiche client"
                  else "Aucun client trouvé",
                description =
                  if (uiState.clients.isEmpty())
                    "Les fiches clients sont créées automatiquement dès qu'un prospect passe au statut Client ou Partenaire, ou lors d'une vente confirmée."
                  else "Essayez d'élargir votre recherche ou votre filtre pays.",
                actionLabel = "Voir les prospects",
                onAction = { selectedSection = 0 },
                actionTestTag = "clients_empty_back_btn",
              )
            }
          }
        } else {
          LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
          ) {
            items(filteredClients, key = { it.id }) { client ->
              ClientCard(
                client = client,
                currencySymbol = uiState.settings.currencySymbol,
                onWhatsApp = {
                  val msg =
                    "Bonjour ${client.name}, merci pour votre confiance ! Comment puis-je vous aider aujourd'hui ?"
                  openWhatsApp(context, client.whatsappPhone, msg)
                  client.memberId?.let { mId ->
                    onAddInteraction(
                      mId,
                      InteractionChannel.WHATSAPP,
                      "Message WhatsApp client envoyé.",
                      true,
                    )
                  }
                },
                onDelete = { clientToDelete = client },
              )
            }
          }
        }
      } else if (filteredMembers.isEmpty()) {
        LazyColumn(
          modifier = Modifier.fillMaxSize(),
          contentPadding = PaddingValues(16.dp),
        ) {
          item {
            EmptyStateCard(
              icon = Icons.Filled.GroupAdd,
              title =
                if (uiState.members.isEmpty()) "Aucun contact ou prospect"
                else "Aucun résultat pour ces filtres",
              description =
                if (uiState.members.isEmpty())
                  "Ajoutez un contact manuellement ou importez un fichier CSV."
                else "Essayez de modifier votre recherche rapide ou vos filtres pays/statut.",
              actionLabel = "Ajouter un contact",
              onAction = {
                editingMember = null
                showFormDialog = true
              },
              actionTestTag = "members_empty_add_btn",
            )
          }
        }
      } else {
        LazyColumn(
          modifier = Modifier.fillMaxSize(),
          contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 92.dp),
          verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
          items(filteredMembers, key = { it.id }) { member ->
            val interactionsCount = interactionsByMember[member.id]?.size ?: 0
            MemberCard(
              member = member,
              sponsorName = member.sponsorId?.let { memberById[it]?.name },
              interactionsCount = interactionsCount,
              isDuplicate = member.id in duplicateMemberIds,
              onOpenHistory = { historyMemberId = member.id },
              onOpenDuplicates = { showDuplicatesDialog = true },
              onWhatsApp = {
                val msg =
                  "Bonjour ${member.name}, j'espère que vous allez bien ! Je vous contacte au sujet de votre intérêt (${member.interestType.label})."
                openWhatsApp(context, member.whatsappPhone, msg)
                onAddInteraction(
                  member.id,
                  InteractionChannel.WHATSAPP,
                  "Message WhatsApp initié (${member.status.label}).",
                  true,
                )
              },
              onConvertToClient = { onConvertMemberToClient(member) },
              onEdit = {
                editingMember = member
                showFormDialog = true
              },
              onDelete = { memberToDelete = member },
            )
          }
        }
      }
    }
  }

  if (showFormDialog) {
    MemberFormDialog(
      initial = editingMember,
      countries = uiState.countries,
      packs = uiState.packs,
      allMembers = uiState.members,
      businessSystems = uiState.settings.businessSystems,
      defaultBusinessSystem = uiState.settings.activeBusinessSystem,
      onDismiss = { showFormDialog = false },
      onSave = { saved ->
        onSaveMember(saved)
        showFormDialog = false
      },
    )
  }

  historyMemberId?.let { mId ->
    val targetMember = memberById[mId]
    if (targetMember != null) {
      MemberInteractionsDialog(
        member = targetMember,
        interactions = interactionsByMember[mId].orEmpty(),
        onAddInteraction = { channel, summary ->
          onAddInteraction(mId, channel, summary, false)
        },
        onDeleteInteraction = onDeleteInteraction,
        onDismiss = { historyMemberId = null },
      )
    } else {
      historyMemberId = null
    }
  }

  if (showDuplicatesDialog) {
    DuplicateMembersDialog(
      groups = uiState.duplicateGroups,
      onMerge = onMergeDuplicateMembers,
      onDeleteMember = onDeleteMember,
      onDismiss = { showDuplicatesDialog = false },
    )
  }

  pendingCsvImport?.let { rawCsv ->
    CsvImportPreviewDialog(
      rawCsv = rawCsv,
      existingMembers = uiState.members,
      defaultCountry =
        uiState.settings.userCountry.ifBlank { uiState.countries.firstOrNull() ?: "Côte d'Ivoire" },
      defaultPack = uiState.packs.firstOrNull()?.name ?: "Étudiant",
      onConfirmImport = { skipDuplicates ->
        onImportMembersCsv(rawCsv, skipDuplicates)
        pendingCsvImport = null
      },
      onDismiss = { pendingCsvImport = null },
    )
  }

  memberToDelete?.let { target ->
    ConfirmDeleteDialog(
      title = "Supprimer cette fiche ?",
      message = "Voulez-vous vraiment supprimer « ${target.name} » ?",
      onConfirm = {
        onDeleteMember(target.id)
        memberToDelete = null
      },
      onDismiss = { memberToDelete = null },
    )
  }

  clientToDelete?.let { target ->
    ConfirmDeleteDialog(
      title = "Supprimer cette fiche client ?",
      message = "Voulez-vous supprimer le client « ${target.name} » ?",
      onConfirm = {
        onDeleteClient(target.id)
        clientToDelete = null
      },
      onDismiss = { clientToDelete = null },
    )
  }
}

@Composable
private fun MemberCard(
  member: Member,
  sponsorName: String?,
  interactionsCount: Int,
  isDuplicate: Boolean,
  onOpenHistory: () -> Unit,
  onOpenDuplicates: () -> Unit,
  onWhatsApp: () -> Unit,
  onConvertToClient: () -> Unit,
  onEdit: () -> Unit,
  onDelete: () -> Unit,
) {
  val (pillBg, pillFg) =
    when (member.status) {
      MemberStatus.NOUVEAU ->
        MaterialTheme.colorScheme.secondaryContainer to MaterialTheme.colorScheme.onSecondaryContainer
      MemberStatus.CONTACTE -> StatusInfo.copy(alpha = 0.16f) to StatusInfo
      MemberStatus.INTERESSE -> StatusWarning.copy(alpha = 0.18f) to StatusWarning
      MemberStatus.EN_DISCUSSION ->
        MaterialTheme.colorScheme.tertiaryContainer to MaterialTheme.colorScheme.onTertiaryContainer
      MemberStatus.CLIENT -> StatusSuccess.copy(alpha = 0.16f) to StatusSuccess
      MemberStatus.PARTENAIRE ->
        MaterialTheme.colorScheme.primaryContainer to MaterialTheme.colorScheme.onPrimaryContainer
      MemberStatus.NON_INTERESSE -> StatusDanger.copy(alpha = 0.14f) to StatusDanger
      MemberStatus.A_RELANCER -> StatusWarning.copy(alpha = 0.22f) to StatusWarning
    }

  Card(
    modifier = Modifier.fillMaxWidth(),
    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    border =
      BorderStroke(
        width = 1.dp,
        color =
          if (isDuplicate) StatusWarning.copy(alpha = 0.7f)
          else MaterialTheme.colorScheme.outline.copy(alpha = 0.5f),
      ),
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
            text = member.name,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
          )
          Text(
            text = "${member.whatsappPhone} • ${member.country}",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
        StatusPill(text = member.status.label, containerColor = pillBg, contentColor = pillFg)
      }

      Row(
        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        if (isDuplicate) {
          Surface(
            shape = RoundedCornerShape(999.dp),
            color = StatusWarning.copy(alpha = 0.16f),
            modifier = Modifier.clip(RoundedCornerShape(999.dp)).clickable { onOpenDuplicates() },
          ) {
            Text(
              text = "Doublon potentiel",
              style = MaterialTheme.typography.labelMedium,
              color = StatusWarning,
              modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
            )
          }
        }
        if (member.businessSystem.isNotBlank()) {
          StatusPill(
            text = member.businessSystem,
            containerColor = MaterialTheme.colorScheme.tertiaryContainer,
            contentColor = MaterialTheme.colorScheme.onTertiaryContainer,
          )
        }
        StatusPill(
          text = member.interestType.label,
          containerColor = MaterialTheme.colorScheme.secondaryContainer,
          contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
        )
        StatusPill(
          text = "Offre : ${member.packLevel}",
          containerColor = MaterialTheme.colorScheme.primaryContainer,
          contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
        )
        Text(
          text = Formatters.formatDate(member.registrationDate),
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }

      if (!sponsorName.isNullOrBlank()) {
        Text(
          text = "Parrain : $sponsorName",
          style = MaterialTheme.typography.labelMedium,
          color = MaterialTheme.colorScheme.primary,
        )
      }

      if (member.notes.isNotBlank()) {
        Text(
          text = member.notes,
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
          maxLines = 2,
        )
      }

      if (member.status != MemberStatus.CLIENT &&
        member.status != MemberStatus.PARTENAIRE &&
        member.status != MemberStatus.NON_INTERESSE
      ) {
        OutlinedButton(
          onClick = onConvertToClient,
          modifier = Modifier.fillMaxWidth().minimumInteractiveComponentSize(),
        ) {
          Icon(Icons.Filled.HowToReg, contentDescription = null, modifier = Modifier.size(18.dp))
          Spacer(modifier = Modifier.width(6.dp))
          Text("Convertir en client")
        }
      }

      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Button(
          onClick = onWhatsApp,
          colors = ButtonDefaults.buttonColors(containerColor = WhatsAppGreen, contentColor = Color.White),
          modifier = Modifier.weight(1f).minimumInteractiveComponentSize(),
        ) {
          Icon(
            imageVector = Icons.AutoMirrored.Filled.Chat,
            contentDescription = null,
            modifier = Modifier.size(18.dp),
          )
          Spacer(modifier = Modifier.width(4.dp))
          Text("WhatsApp", maxLines = 1)
        }
        OutlinedButton(
          onClick = onOpenHistory,
          modifier = Modifier.minimumInteractiveComponentSize().testTag("member_history_btn_${member.id}"),
        ) {
          Icon(Icons.Filled.History, contentDescription = null, modifier = Modifier.size(18.dp))
          Spacer(modifier = Modifier.width(4.dp))
          Text("Échanges ($interactionsCount)", maxLines = 1)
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
private fun ClientCard(
  client: Client,
  currencySymbol: String,
  onWhatsApp: () -> Unit,
  onDelete: () -> Unit,
) {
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
            text = client.name,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
          )
          Text(
            text = "${client.whatsappPhone.ifBlank { "Téléphone non renseigné" }} • ${client.country}",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
        StatusPill(
          text = client.interestType.label,
          containerColor = StatusSuccess.copy(alpha = 0.16f),
          contentColor = StatusSuccess,
        )
      }

      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
      ) {
        Text(
          text = "Commandes : ${client.totalOrders}",
          style = MaterialTheme.typography.labelLarge,
        )
        Text(
          text = "Total achats : ${Formatters.formatCurrency(client.totalSpent, currencySymbol)}",
          style = MaterialTheme.typography.labelLarge,
          color = MaterialTheme.colorScheme.primary,
        )
      }

      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Button(
          onClick = onWhatsApp,
          enabled = client.whatsappPhone.isNotBlank(),
          colors = ButtonDefaults.buttonColors(containerColor = WhatsAppGreen, contentColor = Color.White),
          modifier = Modifier.weight(1f).minimumInteractiveComponentSize(),
        ) {
          Icon(Icons.AutoMirrored.Filled.Chat, contentDescription = null, modifier = Modifier.size(18.dp))
          Spacer(modifier = Modifier.width(6.dp))
          Text("Écrire sur WhatsApp", maxLines = 1)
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
