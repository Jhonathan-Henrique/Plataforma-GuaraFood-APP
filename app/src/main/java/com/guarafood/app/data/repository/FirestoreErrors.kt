package com.guarafood.app.data.repository

import android.util.Log
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.functions.FirebaseFunctionsException
import java.io.IOException
import kotlinx.coroutines.CancellationException

/** Executa [block] e devolve a mensagem para exibir em caso de falha, ou nulo se deu certo. */
suspend fun errorMessageOf(block: suspend () -> Unit): String? = try {
    block()
    null
} catch (e: CancellationException) {
    throw e
} catch (e: Exception) {
    Log.w("GuaraFoodData", "Falha ao acessar os dados", e)
    e.toMessage()
}

private const val NO_CONNECTION = "Sem conexão. Verifique sua internet e tente de novo."
private const val SESSION_PROBLEM =
    "Não foi possível concluir. Confira a data e a hora do aparelho e entre na conta de novo."
private const val UNKNOWN = "Algo deu errado. Tente de novo em instantes."

private fun Throwable.toMessage(): String {
    // Exceções lançadas dentro de uma transação chegam embrulhadas pelo Firestore.
    val causes = generateSequence(this) { it.cause }.take(5).toList()
    causes.filterIsInstance<FirebaseFunctionsException>().firstOrNull()?.let { return it.toMessage(causes) }
    return when (causes.filterIsInstance<FirebaseFirestoreException>().firstOrNull()?.code) {
        FirebaseFirestoreException.Code.UNAVAILABLE,
        FirebaseFirestoreException.Code.DEADLINE_EXCEEDED -> NO_CONNECTION
        FirebaseFirestoreException.Code.PERMISSION_DENIED,
        FirebaseFirestoreException.Code.UNAUTHENTICATED -> SESSION_PROBLEM
        else -> UNKNOWN
    }
}

private fun FirebaseFunctionsException.toMessage(causes: List<Throwable>): String = when (code) {
    // Recusas das nossas funções já vêm com uma frase pronta para o usuário.
    FirebaseFunctionsException.Code.FAILED_PRECONDITION,
    FirebaseFunctionsException.Code.INVALID_ARGUMENT,
    FirebaseFunctionsException.Code.PERMISSION_DENIED,
    FirebaseFunctionsException.Code.ABORTED -> message ?: UNKNOWN
    FirebaseFunctionsException.Code.UNAUTHENTICATED -> SESSION_PROBLEM
    FirebaseFunctionsException.Code.UNAVAILABLE,
    FirebaseFunctionsException.Code.DEADLINE_EXCEEDED -> NO_CONNECTION
    // Sem internet, a biblioteca informa INTERNAL e guarda o motivo verdadeiro na causa.
    else -> if (causes.any { it is IOException }) NO_CONNECTION else UNKNOWN
}
