package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.ShoppingBag
import androidx.compose.material.icons.outlined.AdminPanelSettings
import androidx.compose.material.icons.outlined.Dashboard
import androidx.compose.material.icons.outlined.Groups
import androidx.compose.material.icons.outlined.NotificationsActive
import androidx.compose.material.icons.outlined.ShoppingBag
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.ui.MainUiState
import com.example.ui.MainViewModel
import com.example.ui.UiEvent
import com.example.ui.screens.AdminScreen
import com.example.ui.screens.DashboardScreen
import com.example.ui.screens.FollowUpsScreen
import com.example.ui.screens.LoginScreen
import com.example.ui.screens.MembersScreen
import com.example.ui.screens.SalesScreen
import com.example.ui.theme.LongrichProTheme
import kotlinx.serialization.Serializable

@Serializable data object DashboardRoute
@Serializable data object MembersRoute
@Serializable data object SalesRoute
@Serializable data object FollowUpsRoute
@Serializable data object AdminRoute

private data class NavItem(
  val label: String,
  val route: Any,
  val selectedIcon: ImageVector,
  val unselectedIcon: ImageVector,
  val testTag: String,
  val badgeCount: Int = 0,
)

class MainActivity : ComponentActivity() {
  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    enableEdgeToEdge()
    setContent {
      val viewModel: MainViewModel = viewModel()
      val uiState by viewModel.uiState.collectAsStateWithLifecycle()
      val authError by viewModel.authError.collectAsStateWithLifecycle()
      val adminAuthError by viewModel.adminAuthError.collectAsStateWithLifecycle()
      val snackbarHostState = remember { SnackbarHostState() }

      LaunchedEffect(Unit) {
        viewModel.events.collect { event ->
          when (event) {
            is UiEvent.ShowMessage -> snackbarHostState.showSnackbar(event.message)
          }
        }
      }

      LongrichProTheme(themeMode = uiState.settings.themeMode) {
        when {
          uiState.isLoading -> {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
              CircularProgressIndicator()
            }
          }
          !uiState.isAuthenticated -> {
            LoginScreen(
              hasPassword = uiState.hasPassword,
              authError = authError,
              onCreatePassword = viewModel::createPassword,
              onLogin = viewModel::login,
              onClearError = viewModel::clearAuthError,
            )
          }
          else -> {
            MainAppShell(
              uiState = uiState,
              adminAuthError = adminAuthError,
              snackbarHostState = snackbarHostState,
              viewModel = viewModel,
            )
          }
        }
      }
    }
  }
}

