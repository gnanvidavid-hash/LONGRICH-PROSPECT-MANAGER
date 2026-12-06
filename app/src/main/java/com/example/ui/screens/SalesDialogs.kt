package com.example.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.model.AppSettings
import com.example.model.Member
import com.example.model.Product
import com.example.model.Sale
import com.example.model.SaleStatus
import com.example.ui.components.DatePickerField
import com.example.ui.components.DropdownSelectorField
import com.example.ui.components.copyPhotoToInternalStorage
import com.example.util.BusinessCalculations
import com.example.util.Formatters

@Composable
fun SaleFormDialog(
  initial: Sale?,
  members: List<Member>,
  products: List<Product>,
  settings: AppSettings,
  onDismiss: () -> Unit,
  onSave: (Sale) -> Unit,
) {
  var selectedMemberId by remember { mutableStateOf(initial?.memberId) }
  var clientName by remember { mutableStateOf(initial?.clientName ?: "") }
  var selectedProductId by remember { mutableStateOf(initial?.productId) }
  var productName by remember { mutableStateOf(initial?.productName ?: "") }
  var quantityText by remember { mutableStateOf((initial?.quantity ?: 1).toString()) }
  var partnerPriceText by remember {
    mutableStateOf(initial?.partnerUnitPrice?.toString() ?: "")
  }
  var sellingPriceText by remember {
    mutableStateOf(initial?.sellingUnitPrice?.toString() ?: "")
  }
  var sellingPriceManuallyEdited by remember { mutableStateOf(initial != null) }
  var saleDate by remember { mutableStateOf(initial?.saleDate ?: System.currentTimeMillis()) }
  var errorMsg by remember { mutableStateOf<String?>(null) }

  val memberOptions = remember(members) { listOf<Member?>(null) + members }
  val productOptions = remember(products) { listOf<Product?>(null) + products }

  val qty = quantityText.toIntOrNull()?.coerceAtLeast(1) ?: 1
  val partnerPrice = partnerPriceText.toLongOrNull() ?: 0L
  val sellingPrice = sellingPriceText.toLongOrNull() ?: 0L
  val total = sellingPrice * qty
  val margin = (sellingPrice - partnerPrice) * qty

  AlertDialog(
    onDismissRequest = onDismiss,
    title = { Text(if (initial == null) "Enregistrer une vente" else "Modifier la vente") },
    text = {
      Column(
        modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        if (members.isNotEmpty()) {
          DropdownSelectorField(
            label = "Client (filleul ou client simple)",
            selectedLabel =
              selectedMemberId?.let { id -> members.find { it.id == id }?.name }
                ?: "Client simple (saisie libre)",
            options = memberOptions,
            optionLabel = { it?.name ?: "Client simple (saisie libre)" },
            onOptionSelected = { picked ->
              selectedMemberId = picked?.id
              if (picked != null) clientName = picked.name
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
          modifier = Modifier.fillMaxWidth().testTag("sale_client_input"),
        )

        if (products.isNotEmpty()) {
          DropdownSelectorField(
            label = "Produit du catalogue (optionnel)",
            selectedLabel =
              selectedProductId?.let { id -> products.find { it.id == id }?.name }
                ?: "Saisie manuelle",
            options = productOptions,
            optionLabel = { p ->
              p?.let {
                "${it.name} (${Formatters.formatCurrency(it.sellingPrice, settings.currencySymbol)})"
              } ?: "Saisie manuelle"
            },
            onOptionSelected = { picked ->
              selectedProductId = picked?.id
              if (picked != null) {
                productName = picked.name
                partnerPriceText = picked.partnerPrice.toString()
                sellingPriceText = picked.sellingPrice.toString()
                sellingPriceManuallyEdited = true
              }
            },
          )
        }

        OutlinedTextField(
          value = productName,
          onValueChange = {
            productName = it
            errorMsg = null
          },
          label = { Text("Nom du produit *") },
          singleLine = true,
          modifier = Modifier.fillMaxWidth().testTag("sale_product_input"),
        )

        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          OutlinedTextField(
            value = quantityText,
            onValueChange = { quantityText = it.filter { ch -> ch.isDigit() } },
            label = { Text("Quantité *") },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            singleLine = true,
            modifier = Modifier.weight(0.8f).testTag("sale_qty_input"),
          )
          OutlinedTextField(
            value = partnerPriceText,
            onValueChange = { raw ->
              val digits = raw.filter { ch -> ch.isDigit() }
              partnerPriceText = digits
              if (!sellingPriceManuallyEdited) {
                val p = digits.toLongOrNull() ?: 0L
                val defaultSell =
                  BusinessCalculations.defaultSellingPrice(p, settings.priceCoefficient)
                sellingPriceText = if (p > 0L) defaultSell.toString() else ""
              }
              errorMsg = null
            },
            label = { Text("Prix partenaire *") },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            singleLine = true,
            modifier = Modifier.weight(1.2f).testTag("sale_partner_price_input"),
          )
        }

        OutlinedTextField(
          value = sellingPriceText,
          onValueChange = { raw ->
            sellingPriceManuallyEdited = true
            sellingPriceText = raw.filter { ch -> ch.isDigit() }
            errorMsg = null
          },
          label = { Text("Prix de vente unitaire (défaut ×${settings.priceCoefficient}) *") },
          keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
          singleLine = true,
          modifier = Modifier.fillMaxWidth().testTag("sale_selling_price_input"),
        )

        DatePickerField(
          label = "Date de vente",
          dateMillis = saleDate,
          onDateSelected = { saleDate = it },
        )

        Surface(
          shape = RoundedCornerShape(12.dp),
          color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
        ) {
          Column(
            modifier = Modifier.fillMaxWidth().padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
          ) {
            Text(
              text = "Total vente : ${Formatters.formatCurrency(total, settings.currencySymbol)}",
              style = MaterialTheme.typography.titleSmall,
              fontWeight = FontWeight.Bold,
            )
            Text(
              text = "Marge estimée : ${Formatters.formatCurrency(margin, settings.currencySymbol)}",
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.primary,
            )
            Text(
              text =
                "Note : les commissions et cashback ne sont crédités qu'après confirmation manuelle de la vente.",
              style = MaterialTheme.typography.labelSmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
        }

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
          if (productName.isBlank()) {
            errorMsg = "Le nom du produit est obligatoire."
            return@Button
          }
          if (qty <= 0 || sellingPrice <= 0L) {
            errorMsg = "Quantité et prix de vente doivent être supérieurs à 0."
            return@Button
          }
          onSave(
            Sale(
              id = initial?.id ?: 0L,
              memberId = selectedMemberId,
              clientName = clientName.trim(),
              productId = selectedProductId,
              productName = productName.trim(),
              quantity = qty,
              partnerUnitPrice = partnerPrice,
              sellingUnitPrice = sellingPrice,
              saleDate = saleDate,
              status = initial?.status ?: SaleStatus.EN_ATTENTE,
              creditedCommission = initial?.creditedCommission ?: 0L,
              creditedCashback = initial?.creditedCashback ?: 0L,
            )
          )
        },
        modifier = Modifier.testTag("sale_save_button"),
      ) {
        Text("Enregistrer")
      }
    },
    dismissButton = { TextButton(onClick = onDismiss) { Text("Annuler") } },
  )
}

@Composable
fun ConfirmSaleDialog(
  sale: Sale,
  settings: AppSettings,
  onConfirm: () -> Unit,
  onDismiss: () -> Unit,
) {
  val (commission, cashback) =
    remember(sale, settings) {
      BusinessCalculations.computeConfirmationCredits(sale, settings)
    }

  AlertDialog(
    onDismissRequest = onDismiss,
    icon = {
      Icon(
        imageVector = Icons.Filled.CheckCircle,
        contentDescription = null,
        tint = MaterialTheme.colorScheme.primary,
      )
    },
    title = { Text("Confirmer cette vente ?") },
    text = {
      Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
          text =
            "En confirmant la vente de « ${sale.productName} » à ${sale.clientName}, les gains suivants seront crédités dans votre portefeuille :",
          style = MaterialTheme.typography.bodyMedium,
        )
        Text(
          text =
            "• Commission parrain : ${Formatters.formatCurrency(commission, settings.currencySymbol)}",
          style = MaterialTheme.typography.labelLarge,
        )
        Text(
          text =
            "• Cashback (${settings.cashbackRate} %) : ${Formatters.formatCurrency(cashback, settings.currencySymbol)}",
          style = MaterialTheme.typography.labelLarge,
        )
      }
    },
    confirmButton = {
      Button(onClick = onConfirm, modifier = Modifier.testTag("confirm_sale_yes_button")) {
        Text("Confirmer et créditer")
      }
    },
    dismissButton = { TextButton(onClick = onDismiss) { Text("Annuler") } },
  )
}

