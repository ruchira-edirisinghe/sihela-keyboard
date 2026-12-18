package lk.sihela.keyboard.settings.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import lk.sihela.keyboard.ime.Icon
import lk.sihela.keyboard.ime.IconDrawable
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb

/**
 * The app's look, after the "AI Keyboard" Dribbble shot: pale lavender with soft pastel
 * glows, frosted glass cards with a thin light rim, black pill buttons (white at night),
 * bold headlines with one word in italic serif.
 */
class SihelaColors(
    val dark: Boolean,
    val base: Color,
    val glowA: Color,
    val glowB: Color,
    val glowC: Color,
    val glass: Color,
    val glassStrong: Color,
    val rim: Color,
    val text: Color,
    val textSoft: Color,
    val cta: Color,
    val onCta: Color,
    val brand: Color,
    val success: Color,
    val warning: Color,
)

val LightColors = SihelaColors(
    dark = false,
    base = Color(0xFFEEEDF3),
    glowA = Color(0xFFC9B6F2), glowB = Color(0xFFB9CFF5), glowC = Color(0xFFF3C3DE),
    glass = Color(0x9EFFFFFF), glassStrong = Color(0xD9FFFFFF), rim = Color(0xE6FFFFFF),
    text = Color(0xFF141418), textSoft = Color(0xFF6B6878),
    cta = Color(0xFF141418), onCta = Color.White,
    brand = Color(0xFF6D4AFF), success = Color(0xFF2E9E5B), warning = Color(0xFFD9480F),
)

val DarkColors = SihelaColors(
    dark = true,
    base = Color(0xFF0E0E13),
    glowA = Color(0x995B3FD0), glowB = Color(0x802D5BD6), glowC = Color(0x66B0408A),
    glass = Color(0x14FFFFFF), glassStrong = Color(0x22FFFFFF), rim = Color(0x1FFFFFFF),
    text = Color(0xFFF4F3FA), textSoft = Color(0xFFA19DB4),
    cta = Color(0xFFF4F3FA), onCta = Color(0xFF121216),
    brand = Color(0xFFA38BFF), success = Color(0xFF5BD08A), warning = Color(0xFFFF9466),
)

val LocalSihela = staticCompositionLocalOf { LightColors }

@Composable
fun SihelaTheme(content: @Composable () -> Unit) {
    val c = if (isSystemInDarkTheme()) DarkColors else LightColors
    val scheme = if (c.dark) {
        darkColorScheme(primary = c.brand, onPrimary = Color(0xFF16102E), background = c.base, surface = c.base, onSurface = c.text, onBackground = c.text)
    } else {
        lightColorScheme(primary = c.brand, onPrimary = Color.White, background = c.base, surface = c.base, onSurface = c.text, onBackground = c.text)
    }
    CompositionLocalProvider(LocalSihela provides c) {
        MaterialTheme(colorScheme = scheme, content = content)
    }
}

/** Full-screen pale base with three soft glows (lavender top-left, blue top-right, pink bottom). */
@Composable
fun GlowBackground(content: @Composable BoxScope.() -> Unit) {
    val c = LocalSihela.current
    Box(Modifier.fillMaxSize().background(c.base)) {
        Canvas(Modifier.fillMaxSize()) {
            fun glow(x: Float, y: Float, r: Float, color: Color) = drawCircle(
                Brush.radialGradient(listOf(color, color.copy(alpha = 0f)), center = Offset(x, y), radius = r),
                radius = r, center = Offset(x, y),
            )
            glow(size.width * 0.05f, size.height * 0.02f, size.width * 0.95f, c.glowA)
            glow(size.width * 1.0f, size.height * 0.12f, size.width * 0.8f, c.glowB)
            glow(size.width * 0.55f, size.height * 1.02f, size.width * 0.95f, c.glowC)
        }
        content()
    }
}

/** Frosted glass card. */
@Composable
fun Glass(
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(26.dp),
    strong: Boolean = false,
    padding: Dp = 18.dp,
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val c = LocalSihela.current
    var m = modifier.clip(shape).background(if (strong) c.glassStrong else c.glass).border(BorderStroke(1.dp, c.rim), shape)
    if (onClick != null) m = m.clickable(onClick = onClick)
    Column(m.padding(padding), content = content)
}

