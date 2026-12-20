package com.example.ui.screens

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Analytics
import androidx.compose.material.icons.rounded.AccessTime
import androidx.compose.material.icons.rounded.Email
import androidx.compose.material.icons.rounded.Percent
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.LabFormatters
import com.example.data.LabOrder
import com.example.data.OrderStatus
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.LabCard
import com.example.ui.components.WeeklyComparisonChart
import com.example.ui.theme.labColors
import com.example.util.ServiceNotePrinter
import com.example.viewmodel.DashboardMetrics

@Composable
fun ReportsScreen(
    labName: String,
    dailyGoalMinutes: Long,
    commissionPercent: Long,
    orders: List<LabOrder>,
    metrics: DashboardMetrics,
) {
    val context = LocalContext.current
    val today = remember { LabFormatters.todayIso() }
    val weeklyGoalMinutes = (dailyGoalMinutes * 5L).coerceAtLeast(60L)
    val productivityRatio = (metrics.totalWeekMinutes.toFloat() / weeklyGoalMinutes.toFloat()).coerceIn(0f, 1f)

    val statusCounts = remember(orders, today) {
        val late = orders.count { it.isOverdue(today) }
        val open = orders.count { !it.isOverdue(today) && it.statusEnum == OrderStatus.ABERTO }
        val prod = orders.count { !it.isOverdue(today) && it.statusEnum == OrderStatus.EM_PRODUCAO }
        val done = orders.count { it.statusEnum == OrderStatus.CONCLUIDO || it.statusEnum == OrderStatus.FATURADO }
        listOf(
            Triple("Finalizados / Faturados", done, 0),
            Triple("Em Produção", prod, 1),
            Triple("Em Aberto", open, 2),
            Triple("Atrasados", late, 3),
        )
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Relatórios", style = MaterialTheme.typography.headlineMedium, color = MaterialTheme.colorScheme.onBackground)
                    Text(
                        "Curva ABC, produtividade, comissão e alertas",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                OutlinedButton(
                    onClick = { ServiceNotePrinter.shareAlertsSummaryByEmail(context, labName, metrics.alerts) },
                    shape = RoundedCornerShape(12.dp),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                ) {
                    Icon(Icons.Rounded.Email, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Resumo")
                }
            }
        }

        // Weekly productivity & Commission card
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                LabCard(modifier = Modifier.weight(1f), contentPadding = PaddingValues(14.dp)) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Icon(Icons.Rounded.AccessTime, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                            Text("Horas na Semana", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Text(
                            text = LabFormatters.formatHoursShort(metrics.totalWeekMinutes),
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.Bold,
                        )
                        LinearProgressIndicator(
                            progress = { productivityRatio },
                            modifier = Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(99.dp)),
                        )
                        Text(
                            text = "Meta seg–sex: ${LabFormatters.formatHoursShort(weeklyGoalMinutes)}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                LabCard(modifier = Modifier.weight(1f), contentPadding = PaddingValues(14.dp)) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Icon(Icons.Rounded.Percent, contentDescription = null, tint = MaterialTheme.labColors.success, modifier = Modifier.size(18.dp))
                            Text("Comissão ($commissionPercent%)", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Text(
                            text = LabFormatters.formatCurrency(metrics.estimatedCommissionCents),
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.labColors.success,
                        )
                        Text(
                            text = if (commissionPercent == 0L) "Ajuste em Perfil/Config." else "Sobre valores recebidos",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }

        // Weekly comparison bar chart
        item {
            LabCard(modifier = Modifier.fillMaxWidth()) {
                Column {
                    Text("Pedidos Finalizados Entre Semanas", style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.height(10.dp))
                    WeeklyComparisonChart(points = metrics.weeklyComparison)
                }
            }
        }

        // Status distribution donut chart
        item {
            LabCard(modifier = Modifier.fillMaxWidth()) {
                Column {
                    Text("Distribuição por Situação", style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.height(14.dp))
                    if (orders.isEmpty()) {
                        Text(
                            "Sem pedidos cadastrados ainda.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    } else {
                        val labColors = MaterialTheme.labColors
                        val palette = listOf(
                            labColors.success,
                            MaterialTheme.colorScheme.primary,
                            labColors.warning,
                            labColors.danger,
                        )
                        val total = orders.size.coerceAtLeast(1)
                        var reveal by remember { mutableStateOf(false) }
                        LaunchedEffect(orders) { reveal = true }
                        val progress by animateFloatAsState(
                            targetValue = if (reveal) 1f else 0f,
                            animationSpec = tween(durationMillis = 600, easing = FastOutSlowInEasing),
                            label = "donut_reveal",
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(20.dp),
                        ) {
                            Box(modifier = Modifier.size(120.dp), contentAlignment = Alignment.Center) {
                                Canvas(modifier = Modifier.fillMaxSize()) {
                                    val stroke = Stroke(width = 20.dp.toPx(), cap = StrokeCap.Butt)
                                    var startAngle = -90f
                                    statusCounts.forEach { (_, count, colorIdx) ->
                                        if (count > 0) {
                                            val sweep = (count.toFloat() / total) * 360f * progress
                                            drawArc(
                                                color = palette[colorIdx],
                                                startAngle = startAngle,
                                                sweepAngle = sweep,
                                                useCenter = false,
                                                style = stroke,
                                            )
                                            startAngle += sweep
                                        }
                                    }
                                }
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    Text(orders.size.toString(), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                                    Text("pedidos", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                statusCounts.forEach { (label, count, colorIdx) ->
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                    ) {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Box(modifier = Modifier.size(10.dp).clip(CircleShape).background(palette[colorIdx]))
                                            Spacer(Modifier.width(8.dp))
                                            Text(label, style = MaterialTheme.typography.bodySmall)
                                        }
                                        Text(count.toString(), style = MaterialTheme.typography.labelLarge)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // ABC curve of clients (matching TELA_2 "curva ABC de cliente")
        item {
            LabCard(modifier = Modifier.fillMaxWidth()) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Column {
                        Text("Curva ABC de Clientes", style = MaterialTheme.typography.titleMedium)
                        Text(
                            "Ranking dos consultórios por faturamento acumulado",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    if (metrics.abcCurve.isEmpty()) {
                        EmptyStateCard(
                            icon = Icons.Outlined.Analytics,
                            title = "Sem dados para Curva ABC",
                            subtitle = "Adicione pedidos com valor para ver quais clientes geram mais receita.",
                        )
                    } else {
                        metrics.abcCurve.forEach { row ->
                            val (tierBg, tierFg) = when (row.tier) {
                                "A" -> MaterialTheme.labColors.successContainer to MaterialTheme.labColors.success
                                "B" -> MaterialTheme.colorScheme.primaryContainer to MaterialTheme.colorScheme.primary
                                else -> MaterialTheme.colorScheme.surfaceVariant to MaterialTheme.colorScheme.onSurfaceVariant
                            }
                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier.weight(1f),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    ) {
                                        Surface(shape = RoundedCornerShape(6.dp), color = tierBg) {
                                            Text(
                                                text = row.tier,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = tierFg,
                                                fontWeight = FontWeight.Bold,
                                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
                                            )
                                        }
                                        Text(
                                            text = row.clientName,
                                            style = MaterialTheme.typography.titleSmall,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                    Text(
                                        text = "${LabFormatters.formatCurrency(row.totalCents)} (${row.sharePercent.toInt()}%)",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        fontWeight = FontWeight.SemiBold,
                                    )
                                }
                                LinearProgressIndicator(
                                    progress = { (row.sharePercent / 100f).coerceIn(0f, 1f) },
                                    color = tierFg,
                                    trackColor = MaterialTheme.colorScheme.surfaceVariant,
                                    modifier = Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(99.dp)),
                                )
                            }
                        }
                    }
                }
            }
            Spacer(Modifier.height(20.dp))
        }
    }
}
