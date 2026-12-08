package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Cancel
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.LocalShipping
import androidx.compose.material.icons.filled.ShoppingBag
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SecondaryTabRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.model.DeliveryStatus
import com.example.model.Product
import com.example.model.Sale
import com.example.model.SaleStatus
import com.example.ui.MainUiState
import com.example.ui.components.ConfirmDeleteDialog
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.StatusPill
import com.example.ui.theme.StatusDanger
import com.example.ui.theme.StatusInfo
import com.example.ui.theme.StatusSuccess
import com.example.ui.theme.StatusWarning
import com.example.util.BusinessCalculations
import com.example.util.Formatters

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SalesScreen(
  uiState: MainUiState,
  onSaveSale: (Sale) -> Unit,
  onConfirmSale: (Long) -> Unit,
  onMarkSaleDelivered: (Long) -> Unit,
  onCancelSale: (Long) -> Unit,
  onDeleteSale: (Long) -> Unit,
  onRequestWithdrawal: (Long, String) -> Unit,
  onSaveProduct: (Product) -> Unit,
  onDeleteProduct: (Long) -> Unit,
) {
  var selectedTab by rememberSaveable { mutableIntStateOf(0) }
  var saleStatusFilter by rememberSaveable { mutableStateOf<SaleStatus?>(null) }
  var selectedCategory by rememberSaveable { mutableStateOf("Toutes") }

  var showSaleDialog by remember { mutableStateOf(false) }
  var editingSale by remember { mutableStateOf<Sale?>(null) }
  var confirmingSale by remember { mutableStateOf<Sale?>(null) }
  var deletingSale by remember { mutableStateOf<Sale?>(null) }

  var showWithdrawalDialog by remember { mutableStateOf(false) }

  var showProductDialog by remember { mutableStateOf(false) }
  var editingProduct by remember { mutableStateOf<Product?>(null) }
  var deletingProduct by remember { mutableStateOf<Product?>(null) }

  val settings = uiState.settings

  Scaffold(
    floatingActionButton = {
      if (selectedTab == 0 || selectedTab == 2) {
        FloatingActionButton(
          onClick = {
            if (selectedTab == 0) {
              editingSale = null
              showSaleDialog = true
            } else {
              editingProduct = null
              showProductDialog = true
            }
          },
          modifier = Modifier.testTag("sales_fab"),
        ) {
          Icon(
            imageVector = Icons.Filled.Add,
            contentDescription = if (selectedTab == 0) "Nouvelle vente" else "Nouveau produit",
          )
        }
      }
    }
  ) { innerPadding ->
    Column(modifier = Modifier.fillMaxSize().padding(innerPadding)) {
      Text(
        text = "Ventes & Portefeuille",
        style = MaterialTheme.typography.headlineMedium,
        modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
      )

      SecondaryTabRow(selectedTabIndex = selectedTab) {
        Tab(
          selected = selectedTab == 0,
          onClick = { selectedTab = 0 },
          text = { Text("Ventes (${uiState.sales.size})") },
        )
        Tab(
          selected = selectedTab == 1,
          onClick = { selectedTab = 1 },
          text = { Text("Portefeuille") },
        )
        Tab(
          selected = selectedTab == 2,
          onClick = { selectedTab = 2 },
          text = { Text("Catalogue (${uiState.products.size})") },
        )
      }

      when (selectedTab) {
        0 -> {
          val filteredSales =
            remember(uiState.sales, saleStatusFilter) {
              if (saleStatusFilter == null) uiState.sales
              else uiState.sales.filter { it.status == saleStatusFilter }
            }
          Row(
            modifier =
              Modifier.fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            FilterChip(
              selected = saleStatusFilter == null,
              onClick = { saleStatusFilter = null },
              label = { Text("Toutes") },
            )
            SaleStatus.entries.forEach { st ->
              FilterChip(
                selected = saleStatusFilter == st,
                onClick = { saleStatusFilter = if (saleStatusFilter == st) null else st },
                label = { Text(st.label) },
              )
            }
          }

          if (filteredSales.isEmpty()) {
            LazyColumn(modifier = Modifier.fillMaxSize(), contentPadding = PaddingValues(16.dp)) {
              item {
                EmptyStateCard(
                  icon = Icons.Filled.ShoppingBag,
                  title = "Aucune vente enregistrée",
                  description =
                    "Enregistrez vos commandes. Les commissions et cashback sont crédités dès que vous confirmez manuellement la vente.",
                  actionLabel = "Enregistrer une vente",
                  onAction = {
                    editingSale = null
                    showSaleDialog = true
                  },
                  actionTestTag = "sales_empty_add_btn",
                )
              }
            }
          } else {
            LazyColumn(
              modifier = Modifier.fillMaxSize(),
              contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 92.dp),
              verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
              items(filteredSales, key = { it.id }) { sale ->
                SaleCard(
                  sale = sale,
                  currencySymbol = settings.currencySymbol,
                  onConfirmClick = { confirmingSale = sale },
                  onMarkDeliveredClick = { onMarkSaleDelivered(sale.id) },
                  onCancelClick = { onCancelSale(sale.id) },
                  onEdit = {
                    editingSale = sale
                    showSaleDialog = true
                  },
                  onDelete = { deletingSale = sale },
                )
              }
            }
          }
        }

        1 -> {
          val wallet = uiState.walletSummary
          val confirmedSales =
            remember(uiState.sales) {
              uiState.sales.filter { it.status == SaleStatus.CONFIRMEE }
            }
          LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
          ) {
            item {
              Box(
                modifier =
                  Modifier.fillMaxWidth()
                    .clip(RoundedCornerShape(20.dp))
                    .background(
                      Brush.linearGradient(
                        listOf(
                          MaterialTheme.colorScheme.primary,
                          MaterialTheme.colorScheme.tertiary,
                        )
                      )
                    )
                    .padding(20.dp)
              ) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                  Text(
                    text = "Solde disponible",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.88f),
                  )
                  Text(
                    text =
                      Formatters.formatCurrency(wallet.availableBalance, settings.currencySymbol),
                    style = MaterialTheme.typography.displaySmall,
                    color = MaterialTheme.colorScheme.onPrimary,
                  )
                  Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                  ) {
                    Text(
                      text =
                        "Commissions : ${Formatters.formatCurrency(wallet.totalCommissions, settings.currencySymbol)}",
                      style = MaterialTheme.typography.labelMedium,
                      color = MaterialTheme.colorScheme.onPrimary,
                    )
                    Text(
                      text =
                        "Cashback : ${Formatters.formatCurrency(wallet.totalCashback, settings.currencySymbol)}",
                      style = MaterialTheme.typography.labelMedium,
                      color = MaterialTheme.colorScheme.onPrimary,
                    )
                  }
                  Text(
                    text =
                      "Déjà retiré : ${Formatters.formatCurrency(wallet.totalWithdrawn, settings.currencySymbol)} • Seuil : ${Formatters.formatCurrency(settings.withdrawalThreshold, settings.currencySymbol)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.85f),
                  )
                  Button(
                    onClick = { showWithdrawalDialog = true },
                    enabled = wallet.availableBalance >= settings.withdrawalThreshold,
                    modifier =
                      Modifier.fillMaxWidth()
                        .minimumInteractiveComponentSize()
                        .testTag("open_withdrawal_button"),
                  ) {
                    Icon(Icons.Filled.AccountBalanceWallet, contentDescription = null)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                      if (wallet.availableBalance >= settings.withdrawalThreshold)
                        "Demander un retrait"
                      else
                        "Seuil de ${Formatters.formatCurrency(settings.withdrawalThreshold, settings.currencySymbol)} non atteint"
                    )
                  }
                }
              }
            }

            item {
              Text(text = "Historique des gains", style = MaterialTheme.typography.titleMedium)
            }
            if (confirmedSales.isEmpty()) {
              item {
                Text(
                  text =
                    "Confirmez vos ventes pour voir vos commissions et cashback apparaître ici.",
                  style = MaterialTheme.typography.bodySmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
              }
            } else {
              items(confirmedSales, key = { "gain_${it.id}" }) { s ->
                Card(
                  modifier = Modifier.fillMaxWidth(),
                  colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                  border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)),
                ) {
                  Row(
                    modifier = Modifier.fillMaxWidth().padding(12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                  ) {
                    Column(modifier = Modifier.weight(1f)) {
                      Text(
                        text = "${s.clientName} • ${s.productName}",
                        style = MaterialTheme.typography.titleSmall,
                      )
                      Text(
                        text = Formatters.formatDate(s.saleDate),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                      )
                    }
                    Text(
                      text =
                        "+${Formatters.formatCurrency(s.creditedCommission + s.creditedCashback, settings.currencySymbol)}",
                      style = MaterialTheme.typography.titleSmall,
                      color = StatusSuccess,
                      fontWeight = FontWeight.Bold,
                    )
                  }
                }
              }
            }

            item {
              Text(text = "Demandes de retrait", style = MaterialTheme.typography.titleMedium)
            }
            if (uiState.withdrawals.isEmpty()) {
              item {
                Text(
                  text = "Aucun retrait effectué pour le moment.",
                  style = MaterialTheme.typography.bodySmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
              }
            } else {
              items(uiState.withdrawals, key = { "w_${it.id}" }) { w ->
                Card(
                  modifier = Modifier.fillMaxWidth(),
                  colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                  border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)),
                ) {
                  Row(
                    modifier = Modifier.fillMaxWidth().padding(12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                  ) {
                    Column(modifier = Modifier.weight(1f)) {
                      Text(
                        text = w.note.ifBlank { "Retrait portefeuille" },
                        style = MaterialTheme.typography.titleSmall,
                      )
                      Text(
                        text = Formatters.formatDate(w.requestDate),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                      )
                    }
                    Text(
                      text = "-${Formatters.formatCurrency(w.amount, settings.currencySymbol)}",
                      style = MaterialTheme.typography.titleSmall,
                      color = MaterialTheme.colorScheme.error,
                      fontWeight = FontWeight.Bold,
                    )
                  }
                }
              }
            }
          }
        }

        else -> {
          val catOptions = remember(uiState.categories) { listOf("Toutes") + uiState.categories }
          val filteredProducts =
            remember(uiState.products, selectedCategory) {
              if (selectedCategory == "Toutes") uiState.products
              else uiState.products.filter { it.category == selectedCategory }
            }

          Row(
            modifier =
              Modifier.fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            catOptions.forEach { cat ->
              FilterChip(
                selected = selectedCategory == cat,
                onClick = { selectedCategory = cat },
                label = { Text(cat) },
              )
            }
          }

          if (filteredProducts.isEmpty()) {
            LazyColumn(modifier = Modifier.fillMaxSize(), contentPadding = PaddingValues(16.dp)) {
              item {
                EmptyStateCard(
                  icon = Icons.Filled.Inventory2,
                  title = "Catalogue vide",
                  description =
                    "Ajoutez vos produits et offres avec prix partenaire et prix de vente pour gagner du temps lors des commandes.",
                  actionLabel = "Ajouter un produit",
                  onAction = {
                    editingProduct = null
                    showProductDialog = true
                  },
                  actionTestTag = "catalog_empty_add_btn",
                )
              }
            }
          } else {
            LazyColumn(
              modifier = Modifier.fillMaxSize(),
              contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 92.dp),
              verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
              items(filteredProducts, key = { it.id }) { prod ->
                ProductCard(
                  product = prod,
                  currencySymbol = settings.currencySymbol,
                  onEdit = {
                    editingProduct = prod
                    showProductDialog = true
                  },
                  onDelete = { deletingProduct = prod },
                )
              }
            }
          }
        }
      }
    }
  }

  if (showSaleDialog) {
    SaleFormDialog(
      initial = editingSale,
      members = uiState.members,
      products = uiState.products,
      settings = settings,
      onDismiss = { showSaleDialog = false },
      onSave = { sale ->
        onSaveSale(sale)
        showSaleDialog = false
      },
    )
  }

  confirmingSale?.let { target ->
    ConfirmSaleDialog(
      sale = target,
      settings = settings,
      onConfirm = {
        onConfirmSale(target.id)
        confirmingSale = null
      },
      onDismiss = { confirmingSale = null },
    )
  }

  deletingSale?.let { target ->
    ConfirmDeleteDialog(
      title = "Supprimer cette vente ?",
      message = "Voulez-vous supprimer la vente « ${target.productName} » pour ${target.clientName} ?",
      onConfirm = {
        onDeleteSale(target.id)
        deletingSale = null
      },
      onDismiss = { deletingSale = null },
    )
  }

  if (showWithdrawalDialog) {
    WithdrawalDialog(
      availableBalance = uiState.walletSummary.availableBalance,
      threshold = settings.withdrawalThreshold,
      currencySymbol = settings.currencySymbol,
      onDismiss = { showWithdrawalDialog = false },
      onSubmit = { amt, note ->
        onRequestWithdrawal(amt, note)
        showWithdrawalDialog = false
      },
    )
  }

  if (showProductDialog) {
    ProductFormDialog(
      initial = editingProduct,
      categories = uiState.categories,
      settings = settings,
      onDismiss = { showProductDialog = false },
      onSave = { prod ->
        onSaveProduct(prod)
        showProductDialog = false
      },
    )
  }

  deletingProduct?.let { target ->
    ConfirmDeleteDialog(
      title = "Supprimer ce produit ?",
      message = "Voulez-vous supprimer « ${target.name} » du catalogue ?",
      onConfirm = {
        onDeleteProduct(target.id)
        deletingProduct = null
      },
      onDismiss = { deletingProduct = null },
    )
  }
}

