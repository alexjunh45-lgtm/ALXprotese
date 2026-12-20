package com.example.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.AlertSeverity
import com.example.data.AppTab
import com.example.data.ClientAbcRow
import com.example.data.DashboardPeriod
import com.example.data.LabAlert
import com.example.data.LabClient
import com.example.data.LabExpense
import com.example.data.LabFormatters
import com.example.data.LabOrder
import com.example.data.LabRepository
import com.example.data.OrderStatus
import com.example.data.ProductionStage
import com.example.data.ScheduleEntry
import com.example.data.UiState
import com.example.data.UserProfile
import com.example.data.WeeklyBarPoint
import com.example.data.userFriendlyFirestoreMessage
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class DashboardMetrics(
    val completedCount: Int = 0,
    val openCount: Int = 0,
    val overdueCount: Int = 0,
    val receivedCents: Long = 0L,
    val receivableCents: Long = 0L,
    val payablesOpenCents: Long = 0L,
    val payablesPaidCents: Long = 0L,
    val todayDeliveries: List<LabOrder> = emptyList(),
    val weeklyComparison: List<WeeklyBarPoint> = emptyList(),
    val abcCurve: List<ClientAbcRow> = emptyList(),
    val alerts: List<LabAlert> = emptyList(),
    val totalWeekMinutes: Long = 0L,
    val estimatedCommissionCents: Long = 0L,
)

