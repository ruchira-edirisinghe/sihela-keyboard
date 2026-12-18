package lk.sihela.keyboard.settings

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.widthIn
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.PlatformImeOptions
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import lk.sihela.keyboard.Prefs
import lk.sihela.keyboard.R
import lk.sihela.keyboard.ime.Icon
import lk.sihela.keyboard.ime.KeyboardStyle
import lk.sihela.keyboard.ime.KeyboardTheme
import lk.sihela.keyboard.settings.ui.AccentHeadline
import lk.sihela.keyboard.settings.ui.Glass
import lk.sihela.keyboard.settings.ui.fadingEdges
import lk.sihela.keyboard.settings.ui.KeyboardPreview
import lk.sihela.keyboard.settings.ui.LineIcon
import lk.sihela.keyboard.settings.ui.LocalSihela
import lk.sihela.keyboard.settings.ui.NavRow
import lk.sihela.keyboard.settings.ui.PillButton
import lk.sihela.keyboard.settings.ui.SectionLabel
import lk.sihela.keyboard.settings.ui.SmallPill
import lk.sihela.keyboard.settings.ui.Soft
import lk.sihela.keyboard.settings.ui.TextInputDialog
import lk.sihela.keyboard.settings.ui.TextLink
import lk.sihela.keyboard.settings.ui.Title

