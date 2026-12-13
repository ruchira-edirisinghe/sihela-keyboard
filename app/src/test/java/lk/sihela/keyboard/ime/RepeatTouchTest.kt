package lk.sihela.keyboard.ime

import android.os.Looper
import android.os.SystemClock
import android.view.MotionEvent
import android.view.View
import android.widget.FrameLayout
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import java.time.Duration

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class RepeatTouchTest {
    @Test fun accessibilityClicksWorkAndRepeatsStopWhenTheButtonGoes() {
        val activity = Robolectric.buildActivity(android.app.Activity::class.java).setup().get()
        val root = FrameLayout(activity)
        activity.setContentView(root)
        val button = View(ApplicationProvider.getApplicationContext())
        root.addView(button)
        var n = 0
        RepeatTouch.attach(button) { n++ }

        // TalkBack presses with a click.
        button.performClick()
        assertEquals(1, n)

        // Held: fires, then repeats; removed while held: stops without an UP.
        val t = SystemClock.uptimeMillis()
        button.dispatchTouchEvent(MotionEvent.obtain(t, t, MotionEvent.ACTION_DOWN, 1f, 1f, 0))
        assertEquals(2, n)
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(520))
        val whileHeld = n
        assert(whileHeld > 2)
        root.removeView(button)
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(1000))
        assertEquals(whileHeld, n)
    }
}
