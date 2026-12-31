package com.example.core.gameapi

import com.example.core.util.PersianDigits
import kotlin.math.roundToInt

/**
 * تولیدکننده قطعی پیش‌تنظیم‌های آماده «سریع / کلاسیک / حرفه‌ای» برای تمام پلاگین‌های بازی.
 * اگر پلاگین در [GameMetadata.builtInPresets] لیست اختصاصی ارائه داده باشد همان را برمی‌گرداند؛
 * در غیر این صورت بر اساس [GameSettingSpec] و [GamePlugin.defaultConfig] سه پیش‌تنظیم متعادل
 * همراه با توضیح تک‌خطی فارسی می‌سازد.
 */
object BuiltInPresetResolver {

    fun resolveFor(plugin: GamePlugin): List<BuiltInGamePreset> {
        val explicit = plugin.metadata.builtInPresets
        if (explicit.isNotEmpty()) return explicit
        return synthesizePresets(
            defaultConfig = plugin.defaultConfig(),
            settingSpecs = plugin.metadata.settingSpecs
        )
    }

    fun synthesizePresets(
        defaultConfig: Map<String, String>,
        settingSpecs: List<GameSettingSpec>
    ): List<BuiltInGamePreset> {
        val quickOverrides = LinkedHashMap<String, String>(defaultConfig)
        val classicOverrides = LinkedHashMap<String, String>(defaultConfig)
        val proOverrides = LinkedHashMap<String, String>(defaultConfig)

        val quickNotes = mutableListOf<String>()
        val proNotes = mutableListOf<String>()

        for (spec in settingSpecs) {
            val rawDefault = defaultConfig[spec.key] ?: continue
            val keyLower = spec.key.lowercase()
            val control = spec.controlType
            if (control is SettingControlType.Stepper) {
                val baseVal = rawDefault.toIntOrNull() ?: continue
                val step = control.step.coerceAtLeast(1)
                when {
                    isTimerKey(keyLower) -> {
                        val quickTarget = snapToStep(
                            value = (baseVal * 0.72f).roundToInt(),
                            min = control.min,
                            max = control.max,
                            step = step,
                            origin = control.min
                        )
                        if (quickTarget < baseVal) {
                            quickOverrides[spec.key] = quickTarget.toString()
                            if (quickNotes.size < 2) {
                                quickNotes += "${spec.titleFa}: ${PersianDigits.format(quickTarget)}${control.unitFa?.let { " $it" }.orEmpty()}"
                            }
                        }
                        val proTarget = snapToStep(
                            value = (baseVal * 0.85f).roundToInt(),
                            min = control.min,
                            max = control.max,
                            step = step,
                            origin = control.min
                        )
                        if (proTarget < baseVal && proTarget != quickTarget) {
                            proOverrides[spec.key] = proTarget.toString()
                            if (proNotes.size < 2) {
                                proNotes += "زمان فشرده‌تر (${PersianDigits.format(proTarget)}${control.unitFa?.let { " $it" }.orEmpty()})"
                            }
                        }
                    }

                    isLengthOrTargetKey(keyLower) -> {
                        val quickTarget = snapToStep(
                            value = minOf(baseVal - step, (baseVal * 0.65f).roundToInt()),
                            min = control.min,
                            max = control.max,
                            step = step,
                            origin = control.min
                        )
                        if (quickTarget < baseVal) {
                            quickOverrides[spec.key] = quickTarget.toString()
                            if (quickNotes.size < 2) {
                                quickNotes += "${spec.titleFa}: ${PersianDigits.format(quickTarget)}"
                            }
                        }
                        val proTarget = snapToStep(
                            value = maxOf(baseVal + step, (baseVal * 1.35f).roundToInt()),
                            min = control.min,
                            max = control.max,
                            step = step,
                            origin = control.min
                        )
                        if (proTarget > baseVal) {
                            proOverrides[spec.key] = proTarget.toString()
                            if (proNotes.size < 2) {
                                proNotes += "${spec.titleFa}: ${PersianDigits.format(proTarget)}"
                            }
                        }
                    }
                }
            } else if (control is SettingControlType.Toggle) {
                val isHintOrAssist = keyLower.contains("hint") ||
                    keyLower.contains("assist") ||
                    keyLower.contains("highlight")
                if (isHintOrAssist) {
                    quickOverrides[spec.key] = "true"
                    proOverrides[spec.key] = "false"
                    if (proNotes.size < 2) {
                        proNotes += "بدون راهنمای کمکی"
                    }
                }
            }
        }

        val quickHint = if (quickNotes.isNotEmpty()) {
            "دور کوتاه‌تر و ریتم تند — ${quickNotes.joinToString(" • ")}"
        } else {
            "دور کوتاه و ریتم سریع برای شروع فوری دورهمی"
        }

        val classicHint = "تنظیمات استاندارد و متعادل پیشنهادی جمع‌بازی"

        val proHint = if (proNotes.isNotEmpty()) {
            "چالش جدی‌تر — ${proNotes.joinToString(" • ")}"
        } else {
            "قوانین رقابتی‌تر و امتیازگیری کامل برای حرفه‌ای‌ها"
        }

        return listOf(
            BuiltInGamePreset(
                tier = GamePresetTier.QUICK,
                labelFa = GamePresetTier.QUICK.labelFa,
                hintFa = quickHint,
                configOverrides = quickOverrides
            ),
            BuiltInGamePreset(
                tier = GamePresetTier.CLASSIC,
                labelFa = GamePresetTier.CLASSIC.labelFa,
                hintFa = classicHint,
                configOverrides = classicOverrides
            ),
            BuiltInGamePreset(
                tier = GamePresetTier.PRO,
                labelFa = GamePresetTier.PRO.labelFa,
                hintFa = proHint,
                configOverrides = proOverrides
            )
        )
    }

    /**
     * تشخیص می‌دهد تنظیمات فعلی با کدام یک از سه پیش‌تنظیم داخلی تطابق کامل دارد.
     */
    fun detectActiveTier(
        currentConfig: Map<String, String>,
        presets: List<BuiltInGamePreset>
    ): GamePresetTier? {
        return presets.firstOrNull { preset ->
            preset.configOverrides.all { (k, v) -> currentConfig[k] == v }
        }?.tier
    }

    private fun isTimerKey(keyLower: String): Boolean =
        keyLower.contains("time") ||
            keyLower.contains("timer") ||
            keyLower.contains("sec") ||
            keyLower.contains("duration") ||
            keyLower.contains("timeout")

    private fun isLengthOrTargetKey(keyLower: String): Boolean =
        keyLower.contains("round") ||
            keyLower.contains("target") ||
            keyLower.contains("score") ||
            keyLower.contains("point") ||
            keyLower.contains("hand") ||
            keyLower.contains("goal") ||
            keyLower.contains("win") ||
            keyLower.contains("level") ||
            keyLower.contains("question")

    private fun snapToStep(value: Int, min: Int, max: Int, step: Int, origin: Int): Int {
        val clamped = value.coerceIn(min, max)
        val steps = ((clamped - origin).toFloat() / step.toFloat()).roundToInt()
        return (origin + steps * step).coerceIn(min, max)
    }
}