class LabViewModel(
    private val repository: LabRepository,
    val currentUserId: String,
    initialDisplayName: String,
    initialEmail: String,
) : ViewModel() {

    private val _selectedPeriod = MutableStateFlow(DashboardPeriod.CURRENT_MONTH)
    val selectedPeriod: StateFlow<DashboardPeriod> = _selectedPeriod.asStateFlow()

    private val _scheduleWeekStartIso = MutableStateFlow(LabFormatters.currentWeekStartIso())
    val scheduleWeekStartIso: StateFlow<String> = _scheduleWeekStartIso.asStateFlow()

    private val _messages = MutableSharedFlow<String>(extraBufferCapacity = 4)
    val messages = _messages.asSharedFlow()

    private val _isBusy = MutableStateFlow(false)
    val isBusy: StateFlow<Boolean> = _isBusy.asStateFlow()

    init {
        viewModelScope.launch {
            repository.ensureProfile(currentUserId, initialDisplayName, initialEmail)
        }
    }

    private fun <T> Flow<T>.toUiStateFlow(initial: UiState<T> = UiState.Loading): StateFlow<UiState<T>> =
        map<T, UiState<T>> { UiState.Success(it) }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                emit(UiState.Error(userFriendlyFirestoreMessage(firestoreError ?: error)))
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5000L),
                initialValue = initial,
            )

    val profileState: StateFlow<UiState<UserProfile?>> =
        repository.observeProfile(currentUserId).toUiStateFlow()

    val clientsState: StateFlow<UiState<List<LabClient>>> =
        repository.observeClients(currentUserId).toUiStateFlow()

    val ordersState: StateFlow<UiState<List<LabOrder>>> =
        repository.observeOrders(currentUserId).toUiStateFlow()

    val scheduleState: StateFlow<UiState<List<ScheduleEntry>>> =
        repository.observeSchedule(currentUserId).toUiStateFlow()

    val expensesState: StateFlow<UiState<List<LabExpense>>> =
        repository.observeExpenses(currentUserId).toUiStateFlow()

    val metrics: StateFlow<DashboardMetrics> = combine(
        ordersState,
        expensesState,
        scheduleState,
        profileState,
        selectedPeriod,
    ) { ordersUi, expensesUi, scheduleUi, profileUi, period ->
        val orders = (ordersUi as? UiState.Success)?.data.orEmpty()
        val expenses = (expensesUi as? UiState.Success)?.data.orEmpty()
        val schedule = (scheduleUi as? UiState.Success)?.data.orEmpty()
        val profile = (profileUi as? UiState.Success)?.data
        val today = LabFormatters.todayIso()
        val monthPrefix = LabFormatters.currentMonthPrefix()
        val weekStart = LabFormatters.currentWeekStartIso(today)
        val weekEnd = LabFormatters.addDaysIso(weekStart, 6)
        val prevWeekStart = LabFormatters.addDaysIso(weekStart, -7)
        val prevWeekEnd = LabFormatters.addDaysIso(weekStart, -1)

        val scopedOrders = orders.filter { order ->
            when (period) {
                DashboardPeriod.CURRENT_MONTH -> order.dueDateIso.startsWith(monthPrefix) || order.completedDateIso.startsWith(monthPrefix)
                DashboardPeriod.CURRENT_WEEK -> order.dueDateIso in weekStart..weekEnd || order.completedDateIso in weekStart..weekEnd
                DashboardPeriod.ALL_TIME -> true
            }
        }

        val completedCount = scopedOrders.count { it.isCompleted() }
        val openCount = scopedOrders.count { !it.isCompleted() }
        val overdueCount = orders.count { it.isOverdue(today) }

        val receivedCents = scopedOrders.filter { it.paid }.sumOf { it.valueCents }
        val receivableCents = orders.filter { !it.paid }.sumOf { it.valueCents }

        val payablesOpenCents = expenses.filter { !it.paid }.sumOf { it.amountCents }
        val payablesPaidCents = expenses.filter { it.paid }.sumOf { it.amountCents }

        val todayDeliveries = orders
            .filter { it.dueDateIso == today || it.isOverdue(today) }
            .sortedWith(compareBy<LabOrder> { it.isCompleted() }.thenBy { it.dueDateIso }.thenBy { it.dueTime })

        val prevCounts = IntArray(7)
        val currCounts = IntArray(7)
        orders.forEach { order ->
            val refDate = when {
                order.completedDateIso.isNotBlank() -> order.completedDateIso
                order.isCompleted() -> order.dueDateIso
                else -> ""
            }
            if (refDate in prevWeekStart..prevWeekEnd) {
                LabFormatters.dayOfWeekIndexSundayFirst(refDate)?.let { prevCounts[it]++ }
            } else if (refDate in weekStart..weekEnd) {
                LabFormatters.dayOfWeekIndexSundayFirst(refDate)?.let { currCounts[it]++ }
            }
        }
        val weeklyComparison = LabFormatters.weekLabels.mapIndexed { idx, label ->
            WeeklyBarPoint(label, prevCounts[idx], currCounts[idx])
        }

        // ABC curve of clients based on scopedOrders (or all orders if scoped is empty)
        val abcSource = scopedOrders.ifEmpty { orders }
        val totalRevenue = abcSource.sumOf { it.valueCents }.coerceAtLeast(1L)
        var cumulative = 0f
        val abcCurve = abcSource
            .groupBy { it.clientName.ifBlank { "Sem cliente" } }
            .map { (name, list) -> Triple(name, list.size, list.sumOf { it.valueCents }) }
            .sortedByDescending { it.third }
            .map { (name, count, total) ->
                val share = (total.toFloat() / totalRevenue.toFloat()) * 100f
                cumulative = (cumulative + share).coerceAtMost(100f)
                val tier = when {
                    cumulative <= 80f -> "A"
                    cumulative <= 95f -> "B"
                    else -> "C"
                }
                ClientAbcRow(
                    clientName = name,
                    orderCount = count,
                    totalCents = total,
                    sharePercent = share,
                    cumulativePercent = cumulative,
                    tier = tier,
                )
            }

        val alerts = buildList {
            orders.filter { it.isOverdue(today) }.forEach { order ->
                add(
                    LabAlert(
                        id = "ov_${order.id}",
                        title = "Pedido atrasado · Ficha ${order.fichaCode}",
                        subtitle = "${order.clientName} (${order.patientName}) · Prazo ${LabFormatters.isoToShortDate(order.dueDateIso)}",
                        severity = AlertSeverity.CRITICAL,
                        targetTab = AppTab.ORDERS,
                    )
                )
            }
            orders.filter { it.dueDateIso == today && !it.isCompleted() }.forEach { order ->
                val hourTxt = if (order.dueTime.isNotBlank()) " às ${order.dueTime}" else ""
                add(
                    LabAlert(
                        id = "td_${order.id}",
                        title = "Entrega hoje · Ficha ${order.fichaCode}",
                        subtitle = "${order.clientName}$hourTxt · ${order.serviceType}",
                        severity = AlertSeverity.WARNING,
                        targetTab = AppTab.ORDERS,
                    )
                )
            }
            val threeDays = LabFormatters.addDaysIso(today, 3)
            expenses.filter { !it.paid && it.dueDateIso <= threeDays }.forEach { exp ->
                val isLate = exp.dueDateIso < today
                add(
                    LabAlert(
                        id = "exp_${exp.id}",
                        title = if (isLate) "Conta vencida: ${exp.title}" else "Conta a vencer: ${exp.title}",
                        subtitle = "${LabFormatters.formatCurrency(exp.amountCents)} · Vence ${LabFormatters.isoToShortDate(exp.dueDateIso)}",
                        severity = if (isLate) AlertSeverity.CRITICAL else AlertSeverity.INFO,
                        targetTab = AppTab.FINANCE,
                    )
                )
            }
        }

        val totalWeekMinutes = schedule
            .filter { it.dateIso in weekStart..weekEnd }
            .sumOf { it.minutes }

        val commissionPct = profile?.commissionPercent ?: 0L
        val estimatedCommissionCents = (receivedCents * commissionPct) / 100L

        DashboardMetrics(
            completedCount = completedCount,
            openCount = openCount,
            overdueCount = overdueCount,
            receivedCents = receivedCents,
            receivableCents = receivableCents,
            payablesOpenCents = payablesOpenCents,
            payablesPaidCents = payablesPaidCents,
            todayDeliveries = todayDeliveries,
            weeklyComparison = weeklyComparison,
            abcCurve = abcCurve,
            alerts = alerts,
            totalWeekMinutes = totalWeekMinutes,
            estimatedCommissionCents = estimatedCommissionCents,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000L),
        initialValue = DashboardMetrics(),
    )

    fun setPeriod(period: DashboardPeriod) {
        _selectedPeriod.value = period
    }

    fun shiftScheduleWeek(offsetWeeks: Int) {
        _scheduleWeekStartIso.value = LabFormatters.addDaysIso(_scheduleWeekStartIso.value, offsetWeeks * 7)
    }

    fun resetScheduleToCurrentWeek() {
        _scheduleWeekStartIso.value = LabFormatters.currentWeekStartIso()
    }

    fun nextSuggestedFicha(): String {
        val seq = (profileState.value as? UiState.Success)?.data?.nextOrderSeq ?: 100L
        return LabFormatters.formatFicha(seq)
    }

    fun saveClient(client: LabClient, onDone: () -> Unit = {}) {
        runAction(successMsg = if (client.id.isBlank()) "Cliente cadastrado." else "Cliente atualizado.", onDone = onDone) {
            repository.saveClient(currentUserId, client)
        }
    }

    fun deleteClient(clientId: String) {
        runAction(successMsg = "Cliente excluído.") {
            repository.deleteClient(currentUserId, clientId)
        }
    }

    fun saveOrder(order: LabOrder, isAutoSeq: Boolean, onDone: () -> Unit = {}) {
        val seqBump = if (order.id.isBlank() && isAutoSeq) {
            ((profileState.value as? UiState.Success)?.data?.nextOrderSeq ?: 100L) + 1L
        } else {
            null
        }
        runAction(successMsg = if (order.id.isBlank()) "Pedido criado." else "Pedido atualizado.", onDone = onDone) {
            repository.saveOrder(currentUserId, order, seqBump)
        }
    }

    fun batchUpdateOrders(
        orderIds: List<String>,
        newStatus: OrderStatus? = null,
        newStage: ProductionStage? = null,
        paid: Boolean? = null,
        successMsg: String = "Pedidos atualizados.",
    ) {
        runAction(successMsg = successMsg) {
            repository.quickUpdateOrderStatus(currentUserId, orderIds, newStatus, newStage, paid)
        }
    }

    fun deleteOrder(orderId: String, onDone: () -> Unit = {}) {
        runAction(successMsg = "Pedido excluído.", onDone = onDone) {
            repository.deleteOrder(currentUserId, orderId)
        }
    }

    fun saveScheduleEntry(
        collaboratorName: String,
        dateIso: String,
        minutes: Long,
        notes: String = "",
        onDone: () -> Unit = {},
    ) {
        runAction(successMsg = "Horas registradas na agenda.", onDone = onDone) {
            repository.upsertScheduleEntry(currentUserId, collaboratorName, dateIso, minutes, notes)
        }
    }

    fun saveExpense(expense: LabExpense, onDone: () -> Unit = {}) {
        runAction(successMsg = if (expense.id.isBlank()) "Despesa adicionada." else "Despesa atualizada.", onDone = onDone) {
            repository.saveExpense(currentUserId, expense)
        }
    }

    fun toggleExpensePaid(expenseId: String, paid: Boolean) {
        runAction(successMsg = if (paid) "Despesa marcada como paga." else "Despesa reaberta.") {
            repository.toggleExpensePaid(currentUserId, expenseId, paid)
        }
    }

    fun deleteExpense(expenseId: String) {
        runAction(successMsg = "Despesa excluída.") {
            repository.deleteExpense(currentUserId, expenseId)
        }
    }

    fun updateProfile(
        displayName: String,
        labName: String,
        dailyGoalMinutes: Long,
        commissionPercent: Long,
        onDone: () -> Unit = {},
    ) {
        runAction(successMsg = "Configurações salvas.", onDone = onDone) {
            repository.updateProfile(currentUserId, displayName, labName, dailyGoalMinutes, commissionPercent)
        }
    }

    private fun runAction(
        successMsg: String,
        onDone: () -> Unit = {},
        block: suspend () -> Result<Unit>,
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            val result = block()
            _isBusy.value = false
            result.fold(
                onSuccess = {
                    _messages.emit(successMsg)
                    onDone()
                },
                onFailure = { error ->
                    _messages.emit(userFriendlyFirestoreMessage(error))
                },
            )
        }
    }
}
