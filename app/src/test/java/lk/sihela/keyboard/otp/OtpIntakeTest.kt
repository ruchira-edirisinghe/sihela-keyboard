package lk.sihela.keyboard.otp

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** A code must reach the keyboard in the same call that finds it, before any logging. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class OtpIntakeTest {
    private val ctx: Context = ApplicationProvider.getApplicationContext()
    private val seen = ArrayList<String?>()
    private val listener: () -> Unit = { seen += OtpStore.current()?.code }

    @After fun tearDown() {
        OtpStore.removeListener(listener)
        OtpStore.clear()
    }

    @Test fun codeReachesListenersAtOnce() {
        OtpStore.addListener(listener)
        val result = OtpIntake.process(ctx, "Your OTP is 482913. Do not share it.", "SMS", "Bank", null)
        assertEquals(OtpIntake.Result.CODE, result)
        // Already told, without running any queued work.
        assertEquals(listOf<String?>("482913"), seen)
        assertEquals("482913", OtpStore.current()?.code)
    }

    @Test fun logIsWrittenInTheBackground() {
        OtpIntake.process(ctx, "Your verification code is 771 042", "SMS", null, null)
        var entries = OtpLog.entries(ctx)
        val deadline = System.currentTimeMillis() + 5_000
        while (entries.isEmpty() && System.currentTimeMillis() < deadline) {
            Thread.sleep(20)
            entries = OtpLog.entries(ctx)
        }
        assertTrue(entries.isNotEmpty())
        assertEquals("Code ••••••", entries.first().message)
    }
}
