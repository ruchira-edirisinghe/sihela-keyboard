package lk.sihela.keyboard.ime

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Handler
import android.os.Looper
import android.util.TypedValue
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.widget.AbsListView
import android.widget.BaseAdapter
import android.widget.FrameLayout
import android.widget.GridView
import android.widget.HorizontalScrollView
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import lk.sihela.keyboard.Prefs

/**
 * Emoji from assets/emoji.txt (built from Unicode's emoji-test.txt by tools/build_assets.py), in the
 * groups and order of WhatsApp's emoji keyboard: hearts in Symbols, clothes in Smileys & People,
 * sports in Activity, the weather in Animals & Nature (see tools/emoji_order.py).
 */
object EmojiData {
    class Emoji(val base: String, val variants: List<String>)
    class Group(val name: String, val icon: Icon, val items: List<Emoji>)

    /** Each tab is a line drawing, as in WhatsApp, not a colour emoji. */
    private val icons = mapOf(
        "Smileys & People" to Icon.EMOJI, "Animals & Nature" to Icon.ANIMALS, "Food & Drink" to Icon.FOOD,
        "Activity" to Icon.ACTIVITY, "Travel & Places" to Icon.TRAVEL, "Objects" to Icon.OBJECTS,
        "Symbols" to Icon.SYMBOLS, "Flags" to Icon.FLAGS,
    )

    @Volatile private var cache: List<Group>? = null

    /** Loads once; drops emoji this phone's font can't draw (shown as boxes otherwise). */
    fun groups(context: Context): List<Group> {
        cache?.let { return it }
        val paint = Paint()
        val groups = ArrayList<Group>()
        var name: String? = null
        var items = ArrayList<Emoji>()
        fun flush() {
            name?.let { groups += Group(it, icons[it] ?: Icon.EMOJI, items) }
            items = ArrayList()
        }
        context.assets.open("emoji.txt").bufferedReader(Charsets.UTF_8).useLines { lines ->
            for (line in lines) {
                if (line.isEmpty()) continue
                if (line.startsWith("@")) { flush(); name = line.substring(1); continue }
                val tab = line.indexOf('\t')
                val base = if (tab < 0) line else line.substring(0, tab)
                if (!paint.hasGlyph(base)) continue
                val variants = if (tab < 0) emptyList() else line.substring(tab + 1).split(' ').filter { it.isNotEmpty() && paint.hasGlyph(it) }
                items += Emoji(base, variants)
            }
        }
        flush()
        cache = groups
        return groups
    }
}

/** The emoji keyboard: category tabs, a scrolling grid, skin tones on long press, ABC / space / delete. */
@SuppressLint("ViewConstructor")
class EmojiPanel(context: Context, private val prefs: Prefs) : LinearLayout(context) {

    var onEmoji: ((String) -> Unit)? = null
    /** Private fields (passwords, "no learning" fields): emoji used there aren't remembered. */
    var incognito = false
    var onBack: (() -> Unit)? = null
    var onDelete: (() -> Unit)? = null
    var onSpace: (() -> Unit)? = null
    /** Search emoji by name, in English, Sinhala or Singlish (typed on the keys). */
    var onSearch: (() -> Unit)? = null

