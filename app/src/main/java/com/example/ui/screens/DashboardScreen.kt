package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.outlined.AccessTime
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.EditNote
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AttachMoney
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.LocalShipping
import androidx.compose.material.icons.rounded.People
import androidx.compose.material.icons.rounded.PrecisionManufacturing
import androidx.compose.material.icons.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.TaskAlt
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.AppTab
import com.example.data.DashboardPeriod
import com.example.data.LabFormatters
import com.example.data.LabOrder
import com.example.data.ScheduleEntry
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.KpiMetricCard
import com.example.ui.components.LabCard
import com.example.ui.components.MoneyMetricCard
import com.example.ui.components.StatusPill
import com.example.ui.components.WeeklyComparisonChart
import com.example.ui.theme.labColors
import com.example.viewmodel.DashboardMetrics

@Composable
fun DashboardScreen(
    greetingName: String,
    period: DashboardPeriod,
    metrics: DashboardMetrics,
    scheduleEntries: List<ScheduleEntry>,
    scheduleWeekStartIso: String,
    onPeriodSelected: (DashboardPeriod) -> Unit,
    onShiftWeek: (Int) -> Unit,
    onSaveScheduleEntry: (collaborator: String, dateIso: String, minutes: Long, notes: String) -> Unit,
    onNavigateTab: (AppTab) -> Unit,
    onOpenOrder: (LabOrder) -> Unit,
    onNewOrder: () -> Unit,
) {
    var periodMenuOpen by remember { mutableStateOf(false) }
    var editingSchedule by remember { mutableStateOf<Triple<String, String, ScheduleEntry?>?>(null) }
    val today = remember { LabFormatters.todayIso() }
    val weekDays = remember(scheduleWeekStartIso) { LabFormatters.weekDaysIso(scheduleWeekStartIso) }

    val collaborators = remember(scheduleEntries, greetingName) {
        val names = scheduleEntries.map { it.collaboratorName }.filter { it.isNotBlank() }.distinct()
        if (names.isEmpty()) listOf(greetingName.ifBlank { "Bancada Principal" }) else names
    }

    val scheduleLookup = remember(scheduleEntries) {
        scheduleEntries.associateBy { "${it.collaboratorName}|${it.dateIso}" }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        // Greeting + Period dropdown (matching reference top row)
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Bem-vindo de volta, ${greetingName.ifBlank { "Técnico" }}!",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = "Dashboard",
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.onBackground,
                    )
                }
                Box {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.labColors.border),
                        modifier = Modifier
                            .clickable { periodMenuOpen = true }
                            .testTag("dashboard_period_selector"),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = period.label,
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            Spacer(Modifier.width(4.dp))
                            Icon(
                                imageVector = Icons.Rounded.KeyboardArrowDown,
                                contentDescription = "Filtrar período",
                                modifier = Modifier.size(18.dp),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                    DropdownMenu(
                        expanded = periodMenuOpen,
                        onDismissRequest = { periodMenuOpen = false },
                    ) {
                        DashboardPeriod.entries.forEach { option ->
                            DropdownMenuItem(
                                text = { Text(option.label) },
                                onClick = {
                                    onPeriodSelected(option)
                                    periodMenuOpen = false
                                },
                            )
                        }
                    }
                }
            }
        }

        // KPI Row (Finalizados / Em Aberto / Atrasados)
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    KpiMetricCard(
                        title = "Pedidos Finalizados",
                        value = metrics.completedCount,
                        icon = Icons.Outlined.CheckCircle,
                        accentColor = MaterialTheme.labColors.success,
                        containerColor = MaterialTheme.labColors.successContainer,
                        modifier = Modifier.weight(1f),
                        onClick = { onNavigateTab(AppTab.ORDERS) },
                    )
                    KpiMetricCard(
                        title = "Pedidos em Aberto",
                        value = metrics.openCount,
                        icon = Icons.Outlined.EditNote,
                        accentColor = MaterialTheme.colorScheme.primary,
                        containerColor = MaterialTheme.colorScheme.primaryContainer,
                        modifier = Modifier.weight(1f),
                        onClick = { onNavigateTab(AppTab.ORDERS) },
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    KpiMetricCard(
                        title = "Pedidos Atrasados",
                        value = metrics.overdueCount,
                        icon = Icons.Outlined.ErrorOutline,
                        accentColor = MaterialTheme.labColors.danger,
                        containerColor = MaterialTheme.labColors.dangerContainer,
                        modifier = Modifier.weight(1f),
                        onClick = { onNavigateTab(AppTab.ORDERS) },
                    )
                    Button(
                        onClick = onNewOrder,
                        shape = RoundedCornerShape(18.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(74.dp)
                            .testTag("dashboard_new_order_button"),
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(22.dp))
                            Spacer(Modifier.height(2.dp))
                            Text("Novo Pedido", style = MaterialTheme.typography.labelLarge)
                        }
                    }
                }
            }
        }

        // Recebidas & A Receber callouts (from TELA_1)
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                MoneyMetricCard(
                    title = "Recebidas",
                    amountCents = metrics.receivedCents,
                    icon = Icons.Rounded.CheckCircle,
                    accentColor = MaterialTheme.labColors.success,
                    containerColor = MaterialTheme.labColors.successContainer,
                    modifier = Modifier.weight(1f),
                    onClick = { onNavigateTab(AppTab.FINANCE) },
                )
                MoneyMetricCard(
                    title = "A Receber",
                    amountCents = metrics.receivableCents,
                    icon = Icons.Rounded.AttachMoney,
                    accentColor = MaterialTheme.colorScheme.primary,
                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                    modifier = Modifier.weight(1f),
                    onClick = { onNavigateTab(AppTab.FINANCE) },
                )
            }
        }

        // Agenda de Produção Por Colaborador (from reference screenshots)
        item {
            LabCard(modifier = Modifier.fillMaxWidth()) {
                Column {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.weight(1f),
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.AccessTime,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = "Agenda de Produção",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconButton(
                                onClick = { onShiftWeek(-1) },
                                modifier = Modifier.testTag("schedule_prev_week"),
                            ) {
                                Icon(Icons.AutoMirrored.Rounded.KeyboardArrowLeft, contentDescription = "Semana anterior")
                            }
                            Text(
                                text = LabFormatters.isoToShortDate(scheduleWeekStartIso),
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary,
                            )
                            IconButton(
                                onClick = { onShiftWeek(1) },
                                modifier = Modifier.testTag("schedule_next_week"),
                            ) {
                                Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, contentDescription = "Próxima semana")
                            }
                        }
                    }

                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = "Toque em um dia para registrar suas horas trabalhadas.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(Modifier.height(10.dp))

                    collaborators.forEach { collab ->
                        Text(
                            text = collab,
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Spacer(Modifier.height(8.dp))
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            weekDays.forEach { dateIso ->
                                val entry = scheduleLookup["$collab|$dateIso"]
                                val mins = entry?.minutes ?: 0L
                                val isToday = dateIso == today
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = if (isToday) MaterialTheme.colorScheme.primaryContainer
                                    else MaterialTheme.colorScheme.surfaceVariant,
                                    modifier = Modifier
                                        .width(86.dp)
                                        .clickable { editingSchedule = Triple(collab, dateIso, entry) },
                                ) {
                                    Column(
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 10.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                    ) {
                                        Text(
                                            text = LabFormatters.isoToShortDate(dateIso),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = if (isToday) MaterialTheme.colorScheme.primary
                                            else MaterialTheme.colorScheme.onSurface,
                                            fontWeight = FontWeight.Bold,
                                        )
                                        Text(
                                            text = LabFormatters.isoToDayNameShort(dateIso),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                        Spacer(Modifier.height(4.dp))
                                        Text(
                                            text = LabFormatters.formatHoursMinutes(mins),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = if (mins > 0L) MaterialTheme.colorScheme.primary
                                            else MaterialTheme.colorScheme.onSurfaceVariant,
                                            fontWeight = FontWeight.SemiBold,
                                        )
                                    }
                                }
                            }
                        }
                        Spacer(Modifier.height(6.dp))
                    }
                }
            }
        }

        // Gráfico: Pedidos Finalizados Entre Semanas (matching reference chart)
        item {
            LabCard(modifier = Modifier.fillMaxWidth()) {
                Column {
                    Text(
                        text = "Pedidos Finalizados Entre Semanas",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = "Comparativo da semana anterior com a semana atual",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(Modifier.height(12.dp))
                    WeeklyComparisonChart(points = metrics.weeklyComparison)
                }
            }
        }

        // Entregas de Pedidos do Dia (header)
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = "Entregas do Dia e Atrasos",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onBackground,
                )
                TextButton(
                    onClick = { onNavigateTab(AppTab.ORDERS) },
                    modifier = Modifier.testTag("dashboard_see_all_deliveries"),
                ) {
                    Text("Ver mais +")
                }
            }
        }

        if (metrics.todayDeliveries.isEmpty()) {
            item {
                EmptyStateCard(
                    icon = Icons.Rounded.LocalShipping,
                    title = "Nenhuma entrega pendente hoje",
                    subtitle = "Crie um pedido ou acompanhe seus serviços na aba Pedidos.",
                    actionLabel = "Novo Pedido",
                    onAction = onNewOrder,
                )
            }
        } else {
            items(metrics.todayDeliveries.take(6), key = { it.id }) { order ->
                AnimatedVisibility(visible = true, enter = fadeIn()) {
                    LabCard(
                        onClick = { onOpenOrder(order) },
                        contentPadding = PaddingValues(14.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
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
                                    StatusPill(
                                        status = order.statusEnum,
                                        isOverdue = order.isOverdue(today),
                                    )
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
                            }
                            Column(horizontalAlignment = Alignment.End) {
                                Text(
                                    text = LabFormatters.isoToDisplayDate(order.dueDateIso),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (order.isOverdue(today)) MaterialTheme.labColors.danger
                                    else MaterialTheme.colorScheme.onSurfaceVariant,
                                    fontWeight = FontWeight.SemiBold,
                                )
                                if (order.dueTime.isNotBlank()) {
                                    Text(
                                        text = order.dueTime,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    text = LabFormatters.formatCurrency(order.valueCents),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.labColors.success,
                                    fontWeight = FontWeight.Bold,
                                )
                            }
                        }
                    }
                }
            }
        }

        // 6-step Lab Workflow strip (from TELA_5)
        item {
            Spacer(Modifier.height(2.dp))
            Text(
                text = "Fluxo do Laboratório",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onBackground,
            )
            Spacer(Modifier.height(8.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                WorkflowStepChip("1. Clientes", Icons.Rounded.People) { onNavigateTab(AppTab.CLIENTS) }
                WorkflowStepChip("2. Serviços", Icons.Rounded.ReceiptLong) { onNavigateTab(AppTab.ORDERS) }
                WorkflowStepChip("3. Produção", Icons.Rounded.PrecisionManufacturing) { onNavigateTab(AppTab.ORDERS) }
                WorkflowStepChip("4. Entrega", Icons.Rounded.TaskAlt) { onNavigateTab(AppTab.ORDERS) }
                WorkflowStepChip("5. Financeiro", Icons.Rounded.AttachMoney) { onNavigateTab(AppTab.FINANCE) }
                WorkflowStepChip("6. Relatórios", Icons.Rounded.BarChart) { onNavigateTab(AppTab.REPORTS) }
            }
            Spacer(Modifier.height(24.dp))
        }
    }

    editingSchedule?.let { (collab, dateIso, existing) ->
        ScheduleEntryDialog(
            collaboratorName = collab,
            dateIso = dateIso,
            existing = existing,
            onSave = { name, minutes, notes ->
                onSaveScheduleEntry(name, dateIso, minutes, notes)
                editingSchedule = null
            },
            onDismiss = { editingSchedule = null },
        )
    }
}

