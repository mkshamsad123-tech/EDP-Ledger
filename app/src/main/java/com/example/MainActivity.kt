package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.outlined.Dashboard
import androidx.compose.material.icons.outlined.FactCheck
import androidx.compose.material.icons.outlined.Gavel
import androidx.compose.material.icons.outlined.Inventory2
import androidx.compose.material.icons.outlined.LocalShipping
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Dashboard
import androidx.compose.material.icons.rounded.FactCheck
import androidx.compose.material.icons.rounded.Gavel
import androidx.compose.material.icons.rounded.Inventory2
import androidx.compose.material.icons.rounded.LocalShipping
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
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
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.data.LedgerRepository
import com.example.ui.AuthHoldingDemandScreen
import com.example.ui.AuthScreen
import com.example.ui.CondemnationBoardScreen
import com.example.ui.EdpDistributionScreen
import com.example.ui.LedgerDashboardData
import com.example.ui.LedgerViewModel
import com.example.ui.OverviewScreen
import com.example.ui.StorekeeperScreen
import com.example.ui.UiState
import com.example.ui.authStateFlow
import com.example.ui.signOutUser
import com.example.ui.theme.EdpLedgerTheme
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore

const val ROUTE_OVERVIEW = "overview"
const val ROUTE_STOREKEEPER = "storekeeper"
const val ROUTE_EDP = "edp_distribution"
const val ROUTE_AUTH_HOLDING = "auth_holding"
const val ROUTE_CONDEMNATION = "condemnation_board"

private data class LedgerNavItem(
    val route: String,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
)

private val ledgerNavItems = listOf(
    LedgerNavItem(ROUTE_OVERVIEW, "Overview", Icons.Rounded.Dashboard, Icons.Outlined.Dashboard),
    LedgerNavItem(ROUTE_STOREKEEPER, "Store", Icons.Rounded.Inventory2, Icons.Outlined.Inventory2),
    LedgerNavItem(ROUTE_EDP, "EDP", Icons.Rounded.LocalShipping, Icons.Outlined.LocalShipping),
    LedgerNavItem(ROUTE_AUTH_HOLDING, "Demand", Icons.Rounded.FactCheck, Icons.Outlined.FactCheck),
    LedgerNavItem(ROUTE_CONDEMNATION, "Board", Icons.Rounded.Gavel, Icons.Outlined.Gavel)
)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            EdpLedgerTheme {
                AppNavigation()
            }
        }
    }
}

