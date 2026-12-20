package com.example.data

import android.util.Log
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import org.json.JSONArray
import org.json.JSONObject

enum class OperationType(val value: String) {
    CREATE("create"),
    UPDATE("update"),
    DELETE("delete"),
    LIST("list"),
    GET("get"),
    WRITE("write"),
}

fun handleFirestoreError(
    exception: Throwable,
    operationType: OperationType,
    path: String?,
): String {
    val causes = generateSequence(exception) { it.cause }
    val rootError = causes.firstOrNull { it is FirebaseFirestoreException }
        ?: causes.firstOrNull { it !is CancellationException }
        ?: exception

    val currentUser = try {
        FirebaseAuth.getInstance().currentUser
    } catch (_: Exception) {
        null
    }

    val providerInfoList = currentUser?.providerData?.map { provider ->
        JSONObject().apply {
            put("providerId", provider.providerId)
            put("email", provider.email)
        }
    } ?: emptyList()

    val authInfoJson = JSONObject().apply {
        put("userId", currentUser?.uid)
        put("email", currentUser?.email)
        put("emailVerified", currentUser?.isEmailVerified)
        put("tenantId", currentUser?.tenantId)
        put("providerInfo", JSONArray(providerInfoList))
    }

    val errorInfoJson = JSONObject().apply {
        put("error", rootError.message ?: rootError.toString())
        put("operationType", operationType.value)
        put("path", path)
        put("authInfo", authInfoJson)
    }

    val jsonString = errorInfoJson.toString()
    Log.e("FirestoreError", "Firestore Error: $jsonString")
    return jsonString
}

fun userFriendlyFirestoreMessage(error: Throwable?): String {
    val root = error?.let { err ->
        generateSequence(err) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull() ?: err
    }
    return when {
        root is FirebaseFirestoreException && root.code == FirebaseFirestoreException.Code.PERMISSION_DENIED ->
            "Sem permissão para acessar estes dados. Verifique seu login."
        root is FirebaseFirestoreException && root.code == FirebaseFirestoreException.Code.UNAVAILABLE ->
            "Sem conexão com o servidor no momento. Tente novamente em instantes."
        root is FirebaseFirestoreException && root.code == FirebaseFirestoreException.Code.RESOURCE_EXHAUSTED ->
            "Limite diário de uso atingido. Tente novamente amanhã."
        !root?.localizedMessage.isNullOrBlank() -> root?.localizedMessage ?: "Erro inesperado."
        else -> "Não foi possível concluir a operação. Tente novamente."
    }
}