    private fun dp(v: Float) = TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, v, resources.displayMetrics).toInt()

    private var theme = KeyboardTheme.FROST
    private val groups = EmojiData.groups(context)
    private var tab = 0 // 0 = recent, 1.. = groups
    private val tabs = LinearLayout(context).apply { orientation = HORIZONTAL }
    private val grid = GridView(context)
    private val variantStrip = LinearLayout(context).apply {
        orientation = HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL
        visibility = View.GONE
        elevation = dp(6f).toFloat()
    }
    private val emptyLabel = TextView(context)
    private val bottom = LinearLayout(context).apply { orientation = HORIZONTAL }
    private var items: List<EmojiData.Emoji> = emptyList()

    /** The emoji style's font, or null for the phone's own emoji. */
    var emojiTypeface: Typeface? = null
        set(v) {
            if (field === v) return
            field = v
            adapter.notifyDataSetChanged()
            buildTabs()
        }

    private val adapter = object : BaseAdapter() {
        override fun getCount() = items.size
        override fun getItem(position: Int) = items[position]
        override fun getItemId(position: Int) = position.toLong()
        override fun getView(position: Int, convertView: View?, parent: ViewGroup?): View {
            val tv = (convertView as? TextView) ?: TextView(context).apply {
                gravity = Gravity.CENTER
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 27f)
                layoutParams = AbsListView.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(48f))
            }
            val e = items[position]
            tv.typeface = emojiTypeface ?: Typeface.DEFAULT
            tv.text = shown(e)
            return tv
        }
    }

    init {
        orientation = VERTICAL
        val tabScroll = HorizontalScrollView(context).apply {
            isHorizontalScrollBarEnabled = false
            isFillViewport = true
            addView(tabs, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT))
        }
        addView(tabScroll, LayoutParams(LayoutParams.MATCH_PARENT, dp(42f)))

        grid.numColumns = 8
        grid.stretchMode = GridView.STRETCH_COLUMN_WIDTH
        grid.isVerticalScrollBarEnabled = false
        grid.selector = GradientDrawable().apply { setColor(0x22888888) ; cornerRadius = dp(8f).toFloat() }
        grid.adapter = adapter
        grid.setOnItemClickListener { _, _, pos, _ ->
            hideVariants()
            pick(shown(items[pos]))
        }
        grid.setOnItemLongClickListener { _, view, pos, _ ->
            val e = items[pos]
            if (e.variants.isEmpty()) false else { showVariants(e, view); true }
        }
        grid.setOnScrollListener(object : AbsListView.OnScrollListener {
            override fun onScrollStateChanged(view: AbsListView?, state: Int) { if (state != 0) hideVariants() }
            override fun onScroll(view: AbsListView?, first: Int, visible: Int, total: Int) = Unit
        })
        emptyLabel.text = "Emoji you use will show here"
        emptyLabel.gravity = Gravity.CENTER
        emptyLabel.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f)
        val frame = FrameLayout(context)
        frame.addView(grid, FrameLayout.LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT))
        frame.addView(emptyLabel, FrameLayout.LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT))
        frame.addView(variantStrip, FrameLayout.LayoutParams(LayoutParams.WRAP_CONTENT, dp(52f)).apply {
            gravity = Gravity.TOP or Gravity.CENTER_HORIZONTAL
            topMargin = dp(4f)
        })
        addView(frame, LayoutParams(LayoutParams.MATCH_PARENT, 0, 1f))
        addView(bottom, LayoutParams(LayoutParams.MATCH_PARENT, dp(48f)))
        buildBottom()
        selectTab(if (prefs.recentEmoji().isEmpty()) 1 else 0)
    }

    fun applyTheme(t: KeyboardTheme) {
        theme = t
        background = null
        emptyLabel.setTextColor(t.labelHint)
        variantStrip.background = GradientDrawable().apply { setColor(t.popup); cornerRadius = dp(12f).toFloat() }
        buildTabs()
        buildBottom()
    }

    /** Called each time the panel opens, so recents are fresh. */
    fun refresh() {
        hideVariants()
        selectTab(if (tab == 0 && prefs.recentEmoji().isEmpty()) 1 else tab)
    }

    private fun shown(e: EmojiData.Emoji): String = prefs.skinTone(e.base) ?: e.base

    private fun pick(emoji: String) {
        if (!incognito) prefs.addRecentEmoji(emoji)
        onEmoji?.invoke(emoji)
    }

    private fun selectTab(index: Int) {
        tab = index
        items = if (index == 0) {
            val byText = groups.flatMap { g -> g.items }.associateBy { it.base }
            prefs.recentEmoji().map { r -> byText[r] ?: EmojiData.Emoji(r, emptyList()) }
        } else {
            groups[index - 1].items
        }
        emptyLabel.visibility = if (items.isEmpty()) View.VISIBLE else View.GONE
        adapter.notifyDataSetChanged()
        grid.setSelection(0)
        buildTabs()
    }

    private fun buildTabs() {
        tabs.removeAllViews()
        val icons = listOf(Icon.RECENT) + groups.map { it.icon }
        icons.forEachIndexed { i, icon ->
            tabs.addView(ImageView(context).apply {
                setImageDrawable(IconDrawable(icon, theme.label))
                scaleType = ImageView.ScaleType.CENTER_INSIDE
                setPadding(0, dp(8f), 0, dp(8f))
                alpha = if (i == tab) 1f else 0.55f
                background = if (i == tab) GradientDrawable().apply {
                    setColor(theme.keyFunction); cornerRadius = dp(10f).toFloat()
                } else null
                contentDescription = if (i == 0) "Recent" else groups[i - 1].name
                setOnClickListener { hideVariants(); selectTab(i) }
            }, LayoutParams(0, LayoutParams.MATCH_PARENT, 1f).apply { setMargins(dp(2f), dp(4f), dp(2f), dp(2f)) })
        }
    }

    private fun showVariants(e: EmojiData.Emoji, anchor: View) {
        variantStrip.removeAllViews()
        (listOf(e.base) + e.variants).forEach { v ->
            variantStrip.addView(TextView(context).apply {
                text = v
                emojiTypeface?.let { typeface = it }
                gravity = Gravity.CENTER
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 27f)
                setOnClickListener {
                    prefs.setSkinTone(e.base, v)
                    adapter.notifyDataSetChanged()
                    hideVariants()
                    pick(v)
                }
            }, LayoutParams(dp(48f), LayoutParams.MATCH_PARENT))
        }
        val lp = variantStrip.layoutParams as FrameLayout.LayoutParams
        lp.topMargin = (anchor.top - dp(56f)).coerceAtLeast(dp(4f))
        variantStrip.layoutParams = lp
        variantStrip.visibility = View.VISIBLE
    }

    private fun hideVariants() { variantStrip.visibility = View.GONE }

    @SuppressLint("ClickableViewAccessibility")
    private fun buildBottom() {
        bottom.removeAllViews()
        fun keyBg(c: Int) = GradientDrawable().apply { setColor(c); cornerRadius = dp(7f).toFloat() }
        val abc = TextView(context).apply {
            text = "ABC"
            gravity = Gravity.CENTER
            setTypeface(typeface, Typeface.BOLD)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 15f)
            setTextColor(theme.label)
            background = keyBg(theme.keyFunction)
            setOnClickListener { hideVariants(); onBack?.invoke() }
        }
        val space = View(context).apply {
            background = keyBg(theme.key)
            contentDescription = "Space"
            setOnClickListener { onSpace?.invoke() }
        }
        val del = ImageView(context).apply {
            setImageDrawable(IconDrawable(Icon.BACKSPACE, theme.label))
            setPadding(dp(12f), dp(10f), dp(12f), dp(10f))
            background = keyBg(theme.keyFunction)
            contentDescription = "Delete"
            RepeatTouch.attach(this) { onDelete?.invoke() }
        }
        val search = ImageView(context).apply {
            setImageDrawable(IconDrawable(Icon.SEARCH, theme.label))
            setPadding(dp(12f), dp(10f), dp(12f), dp(10f))
            background = keyBg(theme.keyFunction)
            contentDescription = "Search emoji"
            setOnClickListener { hideVariants(); onSearch?.invoke() }
        }
        fun lp(w: Float) = LayoutParams(0, LayoutParams.MATCH_PARENT, w).apply { setMargins(dp(3f), dp(4f), dp(3f), dp(6f)) }
        bottom.addView(abc, lp(1.5f))
        bottom.addView(search, lp(1.2f))
        bottom.addView(space, lp(3.8f))
        bottom.addView(del, lp(1.5f))
    }
}

