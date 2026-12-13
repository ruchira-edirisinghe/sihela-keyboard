package lk.sihela.keyboard.ime

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView

/**
 * Voice typing, shown where the keys are: tap the mic and speak Sinhala or English. Words show
 * in the text box as they are heard and stay there when you stop. Uses the phone's speech
 * recognition service (usually Google's, which may send the audio to Google to recognise it).
 */
@SuppressLint("ViewConstructor")
class VoicePanel(context: Context) : LinearLayout(context) {

    /** Back to the keys. */
    var onBack: (() -> Unit)? = null
    /** Words heard so far (shown as they come). */
    var onPartial: ((String) -> Unit)? = null
    /** The final words for one go: type them. */
    var onFinal: ((String) -> Unit)? = null
    /** No microphone permission yet: open the settings screen that asks for it. */
    var onNeedPermission: (() -> Unit)? = null
    var onDelete: (() -> Unit)? = null

    var sinhala = true
        set(v) { field = v; styleLanguage() }

    private var theme = KeyboardTheme.FROST
    private var recognizer: SpeechRecognizer? = null
    private var listening = false
    private var level = 0f

    private fun dp(v: Float) = TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, v, resources.displayMetrics).toInt()

    private val topBar = LinearLayout(context).apply { orientation = HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
    private val status = TextView(context).apply {
        gravity = Gravity.CENTER
        setTextSize(TypedValue.COMPLEX_UNIT_SP, 15f)
        setPadding(dp(16f), 0, dp(16f), 0)
    }
    private val mic = MicButton(context)
    private val langRow = LinearLayout(context).apply { orientation = HORIZONTAL; gravity = Gravity.CENTER }
    private val langSi = langChip("සිංහල") { sinhala = true; restartIfListening() }
    private val langEn = langChip("English") { sinhala = false; restartIfListening() }

    init {
        orientation = VERTICAL
        addView(topBar, LayoutParams(LayoutParams.MATCH_PARENT, dp(44f)))
        val middle = FrameLayout(context)
        middle.addView(mic, FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT))
        addView(middle, LayoutParams(LayoutParams.MATCH_PARENT, 0, 1f))
        addView(status, LayoutParams(LayoutParams.MATCH_PARENT, dp(44f)))
        langRow.addView(langSi, LayoutParams(dp(96f), dp(36f)).apply { marginEnd = dp(8f) })
        langRow.addView(langEn, LayoutParams(dp(96f), dp(36f)))
        addView(langRow, LayoutParams(LayoutParams.MATCH_PARENT, dp(52f)))
        mic.contentDescription = "Speak"
        mic.setOnClickListener { if (listening) stop() else start() }
        rebuildTop()
    }

    fun applyTheme(t: KeyboardTheme) {
        theme = t
        status.setTextColor(t.label)
        mic.invalidate()
        styleLanguage()
        rebuildTop()
    }

    private fun rebuildTop() {
        topBar.removeAllViews()
        topBar.addView(iconButton(Icon.BACK, "Back to keyboard") { onBack?.invoke() })
        val titles = LinearLayout(context).apply { orientation = VERTICAL }
        titles.addView(TextView(context).apply {
            text = "Voice typing"
            setTextColor(theme.label)
            setTypeface(typeface, Typeface.BOLD)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 16f)
        })
        // Unlike typing, voice leaves Sihela: say so where it happens.
        titles.addView(TextView(context).apply {
            text = "Your voice goes to the phone's speech service (often Google)"
            setTextColor(theme.labelHint)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 11f)
            maxLines = 1
            ellipsize = android.text.TextUtils.TruncateAt.END
        })
        topBar.addView(titles, LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f))
        topBar.addView(iconButton(Icon.BACKSPACE, "Delete") { onDelete?.invoke() })
        topBar.addView(iconButton(Icon.KEYBOARD, "Back to keyboard") { onBack?.invoke() })
    }

    private fun langChip(label: String, onClick: () -> Unit) = TextView(context).apply {
        text = label
        gravity = Gravity.CENTER
        setTypeface(typeface, Typeface.BOLD)
        setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f)
        setOnClickListener { onClick() }
    }

    private fun styleLanguage() {
        for ((v, on) in listOf(langSi to sinhala, langEn to !sinhala)) {
            v.background = GradientDrawable().apply {
                cornerRadius = dp(18f).toFloat()
                setColor(if (on) theme.accent else theme.chip)
            }
            v.setTextColor(if (on) theme.onAccent else theme.label)
        }
    }

    private fun iconButton(icon: Icon, description: String, onClick: () -> Unit): View = ImageView(context).apply {
        setImageDrawable(IconDrawable(icon, theme.label))
        setPadding(dp(11f), dp(11f), dp(11f), dp(11f))
        contentDescription = description
        setOnClickListener { onClick() }
        layoutParams = LayoutParams(dp(44f), dp(44f))
    }

    /** For screenshots: looks like it is listening, with [heard] as the status line. */
    internal fun showPreview(heard: String) {
        listening = true
        level = 0.7f
        status.text = heard
        mic.invalidate()
    }

    /** Shown when the panel opens: starts listening straight away if it can. */
    fun open() {
        if (!hasPermission()) {
            status.text = "Voice typing needs the microphone. Tap the mic to allow it."
            return
        }
        start()
    }

    private fun hasPermission() =
        context.checkSelfPermission(Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED

    private fun restartIfListening() { if (listening) { stop(); start() } }

    private fun start() {
        if (!hasPermission()) { onNeedPermission?.invoke(); return }
        if (!SpeechRecognizer.isRecognitionAvailable(context)) {
            status.text = "This phone has no speech recognition service (such as the Google app)."
            return
        }
        val r = recognizer ?: SpeechRecognizer.createSpeechRecognizer(context).also {
            it.setRecognitionListener(listener)
            recognizer = it
        }
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, if (sinhala) "si-LK" else "en-US")
            putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
            putExtra(RecognizerIntent.EXTRA_CALLING_PACKAGE, context.packageName)
        }
        listening = true
        status.text = if (sinhala) "Listening… speak Sinhala" else "Listening… speak English"
        mic.invalidate()
        runCatching { r.startListening(intent) }.onFailure {
            listening = false
            status.text = "Couldn't start listening. Tap the mic to try again."
        }
    }

    fun stop() {
        if (!listening) return
        listening = false
        level = 0f
        runCatching { recognizer?.stopListening() }
        mic.invalidate()
    }

    /** Closes the recognizer (the panel is going away). */
    fun release() {
        listening = false
        runCatching { recognizer?.cancel() }
        runCatching { recognizer?.destroy() }
        recognizer = null
    }

    private val listener = object : RecognitionListener {
        override fun onReadyForSpeech(params: Bundle?) {}
        override fun onBeginningOfSpeech() {}
        override fun onRmsChanged(rmsdB: Float) {
            level = ((rmsdB + 2f) / 12f).coerceIn(0f, 1f)
            mic.invalidate()
        }
        override fun onBufferReceived(buffer: ByteArray?) {}
        override fun onEndOfSpeech() {
            level = 0f
            status.text = "Working it out…"
        }
        override fun onError(error: Int) {
            listening = false
            level = 0f
            mic.invalidate()
            status.text = when (error) {
                SpeechRecognizer.ERROR_NO_MATCH, SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> "Didn't catch that. Tap the mic and speak."
                SpeechRecognizer.ERROR_NETWORK, SpeechRecognizer.ERROR_NETWORK_TIMEOUT, SpeechRecognizer.ERROR_SERVER ->
                    "Voice typing needs the internet here. Check the connection and tap the mic."
                SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> "Voice typing needs the microphone. Tap the mic to allow it."
                SpeechRecognizer.ERROR_RECOGNIZER_BUSY -> "The microphone is busy. Try again in a moment."
                SpeechRecognizer.ERROR_LANGUAGE_NOT_SUPPORTED, SpeechRecognizer.ERROR_LANGUAGE_UNAVAILABLE ->
                    "This language isn't available for voice typing on this phone."
                else -> "Voice typing stopped. Tap the mic to try again."
            }
            onPartial?.invoke("")
        }
        override fun onResults(results: Bundle?) {
            listening = false
            level = 0f
            mic.invalidate()
            val text = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull().orEmpty().trim()
            status.text = if (text.isEmpty()) "Didn't catch that. Tap the mic and speak." else "Tap the mic to say more"
            onFinal?.invoke(text)
        }
        override fun onPartialResults(partialResults: Bundle?) {
            val text = partialResults?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull().orEmpty()
            if (text.isNotBlank()) onPartial?.invoke(text)
        }
        override fun onEvent(eventType: Int, params: Bundle?) {}
    }

    /** The round mic button; a ring grows with the voice while listening. */
    private inner class MicButton(context: Context) : View(context) {
        private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        private val iconPaint = Paint(Paint.ANTI_ALIAS_FLAG)
        private val box = android.graphics.RectF()

        override fun onDraw(canvas: Canvas) {
            val cx = width / 2f
            val cy = height / 2f
            // The ring needs room: never bigger than 56dp, never past the view's edges.
            val r = minOf(minOf(width, height) / 2f, TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, 56f, resources.displayMetrics))
            if (listening) {
                paint.color = (theme.accent and 0x00FFFFFF) or (0x40 shl 24)
                canvas.drawCircle(cx, cy, r * (0.72f + 0.28f * level), paint)
            }
            paint.color = if (listening) theme.accent else theme.chip
            canvas.drawCircle(cx, cy, r * 0.62f, paint)
            val s = r * 0.62f
            box.set(cx - s * 0.6f, cy - s * 0.6f, cx + s * 0.6f, cy + s * 0.6f)
            Icons.draw(canvas, Icon.MIC, box, if (listening) theme.onAccent else theme.label, iconPaint)
        }
    }
}