/** Bold sans headline with one word (or phrase) set in italic serif, like "for *Everything*". */
@Composable
fun AccentHeadline(
    before: String,
    accent: String,
    after: String = "",
    modifier: Modifier = Modifier,
    size: Int = 32,
    align: TextAlign = TextAlign.Start,
) {
    val c = LocalSihela.current
    Text(
        buildAnnotatedString {
            append(before)
            withStyle(SpanStyle(fontFamily = FontFamily.Serif, fontStyle = FontStyle.Italic, fontWeight = FontWeight.Normal)) { append(accent) }
            append(after)
        },
        modifier = modifier,
        style = TextStyle(fontSize = size.sp, lineHeight = (size * 1.12).sp, fontWeight = FontWeight.Bold, letterSpacing = (-0.6).sp, color = c.text, textAlign = align),
    )
}

@Composable
fun Soft(text: String, modifier: Modifier = Modifier, align: TextAlign = TextAlign.Start, size: Int = 14) {
    Text(text, modifier = modifier, color = LocalSihela.current.textSoft, fontSize = size.sp, lineHeight = (size * 1.4).sp, textAlign = align)
}

/**
 * The setting a search result points at, on the screen that is open: the row with this title
 * scrolls into view and glows for a moment. Null when the screen was opened any other way.
 */
val LocalSettingFocus = compositionLocalOf<String?> { null }

/** For a row titled [name]: brings it into view and lights it up if search opened it. */
@Composable
fun searchHighlight(name: String): Modifier {
    if (!name.equals(LocalSettingFocus.current, ignoreCase = true)) return Modifier
    val requester = remember { BringIntoViewRequester() }
    val glow = remember { Animatable(0f) }
    val color = LocalSihela.current.cta
    LaunchedEffect(Unit) {
        // After the screen has slid in and laid out.
        kotlinx.coroutines.delay(350)
        requester.bringIntoView()
        glow.animateTo(1f, tween(250))
        kotlinx.coroutines.delay(1200)
        glow.animateTo(0f, tween(900))
    }
    return Modifier.bringIntoViewRequester(requester).drawBehind {
        if (glow.value > 0f) {
            drawRoundRect(color.copy(alpha = 0.2f * glow.value), cornerRadius = CornerRadius(14.dp.toPx()))
        }
    }
}

@Composable
fun Title(text: String, modifier: Modifier = Modifier, size: Int = 17) {
    Text(text, modifier = modifier.then(searchHighlight(text)), color = LocalSihela.current.text, fontSize = size.sp, fontWeight = FontWeight.SemiBold)
}

/** The black (or, at night, white) pill button. */
@Composable
fun PillButton(text: String, modifier: Modifier = Modifier, enabled: Boolean = true, onClick: () -> Unit) {
    val c = LocalSihela.current
    Box(
        modifier.height(56.dp).clip(CircleShape)
            .background(if (enabled) c.cta else c.cta.copy(alpha = 0.3f))
            .clickable(enabled = enabled, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) { Text(text, color = c.onCta, fontWeight = FontWeight.SemiBold, fontSize = 16.sp) }
}

/** Small glass pill, e.g. "Add" / "Open". [filled] makes it the CTA colour. */
@Composable
fun SmallPill(text: String, filled: Boolean = false, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val c = LocalSihela.current
    // The tap area is at least 48dp tall; the pill itself stays slim inside it.
    Box(
        modifier.defaultMinSize(minHeight = 48.dp).clip(CircleShape).clickable(role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            Modifier.clip(CircleShape)
                .background(if (filled) c.cta else c.glassStrong)
                .border(BorderStroke(1.dp, if (filled) Color.Transparent else c.rim), CircleShape)
                .padding(horizontal = 16.dp, vertical = 9.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text, color = if (filled) c.onCta else c.text, fontWeight = FontWeight.SemiBold, fontSize = 13.sp,
                textAlign = TextAlign.Center,
            )
        }
    }
}

@Composable
fun TextLink(text: String, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Box(
        modifier.defaultMinSize(minHeight = 48.dp).clip(CircleShape).clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 10.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(text, color = LocalSihela.current.text, fontWeight = FontWeight.SemiBold, fontSize = 15.sp)
    }
}

/** Page indicator: the current page is a tall dark pill, others small grey dots. */
@Composable
fun PageDots(count: Int, current: Int) {
    val c = LocalSihela.current
    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
        repeat(count) { i ->
            Box(
                Modifier.size(width = 9.dp, height = if (i == current) 22.dp else 13.dp)
                    .clip(CircleShape)
                    .background(if (i == current) c.text else c.textSoft.copy(alpha = 0.35f))
            )
        }
    }
}

