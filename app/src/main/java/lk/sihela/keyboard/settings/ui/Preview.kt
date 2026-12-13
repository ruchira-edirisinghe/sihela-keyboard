package lk.sihela.keyboard.settings.ui

import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.LinearLayout
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.border
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import lk.sihela.keyboard.ime.HeaderBar
import lk.sihela.keyboard.ime.Icon
import lk.sihela.keyboard.ime.KeyboardBackground
import lk.sihela.keyboard.ime.KeyboardStyle
import lk.sihela.keyboard.ime.KeyboardTheme
import lk.sihela.keyboard.ime.KeyboardView
import lk.sihela.keyboard.ime.Layouts

/**
 * The real keyboard views, drawn with [style], so every customisation shows exactly as it
 * will on the keyboard. [heightScale] matches the keyboard height setting, and
 * [numberRow] / [showHints] / [wijesekara] match the typing settings.
 */
@Composable
fun KeyboardPreview(
    style: KeyboardStyle,
    heightScale: Float,
    modifier: Modifier = Modifier,
    showOtp: Boolean = true,
    numberRow: Boolean = false,
    showHints: Boolean = true,
    wijesekara: Boolean = false,
) {
    val rowDp = KeyboardView.ROW_HEIGHT_DP * heightScale
    val rows = if (numberRow) 4 + Layouts.NUMBER_ROW_HEIGHT else 4f
    val totalDp = HeaderBar.HEIGHT_DP + style.topGapDp + KeyboardView.PAD_BOTTOM_DP + rows * rowDp + style.bottomPaddingDp
    AndroidView(
        modifier = modifier.fillMaxWidth().height(totalDp.dp).clip(RoundedCornerShape(22.dp))
            .semantics { contentDescription = "Keyboard preview" },
        factory = { ctx ->
            val root = LinearLayout(ctx).apply {
                orientation = LinearLayout.VERTICAL
                // A picture only: TalkBack shouldn't walk the sample keys and chips.
                importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS
            }
            val header = HeaderBar(ctx)
            val content = FrameLayout(ctx)
            val kv = KeyboardView(ctx)
            kv.layout = if (wijesekara) Layouts.wijesekara(numberRow) else Layouts.alpha(numberRow)
            kv.showHints = showHints
            kv.sinhala = true
            content.addView(kv, FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT))
            root.addView(header, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, header.heightPx))
            root.addView(content, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f))
            root.tag = Triple(header, kv, booleanArrayOf(numberRow, wijesekara))
            root
        },
        update = { root ->
            @Suppress("UNCHECKED_CAST")
            val views = root.tag as Triple<HeaderBar, KeyboardView, BooleanArray>
            val (header, kv, shownNumberRow) = views
            root.background = KeyboardBackground(style)
            val density = root.resources.displayMetrics.density
            root.setPadding(0, 0, 0, (style.bottomPaddingDp * density).toInt())
            header.theme = style.theme
            header.switchOnRight = style.switchOnRight
            header.sinhalaFont = style.sinhalaFont
            header.setLanguage(true)
            header.setTools(
                listOf(
                    HeaderBar.Tool(Icon.EMOJI, "Emoji", pinned = true) {},
                    HeaderBar.Tool(Icon.CLIPBOARD, "Clipboard") {},
                    HeaderBar.Tool(Icon.SETTINGS, "Settings") {},
                )
            )
            header.setLeading(if (showOtp) listOf(HeaderBar.Chip("482913 · SMS", Icon.KEY, true, "Sample code", {}, shortText = "482913")) else emptyList())
            if (shownNumberRow[0] != numberRow || shownNumberRow[1] != wijesekara) {
                shownNumberRow[0] = numberRow
                shownNumberRow[1] = wijesekara
                kv.layout = if (wijesekara) Layouts.wijesekara(numberRow) else Layouts.alpha(numberRow)
            }
            kv.showHints = showHints
            kv.style = style
        },
    )
}

/** A small drawing of a theme: its gradient, glows, a few keys and the action key. */
@Composable
fun ThemeTile(theme: KeyboardTheme, selected: Boolean, onClick: (() -> Unit)?, modifier: Modifier = Modifier) {
    val c = LocalSihela.current
    // The tile and its name are one choice for TalkBack. Without [onClick] it is just a picture.
    val choice = if (onClick != null) {
        Modifier.clip(RoundedCornerShape(16.dp)).selectable(selected = selected, role = Role.RadioButton, onClick = onClick)
    } else Modifier
    Column(modifier.then(choice), horizontalAlignment = Alignment.CenterHorizontally) {
        Canvas(
            Modifier.fillMaxWidth().aspectRatio(1.35f).clip(RoundedCornerShape(16.dp))
                .border(BorderStroke(if (selected) 2.5.dp else 1.dp, if (selected) c.cta else c.rim), RoundedCornerShape(16.dp)),
        ) {
            drawRect(Brush.verticalGradient(listOf(Color(theme.bgTop), Color(theme.bgBottom))))
            theme.glows.forEach { g ->
                val center = Offset(g.x * size.width, g.y * size.height)
                val r = g.radius * size.width
                drawCircle(Brush.radialGradient(listOf(Color(g.color), Color(g.color).copy(alpha = 0f)), center, r), r, center)
            }
            val pad = size.width * 0.06f
            val gap = size.width * 0.025f
            val rows = 3
            val keyH = (size.height - pad * 2 - gap * (rows)) / (rows + 1)
            val cols = 5
            val keyW = (size.width - pad * 2 - gap * (cols - 1)) / cols
            val radius = CornerRadius(keyH * 0.12f)
            for (r in 0 until rows) {
                for (col in 0 until cols) {
                    drawRoundRect(
                        Color(theme.key), Offset(pad + col * (keyW + gap), pad + r * (keyH + gap)), Size(keyW, keyH), radius,
                    )
                }
            }
            val y = pad + rows * (keyH + gap)
            drawRoundRect(Color(theme.keyFunction), Offset(pad, y), Size(keyW, keyH), radius)
            drawRoundRect(Color(theme.key), Offset(pad + keyW + gap, y), Size(keyW * 2 + gap, keyH), radius)
            drawRoundRect(
                Brush.horizontalGradient(listOf(Color(theme.accent), Color(theme.accentEnd))),
                Offset(pad + 3 * (keyW + gap), y), Size(keyW * 2 + gap, keyH), radius,
            )
        }
        Spacer(Modifier.height(6.dp))
        Text(
            theme.name, color = c.text, fontSize = 13.sp, textAlign = TextAlign.Center,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            modifier = Modifier.padding(bottom = 4.dp),
        )
    }
}
