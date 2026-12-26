package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AccountBalanceWallet
import androidx.compose.material.icons.outlined.Assessment
import androidx.compose.material.icons.outlined.PointOfSale
import androidx.compose.material.icons.outlined.RestaurantMenu
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.Assessment
import androidx.compose.material.icons.rounded.PointOfSale
import androidx.compose.material.icons.rounded.RestaurantMenu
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
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.auth.authStateFlow
import com.example.auth.signOutUser
import com.example.data.CapitalInventoryStore
import com.example.data.CapitalSummary
import com.example.data.KasirRepository
import com.example.ui.KasirViewModel
import com.example.ui.auth.AuthScreen
import com.example.ui.capital.ModalCapitalScreen
import com.example.ui.components.AppUpdateDialog
import com.example.ui.menu.MenuManagementScreen
import com.example.ui.pos.PosScreen
import com.example.ui.recap.RecapScreen
import com.example.ui.theme.KasirSebringTheme
import com.example.update.AppUpdater
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.launch

private enum class AppTab(
    val routeId: String,
    val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
) {
    KASIR("kasir", R.string.nav_kasir, Icons.Rounded.PointOfSale, Icons.Outlined.PointOfSale),
    REKAPAN("rekapan", R.string.nav_rekapan, Icons.Rounded.Assessment, Icons.Outlined.Assessment),
    MODAL("modal", R.string.nav_modal, Icons.Rounded.AccountBalanceWallet, Icons.Outlined.AccountBalanceWallet),
    MENU("menu", R.string.nav_menu, Icons.Rounded.RestaurantMenu, Icons.Outlined.RestaurantMenu)
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            KasirSebringTheme {
                AppNavigation()
            }
        }
    }
}

@Composable
private fun AppNavigation(auth: FirebaseAuth = Firebase.auth) {
    val context = LocalContext.current
    val appUpdater = remember(context) { AppUpdater(context) }
    val updateState by appUpdater.state.collectAsStateWithLifecycle()
    val lifecycleOwner = LocalLifecycleOwner.current

    LaunchedEffect(appUpdater) {
        appUpdater.checkForUpdate(manual = false)
    }

    DisposableEffect(lifecycleOwner, appUpdater) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                appUpdater.resumePendingInstallIfPermitted()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val currentUser by auth.authStateFlow()
        .collectAsStateWithLifecycle(initialValue = auth.currentUser)

    val user = currentUser
    if (user == null) {
        AuthScreen(onAuthSuccess = { })
    } else {
        key(user.uid) {
            AuthenticatedKasirApp(
                currentUserId = user.uid,
                userDisplayName = user.displayName,
                userEmail = user.email,
                appUpdater = appUpdater
            )
        }
    }

    AppUpdateDialog(
        state = updateState,
        onStartDownload = appUpdater::startDownload,
        onOpenSettings = appUpdater::openInstallPermissionSettings,
        onInstallNow = appUpdater::triggerInstallerFromState,
        onRetryCheck = { appUpdater.checkForUpdate(manual = true) },
        onDismiss = appUpdater::dismiss
    )
}

