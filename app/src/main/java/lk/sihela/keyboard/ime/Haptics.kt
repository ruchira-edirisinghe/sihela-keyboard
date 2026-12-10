package lk.sihela.keyboard.ime

import android.content.Context
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager

/**
 * Key-press vibration. A short, crisp click (the phone's own click primitive where it has one)
 * feels like a key giving way under the finger; a long buzz feels like an error.
 *
 * Effects are built once per strength and reused, so a press costs one vibrator call.
 */
class Haptics(context: Context) {

    private val vibrator: Vibrator? = run {
        val v = if (Build.VERSION.SDK_INT >= 31) {
            (context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager)?.defaultVibrator
        } else {
            @Suppress("DEPRECATION") context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
        }
        v?.takeIf { it.hasVibrator() }
    }

    private var builtFor = -1
    private var press: VibrationEffect? = null
    private var light: VibrationEffect? = null

    /** A key went down. [strength] is 0 light, 1 medium, 2 strong. */
    fun key(strength: Int) = play(strength, strong = true)

    /** A smaller tick, for sliding across long-press options and the space-bar cursor. */
    fun tick(strength: Int) = play(strength, strong = false)

    private fun play(strength: Int, strong: Boolean) {
        val v = vibrator ?: return
        if (builtFor != strength) build(v, strength)
        val effect = (if (strong) press else light) ?: return
        try { v.vibrate(effect) } catch (_: RuntimeException) { }
    }

    private fun build(v: Vibrator, strength: Int) {
        builtFor = strength
        val level = strength.coerceIn(0, 2)
        val scale = floatArrayOf(0.5f, 0.8f, 1f)[level]
        if (Build.VERSION.SDK_INT >= 30 && v.areAllPrimitivesSupported(
                VibrationEffect.Composition.PRIMITIVE_CLICK, VibrationEffect.Composition.PRIMITIVE_TICK,
            )
        ) {
            press = VibrationEffect.startComposition()
                .addPrimitive(VibrationEffect.Composition.PRIMITIVE_CLICK, scale).compose()
            light = VibrationEffect.startComposition()
                .addPrimitive(VibrationEffect.Composition.PRIMITIVE_TICK, scale).compose()
            return
        }
        if (Build.VERSION.SDK_INT >= 29 && level > 0) {
            press = VibrationEffect.createPredefined(
                if (level == 2) VibrationEffect.EFFECT_HEAVY_CLICK else VibrationEffect.EFFECT_CLICK,
            )
            light = VibrationEffect.createPredefined(VibrationEffect.EFFECT_TICK)
            return
        }
        // Older phones: a very short pulse, stronger where the motor can vary its strength.
        val amp = v.hasAmplitudeControl()
        press = VibrationEffect.createOneShot(
            longArrayOf(10, 16, 22)[level],
            if (amp) intArrayOf(90, 160, 255)[level] else VibrationEffect.DEFAULT_AMPLITUDE,
        )
        light = VibrationEffect.createOneShot(
            longArrayOf(6, 8, 12)[level],
            if (amp) intArrayOf(60, 100, 160)[level] else VibrationEffect.DEFAULT_AMPLITUDE,
        )
    }

    companion object {
        val STRENGTHS = listOf(0 to "Light", 1 to "Medium", 2 to "Strong")
    }
}