@Composable
fun HomeScreen(
    prefs: Prefs,
    tick: Int,
    open: (String) -> Unit,
    openSetting: (String, String?) -> Unit = { s, _ -> open(s) },
    query: String = "",
    onQuery: (String) -> Unit = {},
) {
    val ctx = LocalContext.current
    val c = LocalSihela.current
    val setup = rememberSetup(tick, prefs)
    val next = setup.next
    val style = remember(tick) { KeyboardStyle.load(ctx, prefs) }
    val theme = style.theme
    var name by remember { mutableStateOf(prefs.userName) }
    var editingName by remember { mutableStateOf(false) }
    var news by remember { mutableStateOf(lk.sihela.keyboard.update.WhatsNew.takeUnseen(ctx)) }

    news?.let { WhatsNewDialog(it, name) { news = null } }

    // Installs from before onboarding asked for a name: ask once, after any "What's new".
    LaunchedEffect(news) {
        if (news == null && !prefs.nameAsked) {
            prefs.nameAsked = true
            if (name.isEmpty()) editingName = true
        }
    }

    // Android 13+: ask once for notifications, so a new version can be announced.
    val notifPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { }
    LaunchedEffect(Unit) {
        if (android.os.Build.VERSION.SDK_INT >= 33 && !prefs.notificationsAsked &&
            lk.sihela.keyboard.update.UpdateNotifier.enabled(prefs) && !lk.sihela.keyboard.update.UpdateNotifier.allowed(ctx)
        ) {
            prefs.notificationsAsked = true
            notifPermission.launch(android.Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    if (editingName) {
        TextInputDialog(
            "Your name", "Name", initial = name, icon = Icon.EDIT,
            note = "What සිhela calls you, like ආයුබෝවන්, Nimal! It stays on this phone. Leave it empty for none.",
            check = { _, _ -> null },
            onConfirm = { a, _ -> prefs.userName = a; name = prefs.userName },
            onDismiss = { editingName = false },
        )
    }

    val scroll = rememberScrollState()
    val focusManager = LocalFocusManager.current
    // Results start at the top; Back clears the search before it leaves the app.
    LaunchedEffect(query.isBlank()) { scroll.scrollTo(0) }
    androidx.activity.compose.BackHandler(enabled = query.isNotEmpty()) { onQuery(""); focusManager.clearFocus() }

    Box(Modifier.fillMaxSize()) {
    Column(
        Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing)
            .fadingEdges(scroll, 40.dp).verticalScroll(scroll).padding(start = 20.dp, end = 20.dp, top = 10.dp, bottom = 96.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Image(painterResource(R.drawable.sihela_logo), null, Modifier.size(44.dp).clip(RoundedCornerShape(12.dp)))
            Spacer(Modifier.width(10.dp))
            Text("සිhela", color = c.text, fontSize = 22.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
            StatusPill(setup.keyboardReady)
        }

        if (query.isNotBlank()) {
            SearchResults(query, onOpen = { e ->
                if (e.screen == SettingsSearch.NAME) editingName = true else openSetting(e.screen, e.anchor)
            }, onHelp = { open(Screens.HELP) })
        } else {
            if (name.isNotEmpty()) Soft("ආයුබෝවන්, $name!", size = 15)
            if (next != null && !setup.keyboardReady) {
                AccentHeadline("Let's get you\n", "typing", align = androidx.compose.ui.text.style.TextAlign.Start, size = 30)
            } else {
                AccentHeadline("Type Sinhala the way\nit ", "sounds", align = androidx.compose.ui.text.style.TextAlign.Start, size = 30)
                Soft("Singlish in, සිංහල out. Switch language with EN | සිං at the top left of the keyboard.")
            }

            UpdateBanner { open(Screens.UPDATES) }

            if (next != null) {
                NextStepCard(setup, next) { open(Screens.SETUP) }
                if (setup.needsRestrictedHelp) RestrictedHelp(setup.smsBlocked)
            }

            Glass(Modifier.fillMaxWidth(), strong = true, padding = 12.dp) {
                KeyboardPreview(
                    style, prefs.heightScale.coerceAtMost(1f), showOtp = true,
                    numberRow = prefs.numberRow, showHints = prefs.showHints,
                    wijesekara = prefs.sinhalaLayout == "wijesekara",
                )
                Spacer(Modifier.height(12.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f).padding(start = 4.dp)) {
                        Title(theme.name, size = 15)
                        Soft(if (KeyboardStyle.isNight(ctx)) "Your dark keyboard" else "Your light keyboard", size = 12)
                    }
                    SmallPill("Customize", filled = true) { open(Screens.CUSTOMIZE) }
                }
            }

            SectionLabel("Make it yours")
            Glass(Modifier.fillMaxWidth(), padding = 10.dp) {
                NavRow(Icon.PALETTE, "Themes and keys", "Colours, key shape, glass, sounds, photo") { open(Screens.CUSTOMIZE) }
                NavRow(Icon.APPS, "Top bar", "Choose the buttons above the keys") { open(Screens.TOP_BAR) }
                NavRow(Icon.EDIT, "Your name", name.ifEmpty { "Tell සිhela what to call you" }) { editingName = true }
                NavRow(Icon.TEXT, "Typing", (if (prefs.swipeTyping) "Swipe typing on" else "Swipe typing off") + " · prediction, autocorrect, voice") { open(Screens.TYPING) }
                NavRow(Icon.BOOK, "My words", "Every learned word: search, edit or delete") { open(Screens.MY_WORDS) }
                NavRow(Icon.KEYBOARD, "Text shortcuts", "Type @addr, get your whole address") { open(Screens.SHORTCUTS) }
            }
            SectionLabel("Features")
            Glass(Modifier.fillMaxWidth(), padding = 10.dp) {
                NavRow(Icon.KEY, "OTP codes", "Codes from SMS, WhatsApp and email above the keys") { open(Screens.OTP) }
                NavRow(Icon.CLIPBOARD, "Clipboard", "Copied text history and pins") { open(Screens.CLIPBOARD) }
                NavRow(Icon.SPARKLE, "Writing tools", if (prefs.aiTools) "On · rewrite, proofread, summarise" else "Rewrite, proofread and summarise with on-device AI") { open(Screens.WRITING) }
                NavRow(Icon.GLOBE, "Singlish ⇄ සිංහල", "Convert a message, paste or share it in") { open(Screens.CONVERT) }
                NavRow(Icon.BOOK, "Singlish guide", "Which keys make which letters") { open(Screens.GUIDE) }
            }
            SectionLabel("Help and app")
            Glass(Modifier.fillMaxWidth(), padding = 10.dp) {
                NavRow(Icon.KEYBOARD, "Setup", if (setup.complete) "All steps done" else "${setup.doneCount} of ${setup.steps.size} steps done",
                    if (setup.complete) null else "${setup.doneCount}/${setup.steps.size}") { open(Screens.SETUP) }
                NavRow(Icon.SEARCH, "Help", "Answers to common questions") { open(Screens.HELP) }
                NavRow(Icon.SHIELD, "Privacy", "What's kept on this phone, and what isn't") { open(Screens.PRIVACY) }
                NavRow(Icon.SAVE, "Backup and restore", "Move settings and learned words to a new phone") { open(Screens.BACKUP) }
                NavRow(Icon.FORWARD, "Updates and about", "Version ${lk.sihela.keyboard.update.Updater.currentVersion(ctx)}",
                    if (lk.sihela.keyboard.update.Updater.available != null) "New" else null) { open(Screens.UPDATES) }
            }

            if (setup.keyboardReady) {
                SectionLabel("Try it")
                TryField()
            }

            // With the online writing tools on, what a tool runs on goes to Google: the badge says so.
            val online = remember(tick) { prefs.aiTools && prefs.aiOnline && lk.sihela.keyboard.ai.GeminiKey.has(ctx) }
            PrivacyBadge(online) { open(Screens.PRIVACY) }
        }
    }
    // Floating at the bottom centre, as in One UI's Settings; it rides up above the keyboard.
    SettingsSearchBox(
        query, onQuery,
        Modifier.align(Alignment.BottomCenter)
            .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Bottom + WindowInsetsSides.Horizontal))
            .padding(start = 20.dp, end = 20.dp, bottom = 14.dp),
    )
    }
}

