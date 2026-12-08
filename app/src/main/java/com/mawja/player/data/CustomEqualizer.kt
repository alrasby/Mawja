package com.mawja.player.data

internal data class CustomEqualizer(val bands: List<Int> = List(5) { 0 }, val loudness: Int = 0) {
    fun encode(): String = PREFIX + (bands + loudness).joinToString(",")

    fun gainFor(hz: Int): Int = bands[when {
        hz < 110 -> 0
        hz < 440 -> 1
        hz < 2_200 -> 2
        hz < 7_000 -> 3
        else -> 4
    }]

    companion object {
        private const val PREFIX = "custom:"
        val bandLabels = listOf("60 Hz", "230 Hz", "910 Hz", "3.6 kHz", "14 kHz")

        fun parse(preset: String): CustomEqualizer? {
            if (!preset.startsWith(PREFIX)) return null
            val values = preset.removePrefix(PREFIX).split(',').mapNotNull(String::toIntOrNull)
            if (values.size != 6 || values.take(5).any { it !in -6..6 } || values.last() !in 0..6) return null
            return CustomEqualizer(values.take(5), values.last())
        }
    }
}
