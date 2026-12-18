package lk.sihela.keyboard.settings

import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.roundToInt
import lk.sihela.keyboard.Prefs
import lk.sihela.keyboard.ime.Haptics
import lk.sihela.keyboard.ime.Icon
import lk.sihela.keyboard.ime.KeyboardStyle
import lk.sihela.keyboard.ime.KeyboardTheme
import lk.sihela.keyboard.settings.ui.ConfirmDialog
import lk.sihela.keyboard.settings.ui.Glass
import lk.sihela.keyboard.settings.ui.KeyboardPreview
import lk.sihela.keyboard.settings.ui.LineIcon
import lk.sihela.keyboard.settings.ui.LocalSihela
import lk.sihela.keyboard.settings.ui.Rule
import lk.sihela.keyboard.settings.ui.ScreenFrame
import lk.sihela.keyboard.settings.ui.SectionLabel
import lk.sihela.keyboard.settings.ui.Segmented
import lk.sihela.keyboard.settings.ui.SettingsTab
import lk.sihela.keyboard.settings.ui.SettingsTabs
import lk.sihela.keyboard.settings.ui.TabPages
import lk.sihela.keyboard.settings.ui.rememberSettingsTab
import lk.sihela.keyboard.settings.ui.shrunk
import lk.sihela.keyboard.settings.ui.SliderRow
import lk.sihela.keyboard.settings.ui.SmallPill
import lk.sihela.keyboard.ime.KeySounds
import lk.sihela.keyboard.settings.ui.Soft
import lk.sihela.keyboard.settings.ui.ThemeTile
import lk.sihela.keyboard.settings.ui.Title
import lk.sihela.keyboard.settings.ui.ToggleRow

