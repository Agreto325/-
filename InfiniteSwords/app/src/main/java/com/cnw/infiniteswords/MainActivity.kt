package com.cnw.infiniteswords

import android.app.Activity
import android.os.Bundle
import android.graphics.*
import android.graphics.drawable.GradientDrawable
import android.view.Gravity
import android.view.View
import android.widget.*
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import kotlin.math.*
import kotlin.random.Random

class MainActivity : Activity() {
    private val inventory = sortedMapOf<Int, Int>()
    private var coins = 40
    private var shards = 0
    private lateinit var scene: Sword3DView
    private lateinit var stats: TextView
    private lateinit var aiStatus: TextView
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
        aiStatus = TextView(this).apply {
            text = "LOCAL DESIGN AI · checking model"
            textSize = 11f; setTextColor(Color.rgb(118, 207, 255)); gravity = Gravity.CENTER
            setPadding(0, 0, 0, 6)
        }
        root.addView(aiStatus, LinearLayout.LayoutParams(-1, 24))
        scene = Sword3DView(this) { highestLevel() }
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
        loadLocalAiModel()
    }


    private fun loadLocalAiModel() {
        val modelFile = File(filesDir, "sword_design_model_v1.json")
        if (modelFile.exists()) {
            try {
                scene.setAiModel(LocalSwordAI.fromJson(modelFile.readText()))
                aiStatus.text = "✦ LOCAL DESIGN AI · READY OFFLINE"
                return
            } catch (_: Exception) {
                modelFile.delete()
            }
        }
        aiStatus.text = "LOCAL DESIGN AI · downloading model once…"
        Thread {
            try {
                val connection = (URL("https://raw.githubusercontent.com/Agreto325/-/main/InfiniteSwords/ai/sword_design_model.json").openConnection() as HttpURLConnection).apply {
                    connectTimeout = 12000
                    readTimeout = 12000
                    requestMethod = "GET"
                }
                val modelText = connection.inputStream.bufferedReader().use { it.readText() }
                connection.disconnect()
                val model = LocalSwordAI.fromJson(modelText)
                modelFile.writeText(modelText)
                runOnUiThread {
                    scene.setAiModel(model)
                    aiStatus.text = "✦ LOCAL DESIGN AI · DOWNLOADED & SAVED OFFLINE"
                }
            } catch (_: Exception) {
                runOnUiThread {
                    aiStatus.text = "LOCAL DESIGN AI · BUILT-IN GENERATOR (NETWORK UNAVAILABLE)"
                }
            }
        }.start()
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
            rows.toList().takeLast(3).joinToString("     ") { "T\${it.key}  ×\${it.value}" }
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

    override fun onPause() { scene.onPause(); saveGame(); super.onPause() }
    override fun onResume() { super.onResume(); if (::scene.isInitialized) scene.onResume() }

}
