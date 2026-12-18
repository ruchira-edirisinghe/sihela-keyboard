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
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import lk.sihela.keyboard.Prefs
import lk.sihela.keyboard.update.Updater
import lk.sihela.keyboard.settings.ui.GlowBackground
import lk.sihela.keyboard.settings.ui.LocalSettingFocus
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
    const val HELP = "help"
    const val UPDATES = "updates"
    const val WRITING = "writing"
    const val BACKUP = "backup"
    const val MY_WORDS = "my_words"
    const val CONVERT = "convert"
    const val SHORTCUTS = "shortcuts"
    const val PRIVACY = "privacy"
    const val TOP_BAR = "top_bar"
    val ALL = setOf(ONBOARDING, HOME, SETUP, CUSTOMIZE, OTP, TYPING, CLIPBOARD, GUIDE, HELP, UPDATES, WRITING, BACKUP, MY_WORDS, CONVERT, SHORTCUTS, PRIVACY, TOP_BAR)
}

/** Onboarding, setup, customisation and settings for the keyboard. */
class MainActivity : ComponentActivity() {
    /** Bumped on resume so setup statuses are re-checked after visiting system settings. */
    private val resumeTick = mutableIntStateOf(0)

    /** A screen asked for by the keyboard (e.g. its gear button opens "home"). */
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
        // Back from "Install unknown apps" (or anywhere) with an update waiting: install it.
        Updater.onAppVisible(this, true)
        // Look for a new version every time the app is opened (if the user allows it).
        if (Prefs(this).onboardingDone) Updater.autoCheck(this)
        lk.sihela.keyboard.update.UpdateNotifier.schedule(this)
    }

    override fun onPause() {
        Updater.onAppVisible(this, false)
        super.onPause()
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
    // A screen asked for from outside (the keyboard, or any app) only opens that screen. It never
    // marks onboarding done: Back from it lands on onboarding until the user has been through it.
    fun stackFor(screen: String?): List<String> {
        val base = if (prefs.onboardingDone) Screens.HOME else Screens.ONBOARDING
        return when (screen) {
            null -> listOf(base)
            Screens.HOME, Screens.ONBOARDING -> listOf(screen)
            else -> listOf(base, screen)
        }
    }
    // A small back stack: Help can open a screen, and Back returns to Help.
    var stack by rememberSaveable { mutableStateOf(stackFor(requested?.first)) }
    var forward by remember { mutableStateOf(true) }
    val screen = stack.last()
    LaunchedEffect(requested) {
        if (requested != null) {
            forward = true
            stack = stackFor(requested.first)
        }
    }
    // The settings search on Home: what was typed (kept when you come back) and the setting a
    // result points at, as (screen, row title).
    var query by rememberSaveable { mutableStateOf("") }
    var focus by remember { mutableStateOf<Pair<String, String>?>(null) }
    val open: (String) -> Unit = { focus = null; forward = true; stack = stack + it }
    val openSetting: (String, String?) -> Unit = { s, anchor ->
        focus = anchor?.let { s to it }
        forward = true
        stack = stack + s
    }
    val back: () -> Unit = { focus = null; forward = false; stack = stack.dropLast(1).ifEmpty { stackFor(null) } }
    BackHandler(enabled = stack.size > 1) { back() }

    AnimatedContent(
        targetState = screen,
        transitionSpec = {
            // Material's emphasised curve: a quick start and a long, soft landing.
            val ease = androidx.compose.animation.core.CubicBezierEasing(0.2f, 0f, 0f, 1f)
            val dir = if (forward) 1 else -1
            (slideInHorizontally(tween(380, easing = ease)) { it / 4 * dir } +
                fadeIn(tween(240, delayMillis = 40)) +
                androidx.compose.animation.scaleIn(tween(380, easing = ease), initialScale = 0.97f)) togetherWith
                (slideOutHorizontally(tween(380, easing = ease)) { -it / 10 * dir } + fadeOut(tween(150)))
        },
        label = "screen",
    ) { s ->
        CompositionLocalProvider(LocalSettingFocus provides focus?.takeIf { it.first == s }?.second) {
        when (s) {
            Screens.ONBOARDING -> Onboarding {
                prefs.onboardingDone = true
                lk.sihela.keyboard.update.WhatsNew.markSeen(ctx)
                stack = listOf(Screens.HOME)
                Updater.autoCheck(ctx)
            }
            Screens.SETUP -> SetupScreen(prefs, tick, back)
            Screens.CUSTOMIZE -> CustomizeScreen(prefs, back)
            Screens.OTP -> OtpScreen(prefs, tick, back)
            Screens.TYPING -> TypingScreen(prefs, back, open)
            Screens.CLIPBOARD -> ClipboardScreen(prefs, back)
            Screens.WRITING -> WritingToolsScreen(prefs, back)
            Screens.BACKUP -> BackupScreen(back)
            Screens.MY_WORDS -> MyWordsScreen(back)
            Screens.CONVERT -> ConvertScreen(onBack = back)
            Screens.SHORTCUTS -> ShortcutsScreen(prefs, back)
            Screens.PRIVACY -> PrivacyScreen(prefs, back)
            Screens.TOP_BAR -> TopBarScreen(prefs, back)
            Screens.GUIDE -> GuideScreen(back)
            Screens.HELP -> HelpScreen(back, open)
            Screens.UPDATES -> UpdatesScreen(prefs, tick, back)
            else -> HomeScreen(prefs, tick, open, openSetting, query) { query = it }
        }
        }
    }
}