/** One of the keyboard's line icons, drawn in Compose. */
@Composable
fun LineIcon(icon: Icon, modifier: Modifier = Modifier, tint: Color = LocalSihela.current.text) {
    val drawable = remember(icon, tint) { IconDrawable(icon, tint.toArgb()) }
    Canvas(modifier) {
        drawable.setBounds(0, 0, size.width.toInt(), size.height.toInt())
        drawable.draw(drawContext.canvas.nativeCanvas)
    }
}

/** Round glass badge holding an icon, as in the design's list rows. */
@Composable
fun IconBadge(icon: Icon, size: Dp = 42.dp) {
    val c = LocalSihela.current
    Box(
        Modifier.size(size).clip(CircleShape)
            .background(Brush.linearGradient(listOf(c.glowA.copy(alpha = 0.55f), c.glowB.copy(alpha = 0.55f))))
            .border(BorderStroke(1.dp, c.rim), CircleShape),
        contentAlignment = Alignment.Center,
    ) { LineIcon(icon, Modifier.size(size * 0.5f)) }
}

/** A tappable list row inside a glass card: badge, title, subtitle, chevron. */
@Composable
fun NavRow(icon: Icon, title: String, subtitle: String, trailing: String? = null, onClick: () -> Unit) {
    val c = LocalSihela.current
    Row(
        Modifier.fillMaxWidth().then(searchHighlight(title)).clip(RoundedCornerShape(18.dp)).clickable(onClick = onClick)
            .padding(vertical = 10.dp, horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconBadge(icon)
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Title(title, size = 16)
            Soft(subtitle, size = 13)
        }
        if (trailing != null) {
            Text(trailing, color = c.textSoft, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.width(6.dp))
        }
        LineIcon(Icon.FORWARD, Modifier.size(20.dp), c.textSoft)
    }
}

@Composable
fun ToggleRow(title: String, subtitle: String? = null, initial: Boolean, onChange: (Boolean) -> Unit) {
    var checked by remember { mutableStateOf(initial) }
    val c = LocalSihela.current
    Row(
        Modifier.fillMaxWidth().then(searchHighlight(title)).clip(RoundedCornerShape(14.dp))
            .toggleable(value = checked, role = Role.Switch) { checked = it; onChange(it) }
            .padding(vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, color = c.text, fontSize = 15.sp, fontWeight = FontWeight.Medium)
            if (subtitle != null) Soft(subtitle, size = 13)
        }
        Spacer(Modifier.width(12.dp))
        Switch(
            checked = checked,
            // The whole row is the switch, so TalkBack reads the title with it.
            onCheckedChange = null,
            colors = SwitchDefaults.colors(
                checkedTrackColor = c.cta, checkedThumbColor = c.onCta,
                uncheckedTrackColor = c.glassStrong, uncheckedBorderColor = c.textSoft.copy(alpha = 0.4f),
            ),
        )
    }
}