/** Everything about how the keyboard looks, with a live preview of the real keyboard on top. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CustomizeScreen(prefs: Prefs, onBack: () -> Unit) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()

    // Bumped by Reset so every control re-reads its pref.
    var generation by remember { mutableIntStateOf(0) }

    // Which keyboard is being edited: the one in use now (forced light/dark, or the phone's mode).
    var editDark by remember {
        mutableStateOf(
            when (prefs.theme) {
                "light" -> false
                "dark" -> true
                else -> KeyboardStyle.isNight(ctx)
            }
        )
    }
    var confirmReset by remember { mutableStateOf(false) }
    var lightId by remember(generation) { mutableStateOf(prefs.lightThemeId) }
    var darkId by remember(generation) { mutableStateOf(prefs.darkThemeId) }
    var accent by remember(generation) { mutableIntStateOf(prefs.accentColor) }
    var gap by remember(generation) { mutableFloatStateOf(prefs.keyGap) }
    var labelSize by remember(generation) { mutableFloatStateOf(prefs.labelScale) }
    var height by remember(generation) { mutableFloatStateOf(prefs.heightScale) }
    var keyWidth by remember(generation) { mutableFloatStateOf(prefs.keyWidth) }
    var keyColor by remember(generation) { mutableIntStateOf(prefs.keyColor) }
    var bottom by remember(generation) { mutableFloatStateOf(prefs.bottomPadding) }
    var topGap by remember(generation) { mutableFloatStateOf(prefs.topGap) }
    var corner by remember(generation) { mutableFloatStateOf(prefs.keyRadius) }
    var outlined by remember(generation) { mutableStateOf(prefs.keyOutline) }
    var switchRight by remember(generation) { mutableStateOf(prefs.switchRight) }
    var shadows by remember(generation) { mutableStateOf(prefs.keyShadows) }
    var bold by remember(generation) { mutableStateOf(prefs.boldLabels) }
    var oneHanded by remember(generation) { mutableIntStateOf(prefs.oneHanded) }
    var photoOn by remember(generation) { mutableStateOf(prefs.photoBackground) }
    var photoStamp by remember { mutableIntStateOf(0) }
    val photo = remember(photoStamp, photoOn) { if (photoOn) KeyboardStyle.loadPhoto(ctx) else null }
    val hasPhoto = remember(photoStamp) { KeyboardStyle.loadPhoto(ctx) != null }
    var dim by remember(generation) { mutableFloatStateOf(prefs.photoDim) }
    var opacity by remember(generation) { mutableFloatStateOf(prefs.keyOpacity) }
    var glass by remember(generation) { mutableFloatStateOf(prefs.keyGlass) }
    var fontId by remember(generation) { mutableStateOf(prefs.sinhalaFont) }
    var fontRev by remember { mutableIntStateOf(0) }
    val sinhalaFaces = remember(fontId, fontRev) { lk.sihela.keyboard.ime.SinhalaFont.faces(ctx, fontId) }

    val baseTheme = if (editDark) KeyboardTheme.byId(darkId, KeyboardTheme.MIDNIGHT) else KeyboardTheme.byId(lightId, KeyboardTheme.FROST)
    val theme = if (accent != 0) baseTheme.withAccent(accent) else baseTheme
    val style = KeyboardStyle(
        theme = theme,
        gapScale = gap,
        labelScale = labelSize,
        shadows = shadows,
        boldLabels = bold,
        keyOpacity = opacity,
        photo = photo,
        photoDim = dim,
        oneHanded = oneHanded,
        bottomPaddingDp = bottom,
        keyColor = keyColor,
        keyWidthScale = keyWidth,
        topGapDp = topGap,
        keyRadiusDp = corner,
        keyOutline = outlined,
        glass = glass,
        switchOnRight = switchRight,
        sinhalaFont = sinhalaFaces,
    )

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            val ok = withContext(Dispatchers.IO) {
                runCatching {
                    ctx.contentResolver.openInputStream(uri)?.use { KeyboardStyle.savePhoto(ctx, it) } ?: false
                }.getOrDefault(false)
            }
            if (ok) {
                prefs.photoBackground = true
                photoOn = true
                // Over a photo the keys start a little see-through unless the user set them.
                opacity = prefs.keyOpacity
                photoStamp++
            } else {
                Toast.makeText(ctx, "Couldn't use that picture", Toast.LENGTH_SHORT).show()
            }
        }
    }

    val tab = rememberSettingsTab(CUSTOMIZE_TABS)
    ScreenFrame(
        "Themes and ", "keys",
        onBack = onBack,
        sticky = {
            // A smaller copy of the keyboard, so the settings under it have room.
            KeyboardPreview(
                style, height, Modifier.shrunk(0.72f), showOtp = true, numberRow = prefs.numberRow,
                showHints = prefs.showHints, wijesekara = prefs.sinhalaLayout == "wijesekara",
            )
            SettingsTabs(CUSTOMIZE_TABS.map { it.name }, tab.intValue) { tab.intValue = it }
        },
    ) {
        TabPages(tab.intValue) { page ->
        when (page) {
            0 -> {
                SectionLabel("Theme")
                Segmented(listOf(false to "Light keyboard", true to "Dark keyboard"), editDark) { editDark = it }
                Glass(Modifier.fillMaxWidth(), padding = 14.dp) {
                    Soft(
                        if (editDark) "Used when the phone is in dark mode." else "Used when the phone is in light mode.",
                        size = 13,
                    )
                    Spacer(Modifier.height(10.dp))
                    KeyboardTheme.ALL.chunked(3).forEach { row ->
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            row.forEach { t ->
                                val selected = t.id == (if (editDark) darkId else lightId)
                                ThemeTile(t, selected, {
                                    if (editDark) { darkId = t.id; prefs.darkThemeId = t.id } else { lightId = t.id; prefs.lightThemeId = t.id }
                                }, Modifier.weight(1f))
                            }
                            repeat(3 - row.size) { Spacer(Modifier.weight(1f)) }
                        }
                        Spacer(Modifier.height(6.dp))
                    }
                    Rule()
                    Title("Keyboard follows", size = 15)
                    Spacer(Modifier.height(8.dp))
                    var mode by remember(generation) { mutableStateOf(prefs.theme) }
                    Segmented(listOf("system" to "Phone", "light" to "Light", "dark" to "Dark"), mode) {
                        mode = it; prefs.theme = it
                        if (it != "system") editDark = it == "dark"
                    }
                }

                SectionLabel("Accent colour")
                Glass(Modifier.fillMaxWidth(), padding = 14.dp) {
                    Soft("Colours the action key and the selection. Applies to both keyboards.", size = 13)
                    Spacer(Modifier.height(8.dp))
                    Row(
                        Modifier.horizontalScroll(rememberScrollState()).selectableGroup(),
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        KeyboardTheme.ACCENTS.forEach { a ->
                            Swatch(a, baseTheme, a == accent) { accent = a; prefs.accentColor = a }
                        }
                    }
                }

                SectionLabel("Key colour")
                Glass(Modifier.fillMaxWidth(), padding = 14.dp) {
                    Soft("Fills the keys. Special keys get a darker shade and the letters stay readable. Applies to both keyboards.", size = 13)
                    Spacer(Modifier.height(8.dp))
                    Row(
                        Modifier.horizontalScroll(rememberScrollState()).selectableGroup(),
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        KeyboardTheme.KEY_COLORS.forEach { k ->
                            KeySwatch(k, baseTheme, k == keyColor) { keyColor = k; prefs.keyColor = k }
                        }
                    }
                }
            }
            1 -> {
                SectionLabel("Key size")
                Glass(Modifier.fillMaxWidth(), padding = 14.dp) {
                    SliderRow("Key height", height, 0.8f..1.3f, label = { "${(it * 100).toInt()}%" },
                        onChange = { height = it }, onDone = { prefs.heightScale = height })
                    SliderRow("Key width", keyWidth, 0.8f..1.1f, label = { "${(it * 100).toInt()}%" },
                        onChange = { keyWidth = it }, onDone = { prefs.keyWidth = keyWidth })
                    Soft("100% is the size of the Samsung keyboard.", size = 12)
                }

                SectionLabel("Keys")
                Glass(Modifier.fillMaxWidth(), padding = 14.dp) {
                    SliderRow("Key roundness", corner, KeyboardStyle.KEY_RADIUS_MIN_DP..KeyboardStyle.KEY_RADIUS_MAX_DP, label = { "${it.roundToInt()} dp" },
                        onChange = { corner = it }, onDone = { prefs.keyRadius = corner })
                    SliderRow("Space between keys", gap, 0.4f..1.8f, label = { "${(it * 100).toInt()}%" },
                        onChange = { gap = it }, onDone = { prefs.keyGap = gap })
                    SliderRow("Letter size", labelSize, 0.8f..1.3f, label = { "${(it * 100).toInt()}%" },
                        onChange = { labelSize = it }, onDone = { prefs.labelScale = labelSize })
                    SliderRow("Space under the top bar", topGap, 0f..30f, label = { "${it.toInt()} dp" },
                        onChange = { topGap = it }, onDone = { prefs.topGap = topGap })
                    SliderRow("Space under the keys", bottom, 0f..40f, label = { "${it.toInt()} dp" },
                        onChange = { bottom = it }, onDone = { prefs.bottomPadding = bottom })
                    Rule()
                    key(generation) {
                        ToggleRow("Bold letters", initial = bold) { bold = it; prefs.boldLabels = it }
                        ToggleRow("Key shadows", initial = shadows) { shadows = it; prefs.keyShadows = it }
                        ToggleRow("Key outlines", initial = outlined) { outlined = it; prefs.keyOutline = it }
                    }
                }

                SectionLabel("Glass and transparency")
                Glass(Modifier.fillMaxWidth(), padding = 14.dp) {
                    Soft("Let the background show through the keys. Glass blurs it, like frosted glass; it looks best with a background photo or a theme with glows.", size = 13)
                    Spacer(Modifier.height(4.dp))
                    SliderRow("Key transparency", 1f - opacity, 0f..0.8f, label = { "${(it * 100).roundToInt()}%" },
                        onChange = { opacity = 1f - it }, onDone = { prefs.keyOpacity = opacity })
                    SliderRow("Glass effect", glass, 0f..1f, label = { if (it < 0.01f) "Off" else "${(it * 100).roundToInt()}%" },
                        onChange = { glass = it }, onDone = { prefs.keyGlass = glass })
                }
            }
            2 -> {
                SectionLabel("Background photo")
                Glass(Modifier.fillMaxWidth(), padding = 14.dp) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        PhotoThumb(if (hasPhoto) KeyboardStyle.loadPhoto(ctx) else null)
                        Spacer(Modifier.width(14.dp))
                        Column(Modifier.weight(1f)) {
                            Title(if (hasPhoto) "Your photo" else "No photo", size = 15)
                            Soft("Shown behind the keys instead of the theme's glow.", size = 12)
                        }
                    }
                    Spacer(Modifier.height(12.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        SmallPill(if (hasPhoto) "Change photo" else "Choose photo", filled = true) {
                            picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                        }
                        if (hasPhoto) {
                            SmallPill("Remove") {
                                java.io.File(ctx.filesDir, KeyboardStyle.PHOTO_FILE).delete()
                                prefs.photoBackground = false
                                photoOn = false
                                opacity = prefs.keyOpacity
                                photoStamp++
                            }
                        }
                    }
                    if (hasPhoto) {
                        Rule()
                        key(generation, photoStamp) {
                            ToggleRow("Use the photo", initial = photoOn) { photoOn = it; prefs.photoBackground = it; opacity = prefs.keyOpacity }
                        }
                        if (photoOn) {
                            SliderRow("Darken photo", dim, 0f..0.8f, label = { "${(it * 100).toInt()}%" },
                                onChange = { dim = it }, onDone = { prefs.photoDim = dim })
                            Soft("See-through and glass keys are under Glass and transparency.", size = 12)
                        }
                    }
                }
            }
            3 -> {
                SectionLabel("Sinhala letters")
                key(generation) {
                    SinhalaFontSection(prefs, fontId, onFontsChanged = { fontRev++ }) { fontId = it; prefs.sinhalaFont = it }
                }

                SectionLabel("Emoji style")
                EmojiStyleSection(prefs)
            }
            4 -> {
                SectionLabel("One-handed")
                Glass(Modifier.fillMaxWidth(), padding = 14.dp) {
                    Soft("Shrinks the keys toward one side. Arrows on the free side swap or go back to full width.", size = 13)
                    Spacer(Modifier.height(10.dp))
                    Segmented(listOf(0 to "Off", 1 to "Left", 2 to "Right"), oneHanded) { oneHanded = it; prefs.oneHanded = it }
                }

                SectionLabel("Floating and split")
                Glass(Modifier.fillMaxWidth(), padding = 14.dp) {
                    key(generation) {
                        ToggleRow(
                            "Floating keyboard",
                            "A smaller keyboard over the app. Drag the bar on top to move it; tap the arrows at its right to dock it again",
                            initial = prefs.floatingKeyboard,
                        ) { prefs.floatingKeyboard = it }
                        ToggleRow(
                            "Split keyboard",
                            "On a tablet or an unfolded foldable, the letters split in two halves for your thumbs",
                            initial = prefs.splitLayout,
                        ) { prefs.splitLayout = it }
                    }
                }
            }
            else -> {
                SectionLabel("Sound and vibration")
                var vibrateOn by remember { mutableStateOf(prefs.vibrate) }
                var strength by remember { mutableStateOf(prefs.vibrationStrength) }
                val haptics = remember { Haptics(ctx) }
                Glass(Modifier.fillMaxWidth(), padding = 14.dp) {
                    ToggleRow("Pop-up letter on key press", initial = prefs.keyPreview) { prefs.keyPreview = it }
                    ToggleRow("Vibrate on key press", initial = prefs.vibrate) { prefs.vibrate = it; vibrateOn = it }
                    if (vibrateOn) {
                        Spacer(Modifier.height(4.dp))
                        Segmented(Haptics.STRENGTHS, strength) {
                            strength = it
                            prefs.vibrationStrength = it
                            haptics.key(it)
                        }
                        Spacer(Modifier.height(6.dp))
                    }
                    var soundOn by remember { mutableStateOf(prefs.sound) }
                    ToggleRow("Sound on key press", initial = prefs.sound) { prefs.sound = it; soundOn = it }
                    if (soundOn) {
                        var pack by remember { mutableStateOf(prefs.soundPack) }
                        var volume by remember { mutableStateOf(prefs.soundVolume) }
                        val sounds = remember(pack) { KeySounds(ctx, pack) }
                        DisposableEffect(sounds) { onDispose { sounds.release() } }
                        // Every sound on show (no sideways scrolling to find the last ones).
                        FlowRow(
                            Modifier.fillMaxWidth().padding(vertical = 6.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            KeySounds.PACKS.forEach { (id, name) ->
                                SmallPill(name, filled = id == pack) {
                                    pack = id
                                    prefs.soundPack = id
                                }
                            }
                        }
                        LaunchedEffect(sounds) {
                            // Let the new pack load, then play a sample.
                            kotlinx.coroutines.delay(250)
                            sounds.play(KeySounds.Kind.KEY, 'a'.code, volume)
                        }
                        SliderRow("Volume", volume, 0.05f..1f, label = { "${(it * 100).toInt()}%" },
                            onChange = { volume = it }, onDone = { prefs.soundVolume = it; sounds.play(KeySounds.Kind.KEY, 'a'.code, it) })
                    }
                }

                SectionLabel("Timing")
                var longPress by remember { mutableStateOf(prefs.longPressMs.toFloat()) }
                var sensitivity by remember { mutableStateOf(prefs.swipeSensitivity) }
                Glass(Modifier.fillMaxWidth(), padding = 14.dp) {
                    SliderRow("Long-press delay", longPress, 200f..800f, steps = 11, label = { "${it.roundToInt()} ms" },
                        onChange = { longPress = it }, onDone = { prefs.longPressMs = (it / 50).toInt() * 50 })
                    SliderRow(
                        "Swipe sensitivity", sensitivity, 0.5f..1.5f,
                        label = { when { it < 0.85f -> "Low"; it > 1.15f -> "High"; else -> "Normal" } + " · ${(it * 100).toInt()}%" },
                        onChange = { sensitivity = it }, onDone = { prefs.swipeSensitivity = it },
                    )
                    Soft("Long-press delay is how long you hold a key for its extra letters. Higher sensitivity starts swipe typing, sliding the space bar and sliding from delete with a shorter slide.", size = 12)
                }
            }
        }
        }

        if (confirmReset) {
            ConfirmDialog(
                "Reset the look?",
                "Themes, keys, photo settings and height go back to the defaults.",
                "Reset",
                icon = Icon.PALETTE,
                onConfirm = {
                    prefs.resetLook()
                    generation++
                    photoStamp++
                    Toast.makeText(ctx, "Look reset to the defaults", Toast.LENGTH_SHORT).show()
                },
                onDismiss = { confirmReset = false },
            )
        }
        Glass(Modifier.fillMaxWidth(), padding = 14.dp, onClick = { confirmReset = true }) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                LineIcon(Icon.BACK, Modifier.size(20.dp))
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Title("Reset look", size = 15)
                    Soft("Themes, keys, photo settings and height go back to the defaults.", size = 12)
                }
            }
        }
    }
}

/** The pages of Themes and keys, with the rows on each (search opens the right one). */
internal val CUSTOMIZE_TABS = listOf(
    SettingsTab("Colours", listOf("Theme", "Keyboard follows", "Accent colour", "Key colour")),
    SettingsTab(
        "Keys",
        listOf(
            "Key size", "Key height", "Key width", "Keys", "Key roundness", "Space between keys", "Letter size",
            "Space under the top bar", "Space under the keys", "Bold letters", "Key shadows", "Key outlines",
            "Glass and transparency", "Key transparency", "Glass effect",
        ),
    ),
    SettingsTab("Photo", listOf("Background photo", "Use the photo", "Darken photo")),
    SettingsTab("Letters", listOf("Sinhala letters", "Emoji style")),
    SettingsTab("Layout", listOf("One-handed", "Floating and split", "Floating keyboard", "Split keyboard")),
    SettingsTab(
        "Sound",
        listOf("Sound and vibration", "Pop-up letter on key press", "Vibrate on key press", "Sound on key press", "Volume", "Timing", "Long-press delay", "Swipe sensitivity"),
    ),
)