/**
 * Fires on press, then repeats while held (for delete buttons outside the key grid). Use
 * [attach]: it also handles a plain click, which is how TalkBack and Switch Access press a button.
 */
class RepeatTouch(private val action: () -> Unit) : View.OnTouchListener {
    private val handler = Handler(Looper.getMainLooper())
    private var held: View? = null
    private val repeat = object : Runnable {
        override fun run() {
            // The button went away (panel closed) or lost the finger without an UP: stop.
            val v = held
            if (v == null || !v.isAttachedToWindow || !v.isPressed) { stop(); return }
            action()
            handler.postDelayed(this, 60)
        }
    }

    private fun stop() {
        handler.removeCallbacks(repeat)
        held?.isPressed = false
        held = null
    }

    @SuppressLint("ClickableViewAccessibility")
    override fun onTouch(v: View, e: MotionEvent): Boolean {
        when (e.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                stop()
                held = v
                v.isPressed = true
                action()
                handler.postDelayed(repeat, 400)
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> stop()
        }
        return true
    }

    companion object {
        /** Repeats on [v] while held, and acts once on an accessibility click. */
        fun attach(v: View, action: () -> Unit) {
            val r = RepeatTouch(action)
            v.setOnTouchListener(r)
            v.setOnClickListener { action() }
            v.addOnAttachStateChangeListener(object : View.OnAttachStateChangeListener {
                override fun onViewAttachedToWindow(view: View) {}
                override fun onViewDetachedFromWindow(view: View) = r.stop()
            })
        }
    }
}
