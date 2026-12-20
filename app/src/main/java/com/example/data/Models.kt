package com.example.data

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

enum class AppTab(val label: String) {
    DASHBOARD("Início"),
    ORDERS("Pedidos"),
    CLIENTS("Clientes"),
    FINANCE("Financeiro"),
    REPORTS("Relatórios"),
}

enum class DashboardPeriod(val label: String) {
    CURRENT_MONTH("Mês Atual"),
    CURRENT_WEEK("Esta Semana"),
    ALL_TIME("Todo Período"),
}

enum class OrderStatus(val label: String) {
    ABERTO("Aberto"),
    EM_PRODUCAO("Em Produção"),
    CONCLUIDO("Concluído"),
    FATURADO("Faturado");

    companion object {
        fun fromRaw(raw: String?): OrderStatus =
            entries.firstOrNull { it.name == raw } ?: ABERTO
    }
}

enum class ProductionStage(val label: String, val stepOrder: Int) {
    RECEBIDO("Recebido", 1),
    MODELAGEM("Modelagem", 2),
    ESCULTURA("Escultura", 3),
    ACABAMENTO("Acabamento", 4),
    PRONTO("Pronto", 5),
    ENTREGUE("Entregue", 6);

    companion object {
        fun fromRaw(raw: String?): ProductionStage =
            entries.firstOrNull { it.name == raw } ?: RECEBIDO
    }
}

enum class ExpenseCategory(val label: String) {
    MATERIAL("Material"),
    EQUIPAMENTO("Equipamento"),
    FIXO("Despesa Fixa"),
    ENTREGA("Entrega / Motoboy"),
    OUTROS("Outros");

    companion object {
        fun fromRaw(raw: String?): ExpenseCategory =
            entries.firstOrNull { it.name == raw } ?: OUTROS
    }
}

@Keep
@IgnoreExtraProperties
data class UserProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String = "",
    val labName: String = "LabPrótese",
    val email: String = "",
    val dailyGoalMinutes: Long = 480L,
    val commissionPercent: Long = 0L,
    val nextOrderSeq: Long = 100L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class LabClient(
    @DocumentId val id: String = "",
    val name: String = "",
    val contactName: String = "",
    val phone: String = "",
    val email: String = "",
    val address: String = "",
    val notes: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class LabOrder(
    @DocumentId val id: String = "",
    val fichaCode: String = "",
    val clientId: String = "",
    val clientName: String = "",
    val patientName: String = "",
    val serviceType: String = "",
    val toothShade: String = "",
    val stage: String = ProductionStage.RECEBIDO.name,
    val status: String = OrderStatus.ABERTO.name,
    val valueCents: Long = 0L,
    val paid: Boolean = false,
    val collaboratorName: String = "",
    val dueDateIso: String = "",
    val dueTime: String = "",
    val completedDateIso: String = "",
    val notes: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
) {
    val statusEnum: OrderStatus get() = OrderStatus.fromRaw(status)
    val stageEnum: ProductionStage get() = ProductionStage.fromRaw(stage)

    fun isOverdue(todayIso: String): Boolean {
        if (dueDateIso.isBlank()) return false
        return statusEnum != OrderStatus.CONCLUIDO &&
            statusEnum != OrderStatus.FATURADO &&
            dueDateIso < todayIso
    }

    fun isCompleted(): Boolean =
        statusEnum == OrderStatus.CONCLUIDO || statusEnum == OrderStatus.FATURADO
}

@Keep
@IgnoreExtraProperties
data class ScheduleEntry(
    @DocumentId val id: String = "",
    val collaboratorName: String = "",
    val dateIso: String = "",
    val minutes: Long = 0L,
    val notes: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class LabExpense(
    @DocumentId val id: String = "",
    val title: String = "",
    val category: String = ExpenseCategory.MATERIAL.name,
    val amountCents: Long = 0L,
    val dueDateIso: String = "",
    val paid: Boolean = false,
    val notes: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
) {
    val categoryEnum: ExpenseCategory get() = ExpenseCategory.fromRaw(category)

    fun isOverdue(todayIso: String): Boolean =
        !paid && dueDateIso.isNotBlank() && dueDateIso < todayIso
}

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

data class WeeklyBarPoint(
    val dayLabel: String,
    val previousCount: Int,
    val currentCount: Int,
)

data class ClientAbcRow(
    val clientName: String,
    val orderCount: Int,
    val totalCents: Long,
    val sharePercent: Float,
    val cumulativePercent: Float,
    val tier: String,
)

data class LabAlert(
    val id: String,
    val title: String,
    val subtitle: String,
    val severity: AlertSeverity,
    val targetTab: AppTab,
)

enum class AlertSeverity {
    CRITICAL,
    WARNING,
    INFO,
}
