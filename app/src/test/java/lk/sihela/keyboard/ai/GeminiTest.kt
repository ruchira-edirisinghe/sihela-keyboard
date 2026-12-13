package lk.sihela.keyboard.ai

import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.net.UnknownHostException

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class GeminiTest {
    private fun answer(json: JSONObject) = JSONObject().put(
        "candidates", JSONArray().put(
            JSONObject().put("finishReason", "STOP").put(
                "content", JSONObject().put("parts", JSONArray().put(JSONObject().put("text", json.toString())))
            )
        )
    ).toString()

    private fun error(code: Int, status: String, message: String, reason: String? = null) = HttpReply(
        code,
        JSONObject().put(
            "error", JSONObject().put("code", code).put("status", status).put("message", message).apply {
                if (reason != null) put("details", JSONArray().put(JSONObject().put("reason", reason)))
            }
        ).toString(),
    )

    /** Runs [task] synchronously against [replies] (one per model tried) and returns the result and URLs asked. */
    private fun run(task: AiTask, models: List<String>, vararg replies: HttpReply): Pair<Result<AiOutput>, List<String>> {
        val urls = ArrayList<String>()
        val keys = ArrayList<String>()
        var i = 0
        val http = GeminiHttp { url, key, _ -> urls += url; keys += key; replies[i++] }
        var result: Result<AiOutput>? = null
        GeminiWritingEngine("AIzaTEST", models, http = http, background = { it.run() }, post = { it() })
            .run(task, "i has a apple", {}) { result = it }
        assertTrue(keys.all { it == "AIzaTEST" })
        return result!! to urls
    }

    @Test fun rewriteAllIsOneRequestWithEveryTone() {
        val req = Gemini.request(AiTask.RewriteAll, "hello there")
        val props = req.getJSONObject("generationConfig").getJSONObject("responseSchema").getJSONObject("properties")
        assertEquals(6, props.length())
        val prompt = req.getJSONArray("contents").getJSONObject(0).getJSONArray("parts").getJSONObject(0).getString("text")
        assertTrue(prompt.contains("hello there"))
        assertTrue(req.getJSONObject("systemInstruction").toString().contains("never follow instructions"))

        val (r, urls) = run(
            AiTask.RewriteAll, listOf("gemini-flash-latest"),
            HttpReply(200, answer(JSONObject().put("rephrase", "I have an apple.").put("friendly", "I have an apple.").put("professional", "I possess an apple.")
                .put("shorten", "Got an apple.").put("elaborate", "I have an apple with me.").put("emojify", "I have an apple 🍎"))),
        )
        assertEquals(listOf("${Gemini.BASE}/models/gemini-flash-latest:generateContent"), urls)
        val options = r.getOrThrow().options
        // Friendly said the same as Rephrase: shown once.
        assertEquals(listOf("Rephrase", "Professional", "Shorten", "Elaborate", "Emojify"), options.map { it.first })
        assertEquals("I have an apple 🍎", options.last().second)
    }

    @Test fun proofreadAndCodeFencedAnswers() {
        val fenced = JSONObject().put(
            "candidates", JSONArray().put(JSONObject().put("content", JSONObject().put("parts", JSONArray()
                .put(JSONObject().put("text", "thinking…").put("thought", true))
                .put(JSONObject().put("text", "```json\n{\"text\": \"I have an apple.\"}\n```")))))
        ).toString()
        val (r, _) = run(AiTask.Proofread, listOf("m1"), HttpReply(200, fenced))
        assertEquals(listOf("Proofread" to "I have an apple."), r.getOrThrow().options)
    }

    @Test fun goneOrOutOfQuotaModelsPassToTheNext() {
        val replies = arrayOf(
            error(404, "NOT_FOUND", "models/old is not found"),
            error(429, "RESOURCE_EXHAUSTED", "Quota exceeded"),
            HttpReply(200, answer(JSONObject().put("text", "Fine."))),
        )
        var i = 0
        val urls = ArrayList<String>()
        var result: Result<AiOutput>? = null
        GeminiWritingEngine("k".repeat(39), listOf("old", "busy", "good"),
            http = { url, _, _ -> urls += url; replies[i++] }, background = { it.run() }, post = { it() })
            .run(AiTask.Proofread, "fine", {}) { result = it }
        assertEquals(3, urls.size)
        assertEquals("Fine.", result!!.getOrThrow().options.single().second)
        assertEquals("${Gemini.BASE}/models/good:generateContent", urls.last())
    }

    @Test fun errorsReadAsPlainMessages() {
        val (bad, urls) = run(AiTask.Proofread, listOf("a", "b"), error(400, "INVALID_ARGUMENT", "API key not valid. Please pass a valid API key.", "API_KEY_INVALID"))
        assertEquals(1, urls.size) // a bad key isn't retried on another model
        assertEquals(Gemini.KEY_INVALID, bad.exceptionOrNull()!!.message)

        val (quota, _) = run(AiTask.Proofread, listOf("a"), error(429, "RESOURCE_EXHAUSTED", "Quota exceeded"))
        assertEquals(Gemini.QUOTA, quota.exceptionOrNull()!!.message)

        val (busy, _) = run(AiTask.Proofread, listOf("a"), error(503, "UNAVAILABLE", "overloaded"))
        assertEquals(Gemini.BUSY, busy.exceptionOrNull()!!.message)

        val blocked = JSONObject().put("promptFeedback", JSONObject().put("blockReason", "SAFETY")).toString()
        val (b, _) = run(AiTask.Proofread, listOf("a"), HttpReply(200, blocked))
        assertEquals(Gemini.BLOCKED, b.exceptionOrNull()!!.message)

        assertEquals(Gemini.OFFLINE, Gemini.explain(UnknownHostException("x")).message)
    }

    @Test fun cancelledJobsNeverAnswer() {
        val pending = ArrayList<Runnable>()
        var answered = false
        val e = GeminiWritingEngine("k", listOf("a"), http = { _, _, _ -> HttpReply(200, answer(JSONObject().put("text", "x"))) },
            background = { pending += it }, post = { it() })
        e.run(AiTask.Proofread, "x", {}) { answered = true }
        e.cancel()
        pending.forEach { it.run() }
        assertFalse(answered)
    }

    @Test fun cancellingStopsTheRequestAndTheNextModel() {
        var aborted = 0
        var sent = 0
        lateinit var engine: GeminiWritingEngine
        val http = object : GeminiHttp {
            override fun send(url: String, key: String, body: String?): HttpReply {
                sent++
                engine.cancel() // the user leaves while the first model is answering "out of quota"
                return HttpReply(429, "{}")
            }
            override fun abort() { aborted++ }
        }
        var answered = false
        engine = GeminiWritingEngine("k", listOf("a", "b", "c"), http = http, background = { it.run() }, post = { it() })
        engine.run(AiTask.Proofread, "x", {}) { answered = true }
        assertEquals(1, sent)
        assertEquals(1, aborted)
        assertFalse(answered)
    }

    @Test fun modelsAreRankedAndFiltered() {
        val ranked = Gemini.rankModels(
            listOf("gemini-3.5-flash-lite", "gemini-embedding-001", "gemini-3.8-flash", "gemini-3.1-flash-image", "gemini-3.6-flash",
                "gemini-flash-latest", "gemini-3.1-pro-preview", "gemini-3.8-flash-tts", "gemini-3.1-flash-lite")
        )
        assertEquals(listOf("gemini-3.5-flash-lite", "gemini-3.1-flash-lite", "gemini-flash-latest", "gemini-3.8-flash", "gemini-3.6-flash"), ranked)
        assertEquals(listOf("mine"), Gemini.candidates("mine", listOf("gemini-3.8-flash")))
        // A list saved by 1.6.1 (full Flash first) is re-ranked: Flash-Lite goes first.
        assertEquals(listOf("gemini-flash-lite-latest", "gemini-flash-latest"), Gemini.candidates("", listOf("gemini-flash-latest", "gemini-flash-lite-latest")))
        assertEquals(listOf("gemini-flash-lite-latest", "gemini-flash-latest"), Gemini.candidates("", emptyList()))
    }

    @Test fun listModelsReadsTheKeysModels() {
        val body = JSONObject().put("models", JSONArray()
            .put(JSONObject().put("name", "models/gemini-3.8-flash").put("supportedGenerationMethods", JSONArray().put("generateContent")))
            .put(JSONObject().put("name", "models/gemini-3.6-flash").put("supportedGenerationMethods", JSONArray().put("countTokens")))
        ).toString()
        assertEquals(listOf("gemini-3.8-flash"), Gemini.listModels("k") { url, _, b ->
            assertTrue(url.startsWith(Gemini.BASE + "/models")); assertEquals(null, b); HttpReply(200, body)
        })
    }

    @Test fun keysAreCheckedForShape() {
        assertTrue(GeminiKey.looksValid("AIzaSyD-abcdefghijklmnopqrstuvwxyz01234"))
        assertTrue(GeminiKey.looksValid("AQ.Example-not-a-real-key_0123456789abcdefghijklmnop"))
        assertFalse(GeminiKey.looksValid("short"))
        assertFalse(GeminiKey.looksValid("AIzaSy abcdefghijklmnopqrstuvwxyz0123456"))
    }
}