@Composable
fun SliderRow(
    title: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    steps: Int = 0,
    label: (Float) -> String,
    onChange: (Float) -> Unit,
    onDone: (Float) -> Unit,
) {
    val c = LocalSihela.current
    Column(Modifier.fillMaxWidth().then(searchHighlight(title)).padding(vertical = 4.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(title, color = c.text, fontSize = 15.sp, fontWeight = FontWeight.Medium, modifier = Modifier.weight(1f))
            Text(label(value), color = c.textSoft, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
        }
        val stateText = label(value)
        Slider(
            value = value,
            onValueChange = onChange,
            modifier = Modifier.semantics {
                contentDescription = title
                stateDescription = stateText
            },
            onValueChangeFinished = { onDone(value) },
            valueRange = range,
            steps = steps,
            colors = SliderDefaults.colors(
                thumbColor = c.cta, activeTrackColor = c.cta,
                inactiveTrackColor = c.textSoft.copy(alpha = 0.25f),
                activeTickColor = Color.Transparent, inactiveTickColor = Color.Transparent,
            ),
        )
    }
}

/** Segmented glass choice, e.g. Off / Left / Right. */
@Composable
fun <T> Segmented(options: List<Pair<T, String>>, selected: T, onSelect: (T) -> Unit) {
    val c = LocalSihela.current
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(28.dp)).background(c.glass)
            .border(BorderStroke(1.dp, c.rim), RoundedCornerShape(28.dp)).padding(4.dp).selectableGroup(),
    ) {
        options.forEach { (value, label) ->
            val on = value == selected
            Box(
                Modifier.weight(1f).defaultMinSize(minHeight = 48.dp).clip(RoundedCornerShape(24.dp))
                    .background(if (on) c.cta else Color.Transparent)
                    .selectable(selected = on, role = Role.RadioButton) { onSelect(value) }
                    .padding(horizontal = 6.dp, vertical = 10.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    label, color = if (on) c.onCta else c.text, fontSize = 14.sp, fontWeight = FontWeight.SemiBold,
                    textAlign = TextAlign.Center,
                )
            }
        }
    }
}

@Composable
fun SectionLabel(text: String) {
    Text(
        text.uppercase(),
        color = LocalSihela.current.textSoft,
        fontSize = 12.sp,
        fontWeight = FontWeight.Bold,
        letterSpacing = 1.2.sp,
        modifier = Modifier.then(searchHighlight(text)).padding(start = 6.dp, top = 8.dp, bottom = 2.dp),
    )
}

/** Round glass icon button, e.g. the back button. */
@Composable
fun RoundButton(icon: Icon, description: String, onClick: () -> Unit) {
    val c = LocalSihela.current
    // 48dp tap area around the 44dp circle.
    Box(
        Modifier.size(48.dp).clip(CircleShape)
            .clickable(role = Role.Button, onClick = onClick)
            .semantics { contentDescription = description },
        contentAlignment = Alignment.Center,
    ) {
        Box(
            Modifier.size(44.dp).clip(CircleShape).background(c.glassStrong).border(BorderStroke(1.dp, c.rim), CircleShape),
            contentAlignment = Alignment.Center,
        ) { LineIcon(icon, Modifier.size(22.dp)) }
    }
}

/**
 * A sub-screen: back button, headline with an accent word, an optional [sticky] area that
 * stays put (the customiser's live preview), then scrolling content.
 */
@Composable
fun ScreenFrame(
    before: String,
    accent: String,
    after: String = "",
    subtitle: String? = null,
    onBack: () -> Unit,
    sticky: (@Composable ColumnScope.() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing)) {
        ScreenBar(before, accent, after, onBack)
        if (sticky != null) {
            Column(Modifier.padding(start = 20.dp, end = 20.dp, top = 8.dp)) { sticky() }
        }
        val scroll = rememberScrollState()
        Column(
            // Content fades out at the edges instead of being cut off flat under the bar above.
            Modifier.fillMaxSize().fadingEdges(scroll).verticalScroll(scroll).padding(horizontal = 20.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (subtitle != null) Soft(subtitle, Modifier.padding(horizontal = 4.dp), size = 13)
            content()
            Spacer(Modifier.height(24.dp))
        }
    }
}

/** A slim bar: the back button and the title on one line, so the settings get the screen. */
@Composable
fun ScreenBar(before: String, accent: String, after: String = "", onBack: () -> Unit) {
    Row(Modifier.fillMaxWidth().padding(start = 12.dp, end = 20.dp, top = 6.dp, bottom = 2.dp), verticalAlignment = Alignment.CenterVertically) {
        RoundButton(Icon.BACK, "Back", onBack)
        Spacer(Modifier.width(8.dp))
        AccentHeadline(before.replace('\n', ' '), accent, after.replace('\n', ' '), Modifier.weight(1f), size = 22)
    }
}

/**
 * Tabs that split a long screen into short pages. Scrolls sideways if the names don't fit.
 * Pair with [rememberSettingsTab] so a search result opens the right tab.
 */
