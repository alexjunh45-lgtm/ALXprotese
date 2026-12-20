package com.example.data

import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

class LabRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth,
) {
    private fun requireUid(expectedUserId: String): String {
        val uid = auth.currentUser?.uid
            ?: throw IllegalStateException("Sessão expirada. Entre novamente com sua conta Google.")
        check(uid == expectedUserId) { "Usuário ativo mudou; operação cancelada." }
        return uid
    }

    private fun userDoc(uid: String) = db.collection("users").document(uid)
    private fun clientsCol(uid: String) = userDoc(uid).collection("clients")
    private fun ordersCol(uid: String) = userDoc(uid).collection("orders")
    private fun scheduleCol(uid: String) = userDoc(uid).collection("schedule")
    private fun expensesCol(uid: String) = userDoc(uid).collection("expenses")

    private fun <T> Flow<T>.logAndRethrow(uid: String, operation: OperationType, path: String): Flow<T> =
        catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            val toLog = firestoreError ?: (error as? Exception)
            if (toLog != null && auth.currentUser?.uid == uid) {
                handleFirestoreError(toLog, operation, path)
            }
            throw error
        }

    fun observeProfile(userId: String): Flow<UserProfile?> =
        userDoc(userId)
            .snapshots()
            .map { snapshot ->
                if (snapshot.exists()) {
                    snapshot.toObject(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                } else {
                    null
                }
            }
            .logAndRethrow(userId, OperationType.GET, "users/$userId")

    fun observeClients(userId: String): Flow<List<LabClient>> =
        clientsCol(userId)
            .snapshots()
            .map { snap ->
                snap.toObjects(LabClient::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedBy { it.name.lowercase() }
            }
            .logAndRethrow(userId, OperationType.LIST, "users/$userId/clients")

    fun observeOrders(userId: String): Flow<List<LabOrder>> =
        ordersCol(userId)
            .snapshots()
            .map { snap ->
                snap.toObjects(LabOrder::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedWith(compareBy<LabOrder> { it.dueDateIso }.thenByDescending { it.fichaCode })
            }
            .logAndRethrow(userId, OperationType.LIST, "users/$userId/orders")

    fun observeSchedule(userId: String): Flow<List<ScheduleEntry>> =
        scheduleCol(userId)
            .snapshots()
            .map { snap ->
                snap.toObjects(ScheduleEntry::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedWith(compareBy<ScheduleEntry> { it.dateIso }.thenBy { it.collaboratorName.lowercase() })
            }
            .logAndRethrow(userId, OperationType.LIST, "users/$userId/schedule")

    fun observeExpenses(userId: String): Flow<List<LabExpense>> =
        expensesCol(userId)
            .snapshots()
            .map { snap ->
                snap.toObjects(LabExpense::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedWith(compareBy<LabExpense> { it.paid }.thenBy { it.dueDateIso })
            }
            .logAndRethrow(userId, OperationType.LIST, "users/$userId/expenses")

    suspend fun ensureProfile(
        userId: String,
        displayName: String,
        email: String,
    ): Result<Unit> {
        val path = "users/$userId"
        return try {
            val uid = requireUid(userId)
            val snap = userDoc(uid).get().await()
            if (!snap.exists()) {
                val safeName = displayName.trim().ifBlank { "Técnico" }.take(80)
                val payload = mapOf(
                    "userId" to uid,
                    "displayName" to safeName,
                    "labName" to "LabPrótese",
                    "email" to email.trim().take(160),
                    "dailyGoalMinutes" to 480L,
                    "commissionPercent" to 0L,
                    "nextOrderSeq" to 100L,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
                userDoc(uid).set(payload).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun updateProfile(
        userId: String,
        displayName: String,
        labName: String,
        dailyGoalMinutes: Long,
        commissionPercent: Long,
    ): Result<Unit> {
        val path = "users/$userId"
        return try {
            val uid = requireUid(userId)
            val cleanName = displayName.trim().take(80)
            val cleanLab = labName.trim().take(100)
            require(cleanName.isNotEmpty()) { "Informe seu nome." }
            require(cleanLab.isNotEmpty()) { "Informe o nome do laboratório." }
            require(dailyGoalMinutes in 60L..1440L) { "Meta diária deve estar entre 1h e 24h." }
            require(commissionPercent in 0L..100L) { "Comissão deve estar entre 0% e 100%." }
            userDoc(uid).update(
                mapOf(
                    "displayName" to cleanName,
                    "labName" to cleanLab,
                    "dailyGoalMinutes" to dailyGoalMinutes,
                    "commissionPercent" to commissionPercent,
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun saveClient(userId: String, client: LabClient): Result<Unit> {
        val isNew = client.id.isBlank()
        var path = "users/$userId/clients"
        return try {
            val uid = requireUid(userId)
            val cleanName = client.name.trim().take(120)
            require(cleanName.isNotEmpty()) { "Informe o nome do cliente ou consultório." }
            val ref = if (isNew) clientsCol(uid).document() else clientsCol(uid).document(client.id)
            path = ref.path
            val base = mutableMapOf<String, Any>(
                "name" to cleanName,
                "contactName" to client.contactName.trim().take(100),
                "phone" to client.phone.trim().take(40),
                "email" to client.email.trim().take(160),
                "address" to client.address.trim().take(200),
                "notes" to client.notes.trim().take(500),
                "updatedAt" to FieldValue.serverTimestamp(),
            )
            if (isNew) {
                base["createdAt"] = FieldValue.serverTimestamp()
                ref.set(base).await()
            } else {
                ref.update(base).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, if (isNew) OperationType.CREATE else OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteClient(userId: String, clientId: String): Result<Unit> {
        val path = "users/$userId/clients/$clientId"
        return try {
            val uid = requireUid(userId)
            require(clientId.isNotBlank()) { "Cliente inválido." }
            clientsCol(uid).document(clientId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun saveOrder(
        userId: String,
        order: LabOrder,
        nextOrderSeqToBump: Long?,
    ): Result<Unit> {
        val isNew = order.id.isBlank()
        var path = "users/$userId/orders"
        return try {
            val uid = requireUid(userId)
            val cleanClient = order.clientName.trim().take(120)
            val cleanPatient = order.patientName.trim().take(120)
            val cleanService = order.serviceType.trim().take(100)
            val cleanFicha = order.fichaCode.trim().take(30)
            require(cleanFicha.isNotEmpty()) { "Informe o número da ficha." }
            require(cleanClient.isNotEmpty()) { "Informe o cliente." }
            require(cleanPatient.isNotEmpty()) { "Informe o paciente." }
            require(cleanService.isNotEmpty()) { "Informe o tipo de serviço." }
            require(order.valueCents in 0L..100_000_000L) { "Valor inválido." }
            require(LabFormatters.isValidIsoDate(order.dueDateIso)) { "Data de entrega inválida." }

            val statusEnum = OrderStatus.fromRaw(order.status)
            val stageEnum = ProductionStage.fromRaw(order.stage)
            val cleanCompleted = when {
                order.completedDateIso.isNotBlank() && LabFormatters.isValidIsoDate(order.completedDateIso) ->
                    order.completedDateIso
                statusEnum == OrderStatus.CONCLUIDO || statusEnum == OrderStatus.FATURADO ->
                    LabFormatters.todayIso()
                else -> ""
            }

            val ref = if (isNew) ordersCol(uid).document() else ordersCol(uid).document(order.id)
            path = ref.path
            val base = mutableMapOf<String, Any>(
                "fichaCode" to cleanFicha,
                "clientId" to order.clientId.trim().take(128),
                "clientName" to cleanClient,
                "patientName" to cleanPatient,
                "serviceType" to cleanService,
                "toothShade" to order.toothShade.trim().take(40),
                "stage" to stageEnum.name,
                "status" to statusEnum.name,
                "valueCents" to order.valueCents,
                "paid" to order.paid,
                "collaboratorName" to order.collaboratorName.trim().take(80),
                "dueDateIso" to order.dueDateIso,
                "dueTime" to order.dueTime.trim().take(10),
                "completedDateIso" to cleanCompleted,
                "notes" to order.notes.trim().take(600),
                "updatedAt" to FieldValue.serverTimestamp(),
            )
            if (isNew) {
                base["createdAt"] = FieldValue.serverTimestamp()
                val shouldBumpSeq = nextOrderSeqToBump != null &&
                    nextOrderSeqToBump in 1L..9_999_999L &&
                    userDoc(uid).get().await().exists()
                val batch = db.batch()
                batch.set(ref, base)
                if (shouldBumpSeq) {
                    batch.update(
                        userDoc(uid),
                        mapOf(
                            "nextOrderSeq" to nextOrderSeqToBump,
                            "updatedAt" to FieldValue.serverTimestamp(),
                        )
                    )
                }
                batch.commit().await()
            } else {
                ref.update(base).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, if (isNew) OperationType.CREATE else OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun quickUpdateOrderStatus(
        userId: String,
        orderIds: List<String>,
        newStatus: OrderStatus? = null,
        newStage: ProductionStage? = null,
        paid: Boolean? = null,
    ): Result<Unit> {
        val path = "users/$userId/orders"
        return try {
            val uid = requireUid(userId)
            val validIds = orderIds.filter { it.isNotBlank() }.distinct()
            if (validIds.isEmpty()) return Result.success(Unit)
            val batch = db.batch()
            validIds.forEach { orderId ->
                val updates = mutableMapOf<String, Any>("updatedAt" to FieldValue.serverTimestamp())
                if (newStatus != null) {
                    updates["status"] = newStatus.name
                    if (newStatus == OrderStatus.CONCLUIDO || newStatus == OrderStatus.FATURADO) {
                        updates["completedDateIso"] = LabFormatters.todayIso()
                    } else {
                        updates["completedDateIso"] = ""
                    }
                }
                if (newStage != null) updates["stage"] = newStage.name
                if (paid != null) updates["paid"] = paid
                batch.update(ordersCol(uid).document(orderId), updates)
            }
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteOrder(userId: String, orderId: String): Result<Unit> {
        val path = "users/$userId/orders/$orderId"
        return try {
            val uid = requireUid(userId)
            require(orderId.isNotBlank()) { "Pedido inválido." }
            ordersCol(uid).document(orderId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun upsertScheduleEntry(
        userId: String,
        collaboratorName: String,
        dateIso: String,
        minutes: Long,
        notes: String = "",
    ): Result<Unit> {
        val cleanName = collaboratorName.trim().take(80).ifBlank { "Bancada Principal" }
        val docId = "${dateIso}_${LabFormatters.sanitizeIdSegment(cleanName)}"
        val path = "users/$userId/schedule/$docId"
        return try {
            val uid = requireUid(userId)
            require(LabFormatters.isValidIsoDate(dateIso)) { "Data inválida." }
            require(minutes in 0L..1440L) { "Tempo deve estar entre 0 e 24h." }
            val ref = scheduleCol(uid).document(docId)
            val snap = ref.get().await()
            val payload = mutableMapOf<String, Any>(
                "collaboratorName" to cleanName,
                "dateIso" to dateIso,
                "minutes" to minutes,
                "notes" to notes.trim().take(300),
                "updatedAt" to FieldValue.serverTimestamp(),
            )
            if (snap.exists()) {
                ref.update(payload).await()
            } else {
                payload["createdAt"] = FieldValue.serverTimestamp()
                ref.set(payload).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun saveExpense(userId: String, expense: LabExpense): Result<Unit> {
        val isNew = expense.id.isBlank()
        var path = "users/$userId/expenses"
        return try {
            val uid = requireUid(userId)
            val cleanTitle = expense.title.trim().take(120)
            require(cleanTitle.isNotEmpty()) { "Informe a descrição da despesa." }
            require(expense.amountCents in 0L..100_000_000L) { "Valor inválido." }
            require(LabFormatters.isValidIsoDate(expense.dueDateIso)) { "Data de vencimento inválida." }
            val ref = if (isNew) expensesCol(uid).document() else expensesCol(uid).document(expense.id)
            path = ref.path
            val base = mutableMapOf<String, Any>(
                "title" to cleanTitle,
                "category" to ExpenseCategory.fromRaw(expense.category).name,
                "amountCents" to expense.amountCents,
                "dueDateIso" to expense.dueDateIso,
                "paid" to expense.paid,
                "notes" to expense.notes.trim().take(400),
                "updatedAt" to FieldValue.serverTimestamp(),
            )
            if (isNew) {
                base["createdAt"] = FieldValue.serverTimestamp()
                ref.set(base).await()
            } else {
                ref.update(base).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, if (isNew) OperationType.CREATE else OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun toggleExpensePaid(userId: String, expenseId: String, paid: Boolean): Result<Unit> {
        val path = "users/$userId/expenses/$expenseId"
        return try {
            val uid = requireUid(userId)
            require(expenseId.isNotBlank()) { "Despesa inválida." }
            expensesCol(uid).document(expenseId).update(
                mapOf(
                    "paid" to paid,
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteExpense(userId: String, expenseId: String): Result<Unit> {
        val path = "users/$userId/expenses/$expenseId"
        return try {
            val uid = requireUid(userId)
            require(expenseId.isNotBlank()) { "Despesa inválida." }
            expensesCol(uid).document(expenseId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }
}
