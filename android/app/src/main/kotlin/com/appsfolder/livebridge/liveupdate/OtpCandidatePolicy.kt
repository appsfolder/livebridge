package com.appsfolder.livebridge.liveupdate

/**
 * Pure filtering heuristics to prevent OTP extraction from picking up calendar years (e.g. 2026)
 * or request/ticket/reference IDs in emails and notifications.
 */
internal object OtpCandidatePolicy {

    private val yearDateContextPattern = Regex(
        "(?:©|\\(c\\)|copyright|all\\s+rights\\s+reserved|tutti\\s+i\\s+diritti|" +
            "\\b(?:jan(?:uary)?|feb(?:ruary)?|mar(?:ch)?|apr(?:il)?|may|jun(?:e)?|jul(?:y)?|" +
            "aug(?:ust)?|sep(?:t(?:ember)?)?|oct(?:ober)?|nov(?:ember)?|dec(?:ember)?|" +
            "gen(?:naio)?|feb(?:braio)?|mar(?:zo)?|apr(?:ile)?|mag(?:gio)?|giu(?:gno)?|" +
            "lug(?:lio)?|ago(?:sto)?|set(?:tembre)?|ott(?:obre)?|nov(?:embre)?|dic(?:embre)?)\\b)",
        RegexOption.IGNORE_CASE
    )

    private val immediateOtpLabelPattern = Regex(
        "(?:\\bcode\\b|\\bcodice\\b|\\bc[óo]digo\\b|\\botp\\b|\\bpin\\b|\\bpasscode\\b|\\btoken\\b|\\bkode\\b|\\bкод\\b)" +
            "(?:\\s+(?:di\\s+)?(?:verifica|sicurezza|accesso|conferma|monouso|temporaneo|verification|security|login|otp))?" +
            "\\s*(?:è|e'|is|:|-|#)?\\s*$",
        RegexOption.IGNORE_CASE
    )

    private val requestOrReferencePrefixPattern = Regex(
        "(?:\\b(?:request|req|richiesta|ticket|case|pratica|reference|ref|riferimento|rif|" +
            "invoice|fattura|receipt|ricevuta|tracking|spedizione|transaction|transazione|" +
            "booking|prenotazione|order|ordine|account|customer|cliente|support|assistenza|" +
            "claim|reclamo|report|segnalazione|protocollo|protocol)\\b" +
            "(?:\\s+(?:id|no|num|number|numero|n|nr))?|" +
            "\\b(?:numero\\s+(?:di\\s+|della\\s+|del\\s+)?(?:richiesta|pratica|ticket|ordine|riferimento|protocollo))|" +
            "\\b(?:request|ticket|case|order|ref|reference|tracking|transaction|account)\\s*(?:id|#|no\\.?|number)|" +
            "(?:^|[\\s(\\[])(?:id|n°|nr|rif)\\.?)" +
            "\\s*(?:[:#№-]|n\\.?|no\\.?|nr\\.?|n°)?\\s*$",
        RegexOption.IGNORE_CASE
    )

    fun isLikelyCalendarYear(
        textLower: String,
        digits: String,
        start: Int,
        endExclusive: Int,
        inTrigger: Boolean
    ): Boolean {
        if (inTrigger || digits.length != 4) {
            return false
        }
        val year = digits.toIntOrNull() ?: return false
        if (year in 2020..2035) {
            return true
        }
        if (year !in 1900..2099) {
            return false
        }
        val prevChar = if (start > 0) textLower[start - 1] else null
        val nextChar = if (endExclusive < textLower.length) textLower[endExclusive] else null
        if (prevChar in setOf('/', '-', '.') || nextChar in setOf('/', '-', '.')) {
            return true
        }
        val windowStart = (start - 28).coerceAtLeast(0)
        val windowEnd = (endExclusive + 28).coerceAtMost(textLower.length)
        return yearDateContextPattern.containsMatchIn(textLower.substring(windowStart, windowEnd))
    }

    fun isLikelyRequestOrReferenceCandidate(
        textLower: String,
        start: Int,
        endExclusive: Int
    ): Boolean {
        val lineStart = textLower.lastIndexOf('\n', (start - 1).coerceAtLeast(0))
            .let { if (it < 0) 0 else it + 1 }
        val prefixStart = (start - 48).coerceAtLeast(lineStart)
        val prefix = textLower.substring(prefixStart, start)
        if (prefix.isBlank()) {
            return false
        }
        if (immediateOtpLabelPattern.containsMatchIn(prefix)) {
            return false
        }
        return requestOrReferencePrefixPattern.containsMatchIn(prefix)
    }
}