@Composable
fun AppNavigation(auth: FirebaseAuth = Firebase.auth) {
    val currentUser by auth.authStateFlow().collectAsStateWithLifecycle(initialValue = auth.currentUser)
    val user = currentUser
    if (user == null) {
        AuthScreen(onAuthSuccess = {})
    } else {
        key(user.uid) {
            LedgerMainShell(user = user)
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun LedgerMainShell(user: FirebaseUser) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    val viewModel: LedgerViewModel = viewModel(
        key = user.uid,
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY]) {
                    "APPLICATION_KEY missing from CreationExtras"
                }
                val databaseId = app.getString(R.string.firestore_database_id)
                val db = FirebaseFirestore.getInstance(databaseId)
                LedgerViewModel(LedgerRepository(db), user.uid)
            }
        }
    )

    val dashboardState by viewModel.dashboardState.collectAsStateWithLifecycle()
    val activeRole by viewModel.activeRole.collectAsStateWithLifecycle()
    val isSubmitting by viewModel.isSubmitting.collectAsStateWithLifecycle()
    val feedbackMessage by viewModel.feedbackMessage.collectAsStateWithLifecycle()
    val errorMessage by viewModel.errorMessage.collectAsStateWithLifecycle()

    val snackbarHostState = remember { SnackbarHostState() }
    LaunchedEffect(feedbackMessage, errorMessage) {
        val msg = errorMessage ?: feedbackMessage
        if (!msg.isNullOrBlank()) {
            snackbarHostState.showSnackbar(msg)
            viewModel.clearMessages()
        }
    }

    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route ?: ROUTE_OVERVIEW
    var menuExpanded by remember { mutableStateOf(false) }

    fun navigateToTab(route: String) {
        navController.navigate(route) {
            popUpTo(navController.graph.findStartDestination().id) {
                saveState = true
            }
            launchSingleTop = true
            restoreState = true
        }
    }

    val pendingAckCount = (dashboardState as? UiState.Success)?.data?.metrics?.pendingEdpAckCount ?: 0

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useNavigationRail = maxWidth >= 680.dp

        Scaffold(
            contentWindowInsets = WindowInsets.safeDrawing,
            snackbarHost = { SnackbarHost(snackbarHostState) },
            topBar = {
                TopAppBar(
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.surface,
                        titleContentColor = MaterialTheme.colorScheme.onSurface
                    ),
                    title = {
                        Column {
                            Text(
                                text = "EDP Ledger",
                                style = MaterialTheme.typography.titleLarge,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "${activeRole.label} • ${user.email ?: user.displayName ?: "Authenticated"}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    },
                    actions = {
                        Box {
                            IconButton(
                                onClick = { menuExpanded = true },
                                modifier = Modifier.testTag("top_menu_button")
                            ) {
                                Icon(Icons.Rounded.MoreVert, contentDescription = "Ledger Options")
                            }
                            DropdownMenu(
                                expanded = menuExpanded,
                                onDismissRequest = { menuExpanded = false }
                            ) {
                                DropdownMenuItem(
                                    text = { Text("Load Sample Ledger") },
                                    leadingIcon = { Icon(Icons.Rounded.AutoAwesome, contentDescription = null) },
                                    onClick = {
                                        menuExpanded = false
                                        viewModel.seedSampleLedger()
                                    }
                                )
                                DropdownMenuItem(
                                    text = { Text("Sign Out") },
                                    leadingIcon = { Icon(Icons.AutoMirrored.Rounded.Logout, contentDescription = null) },
                                    onClick = {
                                        menuExpanded = false
                                        signOutUser(credentialManager, scope)
                                    }
                                )
                            }
                        }
                    }
                )
            },
            bottomBar = {
                if (!useNavigationRail) {
                    NavigationBar(
                        windowInsets = WindowInsets.navigationBars,
                        containerColor = MaterialTheme.colorScheme.surface
                    ) {
                        ledgerNavItems.forEach { item ->
                            val selected = currentRoute == item.route
                            NavigationBarItem(
                                selected = selected,
                                onClick = { navigateToTab(item.route) },
                                modifier = Modifier.testTag("nav_${item.route}"),
                                icon = {
                                    if (item.route == ROUTE_EDP && pendingAckCount > 0) {
                                        BadgedBox(badge = { Badge { Text("$pendingAckCount") } }) {
                                            Icon(
                                                imageVector = if (selected) item.selectedIcon else item.unselectedIcon,
                                                contentDescription = item.label
                                            )
                                        }
                                    } else {
                                        Icon(
                                            imageVector = if (selected) item.selectedIcon else item.unselectedIcon,
                                            contentDescription = item.label
                                        )
                                    }
                                },
                                label = {
                                    Text(
                                        text = item.label,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (useNavigationRail) {
                    NavigationRail(
                        modifier = Modifier
                            .fillMaxHeight()
                            .windowInsetsPadding(WindowInsets.navigationBars)
                    ) {
                        ledgerNavItems.forEach { item ->
                            val selected = currentRoute == item.route
                            NavigationRailItem(
                                selected = selected,
                                onClick = { navigateToTab(item.route) },
                                icon = {
                                    if (item.route == ROUTE_EDP && pendingAckCount > 0) {
                                        BadgedBox(badge = { Badge { Text("$pendingAckCount") } }) {
                                            Icon(
                                                imageVector = if (selected) item.selectedIcon else item.unselectedIcon,
                                                contentDescription = item.label
                                            )
                                        }
                                    } else {
                                        Icon(
                                            imageVector = if (selected) item.selectedIcon else item.unselectedIcon,
                                            contentDescription = item.label
                                        )
                                    }
                                },
                                label = { Text(item.label) }
                            )
                        }
                    }
                }

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight(),
                    contentAlignment = Alignment.TopCenter
                ) {
                    Box(modifier = Modifier.widthIn(max = 840.dp).fillMaxSize()) {
                        when (val state = dashboardState) {
                            is UiState.Loading -> {
                                Column(
                                    modifier = Modifier.fillMaxSize(),
                                    verticalArrangement = Arrangement.Center,
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    CircularProgressIndicator(modifier = Modifier.size(40.dp))
                                    Spacer(Modifier.height(12.dp))
                                    Text(
                                        text = "Syncing Storekeeper & EDP Ledger...",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            is UiState.Error -> {
                                Box(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .padding(24.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Surface(
                                        color = MaterialTheme.colorScheme.errorContainer,
                                        shape = MaterialTheme.shapes.medium,
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Text(
                                            text = "Ledger sync error: ${state.message}",
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = MaterialTheme.colorScheme.onErrorContainer,
                                            modifier = Modifier.padding(16.dp)
                                        )
                                    }
                                }
                            }
                            is UiState.Success<LedgerDashboardData> -> {
                                val data = state.data
                                NavHost(
                                    navController = navController,
                                    startDestination = ROUTE_OVERVIEW
                                ) {
                                    composable(ROUTE_OVERVIEW) {
                                        OverviewScreen(
                                            data = data,
                                            activeRole = activeRole,
                                            onRoleSelected = viewModel::switchRole,
                                            onNavigateToStorekeeper = { navigateToTab(ROUTE_STOREKEEPER) },
                                            onNavigateToEdp = { navigateToTab(ROUTE_EDP) },
                                            onNavigateToDemand = { navigateToTab(ROUTE_AUTH_HOLDING) },
                                            onNavigateToCondemnation = { navigateToTab(ROUTE_CONDEMNATION) },
                                            onAcknowledgeMovement = { mov ->
                                                viewModel.acknowledgeEdpReceipt(mov, "Verified & received by Incharge EDP")
                                            },
                                            onSeedSampleLedger = viewModel::seedSampleLedger
                                        )
                                    }
                                    composable(ROUTE_STOREKEEPER) {
                                        StorekeeperScreen(
                                            data = data,
                                            isSubmitting = isSubmitting,
                                            onRegisterAsset = viewModel::registerStoreAsset,
                                            onUpdateAsset = viewModel::updateStoreAssetDetails,
                                            onIssueToEdp = viewModel::issueToEdp,
                                            onSendToCondemnation = { asset, qty, reason, refNo ->
                                                viewModel.submitToCondemnationBoard(
                                                    asset = asset,
                                                    sourceCustodian = "Storekeeper",
                                                    quantity = qty,
                                                    reportedBy = activeRole,
                                                    reason = reason,
                                                    boardRefNo = refNo
                                                )
                                            },
                                            onSeedSampleLedger = viewModel::seedSampleLedger
                                        )
                                    }
                                    composable(ROUTE_EDP) {
                                        EdpDistributionScreen(
                                            data = data,
                                            isSubmitting = isSubmitting,
                                            onAcknowledgeReceipt = viewModel::acknowledgeEdpReceipt,
                                            onDistributeToSection = viewModel::distributeToSection,
                                            onReturnToEdp = viewModel::returnFromSectionToEdp,
                                            onCondemnFromEdp = { asset, source, qty, reason, refNo ->
                                                viewModel.submitToCondemnationBoard(
                                                    asset = asset,
                                                    sourceCustodian = source,
                                                    quantity = qty,
                                                    reportedBy = activeRole,
                                                    reason = reason,
                                                    boardRefNo = refNo
                                                )
                                            },
                                            onNavigateToStorekeeper = { navigateToTab(ROUTE_STOREKEEPER) }
                                        )
                                    }
                                    composable(ROUTE_AUTH_HOLDING) {
                                        AuthHoldingDemandScreen(
                                            data = data,
                                            isSubmitting = isSubmitting,
                                            onSaveAuthorisation = viewModel::saveAuthorisationRecord,
                                            onDeleteAuthorisation = viewModel::deleteAuthorisationRecord
                                        )
                                    }
                                    composable(ROUTE_CONDEMNATION) {
                                        CondemnationBoardScreen(
                                            data = data,
                                            activeRole = activeRole,
                                            isSubmitting = isSubmitting,
                                            onProposeCondemnation = viewModel::submitToCondemnationBoard,
                                            onUpdateBoardProceeding = viewModel::updateCondemnationBoard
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
