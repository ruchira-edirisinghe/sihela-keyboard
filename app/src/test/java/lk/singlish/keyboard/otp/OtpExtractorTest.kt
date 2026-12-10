package lk.singlish.keyboard.otp

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class OtpExtractorTest {
    private fun x(s: String) = OtpExtractor.extract(s)

    @Test fun plainOtp() = assertEquals("482913", x("Your OTP for login is 482913. Do not share it with anyone."))
    @Test fun codeFirst() = assertEquals("123456", x("123456 is your Instagram code. Don't share it."))
    @Test fun googleStyle() = assertEquals("123456", x("G-123456 is your Google verification code."))
    @Test fun spacedCode() = assertEquals("123456", x("Your WhatsApp code: 123-456"))
    @Test fun spacedCode2() = assertEquals("908172", x("Your PayPal code is 908 172. Valid for 10 minutes."))
    @Test fun colonNoSpace() = assertEquals("5521", x("OTP:5521 for Dialog app"))
    @Test fun sinhala() = assertEquals("653421", x("ඔබගේ OTP කේතය 653421 වේ"))
    @Test fun sinhalaOnly() = assertEquals("7788", x("ඔබගේ තහවුරු කිරීමේ කේතය 7788"))

    @Test fun bankSmsIgnoresAmountAccountAndDate() =
        assertEquals("7781", x("Rs. 2500.00 debited from A/C XX1234 on 10/12/2026. OTP 7781 for txn"))

    @Test fun amountAfterCode() =
        assertEquals("849302", x("Your OTP is 849302 for transaction of LKR 15000.00 at Keells"))

    @Test fun emailBody() = assertEquals(
        "530118",
        x("Hi there,\nUse the verification code below to sign in.\n530118\nThis code expires in 15 minutes. Ref 2026"),
    )

    @Test fun noKeywordNoCode() {
        assertNull(x("Your order 556677 has shipped"))
        assertNull(x("Call 0112345678 for support"))
        assertNull(x("Meeting moved to 2026 budget review"))
    }

    @Test fun phoneNumberIsNotCode() = assertNull(x("Your code was sent to +94 77 123 4567"))

    @Test fun timesAndPercentagesIgnored() = assertNull(x("Security alert at 12:30, 95% done"))

    @Test fun redaction() = assertTrue(OtpExtractor.isRedacted("Sensitive notification content hidden"))

    @Test fun bareCodes() {
        assertEquals("482913", OtpExtractor.bareCode(" 482913 "))
        assertEquals("482913", OtpExtractor.bareCode("G-482913"))
        assertEquals("482913", OtpExtractor.bareCode("482 913"))
        assertNull(OtpExtractor.bareCode("hello 482913"))
        assertNull(OtpExtractor.bareCode("12"))
    }
}