@Composable
fun WithdrawalDialog(
  availableBalance: Long,
  threshold: Long,
  currencySymbol: String,
  onDismiss: () -> Unit,
  onSubmit: (Long, String) -> Unit,
) {
  var amountText by remember { mutableStateOf("") }
  var note by remember { mutableStateOf("") }
  var errorMsg by remember { mutableStateOf<String?>(null) }

  AlertDialog(
    onDismissRequest = onDismiss,
    title = { Text("Demande de retrait") },
    text = {
      Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(
          text =
            "Solde disponible : ${Formatters.formatCurrency(availableBalance, currencySymbol)}\nSeuil minimum : ${Formatters.formatCurrency(threshold, currencySymbol)}",
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        OutlinedTextField(
          value = amountText,
          onValueChange = {
            amountText = it.filter { ch -> ch.isDigit() }
            errorMsg = null
          },
          label = { Text("Montant du retrait *") },
          keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
          singleLine = true,
          modifier = Modifier.fillMaxWidth().testTag("withdrawal_amount_input"),
        )
        OutlinedTextField(
          value = note,
          onValueChange = { note = it },
          label = { Text("Moyen / Note (ex: Wave, Orange Money)") },
          singleLine = true,
          modifier = Modifier.fillMaxWidth(),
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
          val amount = amountText.toLongOrNull() ?: 0L
          when {
            amount < threshold ->
              errorMsg =
                "Minimum requis : ${Formatters.formatCurrency(threshold, currencySymbol)}."
            amount > availableBalance -> errorMsg = "Montant supérieur au solde disponible."
            else -> onSubmit(amount, note.trim())
          }
        },
        modifier = Modifier.testTag("withdrawal_submit_button"),
      ) {
        Text("Valider le retrait")
      }
    },
    dismissButton = { TextButton(onClick = onDismiss) { Text("Annuler") } },
  )
}

