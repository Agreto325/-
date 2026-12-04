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
    fun design(tier: Int, seed: Int): SwordDesign {
        val s = (seed.toLong().and(0x7fffffffL) % 1_000_000L) / 1_000_000.0
        val t = (tier.coerceIn(1, 30) / 30.0).toFloat()
        val input = floatArrayOf(t, s.toFloat(), sin(2.0 * PI * s).toFloat(), cos(2.0 * PI * s).toFloat())
        val hidden = FloatArray(b1.size) { j ->
            kotlin.math.tanh(b1[j] + input.indices.sumOf { i -> (input[i] * w1[i][j]).toDouble() }).toFloat()
        }
        val out = FloatArray(b2.size) { j ->
            val z = b2[j] + hidden.indices.sumOf { i -> (hidden[i] * w2[i][j]).toDouble() }
            (1.0 / (1.0 + kotlin.math.exp(-z))).toFloat()
        }
        return SwordDesign(
            .16f + out[0] * .22f, 2.15f + out[1] * .72f, out[2], out[3],
            .38f + out[4] * .68f, .04f + out[5] * .34f, out[6],
            .42f + out[7] * .48f, .11f + out[8] * .20f,
            2 + (out[9] * 7f).toInt(), (out[10] * 10f).toInt(), out[11]
        )
    }

    companion object {
        fun fromJson(json: String): LocalSwordAI {
            val root = JSONObject(json)
            require(root.getInt("version") == 1)
            fun matrix(name: String): Array<FloatArray> {
                val rows = root.getJSONArray(name)
                return Array(rows.length()) { i ->
                    val row = rows.getJSONArray(i)
                    FloatArray(row.length()) { j -> row.getDouble(j).toFloat() }
                }
            }
            fun vector(name: String): FloatArray {
                val a = root.getJSONArray(name)
                return FloatArray(a.length()) { i -> a.getDouble(i).toFloat() }
            }
            return LocalSwordAI(matrix("w1"), vector("b1"), matrix("w2"), vector("b2"))
        }
    }
}