package com.cnw.infiniteswords

import android.app.Activity
import android.os.Bundle
import android.graphics.*
import android.graphics.drawable.GradientDrawable
import android.view.Gravity
import android.view.View
import android.widget.*
import kotlin.math.*
import kotlin.random.Random

class MainActivity : Activity() {
    private val inventory = sortedMapOf<Int, Int>()
    private var coins = 40
    private var shards = 0
    private lateinit var scene: SwordScene
    private lateinit var stats: TextView
    private lateinit var inventoryLabel: TextView
    private lateinit var mergeButton: Button
    private lateinit var summonButton: Button

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        loadGame()
        window.statusBarColor = Color.rgb(9, 12, 29)
        window.navigationBarColor = Color.rgb(9, 12, 29)
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(20, 12, 20, 12)
            setBackgroundColor(Color.rgb(9, 12, 29))
        }
        root.addView(TextView(this).apply {
            text = "INFINITE SWORDS ³ᴰ"; textSize = 23f; setTextColor(Color.WHITE)
            gravity = Gravity.CENTER; typeface = Typeface.create("sans-serif-black", Typeface.BOLD)
            letterSpacing = .12f
        }, LinearLayout.LayoutParams(-1, 48))
        stats = TextView(this).apply {
            textSize = 14f; setTextColor(Color.rgb(184, 199, 235)); gravity = Gravity.CENTER
            setPadding(0, 3, 0, 8)
        }
        root.addView(stats)
        scene = SwordScene(this) { highestLevel() }
        root.addView(scene, LinearLayout.LayoutParams(-1, 0, 1f))
        inventoryLabel = TextView(this).apply {
            textSize = 13f; setTextColor(Color.rgb(192, 205, 239)); gravity = Gravity.CENTER
            setPadding(4, 8, 4, 10); setBackgroundColor(Color.rgb(17, 24, 49))
        }
        root.addView(inventoryLabel, LinearLayout.LayoutParams(-1, 58))
        mergeButton = makeButton("⚔  MERGE TWO IDENTICAL SWORDS", true)
        mergeButton.setOnClickListener { mergePair() }
        root.addView(mergeButton, LinearLayout.LayoutParams(-1, 58).apply { topMargin = 10 })
        summonButton = makeButton("＋  SUMMON A LEVEL 1 SWORD · 20 COINS", false)
        summonButton.setOnClickListener { summonSword() }
        root.addView(summonButton, LinearLayout.LayoutParams(-1, 50).apply { topMargin = 7 })
        val earn = makeButton("✦  CLAIM FORGE COINS", false)
        earn.setOnClickListener {
            coins += 5 + highestLevel() * 2
            refreshUi(); saveGame()
        }
        root.addView(earn, LinearLayout.LayoutParams(-1, 46).apply { topMargin = 7 })
        setContentView(root)
        refreshUi()
    }

    private fun makeButton(label: String, primary: Boolean): Button = Button(this).apply {
        text = label; textSize = if (primary) 15f else 12f; isAllCaps = false
        setTextColor(Color.WHITE)
        background = GradientDrawable(
            if (primary) GradientDrawable.Orientation.LEFT_RIGHT else GradientDrawable.Orientation.TOP_BOTTOM,
            if (primary) intArrayOf(Color.rgb(89, 66, 225), Color.rgb(23, 147, 220))
            else intArrayOf(Color.rgb(31, 43, 79), Color.rgb(20, 29, 57))
        ).apply {
            cornerRadius = 22f
            if (!primary) setStroke(1, Color.rgb(70, 91, 150))
        }
    }

    private fun highestLevel(): Int = inventory.filterValues { it > 0 }.keys.maxOrNull() ?: 1

    private fun mergePair() {
        val pairLevel = inventory.entries.firstOrNull { it.value >= 2 }?.key
        if (pairLevel == null) {
            Toast.makeText(this, "Need two identical swords. Summon another one!", Toast.LENGTH_SHORT).show()
            return
        }
        inventory[pairLevel] = inventory.getValue(pairLevel) - 2
        inventory[pairLevel + 1] = (inventory[pairLevel + 1] ?: 0) + 1
        coins += 3 * (pairLevel + 1)
        if ((pairLevel + 1) % 5 == 0) shards++
        refreshUi(); scene.playMergeEffect(); saveGame()
        Toast.makeText(this, "SWORD EVOLVED · TIER " + (pairLevel + 1), Toast.LENGTH_SHORT).show()
    }

    private fun summonSword() {
        if (coins < 20) {
            Toast.makeText(this, "Not enough coins. Claim forge coins first.", Toast.LENGTH_SHORT).show()
            return
        }
        coins -= 20
        inventory[1] = (inventory[1] ?: 0) + 1
        refreshUi(); saveGame()
    }

    private fun refreshUi() {
        val total = inventory.values.sum()
        stats.text = "◆  $coins COINS       ✧  $shards SHARDS       ⚔  $total SWORDS"
        val rows = inventory.filterValues { it > 0 }.entries
        inventoryLabel.text = if (rows.isEmpty()) "YOUR FORGE IS EMPTY" else
            rows.takeLast(3).joinToString("     ") { "T\${it.key}  ×\${it.value}" }
        val hasPair = inventory.values.any { it >= 2 }
        mergeButton.isEnabled = hasPair
        mergeButton.alpha = if (hasPair) 1f else .58f
        summonButton.isEnabled = coins >= 20
        summonButton.alpha = if (coins >= 20) 1f else .58f
        scene.invalidate()
    }

    private fun saveGame() {
        val encoded = inventory.entries.joinToString(",") { it.key.toString() + ":" + it.value }
        getSharedPreferences("save", MODE_PRIVATE).edit()
            .putString("inventory", encoded).putInt("coins", coins).putInt("shards", shards).apply()
    }

    private fun loadGame() {
        val prefs = getSharedPreferences("save", MODE_PRIVATE)
        coins = prefs.getInt("coins", 40); shards = prefs.getInt("shards", 0)
        val encoded = prefs.getString("inventory", null)
        if (encoded == null) inventory[1] = 2
        else encoded.split(",").forEach { token ->
            val parts = token.split(":")
            if (parts.size == 2) {
                val tier = parts[0].toIntOrNull(); val count = parts[1].toIntOrNull()
                if (tier != null && count != null && tier > 0 && count >= 0) inventory[tier] = count
            }
        }
    }

    override fun onPause() { saveGame(); super.onPause() }

    inner class SwordScene(context: android.content.Context, private val currentLevel: () -> Int) : View(context) {
        private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        private val path = Path()
        private var angle = 0f
        private var effect = 0f
        private val stars = List(100) {
            Triple(Random.nextFloat(), Random.nextFloat(), Random.nextFloat() * 2f + .5f)
        }
        private val tick = object : Runnable {
            override fun run() {
                angle += .012f
                if (effect > 0f) effect = max(0f, effect - .035f)
                invalidate(); postDelayed(this, 32)
            }
        }
        init { setLayerType(View.LAYER_TYPE_SOFTWARE, null); post(tick) }
        fun playMergeEffect() { effect = 1f; invalidate() }
        override fun onDetachedFromWindow() { removeCallbacks(tick); super.onDetachedFromWindow() }

        override fun onDraw(canvas: Canvas) {
            super.onDraw(canvas)
            val w = width.toFloat(); val h = height.toFloat()
            val bg = Paint().apply {
                shader = LinearGradient(0f, 0f, w, h,
                    intArrayOf(Color.rgb(11, 18, 48), Color.rgb(28, 17, 62), Color.rgb(7, 27, 46)),
                    null, Shader.TileMode.CLAMP)
            }
            canvas.drawRect(0f, 0f, w, h, bg)
            stars.forEachIndexed { i, star ->
                paint.color = Color.argb((90 + 145 * abs(sin(angle * 2 + i))).toInt(), 174, 207, 255)
                canvas.drawCircle(star.first * w, star.second * h, star.third, paint)
            }
            val tier = currentLevel()
            val cx = w / 2f; val cy = h * .49f; val scale = min(w, h) * .00305f
            val hue = (tier * 31f) % 360f
            val glow = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.HSVToColor(floatArrayOf(hue, .8f, 1f))
                alpha = (38 + effect * 115).toInt()
                maskFilter = BlurMaskFilter(44f + effect * 32f, BlurMaskFilter.Blur.NORMAL)
            }
            canvas.drawCircle(cx, cy, (88f + effect * 38f) * scale, glow)
            canvas.save(); canvas.translate(cx, cy); canvas.rotate(sin(angle) * 4f)
            canvas.scale(scale, scale); drawSword(canvas, tier); canvas.restore()
            paint.shader = null; paint.style = Paint.Style.STROKE; paint.strokeWidth = 1.4f
            paint.color = Color.argb(95, 110, 155, 255)
            canvas.drawCircle(cx, cy, min(w, h) * (.32f + effect * .025f), paint)
            canvas.drawCircle(cx, cy, min(w, h) * .38f, paint)
            paint.style = Paint.Style.FILL; paint.color = Color.WHITE
            paint.textAlign = Paint.Align.CENTER; paint.textSize = 13f
            canvas.drawText("ANCIENT FORGE  ·  TIER $tier", cx, h - 20f, paint)
        }

        private fun drawSword(c: Canvas, tier: Int) {
            val hue = (tier * 31f) % 360f
            val blade = Color.HSVToColor(floatArrayOf(hue, .38f, 1f))
            val dark = Color.HSVToColor(floatArrayOf(hue, .85f, .42f))
            val metal = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = LinearGradient(-22f, -250f, 25f, 30f,
                    intArrayOf(Color.WHITE, blade, dark), floatArrayOf(0f, .45f, 1f), Shader.TileMode.CLAMP)
            }
            path.reset()
            path.moveTo(0f, -300f); path.lineTo(31f, -235f); path.lineTo(21f, -30f)
            path.lineTo(0f, 0f); path.lineTo(-21f, -30f); path.lineTo(-31f, -235f); path.close()
            c.drawPath(path, metal)
            paint.shader = null; paint.color = Color.argb(190, 255, 255, 255)
            paint.strokeWidth = 2.5f; c.drawLine(-2f, -275f, -2f, -45f, paint)
            paint.color = dark
            path.reset(); path.moveTo(-78f, -24f); path.quadTo(-45f, -8f, -23f, -20f)
            path.lineTo(0f, -8f); path.lineTo(23f, -20f); path.quadTo(45f, -8f, 78f, -24f)
            path.lineTo(66f, 5f); path.lineTo(0f, 18f); path.lineTo(-66f, 5f); path.close()
            c.drawPath(path, paint)
            paint.color = blade; c.drawCircle(0f, 4f, 12f, paint)
            paint.color = Color.rgb(67, 39, 38); c.drawRoundRect(-10f, 14f, 10f, 91f, 5f, 5f, paint)
            paint.color = blade; paint.strokeWidth = 5f
            for (i in 0..5) c.drawLine(-9f, 22f + i * 11, 9f, 29f + i * 11, paint)
            paint.color = dark; c.drawCircle(0f, 103f, 17f, paint)
            paint.color = blade; c.drawCircle(0f, 103f, 8f, paint)
            val ornaments = min(3 + tier / 2, 22)
            for (i in 0 until ornaments) {
                val y = -210f + i * (150f / max(1, ornaments - 1))
                paint.color = if (i % 2 == 0) blade else Color.WHITE
                c.drawCircle(if (i % 2 == 0) -25f else 25f, y, 3f + (tier % 7), paint)
            }
            if (tier >= 3) {
                paint.color = blade; paint.style = Paint.Style.STROKE; paint.strokeWidth = 3f + tier % 5
                c.drawCircle(0f, -135f, 42f + (tier % 6) * 5f, paint); paint.style = Paint.Style.FILL
            }
            if (tier >= 10) {
                paint.color = Color.WHITE
                c.drawCircle(-42f, -180f, 5f + tier % 4, paint)
                c.drawCircle(42f, -180f, 5f + tier % 4, paint)
            }
        }
    }
}
