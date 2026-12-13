package lk.sihela.keyboard.ai

import android.content.Context
import android.os.Handler
import android.os.Looper
import com.google.common.util.concurrent.ListenableFuture
import com.google.mlkit.common.sdkinternal.MlKitContext
import com.google.mlkit.genai.common.DownloadCallback
import com.google.mlkit.genai.common.FeatureStatus
import com.google.mlkit.genai.common.GenAiException
import com.google.mlkit.genai.proofreading.Proofreader
import com.google.mlkit.genai.proofreading.ProofreaderOptions
import com.google.mlkit.genai.proofreading.Proofreading
import com.google.mlkit.genai.proofreading.ProofreadingRequest
import com.google.mlkit.genai.rewriting.Rewriter
import com.google.mlkit.genai.rewriting.RewriterOptions
import com.google.mlkit.genai.rewriting.Rewriting
import com.google.mlkit.genai.rewriting.RewritingRequest
import com.google.mlkit.genai.summarization.Summarization
import com.google.mlkit.genai.summarization.SummarizationRequest
import com.google.mlkit.genai.summarization.Summarizer
import com.google.mlkit.genai.summarization.SummarizerOptions
import java.util.concurrent.ExecutionException

/** One writing-tools job. */
sealed class AiTask(val title: String, val working: String) {
    object Proofread : AiTask("Proofread", "Checking spelling and grammar…")
    object Summarise : AiTask("Summarise", "Summarising…")
    class Rewrite(val tone: Tone) : AiTask(tone.label, "Rewriting…")
    /** Every tone at once; the user picks the one they want. */
    object RewriteAll : AiTask("Rewrite", "Rewriting in every tone…")

    enum class Tone(val label: String, val outputType: Int) {
        REPHRASE("Rephrase", RewriterOptions.OutputType.REPHRASE),
        FRIENDLY("Friendly", RewriterOptions.OutputType.FRIENDLY),
        PROFESSIONAL("Professional", RewriterOptions.OutputType.PROFESSIONAL),
        SHORTEN("Shorten", RewriterOptions.OutputType.SHORTEN),
        ELABORATE("Elaborate", RewriterOptions.OutputType.ELABORATE),
        EMOJIFY("Emojify", RewriterOptions.OutputType.EMOJIFY),
    }
}

/**
 * What a job gives back: the options to choose from as (label, text), in order. One for
 * Proofread and Summarise; one per tone for [AiTask.RewriteAll].
 */
class AiOutput(val options: List<Pair<String, String>>) {
    init { require(options.isNotEmpty()) }
}

/** What the writing tools can do on this phone. */
enum class AiAvailability { CHECKING, READY, NEEDS_DOWNLOAD, DOWNLOADING, UNAVAILABLE }

/**
 * Runs writing-tools jobs. Callbacks always arrive on the main thread. Only the newest job
 * reports back: starting another (or [cancel]) silences the one before.
 */
interface WritingEngine {
    fun availability(onResult: (AiAvailability) -> Unit)
    fun run(task: AiTask, text: String, onProgress: (String) -> Unit, onDone: (Result<AiOutput>) -> Unit)
    fun cancel()
    fun close()
}

/** A message for the user, as opposed to a bug. */
class AiProblem(message: String) : Exception(message)

/**
 * Writing tools on Google's on-device model (Gemini Nano through Android's AICore), via ML Kit
 * GenAI. The text never leaves the phone. ML Kit is only started here, when the user has turned
 * the tools on and uses them (its automatic start-up provider is removed in the manifest).
 */
class MlKitWritingEngine(context: Context) : WritingEngine {
    private val app = context.applicationContext
    private val main = Handler(Looper.getMainLooper())
    private val mainExecutor = java.util.concurrent.Executor { main.post(it) }
    private var generation = 0

    private var proofreader: Proofreader? = null
    private var summarizers = HashMap<Int, Summarizer>()
    private var rewriters = HashMap<AiTask.Tone, Rewriter>()

    private fun start() {
        MlKitContext.initializeIfNeeded(app)
    }