@Composable
fun SettingsTabs(tabs: List<String>, selected: Int, onSelect: (Int) -> Unit) {
    val c = LocalSihela.current
    val scroll = rememberScrollState()
    // Where each tab starts and ends, so the chosen one can be scrolled into view.
    val spans = remember(tabs) { arrayOfNulls<IntRange>(tabs.size) }
    LaunchedEffect(selected, scroll.viewportSize) {
        val span = spans.getOrNull(selected) ?: return@LaunchedEffect
        val view = scroll.value until scroll.value + scroll.viewportSize
        if (span.first < view.first || span.last > view.last) {
            scroll.animateScrollTo((span.first + span.last) / 2 - scroll.viewportSize / 2)
        }
    }
    Row(
        Modifier.fillMaxWidth().horizontalScroll(scroll).padding(vertical = 8.dp).selectableGroup(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        tabs.forEachIndexed { i, name ->
            val on = i == selected
            Box(
                Modifier.onPlaced { spans[i] = it.positionInParent().x.toInt() until (it.positionInParent().x.toInt() + it.size.width) }
                    .defaultMinSize(minHeight = 40.dp).clip(CircleShape)
                    .background(if (on) c.cta else c.glassStrong)
                    .border(BorderStroke(1.dp, if (on) Color.Transparent else c.rim), CircleShape)
                    .selectable(selected = on, role = Role.Tab) { onSelect(i) }
                    .padding(horizontal = 16.dp, vertical = 9.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(name, color = if (on) c.onCta else c.text, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
            }
        }
    }
}

/**
 * Material's "shared axis" motion along X: the old page fades out quickly as it shifts a little
 * the other way, then the new one fades in as it slides into place. The two never overlap, so
 * glass cards don't show through each other mid-way. [forward]: the new page comes from the right.
 */
fun sharedAxisX(forward: Boolean, shiftPx: Int): androidx.compose.animation.ContentTransform {
    val dir = if (forward) 1 else -1
    val slide = androidx.compose.animation.core.tween<androidx.compose.ui.unit.IntOffset>(
        300, easing = androidx.compose.animation.core.FastOutSlowInEasing,
    )
    val enter = androidx.compose.animation.slideInHorizontally(slide) { shiftPx * dir } +
        androidx.compose.animation.fadeIn(
            androidx.compose.animation.core.tween(210, delayMillis = 90, easing = androidx.compose.animation.core.LinearOutSlowInEasing),
        )
    val exit = androidx.compose.animation.slideOutHorizontally(slide) { -shiftPx * dir } +
        androidx.compose.animation.fadeOut(
            androidx.compose.animation.core.tween(90, easing = androidx.compose.animation.core.FastOutLinearInEasing),
        )
    return enter togetherWith exit
}

/** The page for [selected], with the shared-axis motion toward the tab that was tapped. */
@Composable
fun TabPages(selected: Int, content: @Composable ColumnScope.(Int) -> Unit) {
    val shift = with(androidx.compose.ui.platform.LocalDensity.current) { 30.dp.roundToPx() }
    androidx.compose.animation.AnimatedContent(
        targetState = selected,
        transitionSpec = {
            sharedAxisX(targetState > initialState, shift) using androidx.compose.animation.SizeTransform(clip = false)
        },
        label = "tab",
    ) { page ->
        Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(12.dp)) { content(page) }
    }
}

/** One page of a tabbed screen: its name and the titles of the rows on it (for search). */
class SettingsTab(val name: String, val titles: List<String>)

/** The open tab: the one holding the searched-for setting, if search opened the screen. */
@Composable
fun rememberSettingsTab(tabs: List<SettingsTab>): androidx.compose.runtime.MutableIntState {
    val focus = LocalSettingFocus.current
    return androidx.compose.runtime.saveable.rememberSaveable(focus) {
        val i = if (focus == null) 0 else tabs.indexOfFirst { t -> t.titles.any { it.equals(focus, ignoreCase = true) } }
        androidx.compose.runtime.mutableIntStateOf(i.coerceAtLeast(0))
    }
}

/** A row in a card that does something (rather than switching something on), lined up with the toggles. */
@Composable
fun ActionRow(title: String, subtitle: String? = null, danger: Boolean = false, onClick: () -> Unit) {
    val c = LocalSihela.current
    Row(
        Modifier.fillMaxWidth().then(searchHighlight(title)).clip(RoundedCornerShape(14.dp))
            .clickable(role = Role.Button, onClick = onClick).padding(vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, color = if (danger) c.warning else c.text, fontSize = 15.sp, fontWeight = FontWeight.Medium)
            if (subtitle != null) Soft(subtitle, size = 13)
        }
        LineIcon(Icon.FORWARD, Modifier.size(18.dp), c.textSoft)
    }
}

/** A card that shows only its title until tapped: for longer explanations people rarely need. */
@Composable
fun FoldCard(title: String, summary: String? = null, startOpen: Boolean = false, content: @Composable ColumnScope.() -> Unit) {
    val c = LocalSihela.current
    val focused = title.equals(LocalSettingFocus.current, ignoreCase = true)
    var open by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf(focused || startOpen) }
    Glass(Modifier.fillMaxWidth().then(searchHighlight(title)), padding = 14.dp) {
        Row(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp))
                .clickable(role = Role.Button, onClickLabel = if (open) "Hide" else "Show") { open = !open },
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f).padding(vertical = 4.dp)) {
                Text(title, color = c.text, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                if (summary != null && !open) Soft(summary, size = 13)
            }
            LineIcon(if (open) Icon.UP else Icon.HIDE, Modifier.size(20.dp), c.textSoft)
        }
        androidx.compose.animation.AnimatedVisibility(
            open,
            enter = androidx.compose.animation.expandVertically() + androidx.compose.animation.fadeIn(),
            exit = androidx.compose.animation.shrinkVertically() + androidx.compose.animation.fadeOut(),
        ) {
            Column {
                Spacer(Modifier.height(8.dp))
                content()
            }
        }
    }
}