@Composable
private fun AuthenticatedKasirApp(
    currentUserId: String,
    userDisplayName: String?,
    userEmail: String?,
    appUpdater: AppUpdater
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    val viewModel: KasirViewModel = viewModel(
        key = currentUserId,
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY]) {
                    "APPLICATION_KEY missing from CreationExtras"
                }
                val databaseId = app.getString(R.string.firestore_database_id)
                val db = FirebaseFirestore.getInstance(databaseId)
                val capitalStore = CapitalInventoryStore(app, currentUserId)
                KasirViewModel(KasirRepository(db), currentUserId, capitalStore)
            }
        }
    )

    val menuState by viewModel.menuState.collectAsStateWithLifecycle()
    val transactionsState by viewModel.transactionsState.collectAsStateWithLifecycle()
    val expensesState by viewModel.expensesState.collectAsStateWithLifecycle()
    val cartQuantities by viewModel.cartQuantities.collectAsStateWithLifecycle()
    val cartSummary by viewModel.cartSummary.collectAsStateWithLifecycle()
    val todayRevenue by viewModel.todayRevenue.collectAsStateWithLifecycle()
    val selectedRecapPeriod by viewModel.selectedRecapPeriod.collectAsStateWithLifecycle()
    val recapSummary by viewModel.recapSummary.collectAsStateWithLifecycle()
    val capitalSummary by viewModel.capitalSummary.collectAsStateWithLifecycle()
    val isBusy by viewModel.isBusy.collectAsStateWithLifecycle()
    val completedTransaction by viewModel.completedTransaction.collectAsStateWithLifecycle()
    val feedbackMessage by viewModel.feedbackMessage.collectAsStateWithLifecycle()

    var currentTab by rememberSaveable { mutableStateOf(AppTab.KASIR) }
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(feedbackMessage) {
        val message = feedbackMessage
        if (message != null) {
            snackbarHostState.showSnackbar(message)
            viewModel.clearFeedback()
        }
    }

    // Back press on secondary tabs returns to Kasir tab
    BackHandler(enabled = currentTab != AppTab.KASIR) {
        currentTab = AppTab.KASIR
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useNavRail = maxWidth >= 600.dp

        if (useNavRail) {
            Scaffold(
                containerColor = MaterialTheme.colorScheme.background,
                contentWindowInsets = WindowInsets.safeDrawing,
                snackbarHost = { SnackbarHost(snackbarHostState) }
            ) { innerPadding ->
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                ) {
                    NavigationRail(
                        containerColor = MaterialTheme.colorScheme.surface,
                        modifier = Modifier.fillMaxHeight()
                    ) {
                        AppTab.entries.forEach { tab ->
                            val selected = currentTab == tab
                            NavigationRailItem(
                                selected = selected,
                                onClick = { currentTab = tab },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = stringResource(tab.labelRes)
                                    )
                                },
                                label = { Text(stringResource(tab.labelRes)) },
                                modifier = Modifier.testTag("nav_tab_${tab.routeId}")
                            )
                        }
                    }

                    Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
                        TabContent(
                            currentTab = currentTab,
                            menuState = menuState,
                            transactionsState = transactionsState,
                            expensesState = expensesState,
                            cartQuantities = cartQuantities,
                            cartSummary = cartSummary,
                            todayRevenue = todayRevenue,
                            selectedRecapPeriod = selectedRecapPeriod,
                            recapSummary = recapSummary,
                            capitalSummary = capitalSummary,
                            isBusy = isBusy,
                            completedTransaction = completedTransaction,
                            userDisplayName = userDisplayName,
                            userEmail = userEmail,
                            viewModel = viewModel,
                            onNavigateToMenu = { currentTab = AppTab.MENU },
                            onSignOut = {
                                signOutUser(credentialManager = credentialManager, scope = scope)
                            },
                            onCheckUpdate = {
                                appUpdater.checkForUpdate(manual = true) { currentName ->
                                    scope.launch {
                                        snackbarHostState.showSnackbar(
                                            context.getString(R.string.update_up_to_date, currentName)
                                        )
                                    }
                                }
                            }
                        )
                    }
                }
            }
        } else {
            Scaffold(
                containerColor = MaterialTheme.colorScheme.background,
                contentWindowInsets = WindowInsets.safeDrawing,
                snackbarHost = { SnackbarHost(snackbarHostState) },
                bottomBar = {
                    NavigationBar(containerColor = MaterialTheme.colorScheme.surface) {
                        AppTab.entries.forEach { tab ->
                            val selected = currentTab == tab
                            NavigationBarItem(
                                selected = selected,
                                onClick = { currentTab = tab },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = stringResource(tab.labelRes)
                                    )
                                },
                                label = { Text(stringResource(tab.labelRes)) },
                                modifier = Modifier.testTag("nav_tab_${tab.routeId}")
                            )
                        }
                    }
                }
            ) { innerPadding ->
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                ) {
                    TabContent(
                        currentTab = currentTab,
                        menuState = menuState,
                        transactionsState = transactionsState,
                        expensesState = expensesState,
                        cartQuantities = cartQuantities,
                        cartSummary = cartSummary,
                        todayRevenue = todayRevenue,
                        selectedRecapPeriod = selectedRecapPeriod,
                        recapSummary = recapSummary,
                        capitalSummary = capitalSummary,
                        isBusy = isBusy,
                        completedTransaction = completedTransaction,
                        userDisplayName = userDisplayName,
                        userEmail = userEmail,
                        viewModel = viewModel,
                        onNavigateToMenu = { currentTab = AppTab.MENU },
                        onSignOut = {
                            signOutUser(credentialManager = credentialManager, scope = scope)
                        },
                        onCheckUpdate = {
                            appUpdater.checkForUpdate(manual = true) { currentName ->
                                scope.launch {
                                    snackbarHostState.showSnackbar(
                                        context.getString(R.string.update_up_to_date, currentName)
                                    )
                                }
                            }
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun TabContent(
    currentTab: AppTab,
    menuState: com.example.data.UiState<List<com.example.data.MenuItem>>,
    transactionsState: com.example.data.UiState<List<com.example.data.SaleTransaction>>,
    expensesState: com.example.data.UiState<List<com.example.data.Expense>>,
    cartQuantities: Map<String, Int>,
    cartSummary: com.example.ui.CartSummary,
    todayRevenue: Long,
    selectedRecapPeriod: com.example.ui.RecapPeriod,
    recapSummary: com.example.ui.RecapSummary,
    capitalSummary: CapitalSummary,
    isBusy: Boolean,
    completedTransaction: com.example.data.SaleTransaction?,
    userDisplayName: String?,
    userEmail: String?,
    viewModel: KasirViewModel,
    onNavigateToMenu: () -> Unit,
    onSignOut: () -> Unit,
    onCheckUpdate: () -> Unit
) {
    when (currentTab) {
        AppTab.KASIR -> PosScreen(
            menuState = menuState,
            cartQuantities = cartQuantities,
            cartSummary = cartSummary,
            todayRevenue = todayRevenue,
            isBusy = isBusy,
            completedTransaction = completedTransaction,
            onAddToCart = viewModel::addToCart,
            onDecrementFromCart = viewModel::decrementFromCart,
            onClearCart = viewModel::clearCart,
            onSubmitSale = viewModel::submitSale,
            onDismissCompleted = viewModel::dismissCompletedTransaction,
            onSeedStarterMenu = viewModel::seedStarterMenu,
            onNavigateToMenuTab = onNavigateToMenu
        )

        AppTab.REKAPAN -> RecapScreen(
            transactionsState = transactionsState,
            expensesState = expensesState,
            selectedPeriod = selectedRecapPeriod,
            recapSummary = recapSummary,
            isBusy = isBusy,
            onSelectPeriod = viewModel::selectRecapPeriod,
            onNavigatePeriod = viewModel::navigatePeriod,
            onResetPeriod = viewModel::resetPeriodToCurrent,
            onDeleteTransaction = viewModel::deleteTransaction,
            onSaveExpense = viewModel::saveExpense,
            onDeleteExpense = viewModel::deleteExpense
        )

        AppTab.MODAL -> ModalCapitalScreen(
            capitalSummary = capitalSummary,
            menuState = menuState,
            onSaveStockItem = viewModel::saveStockItem,
            onAdjustStock = viewModel::adjustStock,
            onDeleteStockItem = viewModel::deleteStockItem,
            onSetExternalCash = viewModel::setExternalCashOnHand,
            onAdjustExternalCash = viewModel::adjustExternalCashOnHand
        )

        AppTab.MENU -> MenuManagementScreen(
            menuState = menuState,
            userDisplayName = userDisplayName,
            userEmail = userEmail,
            isBusy = isBusy,
            onSaveMenuItem = viewModel::saveMenuItem,
            onToggleAvailability = viewModel::toggleMenuAvailability,
            onDeleteMenuItem = viewModel::deleteMenuItem,
            onSeedStarterMenu = viewModel::seedStarterMenu,
            onSignOut = onSignOut,
            onCheckUpdate = onCheckUpdate
        )
    }
}
