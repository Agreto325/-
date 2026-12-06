package com.cnw.infiniteswords

import org.json.JSONObject
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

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
        val seedValue = (safeSeed % 1_000_000L) / 1_000_000.0
        val baseTier = tier.coerceIn(1, 1000)
        val rank = masteryRank.coerceIn(0, 100)
        val stage = (baseTier + rank / 3).coerceIn(1, 1000)
        val input = floatArrayOf(
            (stage / 30.0).toFloat(), seedValue.toFloat(),
            sin(2.0 * PI * seedValue).toFloat(), cos(2.0 * PI * seedValue).toFloat()
        )
        val hidden = FloatArray(b1.size) { j ->
            kotlin.math.tanh(b1[j] + input.indices.sumOf { i -> (input[i] * w1[i][j]).toDouble() }).toFloat()
        }
        val neuralOut = FloatArray(b2.size) { j ->
            val z = b2[j] + hidden.indices.sumOf { i -> (hidden[i] * w2[i][j]).toDouble() }
            (1.0 / (1.0 + kotlin.math.exp(-z))).toFloat()
        }
        // Keep the neural network's style influence, while injecting a broad,
        // deterministic seed-driven design space so previews do not repeat.
        val variation = Random(safeSeed.toInt())
        val out = FloatArray(neuralOut.size) { i ->
            neuralOut[i] * .42f + variation.nextFloat() * .58f
        }
        val variant = (safeSeed % 12L).toInt()
        val width: Float
        val length: Float
        val curve: Float
        val guardWidth: Float
        val guardDrop: Float
        val guardStyle: Float
        val gripLength: Float
        val pommel: Float
        val gems: Int
        val runes: Int
        val ornament: Float
        when {
            stage <= 3 -> {
                width = .105f + out[0] * .035f
                length = 1.48f + out[1] * .28f
                curve = .47f + (out[3] - .5f) * .10f
                guardWidth = .28f + out[4] * .10f
                guardDrop = .015f + out[5] * .025f
                guardStyle = .45f
                gripLength = .36f + out[7] * .09f
                pommel = .075f + out[8] * .035f
                gems = 0; runes = 0; ornament = .015f + out[11] * .035f
            }
            stage <= 7 -> {
                width = .13f + out[0] * .055f
                length = 1.72f + out[1] * .48f
                curve = .46f + (out[3] - .5f) * .16f
                guardWidth = .34f + out[4] * .18f
                guardDrop = .025f + out[5] * .055f
                guardStyle = .42f + out[6] * .16f
                gripLength = .39f + out[7] * .12f
                pommel = .085f + out[8] * .045f
                gems = 0; runes = 0; ornament = .06f + out[11] * .10f
            }
            stage <= 14 -> {
                width = .16f + out[0] * .08f
                length = 2.0f + out[1] * .55f
                curve = .42f + out[3] * .18f
                guardWidth = .42f + out[4] * .24f
                guardDrop = .04f + out[5] * .10f
                guardStyle = out[6]
                gripLength = .43f + out[7] * .16f
                pommel = .10f + out[8] * .06f
                gems = if (stage >= 12) 1 + (out[9] * 2f).toInt() else 0
                runes = if (stage >= 13) 1 + (out[10] * 2f).toInt() else 0
                ornament = .18f + out[11] * .22f
            }
            stage <= 20 -> {
                width = .19f + out[0] * .11f
                length = 2.35f + out[1] * .62f
                curve = .30f + out[3] * .34f
                guardWidth = .52f + out[4] * .34f
                guardDrop = .08f + out[5] * .15f
                guardStyle = out[6]
                gripLength = .48f + out[7] * .18f
                pommel = .12f + out[8] * .08f
                gems = 2 + (out[9] * 4f).toInt()
                runes = 2 + (out[10] * 4f).toInt()
                ornament = .38f + out[11] * .30f
            }
            else -> {
                width = .22f + out[0] * .16f
                length = 2.7f + out[1] * .82f
                curve = .18f + out[3] * .58f
                guardWidth = .66f + out[4] * .52f
                guardDrop = .12f + out[5] * .22f
                guardStyle = out[6]
                gripLength = .52f + out[7] * .24f
                pommel = .15f + out[8] * .12f
                gems = 5 + (out[9] * 8f).toInt()
                runes = 5 + (out[10] * 7f).toInt()
                ornament = .68f + out[11] * .30f
            }
        }
        val widthVariation = 1f + (variant - 2) * if (stage <= 7) .018f else .045f
        return SwordDesign(
            (width * widthVariation).coerceIn(.09f, .52f),
            (length * (1f + (variant - 2) * .018f)).coerceIn(1.35f, 3.65f),
            out[2], curve.coerceIn(.05f, .95f), guardWidth, guardDrop,
            guardStyle.coerceIn(0f, 1f), gripLength, pommel,
            gems.coerceAtMost(16), runes.coerceAtMost(14), ornament.coerceIn(0f, 1f)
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