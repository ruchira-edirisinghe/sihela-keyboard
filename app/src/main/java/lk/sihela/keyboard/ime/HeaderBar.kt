package lk.sihela.keyboard.ime

import android.animation.ArgbEvaluator
import android.animation.ObjectAnimator
import android.animation.ValueAnimator
import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Canvas
import android.graphics.ColorFilter
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.PixelFormat
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.graphics.drawable.Drawable
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.InsetDrawable
import android.text.TextUtils
import android.util.TypedValue
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.view.animation.DecelerateInterpolator
import android.widget.HorizontalScrollView
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import kotlin.math.abs

/**
 * The strip above the keys, which works like Gboard's and Samsung's.
 *
 * With nothing to offer it is a toolbar: the EN | සිං switch, the pinned tools (emoji), the
 * other tools (clipboard, settings ...) and the hide arrow.
 *
 * When there is something to offer (word suggestions, next-word predictions, an OTP code or a
 * fresh copy to paste) the tools step aside so it gets the whole strip: the language switch
 * shrinks to the language in use and the tools fold into one button, which brings them back
 * until there is something new to show. Suggestions share the width evenly.
 */
@SuppressLint("ViewConstructor", "ClickableViewAccessibility")
class HeaderBar(context: Context) : LinearLayout(context) {

    /** A toolbar button. A [pinned] one sits next to the language switch and never hides. */
    class Tool(val icon: Icon, val description: String, val pinned: Boolean = false, val onClick: () -> Unit)

    /** A highlighted chip shown before the toolbar or suggestions. */
    class Chip(
        val text: String,
        val icon: Icon?,
        val accent: Boolean,
        val description: String,
        val onClick: () -> Unit,
        val onClose: (() -> Unit)? = null,
        /** Shown instead of [text] when the tool buttons leave little room (e.g. just the code). */
        val shortText: String? = null,
    )

    var theme: KeyboardTheme = KeyboardTheme.FROST
        set(v) { field = v; applyTheme() }

    /** The user's font for Sinhala suggestions (null: the phone's). Applies from the next words shown. */
    var sinhalaFont: SinhalaFont.Faces? = null

    var onSuggestion: ((index: Int, word: String) -> Unit)? = null
    /** Press and hold on a suggestion; true if it was handled (e.g. a learned word forgotten). */
    var onSuggestionLongPress: ((word: String) -> Boolean)? = null
    var onHide: (() -> Unit)? = null
    /** Tap on the language switch. */
    var onLanguage: (() -> Unit)? = null
    /** Long press on the language switch (opens Android's keyboard picker). */
    var onLanguageLongPress: (() -> Unit)? = null