    private fun proofreader(): Proofreader = proofreader ?: Proofreading.getClient(
        ProofreaderOptions.builder(app)
            .setInputType(ProofreaderOptions.InputType.KEYBOARD)
            .setLanguage(ProofreaderOptions.Language.ENGLISH)
            .build()
    ).also { proofreader = it }

    private fun summarizer(bullets: Int): Summarizer = summarizers.getOrPut(bullets) {
        Summarization.getClient(
            SummarizerOptions.builder(app)
                .setInputType(SummarizerOptions.InputType.ARTICLE)
                .setOutputType(bullets)
                .setLanguage(SummarizerOptions.Language.ENGLISH)
                .setLongInputAutoTruncationEnabled(true)
                .build()
        )
    }

    private fun rewriter(tone: AiTask.Tone): Rewriter = rewriters.getOrPut(tone) {
        Rewriting.getClient(
            RewriterOptions.builder(app)
                .setOutputType(tone.outputType)
                .setLanguage(RewriterOptions.Language.ENGLISH)
                .build()
        )
    }

    override fun availability(onResult: (AiAvailability) -> Unit) {
        val status = try {
            start()
            proofreader().checkFeatureStatus()
        } catch (e: Throwable) {
            onResult(AiAvailability.UNAVAILABLE); return
        }
        whenDone(status) { r ->
            onResult(
                when (r.getOrNull()) {
                    FeatureStatus.AVAILABLE -> AiAvailability.READY
                    FeatureStatus.DOWNLOADABLE -> AiAvailability.NEEDS_DOWNLOAD
                    FeatureStatus.DOWNLOADING -> AiAvailability.DOWNLOADING
                    else -> AiAvailability.UNAVAILABLE
                }
            )
        }
    }

    override fun run(task: AiTask, text: String, onProgress: (String) -> Unit, onDone: (Result<AiOutput>) -> Unit) {
        val gen = ++generation
        var answered = false
        val done: (Result<AiOutput>) -> Unit = {
            if (gen == generation && !answered) {
                answered = true
                clearDeadline()
                onDone(it)
            }
        }
        val progress: (String) -> Unit = { if (gen == generation && !answered) onProgress(it) }
        val fail: (Throwable) -> Unit = { done(Result.failure(explain(it))) }
        val noAnswer = { done(Result.failure(AiProblem(NO_ANSWER))) }
        fun one(label: String, r: Result<String>) =
            done(r.nonEmpty().map { AiOutput(listOf(label to it)) })
        // AICore can leave a request hanging (a model still downloading, a busy service): never
        // wait for ever. Downloads push the deadline back each time they report progress.
        deadline(gen, ANSWER_MS, noAnswer)
        try {
            start()
            when (task) {
                AiTask.Proofread -> {
                    val c = proofreader()
                    prepare(gen, c.checkFeatureStatus(), c::downloadFeature, progress, fail, noAnswer) {
                        whenDone(c.runInference(ProofreadingRequest.builder(text).build())) { r ->
                            one(task.title, r.map { res -> res.results.firstOrNull()?.text?.trim().orEmpty() })
                        }
                    }
                }
                AiTask.Summarise -> {
                    val c = summarizer(if (text.length > 1500) SummarizerOptions.OutputType.THREE_BULLETS else SummarizerOptions.OutputType.ONE_BULLET)
                    prepare(gen, c.checkFeatureStatus(), c::downloadFeature, progress, fail, noAnswer) {
                        whenDone(c.runInference(SummarizationRequest.builder(text).build())) { r ->
                            one(task.title, r.map { tidySummary(it.summary) })
                        }
                    }
                }
                is AiTask.Rewrite -> {
                    val c = rewriter(task.tone)
                    prepare(gen, c.checkFeatureStatus(), c::downloadFeature, progress, fail, noAnswer) {
                        whenDone(c.runInference(RewritingRequest.builder(text).build())) { r ->
                            one(task.title, r.map { res -> res.results.firstOrNull()?.text?.trim().orEmpty() })
                        }
                    }
                }
                AiTask.RewriteAll -> rewriteAll(gen, text, progress, done)
            }
        } catch (e: Throwable) {
            fail(e)
        }
    }