@Composable
private fun WorkflowStepChip(
    label: String,
    icon: ImageVector,
    onClick: () -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surface,
        border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.labColors.border),
        modifier = Modifier.clickable(onClick = onClick),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(30.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(MaterialTheme.colorScheme.primaryContainer),
                contentAlignment = Alignment.Center,
            ) {
                Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(16.dp))
            }
            Text(label, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurface)
        }
    }
}

@Composable
private fun ScheduleEntryDialog(
    collaboratorName: String,
    dateIso: String,
    existing: ScheduleEntry?,
    onSave: (name: String, minutes: Long, notes: String) -> Unit,
    onDismiss: () -> Unit,
) {
    var name by remember { mutableStateOf(collaboratorName) }
    var hoursText by remember { mutableStateOf(((existing?.minutes ?: 0L) / 60L).toString()) }
    var minsText by remember { mutableStateOf(((existing?.minutes ?: 0L) % 60L).toString()) }
    var notes by remember { mutableStateOf(existing?.notes.orEmpty()) }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Column {
                Text("Registrar Produção", style = MaterialTheme.typography.titleLarge)
                Text(
                    text = "${LabFormatters.isoToDisplayDate(dateIso)} · ${LabFormatters.isoToDayNameFull(dateIso)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Colaborador / Bancada") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = hoursText,
                        onValueChange = { hoursText = it.filter(Char::isDigit).take(2) },
                        label = { Text("Horas") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(1f),
                    )
                    OutlinedTextField(
                        value = minsText,
                        onValueChange = { minsText = it.filter(Char::isDigit).take(2) },
                        label = { Text("Minutos") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(1f),
                    )
                }
                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = { Text("Observação (opcional)") },
                    maxLines = 2,
                    modifier = Modifier.fillMaxWidth(),
                )
                if (errorMsg != null) {
                    Text(errorMsg ?: "", color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val h = hoursText.toLongOrNull() ?: 0L
                    val m = minsText.toLongOrNull() ?: 0L
                    val total = h * 60L + m
                    if (total !in 0L..1440L) {
                        errorMsg = "Total deve ser entre 0 e 24 horas."
                    } else {
                        onSave(name.trim().ifBlank { "Bancada Principal" }, total, notes.trim())
                    }
                }
            ) { Text("Salvar") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancelar") } },
    )
}
