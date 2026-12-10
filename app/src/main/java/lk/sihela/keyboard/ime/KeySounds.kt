package lk.sihela.keyboard.ime

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioManager
import android.media.SoundPool
import java.io.File
import java.io.FileOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin
import kotlin.random.Random

/**
 * Key press sounds. "system" is Android's own click; the other packs are made here as short WAV
 * files (no recordings bundled) and played through a SoundPool. Space, enter and delete get a
 * deeper version of the pack's sound.
 */
class KeySounds(context: Context, val pack: String) {
    enum class Kind { KEY, BIG }

    private val app = context.applicationContext
    private val audio = app.getSystemService(Context.AUDIO_SERVICE) as AudioManager
    private var pool: SoundPool? = null
    private val ids = IntArray(2)
    private var loaded = 0
    private val rnd = Random(7)

    init {
        if (pack != SYSTEM) {
            val p = SoundPool.Builder()
                .setMaxStreams(4)
                .setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_ASSISTANCE_SONIFICATION)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                        .build()
                )
                .build()
            p.setOnLoadCompleteListener { _, _, status -> if (status == 0) loaded++ }
            pool = p
            runCatching {
                for (kind in Kind.values()) ids[kind.ordinal] = p.load(file(kind).absolutePath, 1)
            }
        }
    }

    /** [volume] 0..1. */
    fun play(kind: Kind, code: Int, volume: Float) {
        val p = pool
        if (p == null) {
            audio.playSoundEffect(
                when (code) {
                    Code.DELETE -> AudioManager.FX_KEYPRESS_DELETE
                    Code.ENTER -> AudioManager.FX_KEYPRESS_RETURN
                    Code.SPACE -> AudioManager.FX_KEYPRESS_SPACEBAR
                    else -> AudioManager.FX_KEYPRESS_STANDARD
                },
                if (volume >= 0.99f) -1f else volume,
            )
            return
        }
        if (loaded < Kind.values().size) return
        // A touch of variety so fast typing doesn't sound like a machine gun.
        val rate = 0.96f + rnd.nextFloat() * 0.08f
        p.play(ids[kind.ordinal], volume, volume, 1, 0, rate)
    }

    fun release() {
        runCatching { pool?.release() }
        pool = null
    }

    private fun file(kind: Kind): File {
        val dir = File(app.cacheDir, "key-sounds").apply { mkdirs() }
        val f = File(dir, "$pack-${kind.name.lowercase()}-v1.wav")
        if (!f.exists() || f.length() < 100) writeWav(f, synth(pack, kind == Kind.BIG))
        return f
    }

    companion object {
        const val SYSTEM = "system"
        val PACKS = listOf(
            SYSTEM to "Phone's own",
            "click" to "Click",
            "soft" to "Soft",
            "typewriter" to "Typewriter",
            "mechanical" to "Mechanical",
            "bubble" to "Bubble",
        )
        private const val RATE = 22050

        /** The samples (-1..1) for one press in [pack]; [big] for space, enter and delete. */
        internal fun synth(pack: String, big: Boolean): FloatArray {
            val rnd = Random(if (big) 2 else 1)
            fun buffer(ms: Int) = FloatArray(RATE * ms / 1000)
            fun tone(out: FloatArray, start: Int, hz: Double, amp: Float, decayMs: Double, sweepTo: Double = hz) {
                var phase = 0.0
                for (i in start until out.size) {
                    val t = (i - start).toDouble() / RATE
                    val f = hz + (sweepTo - hz) * minOf(1.0, t * 1000 / (decayMs * 2))
                    phase += 2 * PI * f / RATE
                    out[i] += (amp * sin(phase) * exp(-t * 1000 / decayMs)).toFloat()
                }
            }
            fun noise(out: FloatArray, start: Int, amp: Float, decayMs: Double, smooth: Float) {
                var last = 0f
                for (i in start until out.size) {
                    val t = (i - start).toDouble() / RATE
                    // A one-pole low-pass: [smooth] near 1 is duller.
                    last = last * smooth + (rnd.nextFloat() * 2f - 1f) * (1f - smooth)
                    out[i] += (amp * last * exp(-t * 1000 / decayMs)).toFloat()
                }
            }
            val low = if (big) 0.7 else 1.0
            return when (pack) {
                "soft" -> buffer(60).also { tone(it, 0, 520.0 * low, 0.5f, 9.0); noise(it, 0, 0.35f, 4.0, 0.7f) }
                "typewriter" -> buffer(90).also {
                    noise(it, 0, 1.0f, 6.0, 0.15f)
                    tone(it, 0, 1800.0 * low, 0.25f, 5.0)
                    tone(it, 0, 140.0 * low, 0.45f, 18.0)
                    if (big) noise(it, RATE * 35 / 1000, 0.5f, 8.0, 0.3f)
                }
                "mechanical" -> buffer(80).also {
                    noise(it, 0, 0.8f, 3.5, 0.35f)
                    tone(it, 0, 2600.0 * low, 0.3f, 6.0)
                    // The key coming back up.
                    noise(it, RATE * 32 / 1000, 0.45f, 3.0, 0.45f)
                    tone(it, RATE * 32 / 1000, 1900.0 * low, 0.15f, 5.0)
                }
                "bubble" -> buffer(90).also { tone(it, 0, 380.0 * low, 0.6f, 22.0, sweepTo = 1100.0 * low) }
                else -> buffer(40).also { noise(it, 0, 0.7f, 2.5, 0.1f); tone(it, 0, 3200.0 * low, 0.35f, 4.0) }
            }
        }

        private fun writeWav(f: File, samples: FloatArray) {
            val peak = samples.maxOf { kotlin.math.abs(it) }.coerceAtLeast(1e-3f)
            val gain = 0.9f / peak
            val data = ByteBuffer.allocate(samples.size * 2).order(ByteOrder.LITTLE_ENDIAN)
            for (s in samples) data.putShort((s * gain * 32767f).toInt().coerceIn(-32768, 32767).toShort())
            val header = ByteBuffer.allocate(44).order(ByteOrder.LITTLE_ENDIAN).apply {
                put("RIFF".toByteArray()); putInt(36 + data.capacity()); put("WAVE".toByteArray())
                put("fmt ".toByteArray()); putInt(16); putShort(1); putShort(1); putInt(RATE); putInt(RATE * 2)
                putShort(2); putShort(16)
                put("data".toByteArray()); putInt(data.capacity())
            }
            val tmp = File(f.parentFile, f.name + ".tmp")
            FileOutputStream(tmp).use { it.write(header.array()); it.write(data.array()) }
            tmp.renameTo(f)
        }
    }
}
