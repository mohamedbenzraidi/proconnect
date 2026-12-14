package com.mohamedbenzraidi.proconnect.data

/** Résultat d'un appel au backend, prêt à être affiché par l'interface. */
sealed interface ApiResult<out T> {
    data class Success<T>(val value: T) : ApiResult<T>

    /** [message] est affichable tel quel ; [fieldErrors] associe un champ du formulaire à son erreur. */
    data class Failure(
        val message: String,
        val fieldErrors: Map<String, String> = emptyMap(),
    ) : ApiResult<Nothing>
}

/** Rôles proposés à l'inscription publique (ADMIN est refusé par le backend). */
enum class Role { STUDENT, RECRUITER }
