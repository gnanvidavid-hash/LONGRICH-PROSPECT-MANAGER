package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.model.MembershipPack
import com.example.model.MessageTemplate
import com.example.model.ReminderReason
import com.example.ui.components.DropdownSelectorField
import java.util.UUID

@Composable
fun AddSimpleTextDialog(
  title: String,
  label: String,
  onDismiss: () -> Unit,
  onAdd: (String) -> Unit,
) {
  var text by remember { mutableStateOf("") }
  AlertDialog(
    onDismissRequest = onDismiss,
    title = { Text(title) },
    text = {
      OutlinedTextField(
        value = text,
        onValueChange = { text = it },
        label = { Text(label) },
        singleLine = true,
        modifier = Modifier.fillMaxWidth(),
      )
    },
    confirmButton = {
      Button(
        onClick = {
          if (text.isNotBlank()) onAdd(text.trim())
        }
      ) {
        Text("Ajouter")
      }
    },
    dismissButton = { TextButton(onClick = onDismiss) { Text("Annuler") } },
  )
}

@Composable
fun PackFormDialog(
  initial: MembershipPack?,
  currencySymbol: String,
  onDismiss: () -> Unit,
  onSave: (MembershipPack) -> Unit,
) {
  var name by remember { mutableStateOf(initial?.name ?: "") }
  var amountText by remember { mutableStateOf(initial?.amount?.toString() ?: "") }
  var error by remember { mutableStateOf<String?>(null) }

  AlertDialog(
    onDismissRequest = onDismiss,
    title = { Text(if (initial == null) "Nouveau pack" else "Modifier le pack") },
    text = {
      Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        OutlinedTextField(
          value = name,
          onValueChange = {
            name = it
            error = null
          },
          label = { Text("Nom du pack *") },
          singleLine = true,
          modifier = Modifier.fillMaxWidth(),
        )
        OutlinedTextField(
          value = amountText,
          onValueChange = {
            amountText = it.filter { ch -> ch.isDigit() }
            error = null
          },
          label = { Text("Montant ($currencySymbol) *") },
          keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
          singleLine = true,
          modifier = Modifier.fillMaxWidth(),
        )
        if (error != null) {
          Text(error!!, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
        }
      }
    },
    confirmButton = {
      Button(
        onClick = {
          val amt = amountText.toLongOrNull() ?: -1L
          if (name.isBlank() || amt < 0L) {
            error = "Nom et montant valide obligatoires."
            return@Button
          }
          onSave(
            MembershipPack(
              id = initial?.id ?: UUID.randomUUID().toString(),
              name = name.trim(),
              amount = amt,
            )
          )
        }
      ) {
        Text("Enregistrer")
      }
    },
    dismissButton = { TextButton(onClick = onDismiss) { Text("Annuler") } },
  )
}

@Composable
fun TemplateFormDialog(
  initial: MessageTemplate?,
  onDismiss: () -> Unit,
  onSave: (MessageTemplate) -> Unit,
) {
  var title by remember { mutableStateOf(initial?.title ?: "") }
  var reason by remember { mutableStateOf(initial?.reason ?: ReminderReason.SUIVI) }
  var body by remember { mutableStateOf(initial?.body ?: "") }
  var error by remember { mutableStateOf<String?>(null) }

  AlertDialog(
    onDismissRequest = onDismiss,
    title = { Text(if (initial == null) "Nouveau modèle WhatsApp" else "Modifier le modèle") },
    text = {
      Column(
        modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        OutlinedTextField(
          value = title,
          onValueChange = {
            title = it
            error = null
          },
          label = { Text("Titre du modèle *") },
          singleLine = true,
          modifier = Modifier.fillMaxWidth(),
        )
        DropdownSelectorField(
          label = "Motif associé",
          selectedLabel = reason.label,
          options = ReminderReason.entries,
          optionLabel = { it.label },
          onOptionSelected = { reason = it },
        )
        OutlinedTextField(
          value = body,
          onValueChange = {
            body = it
            error = null
          },
          label = { Text("Message *") },
          minLines = 3,
          maxLines = 6,
          modifier = Modifier.fillMaxWidth(),
        )
        Text(
          text = "Variables disponibles : {nom}, {produit}, {montant}",
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        if (error != null) {
          Text(error!!, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
        }
      }
    },
    confirmButton = {
      Button(
        onClick = {
          if (title.isBlank() || body.isBlank()) {
            error = "Titre et message obligatoires."
            return@Button
          }
          onSave(
            MessageTemplate(
              id = initial?.id ?: UUID.randomUUID().toString(),
              title = title.trim(),
              reason = reason,
              body = body.trim(),
            )
          )
        }
      ) {
        Text("Enregistrer")
      }
    },
    dismissButton = { TextButton(onClick = onDismiss) { Text("Annuler") } },
  )
}

@Composable
fun DoubleResetConfirmationDialog(
  onDismiss: () -> Unit,
  onFinalConfirm: () -> Unit,
) {
  var step by remember { mutableStateOf(1) }
  var typedConfirmation by remember { mutableStateOf("") }

  AlertDialog(
    onDismissRequest = onDismiss,
    title = {
      Text(
        if (step == 1) "Remise à zéro (1/2)" else "Confirmation définitive (2/2)",
        color = MaterialTheme.colorScheme.error,
      )
    },
    text = {
      if (step == 1) {
        Text(
          "Cette action effacera tous vos prospects, clients, systèmes commerciaux, ventes, produits, retraits, relances et paramètres personnalisés. Pensez à exporter une sauvegarde JSON avant de continuer."
        )
      } else {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
          Text("Tapez EFFACER ci-dessous pour confirmer la suppression totale :")
          OutlinedTextField(
            value = typedConfirmation,
            onValueChange = { typedConfirmation = it },
            singleLine = true,
            label = { Text("EFFACER") },
            modifier = Modifier.fillMaxWidth().testTag("reset_confirm_input"),
          )
        }
      }
    },
    confirmButton = {
      if (step == 1) {
        Button(
          onClick = { step = 2 },
          colors =
            ButtonDefaults.buttonColors(
              containerColor = MaterialTheme.colorScheme.error,
              contentColor = MaterialTheme.colorScheme.onError,
            ),
          modifier = Modifier.testTag("reset_step1_next_btn"),
        ) {
          Text("Continuer")
        }
      } else {
        Button(
          onClick = onFinalConfirm,
          enabled = typedConfirmation.trim().equals("EFFACER", ignoreCase = true),
          colors =
            ButtonDefaults.buttonColors(
              containerColor = MaterialTheme.colorScheme.error,
              contentColor = MaterialTheme.colorScheme.onError,
            ),
          modifier = Modifier.testTag("reset_step2_confirm_btn"),
        ) {
          Text("Tout effacer")
        }
      }
    },
    dismissButton = { TextButton(onClick = onDismiss) { Text("Annuler") } },
  )
}