    private fun dp(v: Float) = TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, v, resources.displayMetrics).toInt()

    private val scroll = HorizontalScrollView(context).apply {
        isHorizontalScrollBarEnabled = false
        isFillViewport = true
        overScrollMode = OVER_SCROLL_NEVER
    }
    private val row = LinearLayout(context).apply {
        orientation = HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL
    }
    /** Pinned tools, right after the language switch. */
    private val pinnedBox = LinearLayout(context).apply {
        orientation = HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL
    }
    /** The tool buttons sit outside the scrolling part, so chips can never push them away. */
    private val toolsBox = LinearLayout(context).apply {
        orientation = HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL
    }
    /** Holds [toolsBox]; scrolls when more tools are on than fit (narrow phones, every tool on). */
    private val toolsScroll = HorizontalScrollView(context).apply {
        isHorizontalScrollBarEnabled = false
        overScrollMode = OVER_SCROLL_NEVER
    }
    private val hideButton = ImageView(context)
    /** Where the last finger went down on the language switch, to tell which half was tapped. */
    private var langTouchX = -1f
    private var langEnabled = true
    private val langSwitch = LinearLayout(context).apply {
        orientation = HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL
    }
    private val langSi = langSegment("සිං")
    private val langEn = langSegment("EN")
    private var sinhala = true

    private var tools: List<Tool> = emptyList()
    private var leading: List<Chip> = emptyList()
    /**
     * Password-manager chips (Android inline autofill): ready-made views drawn by the autofill
     * service. They are only moved between parents, never re-created.
     */
    private var inline: List<View> = emptyList()
    private var inlinePinned: View? = null
    /** Holds the pinned autofill chip (the password manager's logo) outside the scrolling strip. */
    private val inlinePinnedBox = LinearLayout(context).apply {
        orientation = HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL
    }
    private var words: List<String> = emptyList()
    /** [words] are next-word predictions: none in bold. */
    private var predictive = false
    /** The tools were brought back over the suggestions with the tools button. */
    private var toolsExpanded = false
    /** Whether the strip was folded at the last rebuild, to fade in on a change. */
    private var wasFolded = false
    private val expandButton = ImageView(context)
    /** Toolbar icons highlighted as "open" (e.g. emoji panel showing). */
    private var activeTool: Icon? = null

    // Declared before init: init styles the switch, which uses them.
    private val switchBg = SwitchDrawable()
    private var switchAnim: ValueAnimator? = null
    private val argb = ArgbEvaluator()

    init {
        orientation = HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL
        scroll.addView(row, LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.MATCH_PARENT))
        langSwitch.addView(langEn, LayoutParams(dp(LANG_SEGMENT_DP), LayoutParams.MATCH_PARENT))
        langSwitch.addView(langSi, LayoutParams(dp(LANG_SEGMENT_DP), LayoutParams.MATCH_PARENT))
        langSwitch.setPadding(dp(3.5f), dp(3.5f), dp(3.5f), dp(3.5f))
        // Each half picks its own language; tapping the side that is already on does nothing.
        // A click without a touch (TalkBack double-tap) toggles.
        langSwitch.setOnTouchListener { _, e ->
            if (e.actionMasked == MotionEvent.ACTION_DOWN) langTouchX = e.x
            false
        }
        langSwitch.setOnClickListener {
            val x = langTouchX
            langTouchX = -1f
            if (!langEnabled) return@setOnClickListener
            val wantSinhala = when {
                // Folded to one language (or no touch, e.g. TalkBack): a tap switches.
                x < 0f || langCompact -> !sinhala
                else -> {
                    val enOnLeft = langSwitch.layoutDirection == View.LAYOUT_DIRECTION_LTR
                    (x < langSwitch.width / 2f) != enOnLeft
                }
            }
            if (wantSinhala != sinhala) onLanguage?.invoke()
        }
        langSwitch.setOnLongClickListener { onLanguageLongPress?.invoke(); onLanguageLongPress != null }
        addView(langSwitch, LayoutParams(LayoutParams.WRAP_CONTENT, dp(PILL_DP)))
        addView(pinnedBox, LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.MATCH_PARENT))
        expandButton.setPadding(dp(12f), dp(ICON_PAD_V + 1f), dp(12f), dp(ICON_PAD_V + 1f))
        expandButton.setOnClickListener {
            toolsExpanded = !toolsExpanded
            rebuild()
        }
        addView(expandButton, LayoutParams(dp(44f), LayoutParams.MATCH_PARENT))
        addView(scroll, LayoutParams(0, LayoutParams.MATCH_PARENT, 1f))
        addView(inlinePinnedBox, LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.MATCH_PARENT))
        toolsScroll.addView(toolsBox, LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.MATCH_PARENT))
        addView(toolsScroll, LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.MATCH_PARENT))
        hideButton.setPadding(dp(11f), dp(ICON_PAD_V), dp(11f), dp(ICON_PAD_V))
        hideButton.contentDescription = "Hide keyboard"
        hideButton.setOnClickListener { onHide?.invoke() }
        addView(hideButton, LayoutParams(dp(46f), LayoutParams.MATCH_PARENT))
        sideMargins()
        applyTheme()
    }

    /**
     * The EN | සිං switch at the right end, next to the hide arrow, instead of the left
     * (a setting). The pinned tools (emoji) then start the strip.
     */
    var switchOnRight = false
        set(v) {
            if (field == v) return
            field = v
            removeView(langSwitch)
            addView(langSwitch, if (v) indexOfChild(hideButton) else 0, LayoutParams(LayoutParams.WRAP_CONTENT, dp(PILL_DP)))
            sideMargins()
        }

    /** Space around the switch for the side it is on; at the right edge it needs its own. */
    private fun sideMargins() {
        val lp = langSwitch.layoutParams as LayoutParams
        val start = if (switchOnRight) dp(4f) else dp(8f)
        val end = when {
            !switchOnRight -> dp(2f)
            hideButton.visibility == View.VISIBLE -> 0
            else -> dp(8f)
        }
        if (lp.marginStart != start || lp.marginEnd != end) {
            lp.marginStart = start
            lp.marginEnd = end
            langSwitch.layoutParams = lp
        }
        val pinned = pinnedBox.layoutParams as LayoutParams
        val pinnedStart = if (switchOnRight) dp(4f) else 0
        if (pinned.marginStart != pinnedStart) { pinned.marginStart = pinnedStart; pinnedBox.layoutParams = pinned }
    }

    val heightPx: Int get() = dp(HEIGHT_DP)

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        fitTools(MeasureSpec.getSize(widthMeasureSpec))
        super.onMeasure(widthMeasureSpec, heightMeasureSpec)
    }

    /**
     * Narrow phones, or the tools brought back next to the tools button: the buttons get
     * narrower (down to 36dp) so they all fit and the hide arrow stays on screen.
     */
    private fun fitTools(total: Int) {
        if (total <= 0) return
        val buttons = (0 until pinnedBox.childCount).map { pinnedBox.getChildAt(it) } +
            (0 until toolsBox.childCount).map { toolsBox.getChildAt(it) }
        if (buttons.isEmpty()) return
        langSwitch.measure(MeasureSpec.UNSPECIFIED, MeasureSpec.makeMeasureSpec(dp(PILL_DP), MeasureSpec.EXACTLY))
        var fixed = langSwitch.measuredWidth + dp(10f)
        if (expandButton.visibility == View.VISIBLE) fixed += dp(44f)
        if (hideButton.visibility == View.VISIBLE) fixed += dp(46f)
        if (inlinePinnedBox.visibility == View.VISIBLE) {
            inlinePinnedBox.measure(MeasureSpec.UNSPECIFIED, MeasureSpec.makeMeasureSpec(dp(HEIGHT_DP), MeasureSpec.EXACTLY))
            fixed += inlinePinnedBox.measuredWidth
        }
        val each = ((total - fixed) / buttons.size).coerceIn(dp(36f), dp(48f))
        val pad = ((each - dp(26f)) / 2).coerceIn(dp(5f), dp(11f))
        for (b in buttons) {
            val lp = b.layoutParams ?: continue
            if (lp.width != each) lp.width = each
            if (b.paddingLeft != pad) b.setPadding(pad, dp(ICON_PAD_V), pad, dp(ICON_PAD_V))
        }
        // Still too many at the narrowest: the tools scroll, so the hide arrow stays on screen.
        val room = total - fixed - pinnedBox.childCount * each
        val want = if (toolsBox.childCount * each > room && room > dp(36f)) room else LayoutParams.WRAP_CONTENT
        val lp = toolsScroll.layoutParams
        if (lp != null && lp.width != want) lp.width = want
    }

    fun setTools(list: List<Tool>) { tools = list; rebuild() }

    fun setActiveTool(icon: Icon?) {
        val opened = icon != null && icon != activeTool
        activeTool = icon
        rebuild()
        // The pill behind a newly opened tool fades in rather than snapping on.
        if (opened && isShown && ValueAnimator.areAnimatorsEnabled()) {
            val pill = (0 until pinnedBox.childCount).map { pinnedBox.getChildAt(it) }
                .plus((0 until toolsBox.childCount).map { toolsBox.getChildAt(it) })
                .firstOrNull { it.isSelected }?.background ?: return
            ObjectAnimator.ofInt(pill, "alpha", 0, 255).setDuration(180).start()
        }
    }

    fun setLeading(chips: List<Chip>) {
        // A new code or copy is something new to show: fold the tools away again.
        if (chips.map { it.text } != leading.map { it.text } && chips.isNotEmpty()) toolsExpanded = false
        leading = chips
        rebuild()
    }

    /**
     * Shows the password manager's autofill chips: [views] first in the strip, before the OTP and
     * paste chips, and [pinned] beside the tool buttons, where it never scrolls away. Empty clears.
     */
    fun setInlineSuggestions(views: List<View>, pinned: View?) {
        if (views == inline && pinned === inlinePinned) return
        // New logins to offer: fold the tools away, as for a new code or copy.
        if (views.isNotEmpty() || pinned != null) toolsExpanded = false
        (inline + listOfNotNull(inlinePinned)).forEach { v -> if (v !in views && v !== pinned) detach(v) }
        inline = views
        inlinePinned = pinned
        rebuild()
    }

    private fun detach(v: View) { (v.parent as? ViewGroup)?.removeView(v) }

    /** Moves an autofill chip into [box] (it is never inflated again). */
    private fun host(v: View, box: ViewGroup) {
        if (v.parent !== box) detach(v)
        if (v.parent == null) box.addView(v, LayoutParams(LayoutParams.WRAP_CONTENT, dp(CHIP_HEIGHT_DP)).apply {
            marginStart = dp(4f); marginEnd = dp(4f)
        })
    }

    fun showSuggestions(list: List<String>) {
        if (list.isNotEmpty()) toolsExpanded = false
        words = list; predictive = false; rebuild()
    }

    /** Words that may come next, in place of the tools (the hide button stays). */
    fun showPredictions(list: List<String>) {
        if (list.isEmpty()) { showToolbar(); return }
        if (predictive && words == list) return
        toolsExpanded = false
        words = list; predictive = true; rebuild()
    }

    fun showToolbar() { if (words.isNotEmpty()) { words = emptyList(); predictive = false; rebuild() } }

    /** Takes one word off the strip (it was just forgotten). */
    fun dropWord(word: String) {
        if (word !in words) return
        words = words - word
        if (words.isEmpty()) predictive = false
        rebuild()
    }

    /** Shows which language the keyboard types. */
    fun setLanguage(sinhala: Boolean) {
        val changed = this.sinhala != sinhala
        this.sinhala = sinhala
        styleLanguageSwitch(animate = changed)
    }

    /** Off in fields that can only take English (passwords, email, numbers): shown dimmed. */
    fun setLanguageEnabled(enabled: Boolean) {
        langEnabled = enabled
        langSwitch.alpha = if (enabled) 1f else 0.4f
        styleLanguageSwitch()
    }

    private fun langSegment(label: String) = TextView(context).apply {
        text = label
        gravity = Gravity.CENTER
        setTextSize(TypedValue.COMPLEX_UNIT_SP, 15f)
        setTypeface(typeface, Typeface.BOLD)
        maxLines = 1
        isClickable = false
        isDuplicateParentStateEnabled = true
    }

    /**
     * The switch's track and the accent thumb that slides between its halves: [pos] 0 is the
     * left half, 1 the right. Folded ([compact]) the thumb fills the track.
     */
    private inner class SwitchDrawable : Drawable() {
        var pos = 0f
            set(v) { field = v; invalidateSelf() }
        var compact = false
        private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        private val r = RectF()

        override fun draw(canvas: Canvas) {
            val b = bounds
            if (b.isEmpty) return
            val radius = b.height() / 2f
            paint.shader = null
            paint.color = theme.chip
            r.set(b)
            canvas.drawRoundRect(r, radius, radius, paint)
            val inset = dp(3.5f).toFloat()
            val inner = b.width() - 2 * inset
            val w = if (compact) inner else inner / 2
            val left = b.left + inset + if (compact) 0f else pos * w
            r.set(left, b.top + inset, left + w, b.bottom - inset)
            paint.shader = if (theme.accent == theme.accentEnd) null
            else LinearGradient(r.left, 0f, r.right, 0f, theme.accent, theme.accentEnd, Shader.TileMode.CLAMP)
            paint.color = theme.accent
            canvas.drawRoundRect(r, radius - inset, radius - inset, paint)
            paint.shader = null
        }

        override fun setAlpha(alpha: Int) = Unit
        override fun setColorFilter(colorFilter: ColorFilter?) = Unit
        @Deprecated("Deprecated in Java")
        override fun getOpacity(): Int = PixelFormat.TRANSLUCENT
    }

    /** Where the thumb sits for the language in use (EN is on the left unless the layout is RTL). */
    private fun thumbTarget(): Float {
        val enOnLeft = langSwitch.layoutDirection != View.LAYOUT_DIRECTION_RTL
        return if (sinhala == enOnLeft) 1f else 0f
    }

    /** Labels follow the thumb: the half it covers is in the accent's text colour. */
    private fun tintLanguageLabels() {
        val enPos = if (langSwitch.layoutDirection != View.LAYOUT_DIRECTION_RTL) 0f else 1f
        val enOn = if (langCompact) (if (sinhala) 0f else 1f) else (1f - abs(switchBg.pos - enPos)).coerceIn(0f, 1f)
        langEn.setTextColor(argb.evaluate(enOn, theme.labelHint, theme.onAccent) as Int)
        langSi.setTextColor(argb.evaluate(1f - enOn, theme.labelHint, theme.onAccent) as Int)
    }

    private fun styleLanguageSwitch(animate: Boolean = false) {
        langSwitch.background = switchBg
        switchBg.compact = langCompact
        switchAnim?.cancel()
        val target = thumbTarget()
        if (animate && !langCompact && langSwitch.isShown && ValueAnimator.areAnimatorsEnabled()) {
            // The thumb slides to the other half, easing out, and the labels swap colour with it.
            switchAnim = ValueAnimator.ofFloat(switchBg.pos, target).apply {
                duration = 220
                interpolator = DecelerateInterpolator(1.8f)
                addUpdateListener { switchBg.pos = it.animatedValue as Float; tintLanguageLabels() }
                start()
            }
        } else {
            switchBg.pos = target
        }
        for ((view, on) in listOf(langEn to !sinhala, langSi to sinhala)) {
            view.background = null
            // Folded strip: only the language in use shows; a tap switches.
            view.visibility = if (langCompact && !on) View.GONE else View.VISIBLE
        }
        tintLanguageLabels()
        langSwitch.contentDescription = when {
            !langEnabled -> "Typing English. This field only takes English."
            sinhala -> "Typing Sinhala. Double-tap for English."
            else -> "Typing English. Double-tap for Sinhala."
        } + " Press and hold to switch keyboards."
    }

    private fun applyTheme() {
        // Transparent: the keyboard root draws the shared background behind header and keys.
        background = null
        hideButton.setImageDrawable(IconDrawable(Icon.HIDE, theme.label))
        styleLanguageSwitch()
        rebuild()
    }

    /** The switch shows only the language in use (the strip is folded). */
    private var langCompact = false

    private fun rebuild() {
        // The autofill chips are taken out first so removeAllViews never drops one we still show.
        inline.forEach { detach(it) }
        row.removeAllViews()
        toolsBox.removeAllViews()
        pinnedBox.removeAllViews()
        val hasContent = words.isNotEmpty() || leading.isNotEmpty() || inline.isNotEmpty()
        // A panel is open (emoji, clipboard ...): its button must stay visible to close it.
        if (activeTool != null) toolsExpanded = false
        val showTools = !hasContent || toolsExpanded || activeTool != null
        val folded = hasContent && !showTools

        tools.filter { it.pinned }.forEach { pinnedBox.addView(toolView(it)) }
        if (showTools) tools.filterNot { it.pinned }.forEach { toolsBox.addView(toolView(it)) }
        if (!showTools) {
            inline.forEach { host(it, row) }
            leading.forEach { row.addView(chipView(it)) }
            words.forEachIndexed { i, w ->
                if (i > 0 || leading.isNotEmpty() || inline.isNotEmpty()) row.addView(divider())
                row.addView(wordView(i, w))
            }
        }
        val pin = inlinePinned
        if (pin != null) host(pin, inlinePinnedBox) else inlinePinnedBox.removeAllViews()
        inlinePinnedBox.visibility = if (pin != null) View.VISIBLE else View.GONE
        pinnedBox.visibility = if (folded) View.GONE else View.VISIBLE
        toolsBox.visibility = if (showTools) View.VISIBLE else View.GONE
        toolsScroll.visibility = toolsBox.visibility
        hideButton.visibility = if (folded) View.GONE else View.VISIBLE
        sideMargins()
        // The tools button: folds the tools away (or brings them back) while there's something to show.
        expandButton.visibility = if (hasContent && activeTool == null) View.VISIBLE else View.GONE
        expandButton.setImageDrawable(IconDrawable(Icon.APPS, theme.label))
        expandButton.background = if (toolsExpanded) toolPill() else null
        expandButton.contentDescription = if (toolsExpanded) "Show suggestions" else "Show tools"
        if (langCompact != folded) { langCompact = folded; styleLanguageSwitch() }
        scroll.scrollTo(0, 0)
        if (folded != wasFolded) {
            // A quick fade as the strip changes between tools and suggestions (only on screen).
            wasFolded = folded
            if (isAttachedToWindow && isShown) {
                for (v in listOf(scroll, toolsBox, langSwitch)) {
                    v.alpha = 0f
                    v.animate().alpha(if (v === langSwitch && !langEnabled) 0.4f else 1f).setDuration(140).start()
                }
            }
        }
    }

    private fun toolView(t: Tool): View = ImageView(context).apply {
        val active = t.icon == activeTool
        setImageDrawable(IconDrawable(t.icon, theme.label))
        // The open panel's button sits on a pill, which shows in every theme (accent colours can
        // be as dark or light as the labels).
        background = if (active) toolPill() else null
        isSelected = active
        setPadding(dp(11f), dp(ICON_PAD_V), dp(11f), dp(ICON_PAD_V))
        contentDescription = t.description
        setOnClickListener { t.onClick() }
        layoutParams = LayoutParams(dp(48f), LayoutParams.MATCH_PARENT)
    }

    /**
     * The pill behind an open tool: as tall as the language switch, so the two line up
     * and neither looks bigger than the other.
     */
    private fun toolPill(): Drawable {
        val pill = GradientDrawable().apply {
            cornerRadius = dp(PILL_DP / 2).toFloat()
            setColor(theme.chip)
        }
        val inset = ((heightPx - dp(PILL_DP)) / 2).coerceAtLeast(0)
        // An InsetDrawable reports its insets as padding, and a view takes on its background's
        // padding: the tools button lost its own and its icon grew. This pill has none.
        return object : InsetDrawable(pill, 0, inset, 0, inset) {
            override fun getPadding(padding: Rect): Boolean {
                padding.set(0, 0, 0, 0)
                return false
            }
        }
    }

    private fun wordView(index: Int, w: String): View = TextView(context).apply {
        text = w
        setTextSize(TypedValue.COMPLEX_UNIT_SP, 18f)
        setTextColor(theme.label)
        val boldFirst = index == 0 && !predictive
        val own = sinhalaFont?.takeIf { SinhalaFont.isSinhala(w) }
        if (own != null) typeface = if (boldFirst) own.bold else own.regular
        else if (boldFirst) setTypeface(typeface, Typeface.BOLD)
        gravity = Gravity.CENTER
        maxLines = 1
        setPadding(dp(12f), 0, dp(12f), 0)
        minWidth = dp(56f)
        ellipsize = TextUtils.TruncateAt.END
        setOnClickListener { onSuggestion?.invoke(index, w) }
        setOnLongClickListener { onSuggestionLongPress?.invoke(w) == true }
        // Few words share the strip evenly; more than fit scroll sideways.
        layoutParams = LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.MATCH_PARENT, 1f)
    }

    private fun divider(): View = View(context).apply {
        setBackgroundColor(theme.divider)
        layoutParams = LayoutParams(dp(1f), dp(20f))
    }

    private fun chipView(c: Chip): View {
        val fg = if (c.accent) theme.onAccent else theme.label
        val box = LinearLayout(context).apply {
            orientation = HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            background = GradientDrawable().apply {
                cornerRadius = dp(16f).toFloat()
                setColor(if (c.accent) theme.accent else theme.chip)
            }
            setPadding(dp(10f), 0, if (c.onClose != null) dp(2f) else dp(12f), 0)
            contentDescription = c.description
            setOnClickListener { c.onClick() }
        }
        val tight = words.isNotEmpty()
        // Sharing the strip with suggestions: drop the icon, the code itself says enough.
        if (c.icon != null && !(tight && c.shortText != null)) {
            box.addView(ImageView(context).apply { setImageDrawable(IconDrawable(c.icon, fg)) }, LayoutParams(dp(18f), dp(18f)).apply { marginEnd = dp(6f) })
        }
        box.addView(TextView(context).apply {
            text = if (tight) c.shortText ?: c.text else c.text
            setTextColor(fg)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 15f)
            setTypeface(typeface, Typeface.BOLD)
            maxLines = 1
            ellipsize = TextUtils.TruncateAt.END
            maxWidth = if (tight) dp(110f) else dp(150f)
        })
        val close = c.onClose
        if (close != null) {
            // A wide target, so dismissing doesn't type the code by mistake.
            box.addView(ImageView(context).apply {
                setImageDrawable(IconDrawable(Icon.CLOSE, fg))
                setPadding(dp(10f), dp(8f), dp(10f), dp(8f))
                contentDescription = "Dismiss"
                setOnClickListener { close() }
            }, LayoutParams(dp(38f), LayoutParams.MATCH_PARENT))
        }
        box.layoutParams = LayoutParams(LayoutParams.WRAP_CONTENT, dp(CHIP_HEIGHT_DP)).apply {
            marginStart = dp(4f); marginEnd = dp(4f)
        }
        return box
    }

    companion object {
        /**
         * Height of the bar. The 40dp pills (language switch, open tool) get 7dp of air above
         * and below, so they don't crowd the top edge of the keyboard.
         */
        const val HEIGHT_DP = 54f
        /** Height of the chips in the strip (codes, paste, password-manager logins). */
        const val CHIP_HEIGHT_DP = 34f
        /** Height of the language switch and of the pill behind an open tool. */
        private const val PILL_DP = 40f
        /** Width of each half (EN, සිං) of the language switch. */
        private const val LANG_SEGMENT_DP = 48f
        /** Top and bottom padding that keeps the bar's 24dp icons at their size. */
        private const val ICON_PAD_V = (HEIGHT_DP - 24f) / 2
    }
}
