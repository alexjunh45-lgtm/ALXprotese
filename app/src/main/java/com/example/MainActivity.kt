package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AccountCircle
import androidx.compose.material.icons.outlined.AttachMoney
import androidx.compose.material.icons.outlined.BarChart
import androidx.compose.material.icons.outlined.Dashboard
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.People
import androidx.compose.material.icons.outlined.ReceiptLong
import androidx.compose.material.icons.rounded.AttachMoney
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.Dashboard
import androidx.compose.material.icons.rounded.People
import androidx.compose.material.icons.rounded.ReceiptLong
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
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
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
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.auth.signOutUser
import com.example.data.AppTab
import com.example.data.LabOrder
import com.example.data.LabRepository
import com.example.data.OrderStatus
import com.example.data.ProductionStage
import com.example.data.UiState
import com.example.ui.components.LabBrandLogo
import com.example.ui.screens.AlertsSheet
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.ClientsScreen
import com.example.ui.screens.DashboardScreen
import com.example.ui.screens.FinanceScreen
import com.example.ui.screens.OrderDetailSheet
import com.example.ui.screens.OrderFormSheet
import com.example.ui.screens.OrdersScreen
import com.example.ui.screens.ProfileSettingsSheet
import com.example.ui.screens.ReportsScreen
import com.example.ui.theme.LabProteseTheme
import com.example.viewmodel.LabViewModel
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            LabProteseTheme {
                AppContent()
            }
        }
    }
}

@Composable
fun AppContent() {
    var currentUser by remember { mutableStateOf(Firebase.auth.currentUser) }
    DisposableEffect(Unit) {
        val listener = FirebaseAuth.AuthStateListener { auth ->
            currentUser = auth.currentUser
        }
        Firebase.auth.addAuthStateListener(listener)
        onDispose { Firebase.auth.removeAuthStateListener(listener) }
    }

    val user = currentUser
    if (user == null) {
        AuthScreen(onAuthSuccess = { currentUser = Firebase.auth.currentUser })
    } else {
        key(user.uid) {
            val viewModel: LabViewModel = viewModel(
                key = user.uid,
                factory = viewModelFactory {
                    initializer {
                        val app = checkNotNull(this[APPLICATION_KEY])
                        val dbId = app.getString(R.string.firestore_database_id)
                        val db = FirebaseFirestore.getInstance(dbId)
                        LabViewModel(
                            repository = LabRepository(db),
                            currentUserId = user.uid,
                            initialDisplayName = user.displayName.orEmpty().ifBlank { "Técnico" },
                            initialEmail = user.email.orEmpty(),
                        )
                    }
                },
            )
            MainLabShell(
                viewModel = viewModel,
                fallbackDisplayName = user.displayName.orEmpty().ifBlank { "Técnico" },
                fallbackEmail = user.email.orEmpty(),
            )
        }
    }
}

private data class NavItem(
    val tab: AppTab,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
)

