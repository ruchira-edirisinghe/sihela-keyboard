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

    enum class Tone(val label: String, val outputType: Int) {
        REPHRASE("Rephrase", RewriterOptions.OutputType.REPHRASE),
        FRIENDLY("Friendly", RewriterOptions.OutputType.FRIENDLY),
        PROFESSIONAL("Professional", RewriterOptions.OutputType.PROFESSIONAL),
        SHORTEN("Shorten", RewriterOptions.OutputType.SHORTEN),
        ELABORATE("Elaborate", RewriterOptions.OutputType.ELABORATE),
        EMOJIFY("Emojify", RewriterOptions.OutputType.EMOJIFY),
    }
}

/** What the writing tools can do on this phone. */
enum class AiAvailability { CHECKING, READY, NEEDS_DOWNLOAD, DOWNLOADING, UNAVAILABLE }

/**
 * Runs writing-tools jobs. Callbacks always arrive on the main thread. Only the newest job
 * reports back: starting another (or [cancel]) silences the one before.
 */
interface WritingEngine {
    fun availability(onResult: (AiAvailability) -> Unit)
    fun run(task: AiTask, text: String, onProgress: (String) -> Unit, onDone: (Result<String>) -> Unit)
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

    override fun run(task: AiTask, text: String, onProgress: (String) -> Unit, onDone: (Result<String>) -> Unit) {
        val gen = ++generation
        val done: (Result<String>) -> Unit = { if (gen == generation) onDone(it) }
        val progress: (String) -> Unit = { if (gen == generation) onProgress(it) }
        try {
            start()
            when (task) {
                AiTask.Proofread -> {
                    val c = proofreader()
                    prepare(c.checkFeatureStatus(), c::downloadFeature, progress, done) {
                        whenDone(c.runInference(ProofreadingRequest.builder(text).build())) { r ->
                            done(r.map { res -> res.results.firstOrNull()?.text?.trim().orEmpty() }.nonEmpty())
                        }
                    }
                }
                AiTask.Summarise -> {
                    val c = summarizer(if (text.length > 1500) SummarizerOptions.OutputType.THREE_BULLETS else SummarizerOptions.OutputType.ONE_BULLET)
                    prepare(c.checkFeatureStatus(), c::downloadFeature, progress, done) {
                        whenDone(c.runInference(SummarizationRequest.builder(text).build())) { r ->
                            done(r.map { tidySummary(it.summary) }.nonEmpty())
                        }
                    }
                }
                is AiTask.Rewrite -> {
                    val c = rewriter(task.tone)
                    prepare(c.checkFeatureStatus(), c::downloadFeature, progress, done) {
                        whenDone(c.runInference(RewritingRequest.builder(text).build())) { r ->
                            done(r.map { res -> res.results.firstOrNull()?.text?.trim().orEmpty() }.nonEmpty())
                        }
                    }
                }
            }
        } catch (e: Throwable) {
            done(Result.failure(explain(e)))
        }
    }

    /** Checks the model is on the phone, downloads it if needed, then calls [go]. */
    private fun prepare(
        status: ListenableFuture<Int>,
        download: (DownloadCallback) -> ListenableFuture<Void>,
        progress: (String) -> Unit,
        done: (Result<String>) -> Unit,
        go: () -> Unit,
    ) {
        whenDone(status) { r ->
            when (r.getOrElse { done(Result.failure(explain(it))); return@whenDone }) {
                FeatureStatus.AVAILABLE -> go()
                // Already downloading: a request made now runs once the download is done.
                FeatureStatus.DOWNLOADING -> { progress("Getting the AI model ready…"); go() }
                FeatureStatus.DOWNLOADABLE -> {
                    progress("Downloading the AI model…")
                    var total = 0L
                    download(object : DownloadCallback {
                        override fun onDownloadStarted(bytesToDownload: Long) { total = bytesToDownload }
                        override fun onDownloadProgress(totalBytesDownloaded: Long) {
                            if (total > 0) main.post {
                                progress("Downloading the AI model… ${(totalBytesDownloaded * 100 / total).coerceIn(0, 100)}%")
                            }
                        }
                        override fun onDownloadCompleted() { main.post(go) }
                        override fun onDownloadFailed(e: GenAiException) { main.post { done(Result.failure(explain(e))) } }
                    })
                }
                else -> done(Result.failure(AiProblem(UNAVAILABLE)))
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

    override fun cancel() { generation++ }

    override fun close() {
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

        const val UNAVAILABLE = "This phone doesn't have Google's on-device AI (Gemini Nano). It is on recent " +
            "flagships such as the Galaxy S25 and Pixel 9 series."
    }
}
