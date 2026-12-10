package io.nekohasekai.sfa.ash

/** Разбор и форматирование короткого ключа вида ASH-XXXX-XXXX-XXXX. */
object AshKey {
    private val PATTERN = Regex("ASH-[A-HJ-NP-Z2-9]{4}(?:-[A-HJ-NP-Z2-9]{4}){2}")
    private const val BODY_LENGTH = 12
    private const val RAW_LENGTH = 15 // ASH + 12 символов

    /** Ищет ключ в произвольном тексте (например, в скопированном сообщении). */
    fun parse(raw: String?): String? {
        val text = raw?.trim().orEmpty()
        if (text.isEmpty()) return null
        PATTERN.find(text.uppercase())?.let { return it.value }

        // Ключ без дефисов или с лишними символами вокруг.
        val loose = filterRaw(text)
        if (loose.length == RAW_LENGTH && loose.startsWith("ASH")) {
            return canonical(loose)
        }
        return null
    }

    fun isSubscriptionLink(raw: String?): Boolean {
        val text = raw?.trim().orEmpty()
        return text.startsWith("http://", ignoreCase = true) ||
            text.startsWith("https://", ignoreCase = true)
    }

    /** Оставляет только символы ключа: ввод не переформатируется на ходу. */
    fun filterRaw(value: String): String =
        value.uppercase().filter { it.isDigit() || it in 'A'..'Z' }.take(RAW_LENGTH)

    /** ASHM5NNAAS72HAS -> ASH-M5NN-AAS7-2HAS */
    fun canonical(raw: String): String {
        val cleaned = filterRaw(raw)
        if (cleaned.length <= 3) return cleaned
        val prefix = cleaned.take(3)
        val body = cleaned.drop(3).chunked(4).joinToString("-")
        return "$prefix-$body"
    }

    fun isComplete(value: String): Boolean {
        val raw = filterRaw(value)
        return raw.length == RAW_LENGTH && raw.startsWith("ASH") &&
            raw.drop(3).all { it.isDigit() || it in 'A'..'H' || it in 'J'..'N' || it in 'P'..'Z' }
    }

    /** Позиция дефиса в отображаемой строке: после ASH и далее каждые 4 символа. */
    fun dashesBefore(offset: Int): Int = when {
        offset <= 3 -> 0
        else -> 1 + (offset - 4) / 4
    }
}