/**
 * The settings search: a pill floating at the bottom of Home. It opens out to the full width
 * when tapped, and finds any setting by name or by what it does.
 */
@Composable
private fun SettingsSearchBox(query: String, onQuery: (String) -> Unit, modifier: Modifier = Modifier) {
    val c = LocalSihela.current
    val focusManager = LocalFocusManager.current
    var focused by remember { mutableStateOf(false) }
    val wide = focused || query.isNotEmpty()
    val width by androidx.compose.animation.core.animateDpAsState(
        if (wide) 1000.dp else 230.dp,
        androidx.compose.animation.core.spring(dampingRatio = 0.85f, stiffness = 500f),
        label = "search width",
    )
    // Solid, so the page scrolling under it doesn't show through the text.
    val surface = if (c.dark) androidx.compose.ui.graphics.Color(0xFF2B2542) else androidx.compose.ui.graphics.Color.White
    Row(
        modifier.widthIn(max = width).fillMaxWidth()
            .shadow(14.dp, CircleShape, ambientColor = c.cta, spotColor = c.cta)
            .clip(CircleShape).background(surface)
            .border(1.dp, c.rim, CircleShape)
            .padding(start = 18.dp, end = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        LineIcon(Icon.SEARCH, Modifier.size(20.dp), c.textSoft)
        Spacer(Modifier.width(10.dp))
        BasicTextField(
            value = query,
            onValueChange = onQuery,
            modifier = Modifier.weight(1f).padding(vertical = 15.dp)
                .onFocusChanged { focused = it.isFocused }
                .semantics { contentDescription = "Search settings" },
            singleLine = true,
            textStyle = TextStyle(color = c.text, fontSize = 16.sp),
            cursorBrush = SolidColor(c.text),
            // Setting names are English: the keyboard starts in English here (you can still switch).
            keyboardOptions = KeyboardOptions(
                imeAction = ImeAction.Search,
                platformImeOptions = PlatformImeOptions(lk.sihela.keyboard.ime.SinglishIME.START_IN_ENGLISH),
            ),
            keyboardActions = KeyboardActions(onSearch = { focusManager.clearFocus() }),
            decorationBox = { inner ->
                Box {
                    if (query.isEmpty()) Text("Search settings", color = c.textSoft, fontSize = 16.sp)
                    inner()
                }
            },
        )
        if (query.isNotEmpty()) {
            Box(
                Modifier.size(44.dp).clip(CircleShape).clickable { onQuery("") }
                    .semantics { contentDescription = "Clear search" },
                contentAlignment = Alignment.Center,
            ) { LineIcon(Icon.CLOSE, Modifier.size(18.dp), c.textSoft) }
        } else {
            Spacer(Modifier.height(44.dp))
        }
    }
}

/** Search results: each opens its screen at the setting. */
@Composable
private fun SearchResults(query: String, onOpen: (SettingsSearch.Entry) -> Unit, onHelp: () -> Unit) {
    val results = remember(query) { SettingsSearch.search(query) }
    if (results.isEmpty()) {
        Soft("No setting matches \u201c${query.trim()}\u201d. Help answers common questions.", Modifier.padding(horizontal = 4.dp))
        Glass(Modifier.fillMaxWidth(), padding = 10.dp) {
            NavRow(Icon.SEARCH, "Help", "Answers to common questions", onClick = onHelp)
        }
        return
    }
    SectionLabel(if (results.size == 1) "1 setting" else "${results.size} settings")
    Glass(Modifier.fillMaxWidth(), padding = 10.dp) {
        results.forEach { e -> NavRow(e.icon, e.title, e.where) { onOpen(e) } }
    }
}

/** The single next setup step, front and centre, with one big button. */
@Composable
private fun NextStepCard(setup: SetupProgress, step: SetupStep, onAllSteps: () -> Unit) {
    val c = LocalSihela.current
    Glass(Modifier.fillMaxWidth(), strong = true, padding = 18.dp) {
        Text(
            (if (step.optional) "OPTIONAL · " else "") + "STEP ${step.number} OF ${setup.steps.size}",
            color = c.textSoft, fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.2.sp,
        )
        Spacer(Modifier.height(8.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            setup.steps.forEach { s ->
                Box(
                    Modifier.weight(1f).height(6.dp).clip(CircleShape)
                        .background(
                            when {
                                s.done -> c.cta
                                s === step -> c.cta.copy(alpha = 0.45f)
                                else -> c.textSoft.copy(alpha = 0.2f)
                            }
                        )
                )
            }
        }
        Spacer(Modifier.height(14.dp))
        Title(step.title, size = 19)
        Spacer(Modifier.height(4.dp))
        Soft(step.why, size = 14)
        Spacer(Modifier.height(16.dp))
        PillButton(step.action, Modifier.fillMaxWidth(), onClick = step.run)
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center) {
            if (step.optional) TextLink("Skip for now") { setup.skipOtp() }
            TextLink("See all steps", onClick = onAllSteps)
        }
    }
}

/** "Typing stays on this phone": opens the Privacy screen. */
@Composable
private fun PrivacyBadge(online: Boolean, onClick: () -> Unit) {
    val c = LocalSihela.current
    Row(Modifier.fillMaxWidth().padding(top = 4.dp, bottom = 16.dp), horizontalArrangement = Arrangement.Center) {
        Row(
            Modifier.clip(CircleShape).background(c.glassStrong).clickable(onClick = onClick)
                .padding(horizontal = 14.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            LineIcon(Icon.SHIELD, Modifier.size(18.dp), if (online) c.textSoft else c.success)
            Spacer(Modifier.width(8.dp))
            Text(
                if (online) "Typing stays on this phone · online writing tools use Google" else "Your typing stays on this phone",
                color = c.text, fontSize = 12.sp, fontWeight = FontWeight.SemiBold,
            )
        }
    }
}

@Composable
private fun StatusPill(ready: Boolean) {
    val c = LocalSihela.current
    Row(
        Modifier.clip(CircleShape).background(c.glassStrong).padding(horizontal = 12.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(8.dp).clip(CircleShape).background(if (ready) c.success else c.warning))
        Spacer(Modifier.width(7.dp))
        Text(if (ready) "Ready to type" else "Not set up yet", color = c.text, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
    }
}

/** A glass text box to try the keyboard in. */
@Composable
fun TryField() {
    val c = LocalSihela.current
    var text by remember { mutableStateOf("") }
    Glass(Modifier.fillMaxWidth(), strong = true, padding = 16.dp) {
        BasicTextField(
            value = text,
            onValueChange = { text = it },
            modifier = Modifier.fillMaxWidth(),
            textStyle = TextStyle(color = c.text, fontSize = 17.sp, lineHeight = 26.sp),
            cursorBrush = SolidColor(c.text),
            minLines = 3,
            decorationBox = { inner ->
                Box {
                    if (text.isEmpty()) Text("Type here, e.g. kohomadha machan", color = c.textSoft, fontSize = 17.sp)
                    inner()
                }
            },
        )
    }
}