    /**
     * Every tone, one after another (the on-device model runs one request at a time). A tone
     * that fails or says nothing is left out; the first one failing means the model itself
     * can't be used, so that is reported. Stuck part-way: the tones done so far are shown.
     */
    private fun rewriteAll(gen: Int, text: String, progress: (String) -> Unit, done: (Result<AiOutput>) -> Unit) {
        val tones = AiTask.Tone.entries
        val out = ArrayList<Pair<String, String>>()
        var firstError: Throwable? = null
        fun finish() {
            done(
                if (out.isNotEmpty()) Result.success(AiOutput(out.toList()))
                else Result.failure(explain(firstError ?: AiProblem("The AI didn't return anything. Try again or change the text.")))
            )
        }
        val stuck = { if (out.isNotEmpty()) finish() else done(Result.failure(AiProblem(NO_ANSWER))) }
        fun step(i: Int) {
            if (gen != generation) return
            if (i == tones.size) { finish(); return }
            val tone = tones[i]
            progress("Rewriting ${i + 1} of ${tones.size}: ${tone.label}…")
            deadline(gen, ANSWER_MS, stuck)
            val next: (Throwable?) -> Unit = { e ->
                if (e != null && firstError == null) firstError = e
                // The first tone failing is the model, not the tone: don't try five more times.
                if (e != null && i == 0) done(Result.failure(explain(e))) else step(i + 1)
            }
            try {
                val c = rewriter(tone)
                prepare(gen, c.checkFeatureStatus(), c::downloadFeature, progress, { next(it) }, stuck) {
                    whenDone(c.runInference(RewritingRequest.builder(text).build())) { r ->
                        val t = r.getOrNull()?.results?.firstOrNull()?.text?.trim().orEmpty()
                        // The same wording twice (Rephrase and Friendly can agree) is shown once.
                        if (t.isNotEmpty() && out.none { it.second == t }) out += tone.label to t
                        next(r.exceptionOrNull())
                    }
                }
            } catch (e: Throwable) {
                next(e)
            }
        }
        step(0)
    }

    /** Checks the model is on the phone, downloads it if needed, then calls [go]. */
    private fun prepare(
        gen: Int,
        status: ListenableFuture<Int>,
        download: (DownloadCallback) -> ListenableFuture<Void>,
        progress: (String) -> Unit,
        fail: (Throwable) -> Unit,
        onTimeout: () -> Unit,
        go: () -> Unit,
    ) {
        whenDone(status) { r ->
            when (r.getOrElse { fail(it); return@whenDone }) {
                FeatureStatus.AVAILABLE -> go()
                // Downloading (by Android or by us): a request made then could wait for the whole
                // download with no word. Follow the download instead, and run once it is done.
                FeatureStatus.DOWNLOADING, FeatureStatus.DOWNLOADABLE -> {
                    progress("Downloading the AI model…")
                    var total = 0L
                    // No progress for a while: Android is holding the download back (often until Wi-Fi).
                    val stalled = { fail(AiProblem(DOWNLOAD_WAITING)) }
                    deadline(gen, STALL_MS, stalled)
                    runCatching {
                        download(object : DownloadCallback {
                            override fun onDownloadStarted(bytesToDownload: Long) {
                                total = bytesToDownload
                                main.post { deadline(gen, STALL_MS, stalled) }
                            }
                            override fun onDownloadProgress(totalBytesDownloaded: Long) {
                                main.post {
                                    deadline(gen, STALL_MS, stalled)
                                    if (total > 0) progress("Downloading the AI model… ${(totalBytesDownloaded * 100 / total).coerceIn(0, 100)}%")
                                }
                            }
                            override fun onDownloadCompleted() {
                                main.post { deadline(gen, ANSWER_MS, onTimeout); go() }
                            }
                            override fun onDownloadFailed(e: GenAiException) { main.post { fail(e) } }
                        })
                    }.onFailure { fail(it) }
                }
                else -> fail(AiProblem(UNAVAILABLE))
            }
        }
    }