@Composable
private fun MainAppShell(
  uiState: MainUiState,
  adminAuthError: String?,
  snackbarHostState: SnackbarHostState,
  viewModel: MainViewModel,
) {
  val navController = rememberNavController()
  val navBackStackEntry by navController.currentBackStackEntryAsState()
  val currentDestination = navBackStackEntry?.destination
  val dueCount = uiState.dashboardKpis.dueTodayOrOverdueCount

  val navItems =
    remember(dueCount) {
      listOf(
        NavItem(
          label = "Accueil",
          route = DashboardRoute,
          selectedIcon = Icons.Filled.Dashboard,
          unselectedIcon = Icons.Outlined.Dashboard,
          testTag = "nav_dashboard",
        ),
        NavItem(
          label = "Filleuls",
          route = MembersRoute,
          selectedIcon = Icons.Filled.Groups,
          unselectedIcon = Icons.Outlined.Groups,
          testTag = "nav_members",
        ),
        NavItem(
          label = "Ventes",
          route = SalesRoute,
          selectedIcon = Icons.Filled.ShoppingBag,
          unselectedIcon = Icons.Outlined.ShoppingBag,
          testTag = "nav_sales",
        ),
        NavItem(
          label = "Relances",
          route = FollowUpsRoute,
          selectedIcon = Icons.Filled.NotificationsActive,
          unselectedIcon = Icons.Outlined.NotificationsActive,
          testTag = "nav_followups",
          badgeCount = dueCount,
        ),
        NavItem(
          label = "Admin",
          route = AdminRoute,
          selectedIcon = Icons.Filled.AdminPanelSettings,
          unselectedIcon = Icons.Outlined.AdminPanelSettings,
          testTag = "nav_admin",
        ),
      )
    }

  fun navigateTo(route: Any) {
    navController.navigate(route) {
      popUpTo(navController.graph.findStartDestination().id) { saveState = true }
      launchSingleTop = true
      restoreState = true
    }
  }

  BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
    val useRail = maxWidth >= 600.dp

    Scaffold(
      contentWindowInsets = WindowInsets.safeDrawing,
      snackbarHost = { SnackbarHost(snackbarHostState) },
      bottomBar = {
        if (!useRail) {
          NavigationBar {
            navItems.forEach { item ->
              val selected = currentDestination?.hasRoute(item.route::class) == true
              NavigationBarItem(
                selected = selected,
                onClick = { navigateTo(item.route) },
                icon = {
                  NavIconWithBadge(
                    icon = if (selected) item.selectedIcon else item.unselectedIcon,
                    label = item.label,
                    badgeCount = item.badgeCount,
                  )
                },
                label = {
                  Text(text = item.label, maxLines = 1, overflow = TextOverflow.Ellipsis)
                },
                modifier = Modifier.testTag(item.testTag),
              )
            }
          }
        }
      },
    ) { innerPadding ->
      Row(modifier = Modifier.fillMaxSize().padding(innerPadding)) {
        if (useRail) {
          NavigationRail(containerColor = MaterialTheme.colorScheme.surface) {
            navItems.forEach { item ->
              val selected = currentDestination?.hasRoute(item.route::class) == true
              NavigationRailItem(
                selected = selected,
                onClick = { navigateTo(item.route) },
                icon = {
                  NavIconWithBadge(
                    icon = if (selected) item.selectedIcon else item.unselectedIcon,
                    label = item.label,
                    badgeCount = item.badgeCount,
                  )
                },
                label = { Text(item.label) },
                modifier = Modifier.testTag(item.testTag),
              )
            }
          }
        }

        NavHost(
          navController = navController,
          startDestination = DashboardRoute,
          modifier = Modifier.weight(1f).fillMaxSize(),
        ) {
          composable<DashboardRoute> {
            DashboardScreen(
              uiState = uiState,
              onToggleTheme = viewModel::cycleThemeMode,
              onLogout = viewModel::logout,
              onOpenFollowUps = { navigateTo(FollowUpsRoute) },
              onOpenSales = { navigateTo(SalesRoute) },
              onMarkFollowUpDone = viewModel::markFollowUpDone,
            )
          }
          composable<MembersRoute> {
            MembersScreen(
              uiState = uiState,
              onSaveMember = viewModel::upsertMember,
              onDeleteMember = viewModel::deleteMember,
            )
          }
          composable<SalesRoute> {
            SalesScreen(
              uiState = uiState,
              onSaveSale = viewModel::saveSale,
              onConfirmSale = viewModel::confirmSale,
              onCancelSale = viewModel::cancelSale,
              onDeleteSale = viewModel::deleteSale,
              onRequestWithdrawal = viewModel::requestWithdrawal,
              onSaveProduct = viewModel::upsertProduct,
              onDeleteProduct = viewModel::deleteProduct,
            )
          }
          composable<FollowUpsRoute> {
            FollowUpsScreen(
              uiState = uiState,
              onSaveFollowUp = viewModel::upsertFollowUp,
              onMarkDone = viewModel::markFollowUpDone,
              onDeleteFollowUp = viewModel::deleteFollowUp,
            )
          }
          composable<AdminRoute> {
            AdminScreen(
              uiState = uiState,
              adminAuthError = adminAuthError,
              onUnlockAdmin = viewModel::unlockAdmin,
              onLockAdmin = viewModel::lockAdmin,
              onClearAdminAuthError = viewModel::clearAdminAuthError,
              onSaveSettings = viewModel::saveSettings,
              onSaveCountries = viewModel::saveCountries,
              onSavePacks = viewModel::savePacks,
              onSaveCategories = viewModel::saveCategories,
              onSaveTemplates = viewModel::saveTemplates,
              onChangePassword = viewModel::changePassword,
              onExportBackupJson = viewModel::exportBackupJson,
              onImportBackupJson = viewModel::importBackupJson,
              onExportMembersCsv = viewModel::exportMembersCsv,
              onExportSalesCsv = viewModel::exportSalesCsv,
              onExportCommissionsCsv = viewModel::exportCommissionsCsv,
              onResetAllData = viewModel::resetAllData,
            )
          }
        }
      }
    }
  }
}

@Composable
private fun NavIconWithBadge(
  icon: ImageVector,
  label: String,
  badgeCount: Int,
) {
  if (badgeCount > 0) {
    BadgedBox(
      badge = {
        Badge {
          Text(text = if (badgeCount > 99) "99+" else badgeCount.toString())
        }
      }
    ) {
      Icon(imageVector = icon, contentDescription = label)
    }
  } else {
    Icon(imageVector = icon, contentDescription = label)
  }
}
