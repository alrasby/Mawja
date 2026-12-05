package com.mawja.player.data.radio

import java.io.DataInputStream
import java.io.InputStream
import java.util.zip.GZIPInputStream

/** Generalized Natural Earth admin-0 map units for offline country lookup. */
internal class RadioCountryBoundaries(input: InputStream) {
    private class Ring(private val xs: IntArray, private val ys: IntArray) {
        private val left = xs.min()
        private val right = xs.max()
        private val bottom = ys.min()
        private val top = ys.max()

        fun contains(x: Double, y: Double): Boolean {
            if (x < left || x > right || y < bottom || y > top) return false
            var inside = false
            var previous = xs.lastIndex
            for (i in xs.indices) {
                val yi = ys[i]
                val yj = ys[previous]
                if ((yi > y) != (yj > y) &&
                    x < xs[i] + (xs[previous] - xs[i]) * (y - yi) / (yj - yi)
                ) inside = !inside
                previous = i
            }
            return inside
        }
    }

    private val countries = DataInputStream(GZIPInputStream(input).buffered()).use { data ->
        check(data.readInt() == 0x4d524231)
        List(data.readUnsignedShort()) {
            val code = String(ByteArray(2).also(data::readFully), Charsets.US_ASCII)
            val polygons = List(data.readUnsignedShort()) {
                List(data.readUnsignedShort()) {
                    val points = data.readUnsignedShort()
                    val xs = IntArray(points)
                    val ys = IntArray(points)
                    for (i in 0 until points) {
                        xs[i] = data.readInt()
                        ys[i] = data.readInt()
                    }
                    Ring(xs, ys)
                }
            }
            code to polygons
        }
    }

    fun countryAt(latitude: Double, longitude: Double): String? {
        if (latitude !in -90.0..90.0 || longitude !in -180.0..180.0) return null
        val x = longitude * 10_000
        val y = latitude * 10_000
        return countries.singleOrNull { (_, polygons) ->
            polygons.any { rings ->
                rings.first().contains(x, y) && rings.drop(1).none { it.contains(x, y) }
            }
        }?.first
    }
}
