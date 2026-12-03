package com.forgis.ironhabits.ui.haptics

import android.annotation.SuppressLint
import android.content.Context
import android.os.VibrationAttributes
import android.os.VibrationEffect
import android.os.VibrationEffect.Composition
import android.os.Vibrator
import android.os.VibratorManager
import com.forgis.ironhabits.data.preferences.UserPreferencesRepository
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

/**
 * [Haptics] backed by [Vibrator].
 *
 * Prefers rich composition primitives (precise, short, distinguishable). When the motor does not
 * support them, falls back to predefined effects, and finally to amplitude waveforms. Vibrations
 * use the TOUCH usage, so the system "touch feedback" switch is respected as well as the in-app
 * toggle.
 */
@Singleton
class VibratorHaptics @Inject constructor(
    @ApplicationContext context: Context,
    private val preferences: UserPreferencesRepository,
) : Haptics {

    private val vibrator: Vibrator =
        context.getSystemService(VibratorManager::class.java).defaultVibrator

    private val attributes = VibrationAttributes.createForUsage(VibrationAttributes.USAGE_TOUCH)

    /** Effects are resolved once: support for primitives never changes at runtime. */
    private val effects: Map<HapticEvent, VibrationEffect> =
        HapticEvent.entries.associateWith(::buildEffect)

    override fun perform(event: HapticEvent) {
        if (!preferences.preferences.value.hapticsEnabled || !vibrator.hasVibrator()) return
        vibrator.vibrate(effects.getValue(event), attributes)
    }

    // Primitive ids only ever come from the Composition.PRIMITIVE_* constants in specFor().
    @SuppressLint("WrongConstant")
    private fun buildEffect(event: HapticEvent): VibrationEffect {
        val spec = specFor(event)
        val primitiveIds = spec.primitives.map { it.id }.toIntArray()
        return when {
            vibrator.areAllPrimitivesSupported(*primitiveIds) -> {
                val composition = VibrationEffect.startComposition()
                spec.primitives.forEach { composition.addPrimitive(it.id, it.scale, it.delayMs) }
                composition.compose()
            }
            vibrator.areAllEffectsSupported(spec.predefined) == Vibrator.VIBRATION_EFFECT_SUPPORT_YES ->
                VibrationEffect.createPredefined(spec.predefined)
            else -> VibrationEffect.createWaveform(spec.timings, spec.amplitudes, -1)
        }
    }

    private data class Primitive(val id: Int, val scale: Float, val delayMs: Int = 0)

    private class Spec(
        val primitives: List<Primitive>,
        val predefined: Int,
        val timings: LongArray,
        val amplitudes: IntArray,
    )

    private fun specFor(event: HapticEvent): Spec = when (event) {
        HapticEvent.POSITIVE -> Spec(
            primitives = listOf(Primitive(Composition.PRIMITIVE_CLICK, 0.8f)),
            predefined = VibrationEffect.EFFECT_CLICK,
            timings = longArrayOf(0, 18),
            amplitudes = intArrayOf(0, 200),
        )
        HapticEvent.NEGATIVE -> Spec(
            primitives = listOf(
                Primitive(Composition.PRIMITIVE_THUD, 0.7f),
                Primitive(Composition.PRIMITIVE_LOW_TICK, 0.9f, delayMs = 70),
            ),
            predefined = VibrationEffect.EFFECT_DOUBLE_CLICK,
            timings = longArrayOf(0, 30, 70, 30),
            amplitudes = intArrayOf(0, 255, 0, 160),
        )
        HapticEvent.PARTIAL_PROGRESS -> Spec(
            primitives = listOf(Primitive(Composition.PRIMITIVE_TICK, 0.6f)),
            predefined = VibrationEffect.EFFECT_TICK,
            timings = longArrayOf(0, 10),
            amplitudes = intArrayOf(0, 110),
        )
        HapticEvent.DAY_COMPLETED -> Spec(
            primitives = listOf(
                Primitive(Composition.PRIMITIVE_QUICK_RISE, 0.6f),
                Primitive(Composition.PRIMITIVE_CLICK, 1.0f, delayMs = 40),
                Primitive(Composition.PRIMITIVE_TICK, 0.5f, delayMs = 60),
            ),
            predefined = VibrationEffect.EFFECT_HEAVY_CLICK,
            timings = longArrayOf(0, 20, 50, 20, 60, 12),
            amplitudes = intArrayOf(0, 140, 0, 255, 0, 120),
        )
        HapticEvent.SELECTION -> Spec(
            primitives = listOf(Primitive(Composition.PRIMITIVE_TICK, 0.35f)),
            predefined = VibrationEffect.EFFECT_TICK,
            timings = longArrayOf(0, 8),
            amplitudes = intArrayOf(0, 80),
        )
    }
}
