package com.appsfolder.livebridge.liveupdate

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class OtpCandidatePolicyTest {

    @Test
    fun rejectsCurrentEraYearsUnlessDirectlyInCodeTrigger() {
        val email = "security alert: password updated on 17 dec 2026. © 2026 example inc."
        val start = email.indexOf("2026")
        assertTrue(
            OtpCandidatePolicy.isLikelyCalendarYear(
                textLower = email,
                digits = "2026",
                start = start,
                endExclusive = start + 4,
                inTrigger = false
            )
        )
        assertFalse(
            OtpCandidatePolicy.isLikelyCalendarYear(
                textLower = "your verification code is 2026",
                digits = "2026",
                start = 26,
                endExclusive = 30,
                inTrigger = true
            )
        )
    }

    @Test
    fun rejectsRequestTicketAndReferenceNumbersInEnglishAndItalian() {
        val cases = listOf(
            "request #849201 has been received" to "849201",
            "richiesta n. 482910 confermata" to "482910",
            "numero della richiesta: 771234" to "771234",
            "support ticket #554321" to "554321",
            "pratica nr. 901234 aperta" to "901234",
            "ref: 654321" to "654321"
        )
        for ((text, number) in cases) {
            val start = text.indexOf(number)
            assertTrue(
                "Expected '$number' in '$text' to be rejected as request/ref",
                OtpCandidatePolicy.isLikelyRequestOrReferenceCandidate(
                    textLower = text,
                    start = start,
                    endExclusive = start + number.length
                )
            )
        }
    }

    @Test
    fun preservesActualOtpCodeEvenWhenMessageAlsoHasRequestNumber() {
        val text = "richiesta #849201 - il tuo codice di verifica è 593021"
        val reqStart = text.indexOf("849201")
        val otpStart = text.indexOf("593021")

        assertTrue(
            OtpCandidatePolicy.isLikelyRequestOrReferenceCandidate(
                textLower = text,
                start = reqStart,
                endExclusive = reqStart + 6
            )
        )
        assertFalse(
            OtpCandidatePolicy.isLikelyRequestOrReferenceCandidate(
                textLower = text,
                start = otpStart,
                endExclusive = otpStart + 6
            )
        )
    }
}