/**
 * Fades scrolling content out over [size] at the top (once scrolled) and at the bottom (while
 * there is more below), so it never ends in a hard cut against a bar or the screen edge.
 */
fun Modifier.fadingEdges(scroll: androidx.compose.foundation.gestures.ScrollableState, size: Dp = 22.dp): Modifier =
    graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
        .drawWithContent {
            drawContent()
            val edge = size.toPx()
            val top = if (scroll.canScrollBackward) 1f else 0f
            val bottom = if (scroll.canScrollForward) 1f else 0f
            if (top > 0f) drawRect(
                Brush.verticalGradient(0f to Color.Black.copy(alpha = 1f - top), edge / this.size.height to Color.Black),
                blendMode = BlendMode.DstIn,
            )
            if (bottom > 0f) drawRect(
                Brush.verticalGradient(1f - edge / this.size.height to Color.Black, 1f to Color.Black.copy(alpha = 1f - bottom)),
                blendMode = BlendMode.DstIn,
            )
        }

/**
 * Draws the content at [scale] of its size, keeping its full width for layout of the inside
 * (a smaller copy of the keyboard preview, not a squashed one).
 */
fun Modifier.shrunk(scale: Float): Modifier = layout { measurable, constraints ->
    val p = measurable.measure(constraints)
    val h = (p.height * scale).toInt()
    layout(p.width, h) {
        p.placeWithLayer(0, 0) {
            scaleX = scale; scaleY = scale
            transformOrigin = androidx.compose.ui.graphics.TransformOrigin(0.5f, 0f)
        }
    }
}

/** Monospace code box, e.g. the ADB command. */
@Composable
fun CodeBox(text: String) {
    val c = LocalSihela.current
    Text(
        text,
        modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp))
            .background(if (c.dark) Color(0x33000000) else Color(0x14000000)).padding(12.dp),
        color = c.text, fontFamily = FontFamily.Monospace, fontSize = 12.sp, lineHeight = 17.sp,
    )
}

/** A thin rule between groups inside a glass card. */
@Composable
fun Rule() {
    Box(Modifier.fillMaxWidth().padding(vertical = 8.dp).height(1.dp).background(LocalSihela.current.rim))
}

/**
 * Asks before something that can't be undone. [confirm] is the button that goes ahead,
 * e.g. "Forget"; Cancel just closes the dialog.
 */
@Composable
fun ConfirmDialog(title: String, text: String, confirm: String, onConfirm: () -> Unit, onDismiss: () -> Unit, icon: Icon? = null) {
    SihelaDialog(title, onDismiss, icon = icon, confirm = confirm, destructive = true, onConfirm = onConfirm) {
        Soft(text, size = 15)
    }
}
