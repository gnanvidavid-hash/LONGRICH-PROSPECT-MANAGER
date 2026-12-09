package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.ShoppingBag
import androidx.compose.material.icons.outlined.AdminPanelSettings
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Dashboard
import androidx.compose.material.icons.outlined.Groups
import androidx.compose.material.icons.outlined.NotificationsActive
import androidx.compose.material.icons.outlined.ShoppingBag
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute
import com.example.data.firebase.AuthRepository
import com.example.model.ThemeMode
import com.example.ui.MainUiState
import com.example.ui.MainViewModel
import com.example.ui.UiEvent
import com.example.ui.components.SplashScreenContent
import com.example.ui.components.StatusPill
import com.example.ui.screens.AccountDisabledScreen
import com.example.ui.screens.AdminScreen
import com.example.ui.screens.AiAssistantScreen
import com.example.ui.screens.CountryOnboardingScreen
import com.example.ui.screens.DashboardScreen
import com.example.ui.screens.DeveloperDiagnosticScreen
import com.example.ui.screens.FirebaseAuthScreen
import com.example.ui.screens.FollowUpsScreen
import com.example.ui.screens.MembersScreen
import com.example.ui.screens.PendingRegistration
import com.example.ui.screens.PinLockScreen
import com.example.ui.screens.ProfileLoadErrorScreen
import com.example.ui.screens.SalesScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.theme.LongrichProTheme
import com.example.ui.theme.StatusWarning
import com.example.util.Formatters
import com.example.util.NotificationHelper
import com.example.util.configureAppCheck
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.serialization.Serializable

