package lk.sihela.keyboard.ai

import android.app.Activity
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.Bundle
import android.util.TypedValue
import android.view.Gravity
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.TextView
import android.window.OnBackInvokedDispatcher
import lk.sihela.keyboard.Prefs
import lk.sihela.keyboard.ime.KeyboardStyle

/**
 * Runs one writing-tools job for the keyboard (see [AiRelay]): a see-through screen with a small
 * "Rewriting…" card at the bottom, over the app being typed in. It closes by itself as soon as
 * the AI answers, and the keyboard comes back with the result.
 */
class AiRunActivity : Activity() {
    private var job: AiRelay.Job? = null
    private var engine: WritingEngine? = null
    private var started = false
    private lateinit var status: TextView

    private fun dp(v: Float) = TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, v, resources.displayMetrics).toInt()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val j = AiRelay.job
        // Recreated after the job ended (or the process restarted): nothing to do.
        if (j == null || j.finished || savedInstanceState != null) { finishQuietly(); return }
        job = j
        j.started = true
        val theme = runCatching { KeyboardStyle.load(this, Prefs(this)).theme.withKeyColor(Prefs(this).keyColor) }.getOrNull()
        val cardColor = theme?.key ?: 0xFFFFFFFF.toInt()
        val textColor = theme?.label ?: 0xFF17171C.toInt()
        val hintColor = theme?.labelHint ?: 0xFF6B6B75.toInt()
        val accent = theme?.accent ?: 0xFF5B5BF0.toInt()

        status = TextView(this).apply {
            text = j.task.working
            setTextColor(textColor)
            setTypeface(typeface, Typeface.BOLD)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 15f)
        }
        val texts = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            addView(status)
            addView(TextView(this@AiRunActivity).apply {
                text = "On-device AI · your text stays on this phone"
                setTextColor(hintColor)
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
            })
        }
        val cancel = TextView(this).apply {
            text = "Cancel"
            setTextColor(accent)
            setTypeface(typeface, Typeface.BOLD)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f)
            setPadding(dp(14f), dp(10f), dp(14f), dp(10f))
            setOnClickListener { cancelJob() }
        }
        val card = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(18f), dp(14f), dp(8f), dp(14f))
            background = GradientDrawable().apply { cornerRadius = dp(20f).toFloat(); setColor(cardColor) }
            elevation = dp(8f).toFloat()
            addView(ProgressBar(this@AiRunActivity).apply { isIndeterminate = true }, LinearLayout.LayoutParams(dp(26f), dp(26f)))
            addView(texts, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply { marginStart = dp(14f) })
            addView(cancel)
        }
        val root = FrameLayout(this)
        root.addView(card, FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.BOTTOM).apply {
            setMargins(dp(16f), dp(16f), dp(16f), dp(48f))
        })
        setContentView(root)
        // Android 13+: the back gesture cancels too (onBackPressed isn't called for it on 16+).
        if (Build.VERSION.SDK_INT >= 33) {
            onBackInvokedDispatcher.registerOnBackInvokedCallback(OnBackInvokedDispatcher.PRIORITY_DEFAULT) { cancelJob() }
        }
    }

    override fun onResume() {
        super.onResume()
        val j = job ?: return
        if (started) return
        started = true
        // Now this app is on screen, so the AI will answer.
        val e = MlKitWritingEngine(this).also { engine = it }
        e.run(j.task, j.text,
            onProgress = { status.text = it },
            onDone = { r -> deliver(j) { j.result = r } })
    }

    @Deprecated("Activity.onBackPressed")
    @Suppress("GestureBackNavigation") // Back on Android 12 and older; 13+ uses the callback above.
    override fun onBackPressed() = cancelJob()

    private fun cancelJob() {
        val j = job ?: return finishQuietly()
        engine?.cancel()
        deliver(j) { j.cancelled = true }
    }

    private fun deliver(j: AiRelay.Job, update: () -> Unit) {
        if (!j.finished) {
            update()
            AiRelay.onFinished?.invoke(j)
        }
        finishQuietly()
    }

    private fun finishQuietly() {
        if (isFinishing) return
        finish()
        @Suppress("DEPRECATION") overridePendingTransition(0, 0)
    }

    override fun onDestroy() {
        super.onDestroy()
        val j = job
        // Closed some other way (another app opened): the keyboard mustn't wait for ever.
        if (j != null && !j.finished) { engine?.cancel(); j.cancelled = true; AiRelay.onFinished?.invoke(j) }
        engine?.close()
    }
}
