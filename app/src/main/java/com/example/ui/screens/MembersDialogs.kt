package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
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
import androidx.compose.material.icons.automirrored.filled.MergeType
import androidx.compose.material.icons.filled.AddComment
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.model.InteractionChannel
import com.example.model.InterestType
import com.example.model.Member
import com.example.model.MemberInteraction
import com.example.model.MemberStatus
import com.example.model.MembershipPack
import com.example.ui.components.DatePickerField
import com.example.ui.components.DropdownSelectorField
import com.example.ui.components.StatusPill
import com.example.ui.theme.StatusWarning
import com.example.util.BusinessCalculations
import com.example.util.DuplicateGroup
import com.example.util.Formatters

@Composable
fun MemberFormDialog(
  initial: Member?,
  countries: List<String>,
  packs: List<MembershipPack>,
  allMembers: List<Member>,
  businessSystems: List<String> = emptyList(),
  defaultBusinessSystem: String = "",
  onDismiss: () -> Unit,
  onSave: (Member) -> Unit,
) {
  var name by remember { mutableStateOf(initial?.name ?: "") }
  var phone by remember { mutableStateOf(initial?.whatsappPhone ?: "") }
  var country by remember { mutableStateOf(initial?.country ?: countries.firstOrNull() ?: "Côte d'Ivoire") }
  var businessSystem by remember {
    mutableStateOf(
      initial?.businessSystem?.takeIf { it.isNotBlank() } ?: defaultBusinessSystem
    )
  }
  var status by remember { mutableStateOf(initial?.status ?: MemberStatus.NOUVEAU) }
  var interestType by remember { mutableStateOf(initial?.interestType ?: InterestType.PRODUITS) }
  var packLevel by remember { mutableStateOf(initial?.packLevel ?: packs.firstOrNull()?.name ?: "Étudiant") }
  var registrationDate by remember {
    mutableStateOf(initial?.registrationDate ?: System.currentTimeMillis())
  }
  var sponsorId by remember { mutableStateOf(initial?.sponsorId) }
  var notes by remember { mutableStateOf(initial?.notes ?: "") }
  var errorMsg by remember { mutableStateOf<String?>(null) }

  val countryChoices =
    remember(countries, country) {
      if (countries.any { it == country }) countries else (countries + country).distinct()
    }

  val sponsorCandidates =
    remember(allMembers, initial) {
      listOf<Member?>(null) + allMembers.filter { it.id != initial?.id }
    }

  val liveDuplicates =
    remember(name, phone, allMembers, initial) {
      if (name.isBlank() && phone.filter { it.isDigit() }.length < 6) {
        emptyList()
      } else {
        BusinessCalculations.findMatchingDuplicates(
          candidate =
            Member(
              id = initial?.id ?: 0L,
              name = name,
              whatsappPhone = phone,
              country = country,
              status = status,
              packLevel = packLevel,
              registrationDate = registrationDate,
              businessSystem = businessSystem.trim().take(80),
            ),
          allMembers = allMembers,
        )
      }
    }

  AlertDialog(
    onDismissRequest = onDismiss,
    title = {
      Text(if (initial == null) "Nouveau contact / prospect" else "Modifier la fiche")
    },
    text = {
      Column(
        modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        if (liveDuplicates.isNotEmpty()) {
          Surface(
            shape = RoundedCornerShape(12.dp),
            color = StatusWarning.copy(alpha = 0.16f),
            border = BorderStroke(1.dp, StatusWarning.copy(alpha = 0.5f)),
            modifier = Modifier.fillMaxWidth().testTag("member_form_duplicate_warning"),
          ) {
            Row(
              modifier = Modifier.fillMaxWidth().padding(10.dp),
              horizontalArrangement = Arrangement.spacedBy(8.dp),
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Icon(Icons.Filled.Warning, contentDescription = null, tint = StatusWarning)
              Column(modifier = Modifier.weight(1f)) {
                Text(
                  text = "Doublon potentiel détecté",
                  style = MaterialTheme.typography.labelLarge,
                  fontWeight = FontWeight.Bold,
                )
                Text(
                  text =
                    liveDuplicates.joinToString(", ") {
                      "${it.name} (${it.whatsappPhone} • ${it.status.label})"
                    },
                  style = MaterialTheme.typography.bodySmall,
                )
              }
            }
          }
        }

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
          label = "Statut",
          selectedLabel = status.label,
          options = MemberStatus.entries,
          optionLabel = { it.label },
          onOptionSelected = { status = it },
          testTag = "member_status_select",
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
          options = countryChoices.ifEmpty { listOf("Côte d'Ivoire") },
          optionLabel = { it },
          onOptionSelected = { country = it },
          testTag = "member_country_select",
        )
        OutlinedTextField(
          value = businessSystem,
          onValueChange = { businessSystem = it },
          label = { Text("Entreprise / Système commercial") },
          placeholder = { Text("Ex : Longrich, Tasly, NOE, Immobilier...") },
          singleLine = true,
          modifier = Modifier.fillMaxWidth().testTag("member_business_system_input"),
        )
        val systemChips =
          remember(businessSystems) {
            (businessSystems + listOf("Longrich", "Tasly", "NOE", "Commerce", "Immobilier", "Assurance", "Services", "Formation"))
              .map { it.trim() }
              .filter { it.isNotBlank() }
              .distinctBy { it.lowercase() }
          }
        Row(
          modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
          horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
          systemChips.forEach { sys ->
            FilterChip(
              selected = businessSystem.equals(sys, ignoreCase = true),
              onClick = { businessSystem = sys },
              label = { Text(sys) },
            )
          }
        }
        DropdownSelectorField(
          label = "Offre / Niveau / Pack",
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
              businessSystem = businessSystem.trim().take(80),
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

@Composable
fun MemberInteractionsDialog(
  member: Member,
  interactions: List<MemberInteraction>,
  onAddInteraction: (InteractionChannel, String) -> Unit,
  onDeleteInteraction: (Long) -> Unit,
  onDismiss: () -> Unit,
) {
  var selectedChannel by remember { mutableStateOf(InteractionChannel.WHATSAPP) }
  var summary by remember { mutableStateOf("") }

  AlertDialog(
    onDismissRequest = onDismiss,
    title = {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        Icon(Icons.Filled.History, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
        Column {
          Text("Historique des échanges", style = MaterialTheme.typography.titleLarge)
          Text(
            text = "${member.name} • ${member.status.label}",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
      }
    },
    text = {
      Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        Row(
          modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
          horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
          InteractionChannel.entries.forEach { channel ->
            FilterChip(
              selected = selectedChannel == channel,
              onClick = { selectedChannel = channel },
              label = { Text(channel.label) },
            )
          }
        }
        OutlinedTextField(
          value = summary,
          onValueChange = { summary = it },
          label = { Text("Résumé de l'échange *") },
          placeholder = { Text("Ex: Intéressé par la pâte dentifrice, à rappeler vendredi...") },
          minLines = 2,
          maxLines = 3,
          modifier = Modifier.fillMaxWidth().testTag("interaction_summary_input"),
        )
        Button(
          onClick = {
            if (summary.isNotBlank()) {
              onAddInteraction(selectedChannel, summary.trim())
              summary = ""
            }
          },
          enabled = summary.isNotBlank(),
          modifier = Modifier.fillMaxWidth().minimumInteractiveComponentSize().testTag("interaction_add_btn"),
        ) {
          Icon(Icons.Filled.AddComment, contentDescription = null, modifier = Modifier.size(18.dp))
          Spacer(modifier = Modifier.width(6.dp))
          Text("Enregistrer cet échange")
        }

        if (interactions.isEmpty()) {
          Text(
            text = "Aucun échange enregistré pour ce contact.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(vertical = 8.dp),
          )
        } else {
          LazyColumn(
            modifier = Modifier.fillMaxWidth().heightIn(max = 260.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            items(interactions, key = { it.id }) { item ->
              Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)),
              ) {
                Row(
                  modifier = Modifier.fillMaxWidth().padding(10.dp),
                  horizontalArrangement = Arrangement.SpaceBetween,
                  verticalAlignment = Alignment.Top,
                ) {
                  Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                  ) {
                    Row(
                      horizontalArrangement = Arrangement.spacedBy(8.dp),
                      verticalAlignment = Alignment.CenterVertically,
                    ) {
                      StatusPill(
                        text = item.channel.label,
                        containerColor = MaterialTheme.colorScheme.primaryContainer,
                        contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                      )
                      Text(
                        text = Formatters.formatDateTime(item.timestamp),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                      )
                    }
                    Text(
                      text = item.summary,
                      style = MaterialTheme.typography.bodySmall,
                    )
                  }
                  IconButton(
                    onClick = { onDeleteInteraction(item.id) },
                    modifier = Modifier.size(32.dp),
                  ) {
                    Icon(
                      Icons.Filled.Delete,
                      contentDescription = "Supprimer l'échange",
                      tint = MaterialTheme.colorScheme.error,
                      modifier = Modifier.size(18.dp),
                    )
                  }
                }
              }
            }
          }
        }
      }
    },
    confirmButton = {
      TextButton(onClick = onDismiss) { Text("Fermer") }
    },
  )
}

@Composable
fun DuplicateMembersDialog(
  groups: List<DuplicateGroup>,
  onMerge: (keepId: Long, duplicateId: Long) -> Unit,
  onDeleteMember: (Long) -> Unit,
  onDismiss: () -> Unit,
) {
  AlertDialog(
    onDismissRequest = onDismiss,
    title = {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        Icon(Icons.Filled.Warning, contentDescription = null, tint = StatusWarning)
        Text("Doublons détectés (${groups.size})")
      }
    },
    text = {
      if (groups.isEmpty()) {
        Text(
          text = "Aucun doublon détecté dans votre base.",
          style = MaterialTheme.typography.bodyMedium,
        )
      } else {
        LazyColumn(
          modifier = Modifier.fillMaxWidth().heightIn(max = 380.dp),
          verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          items(groups, key = { it.key }) { group ->
            val primary = group.members.first()
            Card(
              modifier = Modifier.fillMaxWidth(),
              colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
              border = BorderStroke(1.dp, StatusWarning.copy(alpha = 0.5f)),
            ) {
              Column(
                modifier = Modifier.fillMaxWidth().padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
              ) {
                StatusPill(
                  text = group.reason,
                  containerColor = StatusWarning.copy(alpha = 0.16f),
                  contentColor = StatusWarning,
                )
                group.members.forEachIndexed { idx, m ->
                  Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                  ) {
                    Column(modifier = Modifier.weight(1f)) {
                      Text(
                        text = if (idx == 0) "${m.name} (Principale)" else m.name,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = if (idx == 0) FontWeight.Bold else FontWeight.Medium,
                      )
                      Text(
                        text = "${m.whatsappPhone} • ${m.country} • ${m.status.label}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                      )
                    }
                    if (idx > 0) {
                      Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        OutlinedButton(
                          onClick = { onMerge(primary.id, m.id) },
                          modifier = Modifier.minimumInteractiveComponentSize(),
                        ) {
                          Icon(
                            Icons.AutoMirrored.Filled.MergeType,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                          )
                          Spacer(modifier = Modifier.width(4.dp))
                          Text("Fusionner")
                        }
                        IconButton(
                          onClick = { onDeleteMember(m.id) },
                          modifier = Modifier.minimumInteractiveComponentSize(),
                        ) {
                          Icon(
                            Icons.Filled.Delete,
                            contentDescription = "Supprimer doublon",
                            tint = MaterialTheme.colorScheme.error,
                          )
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
    },
    confirmButton = {
      TextButton(onClick = onDismiss) { Text("Fermer") }
    },
  )
}

@Composable
fun CsvImportPreviewDialog(
  rawCsv: String,
  existingMembers: List<Member>,
  defaultCountry: String,
  defaultPack: String,
  onConfirmImport: (skipDuplicates: Boolean) -> Unit,
  onDismiss: () -> Unit,
) {
  var skipDuplicates by remember { mutableStateOf(true) }
  val preview =
    remember(rawCsv, existingMembers, defaultCountry, defaultPack) {
      val parsed =
        BusinessCalculations.parseMembersCsv(
          rawCsv = rawCsv,
          defaultCountry = defaultCountry,
          defaultPack = defaultPack,
        )
      val tempPool = existingMembers.toMutableList()
      var newCount = 0
      var dupCount = 0
      parsed.parsedMembers.forEach { candidate ->
        val isDup = tempPool.any { BusinessCalculations.isPotentialDuplicate(candidate, it) }
        if (isDup) {
          dupCount++
        } else {
          newCount++
          tempPool.add(candidate)
        }
      }
      Triple(newCount, dupCount, parsed.invalidRowsCount)
    }

  AlertDialog(
    onDismissRequest = onDismiss,
    title = { Text("Importer des contacts (CSV)") },
    text = {
      Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(
          text = "Analyse du fichier sélectionné :",
          style = MaterialTheme.typography.titleSmall,
        )
        Text("• Nouveaux contacts valides : ${preview.first}")
        Text("• Doublons détectés : ${preview.second}")
        if (preview.third > 0) {
          Text(
            text = "• Lignes incomplètes ignorées : ${preview.third}",
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
        Row(
          modifier = Modifier.fillMaxWidth(),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Checkbox(
            checked = skipDuplicates,
            onCheckedChange = { skipDuplicates = it },
          )
          Text(
            text = "Ignorer automatiquement les doublons (recommandé)",
            style = MaterialTheme.typography.bodySmall,
          )
        }
      }
    },
    confirmButton = {
      Button(
        onClick = { onConfirmImport(skipDuplicates) },
        enabled = preview.first > 0 || (!skipDuplicates && preview.second > 0),
        modifier = Modifier.testTag("csv_import_confirm_btn"),
      ) {
        Text("Importer")
      }
    },
    dismissButton = {
      TextButton(onClick = onDismiss) { Text("Annuler") }
    },
  )
}
