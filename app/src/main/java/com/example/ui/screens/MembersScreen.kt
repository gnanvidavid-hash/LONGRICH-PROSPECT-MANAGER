package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.GroupAdd
import androidx.compose.material.icons.filled.HowToReg
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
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
import com.example.model.Client
import com.example.model.InterestType
import com.example.model.Member
import com.example.model.MemberSortOrder
import com.example.model.MemberStatus
import com.example.model.MembershipPack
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
fun MembersScreen(
  uiState: MainUiState,
  onSaveMember: (Member) -> Unit,
  onDeleteMember: (Long) -> Unit,
  onConvertMemberToClient: (Member) -> Unit,
  onDeleteClient: (Long) -> Unit,
) {
  val context = LocalContext.current
  var selectedSection by rememberSaveable { mutableIntStateOf(0) }
  var query by rememberSaveable { mutableStateOf("") }
  var selectedStatus by rememberSaveable { mutableStateOf<MemberStatus?>(null) }
  var selectedCountry by rememberSaveable { mutableStateOf("Tous") }
  var sortOrder by rememberSaveable { mutableStateOf(MemberSortOrder.DATE_DESC) }

  var editingMember by remember { mutableStateOf<Member?>(null) }
  var showFormDialog by remember { mutableStateOf(false) }
  var memberToDelete by remember { mutableStateOf<Member?>(null) }
  var clientToDelete by remember { mutableStateOf<Client?>(null) }

  val countryOptions = remember(uiState.countries) { listOf("Tous") + uiState.countries }
  val memberById = remember(uiState.members) { uiState.members.associateBy { it.id } }

  val filteredMembers =
    remember(uiState.members, query, selectedStatus, selectedCountry, sortOrder) {
      uiState.members
        .filter { member ->
          val matchesQuery =
            query.isBlank() ||
              member.name.contains(query, ignoreCase = true) ||
              member.whatsappPhone.contains(query, ignoreCase = true) ||
              member.notes.contains(query, ignoreCase = true)
          val matchesStatus = selectedStatus == null || member.status == selectedStatus
          val matchesCountry = selectedCountry == "Tous" || member.country == selectedCountry
          matchesQuery && matchesStatus && matchesCountry
        }
        .let { list ->
          when (sortOrder) {
            MemberSortOrder.DATE_DESC -> list.sortedByDescending { it.registrationDate }
            MemberSortOrder.DATE_ASC -> list.sortedBy { it.registrationDate }
            MemberSortOrder.NAME_ASC -> list.sortedBy { it.name.lowercase() }
          }
        }
    }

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
          Icon(imageVector = Icons.Filled.Add, contentDescription = "Ajouter un filleul ou prospect")
        }
      }
    }
  ) { innerPadding ->
    Column(modifier = Modifier.fillMaxSize().padding(innerPadding)) {
      Column(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        Text(
          text = "Réseau & Clients",
          style = MaterialTheme.typography.headlineMedium,
        )
      }

      SecondaryTabRow(selectedTabIndex = selectedSection) {
        Tab(
          selected = selectedSection == 0,
          onClick = { selectedSection = 0 },
          text = { Text("Prospects & Filleuls (${uiState.members.size})", maxLines = 1) },
        )
        Tab(
          selected = selectedSection == 1,
          onClick = { selectedSection = 1 },
          text = { Text("Clients (${uiState.clients.size})", maxLines = 1) },
        )
      }

      if (selectedSection == 1) {
        if (uiState.clients.isEmpty()) {
          LazyColumn(modifier = Modifier.fillMaxSize(), contentPadding = PaddingValues(16.dp)) {
            item {
              EmptyStateCard(
                icon = Icons.Filled.HowToReg,
                title = "Aucune fiche client",
                description =
                  "Les fiches clients sont créées automatiquement dès qu'un prospect devient client/partenaire ou lors d'une vente confirmée.",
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
            items(uiState.clients, key = { it.id }) { client ->
              ClientCard(
                client = client,
                currencySymbol = uiState.settings.currencySymbol,
                onWhatsApp = {
                  val msg =
                    "Bonjour ${client.name}, merci pour votre confiance ! Comment puis-je vous aider aujourd'hui ?"
                  openWhatsApp(context, client.whatsappPhone, msg)
                },
                onDelete = { clientToDelete = client },
              )
            }
          }
        }
      } else {
        Column(
          modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp),
          verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          OutlinedTextField(
            value = query,
            onValueChange = { query = it },
            placeholder = { Text("Rechercher nom, téléphone, note...") },
            leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
            trailingIcon = {
              if (query.isNotEmpty()) {
                IconButton(onClick = { query = "" }) {
                  Icon(Icons.Filled.Close, contentDescription = "Effacer")
                }
              }
            },
            singleLine = true,
            modifier = Modifier.fillMaxWidth().testTag("members_search_input"),
          )

          Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            FilterChip(
              selected = selectedStatus == null,
              onClick = { selectedStatus = null },
              label = { Text("Tous") },
            )
            MemberStatus.entries.forEach { status ->
              FilterChip(
                selected = selectedStatus == status,
                onClick = {
                  selectedStatus = if (selectedStatus == status) null else status
                },
                label = { Text(status.label) },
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
        }

        if (filteredMembers.isEmpty()) {
          LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
          ) {
            item {
              EmptyStateCard(
                icon = Icons.Filled.GroupAdd,
                title =
                  if (uiState.members.isEmpty()) "Aucun filleul ou prospect"
                  else "Aucun résultat pour ces filtres",
                description =
                  if (uiState.members.isEmpty())
                    "Ajoutez vos contacts WhatsApp et partenaires Longrich pour suivre votre réseau."
                  else "Essayez de modifier votre recherche ou vos filtres.",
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
              MemberCard(
                member = member,
                sponsorName = member.sponsorId?.let { memberById[it]?.name },
                onWhatsApp = {
                  val msg =
                    "Bonjour ${member.name}, j'espère que vous allez bien ! Je vous contacte au sujet de votre intérêt (${member.interestType.label})."
                  openWhatsApp(context, member.whatsappPhone, msg)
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
  }

  if (showFormDialog) {
    MemberFormDialog(
      initial = editingMember,
      countries = uiState.countries,
      packs = uiState.packs,
      allMembers = uiState.members,
      onDismiss = { showFormDialog = false },
      onSave = { saved ->
        onSaveMember(saved)
        showFormDialog = false
      },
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
  onWhatsApp: () -> Unit,
  onConvertToClient: () -> Unit,
  onEdit: () -> Unit,
  onDelete: () -> Unit,
) {
  val (pillBg, pillFg) =
    when (member.status) {
      MemberStatus.ACTIF -> StatusSuccess.copy(alpha = 0.16f) to StatusSuccess
      MemberStatus.INSCRIT -> StatusInfo.copy(alpha = 0.16f) to StatusInfo
      MemberStatus.CONTACTE -> StatusWarning.copy(alpha = 0.16f) to StatusWarning
      MemberStatus.PROSPECT -> MaterialTheme.colorScheme.secondaryContainer to MaterialTheme.colorScheme.onSecondaryContainer
      MemberStatus.INACTIF -> StatusDanger.copy(alpha = 0.14f) to StatusDanger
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
        StatusPill(
          text = member.interestType.label,
          containerColor = MaterialTheme.colorScheme.secondaryContainer,
          contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
        )
        StatusPill(
          text = "Pack : ${member.packLevel}",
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

      if (member.status == MemberStatus.PROSPECT || member.status == MemberStatus.CONTACTE) {
        OutlinedButton(
          onClick = onConvertToClient,
          modifier = Modifier.fillMaxWidth().minimumInteractiveComponentSize(),
        ) {
          Icon(Icons.Filled.HowToReg, contentDescription = null, modifier = Modifier.size(18.dp))
          Spacer(modifier = Modifier.width(6.dp))
          Text("Convertir en client / partenaire")
        }
      }

      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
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
          Spacer(modifier = Modifier.width(6.dp))
          Text("WhatsApp", maxLines = 1)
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

@Composable
private fun MemberFormDialog(
  initial: Member?,
  countries: List<String>,
  packs: List<MembershipPack>,
  allMembers: List<Member>,
  onDismiss: () -> Unit,
  onSave: (Member) -> Unit,
) {
  var name by remember { mutableStateOf(initial?.name ?: "") }
  var phone by remember { mutableStateOf(initial?.whatsappPhone ?: "") }
  var country by remember { mutableStateOf(initial?.country ?: countries.firstOrNull() ?: "Côte d'Ivoire") }
  var status by remember { mutableStateOf(initial?.status ?: MemberStatus.PROSPECT) }
  var interestType by remember { mutableStateOf(initial?.interestType ?: InterestType.PRODUITS) }
  var packLevel by remember { mutableStateOf(initial?.packLevel ?: packs.firstOrNull()?.name ?: "Étudiant") }
  var registrationDate by remember {
    mutableStateOf(initial?.registrationDate ?: System.currentTimeMillis())
  }
  var sponsorId by remember { mutableStateOf(initial?.sponsorId) }
  var notes by remember { mutableStateOf(initial?.notes ?: "") }
  var errorMsg by remember { mutableStateOf<String?>(null) }

  val sponsorCandidates =
    remember(allMembers, initial) {
      listOf<Member?>(null) + allMembers.filter { it.id != initial?.id }
    }

  AlertDialog(
    onDismissRequest = onDismiss,
    title = {
      Text(if (initial == null) "Nouveau filleul / prospect" else "Modifier la fiche")
    },
    text = {
      Column(
        modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        OutlinedTextField(
          value = name,
          onValueChange = {
            name = it
            errorMsg = null
          },
          label = { Text("Nom complet *") },
          singleLine = true,
          modifier = Modifier.fillMaxWidth().testTag("member_name_input"),
        )
        OutlinedTextField(
          value = phone,
          onValueChange = {
            phone = it
            errorMsg = null
          },
          label = { Text("Téléphone WhatsApp (ex: 22507...) *") },
          keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
          singleLine = true,
          modifier = Modifier.fillMaxWidth().testTag("member_phone_input"),
        )
        DropdownSelectorField(
          label = "Intérêt principal",
          selectedLabel = interestType.label,
          options = InterestType.entries,
          optionLabel = { it.label },
          onOptionSelected = { interestType = it },
          testTag = "member_interest_select",
        )
        DropdownSelectorField(
          label = "Pays",
          selectedLabel = country,
          options = countries.ifEmpty { listOf("Côte d'Ivoire") },
          optionLabel = { it },
          onOptionSelected = { country = it },
          testTag = "member_country_select",
        )
        DropdownSelectorField(
          label = "Statut",
          selectedLabel = status.label,
          options = MemberStatus.entries,
          optionLabel = { it.label },
          onOptionSelected = { status = it },
          testTag = "member_status_select",
        )
        DropdownSelectorField(
          label = "Niveau / Pack Longrich",
          selectedLabel = packLevel,
          options = packs.map { it.name }.ifEmpty { listOf("Étudiant") },
          optionLabel = { it },
          onOptionSelected = { packLevel = it },
          testTag = "member_pack_select",
        )
        DatePickerField(
          label = "Date d'inscription / contact",
          dateMillis = registrationDate,
          onDateSelected = { registrationDate = it },
        )
        DropdownSelectorField(
          label = "Parrain direct (optionnel)",
          selectedLabel =
            sponsorId?.let { id -> allMembers.find { it.id == id }?.name } ?: "Aucun",
          options = sponsorCandidates,
          optionLabel = { it?.name ?: "Aucun" },
          onOptionSelected = { sponsorId = it?.id },
          testTag = "member_sponsor_select",
        )
        OutlinedTextField(
          value = notes,
          onValueChange = { notes = it },
          label = { Text("Notes") },
          minLines = 2,
          maxLines = 4,
          modifier = Modifier.fillMaxWidth().testTag("member_notes_input"),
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
          if (name.isBlank()) {
            errorMsg = "Le nom est obligatoire."
            return@Button
          }
          if (Formatters.cleanPhoneDigits(phone).length < 6) {
            errorMsg = "Saisissez un numéro WhatsApp valide."
            return@Button
          }
          onSave(
            Member(
              id = initial?.id ?: 0L,
              name = name.trim(),
              whatsappPhone = phone.trim(),
              country = country,
              status = status,
              packLevel = packLevel,
              registrationDate = registrationDate,
              sponsorId = sponsorId,
              notes = notes.trim(),
              interestType = interestType,
              lastActivityAt = System.currentTimeMillis(),
            )
          )
        },
        modifier = Modifier.testTag("member_save_button"),
      ) {
        Text("Enregistrer")
      }
    },
    dismissButton = {
      TextButton(onClick = onDismiss) { Text("Annuler") }
    },
  )
}