/** Spoken names for the key colour swatches (TalkBack). */
private fun keyColorName(color: Int): String = when (color.toLong() and 0xFFFFFFFFL) {
    0L -> "Theme's own colour"
    0xFFFFFFFFL -> "White"
    0xFFE4E6EBL -> "Light grey"
    0xFFCFC4F5L -> "Lavender"
    0xFFF7C6D9L -> "Pink"
    0xFFFFD45CL -> "Yellow"
    0xFFFF8A50L -> "Orange"
    0xFFD64545L -> "Red"
    0xFF2E9E5BL -> "Green"
    0xFF0F8A8AL -> "Teal"
    0xFF3D6BFFL -> "Blue"
    0xFF1F2A55L -> "Navy"
    0xFF2B2D33L -> "Charcoal"
    0xFF141416L -> "Black"
    else -> "Colour"
}

/** A key colour swatch: a rounded square like a key. 0 shows the theme's own key colour with a small dot. */
@Composable
private fun KeySwatch(color: Int, theme: KeyboardTheme, selected: Boolean, onClick: () -> Unit) {
    val c = LocalSihela.current
    val fill = if (color == 0) theme.key else color
    val shape = RoundedCornerShape(10.dp)
    Box(
        Modifier.size(48.dp).clip(shape)
            .selectable(selected = selected, role = Role.RadioButton, onClick = onClick)
            .semantics { contentDescription = keyColorName(color) },
        contentAlignment = Alignment.Center,
    ) {
        Box(
            Modifier.size(42.dp).clip(shape)
                .border(BorderStroke(if (selected) 2.5.dp else 1.dp, if (selected) c.cta else c.rim), shape)
                .padding(if (selected) 5.dp else 3.dp).clip(RoundedCornerShape(7.dp)).background(Color(fill)),
            contentAlignment = Alignment.Center,
        ) {
            if (color == 0) Box(Modifier.size(8.dp).clip(CircleShape).background(Color(theme.label)))
        }
    }
}

