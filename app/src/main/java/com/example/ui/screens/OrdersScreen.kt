package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.material.icons.outlined.ReceiptLong
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.DoneAll
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Payments
import androidx.compose.material.icons.rounded.Print
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.LabClient
import com.example.data.LabFormatters
import com.example.data.LabOrder
import com.example.data.OrderStatus
import com.example.data.ProductionStage
import com.example.ui.components.ConfirmDeleteDialog
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.IsoDatePickerField
import com.example.ui.components.LabCard
import com.example.ui.components.StatusPill
import com.example.ui.theme.labColors
import com.example.util.ServiceNotePrinter

private enum class OrderFilter(val label: String) {
    ALL("Todos"),
    ABERTO("Aberto"),
    EM_PRODUCAO("Produção"),
    CONCLUIDO("Concluído"),
    FATURADO("Faturado"),
    ATRASADO("Atrasado"),
}

@Composable
fun OrdersScreen(
    orders: List<LabOrder>,
    clients: List<LabClient>,
    labName: String,
    defaultCollaborator: String,
    onNewOrder: () -> Unit,
    onOpenOrder: (LabOrder) -> Unit,
    onBatchUpdate: (ids: List<String>, status: OrderStatus?, paid: Boolean?, msg: String) -> Unit,
) {
    var search by remember { mutableStateOf("") }
    var filter by remember { mutableStateOf(OrderFilter.ALL) }
    val selectedIds = remember { mutableStateListOf<String>() }
    val today = remember { LabFormatters.todayIso() }

    val filtered = remember(orders, search, filter, today) {
        val q = search.trim().lowercase()
        orders.filter { order ->
            val matchFilter = when (filter) {
                OrderFilter.ALL -> true
                OrderFilter.ABERTO -> order.statusEnum == OrderStatus.ABERTO
                OrderFilter.EM_PRODUCAO -> order.statusEnum == OrderStatus.EM_PRODUCAO
                OrderFilter.CONCLUIDO -> order.statusEnum == OrderStatus.CONCLUIDO
                OrderFilter.FATURADO -> order.statusEnum == OrderStatus.FATURADO
                OrderFilter.ATRASADO -> order.isOverdue(today)
            }
            val matchQuery = q.isEmpty() ||
                order.fichaCode.lowercase().contains(q) ||
                order.clientName.lowercase().contains(q) ||
                order.patientName.lowercase().contains(q) ||
                order.serviceType.lowercase().contains(q)
            matchFilter && matchQuery
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Header row with blue "Novo" button (matching TELA_3 mobile reference)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column {
                    Text(
                        text = "Pedidos",
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.onBackground,
                    )
                    Text(
                        text = "${filtered.size} ${if (filtered.size == 1) "serviço" else "serviços"}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Button(
                    onClick = onNewOrder,
                    shape = RoundedCornerShape(12.dp),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
                    modifier = Modifier.height(48.dp).testTag("orders_new_button"),
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Novo", fontWeight = FontWeight.SemiBold)
                }
            }

            // Search bar
            OutlinedTextField(
                value = search,
                onValueChange = { search = it },
                placeholder = { Text("Buscar ficha, cliente, paciente...") },
                leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                trailingIcon = {
                    if (search.isNotEmpty()) {
                        IconButton(onClick = { search = "" }) {
                            Icon(Icons.Rounded.Close, contentDescription = "Limpar pesquisa")
                        }
                    }
                },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .testTag("orders_search_input"),
            )

            Spacer(Modifier.height(10.dp))

            // Filter chips
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                OrderFilter.entries.forEach { option ->
                    FilterChip(
                        selected = filter == option,
                        onClick = { filter = option },
                        label = { Text(option.label) },
                    )
                }
            }

            Spacer(Modifier.height(8.dp))

            if (filtered.isEmpty()) {
                Box(modifier = Modifier.fillMaxSize().padding(16.dp)) {
                    EmptyStateCard(
                        icon = Icons.Outlined.ReceiptLong,
                        title = "Nenhum pedido encontrado",
                        subtitle = if (orders.isEmpty()) {
                            "Cadastre seu primeiro pedido de prótese para acompanhar produção, entrega e faturamento."
                        } else {
                            "Ajuste a busca ou filtro para visualizar outros pedidos."
                        },
                        actionLabel = if (orders.isEmpty()) "Criar Pedido" else null,
                        onAction = if (orders.isEmpty()) onNewOrder else null,
                    )
                }
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(
                        start = 16.dp,
                        end = 16.dp,
                        top = 4.dp,
                        bottom = if (selectedIds.isNotEmpty()) 96.dp else 24.dp,
                    ),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    items(filtered, key = { it.id }) { order ->
                        val isSelected = selectedIds.contains(order.id)
                        val isOverdue = order.isOverdue(today)
                        OrderListCard(
                            order = order,
                            isOverdue = isOverdue,
                            isSelected = isSelected,
                            onToggleSelect = {
                                if (isSelected) selectedIds.remove(order.id) else selectedIds.add(order.id)
                            },
                            onClick = { onOpenOrder(order) },
                        )
                    }
                }
            }
        }

        // Batch action bar when orders are checked
        AnimatedVisibility(
            visible = selectedIds.isNotEmpty(),
            enter = slideInVertically { it } + fadeIn(),
            exit = slideOutVertically { it } + fadeOut(),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(horizontal = 16.dp, vertical = 12.dp),
        ) {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.inverseSurface,
                tonalElevation = 6.dp,
                shadowElevation = 6.dp,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = "${selectedIds.size} sel.",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.inverseOnSurface,
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        TextButton(
                            onClick = {
                                onBatchUpdate(selectedIds.toList(), OrderStatus.FATURADO, true, "Pedidos faturados e marcados como pagos.")
                                selectedIds.clear()
                            }
                        ) {
                            Icon(Icons.Rounded.DoneAll, contentDescription = null, modifier = Modifier.size(16.dp), tint = MaterialTheme.labColors.success)
                            Spacer(Modifier.width(4.dp))
                            Text("Faturar", color = MaterialTheme.colorScheme.inverseOnSurface)
                        }
                        TextButton(
                            onClick = {
                                onBatchUpdate(selectedIds.toList(), null, true, "Pagamento registrado nos pedidos selecionados.")
                                selectedIds.clear()
                            }
                        ) {
                            Icon(Icons.Rounded.Payments, contentDescription = null, modifier = Modifier.size(16.dp), tint = MaterialTheme.colorScheme.primaryContainer)
                            Spacer(Modifier.width(4.dp))
                            Text("Pago", color = MaterialTheme.colorScheme.inverseOnSurface)
                        }
                        IconButton(onClick = { selectedIds.clear() }) {
                            Icon(Icons.Rounded.Close, contentDescription = "Limpar seleção", tint = MaterialTheme.colorScheme.inverseOnSurface)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun OrderListCard(
    order: LabOrder,
    isOverdue: Boolean,
    isSelected: Boolean,
    onToggleSelect: () -> Unit,
    onClick: () -> Unit,
) {
    LabCard(
        onClick = onClick,
        contentPadding = PaddingValues(start = 6.dp, end = 14.dp, top = 12.dp, bottom = 12.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Checkbox(
                checked = isSelected,
                onCheckedChange = { onToggleSelect() },
                modifier = Modifier.testTag("order_checkbox_${order.fichaCode}"),
            )
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = order.fichaCode,
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary,
                    )
                    StatusPill(status = order.statusEnum, isOverdue = isOverdue)
                }
                Spacer(Modifier.height(4.dp))
                Text(
                    text = order.clientName,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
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
                Spacer(Modifier.height(6.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Text(
                        text = "Etapa: ${order.stageEnum.label}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(
                        text = "Entrega: ${LabFormatters.isoToShortDate(order.dueDateIso)}",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (isOverdue) MaterialTheme.labColors.danger else MaterialTheme.colorScheme.onSurfaceVariant,
                        fontWeight = if (isOverdue) FontWeight.Bold else FontWeight.Medium,
                    )
                }
            }
            Spacer(Modifier.width(8.dp))
            Column(horizontalAlignment = Alignment.End) {
                Text(
                    text = LabFormatters.formatCurrencyCompact(order.valueCents),
                    style = MaterialTheme.typography.titleSmall,
                    color = if (order.paid) MaterialTheme.labColors.success else MaterialTheme.colorScheme.onSurface,
                    fontWeight = FontWeight.Bold,
                )
                Text(
                    text = if (order.paid) "Recebido" else "A receber",
                    style = MaterialTheme.typography.labelSmall,
                    color = if (order.paid) MaterialTheme.labColors.success else MaterialTheme.labColors.warning,
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun OrderDetailSheet(
    order: LabOrder,
    labName: String,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    onUpdateStage: (ProductionStage) -> Unit,
    onUpdateStatusAndPaid: (OrderStatus, Boolean) -> Unit,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var confirmDelete by remember { mutableStateOf(false) }
    val today = remember { LabFormatters.todayIso() }
    val progress = order.stageEnum.stepOrder / ProductionStage.entries.size.toFloat()

    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column {
                    Text("Ficha ${order.fichaCode}", style = MaterialTheme.typography.headlineSmall, color = MaterialTheme.colorScheme.primary)
                    Text(order.clientName, style = MaterialTheme.typography.titleMedium)
                }
                StatusPill(status = order.statusEnum, isOverdue = order.isOverdue(today))
            }

            LabCard(contentPadding = PaddingValues(14.dp)) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    DetailLine("Paciente", order.patientName)
                    DetailLine("Serviço", order.serviceType)
                    if (order.toothShade.isNotBlank()) DetailLine("Cor / Escala", order.toothShade)
                    if (order.collaboratorName.isNotBlank()) DetailLine("Responsável", order.collaboratorName)
                    val timeSuffix = if (order.dueTime.isNotBlank()) " às ${order.dueTime}" else ""
                    DetailLine("Prazo de Entrega", "${LabFormatters.isoToDisplayDate(order.dueDateIso)}$timeSuffix")
                    DetailLine("Valor", LabFormatters.formatCurrency(order.valueCents))
                    DetailLine("Pagamento", if (order.paid) "Recebido" else "A Receber")
                    if (order.notes.isNotBlank()) {
                        HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
                        Text(
                            text = "Observações",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Text(
                            text = order.notes,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                    }
                }
            }

            // Production pipeline interactive chips
            Text("Etapa de Produção", style = MaterialTheme.typography.titleSmall)
            LinearProgressIndicator(
                progress = { progress },
                modifier = Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(99.dp)),
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                ProductionStage.entries.forEach { stage ->
                    FilterChip(
                        selected = order.stageEnum == stage,
                        onClick = { onUpdateStage(stage) },
                        label = { Text("${stage.stepOrder}. ${stage.label}") },
                    )
                }
            }

            // Quick status / billing buttons
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                OutlinedButton(
                    onClick = {
                        val nextStatus = if (order.statusEnum == OrderStatus.FATURADO) OrderStatus.ABERTO else OrderStatus.FATURADO
                        val nextPaid = if (nextStatus == OrderStatus.FATURADO) true else order.paid
                        onUpdateStatusAndPaid(nextStatus, nextPaid)
                    },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.weight(1f).height(48.dp),
                ) {
                    Icon(Icons.Rounded.CheckCircle, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(if (order.statusEnum == OrderStatus.FATURADO) "Reabrir" else "Faturar")
                }
                Button(
                    onClick = {
                        val nextPaid = !order.paid
                        val nextStatus = when {
                            nextPaid -> OrderStatus.FATURADO
                            order.statusEnum == OrderStatus.FATURADO -> OrderStatus.CONCLUIDO
                            else -> order.statusEnum
                        }
                        onUpdateStatusAndPaid(nextStatus, nextPaid)
                    },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.weight(1f).height(48.dp),
                ) {
                    Icon(Icons.Rounded.Payments, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(if (order.paid) "Estornar" else "Marcar Pago")
                }
            }

            // Print PDF & Share service note (matching TELA_2 Impressão de Nota de Serviço)
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                OutlinedButton(
                    onClick = { ServiceNotePrinter.printServiceNote(context, labName, order) },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.weight(1f).height(48.dp).testTag("print_service_note_button"),
                ) {
                    Icon(Icons.Rounded.Print, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Imprimir PDF")
                }
                OutlinedButton(
                    onClick = { ServiceNotePrinter.shareServiceNote(context, labName, order) },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.weight(1f).height(48.dp).testTag("share_service_note_button"),
                ) {
                    Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Compartilhar")
                }
            }

            HorizontalDivider()

            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                OutlinedButton(
                    onClick = onEdit,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.weight(1f).height(48.dp),
                ) {
                    Icon(Icons.Rounded.Edit, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Editar")
                }
                OutlinedButton(
                    onClick = { confirmDelete = true },
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                    modifier = Modifier.weight(1f).height(48.dp),
                ) {
                    Icon(Icons.Rounded.Delete, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Excluir")
                }
            }
        }
    }

    if (confirmDelete) {
        ConfirmDeleteDialog(
            title = "Excluir pedido?",
            message = "A ficha ${order.fichaCode} de ${order.patientName} será removida permanentemente.",
            onConfirm = {
                confirmDelete = false
                onDelete()
            },
            onDismiss = { confirmDelete = false },
        )
    }
}

@Composable
private fun DetailLine(label: String, value: String) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.width(12.dp))
        Text(value, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurface, fontWeight = FontWeight.SemiBold)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun OrderFormSheet(
    existingOrder: LabOrder?,
    suggestedFicha: String,
    clients: List<LabClient>,
    defaultCollaborator: String,
    onSave: (order: LabOrder, isAutoSeq: Boolean) -> Unit,
    onDismiss: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val isNew = existingOrder == null
    var fichaCode by remember { mutableStateOf(existingOrder?.fichaCode ?: suggestedFicha) }
    var clientId by remember { mutableStateOf(existingOrder?.clientId.orEmpty()) }
    var clientName by remember { mutableStateOf(existingOrder?.clientName.orEmpty()) }
    var patientName by remember { mutableStateOf(existingOrder?.patientName.orEmpty()) }
    var serviceType by remember { mutableStateOf(existingOrder?.serviceType.orEmpty()) }
    var toothShade by remember { mutableStateOf(existingOrder?.toothShade.orEmpty()) }
    var collaboratorName by remember { mutableStateOf(existingOrder?.collaboratorName ?: defaultCollaborator) }
    var valueText by remember {
        mutableStateOf(
            if (existingOrder != null && existingOrder.valueCents > 0L)
                LabFormatters.formatCurrencyCompact(existingOrder.valueCents)
            else ""
        )
    }
    var dueDateIso by remember { mutableStateOf(existingOrder?.dueDateIso?.ifBlank { LabFormatters.todayIso() } ?: LabFormatters.todayIso()) }
    var dueTime by remember { mutableStateOf(existingOrder?.dueTime.orEmpty()) }
    var status by remember { mutableStateOf(existingOrder?.statusEnum ?: OrderStatus.ABERTO) }
    var stage by remember { mutableStateOf(existingOrder?.stageEnum ?: ProductionStage.RECEBIDO) }
    var paid by remember { mutableStateOf(existingOrder?.paid ?: false) }
    var notes by remember { mutableStateOf(existingOrder?.notes.orEmpty()) }
    var clientMenuOpen by remember { mutableStateOf(false) }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    val quickServices = listOf("Coroa Zircônia", "Prótese Total", "PPR", "Faceta", "Placa Miorrelaxante", "Provisório")
    val quickShades = listOf("A1", "A2", "A3", "B1", "B2", "BL2")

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
            Text(
                text = if (isNew) "Novo Pedido" else "Editar Pedido",
                style = MaterialTheme.typography.titleLarge,
            )

            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = fichaCode,
                    onValueChange = { fichaCode = it.take(30) },
                    label = { Text("Ficha") },
                    singleLine = true,
                    modifier = Modifier.weight(0.9f).testTag("order_ficha_input"),
                )
                OutlinedTextField(
                    value = valueText,
                    onValueChange = { valueText = it },
                    label = { Text("Valor (R$)") },
                    placeholder = { Text("0,00") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.weight(1.1f).testTag("order_value_input"),
                )
            }

            // Client field + dropdown selector if clients exist
            Box(modifier = Modifier.fillMaxWidth()) {
                OutlinedTextField(
                    value = clientName,
                    onValueChange = {
                        clientName = it
                        clientId = ""
                    },
                    label = { Text("Cliente / Consultório") },
                    trailingIcon = {
                        if (clients.isNotEmpty()) {
                            TextButton(onClick = { clientMenuOpen = true }) { Text("Escolher") }
                        }
                    },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("order_client_input"),
                )
                DropdownMenu(expanded = clientMenuOpen, onDismissRequest = { clientMenuOpen = false }) {
                    clients.forEach { c ->
                        DropdownMenuItem(
                            text = { Text(c.name) },
                            onClick = {
                                clientId = c.id
                                clientName = c.name
                                clientMenuOpen = false
                            },
                        )
                    }
                }
            }

            OutlinedTextField(
                value = patientName,
                onValueChange = { patientName = it },
                label = { Text("Paciente") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth().testTag("order_patient_input"),
            )

            OutlinedTextField(
                value = serviceType,
                onValueChange = { serviceType = it },
                label = { Text("Tipo de Serviço") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth().testTag("order_service_input"),
            )
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                quickServices.forEach { svc ->
                    FilterChip(
                        selected = serviceType == svc,
                        onClick = { serviceType = svc },
                        label = { Text(svc) },
                    )
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = toothShade,
                    onValueChange = { toothShade = it.take(40) },
                    label = { Text("Cor / Escala") },
                    singleLine = true,
                    modifier = Modifier.weight(0.7f),
                )
                OutlinedTextField(
                    value = collaboratorName,
                    onValueChange = { collaboratorName = it.take(80) },
                    label = { Text("Responsável") },
                    singleLine = true,
                    modifier = Modifier.weight(1.3f),
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                quickShades.forEach { shade ->
                    FilterChip(
                        selected = toothShade == shade,
                        onClick = { toothShade = shade },
                        label = { Text(shade) },
                    )
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                IsoDatePickerField(
                    label = "Entrega",
                    dateIso = dueDateIso,
                    onDateSelected = { dueDateIso = it },
                    modifier = Modifier.weight(1.3f),
                )
                OutlinedTextField(
                    value = dueTime,
                    onValueChange = { dueTime = it.take(10) },
                    label = { Text("Hora") },
                    placeholder = { Text("16:00") },
                    singleLine = true,
                    modifier = Modifier.weight(0.7f),
                )
            }

            Text("Situação", style = MaterialTheme.typography.labelLarge)
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                OrderStatus.entries.forEach { st ->
                    FilterChip(
                        selected = status == st,
                        onClick = { status = st },
                        label = { Text(st.label) },
                    )
                }
            }

            Text("Etapa de Produção", style = MaterialTheme.typography.labelLarge)
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                ProductionStage.entries.forEach { stg ->
                    FilterChip(
                        selected = stage == stg,
                        onClick = { stage = stg },
                        label = { Text(stg.label) },
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text("Pagamento recebido", style = MaterialTheme.typography.bodyMedium)
                Switch(checked = paid, onCheckedChange = { paid = it })
            }

            OutlinedTextField(
                value = notes,
                onValueChange = { notes = it.take(600) },
                label = { Text("Observações técnicas (opcional)") },
                maxLines = 3,
                modifier = Modifier.fillMaxWidth(),
            )

            if (errorMsg != null) {
                Text(errorMsg ?: "", color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
            }

            Button(
                onClick = {
                    val cents = LabFormatters.parseCurrencyToCents(valueText)
                    when {
                        fichaCode.trim().isEmpty() -> errorMsg = "Informe o número da ficha."
                        clientName.trim().isEmpty() -> errorMsg = "Informe o cliente / consultório."
                        patientName.trim().isEmpty() -> errorMsg = "Informe o nome do paciente."
                        serviceType.trim().isEmpty() -> errorMsg = "Informe o tipo de serviço."
                        cents == null -> errorMsg = "Valor inválido. Use o formato 150,00."
                        else -> {
                            errorMsg = null
                            val order = LabOrder(
                                id = existingOrder?.id.orEmpty(),
                                fichaCode = fichaCode.trim(),
                                clientId = clientId,
                                clientName = clientName.trim(),
                                patientName = patientName.trim(),
                                serviceType = serviceType.trim(),
                                toothShade = toothShade.trim(),
                                stage = stage.name,
                                status = status.name,
                                valueCents = cents,
                                paid = paid,
                                collaboratorName = collaboratorName.trim(),
                                dueDateIso = dueDateIso,
                                dueTime = dueTime.trim(),
                                completedDateIso = existingOrder?.completedDateIso.orEmpty(),
                                notes = notes.trim(),
                            )
                            onSave(order, isNew && fichaCode.trim() == suggestedFicha)
                        }
                    }
                },
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth().height(50.dp).testTag("order_save_button"),
            ) {
                Text(if (isNew) "Salvar Pedido" else "Atualizar Pedido", fontWeight = FontWeight.SemiBold)
            }
        }
    }
}