@Serializable data object DashboardRoute
@Serializable data object MembersRoute
@Serializable data object SalesRoute
@Serializable data object FollowUpsRoute
@Serializable data class AiAssistantRoute(val initialTab: Int = 0)
@Serializable data object AdminRoute
@Serializable data object SettingsRoute
@Serializable data object DeveloperDiagnosticRoute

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
    configureAppCheck(this, intent)
    enableEdgeToEdge()
    setContent {
      val appContext = applicationContext
      val auth = remember { Firebase.auth }
      val authRepository = remember(auth) { AuthRepository(auth) }
      val currentUser by
        authRepository
          .observeAuthState()
          .collectAsStateWithLifecycle(initialValue = authRepository.currentUser())

      var isCheckingInitialAuth by remember {
        mutableStateOf(authRepository.currentUser() == null)
      }
      var minSplashElapsed by rememberSaveable { mutableStateOf(false) }
      var hasFreshInteractiveLogin by rememberSaveable { mutableStateOf(false) }
      var pendingRegistration by remember { mutableStateOf<PendingRegistration?>(null) }

      LaunchedEffect(Unit) {
        delay(750L)
        minSplashElapsed = true
      }

      LaunchedEffect(Unit) {
        if (authRepository.currentUser() == null) {
          val autoUser = authRepository.attemptAutoSignIn(this@MainActivity)
          if (autoUser != null) {
            hasFreshInteractiveLogin = true
          }
        }
        isCheckingInitialAuth = false
      }

      Box(modifier = Modifier.fillMaxSize()) {
        if (isCheckingInitialAuth) {
          LongrichProTheme {
            SplashScreenContent()
          }
        } else if (currentUser == null) {
          var showPreAuthDiagnostic by rememberSaveable { mutableStateOf(false) }
          LongrichProTheme {
            if (showPreAuthDiagnostic) {
              DeveloperDiagnosticScreen(
                onBack = { showPreAuthDiagnostic = false },
                onNotifyMessage = {},
              )
            } else {
              FirebaseAuthScreen(
                authRepository = authRepository,
                onPrepareRegistration = { pendingRegistration = it },
                onAuthSuccess = { hasFreshInteractiveLogin = true },
                onOpenDeveloperDiagnostic = { showPreAuthDiagnostic = true },
              )
            }
          }
          AnimatedVisibility(
            visible = !minSplashElapsed,
            exit = fadeOut(animationSpec = tween(240)),
          ) {
            LongrichProTheme { SplashScreenContent() }
          }
        } else {
          val uid = currentUser!!.uid
          var profileRetryKey by remember(uid) { mutableIntStateOf(0) }
          var profileReadyForSplash by remember(uid) { mutableStateOf(false) }

          key(uid, profileRetryKey) {
            val db = remember(uid) {
              FirebaseFirestore.getInstance(appContext.getString(R.string.firestore_database_id))
            }
            val viewModel: MainViewModel =
              viewModel(
                key = "$uid:$profileRetryKey",
                factory =
                  MainViewModel.factory(
                    currentUserId = uid,
                    appContext = appContext,
                    firestoreDb = db,
                    auth = auth,
                    authRepository = authRepository,
                    lockOnStartIfPinConfigured = !hasFreshInteractiveLogin,
                  ),
              )
            val uiState by viewModel.uiState.collectAsStateWithLifecycle()
            val pinError by viewModel.pinError.collectAsStateWithLifecycle()
            val pinLockoutSeconds by viewModel.pinLockoutSeconds.collectAsStateWithLifecycle()
            val onboardingError by viewModel.onboardingError.collectAsStateWithLifecycle()
            val isSavingOnboarding by viewModel.isSavingOnboarding.collectAsStateWithLifecycle()
            val appCheckTestStatus by viewModel.appCheckTestStatus.collectAsStateWithLifecycle()
            val snackbarHostState = remember { SnackbarHostState() }
            val lifecycleOwner = LocalLifecycleOwner.current

            LaunchedEffect(uiState.isProfileLoaded) {
              if (uiState.isProfileLoaded) {
                profileReadyForSplash = true
              }
            }

          LaunchedEffect(viewModel) {
            viewModel.events.collect { event ->
              when (event) {
                is UiEvent.ShowMessage -> snackbarHostState.showSnackbar(event.message)
              }
            }
          }

          // When signing up with Email/Password + Country, automatically persist the Firestore profile
          LaunchedEffect(
            uid,
            uiState.isProfileLoaded,
            uiState.needsCountryOnboarding,
            isSavingOnboarding,
            pendingRegistration,
          ) {
            val pending = pendingRegistration
            if (
              pending != null &&
                uiState.isProfileLoaded &&
                uiState.needsCountryOnboarding &&
                !isSavingOnboarding
            ) {
              viewModel.completeCountryOnboarding(
                country = pending.country,
                firstName = pending.firstName,
                lastName = pending.lastName,
                businessSystem = pending.businessSystem,
              )
              if (pending.verificationEmailSent) {
                snackbarHostState.showSnackbar(
                  "Compte créé ! Un e-mail de vérification a été envoyé."
                )
              }
              pendingRegistration = null
            }
          }

          // Check 5-minute PIN auto-lock every 5 seconds while unlocked
          LaunchedEffect(
            uiState.hasPin,
            uiState.isPinLocked,
            uiState.needsCountryOnboarding,
            uiState.isAccountDisabled,
          ) {
            while (
              isActive &&
                uiState.hasPin &&
                !uiState.isPinLocked &&
                !uiState.needsCountryOnboarding &&
                !uiState.isAccountDisabled
            ) {
              delay(5_000L)
              viewModel.checkAutoLockTimeout()
            }
          }

          // Also check timeout immediately when returning to the app from background
          DisposableEffect(lifecycleOwner, viewModel) {
            val observer = LifecycleEventObserver { _, event ->
              if (event == Lifecycle.Event.ON_RESUME) {
                viewModel.checkAutoLockTimeout()
              }
            }
            lifecycleOwner.lifecycle.addObserver(observer)
            onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
          }

            LongrichProTheme(themeMode = uiState.settings.themeMode) {
              Box(modifier = Modifier.fillMaxSize()) {
                when {
                  !uiState.isProfileLoaded -> {
                    SplashScreenContent()
                  }
                  uiState.isAccountDisabled -> {
                    AccountDisabledScreen(
                      email = uiState.userProfile?.email ?: currentUser?.email.orEmpty(),
                      onSignOut = { viewModel.signOut(this@MainActivity) },
                    )
                  }
                  uiState.profileError != null && uiState.userProfile == null -> {
                    ProfileLoadErrorScreen(
                      errorMessage = uiState.profileError!!,
                      onRetry = { profileRetryKey++ },
                      onSignOut = { viewModel.signOut(this@MainActivity) },
                    )
                  }
                  uiState.needsCountryOnboarding -> {
                    val fullNameParts =
                      (currentUser?.displayName ?: uiState.userProfile?.displayName ?: "")
                        .trim()
                        .split(Regex("\\s+"), limit = 2)
                    CountryOnboardingScreen(
                      defaultFirstName =
                        uiState.userProfile?.firstName?.ifBlank { null }
                          ?: fullNameParts.getOrNull(0).orEmpty(),
                      defaultLastName =
                        uiState.userProfile?.lastName?.ifBlank { null }
                          ?: fullNameParts.getOrNull(1).orEmpty(),
                      email = currentUser?.email ?: uiState.userProfile?.email.orEmpty(),
                      initialCountry = uiState.userProfile?.country.orEmpty(),
                      initialBusinessSystem = uiState.userProfile?.businessSystem.orEmpty(),
                      isSaving = isSavingOnboarding,
                      errorText = onboardingError,
                      onClearError = viewModel::clearOnboardingError,
                      onSubmit = viewModel::completeCountryOnboarding,
                      onSignOut = { viewModel.signOut(this@MainActivity) },
                    )
                  }
                  uiState.isPinLocked -> {
                    PinLockScreen(
                      userProfile = uiState.userProfile,
                      pinError = pinError,
                      lockoutSeconds = pinLockoutSeconds,
                      onUnlockWithPin = viewModel::unlockWithPin,
                      onClearPinError = viewModel::clearPinError,
                      onSignOut = { viewModel.signOut(this@MainActivity) },
                    )
                  }
                  else -> {
                    MainAppShell(
                      uiState = uiState,
                      appCheckTestStatus = appCheckTestStatus,
                      snackbarHostState = snackbarHostState,
                      viewModel = viewModel,
                      onSignOut = {
                        pendingRegistration = null
                        hasFreshInteractiveLogin = false
                        viewModel.signOut(this@MainActivity)
                      },
                    )
                  }
                }

                AnimatedVisibility(
                  visible = !minSplashElapsed || !profileReadyForSplash,
                  exit = fadeOut(animationSpec = tween(240)),
                ) {
                  SplashScreenContent()
                }
              }
            }
          }
        }
      }
    }
  }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun MainAppShell(
  uiState: MainUiState,
  appCheckTestStatus: String?,
  snackbarHostState: SnackbarHostState,
  viewModel: MainViewModel,
  onSignOut: () -> Unit,
) {
  val context = LocalContext.current
  val scope = rememberCoroutineScope()
  val navController = rememberNavController()
  val navBackStackEntry by navController.currentBackStackEntryAsState()
  val currentDestination = navBackStackEntry?.destination
  val aiState by viewModel.aiState.collectAsStateWithLifecycle()
  val focusProspectSearchSignal by viewModel.focusProspectSearchSignal.collectAsStateWithLifecycle()
  val openReportsSignal by viewModel.openReportsSignal.collectAsStateWithLifecycle()
  val dueCount = uiState.dashboardKpis.dueTodayOrOverdueCount

  val isSubScreen =
    currentDestination?.hasRoute(SettingsRoute::class) == true ||
      currentDestination?.hasRoute(DeveloperDiagnosticRoute::class) == true

  val firstDueClientName = remember(uiState.followUps) {
    val todayEnd = Formatters.endOfDayMillis()
    uiState.followUps
      .filter { !it.isDone && it.dueDate <= todayEnd }
      .minByOrNull { it.dueDate }
      ?.clientName
  }

  // Smart automation: trigger Android notification when follow-ups are due
  LaunchedEffect(dueCount, firstDueClientName) {
    if (dueCount > 0) {
      NotificationHelper.notifyDueFollowUps(
        context = context,
        dueCount = dueCount,
        firstClientName = firstDueClientName,
      )
    }
  }

  // Admin icon ONLY appears when server-backed Firestore profile grants ADMIN role
  val navItems =
    remember(dueCount, uiState.isAdminUser) {
      buildList {
        add(
          NavItem(
            label = "Accueil",
            route = DashboardRoute,
            selectedIcon = Icons.Filled.Dashboard,
            unselectedIcon = Icons.Outlined.Dashboard,
            testTag = "nav_dashboard",
          )
        )
        add(
          NavItem(
            label = "Prospects",
            route = MembersRoute,
            selectedIcon = Icons.Filled.Groups,
            unselectedIcon = Icons.Outlined.Groups,
            testTag = "nav_members",
          )
        )
        add(
          NavItem(
            label = "Ventes",
            route = SalesRoute,
            selectedIcon = Icons.Filled.ShoppingBag,
            unselectedIcon = Icons.Outlined.ShoppingBag,
            testTag = "nav_sales",
          )
        )
        add(
          NavItem(
            label = "Relances",
            route = FollowUpsRoute,
            selectedIcon = Icons.Filled.NotificationsActive,
            unselectedIcon = Icons.Outlined.NotificationsActive,
            testTag = "nav_followups",
            badgeCount = dueCount,
          )
        )
        add(
          NavItem(
            label = "IA",
            route = AiAssistantRoute(0),
            selectedIcon = Icons.Filled.AutoAwesome,
            unselectedIcon = Icons.Outlined.AutoAwesome,
            testTag = "nav_ai",
          )
        )
        if (uiState.isAdminUser) {
          add(
            NavItem(
              label = "Admin",
              route = AdminRoute,
              selectedIcon = Icons.Filled.AdminPanelSettings,
              unselectedIcon = Icons.Outlined.AdminPanelSettings,
              testTag = "nav_admin",
            )
          )
        }
      }
    }

  fun navigateTo(route: Any) {
    viewModel.recordUserActivity()
    navController.navigate(route) {
      popUpTo(navController.graph.findStartDestination().id) { saveState = true }
      launchSingleTop = true
      restoreState = true
    }
  }

  // If Admin role is revoked server-side while viewing AdminRoute, return to Dashboard
  LaunchedEffect(uiState.isAdminUser, currentDestination) {
    if (!uiState.isAdminUser && currentDestination?.hasRoute(AdminRoute::class) == true) {
      navigateTo(DashboardRoute)
    }
  }

  BoxWithConstraints(
    modifier =
      Modifier.fillMaxSize().pointerInput(Unit) {
        awaitEachGesture {
          awaitFirstDown(requireUnconsumed = false)
          viewModel.recordUserActivity()
        }
      }
  ) {
    val useRail = maxWidth >= 600.dp

    Scaffold(
      contentWindowInsets = WindowInsets.safeDrawing,
      snackbarHost = { SnackbarHost(snackbarHostState) },
      topBar = {
        if (!isSubScreen) {
          Surface(
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 2.dp,
            shadowElevation = 2.dp,
          ) {
            TopAppBar(
              colors =
                TopAppBarDefaults.topAppBarColors(
                  containerColor = Color.Transparent,
                  titleContentColor = MaterialTheme.colorScheme.onSurface,
                ),
              title = {
                Row(
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                  Image(
                    painter = painterResource(id = R.drawable.img_prospect_manager_logo),
                    contentDescription = "Logo Prospect Manager",
                    contentScale = ContentScale.Crop,
                    modifier =
                      Modifier.size(34.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .testTag("topbar_logo"),
                  )
                  Column {
                    Text(
                      text = "Prospect Manager",
                      style = MaterialTheme.typography.titleMedium,
                      fontWeight = FontWeight.Bold,
                      maxLines = 1,
                      overflow = TextOverflow.Ellipsis,
                    )
                    val subtitle =
                      uiState.settings.activeBusinessSystem.takeIf { it.isNotBlank() }
                        ?: uiState.userProfile?.country?.takeIf { it.isNotBlank() }
                        ?: "Multi-secteurs"
                    Text(
                      text = subtitle,
                      style = MaterialTheme.typography.labelSmall,
                      color = MaterialTheme.colorScheme.primary,
                      maxLines = 1,
                      overflow = TextOverflow.Ellipsis,
                    )
                  }
                }
              },
              actions = {
                if (!uiState.isOnline) {
                  StatusPill(
                    text = "Hors ligne",
                    containerColor = StatusWarning.copy(alpha = 0.16f),
                    contentColor = StatusWarning,
                    modifier = Modifier.padding(end = 4.dp).testTag("topbar_offline_badge"),
                  )
                } else if (uiState.isSyncingCloud) {
                  CircularProgressIndicator(
                    modifier = Modifier.padding(end = 8.dp).size(18.dp),
                    strokeWidth = 2.dp,
                  )
                }
                IconButton(
                  onClick = viewModel::cycleThemeMode,
                  modifier =
                    Modifier.minimumInteractiveComponentSize().testTag("topbar_theme_btn"),
                ) {
                  Icon(
                    imageVector =
                      when (uiState.settings.themeMode) {
                        ThemeMode.DARK -> Icons.Filled.LightMode
                        else -> Icons.Filled.DarkMode
                      },
                    contentDescription = "Changer le thème",
                  )
                }
                IconButton(
                  onClick = { navigateTo(SettingsRoute) },
                  modifier =
                    Modifier.minimumInteractiveComponentSize().testTag("topbar_settings_btn"),
                ) {
                  Icon(
                    imageVector = Icons.Filled.Settings,
                    contentDescription = "Paramètres",
                  )
                }
              },
            )
          }
        }
      },
      bottomBar = {
        if (!useRail && !isSubScreen) {
          Surface(
            shape = RoundedCornerShape(topStart = 22.dp, topEnd = 22.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 3.dp,
            shadowElevation = 8.dp,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.28f)),
          ) {
            NavigationBar(
              containerColor = Color.Transparent,
              windowInsets = WindowInsets.navigationBars,
            ) {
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
                    Text(
                      text = item.label,
                      maxLines = 1,
                      overflow = TextOverflow.Ellipsis,
                      style = MaterialTheme.typography.labelSmall,
                    )
                  },
                  modifier = Modifier.testTag(item.testTag),
                )
              }
            }
          }
        }
      },
    ) { innerPadding ->
      Row(modifier = Modifier.fillMaxSize().padding(innerPadding)) {
        if (useRail && !isSubScreen) {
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
          enterTransition = { fadeIn(animationSpec = tween(180)) },
          exitTransition = { fadeOut(animationSpec = tween(140)) },
          modifier = Modifier.weight(1f).fillMaxSize(),
        ) {
          composable<DashboardRoute> {
            DashboardScreen(
              uiState = uiState,
              onToggleTheme = viewModel::cycleThemeMode,
              onLock = viewModel::lockApp,
              onSignOut = onSignOut,
              onSyncCloudNow = viewModel::syncCloudNow,
              onRefreshEmailVerification = viewModel::refreshEmailVerification,
              onResendVerificationEmail = viewModel::resendVerificationEmail,
              onSendPasswordReset = viewModel::sendCurrentUserPasswordReset,
              onSetupOrChangePin = viewModel::setupOrChangePin,
              onDisablePin = viewModel::disablePin,
              onOpenAdmin = { navigateTo(AdminRoute) },
              onOpenSettings = { navigateTo(SettingsRoute) },
              onOpenFollowUps = { navigateTo(FollowUpsRoute) },
              onOpenSales = { navigateTo(SalesRoute) },
              onOpenAiAssistant = { navigateTo(AiAssistantRoute(initialTab = 0)) },
              onOpenReports = {
                viewModel.triggerOpenReports()
                navigateTo(AiAssistantRoute(initialTab = 1))
              },
              onMarkFollowUpDone = viewModel::markFollowUpDone,
              onSaveMember = viewModel::upsertMember,
              onAddInteraction = viewModel::addMemberInteraction,
              onSaveFollowUp = viewModel::upsertFollowUp,
              onOpenSearchProspects = {
                viewModel.triggerProspectSearchFocus()
                navigateTo(MembersRoute)
              },
              onSelectBusinessSystem = viewModel::selectActiveBusinessSystem,
              onNotifyMessage = { msg -> scope.launch { snackbarHostState.showSnackbar(msg) } },
            )
          }
          composable<MembersRoute> {
            MembersScreen(
              uiState = uiState,
              focusSearchSignal = focusProspectSearchSignal,
              onSaveMember = viewModel::upsertMember,
              onDeleteMember = viewModel::deleteMember,
              onConvertMemberToClient = viewModel::convertMemberToClient,
              onDeleteClient = viewModel::deleteClient,
              onMergeDuplicateMembers = viewModel::mergeDuplicateMembers,
              onAddInteraction = viewModel::addMemberInteraction,
              onDeleteInteraction = viewModel::deleteMemberInteraction,
              onExportMembersCsv = viewModel::exportMembersCsv,
              onImportMembersCsv = viewModel::importMembersCsv,
              onNotifyMessage = { msg -> scope.launch { snackbarHostState.showSnackbar(msg) } },
            )
          }
          composable<SalesRoute> {
            SalesScreen(
              uiState = uiState,
              onSaveSale = viewModel::saveSale,
              onConfirmSale = viewModel::confirmSale,
              onMarkSaleDelivered = viewModel::markSaleDelivered,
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
              onProposeInactiveFollowUp = viewModel::proposeFollowUpForInactiveProspect,
              onMarkDone = viewModel::markFollowUpDone,
              onDeleteFollowUp = viewModel::deleteFollowUp,
            )
          }
          composable<AiAssistantRoute> { backStackEntry ->
            val args = backStackEntry.toRoute<AiAssistantRoute>()
            AiAssistantScreen(
              uiState = uiState,
              aiState = aiState,
              initialTab = args.initialTab,
              openReportsSignal = openReportsSignal,
              onGenerateAi = viewModel::generateAiResponse,
              onCreateFollowUp = viewModel::upsertFollowUp,
              onNotifyMessage = { msg -> scope.launch { snackbarHostState.showSnackbar(msg) } },
            )
          }
          composable<AdminRoute> {
            AdminScreen(
              uiState = uiState,
              appCheckTestStatus = appCheckTestStatus,
              onSyncCloudNow = viewModel::syncCloudNow,
              onSaveSettings = viewModel::saveSettings,
              onSaveCountries = viewModel::saveCountries,
              onSavePacks = viewModel::savePacks,
              onSaveCategories = viewModel::saveCategories,
              onSaveTemplates = viewModel::saveTemplates,
              onToggleUserActive = viewModel::toggleUserAccountActive,
              onSetupOrChangePin = viewModel::setupOrChangePin,
              onDisablePin = viewModel::disablePin,
              onRefreshEmailVerification = viewModel::refreshEmailVerification,
              onResendVerificationEmail = viewModel::resendVerificationEmail,
              onSendPasswordReset = viewModel::sendCurrentUserPasswordReset,
              onTestAppCheckToken = viewModel::testAppCheckToken,
              onOpenDeveloperDiagnostic = { navigateTo(DeveloperDiagnosticRoute) },
              onExportBackupJson = viewModel::exportBackupJson,
              onImportBackupJson = viewModel::importBackupJson,
              onExportMembersCsv = viewModel::exportMembersCsv,
              onExportSalesCsv = viewModel::exportSalesCsv,
              onExportCommissionsCsv = viewModel::exportCommissionsCsv,
              onResetAllData = viewModel::resetAllData,
            )
          }
          composable<SettingsRoute> {
            SettingsScreen(
              uiState = uiState,
              securityCheckStatus = appCheckTestStatus,
              onBack = { navController.popBackStack() },
              onSyncNow = viewModel::syncCloudNow,
              onUpdateIdentity = viewModel::updateAccountIdentity,
              onAddBusinessSystem = viewModel::addBusinessSystem,
              onRenameBusinessSystem = viewModel::renameBusinessSystem,
              onDeleteBusinessSystem = viewModel::deleteBusinessSystem,
              onSelectBusinessSystem = viewModel::selectActiveBusinessSystem,
              onSetupOrChangePin = viewModel::setupOrChangePin,
              onDisablePin = viewModel::disablePin,
              onLockApp = viewModel::lockApp,
              onRefreshEmailVerification = viewModel::refreshEmailVerification,
              onResendVerificationEmail = viewModel::resendVerificationEmail,
              onSendPasswordReset = viewModel::sendCurrentUserPasswordReset,
              onCheckAccountSecurity = viewModel::testAppCheckToken,
              onOpenDeveloperDiagnostic = { navigateTo(DeveloperDiagnosticRoute) },
              onExportBackupJson = viewModel::exportBackupJson,
              onImportBackupJson = viewModel::importBackupJson,
              onExportMembersCsv = viewModel::exportMembersCsv,
              onExportSalesCsv = viewModel::exportSalesCsv,
              onOpenAdmin = { navigateTo(AdminRoute) },
              onSignOut = onSignOut,
              onNotifyMessage = { msg -> scope.launch { snackbarHostState.showSnackbar(msg) } },
            )
          }
          composable<DeveloperDiagnosticRoute> {
            DeveloperDiagnosticScreen(
              onBack = { navController.popBackStack() },
              onNotifyMessage = { msg -> scope.launch { snackbarHostState.showSnackbar(msg) } },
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