    private fun <T> whenDone(f: ListenableFuture<T>, block: (Result<T>) -> Unit) {
        f.addListener({
            val r = try {
                Result.success(f.get())
            } catch (e: ExecutionException) {
                Result.failure(e.cause ?: e)
            } catch (e: Throwable) {
                Result.failure(e)
            }
            block(r)
        }, mainExecutor)
    }

    private fun Result<String>.nonEmpty(): Result<String> = fold(
        onSuccess = { if (it.isBlank()) Result.failure(AiProblem("The AI didn't return anything. Try again or change the text.")) else Result.success(it) },
        onFailure = { Result.failure(explain(it)) },
    )

    private fun explain(e: Throwable): Throwable {
        if (e is AiProblem) return e
        val code = (e as? GenAiException)?.errorCode ?: ((e.cause as? GenAiException)?.errorCode)
        val msg = (e.message ?: "").lowercase()
        // The error code and the library's own message (never the user's text) for diagnosis.
        android.util.Log.w("sihela-ai", "writing tool failed: code=$code ${e.javaClass.simpleName}: ${e.message?.take(300)}")
        return AiProblem(
            when {
                "background" in msg -> "Android only lets the app on screen use the on-device AI. Try again."
                code == 606 || "not_found" in msg || "not found" in msg || "unavailable" in msg -> UNAVAILABLE
                "busy" in msg || "quota" in msg -> "The AI is busy. Try again in a moment."
                // "Input text length is smaller than the minimum ...": a text too short, not too long.
                "minimum" in msg || "smaller than" in msg || "too short" in msg ->
                    "That text is too short for this. Add a few more sentences and try again."
                "token" in msg || "too long" in msg || "maximum" in msg || "exceed" in msg || "length" in msg ->
                    "That text is too long. Select a shorter part and try again."
                else -> "The AI couldn't do that" + (code?.let { " (error $it)" } ?: "") + ". Try again."
            }
        )
    }

    /** Runs [onTimeout] in [ms] unless job [gen] answers first; a new deadline replaces the old one. */
    private fun deadline(gen: Int, ms: Long, onTimeout: () -> Unit) {
        clearDeadline()
        val r = Runnable { if (gen == generation) onTimeout() }
        timer = r
        main.postDelayed(r, ms)
    }

    private var timer: Runnable? = null

    private fun clearDeadline() {
        timer?.let { main.removeCallbacks(it) }
        timer = null
    }

    override fun cancel() { clearDeadline(); generation++ }

    override fun close() {
        clearDeadline()
        generation++
        runCatching { proofreader?.close() }
        summarizers.values.forEach { runCatching { it.close() } }
        rewriters.values.forEach { runCatching { it.close() } }
        proofreader = null
        summarizers.clear()
        rewriters.clear()
    }

    companion object {
        /**
         * The summary as it should be pasted: the model writes Markdown bullets ("* "). One
         * point becomes a plain sentence; several get proper bullets.
         */
        internal fun tidySummary(raw: String): String {
            val points = raw.lines().map { it.trim().removePrefix("* ").removePrefix("- ").removePrefix("• ").trim() }
                .filter { it.isNotEmpty() }
            return if (points.size <= 1) points.firstOrNull().orEmpty() else points.joinToString("\n") { "• $it" }
        }

        /** The summariser (ARTICLE input) refuses anything shorter than this many characters. */
        const val SUMMARY_MIN_CHARS = 400

        /** How long a request may take once the model is on the phone. */
        private const val ANSWER_MS = 45_000L
        /** How long a model download may go without any progress. */
        private const val STALL_MS = 25_000L

        const val NO_ANSWER = "The on-device AI didn't answer. Close the writing tools and try again; if it keeps " +
            "happening, restart the phone (Android's AI service can get stuck)."
        const val DOWNLOAD_WAITING = "Android is still getting the on-device AI model ready and hasn't started the " +
            "download. Connect to Wi-Fi, keep the phone charging for a while, then try again."

        const val UNAVAILABLE = "This phone doesn't have Google's on-device AI (Gemini Nano). It is on recent " +
            "flagships such as the Galaxy S25 and Pixel 9 series."
    }
}
