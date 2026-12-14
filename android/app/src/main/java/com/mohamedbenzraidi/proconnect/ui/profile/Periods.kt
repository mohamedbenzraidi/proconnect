package com.mohamedbenzraidi.proconnect.ui.profile

// Le backend stocke les dates en texte libre. L'app saisit « MM/AAAA » et envoie « AAAA-MM ».

private val MONTHS = listOf("janv.", "févr.", "mars", "avr.", "mai", "juin", "juil.", "août", "sept.", "oct.", "nov.", "déc.")
private val STORED = Regex("""^(\d{4})-(0[1-9]|1[0-2])""")
private val TYPED = Regex("""^(0[1-9]|1[0-2])/(\d{4})$""")

/** « 2024-09 » → « sept. 2024 ». Une valeur dans un autre format est affichée telle quelle. */
fun displayMonth(value: String?): String? {
    if (value.isNullOrBlank()) return null
    val match = STORED.find(value) ?: return value
    return "${MONTHS[match.groupValues[2].toInt() - 1]} ${match.groupValues[1]}"
}

fun displayPeriod(start: String?, end: String?, isCurrent: Boolean): String? {
    val from = displayMonth(start)
    val to = if (isCurrent) "aujourd'hui" else displayMonth(end)
    return when {
        from != null && to != null -> "$from – $to"
        from != null -> "depuis $from"
        to != null -> "jusqu'à $to"
        else -> null
    }
}

/** Valeur stockée → valeur à éditer : « 2024-09 » → « 09/2024 ». */
fun toTypedMonth(value: String?): String {
    if (value.isNullOrBlank()) return ""
    val match = STORED.find(value) ?: return value
    return "${match.groupValues[2]}/${match.groupValues[1]}"
}

/** Valeur saisie → valeur stockée. `null` si vide ; lève une erreur de champ si le format est faux. */
fun parseTypedMonth(value: String): Result<String?> {
    val trimmed = value.trim()
    if (trimmed.isEmpty()) return Result.success(null)
    val match = TYPED.find(trimmed) ?: return Result.failure(IllegalArgumentException("Format attendu : MM/AAAA, par exemple 09/2024."))
    return Result.success("${match.groupValues[2]}-${match.groupValues[1]}")
}

/** « AAAA-MM » se compare correctement en ordre alphabétique. */
fun isBefore(start: String?, end: String?) = start == null || end == null || start <= end
