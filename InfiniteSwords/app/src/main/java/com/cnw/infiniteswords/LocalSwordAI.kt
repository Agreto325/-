package com.cnw.infiniteswords

import org.json.JSONObject
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

data class SwordDesign(
    val bladeWidth: Float, val bladeLength: Float, val tipShape: Float,
    val curve: Float, val guardWidth: Float, val guardDrop: Float,
    val guardStyle: Float, val gripLength: Float, val pommelSize: Float,
    val gemCount: Int, val runeCount: Int, val ornament: Float
)

/** Small on-device neural network. The downloaded weights are cached and inference is fully offline. */
class LocalSwordAI private constructor(
    private val w1: Array<FloatArray>, private val b1: FloatArray,
    private val w2: Array<FloatArray>, private val b2: FloatArray
) {
    fun design(tier: Int, seed: Int, masteryRank: Int = 0): SwordDesign {
        val safeSeed = seed.toLong().and(0x7fffffffL)
        val s = (safeSeed % 1_000_000L) / 1_000_000.0
        val t = (tier.coerceIn(1, 30) / 30.0).toFloat()
        val input = floatArrayOf(t, s.toFloat(), sin(2.0 * PI * s).toFloat(), cos(2.0 * PI * s).toFloat())
        val hidden = FloatArray(b1.size) { j ->
            kotlin.math.tanh(b1[j] + input.indices.sumOf { i -> (input[i] * w1[i][j]).toDouble() }).toFloat()
        }
        val out = FloatArray(b2.size) { j ->
            val z = b2[j] + hidden.indices.sumOf { i -> (hidden[i] * w2[i][j]).toDouble() }
            (1.0 / (1.0 + kotlin.math.exp(-z))).toFloat()
        }
        // The neural network proposes the base proportions. A deterministic genetic-style
        // variation pass prevents near-identical outputs when different seeds are requested.
        val variant = (safeSeed % 7L).toInt()
        val rank = masteryRank.coerceAtLeast(0)
        val bladeWidth = (.16f + out[0] * .22f) * (1f + (variant % 3) * .10f + rank * .018f)
        val bladeLength = (2.15f + out[1] * .72f) * (1f + ((variant + 1) % 4) * .035f + rank * .012f)
        val curve = (out[3] + (variant - 3) * .075f).coerceIn(0f, 1f)
        val guardStyle = (out[6] + (variant % 3 - 1) * .18f).coerceIn(0f, 1f)
        val ornament = (out[11] + rank * .055f + (variant % 2) * .08f).coerceIn(0f, 1f)
        return SwordDesign(
            bladeWidth.coerceAtMost(.62f), bladeLength.coerceAtMost(3.65f), out[2], curve,
            .38f + out[4] * .68f + rank * .012f, .04f + out[5] * .34f, guardStyle,
            .42f + out[7] * .48f, .11f + out[8] * .20f,
            (2 + (out[9] * 7f).toInt() + variant % 3 + rank / 2).coerceAtMost(16),
            (out[10] * 10f).toInt() + variant % 4 + rank.coerceAtMost(8),
            ornament
        )
    }

    companion object {
        fun fromJson(json: String): LocalSwordAI {
            val root = JSONObject(json)
            require(root.getInt("version") == 1)
            fun matrix(name: String, expectedRows: Int, expectedColumns: Int): Array<FloatArray> {
                val rows = root.getJSONArray(name)
                require(rows.length() == expectedRows) { "Invalid $name row count" }
                return Array(rows.length()) { i ->
                    val row = rows.getJSONArray(i)
                    require(row.length() == expectedColumns) { "Invalid $name column count" }
                    FloatArray(row.length()) { j -> row.getDouble(j).toFloat().also { value ->
                        require(value.isFinite()) { "Non-finite value in $name" }
                    } }
                }
            }
            fun vector(name: String, expectedSize: Int): FloatArray {
                val values = root.getJSONArray(name)
                require(values.length() == expectedSize) { "Invalid $name size" }
                return FloatArray(values.length()) { i -> values.getDouble(i).toFloat().also { value ->
                    require(value.isFinite()) { "Non-finite value in $name" }
                } }
            }
            return LocalSwordAI(
                matrix("w1", 4, 10), vector("b1", 10),
                matrix("w2", 10, 12), vector("b2", 12)
            )
        }
    }
}