@Composable
fun ProductFormDialog(
  initial: Product?,
  categories: List<String>,
  settings: AppSettings,
  onDismiss: () -> Unit,
  onSave: (Product) -> Unit,
) {
  val context = LocalContext.current
  var name by remember { mutableStateOf(initial?.name ?: "") }
  var category by remember {
    mutableStateOf(initial?.category ?: categories.firstOrNull() ?: "Compléments alimentaires")
  }
  var partnerPriceText by remember { mutableStateOf(initial?.partnerPrice?.toString() ?: "") }
  var sellingPriceText by remember { mutableStateOf(initial?.sellingPrice?.toString() ?: "") }
  var sellingManuallyEdited by remember { mutableStateOf(initial != null) }
  var photoUri by remember { mutableStateOf(initial?.photoUri) }
  var errorMsg by remember { mutableStateOf<String?>(null) }

  val photoPickerLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
      if (uri != null) {
        copyPhotoToInternalStorage(context, uri)?.let { savedPath -> photoUri = savedPath }
      }
    }

  AlertDialog(
    onDismissRequest = onDismiss,
    title = { Text(if (initial == null) "Nouveau produit" else "Modifier le produit") },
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
          label = { Text("Nom du produit *") },
          singleLine = true,
          modifier = Modifier.fillMaxWidth().testTag("product_name_input"),
        )
        DropdownSelectorField(
          label = "Catégorie",
          selectedLabel = category,
          options = categories.ifEmpty { listOf("Compléments alimentaires") },
          optionLabel = { it },
          onOptionSelected = { category = it },
        )
        OutlinedTextField(
          value = partnerPriceText,
          onValueChange = { raw ->
            val digits = raw.filter { ch -> ch.isDigit() }
            partnerPriceText = digits
            if (!sellingManuallyEdited) {
              val p = digits.toLongOrNull() ?: 0L
              sellingPriceText =
                if (p > 0L)
                  BusinessCalculations.defaultSellingPrice(p, settings.priceCoefficient).toString()
                else ""
            }
            errorMsg = null
          },
          label = { Text("Prix partenaire (${settings.currencySymbol}) *") },
          keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
          singleLine = true,
          modifier = Modifier.fillMaxWidth().testTag("product_partner_price_input"),
        )
        OutlinedTextField(
          value = sellingPriceText,
          onValueChange = { raw ->
            sellingManuallyEdited = true
            sellingPriceText = raw.filter { ch -> ch.isDigit() }
            errorMsg = null
          },
          label = { Text("Prix de vente (${settings.currencySymbol}) *") },
          keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
          singleLine = true,
          modifier = Modifier.fillMaxWidth().testTag("product_selling_price_input"),
        )

        Row(
          modifier = Modifier.fillMaxWidth(),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          OutlinedButton(
            onClick = {
              photoPickerLauncher.launch(
                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
              )
            },
            modifier = Modifier.weight(1f),
          ) {
            Icon(Icons.Filled.AddPhotoAlternate, contentDescription = null)
            Spacer(modifier = Modifier.width(6.dp))
            Text(if (photoUri == null) "Photo (optionnelle)" else "Changer photo")
          }
          if (photoUri != null) {
            AsyncImage(
              model = photoUri,
              contentDescription = "Aperçu produit",
              contentScale = ContentScale.Crop,
              modifier = Modifier.size(48.dp).clip(RoundedCornerShape(8.dp)),
            )
          }
        }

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
          val pPrice = partnerPriceText.toLongOrNull() ?: 0L
          val sPrice = sellingPriceText.toLongOrNull() ?: 0L
          if (name.isBlank()) {
            errorMsg = "Le nom du produit est obligatoire."
            return@Button
          }
          if (pPrice <= 0L || sPrice <= 0L) {
            errorMsg = "Saisissez des prix valides."
            return@Button
          }
          onSave(
            Product(
              id = initial?.id ?: 0L,
              name = name.trim(),
              category = category,
              partnerPrice = pPrice,
              sellingPrice = sPrice,
              photoUri = photoUri,
            )
          )
        },
        modifier = Modifier.testTag("product_save_button"),
      ) {
        Text("Enregistrer")
      }
    },
    dismissButton = { TextButton(onClick = onDismiss) { Text("Annuler") } },
  )
}
