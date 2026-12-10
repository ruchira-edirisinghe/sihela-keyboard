package lk.singlish.keyboard.otp

/**
 * Finds a one-time code in an SMS, notification or copied text.
 *
 * A 4–8 digit number (or "123 456" / "123-456") only counts when the text mentions a code
 * (OTP, verification, PIN, කේතය ...). Each candidate is scored by how close it is to such a
 * word, and pushed down when it looks like an amount, account/card number, date, time, year
 * or phone number. Pure Kotlin, unit tested.
 */
object OtpExtractor {
    private val keyword = Regex(
        "\\b(otp|one[- ]time|verification|verify|code|passcode|pass code|pin|password|auth\\w*|login|log in|" +
            "sign[- ]in|2fa|two[- ]factor|security|confirm\\w*|token)\\b|" +
            "කේත|කෙත|මුරපද|රහස් අංක|குறியீடு|கடவுச்சொல்",
        RegexOption.IGNORE_CASE,
    )
    private val candidate = Regex("\\d{3,4}[ -]\\d{3,4}|\\d{4,8}")
    private val moneyBefore = Regex(
        "(rs\\.?|lkr|usd|inr|eur|gbp|\\$|₨|€|£|amount|amt|balance|bal|total|paid|debited|credited|price|value)\\s*[:.]?\\s*$",
        RegexOption.IGNORE_CASE,
    )
    private val idBefore = Regex(
        "(ending( with| in)?|a/c|acct|account|card|no\\.?|ref\\w*|order|invoice|tel|call|hotline|phone|mobile|txn id|id)\\s*[:#.]?\\s*$",
        RegexOption.IGNORE_CASE,
    )
    private val moneyAfter = Regex("^\\s*(rs|lkr|usd|/=|\\.\\d\\d\\b)", RegexOption.IGNORE_CASE)
    /** Part of a longer grouped number such as a phone number "+94 77 123 4567". */
    private val groupedBefore = Regex("(\\+\\d{1,3}[ -]?|\\d[ -])$")
    private val groupedAfter = Regex("^[ -]\\d")

    fun hasKeyword(text: String): Boolean = keyword.containsMatchIn(text)

    /** Android 15+ replaces OTP notifications for untrusted listeners with this text. */
    fun isRedacted(text: String): Boolean {
        val t = text.lowercase()
        return "sensitive notification content hidden" in t || "notification content hidden" in t
    }

    fun extract(text: String): String? {
        if (text.isBlank() || !hasKeyword(text)) return null
        val keywordSpots = keyword.findAll(text).map { it.range }.toList()
        var best: String? = null
        var bestScore = Int.MIN_VALUE
        for (m in candidate.findAll(text)) {
            if (!boundaryOk(text, m.range.first, m.range.last)) continue
            val code = m.value.filter { it.isDigit() }
            if (code.length !in 4..8) continue
            var score = when (code.length) { 6 -> 2; 4, 5, 8 -> 1; else -> 0 }
            val distance = keywordSpots.minOf { r ->
                when {
                    r.last < m.range.first -> m.range.first - r.last
                    r.first > m.range.last -> r.first - m.range.last
                    else -> 0
                }
            }
            score += when {
                distance <= 40 -> 4
                distance <= 100 -> 2
                else -> 0
            }
            val before = text.substring(maxOf(0, m.range.first - 16), m.range.first)
            val after = text.substring(m.range.last + 1, minOf(text.length, m.range.last + 8))
            if (moneyBefore.containsMatchIn(before) || moneyAfter.containsMatchIn(after)) score -= 6
            if (idBefore.containsMatchIn(before)) score -= 5
            if (groupedBefore.containsMatchIn(before) || groupedAfter.containsMatchIn(after)) score -= 6
            if (code.length == 4 && (code.startsWith("19") || code.startsWith("20")) && distance > 20) score -= 3
            if (score > bestScore) { bestScore = score; best = code }
        }
        return if (bestScore >= 4) best else null
    }

    /** A copied text that is just a code, like "482913" or "G-482913". */
    fun bareCode(text: String): String? {
        val t = text.trim()
        Regex("^(?:[A-Z]{1,3}-)?(\\d{4,8})$").find(t)?.let { return it.groupValues[1] }
        Regex("^(\\d{3})[ -](\\d{3})$").find(t)?.let { return it.groupValues[1] + it.groupValues[2] }
        return null
    }

    private fun boundaryOk(text: String, first: Int, last: Int): Boolean {
        val p1 = text.getOrNull(first - 1)
        val p2 = text.getOrNull(first - 2)
        if (p1 != null) {
            if (p1.isLetterOrDigit()) return false
            if (p1 in "/.,:+#*" && p2?.isDigit() == true) return false // dates, decimals, times
            if (p1 == '-' && p2?.isLetterOrDigit() == true && p2.isDigit()) return false // ranges, phone numbers
            if (p1 == '+' || p1 == '#' || p1 == '*') return false
        }
        val n1 = text.getOrNull(last + 1)
        val n2 = text.getOrNull(last + 2)
        if (n1 != null) {
            if (n1.isLetterOrDigit() || n1 == '%') return false
            if (n1 in "/.,:-" && n2?.isDigit() == true) return false
        }
        return true
    }
}