@Composable
private fun SaleCard(
  sale: Sale,
  currencySymbol: String,
  onConfirmClick: () -> Unit,
  onMarkDeliveredClick: () -> Unit,
  onCancelClick: () -> Unit,
  onEdit: () -> Unit,
  onDelete: () -> Unit,
) {
  val total = BusinessCalculations.saleTotalAmount(sale)
  val margin = BusinessCalculations.saleMargin(sale)
  val (pillBg, pillFg) =
    when (sale.status) {
      SaleStatus.EN_ATTENTE -> StatusWarning.copy(alpha = 0.16f) to StatusWarning
      SaleStatus.CONFIRMEE -> StatusSuccess.copy(alpha = 0.16f) to StatusSuccess
      SaleStatus.ANNULEE -> StatusDanger.copy(alpha = 0.15f) to StatusDanger
    }

  val (deliveryBg, deliveryFg) =
    when (sale.deliveryStatus) {
      DeliveryStatus.EN_PREPARATION ->
        MaterialTheme.colorScheme.secondaryContainer to MaterialTheme.colorScheme.onSecondaryContainer
      DeliveryStatus.EN_COURS -> StatusInfo.copy(alpha = 0.16f) to StatusInfo
      DeliveryStatus.LIVREE -> StatusSuccess.copy(alpha = 0.16f) to StatusSuccess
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
            text = "${sale.productName} × ${sale.quantity}",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
          )
          Text(
            text = "${sale.clientName} • ${Formatters.formatDate(sale.saleDate)}",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
        Column(
          horizontalAlignment = Alignment.End,
          verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
          StatusPill(text = sale.status.label, containerColor = pillBg, contentColor = pillFg)
          if (sale.status != SaleStatus.ANNULEE) {
            StatusPill(
              text = sale.deliveryStatus.label,
              containerColor = deliveryBg,
              contentColor = deliveryFg,
            )
          }
        }
      }

      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
      ) {
        Text(
          text = "Total : ${Formatters.formatCurrency(total, currencySymbol)}",
          style = MaterialTheme.typography.titleSmall,
          fontWeight = FontWeight.SemiBold,
        )
        Text(
          text = "Marge : ${Formatters.formatCurrency(margin, currencySymbol)}",
          style = MaterialTheme.typography.titleSmall,
          color = MaterialTheme.colorScheme.primary,
        )
      }

      if (sale.status == SaleStatus.CONFIRMEE) {
        Text(
          text =
            "Crédité : Comm. ${Formatters.formatCurrency(sale.creditedCommission, currencySymbol)} + Cashback ${Formatters.formatCurrency(sale.creditedCashback, currencySymbol)}",
          style = MaterialTheme.typography.labelMedium,
          color = StatusSuccess,
        )
      }

      if (sale.status != SaleStatus.ANNULEE && sale.deliveryStatus != DeliveryStatus.LIVREE) {
        OutlinedButton(
          onClick = onMarkDeliveredClick,
          modifier = Modifier.fillMaxWidth().minimumInteractiveComponentSize().testTag("sale_mark_delivered_${sale.id}"),
        ) {
          Icon(Icons.Filled.LocalShipping, contentDescription = null, modifier = Modifier.size(18.dp))
          Spacer(modifier = Modifier.width(6.dp))
          Text("Marquer comme livrée")
        }
      }

      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        if (sale.status == SaleStatus.EN_ATTENTE) {
          Button(
            onClick = onConfirmClick,
            modifier = Modifier.weight(1f).minimumInteractiveComponentSize(),
          ) {
            Icon(Icons.Filled.CheckCircle, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(6.dp))
            Text("Confirmer")
          }
          OutlinedButton(
            onClick = onCancelClick,
            modifier = Modifier.minimumInteractiveComponentSize(),
          ) {
            Icon(Icons.Filled.Cancel, contentDescription = "Annuler", modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(4.dp))
            Text("Annuler")
          }
        } else {
          Spacer(modifier = Modifier.weight(1f))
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
private fun ProductCard(
  product: Product,
  currencySymbol: String,
  onEdit: () -> Unit,
  onDelete: () -> Unit,
) {
  val unitMargin = product.sellingPrice - product.partnerPrice
  Card(
    modifier = Modifier.fillMaxWidth(),
    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)),
  ) {
    Row(
      modifier = Modifier.fillMaxWidth().padding(12.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      if (!product.photoUri.isNullOrBlank()) {
        AsyncImage(
          model = product.photoUri,
          contentDescription = product.name,
          contentScale = ContentScale.Crop,
          modifier = Modifier.size(56.dp).clip(RoundedCornerShape(12.dp)),
        )
      } else {
        Surface(
          shape = RoundedCornerShape(12.dp),
          color = MaterialTheme.colorScheme.primaryContainer,
          modifier = Modifier.size(56.dp),
        ) {
          Box(contentAlignment = Alignment.Center) {
            Icon(
              imageVector = Icons.Filled.Inventory2,
              contentDescription = null,
              tint = MaterialTheme.colorScheme.onPrimaryContainer,
            )
          }
        }
      }

      Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(
          text = product.name,
          style = MaterialTheme.typography.titleMedium,
          fontWeight = FontWeight.SemiBold,
        )
        Text(
          text = product.category,
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
          text =
            "Partenaire : ${Formatters.formatCurrency(product.partnerPrice, currencySymbol)} • Vente : ${Formatters.formatCurrency(product.sellingPrice, currencySymbol)}",
          style = MaterialTheme.typography.labelMedium,
        )
        Text(
          text = "Marge unitaire : ${Formatters.formatCurrency(unitMargin, currencySymbol)}",
          style = MaterialTheme.typography.labelSmall,
          color = MaterialTheme.colorScheme.primary,
        )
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