private val navItems = listOf(
    NavItem(AppTab.DASHBOARD, Icons.Rounded.Dashboard, Icons.Outlined.Dashboard),
    NavItem(AppTab.ORDERS, Icons.Rounded.ReceiptLong, Icons.Outlined.ReceiptLong),
    NavItem(AppTab.CLIENTS, Icons.Rounded.People, Icons.Outlined.People),
    NavItem(AppTab.FINANCE, Icons.Rounded.AttachMoney, Icons.Outlined.AttachMoney),
    NavItem(AppTab.REPORTS, Icons.Rounded.BarChart, Icons.Outlined.BarChart),
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun MainLabShell(
    viewModel: LabViewModel,
    fallbackDisplayName: String,
    fallbackEmail: String,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }

    val profileState by viewModel.profileState.collectAsStateWithLifecycle()
    val clientsState by viewModel.clientsState.collectAsStateWithLifecycle()
    val ordersState by viewModel.ordersState.collectAsStateWithLifecycle()
    val scheduleState by viewModel.scheduleState.collectAsStateWithLifecycle()
    val expensesState by viewModel.expensesState.collectAsStateWithLifecycle()
    val period by viewModel.selectedPeriod.collectAsStateWithLifecycle()
    val scheduleWeekStart by viewModel.scheduleWeekStartIso.collectAsStateWithLifecycle()
    val metrics by viewModel.metrics.collectAsStateWithLifecycle()

    val profile = (profileState as? UiState.Success)?.data
    val clients = (clientsState as? UiState.Success)?.data.orEmpty()
    val orders = (ordersState as? UiState.Success)?.data.orEmpty()
    val scheduleEntries = (scheduleState as? UiState.Success)?.data.orEmpty()
    val expenses = (expensesState as? UiState.Success)?.data.orEmpty()

    val labName = profile?.labName?.ifBlank { "LabPrótese" } ?: "LabPrótese"
    val greetingName = profile?.displayName?.ifBlank { fallbackDisplayName } ?: fallbackDisplayName

    var currentTab by remember { mutableStateOf(AppTab.DASHBOARD) }
    var showAlerts by remember { mutableStateOf(false) }
    var showSettings by remember { mutableStateOf(false) }
    var activeOrderDetailId by remember { mutableStateOf<String?>(null) }
    var showOrderForm by remember { mutableStateOf(false) }
    var editingOrder by remember { mutableStateOf<LabOrder?>(null) }

    val activeOrderDetail = remember(activeOrderDetailId, orders) {
        activeOrderDetailId?.let { id -> orders.firstOrNull { it.id == id } }
    }

    LaunchedEffect(Unit) {
        viewModel.messages.collect { msg ->
            snackbarHostState.showSnackbar(msg)
        }
    }

    val errorBanner = listOfNotNull(
        (ordersState as? UiState.Error)?.message,
        (clientsState as? UiState.Error)?.message,
        (expensesState as? UiState.Error)?.message,
    ).firstOrNull()

    BackHandler(enabled = currentTab != AppTab.DASHBOARD) {
        currentTab = AppTab.DASHBOARD
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 600.dp

        Scaffold(
            contentWindowInsets = WindowInsets.safeDrawing,
            snackbarHost = { SnackbarHost(snackbarHostState) },
            topBar = {
                TopAppBar(
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.surface,
                        titleContentColor = MaterialTheme.colorScheme.onSurface,
                    ),
                    title = {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            LabBrandLogo(size = 34.dp)
                            Spacer(Modifier.width(10.dp))
                            Text(
                                text = labName,
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                    },
                    actions = {
                        IconButton(
                            onClick = { showAlerts = true },
                            modifier = Modifier.testTag("open_alerts_button"),
                        ) {
                            BadgedBox(
                                badge = {
                                    if (metrics.alerts.isNotEmpty()) {
                                        Badge { Text(metrics.alerts.size.coerceAtMost(99).toString()) }
                                    }
                                }
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Notifications,
                                    contentDescription = stringResource(R.string.cd_alerts),
                                )
                            }
                        }
                        IconButton(
                            onClick = { showSettings = true },
                            modifier = Modifier.testTag("open_settings_button"),
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.AccountCircle,
                                contentDescription = stringResource(R.string.cd_settings),
                            )
                        }
                    },
                )
            },
            bottomBar = {
                if (!useRail) {
                    NavigationBar(containerColor = MaterialTheme.colorScheme.surface) {
                        navItems.forEach { item ->
                            val selected = currentTab == item.tab
                            NavigationBarItem(
                                selected = selected,
                                onClick = { currentTab = item.tab },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) item.selectedIcon else item.unselectedIcon,
                                        contentDescription = item.tab.label,
                                    )
                                },
                                label = { Text(item.tab.label) },
                                modifier = Modifier.testTag("nav_${item.tab.name.lowercase()}"),
                            )
                        }
                    }
                }
            },
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
            ) {
                if (useRail) {
                    NavigationRail(
                        containerColor = MaterialTheme.colorScheme.surface,
                        modifier = Modifier.fillMaxHeight(),
                    ) {
                        navItems.forEach { item ->
                            val selected = currentTab == item.tab
                            NavigationRailItem(
                                selected = selected,
                                onClick = { currentTab = item.tab },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) item.selectedIcon else item.unselectedIcon,
                                        contentDescription = item.tab.label,
                                    )
                                },
                                label = { Text(item.tab.label) },
                            )
                        }
                    }
                }

                Column(modifier = Modifier.weight(1f).fillMaxHeight()) {
                    if (errorBanner != null) {
                        Surface(
                            color = MaterialTheme.colorScheme.errorContainer,
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp),
                            shape = MaterialTheme.shapes.small,
                        ) {
                            Text(
                                text = errorBanner,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onErrorContainer,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                            )
                        }
                    }

                    val initialLoading = ordersState is UiState.Loading && clientsState is UiState.Loading
                    if (initialLoading) {
                        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                CircularProgressIndicator()
                                Text("Carregando seus dados...", style = MaterialTheme.typography.bodySmall)
                            }
                        }
                    } else {
                        Box(
                            modifier = Modifier.fillMaxSize(),
                            contentAlignment = Alignment.TopCenter,
                        ) {
                            Box(modifier = Modifier.widthIn(max = 980.dp).fillMaxSize()) {
                                AnimatedContent(
                                    targetState = currentTab,
                                    transitionSpec = {
                                        fadeIn(animationSpec = tween(200)) togetherWith fadeOut(animationSpec = tween(150))
                                    },
                                    label = "tab_switch",
                                ) { tab ->
                                    when (tab) {
                                        AppTab.DASHBOARD -> DashboardScreen(
                                            greetingName = greetingName,
                                            period = period,
                                            metrics = metrics,
                                            scheduleEntries = scheduleEntries,
                                            scheduleWeekStartIso = scheduleWeekStart,
                                            onPeriodSelected = viewModel::setPeriod,
                                            onShiftWeek = viewModel::shiftScheduleWeek,
                                            onSaveScheduleEntry = { name, dateIso, minutes, notes ->
                                                viewModel.saveScheduleEntry(name, dateIso, minutes, notes)
                                            },
                                            onNavigateTab = { currentTab = it },
                                            onOpenOrder = { activeOrderDetailId = it.id },
                                            onNewOrder = {
                                                editingOrder = null
                                                showOrderForm = true
                                            },
                                        )

                                        AppTab.ORDERS -> OrdersScreen(
                                            orders = orders,
                                            clients = clients,
                                            labName = labName,
                                            defaultCollaborator = greetingName,
                                            onNewOrder = {
                                                editingOrder = null
                                                showOrderForm = true
                                            },
                                            onOpenOrder = { activeOrderDetailId = it.id },
                                            onBatchUpdate = { ids, status, paid, msg ->
                                                viewModel.batchUpdateOrders(ids, status, null, paid, msg)
                                            },
                                        )

                                        AppTab.CLIENTS -> ClientsScreen(
                                            clients = clients,
                                            orders = orders,
                                            onSaveClient = { viewModel.saveClient(it) },
                                            onDeleteClient = { viewModel.deleteClient(it) },
                                        )

                                        AppTab.FINANCE -> FinanceScreen(
                                            orders = orders,
                                            expenses = expenses,
                                            metrics = metrics,
                                            onMarkOrderPaid = { order, paid ->
                                                val updatedStatus = when {
                                                    paid -> OrderStatus.FATURADO
                                                    order.statusEnum == OrderStatus.FATURADO -> OrderStatus.CONCLUIDO
                                                    else -> order.statusEnum
                                                }
                                                viewModel.batchUpdateOrders(
                                                    orderIds = listOf(order.id),
                                                    newStatus = updatedStatus,
                                                    paid = paid,
                                                    successMsg = if (paid) "Recebimento registrado." else "Pagamento estornado.",
                                                )
                                            },
                                            onSaveExpense = { viewModel.saveExpense(it) },
                                            onToggleExpensePaid = { id, paid -> viewModel.toggleExpensePaid(id, paid) },
                                            onDeleteExpense = { viewModel.deleteExpense(it) },
                                            onOpenOrder = { activeOrderDetailId = it.id },
                                        )

                                        AppTab.REPORTS -> ReportsScreen(
                                            labName = labName,
                                            dailyGoalMinutes = profile?.dailyGoalMinutes ?: 480L,
                                            commissionPercent = profile?.commissionPercent ?: 0L,
                                            orders = orders,
                                            metrics = metrics,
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

    if (showAlerts) {
        AlertsSheet(
            labName = labName,
            alerts = metrics.alerts,
            onNavigate = { currentTab = it },
            onDismiss = { showAlerts = false },
        )
    }

    if (showSettings) {
        ProfileSettingsSheet(
            profile = profile,
            fallbackEmail = fallbackEmail,
            onSave = { name, newLab, goalMins, comm ->
                viewModel.updateProfile(name, newLab, goalMins, comm) {
                    showSettings = false
                }
            },
            onSignOut = {
                showSettings = false
                signOutUser(CredentialManager.create(context.applicationContext), scope)
            },
            onDismiss = { showSettings = false },
        )
    }

    activeOrderDetail?.let { order ->
        OrderDetailSheet(
            order = order,
            labName = labName,
            onEdit = {
                editingOrder = order
                activeOrderDetailId = null
                showOrderForm = true
            },
            onDelete = {
                activeOrderDetailId = null
                viewModel.deleteOrder(order.id)
            },
            onUpdateStage = { stage: ProductionStage ->
                val inferredStatus = when (stage) {
                    ProductionStage.RECEBIDO -> OrderStatus.ABERTO
                    ProductionStage.ENTREGUE -> if (order.paid) OrderStatus.FATURADO else OrderStatus.CONCLUIDO
                    ProductionStage.PRONTO -> OrderStatus.CONCLUIDO
                    else -> OrderStatus.EM_PRODUCAO
                }
                viewModel.batchUpdateOrders(
                    orderIds = listOf(order.id),
                    newStatus = inferredStatus,
                    newStage = stage,
                    successMsg = "Etapa atualizada para ${stage.label}.",
                )
            },
            onUpdateStatusAndPaid = { status, paid ->
                viewModel.batchUpdateOrders(
                    orderIds = listOf(order.id),
                    newStatus = status,
                    paid = paid,
                    successMsg = "Pedido atualizado.",
                )
            },
            onDismiss = { activeOrderDetailId = null },
        )
    }

    if (showOrderForm) {
        OrderFormSheet(
            existingOrder = editingOrder,
            suggestedFicha = viewModel.nextSuggestedFicha(),
            clients = clients,
            defaultCollaborator = greetingName,
            onSave = { order, isAutoSeq ->
                viewModel.saveOrder(order, isAutoSeq) {
                    showOrderForm = false
                }
            },
            onDismiss = { showOrderForm = false },
        )
    }
}
