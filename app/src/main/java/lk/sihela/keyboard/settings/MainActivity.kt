package lk.sihela.keyboard.settings

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import lk.sihela.keyboard.Prefs
import lk.sihela.keyboard.settings.ui.GlowBackground
import lk.sihela.keyboard.settings.ui.SihelaTheme

/** Screens of the settings app. */
object Screens {
    const val ONBOARDING = "onboarding"
    const val HOME = "home"
    const val SETUP = "setup"
    const val CUSTOMIZE = "customize"
    const val OTP = "otp"
    const val TYPING = "typing"
    const val CLIPBOARD = "clipboard"
    const val GUIDE = "guide"
    val ALL = setOf(ONBOARDING, HOME, SETUP, CUSTOMIZE, OTP, TYPING, CLIPBOARD, GUIDE)
}

/** Onboarding, setup, customisation and settings for the keyboard. */
class MainActivity : ComponentActivity() {
    /** Bumped on resume so setup statuses are re-checked after visiting system settings. */
    private val resumeTick = mutableIntStateOf(0)

    /** A screen asked for by the keyboard (e.g. its palette button opens "customize"). */
    private val requested = mutableStateOf<Pair<String, Long>?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.auto(android.graphics.Color.TRANSPARENT, android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.auto(android.graphics.Color.TRANSPARENT, android.graphics.Color.TRANSPARENT),
        )
        super.onCreate(savedInstanceState)
        if (savedInstanceState == null) takeRequest(intent)
        setContent {
            SihelaTheme {
                GlowBackground { App(resumeTick.intValue, requested.value) }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        takeRequest(intent)
    }

    private fun takeRequest(intent: Intent?) {
        val screen = intent?.getStringExtra("screen")?.takeIf { it in Screens.ALL } ?: return
        requested.value = screen to System.nanoTime()
    }

    override fun onResume() {
        super.onResume()
        resumeTick.intValue++
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        // The keyboard picker is a dialog: re-check when it closes.
        if (hasFocus) resumeTick.intValue++
    }
}

@Composable
private fun App(tick: Int, requested: Pair<String, Long>?) {
    val ctx = LocalContext.current
    val prefs = remember { Prefs(ctx) }
    var screen by rememberSaveable {
        mutableStateOf(requested?.first ?: if (prefs.onboardingDone) Screens.HOME else Screens.ONBOARDING)
    }
    LaunchedEffect(requested) {
        if (requested != null) {
            prefs.onboardingDone = true
            screen = requested.first
        }
    }
    val back: () -> Unit = { screen = Screens.HOME }
    BackHandler(enabled = screen != Screens.HOME && screen != Screens.ONBOARDING) { back() }

    AnimatedContent(
        targetState = screen,
        transitionSpec = {
            val forward = initialState == Screens.HOME || initialState == Screens.ONBOARDING
            val dir = if (forward) 1 else -1
            (slideInHorizontally(tween(260)) { it / 6 * dir } + fadeIn(tween(220))) togetherWith
                (slideOutHorizontally(tween(260)) { -it / 6 * dir } + fadeOut(tween(160)))
        },
        label = "screen",
    ) { s ->
        when (s) {
            Screens.ONBOARDING -> Onboarding { prefs.onboardingDone = true; screen = Screens.HOME }
            Screens.SETUP -> SetupScreen(tick, back)
            Screens.CUSTOMIZE -> CustomizeScreen(prefs, back)
            Screens.OTP -> OtpScreen(prefs, tick, back)
            Screens.TYPING -> TypingScreen(prefs, back)
            Screens.CLIPBOARD -> ClipboardScreen(prefs, back)
            Screens.GUIDE -> GuideScreen(back)
            else -> HomeScreen(prefs, tick) { screen = it }
        }
    }
}
