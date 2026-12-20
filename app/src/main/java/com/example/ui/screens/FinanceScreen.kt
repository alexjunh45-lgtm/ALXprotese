package com.example.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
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
import androidx.compose.material.icons.outlined.AccountBalanceWallet
import androidx.compose.material.icons.outlined.MoneyOff
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AttachMoney
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.TrendingDown
import androidx.compose.material.icons.rounded.TrendingUp
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Tab
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.ExpenseCategory
import com.example.data.LabExpense
import com.example.data.LabFormatters
import com.example.data.LabOrder
import com.example.data.OrderStatus
import com.example.ui.components.ConfirmDeleteDialog
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.IsoDatePickerField
import com.example.ui.components.LabCard
import com.example.ui.components.MoneyMetricCard
import com.example.ui.theme.labColors
import com.example.viewmodel.DashboardMetrics

@Composable
fun FinanceScreen(
    orders: List<LabOrder>,
    expenses: List<LabExpense>,
    metrics: DashboardMetrics,
    onMarkOrderPaid: (order: LabOrder, paid: Boolean) -> Unit,
    onSaveExpense: (LabExpense) -> Unit,
    onToggleExpensePaid: (id: String, paid: Boolean) -> Unit,
    onDeleteExpense: (String) -> Unit,
    onOpenOrder: (LabOrder) -> Unit,
) {
    var selectedTab by remember { mutableIntStateOf(0) }
    var showExpenseForm by remember { mutableStateOf(false) }
    var editingExpense by remember { mutableStateOf<LabExpense?>(null) }
    var deletingExpense by remember { mutableStateOf<LabExpense?>(null) }
    val today = remember { LabFormatters.todayIso() }

    val receivables = remember(orders) { orders.filter { !it.paid }.sortedBy { it.dueDateIso } }
    val received = remember(orders) { orders.filter { it.paid }.sortedByDescending { it.dueDateIso } }
    val netBalanceCents = metrics.receivedCents - metrics.payablesPaidCents

    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Column {
                Text("Financeiro", style = MaterialTheme.typography.headlineMedium, color = MaterialTheme.colorScheme.onBackground)
                Text(
                    "Controle de recebimentos, despesas e caixa",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Button(
                onClick = {
                    editingExpense = null
                    showExpenseForm = true
                },
                shape = RoundedCornerShape(12.dp),
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                modifier = Modifier.height(48.dp).testTag("finance_new_expense_button"),
            ) {
                Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(4.dp))
                Text("Despesa")
            }
        }

        // Summary KPI cards (matching TELA_1 Recebidas / A Receber + Despesas / Saldo)
        Column(
            modifier = Modifier.padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                MoneyMetricCard(
                    title = "Recebidas",
                    amountCents = metrics.receivedCents,
                    icon = Icons.Rounded.TrendingUp,
                    accentColor = MaterialTheme.labColors.success,
                    containerColor = MaterialTheme.labColors.successContainer,
                    modifier = Modifier.weight(1f),
                    onClick = { selectedTab = 1 },
                )
                MoneyMetricCard(
                    title = "A Receber",
                    amountCents = metrics.receivableCents,
                    icon = Icons.Rounded.AttachMoney,
                    accentColor = MaterialTheme.colorScheme.primary,
                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                    modifier = Modifier.weight(1f),
                    onClick = { selectedTab = 0 },
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                MoneyMetricCard(
                    title = "A Pagar",
                    amountCents = metrics.payablesOpenCents,
                    icon = Icons.Rounded.TrendingDown,
                    accentColor = MaterialTheme.labColors.danger,
                    containerColor = MaterialTheme.labColors.dangerContainer,
                    modifier = Modifier.weight(1f),
                    onClick = { selectedTab = 2 },
                )
                MoneyMetricCard(
                    title = "Saldo Líquido",
                    amountCents = netBalanceCents,
                    icon = Icons.Outlined.AccountBalanceWallet,
                    accentColor = if (netBalanceCents >= 0L) MaterialTheme.labColors.success else MaterialTheme.labColors.danger,
                    containerColor = if (netBalanceCents >= 0L) MaterialTheme.labColors.successContainer else MaterialTheme.labColors.dangerContainer,
                    modifier = Modifier.weight(1f),
                )
            }
        }

        Spacer(Modifier.height(12.dp))

        PrimaryTabRow(selectedTabIndex = selectedTab) {
            Tab(selected = selectedTab == 0, onClick = { selectedTab = 0 }, text = { Text("A Receber (${receivables.size})") })
            Tab(selected = selectedTab == 1, onClick = { selectedTab = 1 }, text = { Text("Recebidas (${received.size})") })
            Tab(selected = selectedTab == 2, onClick = { selectedTab = 2 }, text = { Text("Despesas (${expenses.size})") })
        }

        AnimatedContent(targetState = selectedTab, label = "finance_tab", modifier = Modifier.weight(1f)) { tab ->
            when (tab) {
                0 -> OrdersFinanceList(
                    orders = receivables,
                    emptyTitle = "Nada pendente a receber",
                    emptySubtitle = "Todos os seus pedidos cadastrados já foram quitados.",
                    isReceivedList = false,
                    onTogglePaid = onMarkOrderPaid,
                    onOpenOrder = onOpenOrder,
                )
                1 -> OrdersFinanceList(
                    orders = received,
                    emptyTitle = "Nenhum recebimento ainda",
                    emptySubtitle = "Quando você der baixa em um pedido, ele aparecerá aqui.",
                    isReceivedList = true,
                    onTogglePaid = onMarkOrderPaid,
                    onOpenOrder = onOpenOrder,
                )
                else -> {
                    if (expenses.isEmpty()) {
                        Box(modifier = Modifier.fillMaxSize().padding(16.dp)) {
                            EmptyStateCard(
                                icon = Icons.Outlined.MoneyOff,
                                title = "Nenhuma despesa lançada",
                                subtitle = "Controle materiais, manutenção, entregas e contas fixas do laboratório.",
                                actionLabel = "Adicionar Despesa",
                                onAction = {
                                    editingExpense = null
                                    showExpenseForm = true
                                },
                            )
                        }
                    } else {
                        LazyColumn(
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            items(expenses, key = { it.id }) { exp ->
                                val isLate = exp.isOverdue(today)
                                LabCard(contentPadding = PaddingValues(14.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                            ) {
                                                Text(
                                                    text = exp.title,
                                                    style = MaterialTheme.typography.titleSmall,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                )
                                            }
                                            Spacer(Modifier.height(2.dp))
                                            Text(
                                                text = "${exp.categoryEnum.label} · Venc. ${LabFormatters.isoToShortDate(exp.dueDateIso)}",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = if (isLate) MaterialTheme.labColors.danger else MaterialTheme.colorScheme.onSurfaceVariant,
                                            )
                                            Spacer(Modifier.height(4.dp))
                                            Text(
                                                text = LabFormatters.formatCurrency(exp.amountCents),
                                                style = MaterialTheme.typography.titleSmall,
                                                color = if (exp.paid) MaterialTheme.labColors.success else MaterialTheme.labColors.danger,
                                                fontWeight = FontWeight.Bold,
                                            )
                                        }
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            TextButton(onClick = { onToggleExpensePaid(exp.id, !exp.paid) }) {
                                                Text(if (exp.paid) "Reabrir" else "Pagar")
                                            }
                                            IconButton(
                                                onClick = {
                                                    editingExpense = exp
                                                    showExpenseForm = true
                                                }
                                            ) { Icon(Icons.Rounded.Edit, contentDescription = "Editar despesa") }
                                            IconButton(onClick = { deletingExpense = exp }) {
                                                Icon(Icons.Rounded.Delete, contentDescription = "Excluir despesa", tint = MaterialTheme.colorScheme.error)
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
    }

    if (showExpenseForm) {
        ExpenseFormSheet(
            existing = editingExpense,
            onSave = {
                onSaveExpense(it)
                showExpenseForm = false
            },
            onDismiss = { showExpenseForm = false },
        )
    }

    deletingExpense?.let { exp ->
        ConfirmDeleteDialog(
            title = "Excluir despesa?",
            message = "Deseja remover \"${exp.title}\"?",
            onConfirm = {
                onDeleteExpense(exp.id)
                deletingExpense = null
            },
            onDismiss = { deletingExpense = null },
        )
    }
}

@Composable
private fun OrdersFinanceList(
    orders: List<LabOrder>,
    emptyTitle: String,
    emptySubtitle: String,
    isReceivedList: Boolean,
    onTogglePaid: (LabOrder, Boolean) -> Unit,
    onOpenOrder: (LabOrder) -> Unit,
) {
    val today = remember { LabFormatters.todayIso() }
    if (orders.isEmpty()) {
        Box(modifier = Modifier.fillMaxSize().padding(16.dp)) {
            EmptyStateCard(
                icon = Icons.Rounded.CheckCircle,
                title = emptyTitle,
                subtitle = emptySubtitle,
            )
        }
    } else {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            items(orders, key = { it.id }) { order ->
                val isLate = !isReceivedList && order.isOverdue(today)
                LabCard(onClick = { onOpenOrder(order) }, contentPadding = PaddingValues(14.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "${order.fichaCode} · ${order.clientName}",
                                style = MaterialTheme.typography.titleSmall,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = "${order.patientName} · ${order.serviceType}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Spacer(Modifier.height(4.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    text = LabFormatters.formatCurrency(order.valueCents),
                                    style = MaterialTheme.typography.titleSmall,
                                    color = if (isReceivedList) MaterialTheme.labColors.success else MaterialTheme.colorScheme.primary,
                                    fontWeight = FontWeight.Bold,
                                )
                                Surface(
                                    shape = RoundedCornerShape(6.dp),
                                    color = if (isLate) MaterialTheme.labColors.dangerContainer else MaterialTheme.colorScheme.surfaceVariant,
                                ) {
                                    Text(
                                        text = "Entrega ${LabFormatters.isoToShortDate(order.dueDateIso)}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (isLate) MaterialTheme.labColors.danger else MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                    )
                                }
                            }
                        }
                        TextButton(
                            onClick = {
                                onTogglePaid(order, !isReceivedList)
                            },
                            modifier = Modifier.testTag("finance_toggle_paid_${order.fichaCode}"),
                        ) {
                            Text(if (isReceivedList) "Estornar" else "Dar baixa")
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ExpenseFormSheet(
    existing: LabExpense?,
    onSave: (LabExpense) -> Unit,
    onDismiss: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var title by remember { mutableStateOf(existing?.title.orEmpty()) }
    var category by remember { mutableStateOf(existing?.categoryEnum ?: ExpenseCategory.MATERIAL) }
    var amountText by remember {
        mutableStateOf(
            if (existing != null && existing.amountCents > 0L)
                LabFormatters.formatCurrencyCompact(existing.amountCents)
            else ""
        )
    }
    var dueDateIso by remember { mutableStateOf(existing?.dueDateIso?.ifBlank { LabFormatters.todayIso() } ?: LabFormatters.todayIso()) }
    var paid by remember { mutableStateOf(existing?.paid ?: false) }
    var notes by remember { mutableStateOf(existing?.notes.orEmpty()) }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text(if (existing == null) "Nova Despesa" else "Editar Despesa", style = MaterialTheme.typography.titleLarge)
            OutlinedTextField(
                value = title,
                onValueChange = { title = it.take(120) },
                label = { Text("Descrição") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth().testTag("expense_title_input"),
            )
            OutlinedTextField(
                value = amountText,
                onValueChange = { amountText = it },
                label = { Text("Valor (R$)") },
                placeholder = { Text("0,00") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                modifier = Modifier.fillMaxWidth().testTag("expense_amount_input"),
            )
            Text("Categoria", style = MaterialTheme.typography.labelLarge)
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                ExpenseCategory.entries.forEach { cat ->
                    FilterChip(selected = category == cat, onClick = { category = cat }, label = { Text(cat.label) })
                }
            }
            IsoDatePickerField(label = "Vencimento", dateIso = dueDateIso, onDateSelected = { dueDateIso = it })
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text("Já foi paga", style = MaterialTheme.typography.bodyMedium)
                Switch(checked = paid, onCheckedChange = { paid = it })
            }
            OutlinedTextField(
                value = notes,
                onValueChange = { notes = it.take(400) },
                label = { Text("Observações (opcional)") },
                maxLines = 2,
                modifier = Modifier.fillMaxWidth(),
            )
            if (errorMsg != null) {
                Text(errorMsg ?: "", color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
            }
            Button(
                onClick = {
                    val cents = LabFormatters.parseCurrencyToCents(amountText)
                    when {
                        title.trim().isEmpty() -> errorMsg = "Informe a descrição da despesa."
                        cents == null -> errorMsg = "Valor inválido."
                        else -> {
                            errorMsg = null
                            onSave(
                                LabExpense(
                                    id = existing?.id.orEmpty(),
                                    title = title.trim(),
                                    category = category.name,
                                    amountCents = cents,
                                    dueDateIso = dueDateIso,
                                    paid = paid,
                                    notes = notes.trim(),
                                )
                            )
                        }
                    }
                },
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth().height(50.dp).testTag("expense_save_button"),
            ) {
                Text("Salvar Despesa", fontWeight = FontWeight.SemiBold)
            }
        }
    }
}
