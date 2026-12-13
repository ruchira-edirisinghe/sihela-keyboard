package lk.sihela.keyboard.ai

/**
 * Hands a writing-tools job from the keyboard to [AiRunActivity] and the answer back.
 *
 * Android's on-device AI only answers the app that is on screen. A keyboard never is (the app
 * being typed in is), so the keyboard can't ask it directly: it starts AiRunActivity, which is
 * on screen for the second or two the AI needs, then closes, and the keyboard shows the answer.
 * Everything stays in this app's process.
 */
object AiRelay {
    class Job(val task: AiTask, val text: String, val packageName: String) {
        /** The answer, once there is one. */
        @Volatile var result: Result<AiOutput>? = null
        @Volatile var cancelled = false
        /** [AiRunActivity] opened for this job (Android can refuse to open it). */
        @Volatile var started = false
        val finished: Boolean get() = result != null || cancelled
    }

    @Volatile var job: Job? = null

    /** Called on the main thread when [job] has an answer or was cancelled. */
    var onFinished: ((Job) -> Unit)? = null
}