/** Spoken names for the accent swatches (TalkBack). */
private fun accentName(color: Int): String = when (color.toLong() and 0xFFFFFFFFL) {
    0L -> "Theme's own colour"
    0xFF141418L -> "Black"
    0xFF7C5CFFL -> "Purple"
    0xFF3D6BFFL -> "Blue"
    0xFF0F8A8AL -> "Teal"
    0xFF2E9E5BL -> "Green"
    0xFFFFC531L -> "Yellow"
    0xFFFF7A45L -> "Orange"
    0xFFE0457BL -> "Pink"
    0xFFFFFFFFL -> "White"
    else -> "Colour"
}

/** An accent swatch: a 48dp tap area around the 42dp circle. 0 shows the theme's own accent with a small dot. */
@Composable
private fun Swatch(color: Int, theme: KeyboardTheme, selected: Boolean, onClick: () -> Unit) {
    val c = LocalSihela.current
    val brush = if (color == 0) Brush.linearGradient(listOf(Color(theme.accent), Color(theme.accentEnd)))
    else androidx.compose.ui.graphics.SolidColor(Color(color))
    Box(
        Modifier.size(48.dp).clip(CircleShape)
            .selectable(selected = selected, role = Role.RadioButton, onClick = onClick)
            .semantics { contentDescription = accentName(color) },
        contentAlignment = Alignment.Center,
    ) {
        Box(
            Modifier.size(42.dp).clip(CircleShape)
                .border(BorderStroke(if (selected) 2.5.dp else 1.dp, if (selected) c.cta else c.rim), CircleShape)
                .padding(if (selected) 5.dp else 3.dp).clip(CircleShape).background(brush),
            contentAlignment = Alignment.Center,
        ) {
            if (color == 0) Box(Modifier.size(8.dp).clip(CircleShape).background(Color(theme.onAccent)))
        }
    }
}

@Composable
private fun PhotoThumb(bitmap: android.graphics.Bitmap?) {
    val c = LocalSihela.current
    val shape = RoundedCornerShape(14.dp)
    Box(
        Modifier.size(width = 72.dp, height = 52.dp).clip(shape).background(c.glassStrong).border(BorderStroke(1.dp, c.rim), shape),
        contentAlignment = Alignment.Center,
    ) {
        if (bitmap != null) {
            Image(bitmap.asImageBitmap(), null, Modifier.fillMaxWidth().height(52.dp), contentScale = ContentScale.Crop)
        } else {
            LineIcon(Icon.PALETTE, Modifier.size(22.dp), c.textSoft)
        }
    }
}
